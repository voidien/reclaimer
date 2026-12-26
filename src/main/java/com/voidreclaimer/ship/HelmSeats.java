package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Drives every live Helm seat once per server tick, whatever its chunk is doing. An entity only ticks (and only shows up
 * in entity lookups) while its chunk is entity-ticking, which a chunk may not be for a while after it loads, and a test
 * player never makes it so; the Helm that spawned the seat can be dropped with its ship's plot without a word. The seat
 * still has to follow its Helm, or leave when the Helm is gone, so it is done from here.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HelmSeats {
    private static final Set<HelmSeat> SEATS = Collections.newSetFromMap(new IdentityHashMap<>());

    private HelmSeats() {}

    /** Seats {@code player} at the nearest Helm aboard a ship within {@code reach} blocks, for the debug command. False if there is none. */
    public static boolean sitNearest(net.minecraft.server.level.ServerPlayer player, double reach) {
        return sitNearest(player, reach, false);
    }

    /**
     * The same at the nearest Helm, or with {@code station} at the nearest free Crew Station, measured where the chair flies: Sable names the
     * ships in reach in no order of distance, and the first one named was once a ship 60 blocks off.
     */
    public static boolean sitNearest(net.minecraft.server.level.ServerPlayer player, double reach, boolean station) {
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        var box = new dev.ryanhcode.sable.companion.math.BoundingBox3d(player.getBoundingBox().inflate(reach));
        java.util.Map<BlockPos, Double> chairs = new java.util.HashMap<>();
        for (var ship : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getAllIntersecting(level, box)) {
            if (ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel server) {
                for (BlockPos pos : Ships.blocksOf(level, server)) {
                    var chair = level.getBlockEntity(pos);
                    if (station ? chair instanceof CrewStationBlockEntity : chair instanceof HelmBlockEntity) {
                        chairs.put(pos.immutable(), server.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(pos)).distanceToSqr(player.position()));
                    }
                }
            }
        }
        for (BlockPos pos : chairs.entrySet().stream().sorted(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey).toList()) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm) {
                helm.seat(player);
                return true;
            }
            if (level.getBlockEntity(pos) instanceof CrewStationBlockEntity chair && chair.seat(player)) {
                return true;
            }
        }
        return false;
    }

    /** Who is sitting at the Helms, Crew Stations and Bunks among {@code blocks}, by chair, for moving those blocks to another ship without losing them. */
    public static java.util.Map<BlockPos, HelmSeat> at(Level level, java.util.List<BlockPos> blocks) {
        java.util.Map<BlockPos, HelmSeat> seats = new java.util.HashMap<>();
        for (BlockPos block : blocks) {
            if (level.getBlockEntity(block) instanceof ShipChair) {
                HelmSeat seat = of(level, block);
                if (seat != null) {
                    seats.put(block, seat);
                }
            }
        }
        return seats;
    }

    static void track(HelmSeat seat) {
        if (!seat.level().isClientSide()) {
            SEATS.add(seat);
        }
    }

    /**
     * The live seat of the Helm at {@code helm}, seen by entity lookups or not, or null. A seat taken on another vessel whose plot Sable has
     * since given this one is not this Helm's ({@link HelmSeat#onItsVessel}). Server thread only.
     */
    @Nullable
    static HelmSeat of(Level level, BlockPos helm) {
        for (HelmSeat seat : SEATS) {
            if (!seat.isRemoved() && seat.level() == level && seat.helmPos().equals(helm) && seat.onItsVessel()) {
                return seat;
            }
        }
        return null;
    }

    /** Takes away every other seat at {@code only}'s chair: one back from a save finds someone in its place. Server thread only. */
    static void keepOnly(HelmSeat only) {
        for (HelmSeat seat : List.copyOf(SEATS)) {
            if (seat != only && !seat.isRemoved() && seat.level() == only.level() && seat.helmPos().equals(only.helmPos()) && seat.onItsVessel()) {
                seat.discard();
            }
        }
    }

    /** The Crew Station's seat that flies the vessel of the Helm at {@code helm}, or null. The seat goes with its vessel, so it must stand on the Helm's; a removed one has no passenger. */
    @Nullable
    private static HelmSeat seatFlying(Level level, BlockPos helm) {
        for (HelmSeat seat : SEATS) {
            if (helm.equals(seat.flies()) && seat.level() == level && seat.getFirstPassenger() instanceof Player rider && rider.isAlive()
                    && seat.vesselId() != null && Ships.sameShipAt(level, helm, seat.vesselId())) {
                return seat;
            }
        }
        return null;
    }

    /** Who flies the vessel of the Helm at {@code helm} from a Crew Station, or null. Server thread only. */
    @Nullable
    static Player flying(Level level, BlockPos helm) {
        return seatFlying(level, helm) instanceof HelmSeat seat && seat.getFirstPassenger() instanceof Player rider ? rider : null;
    }

    /** Nobody flies by the Helm at {@code helm} from a Crew Station any more. */
    static void noneFlies(Level level, BlockPos helm) {
        for (HelmSeat seat : SEATS) {
            if (seat.level() == level && helm.equals(seat.flies())) {
                seat.fly(null);
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<HelmSeat> it = SEATS.iterator(); it.hasNext();) {
            HelmSeat seat = it.next();
            if (seat.isRemoved()) {
                it.remove();
            } else {
                seat.flownHelmGone();
                seat.follow();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SEATS.clear();
    }
}
