package com.voidreclaimer.asteroid;

/**
 * Where glowing crystal clusters grow on an asteroid (the ideas file's crystals, the owner's answer n1207d-crystals: "glowing clusters,
 * light and some dust"): rarely, in an empty cell against the rock, chosen from the body's seed and the cell alone. Pure and config-free,
 * so it is tested without a world ({@code AsteroidCrystalsTest}), and every chunk a rock spans makes the same choice for the same cell.
 */
public final class AsteroidCrystals {
    /** Mixed into the body's seed so the crystals do not follow its surface noise. */
    private static final long SALT = 0xC2_75_7A_15_5EEDL;

    /** Whether a cell is the body's rock. */
    @FunctionalInterface
    public interface Rock {
        boolean at(int x, int y, int z);
    }

    private AsteroidCrystals() {}

    /**
     * Whether the empty cell {@code (x, y, z)} of a body grows a crystal: the share {@code share} of cells pass the seed's draw, and only a
     * cell that is not rock and touches rock on a face keeps one. The draw comes first, so the rock is looked at only for the few that pass.
     */
    public static boolean at(long seed, int x, int y, int z, double share, Rock rock) {
        if (!(share > 0) || draw(seed, x, y, z) >= share || rock.at(x, y, z)) {
            return false;
        }
        return rock.at(x + 1, y, z) || rock.at(x - 1, y, z) || rock.at(x, y + 1, z) || rock.at(x, y - 1, z)
                || rock.at(x, y, z + 1) || rock.at(x, y, z - 1);
    }

    /** The cell's draw, in [0, 1): the same for the same seed and cell. */
    static double draw(long seed, int x, int y, int z) {
        long h = mix(seed ^ SALT);
        h = mix(h + x * 0x9E3779B97F4A7C15L);
        h = mix(h + y * 0xC2B2AE3D27D4EB4FL);
        h = mix(h + z * 0x165667B19E3779F9L);
        return (h >>> 11) * 0x1.0p-53;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
