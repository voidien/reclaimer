package com.voidreclaimer.gametest;

import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** An airlock for a test: a room three long, two high and one wide in hull plates, a Pressure Door west, a Blast Door east and the panel on the north wall by the west door. */
public final class AirlockRooms {
    private AirlockRooms() {}

    /** Builds it; {@code floor} is the room's west end, on its floor. The panel's place. */
    public static BlockPos build(ServerLevel level, BlockPos floor) {
        shell(level, floor, 3, 2, 1);
        door(level, floor.west());
        BlockState blast = ModBlocks.BLAST_DOOR.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.X).setValue(SlidingHatchBlock.SLIDE, Direction.UP);
        level.setBlock(floor.east(3), blast, 3);
        level.setBlock(floor.east(3).above(), blast, 3);
        BlockPos panel = floor.above();
        level.setBlock(panel, ModBlocks.AIRLOCK_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.SOUTH), 3);
        return panel;
    }

    /** A room of air {@code x} by {@code y} by {@code z} from {@code floor}, one hull plate thick all round. */
    public static void shell(ServerLevel level, BlockPos floor, int x, int y, int z) {
        for (BlockPos at : BlockPos.betweenClosed(floor.offset(-1, -1, -1), floor.offset(x, y, z))) {
            boolean inside = at.getX() >= floor.getX() && at.getX() < floor.getX() + x && at.getY() >= floor.getY() && at.getY() < floor.getY() + y
                    && at.getZ() >= floor.getZ() && at.getZ() < floor.getZ() + z;
            level.setBlock(at, (inside ? Blocks.AIR : com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get()).defaultBlockState(), 3);
        }
    }

    /** A Pressure Door across X with its foot at {@code foot}. */
    public static void door(ServerLevel level, BlockPos foot) {
        BlockState door = ModBlocks.PRESSURE_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        level.setBlock(foot, door, 2);
        level.setBlock(foot.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    public static void clear(ServerLevel level, BlockPos floor) {
        for (BlockPos at : BlockPos.betweenClosed(floor.offset(-3, -2, -2), floor.offset(6, 4, 4))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }
}
