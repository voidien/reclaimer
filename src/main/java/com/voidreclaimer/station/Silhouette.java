package com.voidreclaimer.station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The outline of a set of cells (pure): the edges of its outer surface, without the seams between two cells whose faces lie flat side by
 * side, so a wall of a hundred blocks reads as one panel. Used for a station's preview (UI 6.1): what it would gather, or where it would land.
 */
public final class Silhouette {
    private Silhouette() {}

    /** One edge, between two block corners, with {@code from} before {@code to} along its axis. */
    public record Edge(BlockPos from, BlockPos to) {}

    /**
     * Every edge of the cells' outer surface, each once. An exposed face (one whose neighbour is not in the set) draws each of its four
     * edges unless the face beside it across that edge is in the same plane and exposed too.
     */
    public static List<Edge> edges(Collection<BlockPos> cells) {
        Set<BlockPos> in = cells instanceof Set<BlockPos> set ? set : new HashSet<>(cells);
        Set<Edge> out = new LinkedHashSet<>();
        for (BlockPos cell : in) {
            for (Direction face : Direction.values()) {
                if (in.contains(cell.relative(face))) {
                    continue;
                }
                for (Direction side : Direction.values()) {
                    if (side.getAxis() == face.getAxis()) {
                        continue;
                    }
                    BlockPos beside = cell.relative(side);
                    if (in.contains(beside) && !in.contains(beside.relative(face))) {
                        continue;
                    }
                    out.add(edge(cell, face, side));
                }
            }
        }
        return List.copyOf(out);
    }

    /** {@link #edges}, with the edges that run on along one line joined into one, so a long hull draws few lines. */
    public static List<Edge> outline(Collection<BlockPos> cells) {
        return joined(edges(cells));
    }

    /** Joins edges that touch end to end along the same line. */
    static List<Edge> joined(List<Edge> edges) {
        // One line is an axis and the corner's other two coordinates; along it, each edge starts at a whole coordinate.
        Map<Line, List<Integer>> starts = new HashMap<>();
        for (Edge edge : edges) {
            Direction.Axis axis = axisOf(edge);
            starts.computeIfAbsent(new Line(axis, edge.from().get(next(axis)), edge.from().get(next(next(axis)))), line -> new ArrayList<>())
                    .add(edge.from().get(axis));
        }
        List<Edge> out = new ArrayList<>();
        for (Map.Entry<Line, List<Integer>> entry : starts.entrySet()) {
            Line line = entry.getKey();
            List<Integer> at = entry.getValue();
            Collections.sort(at);
            int from = at.get(0);
            int to = from + 1;
            for (int i = 1; i < at.size(); i++) {
                int start = at.get(i);
                if (start == to) {
                    to++;
                } else if (start > to) {
                    out.add(line.edge(from, to));
                    from = start;
                    to = start + 1;
                }
            }
            out.add(line.edge(from, to));
        }
        return out;
    }

    private record Line(Direction.Axis axis, int b, int c) {
        Edge edge(int from, int to) {
            return new Edge(corner(from), corner(to));
        }

        private BlockPos corner(int a) {
            int[] xyz = new int[3];
            xyz[axis.ordinal()] = a;
            xyz[next(axis).ordinal()] = b;
            xyz[next(next(axis)).ordinal()] = c;
            return new BlockPos(xyz[0], xyz[1], xyz[2]);
        }
    }

    private static Direction.Axis axisOf(Edge edge) {
        if (edge.from().getX() != edge.to().getX()) {
            return Direction.Axis.X;
        }
        return edge.from().getY() != edge.to().getY() ? Direction.Axis.Y : Direction.Axis.Z;
    }

    private static Direction.Axis next(Direction.Axis axis) {
        return Direction.Axis.values()[(axis.ordinal() + 1) % 3];
    }

    /** The edge of {@code cell}'s {@code face} on its {@code side}: it runs along the third axis, the length of one block. */
    static Edge edge(BlockPos cell, Direction face, Direction side) {
        int[] from = {cell.getX(), cell.getY(), cell.getZ()};
        set(from, face, cell);
        set(from, side, cell);
        int[] to = from.clone();
        Direction.Axis along = third(face.getAxis(), side.getAxis());
        to[along.ordinal()] += 1;
        return new Edge(new BlockPos(from[0], from[1], from[2]), new BlockPos(to[0], to[1], to[2]));
    }

    /** Puts {@code corner} on the far side of the cell along {@code dir} when it points the positive way. */
    private static void set(int[] corner, Direction dir, BlockPos cell) {
        int axis = dir.getAxis().ordinal();
        corner[axis] = cell.get(dir.getAxis()) + (dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
    }

    private static Direction.Axis third(Direction.Axis a, Direction.Axis b) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != a && axis != b) {
                return axis;
            }
        }
        throw new IllegalArgumentException("two axes the same: " + a);
    }
}
