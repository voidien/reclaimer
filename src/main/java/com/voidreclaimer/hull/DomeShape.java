package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * A half ball of glass with steel ribs, {@code width} blocks across, cut up into the blocks it passes through (windows-domes, 2026-12-25). Each
 * {@link Cell} holds its own part of the drawn dome and the little cubes a body bumps into, so a dome with a piece gone is a dome with a hole. Here it
 * stands on the ground: {@link #turn} lays it on a wall or a ceiling. The middle block of its foot is the cell 0, 0, 0; a corner's place is counted
 * from that block's middle.
 */
public final class DomeShape {
    public static final int LEAST = 3;
    public static final int MOST = 15;
    /** How thick a rib is, and how wide. */
    private static final double DEEP = 0.15;
    private static final double WIDE = 0.125;
    /** The ring at the foot: as high, and as deep. */
    private static final double FOOT = 0.2;
    private static final double FOOT_DEEP = 0.3;
    /** How far in the ribs lie from the edge of the dome's own width, where the foot is; the rings a hair further out than what they cross. */
    private static final double IN = 0.02;
    private static final double HAIR = 0.015;
    /** A block with less glass in it than this, in square blocks, is no part of the dome: its slivers are drawn by the nearest one that is. */
    private static final double SLIVER = 0.04;
    /** A half cube with less than this is not bumped into, and a quarter cube with less than a quarter of it: its faces are a quarter as large. */
    private static final double TOUCH = 0.012;
    /** The most Viewports one block of it takes. */
    private static final int DEAREST = 2;
    private static final double NOTHING = 1e-6;

    private static final AtomicReferenceArray<DomeShape> MADE = new AtomicReferenceArray<>(MOST + 1);

    /**
     * One flat piece as it is drawn, seen from the side its normal points to. Glass is seen from both.
     *
     * @param corners x, y and z of each, in blocks from the middle of its cell
     * @param uv      where each is on its texture: for steel, along the rib and across it (0 to 1 each); for glass, on a sheet of four by four blocks (0 to 4)
     * @param lit     for steel: whether it is a rib's outer or inner face and not a side of it
     */
    public record Part(boolean steel, boolean lit, float[] corners, float[] uv, float nx, float ny, float nz) {}

    /**
     * @param halves   the half cubes a ship bumps with, as {@link Carving#halves} counts them
     * @param quarters the quarter cubes a body bumps into, 64 of them: x, then z, then y
     * @param glass    how many Viewports it takes, and gives back: none for some, so that the whole dome takes as many as it has square blocks of glass
     */
    public record Cell(int halves, long quarters, int glass, List<Part> parts) {}

    private final int width;
    private final Map<Vec3i, Cell> cells;
    /** The middles of the ribs, six numbers a stretch: what the preview draws. */
    private final float[] ribs;

    /** A flat piece of the whole dome, and how its texture lies: from {@code from}, along and across; no {@code along} is glass. */
    private record Sheet(double[][] corners, double[] normal, @Nullable double[] from, @Nullable double[] along, @Nullable double[] across, boolean lit) {}

    private DomeShape(int width) {
        this.width = width;
        double out = width / 2.0;
        int round = round(width);
        int up = round / 4;
        List<Sheet> sheets = new ArrayList<>();
        List<float[]> lines = new ArrayList<>();
        double glass = out - IN - DEEP / 2;
        for (int k = 0; k < round; k++) {
            for (int j = 0; j < up; j++) {
                double[][] corners = j == up - 1 ? new double[][] {at(j, k, up, glass), at(j + 1, k, up, glass), at(j, k + 1, up, glass)}
                        : new double[][] {at(j, k, up, glass), at(j + 1, k, up, glass), at(j + 1, k + 1, up, glass), at(j, k + 1, up, glass)};
                sheets.add(facing(corners, new double[3], null, null, null, false));
                if (k % 2 == 0 && j < up - 1) {
                    double[] side = {-Math.sin(turn(k, up)) * WIDE / 2, 0, Math.cos(turn(k, up)) * WIDE / 2};
                    bar(sheets, section(at(j, k, up, out - IN - HAIR), at(j, k, up, out - IN - DEEP), side), section(at(j + 1, k, up, out - IN - HAIR), at(j + 1, k, up, out - IN - DEEP), side));
                    lines.add(line(at(j, k, up, out - IN), at(j + 1, k, up, out - IN)));
                }
                if (j == up - 1 || j > 0 && j % 2 == 0) {
                    bar(sheets, section(at(j, k, up, out - IN), at(j, k, up, out - IN - DEEP - HAIR), rise(j, k, up)), section(at(j, k + 1, up, out - IN), at(j, k + 1, up, out - IN - DEEP - HAIR), rise(j, k + 1, up)));
                    lines.add(line(at(j, k, up, out - IN), at(j, k + 1, up, out - IN)));
                }
            }
            bar(sheets, foot(k, up, out), foot(k + 1, up, out));
            lines.add(line(at(0, k, up, out), at(0, k + 1, up, out)));
        }
        this.cells = cut(sheets);
        this.ribs = new float[6 * lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            System.arraycopy(lines.get(i), 0, ribs, 6 * i, 6);
        }
    }

    /** Whether a dome can be this wide: odd, so that it has a middle block. */
    public static boolean fits(int width) {
        return width >= LEAST && width <= MOST && width % 2 == 1;
    }

    public static DomeShape of(int width) {
        if (!fits(width)) {
            throw new IllegalArgumentException("no dome is " + width + " wide");
        }
        DomeShape made = MADE.get(width);
        if (made == null) {
            MADE.compareAndSet(width, null, new DomeShape(width));
            made = MADE.get(width);
        }
        return made;
    }

    public int width() {
        return width;
    }

    /** The blocks it is made of, by where they stand from the middle one of its foot. */
    public Map<Vec3i, Cell> cells() {
        return cells;
    }

    /** How many Viewports the whole dome takes. */
    public int glass() {
        return cells.values().stream().mapToInt(Cell::glass).sum();
    }

    public float[] ribs() {
        return ribs;
    }

    /** How many flat sides it has round its foot, always a multiple of eight. */
    static int round(int width) {
        return width <= 5 ? 16 : width <= 9 ? 24 : 32;
    }

    private static double turn(int k, int up) {
        return Math.PI / 2 * k / up;
    }

    /** The corner {@code j} up from the foot (of {@code up} to the top) and {@code k} round, {@code out} from the middle of the ball, which is the middle of the foot. */
    private static double[] at(int j, int k, int up, double out) {
        double rise = Math.PI / 2 * j / up;
        return new double[] {Math.cos(rise) * Math.cos(turn(k, up)) * out, Math.sin(rise) * out - 0.5, Math.cos(rise) * Math.sin(turn(k, up)) * out};
    }

    /** Half a ring's width, up along the ball. */
    private static double[] rise(int j, int k, int up) {
        double rise = Math.PI / 2 * j / up;
        return new double[] {-Math.sin(rise) * Math.cos(turn(k, up)) * WIDE / 2, Math.cos(rise) * WIDE / 2, -Math.sin(rise) * Math.sin(turn(k, up)) * WIDE / 2};
    }

    /** A rib cut across: its outer edge, then its inner one. */
    private static double[][] section(double[] outer, double[] inner, double[] side) {
        return new double[][] {plus(outer, side, -1), plus(outer, side, 1), plus(inner, side, 1), plus(inner, side, -1)};
    }

    private static double[][] foot(int k, int up, double out) {
        double[] rise = {0, FOOT, 0};
        double[] outer = at(0, k, up, out);
        double[] inner = at(0, k, up, out - FOOT_DEEP);
        return new double[][] {outer, plus(outer, rise, 1), plus(inner, rise, 1), inner};
    }

    private static float[] line(double[] a, double[] b) {
        return new float[] {(float) a[0], (float) a[1], (float) a[2], (float) b[0], (float) b[1], (float) b[2]};
    }

    /** The four long sides of a bar from one cut across to the next. Its ends are inside the bars it meets. */
    private static void bar(List<Sheet> sheets, double[][] start, double[][] end) {
        double[] middle = new double[3];
        for (int i = 0; i < 4; i++) {
            middle = plus(plus(middle, start[i], 0.125), end[i], 0.125);
        }
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            double[] along = unit(plus(plus(plus(end[i], end[next], 1), start[i], -1), start[next], -1));
            // Square to the bar, not along its cut end: a ring's bars are cut at a slant.
            double[] cut = plus(start[next], start[i], -1);
            double[] across = plus(cut, along, -dot(cut, along));
            sheets.add(facing(new double[][] {start[i], start[next], end[next], end[i]}, middle, start[i], along, plus(new double[3], across, 1 / dot(across, across)), i % 2 == 0));
        }
    }

    /** A sheet that faces away from {@code middle}. */
    private static Sheet facing(double[][] corners, double[] middle, @Nullable double[] from, @Nullable double[] along, @Nullable double[] across, boolean lit) {
        double[] a = plus(corners[1], corners[0], -1);
        double[] b = plus(corners[2], corners[0], -1);
        double[] normal = unit(new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]});
        if (dot(normal, plus(corners[0], middle, -1)) >= 0) {
            return new Sheet(corners, normal, from, along, across, lit);
        }
        double[][] back = new double[corners.length][];
        for (int i = 0; i < back.length; i++) {
            back[i] = corners[back.length - 1 - i];
        }
        return new Sheet(back, new double[] {-normal[0], -normal[1], -normal[2]}, from, along, across, lit);
    }

    private static double[] plus(double[] a, double[] b, double times) {
        return new double[] {a[0] + b[0] * times, a[1] + b[1] * times, a[2] + b[2] * times};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] unit(double[] a) {
        return plus(new double[3], a, 1 / Math.sqrt(dot(a, a)));
    }

    /** What of a sheet lies in a box, by its middle and half its width; null for none worth drawing. */
    @Nullable
    private static double[][] within(double[][] corners, double[] middle, double half) {
        double[][] left = corners;
        for (int axis = 0; axis < 3; axis++) {
            for (int way = -1; way <= 1; way += 2) {
                List<double[]> kept = new ArrayList<>();
                for (int i = 0; i < left.length; i++) {
                    double[] here = left[i];
                    double[] next = left[(i + 1) % left.length];
                    double in = half - way * (here[axis] - middle[axis]);
                    double then = half - way * (next[axis] - middle[axis]);
                    if (in >= 0) {
                        kept.add(here);
                    }
                    if (in > 0 && then < 0 || in < 0 && then > 0) {
                        kept.add(plus(here, plus(next, here, -1), in / (in - then)));
                    }
                }
                left = kept.toArray(double[][]::new);
            }
        }
        return left.length > 2 && area(left) > NOTHING ? left : null;
    }

    private static double area(double[][] corners) {
        double[] twice = new double[3];
        for (int i = 1; i + 1 < corners.length; i++) {
            double[] a = plus(corners[i], corners[0], -1);
            double[] b = plus(corners[i + 1], corners[0], -1);
            twice = plus(twice, new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}, 1);
        }
        return Math.sqrt(dot(twice, twice)) / 2;
    }

    private record Shard(Sheet of, double[][] corners) {}

    private static Map<Vec3i, Cell> cut(List<Sheet> sheets) {
        Map<Vec3i, List<Shard>> all = new LinkedHashMap<>();
        Map<Vec3i, Double> glass = new LinkedHashMap<>();
        for (Sheet sheet : sheets) {
            int[] low = {99, 99, 99};
            int[] high = {-99, -99, -99};
            for (double[] corner : sheet.corners()) {
                for (int axis = 0; axis < 3; axis++) {
                    low[axis] = Math.min(low[axis], (int) Math.floor(corner[axis] + 0.5));
                    high[axis] = Math.max(high[axis], (int) Math.floor(corner[axis] + 0.5));
                }
            }
            for (int x = low[0]; x <= high[0]; x++) {
                for (int y = low[1]; y <= high[1]; y++) {
                    for (int z = low[2]; z <= high[2]; z++) {
                        double[][] part = within(sheet.corners(), new double[] {x, y, z}, 0.5);
                        if (part != null) {
                            all.computeIfAbsent(new Vec3i(x, y, z), at -> new ArrayList<>()).add(new Shard(sheet, part));
                            if (sheet.along() == null) {
                                glass.merge(new Vec3i(x, y, z), area(part), Double::sum);
                            }
                        }
                    }
                }
            }
        }
        Map<Vec3i, List<Part>> parts = new LinkedHashMap<>();
        glass.forEach((at, area) -> {
            if (area > SLIVER) {
                parts.put(at, new ArrayList<>());
            }
        });
        all.forEach((at, shards) -> {
            Vec3i by = at;
            if (!parts.containsKey(at)) {
                for (Vec3i cell : parts.keySet()) {
                    by = by == at || cell.distSqr(at) < by.distSqr(at) ? cell : by;
                }
            }
            for (Shard shard : shards) {
                parts.get(by).add(part(shard, at, by));
            }
        });
        Map<Vec3i, Integer> takes = takes(parts.keySet(), glass);
        Map<Vec3i, Cell> cells = new LinkedHashMap<>();
        parts.forEach((at, drawn) -> {
            int halves = (int) cubes(all.get(at), at, 2, -1L);
            cells.put(at, new Cell(halves, cubes(all.get(at), at, 4, quartersOf(halves)), takes.get(at), List.copyOf(drawn)));
        });
        return java.util.Collections.unmodifiableMap(cells);
    }

    /**
     * How many Viewports each block takes: together as many as there are square blocks of glass, near enough. Blocks that a turn or a mirror puts in
     * each other's place take the same, or a dome taken apart, turned over and taken apart again would give back more than went in.
     */
    private static Map<Vec3i, Integer> takes(Set<Vec3i> cells, Map<Vec3i, Double> glass) {
        Map<Vec3i, List<Vec3i>> alike = new LinkedHashMap<>();
        for (Vec3i at : cells) {
            int x = Math.abs(at.getX());
            int z = Math.abs(at.getZ());
            alike.computeIfAbsent(new Vec3i(Math.max(x, z), at.getY(), Math.min(x, z)), first -> new ArrayList<>()).add(at);
        }
        List<Vec3i> order = new ArrayList<>(alike.keySet());
        // The large groups first, so that the small ones settle what is left over.
        order.sort(Comparator.<Vec3i>comparingInt(first -> -alike.get(first).size()).thenComparingInt(Vec3i::getY).thenComparingInt(Vec3i::getX).thenComparingInt(Vec3i::getZ));
        Map<Vec3i, Integer> takes = new LinkedHashMap<>();
        double owed = 0;
        for (Vec3i first : order) {
            List<Vec3i> group = alike.get(first);
            for (Vec3i at : group) {
                owed += glass.get(at);
            }
            int each = Math.clamp(Math.round(owed / group.size()), 0, DEAREST);
            owed -= each * group.size();
            group.forEach(at -> takes.put(at, each));
        }
        return takes;
    }

    /** Every quarter cube of these half cubes. */
    private static long quartersOf(int halves) {
        long quarters = 0;
        for (int i = 0; i < 64; i++) {
            int half = (i & 3) / 2 + 2 * ((i >> 2 & 3) / 2) + 4 * ((i >> 4) / 2);
            quarters |= (halves & 1 << half) != 0 ? 1L << i : 0;
        }
        return quarters;
    }

    /**
     * Which little cubes of a block the glass passes through, {@code side} of them to an edge: x counts first, then z, then y. The fullest always is one.
     * Only those of {@code of} count: a sliver too small for its half cube would stop a body where a ship flies through.
     */
    private static long cubes(List<Shard> shards, Vec3i at, int side, long of) {
        double[] area = new double[side * side * side];
        double half = 0.5 / side;
        int[] corner = {at.getX(), at.getY(), at.getZ()};
        for (Shard shard : shards) {
            if (shard.of().along() != null) {
                continue;
            }
            // Only the cubes it can reach: cutting a sheet up is what takes the time.
            int[] low = {side - 1, side - 1, side - 1};
            int[] high = {0, 0, 0};
            for (double[] point : shard.corners()) {
                for (int axis = 0; axis < 3; axis++) {
                    int place = Math.clamp((int) Math.floor((point[axis] - corner[axis] + 0.5) * side), 0, side - 1);
                    low[axis] = Math.min(low[axis], place);
                    high[axis] = Math.max(high[axis], place);
                }
            }
            for (int y = low[1]; y <= high[1]; y++) {
                for (int z = low[2]; z <= high[2]; z++) {
                    for (int x = low[0]; x <= high[0]; x++) {
                        double[][] in = within(shard.corners(), new double[] {corner[0] - 0.5 + half * (2 * x + 1), corner[1] - 0.5 + half * (2 * y + 1), corner[2] - 0.5 + half * (2 * z + 1)}, half);
                        area[x + side * z + side * side * y] += in == null ? 0 : area(in);
                    }
                }
            }
        }
        long cubes = 0;
        int most = Long.numberOfTrailingZeros(of);
        for (int i = 0; i < area.length; i++) {
            if ((of & 1L << i) == 0) {
                continue;
            }
            cubes |= area[i] > TOUCH * 4 / side / side ? 1L << i : 0;
            most = area[i] > area[most] ? i : most;
        }
        return cubes | 1L << most;
    }

    /** A shard of the block {@code at}, drawn by the block {@code by}. */
    private static Part part(Shard shard, Vec3i at, Vec3i by) {
        Sheet of = shard.of();
        int count = shard.corners().length;
        float[] corners = new float[3 * count];
        float[] uv = new float[2 * count];
        double least = Double.MAX_VALUE;
        double most = -Double.MAX_VALUE;
        double[] normal = of.normal();
        boolean flat = Math.abs(normal[1]) >= Math.max(Math.abs(normal[0]), Math.abs(normal[2]));
        boolean side = !flat && Math.abs(normal[0]) >= Math.abs(normal[2]);
        for (int i = 0; i < count; i++) {
            double[] corner = shard.corners()[i];
            corners[3 * i] = (float) (corner[0] - by.getX());
            corners[3 * i + 1] = (float) (corner[1] - by.getY());
            corners[3 * i + 2] = (float) (corner[2] - by.getZ());
            if (of.along() == null) {
                uv[2 * i] = (float) (side ? tile(corner[2], at.getZ()) : tile(corner[0], at.getX()));
                uv[2 * i + 1] = (float) (flat ? tile(corner[2], at.getZ()) : 4 - tile(corner[1], at.getY()));
            } else {
                double[] from = plus(corner, of.from(), -1);
                double along = dot(from, of.along());
                least = Math.min(least, along);
                most = Math.max(most, along);
                uv[2 * i] = (float) along;
                uv[2 * i + 1] = (float) Math.clamp(dot(from, of.across()), 0, 1);
            }
        }
        if (of.along() != null) {
            for (int i = 0; i < count; i++) {
                uv[2 * i] = (float) Math.clamp((uv[2 * i] - least) / Math.max(1, most - least), 0, 1);
            }
        }
        return new Part(of.along() != null, of.lit(), corners, uv, (float) normal[0], (float) normal[1], (float) normal[2]);
    }

    /** A place in the block {@code block} on a sheet that begins again every four blocks. */
    private static double tile(double at, int block) {
        return Math.floorMod(block, 4) + Math.clamp(at + 0.5 - block, 0, 1);
    }

    /** What is at {@code x, y, z} of a dome on the ground, in one that rises {@code up} instead: {@code out} three numbers from {@code at} on. A turn, never a mirror. */
    public static void turn(float x, float y, float z, Direction up, float[] out, int at) {
        switch (up) {
            case UP -> set(out, at, x, y, z);
            case DOWN -> set(out, at, x, -y, -z);
            case NORTH -> set(out, at, x, z, -y);
            case SOUTH -> set(out, at, x, -z, y);
            case EAST -> set(out, at, y, -x, z);
            case WEST -> set(out, at, -y, x, z);
        }
    }

    private static void set(float[] out, int at, float x, float y, float z) {
        out[at] = x;
        out[at + 1] = y;
        out[at + 2] = z;
    }

    static Vec3i turn(Vec3i at, Direction up) {
        float[] out = new float[3];
        turn(at.getX(), at.getY(), at.getZ(), up, out, 0);
        return new Vec3i(Math.round(out[0]), Math.round(out[1]), Math.round(out[2]));
    }

    /** Where the block {@code at} of a dome that rises {@code up} is in one on the ground: {@link #turn(Vec3i, Direction)} back. */
    static Vec3i back(Vec3i at, Direction up) {
        int x = at.getX();
        int y = at.getY();
        int z = at.getZ();
        return switch (up) {
            case UP -> at;
            case DOWN -> new Vec3i(x, -y, -z);
            case NORTH -> new Vec3i(x, -z, y);
            case SOUTH -> new Vec3i(x, z, -y);
            case EAST -> new Vec3i(-y, x, z);
            case WEST -> new Vec3i(y, -x, z);
        };
    }

    /** The little cubes of a cell of a dome on the ground, {@code side} to an edge, in one that rises {@code up}. */
    static long turn(long cubes, int side, Direction up) {
        long out = 0;
        float[] at = new float[3];
        int far = side - 1;
        for (int i = 0; i < side * side * side; i++) {
            if ((cubes & 1L << i) != 0) {
                turn(2 * (i % side) - far, 2 * (i / side / side) - far, 2 * (i / side % side) - far, up, at, 0);
                out |= 1L << (Math.round(at[0]) + far) / 2 + side * ((Math.round(at[2]) + far) / 2) + side * side * ((Math.round(at[1]) + far) / 2);
            }
        }
        return out;
    }
}
