package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The carried frame (`flight/ShipFrame`): the frame an orbit catch-up gives a guest it carried back aboard a moved vessel, its coast, and
 * what ends it. One class, so `tools/gametest.sh main CarriedFrame` runs them all when the rule changes (the owner's "Build it" on
 * n1212c-idea-carried-frame-tests; they sat in `DimensionLockGameTests`).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarriedFrameGameTests {
    private CarriedFrameGameTests() {}

    /**
     * A body an orbit catch-up carried keeps the vessel's frame (rejoin-dampener-frame); a dimension change ends it, so the server does not
     * go on coasting at the hull's speed in the new world, where the client has no frame (a minor finding of that change's review).
     */
    @GameTest(template = "empty")
    public static void aDimensionChangeEndsACarriedFrame(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 734_100.5, 80.0, 0.5);
        try {
            java.util.UUID vessel = java.util.UUID.randomUUID();
            com.voidreclaimer.flight.ShipFrame.carried(player, vessel, new Vec3(0.5, 0.0, 0.0));
            helper.assertTrue(vessel.equals(com.voidreclaimer.flight.ShipFrame.carried(player)), "the carry did not take");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.teleportTo(player.server.overworld(), 0.5, 120.0, 0.5, 0.0F, 0.0F);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "the player did not reach the Overworld");
            com.voidreclaimer.flight.ShipFrame.tick(player);
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.carried(player) == null, "the carried frame outlived the dimension change");
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.speed(player).lengthSqr() == 0.0,
                    "the server still coasts at " + com.voidreclaimer.flight.ShipFrame.speed(player) + " in the new dimension");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A guest an orbit catch-up carried and set down a few blocks off the deck, who steers back aboard, keeps the vessel's frame
     * (n1212c-q-carried-deck-after-steer): the steer ends the carry, and the vessel stays the ship last on, so the usual range rule
     * ({@code flight.shipFrameRange}) ends the frame, not the steer. Before, the first steer dropped the frame and the hull flew on without them.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCarriedGuestWhoSteersKeepsTheVesselsFrameWithinRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(734_600, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(4.0, 0.0, 0.0));
            helper.runAfterDelay(5, () -> {
                Vec3 off = deck.world(deck.local(0.0, 3.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, off.x, off.y, off.z);
                var sables = Aboard.trackedBy;
                try {
                    // Sable tracks a guest back from a logout to nothing (rejoin-dampener-frame).
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), Vec3.ZERO);
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.carried(player) == null, "the first steer did not end the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the first steer dropped the vessel's frame: " + ShipFrame.readout(player));
                    // The steer keeps the coast (n1212c-da-carried-coast-through-steer): the carry's speed, not the hull's.
                    helper.assertTrue(ShipFrame.speed(player).lengthSqr() < 1.0E-12, "the steer in the coast did not keep the carry's speed: " + ShipFrame.readout(player));
                    for (int i = 0; i <= ShipFrame.SETTLE_TICKS; i++) {
                        ShipFrame.tick(player);
                    }
                    Vec3 hull = ShipMotion.speedAt(space, deck.ship(), player.position());
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "a steering guest within range lost the vessel's frame after the coast: "
                            + ShipFrame.readout(player));
                    helper.assertTrue(hull.length() > 0.05 && ShipFrame.speed(player).distanceTo(hull) <= 1.0E-6,
                            "the steering guest's frame does not go at the hull's speed " + hull + ": " + ShipFrame.speed(player));
                    double range = Config.SHIP_FRAME_RANGE.get();
                    Vec3 far = deck.world(deck.local(0.0, 3.0 + range + 12.0, 0.0));
                    player.setPos(far.x, far.y, far.z);
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.ship(player) == null && ShipFrame.speed(player).lengthSqr() == 0.0,
                            "a steering guest past the range still has the vessel's frame: " + ShipFrame.readout(player));
                    // A coast that outlived the carry ends at a dimension change too.
                    Vec3 back = deck.world(deck.local(0.0, 3.0, 0.0));
                    player.setPos(back.x, back.y, back.z);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), Vec3.ZERO);
                    ShipFrame.tick(player);
                    ShipFrame.changedDimension(player);
                    helper.assertTrue(ShipFrame.ship(player) == null && ShipFrame.speed(player).lengthSqr() == 0.0,
                            "a dimension change in the coast after a steer kept the vessel's frame: " + ShipFrame.readout(player));
                } finally {
                    Aboard.trackedBy = sables;
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /**
     * A guest Sable takes up on the carried vessel inside the carry's coast keeps coasting (carried-frame-tracked-early): the frame must not
     * read the vessel's speed across the jump (the server's 20-tick history, a client's gliding copy) until the coast is over, and then
     * Sable's tracking ends the carry as before and the frame goes at the hull's speed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCarriedGuestSableTracksInTheCoastKeepsCoasting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(736_600, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(4.0, 0.0, 0.0));
            helper.runAfterDelay(5, () -> {
                Vec3 on = deck.world(deck.local(0.0, 1.5, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, on.x, on.y, on.z);
                var sables = Aboard.trackedBy;
                try {
                    // Sable takes the guest up on the vessel at once, inside the coast.
                    Aboard.trackedBy = who -> who == player ? deck.ship() : sables.apply(who);
                    Vec3 carry = new Vec3(0.01, 0.0, 0.0);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), carry);
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(false, false, false, false, false, false));
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.carried(player) != null, "Sable's tracking in the coast ended the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the tracked guest lost the vessel's frame: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.speed(player).distanceTo(carry) < 1.0E-6,
                            "the tracked guest's frame read the vessel, not the coast: " + ShipFrame.speed(player));
                    for (int i = 2; i <= ShipFrame.SETTLE_TICKS / 2; i++) {
                        ShipFrame.tick(player);
                    }
                    // Mid-coast, tick 30: still the carry and its speed.
                    helper.assertTrue(ShipFrame.carried(player) != null, "the carry ended mid-coast: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.speed(player).distanceTo(carry) < 1.0E-6,
                            "mid-coast the tracked guest's frame read the vessel, not the coast: " + ShipFrame.speed(player));
                    for (int i = ShipFrame.SETTLE_TICKS / 2 + 1; i <= ShipFrame.SETTLE_TICKS + 1; i++) {
                        ShipFrame.tick(player);
                    }
                    Vec3 hull = ShipMotion.speedAt(space, deck.ship(), player.position());
                    helper.assertTrue(ShipFrame.carried(player) == null, "after the coast Sable's tracking did not end the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(hull.length() > 0.05 && ShipFrame.speed(player).distanceTo(hull) <= 1.0E-6,
                            "after the coast the frame does not go at the hull's speed " + hull + ": " + ShipFrame.speed(player));
                } finally {
                    Aboard.trackedBy = sables;
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }
}
