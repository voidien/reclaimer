package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.WearingBlock;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModBlocks;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A whole hull plate with markings painted into its sides by the {@link StencilItem} (the owner's answer n1225d-marks-how, "Both.", 2026-12-25): one
 * block for each grade and paint, so that which plate it is can never be lost, and what is painted is in its {@link StenciledPlateBlockEntity}. It has
 * its plate's item, drop, weight, strength and wear, and is that plate again when its last side is wiped. Its state has which way the plate lies,
 * with {@link MarkingBlock}'s properties: a ship, a print or a contraption that turns it turns every painting with it.
 */
public class StenciledPlateBlock extends WearingBlock implements EntityBlock, IWrenchable, TransformableBlock {
    private final Supplier<? extends Block> plate;

    public StenciledPlateBlock(Supplier<? extends Block> plate, Properties properties) {
        super(properties);
        this.plate = plate;
        registerDefaultState(Lying.PLAIN.in(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MarkingBlock.FACING, MarkingBlock.TURN, MarkingBlock.FLIPPED);
    }

    /** The plate it was painted on. */
    public Block plate() {
        return plate.get();
    }

    /** {@code state}, worn as it is, with nothing painted on it: the plain plate. */
    public BlockState plain(BlockState state) {
        return plate().defaultBlockState().setValue(BlockWearStage.STAGE, state.getValue(BlockWearStage.STAGE));
    }

    /** What {@code state} is once something is painted on it, worn as it is: itself if something is; null for what the Stencil does not paint. */
    @Nullable
    public static BlockState painted(BlockState state) {
        if (state.getBlock() instanceof StenciledPlateBlock) {
            return state;
        }
        for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
            if (state.is(set.block().get())) {
                return set.stenciled().get().defaultBlockState().setValue(BlockWearStage.STAGE, state.getValue(BlockWearStage.STAGE));
            }
        }
        return null;
    }

    /**
     * What painting {@code marking} into the side {@code facing} of the plate at {@code pos} would leave there, for one who looks along {@code look}:
     * joined to its like beside it, and over what is there in the colour that has. Null where it would change nothing: painted so already, or no plate.
     */
    @Nullable
    static StenciledPlateBlockEntity.Side next(Level level, BlockPos pos, Direction facing, Marking marking, Direction look) {
        StenciledPlateBlockEntity.Side was = side(level, pos, facing);
        if (painted(level.getBlockState(pos)) == null || was != null && was.paint().savedName().equals(marking.name())) {
            return null;
        }
        Lying lies = PaintedFace.lie(pos, facing, marking, marking.asked(facing, look), StenciledPlateBlockEntity.near(level, facing));
        return new StenciledPlateBlockEntity.Side(was == null ? Paint.of(marking) : was.paint().showing(marking), lies);
    }

    @Nullable
    private static StenciledPlateBlockEntity.Side side(Level level, BlockPos pos, Direction facing) {
        return level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate ? plate.on(facing) : null;
    }

    /** Paints {@code marking} into the side {@code facing} of the plate at {@code pos}, as {@link #next} has it. Returns whether anything changed. */
    public static boolean paint(Level level, BlockPos pos, Direction facing, Marking marking, Direction look) {
        StenciledPlateBlockEntity.Side next = next(level, pos, facing, marking, look);
        BlockState old = level.getBlockState(pos);
        BlockState now = painted(old);
        if (next == null || now == null) {
            return false;
        }
        if (now != old) {
            level.setBlock(pos, now, Block.UPDATE_ALL);
        }
        if (!(level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate)) {
            return false;
        }
        plate.put(next);
        PaintedFace.Near near = StenciledPlateBlockEntity.near(level, facing);
        PaintedFace face = near.at(pos);
        if (marking.circle() && face != null) {
            PaintedFace.joinRing(face, near);
        }
        return true;
    }

    /**
     * Paints {@code to} over what is on the side {@code facing} of the plate at {@code pos} for {@code by}, who looks along {@code look}: what a turtle
     * does. In {@code dye}, or in the colour it has without one. A bare side is the Stencil's (the owner's answer n1225i-stencil-script, "Painted sides
     * only"). Null when it is done, else why nothing changed.
     */
    @Nullable
    public static String repaint(ServerPlayer by, ServerLevel level, BlockPos pos, Direction facing, Direction look, Marking to, @Nullable DyeColor dye) {
        if (dye != null && !to.dyed()) {
            return "This marking takes no color";
        }
        if (!MayBuild.at(by, level, pos)) {
            return "Not allowed to build here";
        }
        PaintedFace.Near near = StenciledPlateBlockEntity.near(level, facing);
        PaintedFace face = near.at(pos);
        if (face == null) {
            return "Nothing is painted on that side";
        }
        if (face.paint().savedName().equals(to.name()) && (dye == null || face.paint().color() == dye)) {
            return "It shows that already";
        }
        // The place event asks a claim mod before anything changes, for a landing circle takes in more than this plate.
        if (EventHooks.onBlockPlace(by, BlockSnapshot.create(level.dimension(), level, pos), facing)) {
            return "Not allowed to build here";
        }
        paint(level, pos, facing, to, look);
        if (dye != null) {
            PaintedFace.dye(face, near, dye);
        }
        level.playSound(null, pos, SoundEvents.INK_SAC_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return null;
    }

    /** Wipes the side {@code facing} of the plate at {@code pos}; with the last one it is the plain plate again. Returns whether there was a painting. */
    public static boolean wipe(Level level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StenciledPlateBlock block) || !(level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate)) {
            return false;
        }
        boolean wiped = plate.wipe(facing);
        if (plate.sides().isEmpty()) {
            // Also one with nothing on it at all, as a command sets it down.
            level.setBlock(pos, block.plain(state), Block.UPDATE_ALL);
            return true;
        }
        return wiped;
    }

    /** A dye colours the painting it is used on, the whole of a landing circle at once. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        DyeColor dye = DyeColor.getColor(stack);
        PaintedFace face = dye == null ? null : StenciledPlateBlockEntity.near(level, hit.getDirection()).at(pos);
        if (face == null || !face.paint().marking().dyed() || face.paint().color() == dye || !MayBuild.at(player, level, pos)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            PaintedFace.dye(face, StenciledPlateBlockEntity.near(level, hit.getDirection()), dye);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A wrench turns the painting it is used on a quarter clockwise, but not one of a circle's several; the plate itself stays, as any plate does. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction facing = context.getClickedFace();
        StenciledPlateBlockEntity.Side side = level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate ? plate.on(facing) : null;
        if (side == null || side.paint().ring().wide() > 1 || context.getPlayer() == null || !MayBuild.at(context.getPlayer(), level, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate) {
            plate.put(new StenciledPlateBlockEntity.Side(side.paint(), new Lying(facing, side.lies().turn() + 1 & 3, side.lies().flipped())));
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A sneaking wrench picks no plate up, so neither does it this one: it turns the painting too. */
    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return onWrenched(state, context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return MarkingBlock.moved(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return MarkingBlock.mirrored(state, mirror);
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return MarkingBlock.transformed(state, transform);
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState asks, @Nullable BlockPos from) {
        return plain(state);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StenciledPlateBlockEntity(pos, state);
    }
}
