package com.voidreclaimer.ship.jump;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What a jump of a player's vessel to a place would meet right now, with nothing started (row {@code n1120w-debug-jumpcheck}; {@code debug
 * jumpcheck}, {@link Jumps#check}): the fact behind every rule of {@link JumpRules}, whether each is broken, what a pilot's start would say,
 * how much of the far end is loaded, the spot a jump would land at and how far that is from the place, and the loose things inside the
 * hull that would be moved with it. The read is gathered by {@link Jumps#check}; this record only says it, so it is pure.
 *
 * @param player    who is asked, by name
 * @param asked     the place's name as typed
 * @param vessel    the vessel they are aboard ("Vessel name"), or null when they are aboard none
 * @param seated    they sit at its Helm: a start is made only from there
 * @param target    the place they know by that name, or null when they know none
 * @param facts     what the vessel and the place meet; null without a vessel or a place
 * @param farEnd    the chunks round the place; null when not looked at (no vessel, no place, or the place is in another level)
 * @param landing   where the vessel would land; null when not looked at, as {@code farEnd}
 * @param riders    the names of the loose things a jump would move itself (at most {@link #MOST_RIDERS}); {@code ridersTotal} counts them all
 */
public record JumpCheck(String player, String asked, @Nullable String vessel, boolean seated, @Nullable Target target, @Nullable JumpRules.Facts facts,
                        @Nullable FarEnd farEnd, @Nullable Landing landing, List<String> riders, int ridersTotal) {
    /** How many riders are named; the rest are counted. */
    public static final int MOST_RIDERS = 8;

    /** The place asked for. */
    public record Target(String name, String kind, ResourceKey<Level> dimension, Vec3 at) {}

    /** The chunks a spool would hold round the place: {@code radius} each way, so {@code total} are asked for, {@code loaded} of them loaded now. */
    public record FarEnd(int chunkX, int chunkZ, int radius, int loaded, int total) {}

    /** The spot a jump would land at now ({@code spot} null when none is found), {@code reach} blocks round the place at most, and what it costs there. */
    public record Landing(@Nullable Vec3 spot, double reach, double offPlace, long cost) {}

    /**
     * What a pilot's start would say now, first to last: not seated, no place known by that name, then every rule {@link JumpRules} breaks.
     * Empty when the start would spool. An addon's {@code ShipJumpEvent.Pre} is not asked by a dry run, so it may still refuse.
     */
    public List<JumpRefusal> refusals() {
        List<JumpRefusal> out = new ArrayList<>();
        if (!seated) {
            out.add(JumpRefusal.NOT_SEATED);
        }
        if (target == null) {
            out.add(JumpRefusal.UNKNOWN_PLACE);
        }
        if (facts != null) {
            out.addAll(JumpRules.broken(facts));
        }
        return out;
    }

    /** The lines {@code debug jumpcheck} says. */
    public List<String> lines() {
        List<String> out = new ArrayList<>();
        out.add(player + " -> " + (target == null ? asked : target.name() + " (" + target.kind() + ", " + where(target) + ")")
                + ": a dry run, nothing is spooled or paid");
        out.add(vessel == null ? "vessel: none, " + player + " is aboard no vessel"
                : "vessel: " + vessel + (seated ? ", seated at its Helm" : ", " + player + " is aboard but not seated at its Helm"));
        if (target == null) {
            out.add("place: " + player + " knows none named " + asked);
        }
        if (facts != null) {
            out.add("rules, in the order a start asks them:");
            for (JumpRefusal rule : JumpRules.RULES) {
                out.add("  " + rule.key() + ": " + fact(rule, facts) + (JumpRules.breaks(rule, facts) ? " -> BROKEN" : " -> ok"));
            }
        }
        List<JumpRefusal> refusals = refusals();
        out.add(refusals.isEmpty() ? "a pilot's start now: would spool"
                : "a pilot's start now: refused " + refusals.get(0).key() + (refusals.size() > 1 ? " (also: " + keys(refusals.subList(1, refusals.size())) + ")" : ""));
        out.add(farEnd == null ? "far end: not looked at (" + whyNot() + ")"
                : String.format(Locale.ROOT, "far end: chunk %d %d, %d each way: %d of %d chunks loaded now%s", farEnd.chunkX(), farEnd.chunkZ(), farEnd.radius(),
                        farEnd.loaded(), farEnd.total(), farEnd.loaded() < farEnd.total() ? " (a spool loads and holds them first)" : ""));
        out.add(landing == null ? "landing: not looked at (" + whyNot() + ")" : landingLine());
        if (vessel != null) {
            out.add("riders: " + ridersTotal + (ridersTotal == 1 ? " loose thing" : " loose things") + " would be moved with it"
                    + (riders.isEmpty() ? "" : ": " + String.join(", ", riders) + (ridersTotal > riders.size() ? ", and " + (ridersTotal - riders.size()) + " more" : "")));
        }
        out.add("not asked: an addon's ShipJumpEvent.Pre, which may still refuse");
        return out;
    }

    private String landingLine() {
        if (landing.spot() == null) {
            return String.format(Locale.ROOT, "landing: no clear spot in the loaded chunks within %.0f blocks of the place%s", landing.reach(),
                    farEnd != null && farEnd.loaded() < farEnd.total() ? " (only some of the far end is loaded: a spool loads the rest and looks again)" : "");
        }
        Vec3 spot = landing.spot();
        return String.format(Locale.ROOT, "landing: %.1f %.1f %.1f, %s, costs %s", spot.x, spot.y, spot.z,
                landing.offPlace() == 0.0 ? "the place itself" : String.format(Locale.ROOT, "%.1f blocks off the place", landing.offPlace()), cost(landing.cost()));
    }

    private String whyNot() {
        return target == null ? "no place" : vessel == null ? "no vessel" : "the place is in another level";
    }

    private static String where(Target target) {
        return String.format(Locale.ROOT, "%s %.1f %.1f %.1f", target.dimension().location(), target.at().x, target.at().y, target.at().z);
    }

    private static String keys(List<JumpRefusal> refusals) {
        return String.join(", ", refusals.stream().map(JumpRefusal::key).toList());
    }

    private static String cost(long fe) {
        return fe == Long.MAX_VALUE ? "more than any drive holds (its mass is not known yet)" : fe + " FE";
    }

    /** The fact a rule reads, in words. */
    static String fact(JumpRefusal rule, JumpRules.Facts facts) {
        return switch (rule) {
            case NOT_DEEP_SPACE -> "in deep space: " + yes(facts.deepSpace());
            case NO_DRIVE -> "jump drives aboard: " + facts.drives();
            case SPOOLING -> "spooling already: " + yes(facts.spooling());
            case RESTING -> "resting after a cancel: " + yes(facts.resting());
            case CATCHING_UP -> "woke behind, an orbit catch-up not done yet: " + yes(facts.behind());
            case OTHER_DIMENSION -> "the place is in this level: " + yes(facts.sameLevel());
            case TOO_FAR -> String.format(Locale.ROOT, "%.0f blocks off, the range is %.0f", facts.distance(), facts.range());
            case HOLDING -> "holding or held by a clamp or a tug: " + yes(facts.holding());
            case TIED -> "a joint aboard ends on the world or on a hull not loaded: " + yes(facts.tied());
            case TOO_LONG -> "reaches past the chunks a jump holds loaded round its far end: " + yes(facts.tooLong());
            case IN_PULL -> "the vessel is in a black hole's pull: " + yes(facts.inPull());
            case TARGET_IN_PULL -> "the place is in a black hole's pull: " + yes(facts.targetInPull());
            case NOT_CHARGED -> "the drives hold " + facts.stored() + " FE, a jump costs " + cost(facts.cost());
            case STATION -> "a station would go along, or is the vessel (a pilot is asked first): " + yes(facts.station());
            default -> throw new IllegalArgumentException(rule + " is no rule of a jump's start");
        };
    }

    private static String yes(boolean fact) {
        return fact ? "yes" : "no";
    }
}
