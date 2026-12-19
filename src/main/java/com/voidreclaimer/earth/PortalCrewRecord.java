package com.voidreclaimer.earth;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * The last few ship crossings of an Atmospheric Portal, as {@code debug portal crew} reads them (idea n1201d-portal-crew-readout): each crew
 * member's spot and look in the ship's own frame just before the crossing and once the far side's settle has turned it with the hull, and by
 * what it was aboard (held in the ship's frame, tracked by Sable, seated at its Helm). Kept in memory only, for the session ({@link PortalCrew}
 * fills it and clears it as the server stops); nothing here is saved or sent. Pure, so its sums and lines are unit tested.
 *
 * <p>Spots are offsets from the hull's centre of mass, along its blocks as they lay before the crossing (the far side's quarter turns of the
 * blocks taken back out), so a crew member that kept its place aboard reads the same before and after.
 */
public final class PortalCrewRecord {
    /** How many crossings are kept, newest first. */
    public static final int KEPT = 8;

    /** A point or a direction in the ship's frame. */
    public record Vec(double x, double y, double z) {
        double distanceTo(Vec other) {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /** The angle between two directions, in degrees; NaN when either has no length. */
        double degreesTo(Vec other) {
            double a = Math.sqrt(x * x + y * y + z * z), b = Math.sqrt(other.x * other.x + other.y * other.y + other.z * other.z);
            if (a < 1e-9 || b < 1e-9) {
                return Double.NaN;
            }
            double cos = (x * other.x + y * other.y + z * other.z) / (a * b);
            return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cos))));
        }

        String text() {
            return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", x, y, z);
        }

        /** A ship-frame offset turned back by {@code quarterTurns} quarter turns about up, as the far side turned the blocks (the inverse of {@code ShipPortalTravel.turnLocal}). */
        public Vec turnedBack(int quarterTurns) {
            return switch (Math.floorMod(quarterTurns, 4)) {
                case 1 -> new Vec(-z, y, x);
                case 2 -> new Vec(-x, y, -z);
                case 3 -> new Vec(z, y, -x);
                default -> this;
            };
        }
    }

    /** How a crew member was aboard: any of the three, or none (crew by something else, such as standing on it as it was tracked a tick before). */
    public record Ways(boolean held, boolean tracked, boolean seated) {
        String text() {
            List<String> ways = new ArrayList<>(3);
            if (held) {
                ways.add("held");
            }
            if (tracked) {
                ways.add("tracked by Sable");
            }
            if (seated) {
                ways.add("seated");
            }
            return ways.isEmpty() ? "neither held nor tracked" : String.join(" + ", ways);
        }
    }

    /** One crew member: before the crossing, and after the settle (null until then, or for good with {@link #missing} saying why). */
    public static final class Member {
        final String name;
        final Vec before;
        final Vec lookBefore;
        final Ways waysBefore;
        Vec after;
        Vec lookAfter;
        Ways waysAfter;
        String missing;

        public Member(String name, Vec before, Vec lookBefore, Ways waysBefore) {
            this.name = name;
            this.before = before;
            this.lookBefore = lookBefore;
            this.waysBefore = waysBefore;
        }

        /** Where the settle left it, in the arrived ship's frame turned back to the blocks' old lie. */
        public void after(Vec spot, Vec look, Ways ways) {
            this.after = spot;
            this.lookAfter = look;
            this.waysAfter = ways;
        }

        /** Why there is no after (gone from the level, the ship never settled). */
        public void missing(String why) {
            this.missing = why;
        }

        /** Whether it was held in the ship's frame as it crossed. */
        public boolean heldBefore() {
            return waysBefore.held();
        }

        /** How far it moved in the ship's frame across the crossing; NaN with no after. */
        public double moved() {
            return after == null ? Double.NaN : before.distanceTo(after);
        }

        /** How far its look turned in the ship's frame across the crossing, in degrees; NaN with no after. */
        public double turned() {
            return lookAfter == null ? Double.NaN : lookBefore.degreesTo(lookAfter);
        }
    }

    /** One crossing: the ship, the way it went, the far side's quarter turns of its blocks and its crew. */
    public static final class Crossing {
        final String ship;
        final String from;
        final String to;
        final long gameTime;
        final int quarterTurns;
        final List<Member> crew;
        String settle = "waiting for the far side's settle";

        public Crossing(String ship, String from, String to, long gameTime, int quarterTurns, List<Member> crew) {
            this.ship = ship;
            this.from = from;
            this.to = to;
            this.gameTime = gameTime;
            this.quarterTurns = quarterTurns;
            this.crew = List.copyOf(crew);
        }

        public String ship() {
            return ship;
        }

        public List<Member> crew() {
            return crew;
        }

        /** How the far side's settle has gone so far: {@code "settled"}, why it never came, or still waiting for it. */
        public String settle() {
            return settle;
        }

        /** How the far side's settle went: {@code "settled"} once the crew's after is in, or why it never came. */
        public void settled(String how) {
            this.settle = how;
            if (!"settled".equals(how)) {
                for (Member member : crew) {
                    if (member.after == null && member.missing == null) {
                        member.missing = how;
                    }
                }
            }
        }
    }

    private final Deque<Crossing> kept = new ArrayDeque<>();

    /** Keeps {@code crossing} as the newest, dropping the oldest past {@link #KEPT}. */
    public synchronized void add(Crossing crossing) {
        kept.addFirst(crossing);
        while (kept.size() > KEPT) {
            kept.removeLast();
        }
    }

    /** The kept crossings, newest first. */
    public synchronized List<Crossing> newestFirst() {
        return List.copyOf(kept);
    }

    public synchronized void clear() {
        kept.clear();
    }

    /** The readout of the newest {@code count} crossings. */
    public static List<String> lines(List<Crossing> crossings, int count) {
        List<String> lines = new ArrayList<>();
        if (crossings.isEmpty()) {
            lines.add("No ship has crossed an Atmospheric Portal this session (the last " + KEPT + " are kept, in memory only).");
            return lines;
        }
        lines.add("Spots are in the ship's frame, from its centre of mass, along its blocks as they lay before the crossing; the look is"
                + " the angle it turned in that frame.");
        for (Crossing crossing : crossings.subList(0, Math.min(count, crossings.size()))) {
            lines.add(String.format(Locale.ROOT, "%s, %s -> %s at game tick %d, blocks laid %d quarter turn(s) round; %s; %d crew",
                    crossing.ship, crossing.from, crossing.to, crossing.gameTime, crossing.quarterTurns, crossing.settle, crossing.crew.size()));
            for (Member member : crossing.crew) {
                lines.add(line(member));
            }
        }
        return lines;
    }

    static String line(Member member) {
        String before = member.before.text() + " " + member.waysBefore.text();
        if (member.after == null) {
            return "  " + member.name + ": " + before + " -> no after: " + (member.missing == null ? "waiting for the settle" : member.missing);
        }
        double turned = member.turned();
        return String.format(Locale.ROOT, "  %s: %s -> %s %s: moved %.2f blocks, look turned %s", member.name, before, member.after.text(),
                member.waysAfter.text(), member.moved(), Double.isNaN(turned) ? "(no look)" : String.format(Locale.ROOT, "%.1f°", turned));
    }
}
