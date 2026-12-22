package com.voidreclaimer.station;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * The rules of a Repair Bay's hold (crash plan PR 7, bay-hold), pure so they are unit tested ({@code BayHoldRulesTest}): which vessel is
 * wholly inside the bay's box, which one it holds, and when a pilot's thrust lets it go. The level side is {@link BayHolds}.
 */
public final class BayHoldRules {
    /** How far a hull's box may stand past the bay's box and still count as inside: the rounding of a pose, not a block. */
    static final double SLACK = 0.01;

    private BayHoldRules() {}

    /** The whole box the frame closes, the frame's own cells included, in the world. */
    public static AABB box(BayShape.Box box) {
        BlockPos min = box.min();
        BlockPos max = box.max();
        return new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
    }

    /** Whether {@code hull} (a vessel's box in the world now) lies wholly inside {@code bay}. */
    public static boolean inside(AABB bay, AABB hull) {
        return hull.minX >= bay.minX - SLACK && hull.minY >= bay.minY - SLACK && hull.minZ >= bay.minZ - SLACK
                && hull.maxX <= bay.maxX + SLACK && hull.maxY <= bay.maxY + SLACK && hull.maxZ <= bay.maxZ + SLACK;
    }

    /** What a bay with a formed frame is doing with the vessels round it. */
    public enum Kind {
        /** No vessel wholly inside. */
        EMPTY,
        /** One vessel wholly inside, held still. */
        HOLDING,
        /** Two or more wholly inside: none is held. */
        CROWDED,
        /** The one vessel inside was let go and is not held again until it has left the box. */
        LET_GO
    }

    /**
     * What the bay does: {@code kind}, the vessel it holds (null unless {@link Kind#HOLDING}), and the vessels it let go that are still
     * inside (one that has left is forgotten, so it is held again when it comes back).
     */
    public record Verdict(Kind kind, @Nullable UUID held, Set<UUID> letGo) {}

    /** {@link #judge(List, Set, Set)} with no vessel too fast. */
    public static Verdict judge(List<UUID> inside, Set<UUID> letGo) {
        return judge(inside, letGo, Set.of());
    }

    /** Whether a vessel moving at {@code speed} blocks a second may be taken hold of, the most being {@code most}. */
    public static boolean slowEnough(double speed, double most) {
        return speed <= most;
    }

    /** A speed as the bay's use line has it: "7", or "7.5" when it is no whole number. */
    public static String speedWords(double speed) {
        return String.format(java.util.Locale.ROOT, speed == Math.rint(speed) ? "%.0f" : "%.1f", speed);
    }

    /**
     * Judges a bay with a formed frame from the vessels {@code inside} it wholly now and those it {@code letGo} before: exactly one inside is
     * held, unless it was let go and has not left since, or it is in {@code tooFast} (moving faster than a bay takes: not held until it
     * slows, and the bay reads empty); two or more inside are a crowd, and none is held.
     */
    public static Verdict judge(List<UUID> inside, Set<UUID> letGo, Set<UUID> tooFast) {
        Set<UUID> stillLetGo = new HashSet<>(letGo);
        stillLetGo.retainAll(inside);
        if (inside.isEmpty()) {
            return new Verdict(Kind.EMPTY, null, stillLetGo);
        }
        if (inside.size() > 1) {
            return new Verdict(Kind.CROWDED, null, stillLetGo);
        }
        UUID one = inside.get(0);
        if (stillLetGo.contains(one)) {
            return new Verdict(Kind.LET_GO, null, stillLetGo);
        }
        return tooFast.contains(one) ? new Verdict(Kind.EMPTY, null, stillLetGo) : new Verdict(Kind.HOLDING, one, stillLetGo);
    }

    /** The ticks in a row the held vessel's flyer has asked to move, after a tick that {@code asked} or not: any tick without resets it. */
    public static int pushTicks(int before, boolean asked) {
        return asked ? before + 1 : 0;
    }

    /** Whether {@code ticks} in a row of asking let the vessel go: {@code needed} of them, so a stray tap of a key does not. */
    public static boolean letsGo(int ticks, int needed) {
        return ticks >= Math.max(1, needed);
    }
}
