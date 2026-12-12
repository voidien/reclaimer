package com.voidreclaimer.client.hud;

import com.voidreclaimer.space.OrbitPlot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * What the Orbital Computer's readout says (docs/design/plans.md, "The Orbital Computer", PR (3); the owner's answers {@code n1211b-orb-*}):
 * from {@link OrbitPlot.Readout}, its rows in order, each as its forms widest first ({@link HudPiece#fitted} shows the first that fits):
 * the speed against a circle's here, a body's top speed here (n1211w-idea-orbit-top-readout), the closest and farthest passes from the edge with the lap's time, the speed to add for a circle and
 * which way, and, red, a warning when the path dips to the point of no return. Pure, so {@code OrbitalComputerLinesTest} checks it.
 */
public final class OrbitalComputerLines {
    /** Under this many blocks a second to add, the orbit is a circle already. */
    public static final double CIRCLE_WITHIN = 0.05;
    /** A lap this long or longer is said in minutes. */
    private static final double MINUTES_FROM = 600.0;

    private OrbitalComputerLines() {}

    /** The panel's title, "ORBITAL COMPUTER", and its short form. */
    public static List<Component> title() {
        return title(false);
    }

    /** {@link #title()}, or, reading a ridden vessel's orbit ({@code ship}), "ORBITAL COMPUTER: VESSEL" and its short form. */
    public static List<Component> title(boolean ship) {
        String key = ship ? "hud.void_reclaimer.orbital.title_ship" : "hud.void_reclaimer.orbital.title";
        return List.of(Component.translatable(key), Component.translatable(key + ".short"));
    }

    /** The rows in reading order, top first. {@code burnTime} false for a ship, whose thrust is not modelled. */
    public static List<List<Component>> rows(OrbitPlot.Readout readout, boolean burnTime) {
        return rows(readout, burnTime, false);
    }

    /** {@link #rows(OrbitPlot.Readout, boolean)}, a path that does not come round saying it falls in when {@code fallsIn} ({@link #fallsIn}). */
    public static List<List<Component>> rows(OrbitPlot.Readout readout, boolean burnTime, boolean fallsIn) {
        return rows(readout, burnTime, fallsIn, false);
    }

    /** {@link #rows(OrbitPlot.Readout, boolean, boolean)}, its passes measured off a big rock rather than a black hole's edge when {@code aroundRock}. */
    public static List<List<Component>> rows(OrbitPlot.Readout readout, boolean burnTime, boolean fallsIn, boolean aroundRock) {
        return rows(readout, burnTime, fallsIn, aroundRock, Double.NaN);
    }

    /**
     * {@link #rows(OrbitPlot.Readout, boolean, boolean, boolean)}, with a row under the speeds giving {@code top}, the body's top speed here
     * in blocks a second (a big rock's field raises it: rock-orbit lever A), so whether a circle is in reach shows at a glance; none when
     * {@code top} is NaN (a vessel's, whose top is not modelled) or not above zero.
     */
    public static List<List<Component>> rows(OrbitPlot.Readout readout, boolean burnTime, boolean fallsIn, boolean aroundRock, double top) {
        List<List<Component>> rows = new ArrayList<>(5);
        String speed = tenths(readout.speed());
        String circle = tenths(readout.circleSpeed());
        rows.add(forms("speed", speed, circle));
        if (top > 0.0) {
            rows.add(forms("top", tenths(top)));
        }
        rows.add(passes(readout, fallsIn, aroundRock));
        rows.add(burn(readout.burn(), burnTime));
        return rows;
    }

    /**
     * The red row's forms, each marked ■ as the warning band's red rows are ({@link BlackHoleHudLine#marked}), or none: the path meets the
     * edge, or dips to the point of no return.
     */
    public static List<Component> warning(OrbitPlot.Readout readout) {
        return warning(readout, false);
    }

    /** {@link #warning(OrbitPlot.Readout)}, the path meeting a big rock rather than an edge when {@code aroundRock}: a rock has no point of no return. */
    public static List<Component> warning(OrbitPlot.Readout readout, boolean aroundRock) {
        if (readout.closest() < 0) {
            return marked(forms(aroundRock ? "meets_rock" : "meets_edge"));
        }
        return readout.dipsNoReturn() ? marked(forms("no_return")) : List.of();
    }

    private static List<Component> marked(List<Component> forms) {
        return forms.stream().map(form -> BlackHoleHudLine.marked(2, form)).toList();
    }

    static List<Component> passes(OrbitPlot.Readout readout, boolean fallsIn, boolean aroundRock) {
        String closest = PilotHudLayer.compact(Math.max(0.0, readout.closest()));
        String rock = aroundRock ? "_rock" : "";
        // A path with no far point (it does not come round: its farthest is infinite) names only its closest; a farthest under the
        // surface reads 0, as the closest does (orbit-passes-finite: "0-InfinityM b" and "0 TO -46 b" were seen in a client).
        boolean farKnown = Double.isFinite(readout.farthest());
        String farthest = PilotHudLayer.compact(Math.max(0.0, readout.farthest()));
        if (!readout.returns() && fallsIn) {
            return farKnown ? forms("falls" + rock, closest, farthest) : forms("falls_straight" + rock, closest);
        }
        if (!readout.returns()) {
            return forms("passes_away" + rock, closest);
        }
        return forms("passes" + rock, closest, farthest, lap(readout.lap()));
    }

    static List<Component> burn(OrbitPlot.Burn burn, boolean burnTime) {
        if (burn.size() < CIRCLE_WITHIN) {
            return forms("circle");
        }
        Component way = Component.translatable("hud.void_reclaimer.orbital.way." + way(burn));
        String size = tenths(burn.size());
        if (burnTime && Double.isFinite(burn.seconds())) {
            return forms("burn_time", size, way, burnTime(burn.seconds()));
        }
        return forms("burn", size, way);
    }

    /**
     * Whether a path that does not come round ends at the edge rather than out of the reach: one that never meets the edge leaves; one
     * that does falls in, unless it is heading out ({@code outbound}) and its farthest pass lies past the reach ({@code reachOff} blocks
     * off the edge), so it leaves first. A body at rest falls in.
     */
    static boolean fallsIn(OrbitPlot.Readout readout, boolean outbound, double reachOff) {
        if (readout.returns() || readout.closest() > 0.0) {
            return false;
        }
        return !(outbound && readout.farthest() > reachOff);
    }

    /** Which way the burn mostly goes: prograde or retrograde along the way round, else out or in along the line from the middle. */
    static String way(OrbitPlot.Burn burn) {
        if (Math.abs(burn.prograde()) >= Math.abs(burn.radial())) {
            return burn.prograde() >= 0 ? "prograde" : "retrograde";
        }
        return burn.radial() >= 0 ? "out" : "in";
    }

    /** A burn's time, rounded up so a burn that long is enough: whole seconds, at least 1, or whole minutes from ten minutes on. */
    static Component burnTime(double seconds) {
        if (seconds >= MINUTES_FROM) {
            return Component.translatable("hud.void_reclaimer.orbital.minutes", (long) Math.ceil(seconds / 60.0));
        }
        return Component.translatable("hud.void_reclaimer.orbital.seconds", burnSeconds(seconds));
    }

    /** A burn's whole seconds, rounded up, at least 1: the panel's burn row and the burn mark's label say the same. */
    public static long burnSeconds(double seconds) {
        return Math.max(1, (long) Math.ceil(seconds));
    }

    /** A time: whole seconds, or whole minutes from ten minutes on. */
    static Component lap(double seconds) {
        if (seconds >= MINUTES_FROM) {
            return Component.translatable("hud.void_reclaimer.orbital.minutes", Math.round(seconds / 60.0));
        }
        return Component.translatable("hud.void_reclaimer.orbital.seconds", Math.max(1, Math.round(seconds)));
    }

    static String tenths(double value) {
        return value >= 100 ? PilotHudLayer.compact(value) : String.format(Locale.ROOT, "%.1f", value);
    }

    /** The row's forms under {@code hud.void_reclaimer.orbital.<name>}: the full one, {@code .mid} and {@code .short}. */
    private static List<Component> forms(String name, Object... args) {
        String key = "hud.void_reclaimer.orbital." + name;
        return List.of(Component.translatable(key, args), Component.translatable(key + ".mid", args), Component.translatable(key + ".short", args));
    }
}
