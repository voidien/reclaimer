package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug use <pos> [sneak]} (i174, 2026-11-12): uses a block as the player would with what its main hand holds, sneaking or not,
 * from wherever the player is. In zero-G Shift thrusts, so a sneak-use done with real keys drifts off the block before the click; here
 * the server does the use itself, on the block's face nearest the player's eyes, with no reach check. Only the server's half of a use
 * runs: a menu opens as usual, but anything a block does on the client alone (a client-only screen, a swing) does not happen.
 * A world position over a ship's block (a station's or a vessel's, whose blocks live in their plots and read air in the world) uses
 * that block, found in the ship's plot (the owner's Build it on n1213a-idea-debug-use-plot).
 */
public final class DebugUse {
    private DebugUse() {}

    /** The face of the block at {@code pos} a player with its eyes at {@code eyes} would click: the one its eyes are most in front of. */
    public static Direction face(Vec3 eyes, BlockPos pos) {
        Vec3 from = eyes.subtract(Vec3.atCenterOf(pos));
        return Direction.getNearest(from.x, from.y, from.z);
    }

    /** A world position's block in a ship's plot: where it is there, and the ship. */
    public record InPlot(BlockPos pos, ServerSubLevel ship) {}

    /**
     * The block of a ship over the world position {@code pos}, read in that ship's plot, or null when the world's own block there is not
     * air or no ship has a block there. Where two ships' blocks meet the point, the first found wins.
     */
    @Nullable
    public static InPlot inPlot(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) {
            return null;
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        for (SubLevel sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            BlockPos local = BlockPos.containing(ship.logicalPose().transformPositionInverse(centre));
            if (!level.getBlockState(local).isAir() && Ships.shipAt(level, local) == ship) {
                return new InPlot(local, ship);
            }
        }
        return null;
    }

    /** Uses the block and says what came of it; {@code sneak} holds Shift for the use alone. */
    public static int command(CommandSourceStack source, ServerPlayer player, BlockPos pos, boolean sneak) {
        ServerLevel level = player.serverLevel();
        InPlot plot = inPlot(level, pos);
        if (plot != null) {
            // The face and the hit are worked out in the plot, where the block is: the eyes are turned into the ship's frame first.
            Vec3 eyes = plot.ship().logicalPose().transformPositionInverse(player.getEyePosition());
            String ship = plot.ship().getName() == null ? plot.ship().getUniqueId().toString() : plot.ship().getName();
            return use(source, player, level, plot.pos(), face(eyes, plot.pos()), sneak, String.format(Locale.ROOT,
                    " (the ship %s's block at world %d %d %d)", ship, pos.getX(), pos.getY(), pos.getZ()));
        }
        return use(source, player, level, pos, face(player.getEyePosition(), pos), sneak, "");
    }

    private static int use(CommandSourceStack source, ServerPlayer player, ServerLevel level, BlockPos pos, Direction face, boolean sneak,
                           String where) {
        Vec3 point = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        BlockHitResult hit = new BlockHitResult(point, face, pos, false);
        String block = level.getBlockState(pos).getBlock().getName().getString();
        boolean was = player.isShiftKeyDown();
        InteractionResult result;
        player.setShiftKeyDown(sneak);
        try {
            result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        } finally {
            player.setShiftKeyDown(was);
        }
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Used %s at %d %d %d%s on its %s face%s: %s", block,
                pos.getX(), pos.getY(), pos.getZ(), where, face.getName(), sneak ? ", sneaking" : "", result.name().toLowerCase(Locale.ROOT))), false);
        return result.consumesAction() ? 1 : 0;
    }
}
