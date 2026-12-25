package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The shapes of a hull plate, every way round: what is drawn is closed and faces out, and what collides fits what is drawn. */
class PlateShapeTest {
    private static void everyWay(BiConsumer<PlateShape, PlateTurn> test) {
        for (PlateShape shape : PlateShape.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Half half : Half.values()) {
                    test.accept(shape, new PlateTurn(facing, half));
                }
            }
        }
    }

    private static String point(float[] corners, int i) {
        return Math.round(corners[3 * i] * 1600) + "," + Math.round(corners[3 * i + 1] * 1600) + "," + Math.round(corners[3 * i + 2] * 1600);
    }

    @Test
    void everyEdgeIsSharedByTwoSidesThatRunItOppositeWays() {
        everyWay((shape, turn) -> {
            Map<String, Integer> edges = new HashMap<>();
            for (PlateShape.Side side : shape.sides(turn.facing(), turn.half())) {
                for (int i = 0; i < side.count(); i++) {
                    edges.merge(point(side.corners(), i) + " to " + point(side.corners(), (i + 1) % side.count()), 1, Integer::sum);
                }
            }
            edges.forEach((edge, times) -> {
                String[] ends = edge.split(" to ");
                assertEquals(times, edges.get(ends[1] + " to " + ends[0]), shape + " " + turn + " is open or inside out along " + edge);
            });
        });
    }

    /** What a shape weighs goes by this: a slope is half its plate, an outer corner a third, an inner one two thirds. */
    @Test
    void aShapeFillsWhatItShould() {
        Map.of(PlateShape.SLOPE, 1 / 2.0, PlateShape.CORNER, 1 / 3.0, PlateShape.INNER_CORNER, 2 / 3.0, PlateShape.LOW_SLOPE, 1 / 4.0, PlateShape.HIGH_SLOPE, 3 / 4.0,
                PlateShape.FLOOR_PANEL, 1 / 4.0, PlateShape.HALF_CUBE, 1 / 8.0, PlateShape.POST, 1 / 4.0, PlateShape.WING, 1 / 8.0)
                .forEach((shape, share) -> assertEquals(share, shape.volume(), 1e-6, shape.toString()));
        // The long slope's corners: a sixth and a third, the high ones on half a block more. The rounds are kept to a hundredth of a sixteenth.
        double eighth = Math.sqrt(0.5);
        Map.of(PlateShape.LOW_CORNER, 1 / 6.0, PlateShape.HIGH_CORNER, 2 / 3.0, PlateShape.LOW_INNER_CORNER, 1 / 3.0, PlateShape.HIGH_INNER_CORNER, 5 / 6.0,
                PlateShape.LOW_STEEP_SLOPE, 3 / 4.0, PlateShape.HIGH_STEEP_SLOPE, 1 / 4.0, PlateShape.ROUND_EDGE, eighth, PlateShape.UPRIGHT_ROUND_EDGE, eighth,
                PlateShape.HOLLOW_EDGE, 1 - eighth).forEach((shape, share) -> assertEquals(share, shape.volume(), 1e-3, shape.toString()));
    }

    /** A closed surface that faces out holds its own volume, and the same as counting points inside: so no side is turned in. */
    @Test
    void whatIsDrawnHoldsWhatIsSolid() {
        everyWay((shape, turn) -> {
            double drawn = 0;
            for (PlateShape.Side side : shape.sides(turn.facing(), turn.half())) {
                float[] c = side.corners();
                for (int i = 1; i + 1 < side.count(); i++) {
                    Vec3 a = new Vec3(c[0], c[1], c[2]);
                    Vec3 b = new Vec3(c[3 * i], c[3 * i + 1], c[3 * i + 2]);
                    Vec3 d = new Vec3(c[3 * i + 3], c[3 * i + 4], c[3 * i + 5]);
                    drawn += a.dot(b.cross(d)) / 6;
                }
            }
            int inside = 0;
            int n = 40;
            for (int x = 0; x < n; x++) {
                for (int y = 0; y < n; y++) {
                    for (int z = 0; z < n; z++) {
                        // Off the middles a little, so a slope's own plane runs through no point.
                        inside += shape.solid(turn.facing(), turn.half(), (x + .47) / n, (y + .49) / n, (z + .52) / n) ? 1 : 0;
                    }
                }
            }
            assertEquals((double) inside / (n * n * n), drawn, 0.03, shape + " " + turn);
        });
    }

    @Test
    void itsBoxesFollowItsSidesToATwoSixteenthsStep() {
        everyWay((shape, turn) -> {
            double boxes = 0;
            for (AABB box : shape.boxes(turn.facing(), turn.half()).toAabbs()) {
                boxes += box.getXsize() * box.getYsize() * box.getZsize();
                for (double x : new double[] {box.minX, box.maxX}) {
                    for (double y : new double[] {box.minY, box.maxY}) {
                        for (double z : new double[] {box.minZ, box.maxZ}) {
                            // Every corner of a box is in the shape or at most a step outside it.
                            boolean near = false;
                            for (int i = -1; i <= 1 && !near; i++) {
                                for (int j = -1; j <= 1 && !near; j++) {
                                    for (int k = -1; k <= 1 && !near; k++) {
                                        double u = Math.clamp(x + i * .126, 0, 1);
                                        double v = Math.clamp(y + j * .126, 0, 1);
                                        double w = Math.clamp(z + k * .126, 0, 1);
                                        near = shape.solid(turn.facing(), turn.half(), u, v, w);
                                    }
                                }
                            }
                            assertTrue(near, shape + " " + turn + " collides far outside itself at " + x + " " + y + " " + z);
                        }
                    }
                }
            }
            assertTrue(boxes > 0, shape + " " + turn + " collides with nothing");
        });
        assertEquals(1, PlateShape.SLAB.boxes(Direction.SOUTH, Half.BOTTOM).toAabbs().size());
        assertTrue(PlateShape.SLOPE.boxes(Direction.SOUTH, Half.BOTTOM).toAabbs().size() <= 8, "a slope is eight steps");
    }

    @Test
    void aSlopesHighSideIsWhereItFaces() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            double x = .5 + facing.getStepX() * .4;
            double z = .5 + facing.getStepZ() * .4;
            assertTrue(PlateShape.SLOPE.solid(facing, Half.BOTTOM, x, .8, z), facing + " is its high side");
            assertTrue(!PlateShape.SLOPE.solid(facing, Half.BOTTOM, 1 - x, .8, 1 - z), "the side away from " + facing + " is its low side");
            Direction left = facing.getCounterClockWise();
            assertTrue(PlateShape.CORNER.solid(facing, Half.BOTTOM, .5 + (facing.getStepX() + left.getStepX()) * .4, .8,
                    .5 + (facing.getStepZ() + left.getStepZ()) * .4), "a corner is high between " + facing + " and " + left);
        }
    }

    private static PlateTurn turn(PlateShape shape, Direction face, Direction look, double x, double y, double z) {
        return PlateTurn.placed(shape, face, look, new Vec3(x, y, z));
    }

    @Test
    void aSlopeLeansOnTheWallClickedOrRisesAwayFromThePlayer() {
        for (Direction look : Direction.Plane.HORIZONTAL) {
            assertEquals(new PlateTurn(look, Half.BOTTOM), turn(PlateShape.SLOPE, Direction.UP, look, .5, 0, .5), "on a floor, looking " + look);
            assertEquals(new PlateTurn(look, Half.TOP), turn(PlateShape.SLOPE, Direction.DOWN, look, .5, 1, .5), "under a ceiling");
        }
        assertEquals(new PlateTurn(Direction.WEST, Half.TOP), turn(PlateShape.SLOPE, Direction.EAST, Direction.SOUTH, 0, .8, .5), "high on a wall");
        assertEquals(new PlateTurn(Direction.WEST, Half.BOTTOM), turn(PlateShape.SLOPE, Direction.EAST, Direction.SOUTH, 0, .2, .5), "low on a wall");
        assertEquals(new PlateTurn(Direction.SOUTH, Half.TOP), turn(PlateShape.STAIRS, Direction.EAST, Direction.SOUTH, 0, .8, .5), "stairs climb away from the player on a wall too");
    }

    @Test
    void aCornersSolidPartIsAwayFromThePlayerOnTheSideClicked() {
        for (Direction look : Direction.Plane.HORIZONTAL) {
            for (Direction side : new Direction[] {look.getClockWise(), look.getCounterClockWise()}) {
                PlateTurn turn = turn(PlateShape.CORNER, Direction.UP, look, .5 + side.getStepX() * .3, 0, .5 + side.getStepZ() * .3);
                assertTrue(PlateShape.CORNER.solid(turn.facing(), turn.half(), .5 + (look.getStepX() + side.getStepX()) * .4, .8,
                        .5 + (look.getStepZ() + side.getStepZ()) * .4), "looking " + look + ", clicked to the " + side + ": " + turn);
            }
        }
    }

    @Test
    void aHalfCubeGoesWhereTheClickIs() {
        for (double x : new double[] {.2, .8}) {
            for (double y : new double[] {.2, .8}) {
                for (double z : new double[] {.2, .8}) {
                    PlateTurn turn = turn(PlateShape.HALF_CUBE, Direction.NORTH, Direction.SOUTH, x, y, z);
                    assertTrue(PlateShape.HALF_CUBE.solid(turn.facing(), turn.half(), x, y, z), "clicked at " + x + " " + y + " " + z + ": " + turn);
                }
            }
        }
    }

    @Test
    void aPanelStandsOnTheSideClickedAndAPostStandsOutFromIt() {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            PlateTurn panel = turn(PlateShape.PANEL, face, face.getOpposite(), .5, .8, .5);
            assertEquals(new PlateTurn(face.getOpposite(), Half.BOTTOM), panel, "against the block that was clicked");
            PlateTurn post = turn(PlateShape.POST, face, face.getOpposite(), .5, .8, .5);
            assertTrue(PlateShape.POST.solid(post.facing(), post.half(), .5 + face.getStepX() * .45, .5, .5 + face.getStepZ() * .45), "a post out from " + face);
        }
        assertEquals(Half.BOTTOM, turn(PlateShape.POST, Direction.UP, Direction.EAST, .5, 0, .5).half(), "upright on a floor");
    }

    /** Turned on and on, a shape lies every way it can: as many as there are different sets of boxes. */
    @Test
    void turningBringsUpEveryWayAShapeCanLie() {
        for (PlateShape shape : PlateShape.values()) {
            Set<String> all = new HashSet<>();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Half half : Half.values()) {
                    all.add(boxes(shape, new PlateTurn(facing, half)));
                }
            }
            Set<String> seen = new HashSet<>();
            PlateTurn turn = new PlateTurn(Direction.SOUTH, Half.BOTTOM);
            for (int i = 0; i < 8; i++) {
                seen.add(boxes(shape, turn));
                turn = turn.next(shape);
            }
            assertEquals(all, seen, shape.toString());
        }
    }

    private static String boxes(PlateShape shape, PlateTurn turn) {
        return shape.boxes(turn.facing(), turn.half()).toAabbs().stream().map(AABB::toString).sorted().toList().toString();
    }

    /** A shape's outline on one side of its block, on a grid: what a neighbour there has to match for no step to show. */
    private static String side(PlateShape shape, Direction facing, Half half, Direction to) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                double a = (i + .47) / 32;
                double b = (j + .52) / 32;
                double deep = to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - 1e-6 : 1e-6;
                out.append(shape.solid(facing, half, to.getAxis() == Direction.Axis.X ? deep : a, to.getAxis() == Direction.Axis.Y ? deep : b, to.getAxis() == Direction.Axis.Z ? deep
                        : to.getAxis() == Direction.Axis.X ? a : b) ? '#' : '.');
            }
        }
        return out.toString();
    }

    /** {@code shape} and the one beside it on its side {@code to} come to the same line there. */
    private static void meets(PlateShape shape, Direction facing, Direction to, PlateShape beside, Direction besideFacing) {
        for (Half half : Half.values()) {
            String here = side(shape, facing, half, to);
            assertTrue(here.contains("#") && here.contains("."), shape + " facing " + facing + " is all or nothing on its " + to + " side: that shows no meeting");
            assertEquals(here, side(beside, besideFacing, half, to.getOpposite()), shape + " facing " + facing + ", " + half + ", and the " + beside + " to its " + to + " do not meet");
        }
    }

    /** A roof of long slopes turns a corner, either way, with no step: high to the south and to the east, the tip at the north-west. */
    @Test
    void theLongSlopesCornersMeetTheStraightOnes() {
        meets(PlateShape.LOW_CORNER, Direction.SOUTH, Direction.EAST, PlateShape.LOW_SLOPE, Direction.SOUTH);
        meets(PlateShape.LOW_CORNER, Direction.SOUTH, Direction.SOUTH, PlateShape.LOW_SLOPE, Direction.EAST);
        meets(PlateShape.HIGH_CORNER, Direction.SOUTH, Direction.EAST, PlateShape.HIGH_SLOPE, Direction.SOUTH);
        meets(PlateShape.HIGH_CORNER, Direction.SOUTH, Direction.SOUTH, PlateShape.HIGH_SLOPE, Direction.EAST);
        // Within the corner, across the one low slope on each side.
        meets(PlateShape.HIGH_CORNER, Direction.SOUTH, Direction.WEST, PlateShape.LOW_SLOPE, Direction.EAST);
        meets(PlateShape.HIGH_CORNER, Direction.SOUTH, Direction.NORTH, PlateShape.LOW_SLOPE, Direction.SOUTH);
        meets(PlateShape.LOW_INNER_CORNER, Direction.SOUTH, Direction.WEST, PlateShape.LOW_SLOPE, Direction.SOUTH);
        meets(PlateShape.LOW_INNER_CORNER, Direction.SOUTH, Direction.NORTH, PlateShape.LOW_SLOPE, Direction.EAST);
        meets(PlateShape.HIGH_INNER_CORNER, Direction.SOUTH, Direction.WEST, PlateShape.HIGH_SLOPE, Direction.SOUTH);
        meets(PlateShape.HIGH_INNER_CORNER, Direction.SOUTH, Direction.NORTH, PlateShape.HIGH_SLOPE, Direction.EAST);
        meets(PlateShape.LOW_INNER_CORNER, Direction.SOUTH, Direction.EAST, PlateShape.HIGH_SLOPE, Direction.EAST);
        meets(PlateShape.LOW_INNER_CORNER, Direction.SOUTH, Direction.SOUTH, PlateShape.HIGH_SLOPE, Direction.SOUTH);
    }

    @Test
    void theSteepSlopesHalvesAndTheRoundsMeet() {
        assertEquals(side(PlateShape.LOW_STEEP_SLOPE, Direction.SOUTH, Half.BOTTOM, Direction.UP), side(PlateShape.HIGH_STEEP_SLOPE, Direction.SOUTH, Half.BOTTOM, Direction.DOWN));
        meets(PlateShape.ROUND_CORNER, Direction.SOUTH, Direction.EAST, PlateShape.ROUND_EDGE, Direction.SOUTH);
        meets(PlateShape.ROUND_CORNER, Direction.SOUTH, Direction.SOUTH, PlateShape.ROUND_EDGE, Direction.EAST);
        assertEquals(side(PlateShape.ROUND_CORNER, Direction.SOUTH, Half.BOTTOM, Direction.DOWN), side(PlateShape.UPRIGHT_ROUND_EDGE, Direction.SOUTH, Half.BOTTOM, Direction.UP),
                "a round corner caps an upright round edge");
        assertEquals(side(PlateShape.ROUND_CORNER, Direction.SOUTH, Half.TOP, Direction.UP), side(PlateShape.UPRIGHT_ROUND_EDGE, Direction.SOUTH, Half.BOTTOM, Direction.DOWN),
                "and one hung upside down is its foot");
    }

    /** A hollow edge is what a round edge turned over leaves of the block: every point is in one of them, none in both. */
    @Test
    void aHollowEdgeAndARoundEdgeMakeABlock() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int i = 0; i < 20 * 20 * 20; i++) {
                double x = (i % 20 + .47) / 20;
                double y = (i / 20 % 20 + .49) / 20;
                double z = (i / 400 + .52) / 20;
                assertTrue(PlateShape.HOLLOW_EDGE.solid(facing, Half.BOTTOM, x, y, z) != PlateShape.ROUND_EDGE.solid(facing.getOpposite(), Half.TOP, x, y, z), facing + " at " + x + " " + y + " " + z);
            }
        }
    }

    @Test
    void namesAreTheirOwn() {
        Set<String> names = new HashSet<>();
        for (PlateShape shape : PlateShape.values()) {
            assertTrue(names.add(shape.getSerializedName()), shape + " shares its name");
            assertEquals("plate_shape.void_reclaimer." + shape.getSerializedName(), shape.nameKey());
        }
        assertEquals(28, names.size());
        // What a saved shaped block can say it is: a name that goes would lose the block's shape.
        assertEquals("slope corner inner_corner low_slope high_slope upright_slope fin wing thin_wall slab floor_panel half_wall panel half_beam half_cube post round_pillar "
                        + "low_corner high_corner low_inner_corner high_inner_corner low_steep_slope high_steep_slope round_edge round_corner upright_round_edge hollow_edge",
                String.join(" ", PlateShape.CUT.stream().map(PlateShape::getSerializedName).toList()));
    }

    /** What the aimed block's outline follows ({@code client/render/PlateShapeGhost}): a slope's nine edges, two of them one line from top to bottom, whichever way it lies. */
    @Test
    void aSlopesEdgesAreNineAndItsSlantIsOneLine() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Half half : Half.values()) {
                float[] edges = PlateShape.edges(PlateShape.SLOPE.sides(facing, half));
                assertEquals(9 * 6, edges.length, facing + " " + half);
                int slanted = 0;
                for (int i = 0; i < edges.length; i += 6) {
                    float along = Math.abs(edges[i] - edges[i + 3]) + Math.abs(edges[i + 2] - edges[i + 5]);
                    slanted += Math.abs(edges[i + 1] - edges[i + 4]) > 0.99f && along > 0.99f ? 1 : 0;
                }
                assertEquals(2, slanted, facing + " " + half);
            }
        }
    }
}
