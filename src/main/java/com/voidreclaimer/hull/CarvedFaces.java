package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.core.Direction;

/** The sides of a {@link Carving} that show, joined into as few rectangles as it takes, as it stands facing north. */
public final class CarvedFaces {
    /**
     * One rectangle: the way it faces, whether it lies on that side of the block (and is hidden with it), the number of its material, and its
     * corners' least and greatest places in blocks (x, y, z), the same along the way it faces.
     */
    public record Face(Direction to, boolean edge, int material, float[] least, float[] most) {}

    private CarvedFaces() {}

    /**
     * The rectangles of {@code carving}. A piece hides what it touches, unless it is of a {@code seeThrough} material: then what is behind it
     * shows, but for more of the same.
     */
    public static List<Face> of(Carving carving, IntPredicate seeThrough) {
        List<Face> faces = new ArrayList<>();
        for (Direction to : Direction.values()) {
            Direction.Axis through = to.getAxis();
            Direction.Axis across = through == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            Direction.Axis along = through == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
            for (int layer = 0; layer < carving.size(through); layer++) {
                int beside = layer + to.getAxisDirection().getStep();
                boolean edge = beside < 0 || beside >= carving.size(through);
                int[][] shows = new int[carving.size(along)][carving.size(across)];
                for (int row = 0; row < shows.length; row++) {
                    for (int column = 0; column < shows[row].length; column++) {
                        int material = carving.materialAt(index(carving, through, layer, across, column, row));
                        int behind = edge ? -1 : carving.materialAt(index(carving, through, beside, across, column, row));
                        shows[row][column] = material < 0 || behind >= 0 && (behind == material || !seeThrough.test(behind)) ? -1 : material;
                    }
                }
                join(faces, carving, to, edge, layer, across, along, shows);
            }
        }
        return faces;
    }

    private static int index(Carving carving, Direction.Axis through, int layer, Direction.Axis across, int column, int row) {
        return switch (through) {
            case X -> carving.index(layer, row, column);
            case Y -> carving.index(column, layer, row);
            case Z -> carving.index(column, row, layer);
        };
    }

    /** Takes the widest run of one material, then as many rows under it as match, until none is left. */
    private static void join(List<Face> faces, Carving carving, Direction to, boolean edge, int layer, Direction.Axis across, Direction.Axis along, int[][] shows) {
        for (int row = 0; row < shows.length; row++) {
            for (int column = 0; column < shows[row].length; column++) {
                int material = shows[row][column];
                if (material < 0) {
                    continue;
                }
                int wide = column;
                while (wide < shows[row].length && shows[row][wide] == material) {
                    wide++;
                }
                int high = row + 1;
                while (high < shows.length && same(shows[high], column, wide, material)) {
                    high++;
                }
                for (int r = row; r < high; r++) {
                    java.util.Arrays.fill(shows[r], column, wide, -1);
                }
                float[] least = new float[3];
                float[] most = new float[3];
                Direction.Axis through = to.getAxis();
                float at = (layer + (to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0)) / (float) carving.size(through);
                least[through.ordinal()] = most[through.ordinal()] = at;
                least[across.ordinal()] = column / (float) carving.size(across);
                most[across.ordinal()] = wide / (float) carving.size(across);
                least[along.ordinal()] = row / (float) carving.size(along);
                most[along.ordinal()] = high / (float) carving.size(along);
                faces.add(new Face(to, edge, material, least, most));
            }
        }
    }

    private static boolean same(int[] row, int from, int to, int material) {
        for (int i = from; i < to; i++) {
            if (row[i] != material) {
                return false;
            }
        }
        return true;
    }
}
