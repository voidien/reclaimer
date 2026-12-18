package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.flight.FlightReport;
import com.voidreclaimer.flight.FrameReport;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug frame} (n1130y-debug-frame): a ship's frame read three ways from a real moving deck, and the read adds no pose. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrameReadoutGameTests {
    private static final int WATCHED = 25;

    private FrameReadoutGameTests() {}

    /**
     * A deck going 8 b/s east, watched for 25 ticks from a body framed by it: the reading flight goes by, the plain average and Sable's
     * own point speed agree on it, from a full window of 21 poses; reading it again a tick on from 150 blocks above, where nothing
     * watches it, finds the same newest pose a tick older, so the readout added none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theFrameOfAMovingDeckReadsAlikeThreeWaysAndTheReadAddsNoPose(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_218_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 3.0, at.getZ() + 0.5);
                ShipFrame.carried(player, deck.ship().getUniqueId(), new Vec3(0.4, 0.0, 0.0));
                ShipSpeed.set(deck.ship(), new Vec3(8.0, 0.0, 0.0));
                watch(helper, space, deck, player, WATCHED);
            });
        });
    }

    /** Watches the deck from {@code player} once a tick, {@code left} more times, then checks the readout. A new lambda each tick. */
    private static void watch(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, ServerPlayer player, int left) {
        if (left > 0) {
            ShipMotion.watch(player);
            helper.runAfterDelay(1, () -> watch(helper, space, deck, player, left - 1));
            return;
        }
        // Out of every body's watch (ShipMotion.WATCH_REACH, 64 blocks): the flight a player's tick runs watches the ships near it, so only
        // here does a pose come from nothing but the readout.
        player.setPos(player.getX(), player.getY() + 150.0, player.getZ());
        FrameReport.Facts first = FrameReport.facts(player);
        helper.runAfterDelay(1, () -> {
            FrameReport.Facts again = FrameReport.facts(player);
            List<String> said = TestCommands.run(space.getServer(), "void_reclaimer debug frame " + player.getScoreboardName());
            String flight = String.join("\n", FlightReport.lines(player));
            TestPlayers.remove(player);
            deck.remove(space);
            String facts = first + "\n" + again + "\n" + String.join("\n", said);
            helper.assertTrue(first.poses() == 21 && first.span() == 20L, "not a full window of 21 poses over 20 ticks: " + facts);
            helper.assertTrue(first.sable() != null, "the server's read has no Sable speed: " + facts);
            helper.assertTrue(Math.abs(first.read().x - 8.0) < 0.5 && first.read().subtract(first.sable()).length() < 0.5
                    && first.average().subtract(first.sable()).length() < 0.5, "the three speeds of a deck at 8 b/s do not agree: " + facts);
            helper.assertTrue(again.poses() == first.poses() && again.ago() == first.ago() + 1,
                    "reading the frame added a pose (or lost one): " + facts);
            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith("Frame speeds on ")) && said.stream().anyMatch(line -> line.startsWith("Pose history: 21 poses")),
                    "debug frame does not print the speeds and the history: " + facts);
            helper.assertTrue(flight.contains("Frame speeds on "), "debug flight has no frame-speed line:\n" + flight);
            helper.succeed();
        });
    }
}
