package com.voidreclaimer.railgun;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.CargoRelayFailingEvent;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * The Cargo Relays in orbit, saved with the deep space level ({@link ModAttachments#CARGO_RELAYS}) as the Dyson swarm is, one row each,
 * whichever world they serve. A Launch Complex adds a row as it launches a relay ({@link #launch}); nothing fires through one or wears
 * one down yet. A row that can't be read (a dimension's id a hand edit broke) is kept as saved and written back (extensibility rule 9).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CargoRelays {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** How often relays wear: once a minute of deep space's game time, as the swarm's satellites do. */
    public static final long WEAR_CHECK_TICKS = 1_200L;

    private CargoRelays() {}

    /** The level the list is saved with, or null in a world without deep space. */
    @Nullable
    public static ServerLevel holder(MinecraftServer server) {
        return server.getLevel(ModDimensions.DEEP_SPACE);
    }

    /** The relays in orbit, oldest first; none in a world without deep space. */
    public static List<CargoRelay> of(MinecraftServer server) {
        ServerLevel level = holder(server);
        return level == null ? List.of() : level.getData(ModAttachments.CARGO_RELAYS).read();
    }

    /** The relay with {@code id}, if it is in orbit. */
    public static Optional<CargoRelay> find(MinecraftServer server, UUID id) {
        return of(server).stream().filter(relay -> relay.id().equals(id)).findFirst();
    }

    /** The first live relay linking the railgun at {@code railgun} to the Catcher at {@code catcher}, if one is in orbit. */
    public static Optional<CargoRelay> linking(MinecraftServer server, GlobalPos railgun, GlobalPos catcher) {
        return of(server).stream().filter(relay -> relay.live() && relay.links(railgun, catcher)).findFirst();
    }

    /**
     * Puts a relay for {@code railgun} and {@code catcher} into orbit, with {@code railgun.relayLifeTicks} of life, and returns it; none in
     * a world without deep space. The row reaches the disk at once, as a railgun's flight does: the payload has already left the
     * controller, whose chunk can be written long before an autosave, and a relay lost that way would be lost for good.
     */
    public static Optional<CargoRelay> launch(MinecraftServer server, GlobalPos railgun, GlobalPos catcher) {
        ServerLevel level = holder(server);
        if (level == null) {
            LOGGER.warn("A Cargo Relay for the railgun at {} was launched in a world without deep space, where no relay can be kept", railgun);
            return Optional.empty();
        }
        CargoRelay relay = new CargoRelay(UUID.randomUUID(), railgun, catcher, level.getGameTime(), CargoRelay.lifeAtLaunch(Config.RAILGUN_RELAY_LIFE_TICKS.get()));
        ModCodecs.Kept<CargoRelay> saved = level.getData(ModAttachments.CARGO_RELAYS);
        List<CargoRelay> relays = new ArrayList<>(saved.read());
        relays.add(relay);
        level.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(relays, saved.unread()));
        Links.saveLevelDataNow(level);
        return Optional.of(relay);
    }

    /**
     * Wears every relay in orbit by {@code ticks} of life ({@link CargoRelay#worn}); one that reaches 0 has failed and stays in the list so,
     * refusing new shots, and a crate on its way through it goes adrift ({@code RailgunFlights}). Wear alone is not written to the disk at
     * once (a crash gives a relay back the wear since deep space's level data was last written), but a relay that fails is: this runs in
     * the level's tick, before flights step, and the crate a failure sends adrift can reach the disk with its chunk's unload long before an
     * autosave. Read back as live, the relay would let that flight arrive too, and the same items would be caught and adrift at once.
     */
    public static void wear(MinecraftServer server, long ticks) {
        ServerLevel level = holder(server);
        if (level == null) {
            return;
        }
        ModCodecs.Kept<CargoRelay> saved = level.getData(ModAttachments.CARGO_RELAYS);
        List<CargoRelay> worn = saved.read().stream().map(relay -> relay.worn(ticks)).toList();
        if (!worn.equals(saved.read())) {
            level.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(worn, saved.unread()));
            if (failed(saved.read(), worn)) {
                Links.saveLevelDataNow(level);
            }
        }
        long warn = Config.RAILGUN_RELAY_WARN_TICKS.get();
        for (int i = 0; i < worn.size(); i++) {
            if (CargoRelay.warnsAt(saved.read().get(i).lifeLeft(), worn.get(i).lifeLeft(), warn)) {
                warn(server, worn.get(i));
            }
        }
    }

    /** Whether a relay that was live in {@code before} has failed in {@code after}, the same list worn. */
    static boolean failed(List<CargoRelay> before, List<CargoRelay> after) {
        for (int i = 0; i < before.size(); i++) {
            if (before.get(i).live() && !after.get(i).live()) {
                return true;
            }
        }
        return false;
    }

    /** Tells every player that {@code relay} will fail soon, then addons and the computers at its two ends ({@link CargoRelayFailingEvent}). */
    private static void warn(MinecraftServer server, CargoRelay relay) {
        long minutes = Math.max(1L, (relay.lifeLeft() + WEAR_CHECK_TICKS - 1L) / WEAR_CHECK_TICKS);
        BlockPos gun = relay.railgun().pos();
        BlockPos catcher = relay.catcher().pos();
        Component line = Component.translatable(minutes == 1L ? "message.void_reclaimer.railgun.relay_failing_one"
                : "message.void_reclaimer.railgun.relay_failing", gun.getX(), gun.getY(), gun.getZ(),
                catcher.getX(), catcher.getY(), catcher.getZ(), minutes).withStyle(ChatFormatting.YELLOW);
        server.getPlayerList().getPlayers().forEach(player -> player.displayClientMessage(line, false));
        NeoForge.EVENT_BUS.post(new CargoRelayFailingEvent(server, relay.id(), relay.railgun(), relay.catcher(), relay.lifeLeft()));
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level) && level.getGameTime() % WEAR_CHECK_TICKS == 0L
                && level.hasData(ModAttachments.CARGO_RELAYS)) {
            wear(level.getServer(), WEAR_CHECK_TICKS);
        }
    }

    /** Takes the relay with {@code id} out of orbit, for a test or a tool; the rows that can't be read stay. */
    public static void forget(MinecraftServer server, UUID id) {
        ServerLevel level = holder(server);
        if (level != null) {
            ModCodecs.Kept<CargoRelay> saved = level.getData(ModAttachments.CARGO_RELAYS);
            level.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(saved.read().stream().filter(relay -> !relay.id().equals(id)).toList(), saved.unread()));
        }
    }
}
