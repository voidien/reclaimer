package com.voidreclaimer.helper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * What a held Helper Drone item shows in the world (pure): each linked block with the word for what it is, the legs of the route between
 * them, and where a drone is flying in its current phase.
 */
public final class LinkMarks {
    private LinkMarks() {}

    /** A linked block and the lang key of its label. */
    public record Mark(BlockPos pos, String key) {}

    /** A leg of the route, from one linked block to the next. */
    public record Leg(BlockPos from, BlockPos to) {}

    /** The blocks a miner looks through for rock, both corners included. */
    public record Reach(BlockPos min, BlockPos max) {}

    private static final String KEY = "hud.void_reclaimer.helper.link.";

    /**
     * Where a miner at this mine point looks for rock: the cube of {@code radius} blocks each way (i164, 2026-11-12). The drone's own
     * search walks it and the held item draws it, so the outline is what the drone will take.
     */
    public static Reach mineReach(BlockPos mine, int radius) {
        return new Reach(mine.offset(-radius, -radius, -radius), mine.offset(radius, radius, radius));
    }

    /** Every linked block, in the order the drone works them: where it takes from, then where it brings to. */
    public static List<Mark> marks(HelperLinks links) {
        List<Mark> marks = new ArrayList<>(3);
        links.source().ifPresent(pos -> marks.add(new Mark(pos, KEY + "source")));
        links.mine().ifPresent(pos -> marks.add(new Mark(pos, KEY + "mine")));
        links.collect().ifPresent(pos -> marks.add(new Mark(pos, KEY + "collect")));
        links.repair().ifPresent(pos -> marks.add(new Mark(pos, KEY + "repair")));
        links.watch().ifPresent(pos -> marks.add(new Mark(pos, KEY + "watch")));
        links.destination().ifPresent(pos -> marks.add(new Mark(pos, KEY + "destination")));
        return marks;
    }

    /**
     * The route the drone flies between its links: from its source or mine point to its destination. A collector brings its dust to its
     * owner, who moves, so its route has no leg; a half-linked drone has none either.
     */
    public static List<Leg> legs(HelperLinks links) {
        if (links.collecting() || links.repairing() || links.watching()) {
            return List.of();
        }
        Optional<BlockPos> from = links.source().or(links::mine);
        if (from.isEmpty() || links.destination().isEmpty()) {
            return List.of();
        }
        return List.of(new Leg(from.get(), links.destination().get()));
    }

    /**
     * The last word of the lang key for the line a click on a drone says about its job ({@code message.void_reclaimer.helper.status.*}): the
     * phase of the job its links name. A repair drone's phase has words of its own, {@code repair_} and the phase, since its ferry phase stays
     * idle and read "Idle: set both links" (2026-11-19).
     */
    public static String phaseWord(HelperLinks links, Ferry.Phase ferry, Mining.Phase mining, Collecting.Phase collecting, Repairing.Phase repairing) {
        return phaseWord(links, ferry, mining, collecting, repairing, Watching.Phase.IDLE);
    }

    /** As the five-phase one, with the watch job's phase too: a watch drone's words are {@code watch_} and its phase. */
    public static String phaseWord(HelperLinks links, Ferry.Phase ferry, Mining.Phase mining, Collecting.Phase collecting, Repairing.Phase repairing,
                                   Watching.Phase watching) {
        Enum<?> phase = links.watching() ? watching : links.repairing() ? repairing : links.collecting() ? collecting : links.mining() ? mining : ferry;
        if (links.collecting() && links.destination().isPresent() && collecting == Collecting.Phase.TO_OWNER) {
            // A collector with a Dust Tank brings its dust there, not to its owner (row n1221b-drone-tank-link).
            return "to_tank";
        }
        String word = phase.name().toLowerCase(java.util.Locale.ROOT);
        return links.watching() ? "watch_" + word : links.repairing() ? "repair_" + word : word;
    }

    /**
     * The linked block a drone is flying to in its current phase, or empty when it is idle, waiting or at work. A miner flying to rock
     * shows its mine point: the rock it chose is near it, and only the server knows which.
     */
    public static Optional<BlockPos> heading(HelperLinks links, Ferry.Phase ferry, Mining.Phase mining, Collecting.Phase collecting) {
        return heading(links, ferry, mining, collecting, Repairing.Phase.IDLE);
    }

    /** As the four-phase one, with the repair job's phase too (block wear PR 7): a repair drone flying to its pad shows the pad. */
    public static Optional<BlockPos> heading(HelperLinks links, Ferry.Phase ferry, Mining.Phase mining, Collecting.Phase collecting, Repairing.Phase repairing) {
        return heading(links, ferry, mining, collecting, repairing, Watching.Phase.IDLE);
    }

    /** As the five-phase one, with the watch job's phase too: a watch drone flying to its pad shows the pad. */
    public static Optional<BlockPos> heading(HelperLinks links, Ferry.Phase ferry, Mining.Phase mining, Collecting.Phase collecting, Repairing.Phase repairing,
                                             Watching.Phase watching) {
        if (links.watching()) {
            return watching == Watching.Phase.TO_PAD ? links.watch() : Optional.empty();
        }
        if (links.repairing()) {
            return repairing == Repairing.Phase.TO_PAD ? links.repair() : Optional.empty();
        }
        if (links.collecting()) {
            return collecting == Collecting.Phase.TO_POINT ? links.collect()
                    : collecting == Collecting.Phase.TO_OWNER ? links.destination() : Optional.empty();
        }
        if (links.mining()) {
            return switch (mining) {
                case TO_ROCK -> links.mine();
                case TO_DESTINATION -> links.destination();
                default -> Optional.empty();
            };
        }
        return switch (ferry) {
            case TO_SOURCE -> links.source();
            case TO_DESTINATION -> links.destination();
            default -> Optional.empty();
        };
    }
}
