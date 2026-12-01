package com.voidreclaimer.blockwear;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.GhostsPayload;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tells players near a vessel what ghosts it has (block wear PR 6b), for their client to draw: once a second, a player within
 * {@link #REACH} blocks of a loaded vessel with ghosts is sent them ({@link GhostsPayload}) when they changed since that player was last
 * told, by {@link Ghosts#signature}; a player out of reach, or of a vessel left with none, is sent an empty list once, so the client
 * forgets them. A vessel's ghosts are read ({@link Ghosts#of}, which drops the gone ones) at most once a pass, and only for a change.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GhostSync {
    /** How far from a vessel a player is told of its ghosts, in blocks: about what a player sees of a ship's holes. */
    static final double REACH = 96.0;
    private static final int EVERY_TICKS = 20;
    /** What each player was last told, by vessel: its signature then. */
    private static final Map<ServerPlayer, Map<UUID, Integer>> TOLD = new WeakHashMap<>();

    private GhostSync() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.GHOST_SYNC, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            look(level);
        }
    }

    /** One pass over {@code level}: each player there is told what changed near them. Public for the tests. */
    public static void look(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        // Where each vessel with ghosts is, if it is loaded, and what its ghosts are now.
        Map<UUID, Vec3> where = new HashMap<>();
        Map<UUID, Integer> marks = new HashMap<>();
        for (UUID vessel : Ghosts.counts(level).keySet()) {
            BlockPos place = Ghosts.anyPlace(level, vessel);
            if (place != null && level.isLoaded(place) && vessel.equals(Ships.idAt(level, place))) {
                where.put(vessel, Ships.worldCentre(level, place));
                marks.put(vessel, Ghosts.signature(level, vessel));
            }
        }
        Map<UUID, GhostsPayload> read = new HashMap<>();
        for (ServerPlayer player : players) {
            Map<UUID, Integer> told = TOLD.computeIfAbsent(player, key -> new HashMap<>());
            for (Map.Entry<UUID, Vec3> vessel : where.entrySet()) {
                UUID id = vessel.getKey();
                boolean near = player.position().distanceToSqr(vessel.getValue()) <= REACH * REACH;
                if (near && !marks.get(id).equals(told.get(id))) {
                    GhostsPayload payload = read.computeIfAbsent(id, key -> payload(level, key));
                    PacketDistributor.sendToPlayer(player, payload);
                    // Told as read: the read may have dropped some, which changes the mark the next pass sees, and sends them once more.
                    told.put(id, marks.get(id));
                } else if (!near && told.containsKey(id)) {
                    PacketDistributor.sendToPlayer(player, new GhostsPayload(id, List.of(), List.of()));
                    told.remove(id);
                }
            }
            // A vessel told of before that has no ghosts now, or has gone, is cleared.
            for (var it = told.keySet().iterator(); it.hasNext(); ) {
                UUID id = it.next();
                if (!where.containsKey(id)) {
                    PacketDistributor.sendToPlayer(player, new GhostsPayload(id, List.of(), List.of()));
                    it.remove();
                }
            }
        }
    }

    private static GhostsPayload payload(ServerLevel level, UUID vessel) {
        Map<BlockPos, BlockState> standing = Ghosts.of(level, vessel);
        List<BlockPos> places = new ArrayList<>(standing.keySet());
        List<BlockState> states = new ArrayList<>(standing.values());
        if (places.size() > GhostsPayload.MOST) {
            places = places.subList(places.size() - GhostsPayload.MOST, places.size());
            states = states.subList(states.size() - GhostsPayload.MOST, states.size());
        }
        return new GhostsPayload(vessel, places, states);
    }

    /** Forgets what {@code player} was told, as if they had just joined (the tests). */
    public static void forget(ServerPlayer player) {
        TOLD.remove(player);
    }
}
