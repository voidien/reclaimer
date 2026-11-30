package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Test infrastructure only: after every GameTest batch, a {@code VR_LEFT_PLAYERS} line names each player still online, where it
 * stands and the test that joined it ({@link TestPlayers}). Nothing removes a test player between batches, and one a test leaves in
 * deep space makes vanilla despawn a monster a later test makes there that is not persistent (the full CI of a36bc86cf went red so,
 * idea n1130x-test-player-outlives-batch). It only says so: {@code tools/gametest.sh} prints the lines at the end of a run.
 */
public final class LeftPlayers {
    private LeftPlayers() {}

    /** One player still online: its name, its dimension, where it stands and the test that joined it (null: none of ours). */
    record Left(String name, String dimension, double x, double y, double z, String madeBy) {}

    /** The line after {@code batch}, or null with no one left. The words tools grep for: "VR_LEFT_PLAYERS after batch". */
    static String line(String batch, List<Left> left) {
        if (left.isEmpty()) {
            return null;
        }
        List<String> each = new ArrayList<>();
        for (Left one : left) {
            each.add(String.format(Locale.ROOT, "%s in %s at %.0f %.0f %.0f (joined by %s)", one.name(), one.dimension(), one.x(), one.y(),
                    one.z(), one.madeBy() == null ? "no test of ours" : one.madeBy()));
        }
        return "VR_LEFT_PLAYERS after batch " + batch + ": " + left.size() + " still online: " + String.join("; ", each);
    }

    /** Runs after each batch's own after-batch step (the mixin wraps every batch): logs who is still online, if anyone. */
    public static void afterBatch(String batch, ServerLevel level) {
        List<Left> left = new ArrayList<>();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            left.add(new Left(player.getGameProfile().getName(), player.level().dimension().location().toString(), player.getX(),
                    player.getY(), player.getZ(), TestPlayers.madeBy(player)));
        }
        String line = line(batch, left);
        if (line != null) {
            VoidReclaimer.LOGGER.warn(line);
        }
    }
}
