package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A passenger hovering in their ship's frame as the server crashes is back in it (crew-frame-kept; Aeronautics suite, a restart pair). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class CrewCrashGameTests {
    private static final BlockPos DECK = new BlockPos(1_842_440, 200, 3_000);
    private static final UUID PASSENGER = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7711");
    private static final UUID WALKED_OFF = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7712");
    private static final UUID LOGGED_OUT = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7713");

    private static final UUID WAITS = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7714");

    private CrewCrashGameTests() {}

    /** Whether the overworld's saved data, as it is on the disk now, names {@code player}. */
    private static boolean onDisk(ServerLevel overworld, UUID player) {
        var storage = (com.voidreclaimer.mixin.DimensionDataStorageAccessor) overworld.getDataStorage();
        for (String name : java.util.List.copyOf(storage.void_reclaimer$cache().keySet())) {
            java.io.File file = storage.void_reclaimer$dataFile(name);
            try {
                if (file.isFile() && net.minecraft.nbt.NbtIo.readCompressed(file.toPath(), net.minecraft.nbt.NbtAccounter.unlimitedHeap()).toString()
                        .contains(player.toString())) {
                    return true;
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return false;
    }

    private static Optional<ServerSubLevel> ship(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream().filter(ship -> !ship.isRemoved()
                && DECK.distToCenterSqr(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z()) < 32 * 32)
                .findFirst();
    }

    /** Joins and flies {@code up} blocks over the deck, in its frame. */
    private static ServerPlayer hover(GameTestHelper helper, ServerLevel level, UUID id, String name, double up) {
        ServerPlayer player = TestPlayers.joinAs(helper, id, name);
        Vec3 at = Vec3.atBottomCenterOf(DECK).add(0, up, 0);
        player.teleportTo(level, at.x, at.y, at.z, 0f, 0f);
        TestPlayers.acceptTeleports(player);
        ShipFrame.carried(player, ship(level).orElseThrow().getUniqueId(), Vec3.ZERO);
        helper.assertTrue(BlackHoleShips.vesselOf(player) == null && ShipFrame.ship(player) == ship(level).orElseThrow(),
                name + " does not hover in the ship's frame: " + ShipFrame.readout(player));
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHoveringPassengerIsBackInTheShipsFrameAfterACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, DECK, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int x = -2; x <= 2; x++) {
                level.setBlock(DECK.offset(x, 0, 0), Blocks.STONE.defaultBlockState(), 3);
            }
            AeronauticsGameTests.command(level.getServer(), level, DECK, "sable assemble connected " + DECK.getX() + " " + DECK.getY() + " " + DECK.getZ());
            ServerPlayer[] off = new ServerPlayer[1];
            ServerPlayer[] gone = new ServerPlayer[1];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        hover(helper, level, PASSENGER, "vr_test_crew_crash", 2.5);
                        helper.assertTrue(!onDisk(level.getServer().overworld(), PASSENGER), "the passenger is on the disk already, so this shows nothing");
                        // Another ship made: every ship and player is written at once, and who is aboard with them.
                        BlockPos other = DECK.offset(0, 0, 40);
                        level.setBlock(other, Blocks.STONE.defaultBlockState(), 3);
                        AeronauticsGameTests.command(level.getServer(), level, other, "sable assemble connected " + other.getX() + " " + other.getY() + " " + other.getZ());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(onDisk(level.getServer().overworld(), PASSENGER),
                            "the ships were written and not who is aboard them: " + CrewAway.of(level.getServer(), PASSENGER)))
                    .thenExecute(() -> {
                        // One whose client has not confirmed its place yet, back or just through a portal, is in no frame: aboard all the same.
                        ServerPlayer waits = hover(helper, level, WAITS, "vr_test_crew_waits", 2.5);
                        ServerSubLevel deck = ship(level).orElseThrow();
                        var place = com.voidreclaimer.ship.motion.RejoinPlace.at(waits, deck).orElseThrow();
                        waits.teleportTo(DECK.getX() + 0.5, DECK.getY() + 40, DECK.getZ() + 0.5);
                        com.voidreclaimer.ship.motion.RejoinPlace.later(waits, deck.getUniqueId(), place);
                        level.getServer().getPlayerList().saveAll();
                        Optional<CrewAway.Aboard> saved = CrewAway.of(level.getServer(), WAITS);
                        TestPlayers.remove(waits);
                        Optional<CrewAway.Aboard> left = CrewAway.of(level.getServer(), WAITS);
                        helper.assertTrue(saved.flatMap(CrewAway.Aboard::place).filter(place::equals).isPresent(), "one waiting to be put back was saved as " + saved);
                        helper.assertTrue(left.flatMap(CrewAway.Aboard::place).filter(place::equals).isPresent(), "one waiting to be put back left as " + left);
                        off[0] = hover(helper, level, WALKED_OFF, "vr_test_crew_off", 3.5);
                        gone[0] = hover(helper, level, LOGGED_OUT, "vr_test_crew_gone", 2.5);
                        level.getServer().getPlayerList().saveAll();
                        helper.assertTrue(CrewAway.of(level.getServer(), WALKED_OFF).isPresent(), "a passenger saved in the ship's frame was not written down aboard it");
                        // Off by themselves since: the next save says so.
                        off[0].teleportTo(DECK.getX() + 0.5, DECK.getY() + 20, DECK.getZ() + 0.5);
                        level.getServer().saveEverything(true, true, true);
                        helper.assertTrue(CrewAway.of(level.getServer(), LOGGED_OUT).isPresent(), "the one to log out later is not written down aboard");
                        helper.assertTrue(CrewAway.of(level.getServer(), WALKED_OFF).isEmpty(), "one who left the ship is still written down aboard it");
                        // The area's chunk is not kept loaded over the crash, so the passenger is back before their ship.
                        // Only the one chunk: letting go of one not forced would mark the list as saved.
                        level.setChunkForced(DECK.getX() >> 4, DECK.getZ() >> 4, false);
                        RestartTests.saveLevelData(level);
                        RestartTests.saveLevelData(level.getServer().overworld());
                        // Left the ship after the last save and logged out: only their own file is written after that.
                        gone[0].teleportTo(DECK.getX() + 0.5, DECK.getY() + 30, DECK.getZ() + 0.5);
                        TestPlayers.remove(gone[0]);
                    })
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHoveringPassengerIsBackInTheShipsFrameAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer[] back = new ServerPlayer[3];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(ship(level).isEmpty(), "the ship is loaded before anyone is back, so this shows nothing");
                    back[0] = TestPlayers.joinAs(helper, PASSENGER, "vr_test_crew_crash");
                    back[1] = TestPlayers.joinAs(helper, WALKED_OFF, "vr_test_crew_off");
                    Optional<CrewAway.Aboard> stale = CrewAway.of(level.getServer(), LOGGED_OUT);
                    helper.assertTrue(stale.isEmpty(), "one who left the ship and logged out before the crash is still written down aboard it: " + stale);
                    back[2] = TestPlayers.joinAs(helper, LOGGED_OUT, "vr_test_crew_gone");
                    for (ServerPlayer player : back) {
                        TestPlayers.acceptTeleports(player);
                    }
                    helper.assertTrue(CrewAway.armed(PASSENGER), "the passenger, back before their ship, does not wait for it: " + CrewAway.of(level.getServer(), PASSENGER));
                    level.setChunkForced(DECK.getX() >> 4, DECK.getZ() >> 4, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(ship(level).isPresent(), "the ship is not loaded yet"))
                .thenWaitUntil(() -> helper.assertTrue(ship(level).orElseThrow().getUniqueId().equals(ShipFrame.carried(back[0])),
                        "the passenger back from the crash is not in the ship's frame: " + ShipFrame.readout(back[0]) + "; " + CrewAway.logoutNow(back[0])))
                .thenExecute(() -> {
                    Vec3 place = Vec3.atBottomCenterOf(DECK).add(0, 2.5, 0);
                    helper.assertTrue(back[0].position().distanceTo(place) < 0.1, "the passenger is at " + back[0].position() + ", not over the deck at " + place);
                    helper.assertTrue(ShipFrame.ship(back[1]) == null, "one who had left the ship is back in its frame: " + ShipFrame.readout(back[1]));
                    helper.assertTrue(CrewAway.of(level.getServer(), PASSENGER).isEmpty(), "the passenger's line did not end");
                    double from = back[2].position().distanceTo(Vec3.atBottomCenterOf(DECK).add(0, 30, 0));
                    helper.assertTrue(from < 0.1, "one who logged out off the ship is " + from + " blocks from where they left");
                    for (ServerPlayer player : back) {
                        TestPlayers.remove(player);
                    }
                })
                .thenSucceed();
    }
}
