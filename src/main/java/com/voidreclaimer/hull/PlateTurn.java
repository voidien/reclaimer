package com.voidreclaimer.hull;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

/**
 * Which way round a {@link PlateShape} lies: the side it faces, and whether it is its other half (hung upside down, or laid on its side).
 */
public record PlateTurn(Direction facing, Half half) {
    /**
     * Which way round a shape goes in, clicked on {@code face} at {@code hit} (0 to 1 within the block it goes into) by a player looking
     * along {@code look}. A slope leans on the wall that was clicked, else it rises away from the player; a corner's solid part is away
     * from them; a half cube, a panel and a half wall go to the side nearest the click; a post stands out from the face that was clicked.
     */
    public static PlateTurn placed(PlateShape shape, Direction face, Direction look, Vec3 hit) {
        boolean wall = face.getAxis().isHorizontal();
        Half half = face == Direction.DOWN || face != Direction.UP && hit.y > 0.5 ? Half.TOP : Half.BOTTOM;
        return switch (shape.way()) {
            // Stairs climb away from the player on a wall too, as every stairs block does.
            case EDGE -> new PlateTurn(wall && shape != PlateShape.STAIRS ? face.getOpposite() : look, half);
            case CORNER -> {
                boolean near = shape == PlateShape.HALF_CUBE;
                Direction side = look.getClockWise();
                // The corner nearest the click, or the far one on the side of the block that was clicked.
                boolean east = near || side.getAxis() == Direction.Axis.X ? hit.x > 0.5 : look == Direction.EAST;
                boolean south = near || side.getAxis() == Direction.Axis.Z ? hit.z > 0.5 : look == Direction.SOUTH;
                Direction facing = south ? east ? Direction.SOUTH : Direction.WEST : east ? Direction.EAST : Direction.NORTH;
                yield new PlateTurn(facing, hasOtherHalf(shape) ? half : Half.BOTTOM);
            }
            case AGAINST -> {
                double x = hit.x - 0.5;
                double z = hit.z - 0.5;
                Direction facing = wall ? face.getOpposite() : Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST
                        : z > 0 ? Direction.SOUTH : Direction.NORTH;
                yield new PlateTurn(facing, hasOtherHalf(shape) ? half : Half.BOTTOM);
            }
            case LEVEL -> new PlateTurn(Direction.SOUTH, half);
            // Out from a wall a thin wall stands, or lies flat as a wing when the middle third of that wall's height was clicked.
            case UPRIGHT -> new PlateTurn(wall ? face.getOpposite() : look,
                    wall && (shape != PlateShape.THIN_WALL || Math.abs(hit.y - 0.5) < 1 / 6.0) ? Half.TOP : Half.BOTTOM);
        };
    }

    /** The next way round: a quarter turn at a time, then the shape's other half, so every way it can lie comes up. */
    public PlateTurn next(PlateShape shape) {
        Half other = half == Half.TOP ? Half.BOTTOM : Half.TOP;
        if (shape.way() == PlateShape.Way.LEVEL) {
            return new PlateTurn(facing, other);
        }
        Direction next = facing.getClockWise();
        return new PlateTurn(next, next == Direction.SOUTH && hasOtherHalf(shape) ? other : half);
    }

    /** Whether the shape's other half is another way for it to lie: a full-height wall upside down is the same wall. */
    static boolean hasOtherHalf(PlateShape shape) {
        return switch (shape) {
            case UPRIGHT_SLOPE, UPRIGHT_ROUND_EDGE, WING, HALF_WALL, PANEL -> false;
            default -> true;
        };
    }
}
