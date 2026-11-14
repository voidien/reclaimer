package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tells each player's client of the black hole nearest them once they come within {@link #WARN} times its reach, and that none is near
 * once they leave (black holes Phase 2): once a second, and only when it changes ({@link BlackHoleNearPayload}). The pilot's HUD warns
 * from it; the server keeps the black holes, worked out from the seed, and a row for each one a player has come within reach of. Coming
 * within reach also finds it for good (Phase 3, {@link BlackHoles#find}), and each player is told every found black hole of deep space,
 * and whether they are there ({@link KnownBlackHolesPayload}), for the HUD's marks and the Signal Map, when that changes.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleWatch {
    /** A black hole is told from this many times its reach: the word comes before the pull. */
    public static final double WARN = 1.5;
    private static final int EVERY_TICKS = 20;
    /** What each player was last told. Server thread only. */
    private static final Map<UUID, BlackHoleNearPayload> TOLD = new HashMap<>();
    /** The found black holes each player was last told of. Server thread only. */
    private static final Map<UUID, KnownBlackHolesPayload> TOLD_KNOWN = new HashMap<>();

    private BlackHoleWatch() {}

    /** What a player at {@code at} in {@code level} is told: the nearest black hole, once within {@link #WARN} times its reach; else none. */
    public static BlackHoleNearPayload near(ServerLevel level, Vec3 at) {
        return near(BlackHoles.nearest(level, at, 1), at);
    }

    /**
     * What a body at {@code at} in {@code level} is told ({@link #near}), and, once the body is within the black hole's reach, its row and
     * its finding ({@link BlackHoles#find}, which writes the row first): one a player has met never turns into another kind, and stays
     * known for good. {@code finder} is the body, for {@link BlackHoleFoundEvent}; null where there is none. A player there is given
     * Event Horizon ({@link Milestones#EVENT_HORIZON}, black holes Phase 3 PR 5).
     */
    public static BlackHoleNearPayload watch(ServerLevel level, Vec3 at, @Nullable Entity finder) {
        BlackHoles.Hole hole = BlackHoles.nearest(level, at, 1);
        if (hole != null && at.distanceTo(hole.centre()) <= hole.reach()) {
            BlackHoles.find(level, hole, BlackHoleFoundEvent.REACHED, finder);
            if (finder instanceof ServerPlayer player) {
                Replicator.grant(player, Milestones.EVENT_HORIZON);
            }
        }
        return near(hole, at);
    }

    /**
     * The found black holes of {@code level}, as told to a player in it: all of them, in their regions' order so the list compares steadily.
     * A player elsewhere is told deep space's with {@link KnownBlackHolesPayload#seenFrom} false.
     */
    public static KnownBlackHolesPayload known(ServerLevel level) {
        List<BlackHoles.Hole> holes = new ArrayList<>(BlackHoles.foundHoles(level));
        if (holes.isEmpty()) {
            return KnownBlackHolesPayload.NONE;
        }
        holes.sort(Comparator.comparingLong(hole -> hole.spot().key()));
        List<KnownBlackHolesPayload.Known> out = new ArrayList<>(holes.size());
        for (BlackHoles.Hole hole : holes) {
            out.add(new KnownBlackHolesPayload.Known(hole.centre(), hole.edge(), hole.kindId()));
        }
        return new KnownBlackHolesPayload(List.copyOf(out), true);
    }

    /** What a player in {@code where} is told: deep space's found black holes, and whether {@code where} is deep space. */
    public static KnownBlackHolesPayload told(ServerLevel where) {
        ServerLevel space = space(where);
        return told(where, space, space == null ? KnownBlackHolesPayload.NONE : known(space));
    }

    /** {@link #told(ServerLevel)}, from deep space's list worked out once for every player. */
    private static KnownBlackHolesPayload told(ServerLevel where, @Nullable ServerLevel space, KnownBlackHolesPayload spaceList) {
        return space == null ? KnownBlackHolesPayload.NONE : spaceList.seenFrom(where == space);
    }

    @Nullable
    private static ServerLevel space(ServerLevel any) {
        return any.getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static BlackHoleNearPayload near(@Nullable BlackHoles.Hole hole, Vec3 at) {
        if (hole == null || at.distanceTo(hole.centre()) > WARN * hole.reach()) {
            return BlackHoleNearPayload.NONE;
        }
        Vec3 centre = hole.centre();
        return new BlackHoleNearPayload(centre.x, centre.y, centre.z, hole.edge(), hole.strength(), hole.reach());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        List<ServerPlayer> players = event.getServer().getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            BlackHoleNearPayload now = watch(player.serverLevel(), player.position(), player);
            if (!now.equals(TOLD.get(player.getUUID()))) {
                TOLD.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, now);
            }
        }
        // After every watch, so a black hole found this second is in the list sent this second. Deep space's, wherever the player is,
        // worked out once for them all.
        ServerLevel space = event.getServer().getLevel(ModDimensions.DEEP_SPACE);
        KnownBlackHolesPayload spaceList = space == null || players.isEmpty() ? KnownBlackHolesPayload.NONE : known(space);
        for (ServerPlayer player : players) {
            KnownBlackHolesPayload known = told(player.serverLevel(), space, spaceList);
            if (!known.equals(TOLD_KNOWN.get(player.getUUID()))) {
                TOLD_KNOWN.put(player.getUUID(), known);
                PacketDistributor.sendToPlayer(player, known);
            }
        }
    }

    /** A player who comes back is told again: their client forgot it as they left. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TOLD.remove(event.getEntity().getUUID());
        TOLD_KNOWN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TOLD.clear();
        TOLD_KNOWN.clear();
    }
}
