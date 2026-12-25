package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.control.ReadoutClick;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A ship light: it shines only on Forge Energy (the owner's answer of 2026-11-04), passes power on to the lights it touches, and goes
 * dark under a redstone signal, so a lever is a light switch. Right-click reads it, and a dye colours its face (i008): the light it gives is
 * the same, and a dyed light drops as a plain one. See {@link ShipLightBlockEntity}.
 */
public class ShipLightBlock extends BaseEntityBlock {
    public static final MapCodec<ShipLightBlock> CODEC = simpleCodec(ShipLightBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** A redstone signal holds it off. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** The dye its face is tinted with ({@link LightTint}): white, the plain light, until it is dyed. A state's property, so every client sees it with the block. */
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);

    public ShipLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(POWERED, false).setValue(COLOR, DyeColor.WHITE));
    }

    @Override
    protected MapCodec<? extends ShipLightBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, POWERED, COLOR);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        boolean signal = level.hasNeighborSignal(pos);
        if (!level.isClientSide() && signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal).setValue(LIT, state.getValue(LIT) && !signal), Block.UPDATE_ALL);
        }
    }

    /** Whether there is cause to shine now, switch and power aside: no redstone signal, or for an {@link AlarmLightBlock} an alarm. */
    protected boolean wanted(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state) {
        return !state.getValue(POWERED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShipLightBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.SHIP_LIGHT.get(), ShipLightBlockEntity::serverTick);
    }

    /**
     * A dye colours it, as a dye does a sign: for a player who may build, with a dye that is not already its colour; the dye is used up unless the player
     * has infinite materials (creative). Anything else falls through to the right-click that reads the light.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!takesDye(state, stack, player)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        DyeColor dye = DyeColor.getColor(stack);
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(COLOR, dye), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Whether {@code stack} is a dye of another colour than this light's, and {@code player} may build here: a use with it dyes the light. */
    private static boolean takesDye(BlockState state, ItemStack stack, Player player) {
        DyeColor dye = DyeColor.getColor(stack);
        return dye != null && dye != state.getValue(COLOR) && player.mayBuild();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ReadoutClick.standsAside(player)) {
            return InteractionResult.PASS;
        }
        // An empty main hand with a dye in the off hand: the game tries the off hand only when the main hand's click passes, so the
        // readout waits and the dye goes on.
        if (takesDye(state, player.getOffhandItem(), player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ShipLightBlockEntity light) {
            player.displayClientMessage(light.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
