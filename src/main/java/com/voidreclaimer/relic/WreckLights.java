package com.voidreclaimer.relic;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Which wrecks keep a few working lights, and where they hang: about one wreck in four ({@code relics.litShare}), picked from the wreck's
 * own seed so every chunk of it agrees, with two to five lights in the empty cells against its outside. Config-free, so a unit test reads it.
 */
public final class WreckLights {
    /** The kinds of light, by index into {@link Relics}' light blocks: a nav light's blink, emergency red, and sparks. */
    public static final int KINDS = 3;
    static final int FEWEST = 2;
    static final int MOST = 5;
    /** Keeps this pick apart from the design's own use of the seed. */
    private static final long SALT = 0x11A7_5EEDL;

    /** One light: where it hangs and which kind it is. */
    public record Light(BlockPos at, int kind) {}

    private WreckLights() {}

    /** Whether the wreck of {@code seed} keeps lights, when {@code share} of wrecks do. */
    public static boolean lit(long seed, double share) {
        return share > 0 && new SplittableRandom(seed ^ SALT).nextDouble() < share;
    }

    /**
     * The lights of a lit wreck: each in an empty cell (none of {@code taken}) beside one of its {@code solid} blocks, none twice. The
     * same seed and blocks give the same lights. Empty when there is no such cell.
     */
    public static List<Light> place(long seed, List<BlockPos> solid, Set<BlockPos> taken) {
        SplittableRandom random = new SplittableRandom(seed ^ SALT);
        random.nextDouble(); // the draw lit() made
        Set<BlockPos> open = new LinkedHashSet<>();
        for (BlockPos block : solid) {
            for (Direction side : Direction.values()) {
                BlockPos next = block.relative(side);
                if (!taken.contains(next)) {
                    open.add(next);
                }
            }
        }
        List<BlockPos> cells = new ArrayList<>(open);
        int count = Math.min(cells.size(), FEWEST + random.nextInt(MOST - FEWEST + 1));
        List<Light> lights = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int pick = i + random.nextInt(cells.size() - i);
            BlockPos at = cells.get(pick);
            cells.set(pick, cells.get(i));
            cells.set(i, at);
            lights.add(new Light(at, random.nextInt(KINDS)));
        }
        return lights;
    }
}
