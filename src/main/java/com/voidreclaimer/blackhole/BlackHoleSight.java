package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.network.BlackHoleSightPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Which black holes each player can see from afar (black holes Phase 3 PR 2, the owner's answers of 2026-11-14): every one within its
 * kind's {@code sight} ({@link BlackHoleKind#sight}: 4,000 / 8,000 / 16,000 blocks for the built-in kinds), found or not, worked out from
 * the seed once a second, so nothing has to load. Seeing one does not find it; coming within its pull does ({@link BlackHoleWatch}).
 * Each player's client is told the list when it changes ({@link BlackHoleSightPayload}) and draws them as discs in glowing rings.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleSight {
    private static final int EVERY_TICKS = 20;
    /** What each player was last told, forgotten at logout and at the server's stop ({@link PlayerCache}). Server thread only. */
    private static final PlayerCache<BlackHoleSightPayload> TOLD = PlayerCache.create("black hole sight");

    private BlackHoleSight() {}

    /**
     * The black holes in sight of {@code at} in {@code level}: none outside deep space, or where it has none. In a fixed order (west to
     * east, then north to south), not nearest first, so a player moving between two does not change the list and send it again.
     */
    public static BlackHoleSightPayload seen(ServerLevel level, Vec3 at) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        double farthest = farthestSight(level);
        if (field == null || farthest <= 0) {
            return BlackHoleSightPayload.NONE;
        }
        List<BlackHoleSightPayload.Seen> seen = new ArrayList<>();
        for (BlackHoleField.Spot spot : field.near(at.x, at.z, farthest)) {
            BlackHoles.Hole hole = BlackHoles.of(level, spot);
            if (hole != null && inSight(at.distanceTo(hole.centre()), hole.kind())) {
                seen.add(new BlackHoleSightPayload.Seen(hole.centre(), hole.edge(), hole.kind().sight()));
            }
        }
        if (seen.isEmpty()) {
            return BlackHoleSightPayload.NONE;
        }
        seen.sort(Comparator.comparingDouble((BlackHoleSightPayload.Seen one) -> one.centre().x).thenComparingDouble(one -> one.centre().z));
        return new BlackHoleSightPayload(List.copyOf(seen));
    }

    /** Whether a black hole of {@code kind} is seen from {@code distance} blocks off: within its sight, never past {@link BlackHoleKind#MAX_SIGHT}. */
    public static boolean inSight(double distance, BlackHoleKind kind) {
        return distance <= Math.min(kind.sight(), BlackHoleKind.MAX_SIGHT);
    }

    /** The farthest any kind of {@code level} is seen from: how wide the look across the regions is. */
    static double farthestSight(ServerLevel level) {
        double farthest = 0;
        for (BlackHoleKind kind : level.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND)) {
            farthest = Math.max(farthest, Math.min(kind.sight(), BlackHoleKind.MAX_SIGHT));
        }
        return farthest;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_SIGHT, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            BlackHoleSightPayload now = seen(player.serverLevel(), player.position());
            if (!now.equals(TOLD.get(player.getUUID()))) {
                TOLD.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, now);
            }
        }
    }
}
