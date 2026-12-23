package com.voidreclaimer.ship;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.LoginLoad;
import com.voidreclaimer.space.hold.SavedHold;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A player who logged out in a Create seat aboard a vessel sits in it again at the login, once the vessel is loaded (seat-back-at-login).
 *
 * <p>Vanilla saves the seat with its rider, and a Create seat aboard stands at its place in the vessel's plot, millions of blocks out. At
 * the login it is made again there before the vessel is loaded, finds no seat block under it and goes, and its rider was left in the plot:
 * the vessel was lost to them, and their client was thrown out at its next long teleport ("Cannot drop chunks in plot"). So the seat is
 * taken off what the login reads ({@link #atLoad}, a save from before this too; the save itself is as it was), the player comes back at
 * their own saved place, beside the vessel in the world, and is seated by a new seat as soon as the vessel is there. The Helm's own seat
 * ({@link HelmSeat}) is saved at its place in the world and waits for its vessel itself.
 *
 * <p>The wait is {@link HelmSeat}'s: the vessel's last place held loaded ({@link LoginLoad}), for {@link SavedHold#WAIT_UNLOADED} ticks at
 * most, given up when the vessel is gone for good, when its seat is broken or taken, or when the player moves off. The player then floats
 * where they logged out. Server thread.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SeatBack {
    /** A player to be seated: the level, the seat's block in the plot, and the vessel, when the crew ledger names it. */
    private static final class Wait {
        final ResourceKey<Level> level;
        final BlockPos seat;
        @Nullable
        final UUID vessel;
        /** The tick the player was first seen in the game, or -1 before; where they were then; the chunk held loaded for them, or null. */
        int since = -1;
        Vec3 from = Vec3.ZERO;
        @Nullable
        ChunkPos loading;

        Wait(ResourceKey<Level> level, BlockPos seat, @Nullable UUID vessel) {
            this.level = level;
            this.seat = seat;
            this.vessel = vessel;
        }
    }

    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    private SeatBack() {}

    /** Whether {@code player} waits to be seated again. */
    public static boolean waiting(UUID player) {
        return WAITING.containsKey(player);
    }

    /**
     * What a login is to read of {@code saved}, {@code player}'s own save: without its vehicle when that is a Create seat in a vessel's plot,
     * and the player is then seated later; else {@code saved} itself.
     */
    public static CompoundTag atLoad(ServerPlayer player, CompoundTag saved) {
        WAITING.remove(player.getUUID());
        CompoundTag vehicle = saved.getCompound("RootVehicle").getCompound("Entity");
        ResourceLocation where = ResourceLocation.tryParse(saved.getString("Dimension"));
        if (vehicle.isEmpty() || where == null) {
            return saved;
        }
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, where));
        var at = vehicle.getList("Pos", Tag.TAG_DOUBLE);
        if (level == null || at.size() != 3) {
            return saved;
        }
        BlockPos seat = BlockPos.containing(at.getDouble(0), at.getDouble(1), at.getDouble(2));
        if (!Ships.inPlots(level, seat) || !(EntityType.create(vehicle, level).orElse(null) instanceof SeatEntity)) {
            return saved;
        }
        Optional<CrewAway.Aboard> line = CrewAway.of(player.server, player.getUUID());
        // One a black hole took the vessel of is taken with it (CrewAway), not seated.
        if (line.flatMap(CrewAway.Aboard::lost).isEmpty()) {
            WAITING.put(player.getUUID(), new Wait(level.dimension(), seat, line.map(CrewAway.Aboard::vessel).orElse(null)));
        }
        CompoundTag without = saved.copy();
        without.remove("RootVehicle");
        return without;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Wait>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Wait> entry = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            ServerLevel level = event.getServer().getLevel(entry.getValue().level);
            String end = level == null ? "their level is gone" : step(level, player, entry.getValue(), event.getServer().getTickCount());
            if (end != null) {
                it.remove();
                VoidReclaimer.LOGGER.info("[seat back] {}: {}", player == null ? entry.getKey() : player.getGameProfile().getName(), end);
            }
        }
    }

    /** One tick of {@code wait}: how it ended, or null while it goes on. */
    @Nullable
    private static String step(ServerLevel level, @Nullable ServerPlayer player, Wait wait, int now) {
        if (player == null) {
            return stop(level, wait, null, "left before their vessel was there");
        }
        if (wait.since < 0) {
            wait.since = now;
            wait.from = player.position();
        }
        var ship = wait.vessel == null ? Ships.shipAt(level, wait.seat) : Holds.ship(level, wait.vessel);
        if (ship != null) {
            // Its ticket is left to lapse while the rider's own chunks take the vessel over, as a Helm's.
            if (player.level() != level || !player.isAlive() || player.isPassenger() || player.isSpectator()) {
                return "not free to sit any more";
            }
            if (!Ships.sameShipAt(level, wait.seat, ship.getUniqueId()) || !(level.getBlockState(wait.seat).getBlock() instanceof SeatBlock)
                    || SeatBlock.isSeatOccupied(level, wait.seat)) {
                return "the vessel is here, but their seat is gone or taken";
            }
            SeatBlock.sitDown(level, wait.seat, player);
            return player.isPassenger() ? "back in their seat aboard " + ship.getUniqueId() : "the seat did not take them";
        }
        if (wait.vessel != null && Holds.gone(level, wait.vessel)) {
            return stop(level, wait, player, "their vessel is gone");
        }
        if (player.level() != level || !player.isAlive() || player.isPassenger()
                || player.position().distanceToSqr(wait.from) > Holds.MOST_MOVE * Holds.MOST_MOVE) {
            return stop(level, wait, player, "went on from where they came back");
        }
        if (now - wait.since >= SavedHold.WAIT_UNLOADED) {
            return stop(level, wait, player, "their vessel did not come");
        }
        if (wait.loading == null && wait.vessel != null) {
            wait.loading = LoginLoad.lastPlace(level, wait.vessel);
        }
        if (wait.loading != null) {
            LoginLoad.hold(level, wait.loading, player.getUUID());
        }
        return null;
    }

    /** Lets go of the wait's ticket at once (one whose player left lapses by itself) and gives {@code why} back. */
    private static String stop(ServerLevel level, Wait wait, @Nullable ServerPlayer player, String why) {
        if (wait.loading != null && player != null) {
            LoginLoad.release(level, wait.loading, player.getUUID());
        }
        return why;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }
}
