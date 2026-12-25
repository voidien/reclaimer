package com.voidreclaimer.ship.jump;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.AddSpeedPayload;
import com.voidreclaimer.ship.motion.CarriedResend;
import com.voidreclaimer.ship.motion.RejoinPlace;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.ship.motion.ShipKinematics;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniond;

/**
 * Keeps who floats aboard a vessel in its frame through a jump (jump-keeps-crew). The jump teleports them with the hull, but their client's
 * copy of the hull is hundreds of blocks off for the next two seconds, so the frame's range rule dropped the vessel, and it never came back:
 * as soon as the pilot steered, the ship flew off without them, 15 blocks in the two-player run of 2026-12-24.
 *
 * <p>So each is told the vessel's frame and speed with the jump, as an orbit catch-up tells its armed crew ({@link ShipFrame#carried}), and
 * coasts on that speed for {@link ShipFrame#SETTLE_TICKS} instead of reading the gliding copy. A pilot may steer in that time, unlike after a
 * catch-up, so until it is over the coast is told the hull's speed whenever it has changed ({@link ShipFrame#follow}). It is their client's
 * coast that counts, which starts when the client reads of the jump: one that stalls loading the far end starts it late.
 *
 * <p>Only one already flying in the frame of a hull that jumps: a passer-by the jump takes along keeps their own speed and no frame, and one
 * who walks is carried by the deck. One who picked deep space as their frame keeps that.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class JumpedCrew {
    /** How far the hull's speed may part from the coast's, in blocks a second, before the coast is told it: half a block in what is left of it. */
    static final double PARTED = 0.2;
    /** The fewest ticks between two such words to one player: a ship under thrust changes speed every tick. */
    static final int EVERY = 4;

    /** The longest a client that does not answer is told: a minute, as {@code CarriedResend}. */
    static final int MOST_TICKS = 1200;

    /** The vessel a player jumped with, when, the speed they were last told, blocks a second, and when, and the tick their client's coast is over by. */
    private record Told(UUID vessel, int jumped, Vec3 speed, int at, int until) {}

    /* Side: server, on its thread only. */
    private static final Map<UUID, Told> FOLLOWING = new HashMap<>();

    private JumpedCrew() {}

    /**
     * The frame each player among {@code riders} is to be told as {@code hulls} jump by {@code by}, read before the move: the hull they fly in
     * the frame of, where its middle will be, and its speed where they are.
     */
    static Map<Entity, AddSpeedPayload.Frame> frames(List<ServerSubLevel> hulls, List<Entity> riders, Vec3 by) {
        Map<Entity, AddSpeedPayload.Frame> out = new LinkedHashMap<>();
        for (Entity rider : riders) {
            if (rider instanceof ServerPlayer player && ThrusterFlight.isActive(player)) {
                SubLevel frame = ShipFrame.ship(player);
                for (ServerSubLevel hull : hulls) {
                    if (hull == frame) {
                        out.put(player, new AddSpeedPayload.Frame(hull.getUniqueId(), Jumps.middle(hull).add(by),
                                ShipHistory.pointVelocity(hull, player.position()).scale(1 / 20.0), true, by));
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Their frames on the server too, once {@code hulls} and {@code frames}' players are moved and each client is sent its own. */
    static void jumped(ServerLevel level, List<ServerSubLevel> hulls, Map<Entity, AddSpeedPayload.Frame> frames) {
        frames.forEach((rider, frame) -> {
            ServerPlayer player = (ServerPlayer) rider;
            ShipFrame.jumped(player, frame.vessel(), frame.hull(), frame.middle(), frame.by());
            for (ServerSubLevel hull : hulls) {
                if (hull.getUniqueId().equals(frame.vessel())) {
                    // A client that stalls loading the far end is sent the teleport again: to its place on the hull, not where the hull was.
                    CarriedResend.carried(player, level, frame.vessel(),
                            ShipKinematics.inHull(player.position(), frame.middle(), new Quaterniond(hull.logicalPose().orientation())));
                }
            }
            int now = level.getServer().getTickCount();
            FOLLOWING.put(player.getUUID(), new Told(frame.vessel(), now, frame.hull().scale(20.0), now, now + ShipFrame.SETTLE_TICKS));
        });
    }

    @SubscribeEvent
    static void afterServerTick(ServerTickEvent.Post event) {
        if (FOLLOWING.isEmpty()) {
            return;
        }
        int now = event.getServer().getTickCount();
        FOLLOWING.entrySet().removeIf(entry -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            Told told = entry.getValue();
            UUID vessel = told.vessel();
            if (player == null || now > told.until() || !(Holds.ship(player.level(), vessel) instanceof ServerSubLevel ship)) {
                return true;
            }
            if (RejoinPlace.unconfirmed(player) && now - told.jumped() < MOST_TICKS) {
                told = new Told(vessel, told.jumped(), told.speed(), told.at(), now + ShipFrame.SETTLE_TICKS);
            }
            Vec3 hull = ShipHistory.pointVelocity(ship, player.position());
            if (tells(now - told.at(), told.speed(), hull)) {
                Vec3 perTick = hull.scale(1 / 20.0);
                ShipFrame.follow(player, vessel, perTick);
                PacketDistributor.sendToPlayer(player, AddSpeedPayload.of(Vec3.ZERO, Optional.of(AddSpeedPayload.Frame.follows(vessel, perTick))));
                told = new Told(vessel, told.jumped(), hull, now, told.until());
            }
            entry.setValue(told);
            return false;
        });
    }

    /** Whether a coast last told {@code coast}, {@code since} ticks ago, is told its hull now goes {@code hull}, blocks a second: pure. */
    static boolean tells(int since, Vec3 coast, Vec3 hull) {
        return since >= EVERY && coast.distanceToSqr(hull) > PARTED * PARTED;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FOLLOWING.clear();
    }
}
