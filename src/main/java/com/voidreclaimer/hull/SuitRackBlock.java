package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.ModuleSet;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A rack two blocks high with a pressure suit hung on it, for a hangar or an airlock. It keeps one set of modules ({@link SuitRackBlockEntity}): an
 * empty hand changes it for the set the body wears. Either half goes with the other; the lower one is the item and has the set.
 */
public class SuitRackBlock extends FloorPieceBlock implements EntityBlock, IProxyHoveringInformation {
    public static final MapCodec<SuitRackBlock> CODEC = simpleCodec(SuitRackBlock::new);
    /** How near the middle of a block before the rack a body must reach to stand there, in blocks, and how fast it may drift, in blocks a tick. */
    private static final double BEFORE = 0.6, STILL = 0.05;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public SuitRackBlock(Properties properties) {
        super(12, 16, properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends SuitRackBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SuitRackBlockEntity(pos, state) : null;
    }

    /** Goggles read the set on either half. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return lower(pos, state);
    }

    private static BlockPos lower(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    /** An empty hand on either half: the set the body wears for the one on the rack. What of it does not fit stays there, beside the set just hung up. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player instanceof FakePlayer || !(level.getBlockEntity(lower(pos, state)) instanceof SuitRackBlockEntity rack)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer wearer) {
            return swap(wearer, rack) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Changes the set {@code wearer} wears for the one on {@code rack} and tells them; false, and nothing changed, when there is nothing to change. */
    private static boolean swap(ServerPlayer wearer, SuitRackBlockEntity rack) {
        boolean empty = rack.set().isEmpty();
        ModuleSet.Change change = Bodies.changeSet(wearer, rack.set());
        if (change == null) {
            wearer.displayClientMessage(Component.translatable("message.void_reclaimer.suit_rack." + (empty ? "nothing" : "none_fits")), true);
            return false;
        }
        List<ModuleSet.Piece> hung = new ArrayList<>(change.away());
        hung.addAll(change.left());
        rack.hang(hung);
        wearer.displayClientMessage(change.left().isEmpty() ? Component.translatable("message.void_reclaimer.suit_rack.changed", change.on(), change.away().size())
                : Component.translatable("message.void_reclaimer.suit_rack.changed_some", change.on(), change.away().size(), change.left().size()), true);
        wearer.level().playSound(null, rack.getBlockPos(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 0.8f, 1f);
        return true;
    }

    /**
     * A turtle's change on the rack one half of which is at {@code half}, for {@code owner}, who put the turtle there, when they stand before it: null when it is
     * done, else why not. Nobody else's: a turtle could else take the modules off a player who is away from the keys.
     */
    @Nullable
    public static String swapForOneBefore(ServerLevel level, BlockPos half, @Nullable UUID owner) {
        BlockState state = level.getBlockState(half);
        if (!(state.getBlock() instanceof SuitRackBlock) || !(level.getBlockEntity(lower(half, state)) instanceof SuitRackBlockEntity rack)) {
            return "No Suit Rack there";
        }
        ServerPlayer wearer = before(level, rack.getBlockPos().relative(state.getValue(FACING)), owner);
        if (wearer == null) {
            return "The player who placed this turtle does not stand before the rack";
        }
        boolean empty = rack.set().isEmpty();
        return swap(wearer, rack) ? null : empty ? "The player wears no module to hang up" : "Nothing on the rack fits the player";
    }

    /** {@code owner}, when their body reaches into the two blocks from {@code foot} up and is still: one who only flies past keeps what they wear. */
    @Nullable
    private static ServerPlayer before(ServerLevel level, BlockPos foot, @Nullable UUID owner) {
        Vec3 low = Ships.worldCentre(level, foot);
        Vec3 high = Ships.worldCentre(level, foot.above());
        if (owner == null || low == null || high == null || !(level.getPlayerByUUID(owner) instanceof ServerPlayer player)) {
            return null;
        }
        double away = Math.min(player.getBoundingBox().distanceToSqr(low), player.getBoundingBox().distanceToSqr(high));
        return away <= BEFORE * BEFORE && player.isAlive() && !player.isSpectator() && !(player instanceof FakePlayer)
                && player.getData(ModAttachments.FLIGHT_TRACKER).lastSpeed() <= STILL ? player : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof SuitRackBlockEntity rack) {
            rack.drop(level);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static Direction toOther(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
    }

    /** Only where there is room for both halves. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        Level level = context.getLevel();
        return above.getY() < level.getMaxBuildHeight() && level.getBlockState(above).canBeReplaced(context) ? super.getStateForPlacement(context) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        }
    }

    /**
     * A half with no other half goes too; turned, it takes the other with it. One that does not stand yet is being set down: Create's contraptions ask it
     * just before, block by block, and it would go with its set as the other half comes a moment later. That one is looked at in the next tick.
     */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (side != toOther(state)) {
            return state;
        }
        if (neighbour.is(this) && neighbour.getValue(HALF) != state.getValue(HALF)) {
            return state.setValue(FACING, neighbour.getValue(FACING));
        }
        if (level.getBlockState(pos).is(this)) {
            return Blocks.AIR.defaultBlockState();
        }
        level.scheduleTick(pos, this, 1);
        return state;
    }

    /** Set down with no other half, it breaks and drops what it holds. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState other = level.getBlockState(pos.relative(toOther(state)));
        if (!other.is(this) || other.getValue(HALF) == state.getValue(HALF)) {
            level.destroyBlock(pos, true);
        }
    }

    /** Whether it goes nowhere without what is on that side of it: its other half. */
    public static boolean holdsTo(BlockState state, Direction side) {
        return side == toOther(state);
    }

    /** A creative player's break of the upper half drops nothing, as of the lower: the half with the item goes first, without it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos below = pos.below();
        if (!level.isClientSide() && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Turned by the wrench it stays turned, and the other half follows it: asked now, it would turn back to the other's way. */
    @Override
    public BlockState updateAfterWrenched(BlockState turned, UseOnContext context) {
        return turned;
    }

    /** Create's wrench takes the rack up by either half: the lower one is the item. */
    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        BlockPos below = context.getClickedPos().below();
        BlockState lower = context.getLevel().getBlockState(below);
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER || !lower.is(this)) {
            return super.onSneakWrenched(state, context);
        }
        return super.onSneakWrenched(lower, new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), below, false)));
    }
}
