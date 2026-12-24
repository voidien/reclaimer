package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A ship light as a small dome on any face, for a hull's edges: power, dye and redstone as the others. Create's wrench makes it flash or shine
 * steadily. The flash is in the texture alone, so it costs no block or light update; a flashing one therefore lights nothing round it.
 */
public class NavLightBlock extends LightStripBlock implements IWrenchable {
    public static final MapCodec<NavLightBlock> CODEC = simpleCodec(NavLightBlock::new);
    public static final BooleanProperty FLASHING = BooleanProperty.create("flashing");
    /** The light a steady one gives. */
    public static final int LIGHT = 7;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, Shapes.create(OnFace.turned(facing, new AABB(4 / 16.0, 0, 4 / 16.0, 12 / 16.0, 5 / 16.0, 12 / 16.0))));
        }
    }

    public NavLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FLASHING, false));
    }

    @Override
    protected MapCodec<NavLightBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLASHING);
    }

    /** The light {@code state} gives. */
    public static int light(BlockState state) {
        return state.getValue(LIT) && !state.getValue(FLASHING) ? LIGHT : 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Create's wrench goes to its own use, not to the readout. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return ShapedBlock.wrench(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Flashing or steady, whichever side the wrench is on. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.cycle(FLASHING);
    }
}
