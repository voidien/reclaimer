package com.voidreclaimer.hull.tube;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TubePartTest {
    private static List<TubePart> all() {
        return java.util.Arrays.stream(TubeKind.values()).flatMap(kind -> java.util.stream.Stream.of(new TubePart(kind, 3), new TubePart(kind, 5)))
                .filter(part -> part.kind() != TubeKind.COLLAR || part.width() == 3).toList();
    }

    /** A saved piece is a place in these two lists: a part that exists may never change its order, or every tube in a world is scrambled. */
    @Test
    void theListsAStateCountsOnStayAsTheyAre() {
        StringBuilder is = new StringBuilder();
        for (TubePart part : all()) {
            assertTrue(part.turns().stream().allMatch(turn -> TubeTurn.ALL.indexOf(turn) < 24), part.kind() + " has a mirrored turn");
            is.append(part.kind()).append(part.width()).append(' ').append(part.cells().size()).append(' ').append(part.turns().size()).append(' ')
                    .append(Integer.toHexString((part.cells().toString() + part.turns()).hashCode())).append('\n');
        }
        assertEquals(LISTS, is.toString());
    }

    private static final String LISTS = """
            SECTION3 8 3 277dfee3
            SECTION5 16 3 e54e48f
            WINDOW3 8 3 277dfee3
            WINDOW5 16 3 e54e48f
            CAP3 9 6 9f5ff785
            CAP5 25 6 3824479f
            CROSSING3 22 3 87cd8830
            CROSSING5 62 3 2d7c2296
            BEND3 20 24 c000104f
            BEND5 56 24 163f97b4
            LONG_BEND3 26 24 6aa761d9
            LONG_BEND5 68 24 d2dcd55f
            DIAGONAL3 12 12 95d75367
            DIAGONAL5 24 12 7988985e
            COLLAR3 8 24 57d64156
            """;

    /** Eight bends close into a ring, with as many sections between them as you like; no two parts share a block, and no end is left. */
    @Test
    void eightBendsMakeARing() {
        for (int width : new int[] {3, 5}) {
            java.util.Map<TubeKind, TubePart> parts = new java.util.EnumMap<>(TubeKind.class);
            for (TubeKind kind : List.of(TubeKind.SECTION, TubeKind.BEND, TubeKind.LONG_BEND, TubeKind.DIAGONAL)) {
                parts.put(kind, new TubePart(kind, width));
            }
            for (int between = 0; between < 3; between++) {
                Set<Vec3i> taken = new HashSet<>();
                TubePort first = new TubePort(new Vec3i(0, 0, 0), Direction.EAST, null);
                TubePort end = first;
                Direction[] toward = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
                for (int quarter = 0; quarter < 4; quarter++) {
                    Vec3 aim = Vec3.atLowerCornerOf(toward[quarter].getNormal());
                    for (int i = 0; i < 2 * between + 2; i++) {
                        TubeKind kind = i == 0 || i == between + 1 ? TubeKind.BEND : TubeKind.SECTION;
                        TubePlan.Fit fit = TubePlan.fit(end, aim, kind, parts::get);
                        TubePart part = parts.get(fit.kind());
                        TubeTurn way = part.turns().get(fit.turn());
                        for (Vec3i cell : part.cells()) {
                            assertTrue(taken.add(way.turn(cell).offset(fit.start())), width + " across, " + between + " between: two parts share a block at " + quarter + "/" + i);
                        }
                        TubePort from = end.mate();
                        List<TubePort> ends = part.ports().stream().map(port -> port.turned(way, fit.start())).toList();
                        assertTrue(ends.contains(from), "a part does not join the end it was put on");
                        end = ends.stream().filter(port -> !port.equals(from)).findFirst().orElseThrow();
                    }
                }
                assertEquals(first, end, width + " across with " + between + " between: the ring does not close");
            }
        }
    }

    /** On any end and clicked on any side of it, a bend turns to that side, a crossing opens there and a collar has its box there. */
    @Test
    void aPartTurnsToTheSideClicked() {
        for (Direction way : Direction.values()) {
            TubePort end = new TubePort(new Vec3i(3, -2, 7), way, null);
            for (Direction side : Direction.values()) {
                if (side.getAxis() == way.getAxis()) {
                    continue;
                }
                for (TubeKind kind : List.of(TubeKind.BEND, TubeKind.CROSSING, TubeKind.COLLAR)) {
                    TubePart part = new TubePart(kind, 3);
                    TubePlan.Fit fit = TubePlan.fit(end, Vec3.atLowerCornerOf(side.getNormal()), kind, any -> part);
                    TubeTurn turn = part.turns().get(fit.turn());
                    boolean toward = kind == TubeKind.COLLAR ? turn.turn(TubePart.BOX).equals(side.getNormal()) && turn.turn(Direction.EAST) == way
                            : part.ports().stream().map(port -> port.turned(turn, fit.start())).anyMatch(port -> port.way() == side || port.step() == side);
                    assertTrue(toward, kind + " on an end going " + way + ", clicked on its " + side + " side, goes elsewhere");
                }
            }
        }
    }

    /** Turned or mirrored, every block of a part is still the block of that part that belongs where it now is. */
    @Test
    void aTurnedPartIsStillWhole() {
        for (TubePart part : all()) {
            for (TubeTurn by : TubeTurn.ALL) {
                for (int turn = 0; turn < part.turns().size(); turn++) {
                    Set<Vec3i> starts = new HashSet<>();
                    Set<Integer> turns = new HashSet<>();
                    for (int spot = 0; spot < part.cells().size(); spot++) {
                        int[] now = part.turned(turn, spot, by);
                        Vec3i at = by.turn(part.turns().get(turn).turn(part.cells().get(spot)));
                        starts.add(at.subtract(part.turns().get(now[0]).turn(part.cells().get(now[1]))));
                        turns.add(now[0]);
                    }
                    assertTrue(starts.size() == 1 && turns.size() == 1, part.kind() + " " + part.width() + " turned by " + by + " falls apart into " + starts + " " + turns);
                }
            }
        }
    }

    /** A Docking Collar's work is saved in the block with its box: however its ship is turned, that block and no other has it, and its face goes with it. */
    @Test
    void aCollarsBoxStaysTheSameBlock() {
        TubePart part = new TubePart(TubeKind.COLLAR, 3);
        int box = part.cells().indexOf(TubePart.BOX);
        assertEquals(24, part.turns().size());
        for (TubeTurn by : TubeTurn.ALL) {
            for (int turn = 0; turn < 24; turn++) {
                for (int spot = 0; spot < 8; spot++) {
                    int[] now = part.turned(turn, spot, by);
                    assertEquals(spot == box, now[1] == box, "the block at " + spot + " turned by " + by);
                    assertEquals(by.turn(part.turns().get(turn).turn(Direction.EAST)), part.turns().get(now[0]).turn(Direction.EAST));
                }
            }
        }
    }

    /** The sides drawn of each block close it: with no gap and none twice, what they face adds up to nothing. */
    @Test
    void everyBlockIsClosed() {
        for (TubePart part : all()) {
            for (int spot = 0; spot < part.cells().size(); spot++) {
                Vec3 sum = Vec3.ZERO;
                double volume = 0;
                for (TubePart.Face face : part.faces(spot)) {
                    if (face.skin() == TubeSkin.GLASS) {
                        continue;
                    }
                    double area = Convex.area(face.corners());
                    sum = sum.add(face.out().scale(area));
                    volume += face.out().dot(face.corners().get(0)) * area / 3;
                }
                double taken = part.boxes(spot, true).stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
                assertTrue(sum.length() < 1e-3 && volume > 0 && Math.abs(volume - taken) < 0.25,
                        part.kind() + " " + part.width() + " " + part.cells().get(spot) + " is open by " + sum + ", holds " + volume + " and stops " + taken);
            }
        }
    }

    /** Where the hull only just reaches into a cell there is no block, and the one beside it draws that corner: else its dark inside shows. */
    @Test
    void noCornerIsLeftOpen() {
        int corners = 0;
        for (TubePart part : all()) {
            Set<Vec3i> drawn = new HashSet<>();
            Set<Vec3i> bare = new HashSet<>();
            for (int spot = 0; spot < part.cells().size(); spot++) {
                Vec3i cell = part.cells().get(spot);
                for (TubePart.Face face : part.faces(spot)) {
                    Vec3 middle = face.corners().stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / face.corners().size()).subtract(face.out().scale(1e-3));
                    drawn.add(new Vec3i((int) Math.floor(middle.x), (int) Math.floor(middle.y), (int) Math.floor(middle.z)).offset(cell));
                    if (face.on() != null && face.skin() == TubeSkin.END && Convex.area(face.corners()) > 1e-2) {
                        Vec3i beside = cell.relative(face.on());
                        if (part.within(beside) && !part.isOpen(beside) && !part.cells().contains(beside)) {
                            bare.add(beside);
                        }
                    }
                }
            }
            corners += drawn.size() - part.cells().size();
            bare.removeAll(drawn);
            assertTrue(bare.isEmpty(), part.kind() + " " + part.width() + " leaves " + bare + " open");
        }
        assertTrue(corners > 0, "no part has such a corner: this test shows nothing");
    }

    /** A wall is whole where the way through runs past it, so no body and no airlock's room gets into it. */
    @Test
    void theWayThroughIsClosedRound() {
        for (TubePart part : all()) {
            Set<Vec3i> walls = new HashSet<>(part.cells());
            Set<Vec3i> ends = new HashSet<>();
            part.ports().forEach(port -> ends.add(port.mate().cell()));
            for (int x = -9; x < 12; x++) {
                for (int y = -3; y <= 3; y++) {
                    for (int z = -9; z < 12; z++) {
                        Vec3i cell = new Vec3i(x, y, z);
                        if (!part.isOpen(cell)) {
                            continue;
                        }
                        for (Direction side : Direction.values()) {
                            Vec3i beside = cell.relative(side);
                            if (part.isOpen(beside)) {
                                continue;
                            }
                            // A Docking Collar's face is open and joins no part: what docks there closes it.
                            boolean out = part.kind() == TubeKind.COLLAR && side == Direction.EAST || part.ports().stream().anyMatch(port -> port.way() == side || port.step() == side);
                            if (!walls.contains(beside)) {
                                assertTrue(out, part.kind() + " " + part.width() + " has a hole at " + beside);
                                continue;
                            }
                            double covered = 0;
                            for (TubePart.Face face : part.faces(part.cells().indexOf(beside))) {
                                covered += face.on() == side.getOpposite() ? Convex.area(face.corners()) : 0;
                            }
                            boolean glazed = part.isGlazed(part.cells().indexOf(beside));
                            assertTrue(glazed || Math.abs(covered - 1) < 1e-3, part.kind() + " " + part.width() + " covers " + covered + " of " + side + " of " + cell);
                        }
                    }
                }
            }
        }
    }

    /** A block that stops light as a whole block does is dark itself, and so is the slope drawn on it. */
    @Test
    void noSlopeIsOnABlockLightCannotEnter() {
        for (TubePart part : all()) {
            for (int spot = 0; spot < part.cells().size(); spot++) {
                if (part.faces(spot).stream().anyMatch(TubePart.Face::isSlope)) {
                    double taken = part.boxes(spot, true).stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
                    assertTrue(taken < 1 - 1e-6, part.kind() + " " + part.width() + " at " + part.cells().get(spot));
                }
            }
        }
    }
}
