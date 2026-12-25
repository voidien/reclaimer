package com.voidreclaimer.hull.tube;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The shape of one part of a station tube, before it is turned: an eight-sided tube {@link #width} blocks across, its walls a block thick, cut into
 * the blocks it is built of. It runs along x, a bend turns toward z, and the way through starts at the block 0, 0, 0. Every wall ends where a block
 * does on the inside, so a hatch, a lamp or a floor fits a tube as it does any room, and only the outside is round.
 *
 * <p>A block's {@code spot} is its place in {@link #cells} and its {@code turn} a place in {@link #turns}: both are saved in block states, so
 * neither list may ever change its order for a part that exists ({@code TubePartTest} holds them).
 */
public final class TubePart {
    /** A flat side of one block of a part: its corners within the block (0 to 1), where they are on the picture, and the side of the block it lies in, if in one. */
    public record Face(List<Vec3> corners, Vec3 out, TubeSkin skin, float[] u, float[] v, @Nullable Direction on) {
        /** Whether it slants, and is no side of a rib or a block. */
        public boolean isSlope() {
            return Math.max(Math.abs(out.x), Math.max(Math.abs(out.y), Math.abs(out.z))) < 0.99;
        }
}

    /** How far the plates lie behind the ribs, and how wide half a rib is. */
    private static final double SUNK = 1 / 16.0;
    private static final double RIB = 1.5 / 16;
    /** The frame round a window's glass, and how deep the glass lies. */
    private static final double FRAME = 2 / 16.0;
    private static final double GLASS = 6 / 16.0;
    private static final double SLANT = Math.sqrt(0.5);
    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Y = new Vec3(0, 1, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);

    /** The block of a Docking Collar that has its box: the one that tells which way up the ring is. */
    public static final Vec3i BOX = new Vec3i(0, -1, 0);

    private final TubeKind kind;
    private final int width;
    /** Blocks from the middle one to the outside. */
    private final int half;
    /** Steps a block that a body meets a slope in: fewer where it slants two ways, or a block would be forty boxes. */
    private final int steps;
    private final List<Vec3i> cells;
    /** The cells the hull only just reaches into. */
    private final List<Vec3i> slivers = new ArrayList<>();
    private final List<TubePort> ports;
    private final List<TubeTurn> turns;
    /** What it takes up, and what is drawn of it: ribs before plates. */
    private final List<Convex> hull = new ArrayList<>();
    private final List<Convex> drawn = new ArrayList<>();
    /** For each of the 48 turns, the place in {@link #turns} of the one that looks the same, and what each block's place becomes. */
    private final int[] sameAs = new int[TubeTurn.ALL.size()];
    private final int[][] moved = new int[TubeTurn.ALL.size()][];

    public TubePart(TubeKind kind, int width) {
        this.kind = kind;
        this.width = width;
        this.half = width / 2;
        this.steps = kind == TubeKind.SECTION || kind == TubeKind.WINDOW || kind == TubeKind.CROSSING || kind == TubeKind.COLLAR ? 8 : 4;
        build();
        List<Vec3i> all = new ArrayList<>();
        int reach = 3 * half + 4;
        for (int x = -half - 2; x <= reach; x++) {
            for (int y = -half; y <= half; y++) {
                for (int z = -half - 2; z <= reach; z++) {
                    Vec3i cell = new Vec3i(x, y, z);
                    if (!within(cell) || isOpen(cell)) {
                        continue;
                    }
                    // A sliver of a corner is no block of its own, which nobody could aim at: the one beside it draws it.
                    if (filled(cell) >= steps * steps * steps / 32) {
                        all.add(cell);
                    } else {
                        slivers.add(cell);
                    }
                }
            }
        }
        all.sort(Comparator.<Vec3i>comparingInt(Vec3i::getX).thenComparingInt(Vec3i::getY).thenComparingInt(Vec3i::getZ));
        this.cells = List.copyOf(all);
        this.ports = List.copyOf(openEnds());
        this.turns = List.copyOf(waysRound());
    }

    public TubeKind kind() {
        return kind;
    }

    public int width() {
        return width;
    }

    /** Its blocks, by {@code spot}. */
    public List<Vec3i> cells() {
        return cells;
    }

    /** The ways it can lie that look different, by {@code turn}. */
    public List<TubeTurn> turns() {
        return turns;
    }

    public List<TubePort> ports() {
        return ports;
    }

    private boolean isBend() {
        return kind == TubeKind.BEND || kind == TubeKind.LONG_BEND;
    }

    /** Whether {@code cell} is one this part answers for: it stops where the next one starts. */
    boolean within(Vec3i cell) {
        int x = cell.getX();
        int z = cell.getZ();
        return switch (kind) {
            case SECTION, WINDOW, CAP, COLLAR -> x == 0;
            case CROSSING -> x >= 0 && x < width && Math.abs(z) <= half;
            case BEND, LONG_BEND -> x >= 0 && x + z <= lastRow();
            case DIAGONAL -> x + z == 0 || x + z == 1;
        };
    }

    /** The last row of blocks across a bend's slanting end, by x + z. */
    private int lastRow() {
        return half + (kind == TubeKind.LONG_BEND ? 2 : 1);
    }

    /** Whether {@code cell} is part of the way through: air. */
    public boolean isOpen(Vec3i cell) {
        int x = cell.getX();
        int z = cell.getZ();
        if (!within(cell) || Math.abs(cell.getY()) >= half) {
            return false;
        }
        boolean straight = Math.abs(z) < half;
        return switch (kind) {
            case SECTION, WINDOW, COLLAR -> straight;
            case CAP -> false;
            case CROSSING -> straight || Math.abs(x - half) < half;
            case DIAGONAL -> slanting(z - x);
            // Before the bend's own middle the way is straight, after it slanting; the line between them leans an eighth of a turn's half.
            case BEND, LONG_BEND -> straight && x < half || slanting(z - x + half) && (x + 0.5 - half) * (1 + SLANT) + z * SLANT >= 0;
        };
    }

    private boolean slanting(int off) {
        return off >= 1 - half && off <= half;
    }

    private void build() {
        double end = width;
        switch (kind) {
            case SECTION, WINDOW -> {
                tube(middle(0), X, Z, X, 0, List.of(end(X, 1), end(X.scale(-1), 0)));
                ribs(middle(0), X, Z, X, 0, 1);
            }
            case CAP -> {
                hull.add(narrowing(0));
                drawn.add(rib(middle(0), X, Z, X, 0));
                drawn.add(narrowing(SUNK));
            }
            case COLLAR -> {
                hull.add(new Convex(with(outline(middle(0), X, Z, 0, TubeSkin.PLATE, X, 0), end(X, 1), end(X.scale(-1), 0))));
                drawn.add(new Convex(with(outline(middle(0), X, Z, 3 * SUNK, TubeSkin.PLATE, X, 0), end(X, 1), end(X.scale(-1), 0))));
                drawn.add(rib(middle(0), X, Z, X, 0));
                drawn.add(new Convex(with(outline(middle(0), X, Z, SUNK, TubeSkin.BRASS, X, 0), new Convex.Side(X, 0.6875, TubeSkin.BRASS, Z, Y, 0), new Convex.Side(X.scale(-1), -0.4375, TubeSkin.BRASS, Z, Y, 0))));
                for (Vec3 out : List.of(Y, Z, Z.scale(-1), Y.scale(-1))) {
                    boolean box = out.y < 0;
                    Vec3 aside = Math.abs(out.y) > 0.5 ? Z : Y;
                    TubeSkin skin = box ? TubeSkin.BRASS : TubeSkin.LATCH;
                    double wide = box ? 0.4375 : 0.1875;
                    Vec3 at = middle(0);
                    drawn.add(new Convex(List.of(new Convex.Side(out, out.dot(at) + width / 2.0, skin, X, aside, 0),
                            new Convex.Side(out.scale(-1), -out.dot(at) - width / 2.0 + 5 * SUNK, skin, X, aside, 0),
                            new Convex.Side(aside, aside.dot(at) + wide, skin, X, out, 0), new Convex.Side(aside.scale(-1), -aside.dot(at) + wide, skin, X, out, 0),
                            new Convex.Side(X, 1, skin, aside, out, 0), new Convex.Side(X.scale(-1), box ? -0.25 : -0.3125, skin, aside, out, 0))));
                }
            }
            case CROSSING -> {
                tube(middle(0), X, Z, X, 0, List.of(end(X, end), end(X.scale(-1), 0)));
                tube(new Vec3(half + 0.5, 0.5, 0), Z, X, Z, 0, List.of(end(Z, half + 1), end(Z.scale(-1), half)));
                ribs(middle(0), X, Z, X, 0, end);
                ribs(new Vec3(half + 0.5, 0.5, 0), Z, X, Z, -half, half + 1);
            }
            case DIAGONAL -> {
                tube(middle(0), new Vec3(SLANT, 0, SLANT), new Vec3(SLANT, 0, -SLANT), new Vec3(1, 0, 1), 0.5, List.of());
                ribs(middle(0), new Vec3(SLANT, 0, SLANT), new Vec3(SLANT, 0, -SLANT), new Vec3(1, 0, 1), 0.5, 2.5);
            }
            case BEND, LONG_BEND -> {
                Vec3 turn = middle(half);
                Vec3 slant = new Vec3(SLANT, 0, SLANT);
                Vec3 lean = X.add(slant).normalize();
                double stop = lastRow() + 1.5;
                tube(middle(0), X, Z, X, 0, List.of(end(X.scale(-1), 0), end(lean, lean.dot(turn))));
                tube(turn, slant, new Vec3(SLANT, 0, -SLANT), new Vec3(1, 0, 1), stop, List.of(end(lean.scale(-1), -lean.dot(turn))));
                drawn.add(rib(middle(0), X, Z, X, 0));
                drawn.add(rib(turn, slant, new Vec3(SLANT, 0, -SLANT), new Vec3(1, 0, 1), stop));
            }
        }
        // Ribs first: where one lies over a plate it is the rib that shows.
        drawn.sort(Comparator.comparingInt(solid -> switch (solid.sides().get(0).skin()) {
            case LATCH -> -2;
            case BRASS -> solid.sides().size() == 6 ? -2 : -1;
            case RIB -> 0;
            default -> 1;
        }));
    }

    private static List<Convex.Side> with(List<Convex.Side> sides, Convex.Side... more) {
        sides.addAll(List.of(more));
        return sides;
    }

    private static Vec3 middle(double x) {
        return new Vec3(x, 0.5, 0.5);
    }

    private static Convex.Side end(Vec3 out, double far) {
        boolean overZ = Math.abs(out.z) > 0.9;
        return new Convex.Side(out, far, TubeSkin.END, overZ ? X : Z, Y, 0);
    }

    /** A length of tube with its hollow filled in: its outline for the hull, and its plates sunk a little behind that. */
    private void tube(Vec3 through, Vec3 way, Vec3 aside, Vec3 along, double from, List<Convex.Side> ends) {
        for (double sunk : new double[] {0, SUNK}) {
            List<Convex.Side> sides = outline(through, way, aside, sunk, TubeSkin.PLATE, along.x + along.z > 1 ? along.scale(0.5) : along, along.x + along.z > 1 ? from / 2 : from);
            sides.addAll(ends);
            (sunk == 0 ? hull : drawn).add(new Convex(sides));
        }
    }

    /** Its eight sides, round the line through {@code through} along {@code way}. */
    private List<Convex.Side> outline(Vec3 through, Vec3 way, Vec3 aside, double sunk, TubeSkin skin, Vec3 along, double shift) {
        double flat = width / 2.0;
        // How much is cut off a corner, both ways: whole blocks for a narrow tube, near enough an even eight-sided one for a wide one.
        double cut = half * 0.5 + 0.5;
        List<Convex.Side> sides = new ArrayList<>();
        for (int up = -1; up <= 1; up++) {
            for (int side = -1; side <= 1; side++) {
                if (up == 0 && side == 0) {
                    continue;
                }
                boolean corner = up != 0 && side != 0;
                Vec3 out = Y.scale(up).add(aside.scale(side)).scale(corner ? SLANT : 1);
                double far = (corner ? (2 * flat - cut) * SLANT : flat) - sunk;
                Vec3 across = corner ? way.cross(out) : up == 0 ? Y : aside;
                sides.add(new Convex.Side(out, out.dot(through) + far, skin, along, across, shift));
            }
        }
        return sides;
    }

    private void ribs(Vec3 through, Vec3 way, Vec3 aside, Vec3 along, double first, double last) {
        drawn.add(rib(through, way, aside, along, first));
        drawn.add(rib(through, way, aside, along, last));
    }

    /** A rib round the tube where {@code along} comes to {@code at}. */
    private Convex rib(Vec3 through, Vec3 way, Vec3 aside, Vec3 along, double at) {
        List<Convex.Side> sides = outline(through, way, aside, 0, TubeSkin.RIB, along, at);
        boolean slant = along.x + along.z > 1;
        double far = slant ? at * SLANT : at;
        boolean straightEnd = !slant;
        // At a straight end the other half is the next part's, or nobody's.
        boolean isLast = straightEnd && at == (kind == TubeKind.CROSSING ? Math.abs(way.x) > 0.5 ? width : half + 1 : 1);
        Vec3 across = Y;
        Vec3 over = slant ? aside : Math.abs(way.z) > 0.9 ? X : Z;
        sides.add(new Convex.Side(way, straightEnd && isLast ? far : far + RIB, straightEnd && isLast ? TubeSkin.END : TubeSkin.RIB, over, across, 0));
        sides.add(new Convex.Side(way.scale(-1), straightEnd && !isLast ? -far : -(far - RIB), straightEnd && !isLast ? TubeSkin.END : TubeSkin.RIB, over, across, 0));
        return new Convex(sides);
    }

    /** The closed end: a tube for a third of its length, then narrowing. */
    private Convex narrowing(double sunk) {
        List<Convex.Side> sides = outline(middle(0), X, Z, sunk, TubeSkin.PLATE, X, 0);
        double in = half == 1 ? 0.5 : 0.625;
        double start = 0.3125;
        for (Convex.Side side : List.copyOf(sides)) {
            Vec3 out = side.out().scale(1 - start).add(X.scale(in)).normalize();
            // Through the line where the slope starts, which is on this side's plane at x = start.
            Vec3 on = side.out().scale(side.far()).add(X.scale(start));
            sides.add(new Convex.Side(out, out.dot(on), TubeSkin.PLATE, X, side.across(), 0));
        }
        sides.add(end(X, 1));
        sides.add(end(X.scale(-1), 0));
        return new Convex(sides);
    }

    private List<TubePort> openEnds() {
        TubePort back = new TubePort(new Vec3i(-1, 0, 0), Direction.WEST, null);
        return switch (kind) {
            case SECTION, WINDOW -> List.of(back, new TubePort(new Vec3i(1, 0, 0), Direction.EAST, null));
            case CAP, COLLAR -> List.of(back);
            case CROSSING -> List.of(back, new TubePort(new Vec3i(width, 0, 0), Direction.EAST, null), new TubePort(new Vec3i(half, 0, half + 1), Direction.SOUTH, null),
                    new TubePort(new Vec3i(half, 0, -half - 1), Direction.NORTH, null));
            case BEND -> List.of(back, new TubePort(new Vec3i(half + 1, 0, 1), Direction.EAST, Direction.SOUTH));
            case LONG_BEND -> List.of(back, new TubePort(new Vec3i(half + 1, 0, 2), Direction.SOUTH, Direction.EAST));
            case DIAGONAL -> List.of(new TubePort(new Vec3i(-1, 0, 0), Direction.WEST, Direction.NORTH), new TubePort(new Vec3i(1, 0, 1), Direction.EAST, Direction.SOUTH));
        };
    }

    // What a body meets

    private boolean solid(Vec3i cell, int x, int y, int z) {
        Vec3 at = new Vec3(cell.getX() + (x + 0.5) / steps, cell.getY() + (y + 0.5) / steps, cell.getZ() + (z + 0.5) / steps);
        return hull.stream().anyMatch(part -> part.holds(at));
    }

    private int filled(Vec3i cell) {
        int count = 0;
        for (int i = 0; i < steps * steps * steps; i++) {
            count += solid(cell, i % steps, i / steps % steps, i / steps / steps) ? 1 : 0;
        }
        return count;
    }

    /** Whether the block at {@code spot} has glass in it. */
    public boolean isGlazed(int spot) {
        Vec3i cell = cells.get(spot);
        return kind == TubeKind.WINDOW && (cell.getY() == 0 || cell.getZ() == 0);
    }

    /** What the block at {@code spot} takes up, in boxes; with {@code open}, what stops light: without a window's glass and the gap before it. */
    public List<AABB> boxes(int spot, boolean open) {
        Vec3i cell = cells.get(spot);
        boolean[][][] in = new boolean[steps][steps][steps];
        for (int x = 0; x < steps; x++) {
            for (int y = 0; y < steps; y++) {
                for (int z = 0; z < steps; z++) {
                    boolean gap = open && isGlazed(spot) && x >= 1 && x < steps - 1 && (cell.getY() == 0 ? y >= 1 && y < steps - 1 : z >= 1 && z < steps - 1);
                    in[x][y][z] = !gap && solid(cell, x, y, z);
                }
            }
        }
        if (open && filled(cell) == steps * steps * steps) {
            // A slope that only grazes the block's corner takes no step off it, and as a whole block it would be dark: its outermost step lets light in.
            for (Face face : faces(spot)) {
                if (face.isSlope()) {
                    in[face.out().x > 0 ? steps - 1 : 0][face.out().y > 0 ? steps - 1 : 0][face.out().z > 0 ? steps - 1 : 0] = false;
                }
            }
        }
        List<AABB> boxes = new ArrayList<>();
        for (int y = 0; y < steps; y++) {
            for (int z = 0; z < steps; z++) {
                for (int x = 0; x < steps; x++) {
                    if (in[x][y][z]) {
                        boxes.add(taken(in, x, y, z));
                    }
                }
            }
        }
        return boxes;
    }

    /** The biggest box from this corner on, grown along x, then z, then y; what it takes is taken out. */
    private AABB taken(boolean[][][] in, int x, int y, int z) {
        int toX = x + 1;
        while (toX < steps && in[toX][y][z]) {
            toX++;
        }
        int toZ = z + 1;
        while (toZ < steps && whole(in, x, toX, y, y + 1, toZ, toZ + 1)) {
            toZ++;
        }
        int toY = y + 1;
        while (toY < steps && whole(in, x, toX, toY, toY + 1, z, toZ)) {
            toY++;
        }
        for (int i = x; i < toX; i++) {
            for (int j = y; j < toY; j++) {
                for (int k = z; k < toZ; k++) {
                    in[i][j][k] = false;
                }
            }
        }
        double step = 1.0 / steps;
        return new AABB(x * step, y * step, z * step, toX * step, toY * step, toZ * step);
    }

    private static boolean whole(boolean[][][] in, int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                for (int z = z0; z < z1; z++) {
                    if (!in[x][y][z]) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    // What is seen

    /** The sides of the block at {@code spot}, as drawn. */
    public List<Face> faces(int spot) {
        Vec3i cell = cells.get(spot);
        List<Convex> solids = new ArrayList<>(drawn);
        if (isGlazed(spot)) {
            Vec3 aside = cell.getY() == 0 ? Y : Z;
            solids = new ArrayList<>();
            for (Convex solid : drawn) {
                solids.add(solid.and(edge(X, FRAME)));
                solids.add(solid.and(edge(X.scale(-1), FRAME - 1)));
                solids.add(solid.and(edge(aside, FRAME), edge(X.scale(-1), -FRAME), edge(X, 1 - FRAME)));
                solids.add(solid.and(edge(aside.scale(-1), FRAME - 1), edge(X.scale(-1), -FRAME), edge(X, 1 - FRAME)));
            }
        }
        List<Face> faces = new ArrayList<>();
        java.util.Set<Direction> joined = java.util.EnumSet.noneOf(Direction.class);
        for (Vec3i sliver : slivers) {
            Direction toward = beside(sliver);
            if (toward != null && sliver.relative(toward).equals(cell)) {
                joined.add(toward.getOpposite());
                faces(sliver, cell, solids, java.util.Set.of(toward)).forEach(face -> faces.add(new Face(face.corners(), face.out(), face.skin(), face.u(), face.v(), null)));
            }
        }
        faces.addAll(faces(cell, cell, solids, joined));
        if (isGlazed(spot)) {
            glass(cell, faces);
        }
        return faces;
    }

    private static Convex.Side edge(Vec3 out, double far) {
        Vec3 across = Math.abs(out.x) > 0.9 ? Y : X;
        return new Convex.Side(out, far, TubeSkin.RIB, across, new Vec3(1 - Math.abs(out.x) - across.x, 1 - Math.abs(out.y) - across.y, 1 - Math.abs(out.z) - across.z), 0);
    }

    private void glass(Vec3i cell, List<Face> faces) {
        Vec3 way = Vec3.atLowerCornerOf(cell).normalize();
        Vec3 aside = cell.getY() == 0 ? Y : Z;
        double far = width / 2.0 - GLASS;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 out = way.scale(side);
            List<Vec3> pane = Convex.sheet(out, out.dot(middle(0)) + side * far);
            for (Convex.Side edge : List.of(edge(X, 1 - FRAME), edge(X.scale(-1), -FRAME), edge(aside, 1 - FRAME), edge(aside.scale(-1), -FRAME))) {
                pane = Convex.clip(pane, edge.out(), edge.far());
            }
            faces.add(face(cell, pane, new Convex.Side(out, 0, TubeSkin.GLASS, X, aside, 0), null));
        }
    }

    /** Which way from {@code sliver} the block lies that draws it: the one it shares the most with; null when there is nothing to draw. */
    @Nullable
    private Direction beside(Vec3i sliver) {
        Direction best = null;
        double most = 1e-4;
        for (Direction on : Direction.values()) {
            if (!cells.contains(sliver.relative(on))) {
                continue;
            }
            double shared = faces(sliver, sliver, drawn, java.util.Set.of()).stream().filter(face -> face.on() == on).mapToDouble(face -> Convex.area(face.corners())).sum();
            if (shared > most) {
                most = shared;
                best = on;
            }
        }
        return best;
    }

    /** The sides of what is in {@code cell}, their corners from that of {@code from}, but for those on the sides {@code without}. */
    private List<Face> faces(Vec3i cell, Vec3i from, List<Convex> solids, java.util.Set<Direction> without) {
        List<Face> faces = new ArrayList<>();
        Vec3 low = Vec3.atLowerCornerOf(cell);
        List<Convex.Side> box = new ArrayList<>();
        for (Direction on : Direction.values()) {
            Vec3 out = Vec3.atLowerCornerOf(on.getNormal());
            boolean open = isOpen(cell.relative(on));
            Vec3 along = on.getAxis() == Direction.Axis.X ? Z : X;
            box.add(new Convex.Side(out, out.dot(low) + (on.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0), open ? TubeSkin.LINING : TubeSkin.END, along,
                    on.getAxis() == Direction.Axis.Y ? Z : Y, 0));
        }
        Convex block = new Convex(box);
        for (int i = 0; i < solids.size(); i++) {
            Convex solid = solids.get(i);
            for (Convex.Side side : solid.sides()) {
                List<Vec3> whole = block.within(solid.face(side));
                Direction on = on(box, whole);
                if (whole.size() < 3 || on != null && without.contains(on) || on != null && side.out().dot(Vec3.atLowerCornerOf(on.getNormal())) < 0) {
                    continue;
                }
                List<List<Vec3>> left = List.of(whole);
                for (int j = 0; j < solids.size(); j++) {
                    if (j != i) {
                        left = uncovered(left, side.out(), solids.get(j), j > i);
                    }
                }
                Convex.Side skin = on != null && side.skin() != TubeSkin.END && isOpen(cell.relative(on)) ? box.get(on.ordinal()) : side;
                left.forEach(part -> tiles(from, part, skin, on, faces));
            }
            for (Direction on : Direction.values()) {
                Convex.Side side = box.get(on.ordinal());
                if (without.contains(on) || solid.sides().stream().anyMatch(own -> Math.abs(own.out().dot(side.out())) > 1 - Convex.NEAR
                        && Math.abs(own.far() - side.far() * own.out().dot(side.out())) < Convex.NEAR)) {
                    continue;
                }
                List<Vec3> whole = solid.within(block.face(side));
                if (whole.size() < 3) {
                    continue;
                }
                List<List<Vec3>> left = List.of(whole);
                for (int j = 0; j < i; j++) {
                    left = uncovered(left, side.out(), solids.get(j), false);
                }
                left.forEach(part -> tiles(from, part, side, on, faces));
            }
        }
        return faces;
    }

    private static List<List<Vec3>> uncovered(List<List<Vec3>> parts, Vec3 out, Convex by, boolean keepShared) {
        List<List<Vec3>> left = new ArrayList<>();
        parts.forEach(part -> by.uncovered(part, out, keepShared, left));
        return left;
    }

    /** The side of the block that all of {@code face} lies in; null for none. */
    @Nullable
    private static Direction on(List<Convex.Side> box, List<Vec3> face) {
        for (Direction on : Direction.values()) {
            if (!face.isEmpty() && face.stream().allMatch(at -> Math.abs(box.get(on.ordinal()).over(at)) < 1e-5)) {
                return on;
            }
        }
        return null;
    }

    /** Cuts {@code face} where the picture it is painted with starts again, and adds what comes of it. */
    private static void tiles(Vec3i cell, List<Vec3> face, Convex.Side side, @Nullable Direction on, List<Face> into) {
        for (List<Vec3> strip : strips(face, side.along(), side.shift())) {
            for (List<Vec3> tile : strips(strip, side.across(), 0)) {
                into.add(face(cell, tile, side, on));
            }
        }
    }

    private static List<List<Vec3>> strips(List<Vec3> face, Vec3 along, double shift) {
        double least = face.stream().mapToDouble(along::dot).min().orElse(0) - shift;
        double most = face.stream().mapToDouble(along::dot).max().orElse(0) - shift;
        double length = along.length();
        Vec3 way = along.scale(1 / length);
        List<List<Vec3>> strips = new ArrayList<>();
        for (int at = (int) Math.floor(least + 1e-4); at < most - 1e-4; at++) {
            List<Vec3> strip = Convex.clip(Convex.clip(face, way, (at + 1 + shift) / length), way.scale(-1), -(at + shift) / length);
            if (strip.size() >= 3) {
                strips.add(strip);
            }
        }
        return strips;
    }

    private static Face face(Vec3i cell, List<Vec3> corners, Convex.Side side, @Nullable Direction on) {
        int count = corners.size();
        float[] u = new float[count];
        float[] v = new float[count];
        Vec3 middle = corners.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / count);
        double fromU = Math.floor(side.along().dot(middle) - side.shift());
        double fromV = Math.floor(side.across().dot(middle));
        List<Vec3> within = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            u[i] = (float) Math.clamp(side.along().dot(corners.get(i)) - side.shift() - fromU, 0, 1);
            v[i] = (float) Math.clamp(1 - (side.across().dot(corners.get(i)) - fromV), 0, 1);
            within.add(corners.get(i).subtract(Vec3.atLowerCornerOf(cell)));
        }
        return new Face(List.copyOf(within), side.out(), side.skin(), u, v, on);
    }

    /** The edges of the block at {@code spot}, six numbers each, within the block. */
    public float[] edges(int spot) {
        Vec3i cell = cells.get(spot);
        return edges(faces(cell, cell, hull, java.util.Set.of()), Vec3.ZERO);
    }

    /** The edges of the whole part, from the corner of its block 0, 0, 0. */
    public float[] edges() {
        List<Convex> closed = new ArrayList<>();
        Vec3 slant = new Vec3(SLANT, 0, SLANT);
        for (Convex solid : hull) {
            closed.add(kind == TubeKind.DIAGONAL ? solid.and(end(slant, 2.5 * SLANT), end(slant.scale(-1), -0.5 * SLANT)) : isBend() ? solid.and(end(slant, (lastRow() + 1.5) * SLANT)) : solid);
        }
        List<Face> faces = new ArrayList<>();
        for (int i = 0; i < closed.size(); i++) {
            for (Convex.Side side : closed.get(i).sides()) {
                List<List<Vec3>> left = List.of(closed.get(i).face(side));
                for (int j = 0; j < closed.size(); j++) {
                    left = j == i ? left : uncovered(left, side.out(), closed.get(j), j > i);
                }
                left.stream().filter(part -> part.size() >= 3).forEach(part -> faces.add(new Face(part, side.out(), side.skin(), new float[0], new float[0], null)));
            }
        }
        return edges(faces, Vec3.ZERO);
    }

    private static float[] edges(List<Face> faces, Vec3 from) {
        Set<List<Long>> seen = new HashSet<>();
        List<Float> out = new ArrayList<>();
        for (Face face : faces) {
            for (int i = 0; i < face.corners().size(); i++) {
                Vec3 a = face.corners().get(i).subtract(from);
                Vec3 b = face.corners().get((i + 1) % face.corners().size()).subtract(from);
                if (seen.add(key(a, b)) && seen.add(key(b, a))) {
                    for (Vec3 at : List.of(a, b)) {
                        out.addAll(List.of((float) at.x, (float) at.y, (float) at.z));
                    }
                }
            }
        }
        float[] edges = new float[out.size()];
        for (int i = 0; i < edges.length; i++) {
            edges[i] = out.get(i);
        }
        return edges;
    }

    private static List<Long> key(Vec3 a, Vec3 b) {
        return List.of(Math.round(a.x * 1000), Math.round(a.y * 1000), Math.round(a.z * 1000), Math.round(b.x * 1000), Math.round(b.y * 1000), Math.round(b.z * 1000));
    }

    // Turning

    /** Finds which of the 48 turns look the same, keeps one of each, and notes what the rest are of it. */
    private List<TubeTurn> waysRound() {
        List<int[]> same = new ArrayList<>();
        List<TubeTurn> sameTurns = new ArrayList<>();
        for (TubeTurn turn : TubeTurn.ALL) {
            int[] places = places(turn);
            if (places != null) {
                same.add(places);
                sameTurns.add(turn);
            }
        }
        List<TubeTurn> kept = new ArrayList<>();
        for (int i = 0; i < TubeTurn.ALL.size(); i++) {
            TubeTurn turn = TubeTurn.ALL.get(i);
            for (int k = 0; k < kept.size() && moved[i] == null; k++) {
                int at = sameTurns.indexOf(kept.get(k).back().after(turn));
                if (at >= 0) {
                    sameAs[i] = k;
                    moved[i] = same.get(at);
                }
            }
            if (moved[i] == null) {
                sameAs[i] = kept.size();
                moved[i] = same.get(sameTurns.indexOf(TubeTurn.NONE));
                kept.add(turn);
            }
        }
        return kept;
    }

    /** Where each block goes when the part is turned into itself; null if {@code turn} does not. */
    @Nullable
    private int[] places(TubeTurn turn) {
        Function<Vec3i, Vec3i> least = by -> cells.stream().map(turn::turn).reduce((a, b) -> new Vec3i(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()))).orElseThrow();
        Vec3i low = cells.stream().reduce((a, b) -> new Vec3i(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()))).orElseThrow();
        Vec3i from = low.subtract(least.apply(low));
        int[] places = new int[cells.size()];
        for (int i = 0; i < places.length; i++) {
            places[i] = cells.indexOf(turn.turn(cells.get(i)).offset(from));
            if (places[i] < 0 || filled(cells.get(i)) != filled(cells.get(places[i])) || isGlazed(i) != isGlazed(places[i])
                    || kind == TubeKind.COLLAR && cells.get(i).equals(BOX) != cells.get(places[i]).equals(BOX)) {
                return null;
            }
        }
        for (TubePort port : ports) {
            if (!ports.contains(port.turned(turn, from))) {
                return null;
            }
        }
        return places;
    }

    /** A block's place and turn, as one number each, once the whole part is turned by {@code by}. */
    public int[] turned(int turn, int spot, TubeTurn by) {
        int now = TubeTurn.ALL.indexOf(by.after(turns.get(turn)));
        return new int[] {sameAs[now], moved[now][spot]};
    }
}
