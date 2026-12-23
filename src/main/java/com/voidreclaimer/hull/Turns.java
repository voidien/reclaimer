package com.voidreclaimer.hull;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Quarter turns of what stands facing north to another way, about the middle of the block, clockwise seen from above; and back. */
public final class Turns {
    private Turns() {}

    public static Rotation to(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    static Rotation back(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.CLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The way {@code player} looks across the ground, as the block at {@code aim} lies: aboard a ship turned in space that is not the world's way. */
    static Direction look(Player player, BlockHitResult aim) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, aim).getHorizontalDirection();
    }

    /** A point of the block (0 to 1 each way), turned. */
    public static Vec3 turn(Vec3 at, Rotation by) {
        return switch (by) {
            case CLOCKWISE_90 -> new Vec3(1 - at.z, at.y, at.x);
            case CLOCKWISE_180 -> new Vec3(1 - at.x, at.y, 1 - at.z);
            case COUNTERCLOCKWISE_90 -> new Vec3(at.z, at.y, 1 - at.x);
            case NONE -> at;
        };
    }

    public static VoxelShape turn(VoxelShape shape, Rotation by) {
        if (by == Rotation.NONE) {
            return shape;
        }
        VoxelShape[] out = {Shapes.empty()};
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            Vec3 a = turn(new Vec3(x0, y0, z0), by);
            Vec3 b = turn(new Vec3(x1, y1, z1), by);
            out[0] = Shapes.joinUnoptimized(out[0], Shapes.box(Math.min(a.x, b.x), y0, Math.min(a.z, b.z), Math.max(a.x, b.x), y1, Math.max(a.z, b.z)),
                    net.minecraft.world.phys.shapes.BooleanOp.OR);
        });
        return out[0].optimize();
    }
}
