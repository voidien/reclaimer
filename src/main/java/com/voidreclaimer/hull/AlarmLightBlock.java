package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An Alarm Light (the owner's answer of 2026-12-25): a ship light that shines only while there is cause to, a redstone signal or its vessel's alarm
 * ({@link ShipAlarms}). Power and dye as the others, red until it is dyed. The beam that goes round is in the texture alone, so it costs no update.
 */
public class AlarmLightBlock extends LightStripBlock {
    public static final MapCodec<AlarmLightBlock> CODEC = simpleCodec(AlarmLightBlock::new);
    /** The light it gives while it shines. */
    public static final int LIGHT = 9;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, Shapes.create(OnFace.turned(facing, new AABB(4 / 16.0, 0, 4 / 16.0, 12 / 16.0, 8 / 16.0, 12 / 16.0))));
        }
    }

    public AlarmLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COLOR, DyeColor.RED));
    }

    @Override
    protected MapCodec<AlarmLightBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean wanted(ServerLevel level, BlockPos pos, BlockState state) {
        return state.getValue(POWERED) || ShipAlarms.sounds(level, pos);
    }

    /** A signal is a cause to shine, not to go dark: its next step sees it. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        boolean signal = level.hasNeighborSignal(pos);
        if (!level.isClientSide() && signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}
