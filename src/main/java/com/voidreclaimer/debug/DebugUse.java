package com.voidreclaimer.debug;

import java.util.Locale;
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
 */
public final class DebugUse {
    private DebugUse() {}

    /** The face of the block at {@code pos} a player with its eyes at {@code eyes} would click: the one its eyes are most in front of. */
    public static Direction face(Vec3 eyes, BlockPos pos) {
        Vec3 from = eyes.subtract(Vec3.atCenterOf(pos));
        return Direction.getNearest(from.x, from.y, from.z);
    }

    /** Uses the block and says what came of it; {@code sneak} holds Shift for the use alone. */
    public static int command(CommandSourceStack source, ServerPlayer player, BlockPos pos, boolean sneak) {
        ServerLevel level = player.serverLevel();
        Direction face = face(player.getEyePosition(), pos);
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
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Used %s at %d %d %d on its %s face%s: %s", block,
                pos.getX(), pos.getY(), pos.getZ(), face.getName(), sneak ? ", sneaking" : "", result.name().toLowerCase(Locale.ROOT))), false);
        return result.consumesAction() ? 1 : 0;
    }
}
