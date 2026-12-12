package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.debug.PlaytestRecorder;
import com.voidreclaimer.debug.VesselReadout;
import java.util.List;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The play-test recorder's {@code vessel} column (record-vessel-standing, 2026-12-12): it came out empty in the lag rehearsal for a pilot at
 * a Helm and for a player standing on a deck, as Sable on the server tracks neither.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PlaytestVesselGameTests {
    private PlaytestVesselGameTests() {}

    /** A pilot seated at the ship's Helm and a player standing on its deck are each on that ship; a player four blocks over the deck is on none. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPilotAndAPlayerOnTheDeckRecordTheirShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(977_000, 200, 3_000);
        String[] seen = new String[4];
        ServerPlayer[] others = new ServerPlayer[2];
        AeronauticsGameTests.holdShip(helper, pos, false, 0, 10, (pilot, ship) -> {
            String id = ship.getUniqueId().toString();
            seen[0] = id;
            // The seat is moved by our code, so Sable tracks neither it nor its pilot: the Helm's ship must come from the seat.
            AeronauticsGameTests.assertUntracked(helper, pilot, "the seated pilot");
            helper.assertTrue(!Holds.isHeld(pilot), "the pilot is held, so the seat is not what names its ship");
            BlockPos helm = ((HelmSeat) pilot.getVehicle()).helmPos();
            BlockPos deck = helm.below().north(2);
            Vec3 stand = ship.logicalPose().transformPosition(new Vec3(deck.getX() + 0.5, deck.getY() + 1.0, deck.getZ() + 0.5));
            // The seat, not the deck probe: the Helm's own block lies under a seated pilot, so for this one read its box is put eight blocks
            // over the deck (still seated; the seat puts it back next tick), where no ship's block is under its feet.
            Vec3 seated = pilot.position();
            pilot.setPos(stand.x, stand.y + 8.0, stand.z);
            seen[1] = PlaytestRecorder.vessel(pilot);
            pilot.setPos(seated.x, seated.y, seated.z);
            helper.assertTrue(id.equals(PlaytestRecorder.vessel(pilot)), "the seated pilot in its chair has vessel '" + PlaytestRecorder.vessel(pilot) + "'");
            ServerPlayer standing = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y + 0.01, stand.z);
            ServerPlayer above = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y + 4.0, stand.z);
            others[0] = standing;
            others[1] = above;
            // As a client standing there would: its move, made on the client, reaches the server as a packet.
            TestPlayers.acceptTeleports(standing);
            standing.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(stand.x, stand.y + 0.01, stand.z, true));
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!Holds.isHeld(standing), "the player on the deck is held, so the probe is not what names its ship");
                AeronauticsGameTests.assertUntracked(helper, standing, "the player standing on the deck");
                seen[2] = PlaytestRecorder.vessel(standing);
                seen[3] = PlaytestRecorder.vessel(above);
            });
        }, log -> {
            for (ServerPlayer other : others) {
                if (other != null) {
                    TestPlayers.remove(other);
                }
            }
            helper.assertTrue(seen[0] != null && seen[0].equals(seen[1]), "the seated pilot's vessel is '" + seen[1] + "', not its ship " + seen[0]);
            helper.assertTrue(seen[0].equals(seen[2]), "the player standing on the deck has vessel '" + seen[2] + "', not the ship " + seen[0]);
            helper.assertTrue("".equals(seen[3]), "a player four blocks over the deck has vessel '" + seen[3] + "', not none");
            helper.succeed();
        });
    }

    /**
     * {@code debug vessel} (debug-vessel, 2026-12-12) names the step that found each player's ship: the seat for a seated pilot, the deck probe
     * (with the block it hit) for a player standing on the deck, and none for a player four blocks over it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void debugVesselNamesTheStepThatFoundEachShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(978_000, 200, 3_000);
        String[] label = new String[1];
        @SuppressWarnings("unchecked")
        List<String>[] replies = new List[3];
        ServerPlayer[] others = new ServerPlayer[2];
        AeronauticsGameTests.holdShip(helper, pos, false, 0, 10, (pilot, ship) -> {
            label[0] = VesselReadout.label(ship);
            replies[0] = VesselReadout.lines(pilot);
            BlockPos helm = ((HelmSeat) pilot.getVehicle()).helmPos();
            BlockPos deck = helm.below().north(2);
            Vec3 stand = ship.logicalPose().transformPosition(new Vec3(deck.getX() + 0.5, deck.getY() + 1.0, deck.getZ() + 0.5));
            ServerPlayer standing = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y + 0.01, stand.z);
            ServerPlayer above = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y + 4.0, stand.z);
            others[0] = standing;
            others[1] = above;
            TestPlayers.acceptTeleports(standing);
            standing.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(stand.x, stand.y + 0.01, stand.z, true));
            helper.runAfterDelay(2, () -> {
                replies[1] = VesselReadout.lines(standing);
                replies[2] = VesselReadout.lines(above);
            });
        }, log -> {
            for (ServerPlayer other : others) {
                if (other != null) {
                    TestPlayers.remove(other);
                }
            }
            helper.assertTrue(replies[0] != null && replies[1] != null && replies[2] != null, "a reply was not read");
            String ship = label[0];
            List<String> pilot = replies[0];
            helper.assertTrue(pilot.get(1).equals("1 held: none"), "the seated pilot's held step: " + pilot);
            helper.assertTrue(pilot.get(2).equals("2 seat: " + ship), "the seated pilot's seat step does not name " + ship + ": " + pilot);
            helper.assertTrue(pilot.get(5).equals("Recorder writes: " + ship + " (from step 2, seat)"), "the seated pilot's answer: " + pilot);
            List<String> standing = replies[1];
            helper.assertTrue(standing.get(2).equals("2 seat: not seated") && standing.get(3).equals("3 tracked: none"), "the standing player's steps: " + standing);
            helper.assertTrue(standing.get(4).startsWith("4 deck: " + ship + ", hit minecraft:") && standing.get(4).endsWith("(ship coordinates)"),
                    "the standing player's deck step does not name " + ship + " and the block: " + standing);
            helper.assertTrue(standing.get(5).equals("Recorder writes: " + ship + " (from step 4, deck)"), "the standing player's answer: " + standing);
            List<String> above = replies[2];
            helper.assertTrue(above.get(4).equals("4 deck: nothing within 1.25 blocks"), "the player over the deck's deck step: " + above);
            helper.assertTrue(above.get(5).equals("Recorder writes: none (no step found a ship)"), "the player over the deck's answer: " + above);
            helper.succeed();
        });
    }
}
