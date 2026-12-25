package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The shapes a hull plate can have besides a whole block (the owner's answers of 2026-12-22, n1222b-q-shapes and n1222b-q-pick): one
 * plate makes any of them. A fixed set, for the shape is part of the block's state: a ship's physics reads a block's collision and weight
 * from its state alone.
 *
 * <p>Each is written down once, facing south and the right way up, in sixteenths of a block: the polygons it is drawn with, and whether a
 * point is inside it, from which its collision is made. A slope's high side is at its facing, a corner's high corner between its facing
 * and the side to the left of that (south: the south-east corner). {@link Half#TOP} hangs a shape upside down, but lays a {@link
 * Way#UPRIGHT} one on its side; {@link #solid} says how.
 */
public enum PlateShape implements StringRepresentable {
    SLOPE(Way.EDGE, wedge(0, 16, 0, 16), (x, y, z) -> y <= z),
    CORNER(Way.CORNER, new int[][] {{0, 0, 0, 16, 16, 16, 16, 0, 0}, {0, 0, 0, 0, 0, 16, 16, 16, 16}, {16, 0, 0, 16, 0, 16, 16, 16, 16},
            {0, 0, 16, 16, 0, 16, 16, 16, 16}, {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> y <= z && y <= x),
    INNER_CORNER(Way.CORNER, new int[][] {{0, 0, 0, 16, 16, 0, 16, 16, 16}, {0, 0, 0, 16, 16, 16, 0, 16, 16}, {0, 0, 0, 16, 16, 0, 16, 0, 0},
            {0, 0, 0, 0, 16, 16, 0, 0, 16}, {16, 0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16}, {0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16, 16},
            {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> y <= z || y <= x),
    /** The lower half of a slope two blocks long: from nothing to half a block. */
    LOW_SLOPE(Way.EDGE, wedge(0, 16, 0, 8), (x, y, z) -> 2 * y <= z),
    /** The upper half of a slope two blocks long: from half a block to a whole one. */
    HIGH_SLOPE(Way.EDGE, new int[][] {{0, 8, 0, 0, 16, 16, 16, 16, 16, 16, 8, 0}, {0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16, 16},
            {0, 0, 0, 0, 0, 16, 0, 16, 16, 0, 8, 0}, {16, 0, 0, 16, 0, 16, 16, 16, 16, 16, 8, 0}, {0, 0, 0, 16, 0, 0, 16, 8, 0, 0, 8, 0},
            {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> 2 * y - 16 <= z),
    /** A slope stood on its end: a wall across the block's corner, for a bow seen from above. */
    UPRIGHT_SLOPE(Way.CORNER, new int[][] {{0, 0, 16, 0, 16, 16, 16, 16, 0, 16, 0, 0}, {16, 0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16},
            {0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16, 16}, {0, 16, 16, 16, 16, 16, 16, 16, 0}, {0, 0, 16, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> x + z >= 16),
    /** A slope a quarter of a block thick, for a tail or a belly fin. */
    FIN(Way.EDGE, wedge(6, 10, 0, 16), (x, y, z) -> y <= z && x >= 6 && x <= 10),
    /** A flat triangle a quarter of a block thick, for a swept wing's edge. */
    WING(Way.CORNER, new int[][] {{0, 6, 16, 0, 10, 16, 16, 10, 0, 16, 6, 0}, {16, 6, 0, 16, 10, 0, 16, 10, 16, 16, 6, 16},
            {0, 6, 16, 16, 6, 16, 16, 10, 16, 0, 10, 16}, {0, 10, 16, 16, 10, 16, 16, 10, 0}, {0, 6, 16, 16, 6, 0, 16, 6, 16}},
            (x, y, z) -> x + z >= 16 && y >= 6 && y <= 10),
    /** A wall a quarter of a block thick through the middle; laid on its side, a flat wing. */
    THIN_WALL(Way.UPRIGHT, box(6, 0, 0, 10, 16, 16), (x, y, z) -> x >= 6 && x <= 10),
    /** Half a block. Of a plain plate the wheel makes the grade's crafted slab, half a plate ({@link PlateFamily#slab}); a shaped plate saved as one stays. */
    SLAB(Way.LEVEL, box(0, 0, 0, 16, 8, 16), (x, y, z) -> y <= 8),
    FLOOR_PANEL(Way.LEVEL, box(0, 0, 0, 16, 4, 16), (x, y, z) -> y <= 4),
    HALF_WALL(Way.AGAINST, box(0, 0, 8, 16, 16, 16), (x, y, z) -> z >= 8),
    PANEL(Way.AGAINST, box(0, 0, 12, 16, 16, 16), (x, y, z) -> z >= 12),
    HALF_BEAM(Way.AGAINST, box(0, 0, 8, 16, 8, 16), (x, y, z) -> z >= 8 && y <= 8),
    HALF_CUBE(Way.CORNER, box(8, 0, 8, 16, 8, 16), (x, y, z) -> x >= 8 && z >= 8 && y <= 8),
    POST(Way.UPRIGHT, box(4, 0, 4, 12, 16, 12), (x, y, z) -> x >= 4 && x <= 12 && z >= 4 && z <= 12),
    ROUND_PILLAR(Way.UPRIGHT, 100, pillar(), (x, y, z) -> eightSided(x, z, y <= 2 || y >= 14 ? 8 : 7)),
    /**
     * Stairs, the high side at its facing: the one shape that is a block of its own ({@link PlateFamily#stairs}), the grade's stairs, so that a
     * flight joins at its corners. No shaped block's state has it ({@link #CUT}); what is written here is a straight step.
     */
    STAIRS(Way.EDGE, new int[][] {{0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}, {0, 0, 0, 0, 8, 0, 16, 8, 0, 16, 0, 0}, {0, 8, 0, 0, 8, 8, 16, 8, 8, 16, 8, 0},
            {0, 8, 8, 0, 16, 8, 16, 16, 8, 16, 8, 8}, {0, 16, 8, 0, 16, 16, 16, 16, 16, 16, 16, 8}, {16, 0, 16, 16, 16, 16, 0, 16, 16, 0, 0, 16},
            {0, 0, 0, 0, 0, 16, 0, 16, 16, 0, 16, 8, 0, 8, 8, 0, 8, 0}, {16, 0, 0, 16, 0, 16, 16, 16, 16, 16, 16, 8, 16, 8, 8, 16, 8, 0}},
            (x, y, z) -> y <= 8.001 || z >= 7.999),
    /**
     * The long slope's outer corner, two blocks along both ways (more-shapes, 2026-12-25; the owner's answer n1225d-shapes): the low half at the
     * tip, the high half behind it across the corner, and a {@link #LOW_SLOPE} on each side between them.
     */
    LOW_CORNER(Way.CORNER, new int[][] {{0, 0, 0, 16, 8, 16, 16, 0, 0}, {0, 0, 0, 0, 0, 16, 16, 8, 16}, {16, 0, 0, 16, 0, 16, 16, 8, 16},
            {0, 0, 16, 16, 0, 16, 16, 8, 16}, {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> 2 * y <= z && 2 * y <= x),
    HIGH_CORNER(Way.CORNER, new int[][] {{0, 8, 0, 16, 16, 16, 16, 8, 0}, {0, 8, 0, 0, 8, 16, 16, 16, 16}, {16, 0, 0, 16, 0, 16, 16, 16, 16, 16, 8, 0},
            {0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 8, 16}, {0, 0, 0, 16, 0, 0, 16, 8, 0, 0, 8, 0}, {0, 0, 0, 0, 0, 16, 0, 8, 16, 0, 8, 0},
            {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> 2 * y - 16 <= z && 2 * y - 16 <= x),
    /** The long slope's inner corner: the low half in the bend, the high half behind it, and a {@link #HIGH_SLOPE} on each side between them. */
    LOW_INNER_CORNER(Way.CORNER, new int[][] {{0, 0, 0, 16, 8, 0, 16, 8, 16}, {0, 0, 0, 16, 8, 16, 0, 8, 16}, {0, 0, 0, 16, 8, 0, 16, 0, 0},
            {0, 0, 0, 0, 8, 16, 0, 0, 16}, {16, 0, 0, 16, 8, 0, 16, 8, 16, 16, 0, 16}, {0, 0, 16, 16, 0, 16, 16, 8, 16, 0, 8, 16},
            {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> 2 * y <= z || 2 * y <= x),
    HIGH_INNER_CORNER(Way.CORNER, new int[][] {{0, 8, 0, 16, 16, 0, 16, 16, 16}, {0, 8, 0, 16, 16, 16, 0, 16, 16}, {0, 0, 0, 16, 0, 0, 16, 16, 0, 0, 8, 0},
            {0, 0, 0, 0, 0, 16, 0, 16, 16, 0, 8, 0}, {16, 0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16}, {0, 0, 16, 16, 0, 16, 16, 16, 16, 0, 16, 16},
            {0, 0, 16, 0, 0, 0, 16, 0, 0, 16, 0, 16}}, (x, y, z) -> 2 * y - 16 <= z || 2 * y - 16 <= x),
    /** A slope two blocks high over one: the foot it stands on, which reaches the block's middle at its top. */
    LOW_STEEP_SLOPE(Way.EDGE, run(16, 16, 0, 0, 0, 8, 16, 16, 16), (x, y, z) -> y <= 2 * z),
    /** The upper half of a steep slope: from the block's middle to its far side. */
    HIGH_STEEP_SLOPE(Way.EDGE, run(16, 16, 0, 8, 0, 16, 16), (x, y, z) -> y + 16 <= 2 * z),
    /** A quarter of an eight-sided pillar two blocks across (the owner's answer n1225d-round): two flats round the turn from the foot to the top. */
    ROUND_EDGE(Way.EDGE, 100, run(1600, 1600, 0, 0, 0, 469, 1131, 1600, 1600), (x, y, z) -> eighth(16 - z, y) <= 16),
    /** Where two round edges meet, and the cap of an {@link #UPRIGHT_ROUND_EDGE}. */
    ROUND_CORNER(Way.CORNER, 100, new int[][] {{0, 0, 1600, 469, 1131, 1600, 800, 1131, 800, 469, 0, 469}, {469, 0, 469, 800, 1131, 800, 1600, 1131, 469, 1600, 0, 0},
            {469, 1131, 1600, 1600, 1600, 1600, 800, 1131, 800}, {800, 1131, 800, 1600, 1600, 1600, 1600, 1131, 469},
            {1600, 0, 1600, 0, 0, 1600, 469, 1131, 1600, 1600, 1600, 1600}, {1600, 0, 1600, 1600, 0, 0, 1600, 1131, 469, 1600, 1600, 1600},
            {1600, 0, 1600, 0, 0, 1600, 469, 0, 469, 1600, 0, 0}}, (x, y, z) -> eighth(eighth(16 - x, 16 - z), y) <= 16),
    /** A round edge stood on its end: the round corner carried down a wall more than one block high. */
    UPRIGHT_ROUND_EDGE(Way.CORNER, 100, stood(run(1600, 1600, 1600, 0, 1600, 469, 469, 1600, 0)), (x, y, z) -> eighth(16 - x, 16 - z) <= 16),
    /** What a round edge leaves of its block: a hollow between a floor and a wall. A round edge turned over lies in it and fills it. */
    HOLLOW_EDGE(Way.EDGE, 100, run(1600, 1600, 0, 1600, 1600, 1131, 469, 0, 0), (x, y, z) -> eighth(z, 16 - y) >= 16);

    /** How a shape is turned when it is placed ({@code ShapedPlateBlock}) and what its other half is. */
    public enum Way {
        /** Its high side goes at the block's facing; its other half hangs from above. */
        EDGE,
        /** Its solid corner goes between the facing and the side left of it; its other half hangs from above. */
        CORNER,
        /** It stands against the side it faces; its other half hangs from above. */
        AGAINST,
        /** It lies on the floor or hangs under the ceiling: its facing changes nothing. */
        LEVEL,
        /** It stands upright; its other half lies on its side, along its facing. */
        UPRIGHT
    }

    /** Whether a point, in sixteenths, is inside the shape. */
    @FunctionalInterface
    interface Solid {
        boolean at(double x, double y, double z);
    }

    /**
     * One flat side of a shape: its corners in blocks (x, y, z each), counterclockwise seen from outside, the way it faces, and the side
     * of the block it lies on, or null within the block.
     */
    public record Side(float[] corners, float nx, float ny, float nz, @javax.annotation.Nullable Direction on) {
        public int count() {
            return corners.length / 3;
        }

        /** The side of a block this is painted as: the one it faces most, a slope of 45 degrees as the top or the foot. */
        public Direction paintedAs() {
            float x = Math.abs(nx);
            float y = Math.abs(ny);
            float z = Math.abs(nz);
            if (y + 1e-3f >= x && y + 1e-3f >= z) {
                return ny > 0 ? Direction.UP : Direction.DOWN;
            }
            return z + 1e-3f >= x ? nz > 0 ? Direction.SOUTH : Direction.NORTH : nx > 0 ? Direction.EAST : Direction.WEST;
        }
    }

    /** Collision is made of cells this many to a block's edge: two sixteenths each. */
    private static final int CELLS = 8;

    private final String id = name().toLowerCase(Locale.ROOT);
    /**
     * The shapes a lamp comes in ({@link PlateFamily}): those that carry a hull's own slopes on. A lamp's state also holds its dye and its
     * light, so each shape more would add 512 states.
     */
    public static final List<PlateShape> SLOPING = List.of(SLOPE, CORNER, INNER_CORNER, LOW_SLOPE, HIGH_SLOPE, UPRIGHT_SLOPE);
    /** The shapes a window comes in: a lamp's, and the long slope's corners, so that a canopy of long slopes can turn. */
    public static final List<PlateShape> GLAZED = List.of(SLOPE, CORNER, INNER_CORNER, LOW_SLOPE, HIGH_SLOPE, UPRIGHT_SLOPE, LOW_CORNER, HIGH_CORNER, LOW_INNER_CORNER,
            HIGH_INNER_CORNER);

    /** The shapes a shaped block's state holds: all but {@link #STAIRS}. A saved block names its shape, so none may go. */
    public static final List<PlateShape> CUT = java.util.Arrays.stream(values()).filter(shape -> shape != STAIRS).toList();
    /** The shapes a plain plate comes in: every one, stairs after the slab. */
    public static final List<PlateShape> PLATE = CUT.stream().flatMap(shape -> shape == SLAB ? java.util.stream.Stream.of(SLAB, STAIRS) : java.util.stream.Stream.of(shape)).toList();

    private final Way way;
    /** How many of the polygons' steps make a sixteenth: 1, or 100 for a round shape, whose corners are no whole sixteenths. */
    private final int fine;
    private final int[][] polygons;
    private final Solid solid;
    @SuppressWarnings("unchecked")
    private final List<Side>[] sides = new List[8];
    private final VoxelShape[] boxes = new VoxelShape[8];

    PlateShape(Way way, int[][] polygons, Solid solid) {
        this(way, 1, polygons, solid);
    }

    PlateShape(Way way, int fine, int[][] polygons, Solid solid) {
        this.way = way;
        this.fine = fine;
        this.polygons = polygons;
        this.solid = solid;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public Way way() {
        return way;
    }

    /** The key of its name, on the wheel and in messages. */
    public String nameKey() {
        return "plate_shape.void_reclaimer." + id;
    }

    /** Whether a point of the block (0 to 1 along each axis) is inside the shape as it is turned. */
    public boolean solid(Direction facing, Half half, double x, double y, double z) {
        // Back to south, a quarter turn at a time.
        double u = x;
        double w = z;
        for (Direction way = facing; way != Direction.SOUTH; way = way.getCounterClockWise()) {
            double t = u;
            u = w;
            w = 1 - t;
        }
        double v = y;
        if (half == Half.TOP) {
            if (this.way == Way.UPRIGHT) {
                double t = v;
                if (this == THIN_WALL) {
                    v = u;
                    u = t;
                } else {
                    v = w;
                    w = t;
                }
            } else {
                v = 1 - v;
            }
        }
        return solid.at(u * 16, v * 16, w * 16);
    }

    /** How much of a whole block it fills, 0 to 1, from its sides: what is left of the plate, and so what it weighs ({@code ModShapeWeightProvider}). */
    public double volume() {
        double six = 0;
        for (Side side : sides(Direction.SOUTH, Half.BOTTOM)) {
            float[] c = side.corners();
            // The cones from the block's corner to each triangle of each side: those that face away from it add, the others take off.
            for (int i = 3; i + 5 < c.length; i += 3) {
                six += c[0] * ((double) c[i + 1] * c[i + 5] - (double) c[i + 2] * c[i + 4])
                        + c[1] * ((double) c[i + 2] * c[i + 3] - (double) c[i] * c[i + 5])
                        + c[2] * ((double) c[i] * c[i + 4] - (double) c[i + 1] * c[i + 3]);
            }
        }
        return six / 6;
    }

    private static int index(Direction facing, Half half) {
        return facing.get2DDataValue() + (half == Half.TOP ? 4 : 0);
    }

    /** What it is drawn with, turned: closed, so nothing shows through. Shared: never change it. */
    public List<Side> sides(Direction facing, Half half) {
        int at = index(facing, half);
        List<Side> made = sides[at];
        if (made == null) {
            made = make(facing, half);
            sides[at] = made;
        }
        return made;
    }

    private List<Side> make(Direction facing, Half half) {
        List<Side> out = new ArrayList<>(polygons.length);
        for (int[] polygon : polygons) {
            float[] corners = new float[polygon.length];
            for (int i = 0; i < polygon.length; i += 3) {
                float x = polygon[i] / 16f / fine;
                float y = polygon[i + 1] / 16f / fine;
                float z = polygon[i + 2] / 16f / fine;
                if (half == Half.TOP) {
                    float t = y;
                    if (way != Way.UPRIGHT) {
                        y = 1 - y;
                    } else if (this == THIN_WALL) {
                        y = x;
                        x = t;
                    } else {
                        y = z;
                        z = t;
                    }
                }
                for (Direction way = Direction.SOUTH; way != facing; way = way.getClockWise()) {
                    float t = x;
                    x = 1 - z;
                    z = t;
                }
                corners[i] = x;
                corners[i + 1] = y;
                corners[i + 2] = z;
            }
            out.add(outward(corners, facing, half));
        }
        return List.copyOf(out);
    }

    /** The side with its corners run counterclockwise seen from outside, whichever way they were written or turned. */
    private Side outward(float[] corners, Direction facing, Half half) {
        float ax = corners[3] - corners[0];
        float ay = corners[4] - corners[1];
        float az = corners[5] - corners[2];
        float bx = corners[6] - corners[0];
        float by = corners[7] - corners[1];
        float bz = corners[8] - corners[2];
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= length;
        ny /= length;
        nz /= length;
        // The middle of the first three corners: on the side also when it is hollow, for each is drawn as a fan from its first corner.
        float x = (corners[0] + corners[3] + corners[6]) / 3;
        float y = (corners[1] + corners[4] + corners[7]) / 3;
        float z = (corners[2] + corners[5] + corners[8]) / 3;
        int count = corners.length / 3;
        float step = 0.004f;
        double px = x + nx * step;
        double py = y + ny * step;
        double pz = z + nz * step;
        boolean within = px >= 0 && px <= 1 && py >= 0 && py <= 1 && pz >= 0 && pz <= 1;
        if (within && solid(facing, half, px, py, pz)) {
            float[] back = new float[corners.length];
            for (int i = 0; i < count; i++) {
                System.arraycopy(corners, 3 * i, back, 3 * (count - 1 - i), 3);
            }
            corners = back;
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        Direction on = null;
        for (Direction side : Direction.values()) {
            float along = nx * side.getStepX() + ny * side.getStepY() + nz * side.getStepZ();
            float place = side.getAxis().choose(0, 1, 2) == 0 ? x : side.getAxis() == Direction.Axis.Y ? y : z;
            if (along > 0.999f && Math.abs(place - (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0)) < 1e-4f) {
                on = side;
            }
        }
        return new Side(corners, nx, ny, nz, on);
    }

    /** Every edge of {@code sides} once, as six numbers: the two ends of it. Edges within a flat side are none. */
    public static float[] edges(List<Side> sides) {
        java.util.Map<String, float[]> found = new java.util.LinkedHashMap<>();
        for (Side side : sides) {
            for (int i = 0; i < side.count(); i++) {
                int next = (i + 1) % side.count();
                float[] a = {side.corners()[3 * i], side.corners()[3 * i + 1], side.corners()[3 * i + 2]};
                float[] b = {side.corners()[3 * next], side.corners()[3 * next + 1], side.corners()[3 * next + 2]};
                boolean first = java.util.Arrays.compare(a, b) < 0;
                float[] from = first ? a : b;
                float[] to = first ? b : a;
                found.putIfAbsent(java.util.Arrays.toString(from) + java.util.Arrays.toString(to), new float[] {from[0], from[1], from[2], to[0], to[1], to[2]});
            }
        }
        float[] out = new float[found.size() * 6];
        int at = 0;
        for (float[] edge : found.values()) {
            System.arraycopy(edge, 0, out, at, 6);
            at += 6;
        }
        return out;
    }

    /** What it collides with, turned: a slope as steps two sixteenths high. Shared. */
    public VoxelShape boxes(Direction facing, Half half) {
        int at = index(facing, half);
        VoxelShape made = boxes[at];
        if (made == null) {
            made = cells(facing, half);
            boxes[at] = made;
        }
        return made;
    }

    /** The cells whose middle is inside, joined into as few boxes as runs along x, then z, then y make. */
    private VoxelShape cells(Direction facing, Half half) {
        boolean[][][] in = new boolean[CELLS][CELLS][CELLS];
        for (int x = 0; x < CELLS; x++) {
            for (int y = 0; y < CELLS; y++) {
                for (int z = 0; z < CELLS; z++) {
                    in[x][y][z] = solid(facing, half, (x + .5) / CELLS, (y + .5) / CELLS, (z + .5) / CELLS);
                }
            }
        }
        VoxelShape shape = Shapes.empty();
        for (int y = 0; y < CELLS; y++) {
            for (int z = 0; z < CELLS; z++) {
                for (int x = 0; x < CELLS; x++) {
                    if (!in[x][y][z]) {
                        continue;
                    }
                    int toX = x;
                    while (toX + 1 < CELLS && in[toX + 1][y][z]) {
                        toX++;
                    }
                    int toZ = z;
                    while (toZ + 1 < CELLS && all(in, x, toX, y, y, toZ + 1, toZ + 1)) {
                        toZ++;
                    }
                    int toY = y;
                    while (toY + 1 < CELLS && all(in, x, toX, toY + 1, toY + 1, z, toZ)) {
                        toY++;
                    }
                    for (int i = x; i <= toX; i++) {
                        for (int j = y; j <= toY; j++) {
                            for (int k = z; k <= toZ; k++) {
                                in[i][j][k] = false;
                            }
                        }
                    }
                    shape = Shapes.joinUnoptimized(shape, Shapes.box((double) x / CELLS, (double) y / CELLS, (double) z / CELLS,
                            (toX + 1.0) / CELLS, (toY + 1.0) / CELLS, (toZ + 1.0) / CELLS), net.minecraft.world.phys.shapes.BooleanOp.OR);
                }
            }
        }
        return shape.optimize();
    }

    private static boolean all(boolean[][][] in, int x, int toX, int y, int toY, int z, int toZ) {
        for (int i = x; i <= toX; i++) {
            for (int j = y; j <= toY; j++) {
                for (int k = z; k <= toZ; k++) {
                    if (!in[i][j][k]) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** A slope from nothing at the north to {@code top} at the south, from {@code x} to {@code toX}. */
    private static int[][] wedge(int x, int toX, int foot, int top) {
        return new int[][] {{x, foot, 0, x, top, 16, toX, top, 16, toX, foot, 0}, {toX, foot, 16, toX, top, 16, x, top, 16, x, foot, 16},
                {x, foot, 0, x, foot, 16, x, top, 16}, {toX, foot, 0, toX, foot, 16, toX, top, 16}, {x, foot, 16, x, foot, 0, toX, foot, 0, toX, foot, 16}};
    }

    private static int[][] box(int x, int y, int z, int toX, int toY, int toZ) {
        return new int[][] {{x, y, z, x, toY, z, toX, toY, z, toX, y, z}, {toX, y, toZ, toX, toY, toZ, x, toY, toZ, x, y, toZ},
                {x, y, toZ, x, toY, toZ, x, toY, z, x, y, z}, {toX, y, z, toX, toY, z, toX, toY, toZ, toX, y, toZ},
                {x, toY, z, x, toY, toZ, toX, toY, toZ, toX, toY, z}, {x, y, toZ, x, y, z, toX, y, z, toX, y, toZ}};
    }

    /** A shape the same all along x, {@code to} long: the corners of its end as z and y, the first one that sees all the others. */
    private static int[][] run(int to, int... end) {
        int count = end.length / 2;
        int[][] out = new int[count + 2][];
        out[count] = new int[3 * count];
        out[count + 1] = new int[3 * count];
        for (int i = 0; i < count; i++) {
            int z = end[2 * i];
            int y = end[2 * i + 1];
            int nextZ = end[2 * ((i + 1) % count)];
            int nextY = end[2 * ((i + 1) % count) + 1];
            out[i] = new int[] {0, y, z, 0, nextY, nextZ, to, nextY, nextZ, to, y, z};
            for (int side = 0; side < 2; side++) {
                out[count + side][3 * i] = side * to;
                out[count + side][3 * i + 1] = y;
                out[count + side][3 * i + 2] = z;
            }
        }
        return out;
    }

    /** The same polygons with x and y changed over: what ran along x stands upright. */
    private static int[][] stood(int[][] polygons) {
        for (int[] polygon : polygons) {
            for (int i = 0; i < polygon.length; i += 3) {
                int x = polygon[i];
                polygon[i] = polygon[i + 1];
                polygon[i + 1] = x;
            }
        }
        return polygons;
    }

    /** How far out the eight-sided ring round a middle is that has a corner straight along both ways and goes through the point {@code a}, {@code b} from it. */
    private static double eighth(double a, double b) {
        return Math.max(a + EIGHTH_TURN * b, b + EIGHTH_TURN * a);
    }

    /** The tangent of an eighth of a half turn. Written out: the shapes above are made before a worked-out constant would be set. */
    private static final double EIGHTH_TURN = 0.41421356237309503;

    /** Whether a point is inside the eight-sided ring this far (in sixteenths) from the middle to each side. */
    private static boolean eightSided(double x, double z, double reach) {
        double u = Math.abs(x - 8);
        double w = Math.abs(z - 8);
        return u <= reach && w <= reach && u + w <= reach * (1 + EIGHTH_TURN);
    }

    /** The round pillar in hundredths of a sixteenth: a shaft with a wider ring at its foot and head. */
    private static int[][] pillar() {
        List<int[]> out = new ArrayList<>();
        int[] wide = ring(8);
        int[] thin = ring(7);
        tube(out, wide, 0, 200);
        tube(out, thin, 200, 1400);
        tube(out, wide, 1400, 1600);
        cap(out, wide, 0);
        cap(out, wide, 1600);
        ledge(out, wide, thin, 200);
        ledge(out, wide, thin, 1400);
        return out.toArray(int[][]::new);
    }

    private static int[] ring(int reach) {
        int far = reach * 100;
        int near = (int) Math.round(reach * 100 * EIGHTH_TURN);
        int[] out = {far, near, near, far, -near, far, -far, near, -far, -near, -near, -far, near, -far, far, -near};
        for (int i = 0; i < out.length; i++) {
            out[i] += 800;
        }
        return out;
    }

    private static void tube(List<int[]> out, int[] ring, int y, int toY) {
        for (int i = 0; i < 8; i++) {
            int j = (i + 1) % 8;
            out.add(new int[] {ring[2 * i], y, ring[2 * i + 1], ring[2 * i], toY, ring[2 * i + 1], ring[2 * j], toY, ring[2 * j + 1],
                    ring[2 * j], y, ring[2 * j + 1]});
        }
    }

    private static void cap(List<int[]> out, int[] ring, int y) {
        int[] all = new int[24];
        for (int i = 0; i < 8; i++) {
            all[3 * i] = ring[2 * i];
            all[3 * i + 1] = y;
            all[3 * i + 2] = ring[2 * i + 1];
        }
        out.add(all);
    }

    private static void ledge(List<int[]> out, int[] wide, int[] thin, int y) {
        for (int i = 0; i < 8; i++) {
            int j = (i + 1) % 8;
            out.add(new int[] {wide[2 * i], y, wide[2 * i + 1], wide[2 * j], y, wide[2 * j + 1], thin[2 * j], y, thin[2 * j + 1],
                    thin[2 * i], y, thin[2 * i + 1]});
        }
    }
}
