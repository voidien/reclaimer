package com.voidreclaimer.launch;

import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Assembles and sets down a launch complex around its controller. Assembling needs every ring cell
 * ({@link LaunchPad#ring}) to hold a block tagged {@code void_reclaimer:launch_frame} and every interior cell to be
 * empty; it then fills the interior with invisible pad blocks and marks the controller assembled. Setting down removes
 * the pad blocks. An assembled complex checks itself every {@value LaunchControllerBlockEntity#CHECK_TICKS} ticks: a
 * broken ring sets it down and tells whoever is within {@link #TELL_RANGE} blocks which cell is missing, a missing pad block grows
 * back.
 */
public final class LaunchComplex {
    public enum Result { ASSEMBLED, DISASSEMBLED, ALREADY_ASSEMBLED, NOT_ASSEMBLED, RING_INCOMPLETE, BLOCKED, FAILED }

    private LaunchComplex() {}

    /** Sneak-use: assemble, or set down when assembled, and tell the player what happened. */
    public static void toggle(LaunchControllerBlockEntity controller, Player player) {
        Result result = controller.assembled() ? disassemble(controller) : assemble(controller);
        player.displayClientMessage(result == Result.RING_INCOMPLETE ? ringMessage(controller, player.position()) : message(result), true);
    }

    /**
     * What a refused assembly says of the ring (the owner's answer of 2026-11-26, row n1126g-pad-down-says-nothing): with at least half
     * of it standing, how many frame blocks are missing and where the one nearest {@code from} is; with less, the ring's shape, which
     * is what a first builder needs.
     */
    public static Component ringMessage(LaunchControllerBlockEntity controller, Vec3 from) {
        if (!(controller.getLevel() instanceof ServerLevel level)) {
            return message(Result.RING_INCOMPLETE);
        }
        List<BlockPos> missing = missingFrames(level, controller.getBlockPos(), controller.facing());
        if (missing.isEmpty() || missing.size() * 2 > LaunchPad.ring(controller.getBlockPos(), controller.facing()).size()) {
            return message(Result.RING_INCOMPLETE);
        }
        BlockPos nearest = missing.get(0);
        for (BlockPos cell : missing) {
            if (cell.distToCenterSqr(from) < nearest.distToCenterSqr(from)) {
                nearest = cell;
            }
        }
        return missing.size() == 1
                ? Component.translatable("message.void_reclaimer.launch.ring_missing_one", nearest.getX(), nearest.getY(), nearest.getZ())
                : Component.translatable("message.void_reclaimer.launch.ring_missing", missing.size(), nearest.getX(), nearest.getY(), nearest.getZ());
    }

    public static Result assemble(LaunchControllerBlockEntity controller) {
        if (!(controller.getLevel() instanceof ServerLevel level)) {
            return Result.FAILED;
        }
        if (controller.assembled()) {
            return Result.ALREADY_ASSEMBLED;
        }
        BlockPos pos = controller.getBlockPos();
        Direction facing = controller.facing();
        if (missingFrame(level, pos, facing) != null) {
            return Result.RING_INCOMPLETE;
        }
        for (BlockPos cell : LaunchPad.interior(pos, facing)) {
            BlockState state = level.getBlockState(cell);
            if (!state.isAir() && !state.canBeReplaced() && !state.is(ModBlocks.LAUNCH_PAD.get())) {
                return Result.BLOCKED;
            }
        }
        for (BlockPos cell : LaunchPad.interior(pos, facing)) {
            level.setBlock(cell, ModBlocks.LAUNCH_PAD.get().defaultBlockState(), 3);
        }
        controller.setAssembled(true);
        return Result.ASSEMBLED;
    }

    public static Result disassemble(LaunchControllerBlockEntity controller) {
        if (!(controller.getLevel() instanceof ServerLevel level)) {
            return Result.FAILED;
        }
        if (!controller.assembled()) {
            return Result.NOT_ASSEMBLED;
        }
        for (BlockPos cell : LaunchPad.interior(controller.getBlockPos(), controller.facing())) {
            if (level.getBlockState(cell).is(ModBlocks.LAUNCH_PAD.get())) {
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        controller.setAssembled(false);
        return Result.DISASSEMBLED;
    }

    /**
     * The assembled controller whose pad holds {@code cell}, ring or interior, or null. It reads only chunks that are loaded: a pad's
     * cell is at most {@link LaunchPad#SIZE} - 1 blocks from its controller, so the controller is in one of the chunks round the cell.
     */
    @Nullable
    public static LaunchControllerBlockEntity controllerOf(Level level, BlockPos cell) {
        int reach = LaunchPad.SIZE - 1;
        for (int chunkX = (cell.getX() - reach) >> 4; chunkX <= (cell.getX() + reach) >> 4; chunkX++) {
            for (int chunkZ = (cell.getZ() - reach) >> 4; chunkZ <= (cell.getZ() + reach) >> 4; chunkZ++) {
                if (!(level.getChunkSource().getChunkNow(chunkX, chunkZ) instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) {
                    continue;
                }
                for (net.minecraft.world.level.block.entity.BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof LaunchControllerBlockEntity controller && controller.assembled() && !controller.isRemoved()
                            && LaunchPad.onPad(controller.getBlockPos(), controller.facing(), cell)) {
                        return controller;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Whether a touched block carries a launch's rumble (launch-rumble; rumble-ring, row n1209d-rumble-contact, "The ring too"): a Launch Pad
     * block, the Launch Controller, or a block tagged {@code void_reclaimer:launch_frame}, which rumbles only as part of an assembled
     * complex's ring ({@link #rumbleController}).
     */
    public static boolean carriesRumble(BlockState state) {
        return state.is(ModBlocks.LAUNCH_PAD.get()) || state.is(ModBlocks.LAUNCH_CONTROLLER.get()) || state.is(ModBlocks.LAUNCH_FRAME);
    }

    /** The assembled controller whose rumble {@code cell} carries, or null: a pad block, the controller or a ring block of its complex. */
    @Nullable
    public static LaunchControllerBlockEntity rumbleController(Level level, BlockPos cell, BlockState state) {
        if (!carriesRumble(state)) {
            return null;
        }
        // The controller's own cell is not on its pad (LaunchPad.onPad), so it is its own carrier.
        if (state.is(ModBlocks.LAUNCH_CONTROLLER.get())) {
            return level.getBlockEntity(cell) instanceof LaunchControllerBlockEntity controller && controller.assembled() ? controller : null;
        }
        return controllerOf(level, cell);
    }

    /**
     * Whether a Launch Complex takes {@code stack}: a Dyson swarm satellite or truss module by its tag, or a Cargo Relay whose Railgun and
     * Catcher are noted, in two worlds ({@link com.voidreclaimer.railgun.CargoRelayItem#launchable}). The old Kinetic Mass Driver takes
     * only the first two.
     */
    public static boolean isPayload(net.minecraft.world.item.ItemStack stack) {
        return com.voidreclaimer.machine.MassDriver.isPayload(stack) || com.voidreclaimer.railgun.CargoRelayItem.launchable(stack) != null;
    }

    /**
     * Where a payload put into the pad goes (the owner's answers of 2026-11-23, rows n1123c-pad-click-loads and
     * n1123d-controller-belt-input): the controller's own insert-only handler, for a Launch Pad block or a ring block of an assembled
     * complex, so a funnel, a belt, a hopper or a hand reaches the controller from anywhere on the pad. Null for any other block.
     */
    @Nullable
    public static net.neoforged.neoforge.items.IItemHandler intake(Level level, BlockPos cell, BlockState state) {
        if (!state.is(ModBlocks.LAUNCH_PAD.get()) && !state.is(ModBlocks.LAUNCH_FRAME)) {
            return null;
        }
        LaunchControllerBlockEntity controller = controllerOf(level, cell);
        return controller == null ? null : controller.items();
    }

    /**
     * Tells whatever holds an item handler of the pad's cells to ask again: the ring's blocks stay as they are when a complex is
     * assembled, set down or loaded, but what they pass on changes; and a Launch Pad block has no block entity, so nothing else
     * tells a chute above the pad that the block under it came or went.
     */
    static void invalidate(LaunchControllerBlockEntity controller) {
        if (controller.getLevel() instanceof ServerLevel level) {
            for (BlockPos cell : LaunchPad.ring(controller.getBlockPos(), controller.facing())) {
                level.invalidateCapabilities(cell);
            }
            for (BlockPos cell : LaunchPad.interior(controller.getBlockPos(), controller.facing())) {
                level.invalidateCapabilities(cell);
            }
        }
    }

    /** How far from its controller a pad that sets itself down is heard, in blocks: well past the pad's far corner and a rig beside it. */
    public static final double TELL_RANGE = 64.0;

    /** Every ring cell without a frame block, in the ring's order. */
    public static List<BlockPos> missingFrames(ServerLevel level, BlockPos controller, Direction facing) {
        List<BlockPos> missing = new java.util.ArrayList<>();
        for (BlockPos cell : LaunchPad.ring(controller, facing)) {
            if (!level.getBlockState(cell).is(ModBlocks.LAUNCH_FRAME)) {
                missing.add(cell);
            }
        }
        return missing;
    }

    /** The first ring cell without a frame block, or null when the ring is complete. */
    @Nullable
    public static BlockPos missingFrame(ServerLevel level, BlockPos controller, Direction facing) {
        for (BlockPos cell : LaunchPad.ring(controller, facing)) {
            if (!level.getBlockState(cell).is(ModBlocks.LAUNCH_FRAME)) {
                return cell;
            }
        }
        return null;
    }

    /** An assembled complex keeps itself whole: a broken ring sets the pad down, a missing pad block grows back. */
    static void check(LaunchControllerBlockEntity controller) {
        if (!(controller.getLevel() instanceof ServerLevel level) || !controller.assembled()) {
            return;
        }
        BlockPos pos = controller.getBlockPos();
        Direction facing = controller.facing();
        BlockPos missing = missingFrame(level, pos, facing);
        if (missing != null) {
            disassemble(controller);
            // Nobody asked for this, so nobody is looking: the line goes to the chat of whoever is near, where it stays to be read.
            Component told = Component.translatable("message.void_reclaimer.launch.set_itself_down", pos.getX(), pos.getY(), pos.getZ(),
                    missing.getX(), missing.getY(), missing.getZ());
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(Vec3.atCenterOf(pos)) <= TELL_RANGE * TELL_RANGE) {
                    player.displayClientMessage(told, false);
                }
            }
            return;
        }
        for (BlockPos cell : LaunchPad.interior(pos, facing)) {
            if (level.getBlockState(cell).isAir()) {
                level.setBlock(cell, ModBlocks.LAUNCH_PAD.get().defaultBlockState(), 3);
            }
        }
    }

    public static Component message(Result result) {
        return Component.translatable("message.void_reclaimer.launch." + result.name().toLowerCase(Locale.ROOT));
    }
}
