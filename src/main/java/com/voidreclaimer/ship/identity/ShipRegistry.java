package com.voidreclaimer.ship.identity;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.ShipJumpEvent;
import com.voidreclaimer.api.station.VesselNameWords;
import com.voidreclaimer.network.VesselCallsPayload;
import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;

/**
 * The server's register of vessels ({@link VesselRegister}), one for all its levels, saved with the overworld. A vessel's Helm claims its
 * entry once a second ({@link #claim}); a station is no vessel, and has its own name. Main thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipRegistry {
    private static final String NAME = VoidReclaimer.MOD_ID + "_vessels";
    /** Ticks between two looks at how far each vessel has moved. */
    private static final int LOG_TICKS = 20;
    /** Below this many blocks a second a vessel is at rest: a parked one's jitter is no journey. */
    private static final double AT_REST = 0.1;

    private ShipRegistry() {}

    /** A station has its own name; a loose rock or a wreck is known by an id of ours as its name, which must stay as it is. */
    private static boolean isVessel(ServerSubLevel ship) {
        return !StationAssembly.isStation(ship) && (ship.getName() == null || !ship.getName().startsWith(VoidReclaimer.MOD_ID + ":"));
    }

    private static final class Data extends SavedData {
        final VesselRegister register;

        Data(VesselRegister register) {
            this.register = register;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            return register.save(tag);
        }

        @Override
        public boolean isDirty() {
            return register.changed();
        }
    }

    private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(() -> new Data(new VesselRegister()),
            (tag, registries) -> new Data(VesselRegister.load(tag)), null);

    public static VesselRegister of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME).register;
    }

    /** The first start with a register: every vessel the world already has stays as it is, unnamed ones too. Each later one forgets those that are gone. */
    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getDataStorage().get(FACTORY, NAME) != null) {
            forgetGone(server, of(server));
            return;
        }
        keepUnnamed(server, of(server));
    }

    /** Has {@code register} forget the unnamed ships from before it that no level has any more. */
    public static void forgetGone(MinecraftServer server, VesselRegister register) {
        register.forgetUnnamed(ship -> about(server, ship));
    }

    /** Has {@code register} give none of the ships the world has now a name of its own. */
    public static void keepUnnamed(MinecraftServer server, VesselRegister register) {
        for (ServerLevel level : server.getAllLevels()) {
            ShipResume.known(level).forEach(register::staysUnnamed);
        }
    }

    /**
     * The entry of the vessel {@code ship}, on which a block carrying the number {@code carried} stands, made if it has none; its name is
     * put on the ship. Null for a station, a loose rock and a wreck. The block keeps the number of the entry given back, unless it had one of its own.
     */
    @Nullable
    public static VesselRegister.Entry claim(ServerLevel level, ServerSubLevel ship, int carried) {
        if (!isVessel(ship) || ship.isRemoved()) {
            return null;
        }
        MinecraftServer server = level.getServer();
        VesselRegister register = of(server);
        VesselRegister.Entry had = register.of(ship.getUniqueId());
        String own = ship.getName() == null ? "" : ship.getName();
        VesselRegister.Entry entry = had != null ? had : register.claim(ship.getUniqueId(), carried, own, id -> about(server, id),
                server.overworld().getGameTime(), number -> VesselNames.pick(number, words(server), register::taken));
        if (had != null && !own.isEmpty() && !own.equals(entry.name())) {
            // Named by something else, such as another mod or a command: that is its name now.
            register.rename(entry, own);
        }
        // One longer than we keep, given by a command or another mod, stays whole on the ship.
        if (!VesselRegister.clean(own).equals(entry.name())) {
            ship.setName(entry.name());
        }
        return entry;
    }

    /** The entry of the vessel {@code ship}, or null for one with no Helm, a rock or a station. */
    @Nullable
    public static VesselRegister.Entry of(ServerLevel level, ServerSubLevel ship) {
        return !isVessel(ship) ? null : of(level.getServer()).of(ship.getUniqueId());
    }

    /** Names the vessel of {@code entry}, and the ship itself where it is loaded; "" takes its name away. */
    public static void rename(MinecraftServer server, VesselRegister.Entry entry, String name) {
        of(server).rename(entry, name);
        ServerSubLevel ship = entry.ship() == null ? null : loaded(server, entry.ship());
        if (ship != null && !StationAssembly.isStation(ship)) {
            ship.setName(entry.name());
        }
    }

    /** The ship {@code was} came back as {@code now} with no name (a portal, a dock): one from before the register stays unnamed. */
    public static void cameBackUnnamed(MinecraftServer server, @Nullable UUID was, UUID now) {
        VesselRegister register = of(server);
        if (was == null || register.isFromBefore(was)) {
            register.staysUnnamed(now);
        }
    }

    /** Whether the ship {@code ship} is somewhere, put away with its chunks or not: its number is no other's, whatever block carries it. */
    private static boolean about(MinecraftServer server, UUID ship) {
        if (loaded(server, ship) != null) {
            return true;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (ShipResume.about(level, ship)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static ServerSubLevel loaded(MinecraftServer server, UUID ship) {
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null && container.getSubLevel(ship) instanceof ServerSubLevel found && !found.isRemoved()) {
                return found;
            }
        }
        return null;
    }

    private static List<String> words(MinecraftServer server) {
        return server.registryAccess().registry(VoidReclaimerRegistries.VESSEL_NAME_WORDS)
                .map(registry -> registry.entrySet().stream()
                        .sorted(Comparator.comparing(entry -> entry.getKey().location()))
                        .map(java.util.Map.Entry::getValue).map(VesselNameWords::words).flatMap(List::stream)
                        .map(VesselRegister::clean).filter(word -> !word.isEmpty()).distinct().toList())
                .orElse(List.of());
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOG_TICKS != 0) {
            return;
        }
        VesselRegister register = of(server);
        if (register.takeCallsChanged()) {
            PacketDistributor.sendToAllPlayers(new VesselCallsPayload(register.calls()));
        }
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            for (var one : container.getAllSubLevels()) {
                if (!(one instanceof ServerSubLevel ship) || ship.isRemoved()) {
                    continue;
                }
                VesselRegister.Entry entry = register.of(ship.getUniqueId());
                RigidBodyHandle body = entry == null ? null : RigidBodyHandle.of(ship);
                double speed = body == null ? 0 : body.getLinearVelocity(new Vector3d()).length();
                if (speed >= AT_REST) {
                    register.moved(entry, speed * LOG_TICKS / com.voidreclaimer.ship.motion.ShipKinematics.TICKS_PER_SECOND);
                }
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new VesselCallsPayload(of(player.server).calls()));
        }
    }

    @SubscribeEvent
    static void onJump(ShipJumpEvent.Post event) {
        VesselRegister register = of(event.getLevel().getServer());
        for (UUID hull : event.getHulls()) {
            VesselRegister.Entry entry = register.of(hull);
            if (entry != null) {
                register.jumped(entry);
            }
        }
    }

    /** A crash of {@code ship} is over ({@code ship.CrashReport}). */
    public static void crashed(MinecraftServer server, UUID ship) {
        VesselRegister register = of(server);
        VesselRegister.Entry entry = register.of(ship);
        if (entry != null) {
            register.crashed(entry);
        }
    }
}
