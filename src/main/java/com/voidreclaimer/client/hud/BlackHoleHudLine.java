package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A flying body's black hole row, in the stack right of the hotbar over the flight readout (black holes Phase 2): in a black hole's
 * reach, amber with the distance to its edge and to this body's own point of no return, where the pull (GM over the distance squared)
 * is as strong as the body's thrust, sqrt(GM / thrust), so a body with twice a starter Drone's thrust can go in to about 2.1 edge radii
 * and not only 3; red past that point, with the distance to the edge, since the dampener holds no body against the pull and its thrust
 * no longer gets it out. From what the server told of the black hole near ({@link ClientBlackHole}). At a Helm the pilot's row says it
 * for the vessel instead, by the same rule from the vessel's own acceleration ({@link PilotHudLayer#blackHole}).
 */
public final class BlackHoleHudLine {
    private static final int COLOR_CAUTION = 0xFFB040;
    private static final int COLOR_WARNING = 0xFF5050;

    private BlackHoleHudLine() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        if (!ModDimensions.isDeepSpace(player.level()) || player instanceof LocalPlayer local && ClientPilotController.isPiloting(local)) {
            return;
        }
        BlackHoleNearPayload hole = ClientBlackHole.get();
        // From the middle of the body's box, where the pull and the edge measure it (BlackHoleGravity, BlackHoleEdge).
        double distance = player.getBoundingBox().getCenter().distanceTo(new Vec3(hole.x(), hole.y(), hole.z()));
        double perSecond = FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND;
        double noReturn = noReturn(hole.strength(), Handling.of(player).acceleration() * perSecond, hole.edge(), hole.reach());
        int state = state(distance, hole.edge(), hole.reach(), noReturn);
        if (state == 0) {
            return;
        }
        String toEdge = PilotHudLayer.compact(Math.max(0.0, distance - hole.edge()));
        if (state == 2) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, false, Component.translatable("hud.void_reclaimer.black_hole_past", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole_past.mid", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole_past.short", toEdge)));
            return;
        }
        String toPoint = PilotHudLayer.compact(distance - noReturn);
        out.add(HudPiece.fitted(room, COLOR_CAUTION, false, Component.translatable("hud.void_reclaimer.black_hole", toEdge, toPoint),
                Component.translatable("hud.void_reclaimer.black_hole.mid", toPoint),
                Component.translatable("hud.void_reclaimer.black_hole.short", toEdge)));
    }

    /**
     * A body's point of no return, in blocks from a black hole's middle, for {@code thrust} blocks a second squared against a pull of
     * {@code gm} ({@link OrbitMath#noReturn}): never inside the edge, where a body strong enough to get out anywhere is still taken, nor
     * past the reach, so a body with no thrust is past it anywhere the pull is felt.
     */
    static double noReturn(double gm, double thrust, double edge, double reach) {
        return Math.max(edge, Math.min(reach, OrbitMath.noReturn(gm, thrust)));
    }

    /**
     * The row for a body {@code distance} blocks from a black hole's middle: 0 out of its {@code reach} (or none near, an edge of 0), 1 in
     * it, 2 at or inside the body's point of no return {@code noReturn}.
     */
    static int state(double distance, double edge, double reach, double noReturn) {
        if (edge <= 0.0 || distance > reach) {
            return 0;
        }
        return distance <= noReturn ? 2 : 1;
    }
}
