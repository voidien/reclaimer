package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.space.ZeroGravity;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Something a crew left loose: a mug, a spanner, a notebook or a pouch, adrift in its block where nothing weighs anything and lying on the
 * block's floor where it does. It goes nowhere and nothing bumps into it; an empty hand makes it the next thing. Its block entity is only
 * there to be drawn ({@code client/render/FloatingClutterRenderer}).
 */
public class FloatingClutterBlock extends BaseEntityBlock {
    public static final MapCodec<FloatingClutterBlock> CODEC = simpleCodec(FloatingClutterBlock::new);
    public static final EnumProperty<Look> LOOK = EnumProperty.create("look", Look.class);
    private static final VoxelShape ADRIFT = Block.box(3, 3, 3, 13, 13, 13);
    private static final VoxelShape LYING = Block.box(3, 0, 3, 13, 4, 13);

    /** What it is: each a model of its own, {@code block/floating_clutter_<name>}. */
    public enum Look implements StringRepresentable {
        MUG(2.2f), SPANNER(0.6f), NOTEBOOK(0.8f), POUCH(0.9f);

        /** How high its middle is over its model's floor, in blocks: what it turns round. */
        public final float middle;

        Look(float sixteenths) {
            this.middle = sixteenths / 16;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public FloatingClutterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LOOK, Look.MUG));
    }

    @Override
    protected MapCodec<? extends FloatingClutterBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOOK);
    }

    /** Any of them, by where it goes: a handful set about a room is not all mugs. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Look[] looks = Look.values();
        return defaultBlockState().setValue(LOOK, looks[Math.floorMod(Mth.getSeed(context.getClickedPos()) >> 8, looks.length)]);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level instanceof Level at && !ZeroGravity.isZeroG(at, pos) ? LYING : ADRIFT;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return NextLook.use(state, level, pos, player, LOOK);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FloatingClutterBlockEntity(pos, state);
    }
}
