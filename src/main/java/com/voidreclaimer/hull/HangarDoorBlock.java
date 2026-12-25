package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Hangar Door: a door joined, placed and worked as a Sliding Hatch's is, that folds instead of sliding (the owner's answers of 2026-12-25,
 * n1225d-fold and those with it): in a zigzag into the wall beside it, or in two big halves that fold out and lie flat on the wall
 * ({@link DoorFold}, set with a wrench). Either way its opening is wholly clear once open. Clicked with a hull plate the whole door takes that plate's paint, with
 * no seams between its blocks. Halves that would pass through a block in front fold in a zigzag instead.
 */
public class HangarDoorBlock extends SlidingHatchBlock implements IWrenchable {
    public static final MapCodec<HangarDoorBlock> CODEC = simpleCodec(HangarDoorBlock::new);
    /** How its whole door folds. */
    public static final EnumProperty<DoorFold> FOLD = EnumProperty.create("fold", DoorFold.class);

    public HangarDoorBlock(Properties properties) {
        super(Math.round(Folding.THICK * 16), properties);
        registerDefaultState(defaultBlockState().setValue(FOLD, DoorFold.ZIGZAG));
    }

    @Override
    protected MapCodec<HangarDoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FOLD);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HangarDoorBlockEntity(pos, state);
    }

    /** Placed into a door, it folds as that door does and wears its paint. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            for (BlockPos other : SlidingHatches.door(level, pos)) {
                if (!other.equals(pos) && level.getBlockEntity(other) instanceof HangarDoorBlockEntity theirs && level.getBlockEntity(pos) instanceof HangarDoorBlockEntity ours) {
                    level.setBlock(pos, state.setValue(FOLD, level.getBlockState(other).getValue(FOLD)), Block.UPDATE_CLIENTS);
                    ours.paint(theirs.paint());
                    ours.crowded(theirs.crowded());
                    break;
                }
            }
        }
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    /** The paint of a hull plate in the hand, or null for anything else. */
    @Nullable
    private static String paintOf(ItemStack stack) {
        if (stack.getItem() instanceof PlateItem plate) {
            for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                if (set.block().get() == plate.family().block().get()) {
                    return set.grade().name();
                }
            }
        }
        return null;
    }

    /** A hull plate in the hand paints the whole door as itself, and is kept. A wrench goes to its own use, the fold, and does not open the door. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (ShapedBlock.wrench(stack)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        String paint = paintOf(stack);
        if (paint == null || !(level.getBlockEntity(pos) instanceof HangarDoorBlockEntity at) || at.paint().equals(paint)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            for (BlockPos part : SlidingHatches.door(level, pos)) {
                if (level.getBlockEntity(part) instanceof HangarDoorBlockEntity door) {
                    door.paint(paint);
                }
            }
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult result = super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide() && SlidingHatches.target(level, pos) > 0f && level.getBlockEntity(pos) instanceof HangarDoorBlockEntity door && door.crowded()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.hangar_door.crowded"), true);
        }
        return result;
    }

    /** A wrench changes how the whole door folds, and says so. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        Direction.Axis axis = state.getValue(AXIS);
        // Away from whoever clicks: the face clicked is the near one, or the near side of the door for its thin edges.
        Direction face = context.getClickedFace();
        boolean up = face.getAxis() == axis ? face.getAxisDirection() == Direction.AxisDirection.NEGATIVE
                : context.getPlayer() == null || context.getPlayer().getLookAngle().get(axis) > 0;
        DoorFold fold = state.getValue(FOLD).next(up);
        List<BlockPos> door = SlidingHatches.door(level, pos);
        for (BlockPos part : door) {
            level.setBlock(part, level.getBlockState(part).setValue(FOLD, fold), Block.UPDATE_CLIENTS);
        }
        boolean crowded = lookForRoom(level, door);
        if (context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(Component.translatable(crowded ? "message.void_reclaimer.hangar_door.crowded"
                    : "message.void_reclaimer.hangar_door." + (!fold.halves() ? "zigzag" : fold == (up ? DoorFold.HALVES : DoorFold.HALVES_BACK) ? "halves_away" : "halves_toward")), true);
        }
        IWrenchable.playRotateSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    void settingOff(Level level, List<BlockPos> door, boolean fromShut) {
        // On its way or open it goes on folding as it does: only a shut door looks again.
        if (fromShut) {
            lookForRoom(level, door);
        }
    }

    /** Looks whether the door's halves have room in front and tells every block of it. Returns whether something is in their way. */
    private static boolean lookForRoom(Level level, List<BlockPos> door) {
        boolean crowded = !door.isEmpty() && inTheWay(level, door);
        for (BlockPos part : door) {
            if (level.getBlockEntity(part) instanceof HangarDoorBlockEntity at) {
                at.crowded(crowded);
            }
        }
        return crowded;
    }

    private static boolean inTheWay(Level level, List<BlockPos> door) {
        BlockState state = level.getBlockState(door.get(0));
        DoorFold fold = state.getValue(FOLD);
        if (!fold.halves()) {
            return false;
        }
        Direction slide = state.getValue(SLIDE);
        Direction out = Direction.fromAxisAndDirection(state.getValue(AXIS), fold == DoorFold.HALVES ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        List<int[]> swept = Folding.swept(SlidingHatches.width(door, slide));
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (BlockPos part : door) {
            if (door.contains(part.relative(slide))) {
                continue;
            }
            // The door's block at the frame, of each of its columns.
            for (int[] cell : swept) {
                at.set(part).move(slide, -cell[0]).move(out, cell[1]);
                if (level.isLoaded(at) && !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction up = Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
        BlockState turned = super.rotate(state, rotation);
        return rotation.rotate(up).getAxisDirection() == Direction.AxisDirection.POSITIVE ? turned : turned.setValue(FOLD, state.getValue(FOLD).turned());
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction up = Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
        BlockState turned = super.mirror(state, mirror);
        return mirror.mirror(up) == up ? turned : turned.setValue(FOLD, state.getValue(FOLD).turned());
    }
}
