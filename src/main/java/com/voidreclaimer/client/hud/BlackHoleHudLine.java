package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitReadout;
import com.voidreclaimer.api.blackhole.VesselStanding;
import java.util.ArrayList;
import java.util.Locale;
import javax.annotation.Nullable;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A flying body's black hole row, in the warning band over the body's cluster at the bottom left (black holes Phase 2; the UI redo's band,
 * {@link BodyClusterLayer}, 2026-12-11), marked ▲ amber or ■ red ({@link #marked}), its smallest form dropping the unit so the mark fits on
 * the smallest GUI: in a black hole's
 * reach, amber with the distance to its edge and to this body's own point of no return, where the pull (GM over the distance squared)
 * is as strong as the body's thrust, sqrt(GM / thrust), so a body with twice a starter Drone's thrust can go in to about 2.1 edge radii
 * and not only 3; red past that point, with the distance to the edge, since the dampener holds no body against the pull and its thrust
 * no longer gets it out; red inside its inner band, where the body's parts wear ({@code blackhole/BlackHoleBodyTides}), with the distance
 * to the edge, and to the point of no return while the body is still outside it (known issue L163). Not for a creative or spectating
 * player, whom the band leaves alone ({@link #leftAlone}); the server's other exceptions (a dying body, one another mod carries) never fly
 * this row, and an addon that cancels {@code BodyWornByBlackHoleEvent} can't be seen from here, so the row still says parts wear then.
 * From what the server told of the black hole near ({@link ClientBlackHole}). At a Helm the pilot's row says it for the vessel instead, by
 * the same rule from the vessel's own acceleration ({@link PilotHudLayer#blackHole}), red too while the pilot's own body is in the band.
 */
public final class BlackHoleHudLine {
    private static final int COLOR_CAUTION = Kit.CAUTION & 0xFFFFFF;
    private static final int COLOR_WARNING = Kit.CRITICAL & 0xFFFFFF;

    private BlackHoleHudLine() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        // At a Helm the pilot's rows say it for the vessel, unless they wait for the HUD Link (HudGate): the body's row then warns instead.
        if (!ModDimensions.isDeepSpace(player.level())
                || player instanceof LocalPlayer local && ClientPilotController.isPiloting(local) && HudGate.shows(HudGate.PILOT_ROWS)) {
            return;
        }
        BlackHoleNearPayload hole = ClientBlackHole.get();
        // From the middle of the body's box, where the pull and the edge measure it (BlackHoleGravity, BlackHoleEdge).
        double distance = player.getBoundingBox().getCenter().distanceTo(new Vec3(hole.x(), hole.y(), hole.z()));
        double perSecond = FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND;
        double noReturn = noReturn(hole.strength(), Handling.of(player).acceleration() * perSecond, hole.edge(), hole.reach());
        int state = state(distance, hole.edge(), band(hole.band(), leftAlone(player)), hole.reach(), noReturn);
        if (state == 0) {
            return;
        }
        out.add(HudPiece.fitted(room, state == 1 ? COLOR_CAUTION : COLOR_WARNING, false,
                forms(state, distance, hole.edge(), noReturn).stream().map(form -> marked(state, form)).toArray(Component[]::new)));
    }

    /**
     * {@code form} with the style guide's shape for the row's {@code state} ({@link #state}, not 0) before it, so it reads without its
     * colour, as the G-force meter beside it in the warning band has it: ▲ (caution) in the reach, ■ (critical) at or past the point of
     * no return and in the inner band.
     */
    static Component marked(int state, Component form) {
        return Component.literal(state == 1 ? "▲ " : "■ ").append(form);
    }

    /**
     * The forms of the row in {@code state} ({@link #state}, not 0), widest first, the first that fits shown, for a body {@code distance}
     * blocks from the middle of a black hole with its edge {@code edge} blocks round and the body's point of no return {@code noReturn}
     * blocks out. In the inner band but still outside that point, the widest form keeps the distance to it, as the amber row has it.
     */
    static List<Component> forms(int state, double distance, double edge, double noReturn) {
        String toEdge = PilotHudLayer.compact(Math.max(0.0, distance - edge));
        String toPoint = PilotHudLayer.compact(Math.max(0.0, distance - noReturn));
        return switch (state) {
            case 3 -> {
                List<Component> band = new ArrayList<>();
                if (distance > noReturn) {
                    band.add(Component.translatable("hud.void_reclaimer.black_hole_band_return", toEdge, toPoint));
                }
                band.add(Component.translatable("hud.void_reclaimer.black_hole_band", toEdge));
                band.add(Component.translatable("hud.void_reclaimer.black_hole_band.mid", toEdge));
                band.add(Component.translatable("hud.void_reclaimer.black_hole_band.short", toEdge));
                band.add(Component.translatable("hud.void_reclaimer.black_hole_band.tiny", toEdge));
                yield band;
            }
            case 2 -> List.of(Component.translatable("hud.void_reclaimer.black_hole_past", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole_past.mid", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole_past.short", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole.tiny", toEdge));
            default -> List.of(Component.translatable("hud.void_reclaimer.black_hole", toEdge, toPoint),
                    Component.translatable("hud.void_reclaimer.black_hole.mid", toPoint),
                    Component.translatable("hud.void_reclaimer.black_hole.short", toEdge),
                    Component.translatable("hud.void_reclaimer.black_hole.tiny", toEdge));
        };
    }

    /** Whether the inner band leaves {@code player}'s body alone, as the server's wear does ({@code BlackHoleBodyTides.wear}). */
    static boolean leftAlone(Player player) {
        return player.isCreative() || player.isSpectator();
    }

    /** The band a body's rows warn of: the one the server told ({@code band}), or 0 for a body it leaves alone. */
    static double band(double band, boolean leftAlone) {
        return leftAlone ? 0.0 : band;
    }

    /** Whether a body {@code distance} blocks from a black hole's middle lies in its inner band, {@code band} blocks out, where it wears. */
    static boolean inBand(double distance, double band) {
        return distance < band;
    }

    /**
     * A body's point of no return, in blocks from a black hole's middle, for {@code thrust} blocks a second squared against a pull of
     * {@code gm}: {@link OrbitMath#noReturn(double, double, double, double)}, never inside the edge nor past the reach.
     */
    static double noReturn(double gm, double thrust, double edge, double reach) {
        return OrbitMath.noReturn(gm, thrust, edge, reach);
    }

    /**
     * What the pilot's black hole row says (bh5-pilot-hud-orbit): the key of its words (with {@code .short} for the narrow form), their
     * arguments, and whether it warns, in red; else it is amber.
     */
    record PilotRow(String key, Object[] args, boolean warns) {}

    /**
     * The pilot's black hole row, in the reach of a black hole ({@code near}, {@link #state}: 1 in it, 2 at or inside the vessel's point of
     * no return), from the vessel's standing as the server judged it ({@code orbit}, the Helm's readout; null before its first judged
     * look): in orbit, its closest pass in edge radii and its lap; held by its Station Anchor, the distance {@code toEdge} to the edge, red
     * when held inside the inner band;
     * neither, with its closest pass in the inner band, where hull blocks break, falling, in red, with that pass (known issue L163's
     * missing warning); else, as before, the distance to the edge, red at or inside the point of no return. Whatever it says, red while
     * {@code bodyWears}: the pilot's own body lies in the inner band ({@link #inBand}), which the vessel's standing, judged at its middle,
     * can miss.
     */
    static PilotRow pilotRow(@Nullable OrbitReadout orbit, int near, String toEdge, boolean bodyWears) {
        PilotRow row = pilotRow(orbit, near, toEdge);
        return bodyWears && !row.warns() ? new PilotRow(row.key(), row.args(), true) : row;
    }

    /** {@link #pilotRow(OrbitReadout, int, String, boolean)} for a pilot whose own body the band does not wear. */
    static PilotRow pilotRow(@Nullable OrbitReadout orbit, int near, String toEdge) {
        if (orbit != null && orbit.standing() == VesselStanding.Standing.ORBIT) {
            return new PilotRow("hud.void_reclaimer.pilot.black_hole_orbit", new Object[] {radii(orbit.periapsis()), lap(orbit.lap())}, false);
        }
        if (orbit != null && orbit.standing() == VesselStanding.Standing.HELD) {
            // Held inside the inner band, its hull blocks break all the same: red.
            return new PilotRow("hud.void_reclaimer.pilot.black_hole_held", new Object[] {toEdge}, !(orbit.depth() > orbit.innerBand()));
        }
        if (orbit != null && orbit.dips()) {
            return new PilotRow("hud.void_reclaimer.pilot.black_hole_falling", new Object[] {radii(orbit.periapsis())}, true);
        }
        String key = near > 1 ? "hud.void_reclaimer.pilot.black_hole_close" : "hud.void_reclaimer.pilot.black_hole";
        return new PilotRow(key, new Object[] {toEdge}, near > 1);
    }

    /** A distance in edge radii, as the row shows it: one decimal. */
    static String radii(double r) {
        return String.format(Locale.ROOT, "%.1f", r);
    }

    /** A lap as the row shows it: whole seconds under 100 s, else minutes to one decimal. */
    static Component lap(double seconds) {
        return seconds < 99.5 ? Component.translatable("hud.void_reclaimer.pilot.lap_seconds", Math.round(seconds))
                : Component.translatable("hud.void_reclaimer.pilot.lap_minutes", String.format(Locale.ROOT, "%.1f", seconds / 60.0));
    }

    /**
     * The row for a body {@code distance} blocks from a black hole's middle with no inner band to warn of: the pilot's, which warns of the
     * band from the vessel's standing ({@link #pilotRow}). {@link #state(double, double, double, double, double)} with a band of 0.
     */
    static int state(double distance, double edge, double reach, double noReturn) {
        return state(distance, edge, 0.0, reach, noReturn);
    }

    /**
     * The row for a body {@code distance} blocks from a black hole's middle: 0 out of its {@code reach} (or none near, an edge of 0), 1 in
     * it, 2 at or inside the body's point of no return {@code noReturn}, 3 inside the inner band, {@code band} blocks out, where its parts
     * wear (0 where none wear), as {@code space/OrbitMath.depth} has it: the band's outer side itself wears nothing. The band wins over the
     * point of no return wherever both hold: the wear is what is happening to the body now and no other row says it, and a body whose point
     * lies outside the band was told it was past it on the way in, so the row keeps its red and its distance to the edge ({@link #forms}
     * keeps the distance to the point too, while the body is outside it).
     */
    static int state(double distance, double edge, double band, double reach, double noReturn) {
        if (edge <= 0.0 || distance > reach) {
            return 0;
        }
        if (inBand(distance, band)) {
            return 3;
        }
        return distance <= noReturn ? 2 : 1;
    }
}
