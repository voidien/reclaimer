package com.voidreclaimer.earth;

import com.voidreclaimer.registry.ModAttachments;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A body that crosses a lit Atmospheric Portal's pane between two ticks still goes through it. The pane block finds a body only where
 * a move ends, so a body faster than the pane and its own box a tick (a Shuttle or a Ship with an Afterburner reaches 60 blocks a second,
 * three blocks a tick) could be short of the pane at one tick and past it at the next, and come out of the far side still in deep space
 * (known issue portal-fast-cross, 2026-11-23; idea n1123m-portal-swept). Each tick the line the body moved is tested against the level's
 * lit panes ({@link PortalPanes}), and a pane it went through takes it as if the move had ended there: {@link AtmosphericPortalBlock}'s
 * own rules then decide (a body that stays in orbit is told so, as in the pane).
 */
public final class PortalSweep {
    /** A move longer than this, in blocks, is a teleport, not flight (the speed check's own bound, {@code ServerFlightHandler}). */
    static final double MOST_MOVE = 8.0;

    private PortalSweep() {}

    /** Tests the move from {@code from}, where the player was seen a tick ago (null when not seen), to where it is now. */
    public static void crossed(ServerPlayer player, @Nullable Vec3 from) {
        Vec3 to = player.position();
        if (from == null || from.distanceToSqr(to) > MOST_MOVE * MOST_MOVE) {
            return;
        }
        ServerLevel level = player.serverLevel();
        PortalPanes panes = level.getExistingDataOrNull(ModAttachments.PORTAL_PANES);
        if (panes == null || panes.panes().isEmpty()) {
            return;
        }
        EntityDimensions size = player.getDimensions(player.getPose());
        double reach = MOST_MOVE + size.width() + size.height() + 1.0;
        for (BlockPos pane : panes.panes()) {
            if (pane.distToCenterSqr(to) > reach * reach || !level.isLoaded(pane)) {
                continue;
            }
            BlockState state = level.getBlockState(pane);
            if (state.getBlock() instanceof AtmosphericPortalBlock && sweeps(from, to, pane, size.width(), size.height())) {
                state.entityInside(level, pane, player);
                return;
            }
        }
    }

    /**
     * Whether a box {@code width} wide and {@code height} tall, standing on the line from {@code from} to {@code to}, enters the block at
     * {@code pane} on the way: the line against the block grown by the box (half its width each way, its height below). A move that
     * starts in the block is not counted (the pane found the body there a tick ago), nor one that stays clear of it.
     */
    static boolean sweeps(Vec3 from, Vec3 to, BlockPos pane, double width, double height) {
        AABB grown = new AABB(pane.getX() - width / 2, pane.getY() - height, pane.getZ() - width / 2,
                pane.getX() + 1 + width / 2, pane.getY() + 1, pane.getZ() + 1 + width / 2);
        return !grown.contains(from) && grown.clip(from, to).isPresent();
    }
}
