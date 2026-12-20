package com.voidreclaimer.discovery.comet;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The pure rules of a comet's head ({@link CometDiscovery}): its shape, its ice, and when it forms. Config-free and unit-tested
 * ({@code CometHeadTest}).
 */
public final class CometHead {
    /** How far each of a head's three axes may stray from its radius, as a share of it. */
    static final double STRETCH = 0.2;
    /** About one block in this many is blue ice, the rest packed ice. */
    static final int BLUE_ONE_IN = 4;
    /** A head never forms with a player this many blocks or fewer outside its reach, so it is never made round someone. */
    static final double CLEAR = 3.0;
    private static final long SALT = 0xC0_3E7_4EADL;

    private CometHead() {}

    /** How far from its middle block, along any axis, a head of {@code radius} reaches at most. */
    public static int reach(double radius) {
        return (int) Math.ceil(radius * (1 + STRETCH));
    }

    /**
     * The blocks of a head of {@code radius}, as offsets from its middle block: a rough ball, each of its three axes {@code radius} times
     * 0.8 to 1.2 by {@code seed}, so two heads of one seed are the same and every block lies within {@link #reach}. Never empty.
     */
    public static List<BlockPos> blob(double radius, long seed) {
        Random random = new Random(seed ^ SALT);
        double a = radius * (1 - STRETCH + random.nextDouble() * 2 * STRETCH);
        double b = radius * (1 - STRETCH + random.nextDouble() * 2 * STRETCH);
        double c = radius * (1 - STRETCH + random.nextDouble() * 2 * STRETCH);
        int reach = reach(radius);
        List<BlockPos> out = new ArrayList<>();
        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    double sum = (x * x) / (a * a) + (y * y) / (b * b) + (z * z) / (c * c);
                    if (sum <= 1.0) {
                        out.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return out;
    }

    /** Whether the block at {@code offset} of a head of {@code seed} is blue ice (about one in {@link #BLUE_ONE_IN}); else packed ice. */
    public static boolean blue(BlockPos offset, long seed) {
        long z = seed ^ SALT ^ offset.asLong() * 0x9E37_79B9_7F4A_7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D0_49BB_1331_11EBL;
        z = z ^ (z >>> 31);
        return Math.floorMod(z, BLUE_ONE_IN) == 0;
    }

    /**
     * Whether a head of {@code radius} forms at {@code point} now: one of the players who may see the comet ({@code eligible}) is within
     * {@code approach} of it, and no player at all ({@code everyone}) is within its reach plus {@link #CLEAR}, where it would be made round
     * them; then it waits for the path to move on a little.
     */
    public static boolean forms(Vec3 point, List<Vec3> eligible, List<Vec3> everyone, double approach, double radius) {
        double clear = reach(radius) + CLEAR;
        for (Vec3 player : everyone) {
            if (player.distanceToSqr(point) <= clear * clear) {
                return false;
            }
        }
        for (Vec3 player : eligible) {
            if (player.distanceToSqr(point) <= approach * approach) {
                return true;
            }
        }
        return false;
    }

    /** Whether a head left at {@code head} when its comet's time is over stays, as a drifting rock: a player is within {@code keepWithin}. */
    public static boolean stays(Vec3 head, List<Vec3> everyone, double keepWithin) {
        for (Vec3 player : everyone) {
            if (player.distanceToSqr(head) <= keepWithin * keepWithin) {
                return true;
            }
        }
        return false;
    }
}
