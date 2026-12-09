package com.voidreclaimer.railgun;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

/**
 * The Cargo Relays in orbit, saved with the deep space level ({@link ModAttachments#CARGO_RELAYS}) as the Dyson swarm is, one row each,
 * whichever world they serve. A Launch Complex adds a row as it launches a relay ({@link #launch}); nothing fires through one or wears
 * one down yet. A row that can't be read (a dimension's id a hand edit broke) is kept as saved and written back (extensibility rule 9).
 */
public final class CargoRelays {
    private static final Logger LOGGER = LogUtils.getLogger();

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

    /** Takes the relay with {@code id} out of orbit, for a test or a tool; the rows that can't be read stay. */
    public static void forget(MinecraftServer server, UUID id) {
        ServerLevel level = holder(server);
        if (level != null) {
            ModCodecs.Kept<CargoRelay> saved = level.getData(ModAttachments.CARGO_RELAYS);
            level.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(saved.read().stream().filter(relay -> !relay.id().equals(id)).toList(), saved.unread()));
        }
    }
}
