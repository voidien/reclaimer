package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.Aboard;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** A passenger resting by a ship that is steered keeps their place on it ({@code flight/DeckRest}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeckRestGameTests {
    private DeckRestGameTests() {}

    private static final int TURNS = 24;
    private static final int HALF = 10;
    /** How fast the deck turns at each correction, in radians a second (11 degrees). A spin several times that throws a passenger off, by design. */
    private static final double TURN = 0.2;

    /**
     * Survival finding 27 (2026-12-24): a deck under way turned a little one way and back about once a second, as a pilot steers. A body
     * resting beside it in its frame crept outward and never got its place back.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRestingPassengerKeepsTheirPlaceOnASteeredShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(965_000, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 5, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(1.0, 0.0, 0.0));
            helper.runAfterDelay(25, () -> {
                Vec3 at = deck.world(deck.local(9.0, 1.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                var sables = Aboard.trackedBy;
                Aboard.trackedBy = who -> who == player ? deck.ship() : sables.apply(who);
                Vec3[] rested = new Vec3[1];
                double[] most = new double[1];
                int[] tick = {0};
                Runnable done = () -> {
                    Aboard.trackedBy = sables;
                    deck.remove(space);
                    TestPlayers.remove(player);
                };
                Runnable fly = () -> {
                    int turn = tick[0]++;
                    if (turn >= 30 && turn < 30 + TURNS * HALF * 2 && turn % HALF == 0) {
                        // Off, on one way, off, on the other way: the spin added each time takes it there from the last.
                        HeldDecks.setMoving(deck, (turn / HALF) % 4 < 2 ? TURN : -TURN, Vec3.ZERO);
                    }
                    ShipFrame.tick(player);
                    ThrusterFlight.travel(player);
                    Vec3 place = deck.ship().logicalPose().transformPositionInverse(player.position());
                    if (turn == 29) {
                        rested[0] = place;
                    } else if (turn > 29) {
                        most[0] = Math.max(most[0], place.distanceTo(rested[0]));
                    }
                };
                helper.startSequence().thenExecuteFor(30 + TURNS * HALF * 2 + 60, fly).thenExecute(() -> {
                    double left = deck.ship().logicalPose().transformPositionInverse(player.position()).distanceTo(rested[0]);
                    String facts = String.format(Locale.ROOT, "%.2f blocks off its place at the end, %.2f at most; %s", left, most[0], ShipFrame.readout(player));
                    VoidReclaimer.LOGGER.info("VR_DECK_REST {}", facts);
                    boolean framed = ShipFrame.ship(player) == deck.ship();
                    done.run();
                    helper.assertTrue(framed, "the passenger lost the ship's frame: " + facts);
                    helper.assertTrue(left < 0.4, "the passenger crept off: " + facts);
                    helper.succeed();
                });
            });
        });
    }
}
