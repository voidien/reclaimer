package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.CrashTripwire;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The crash code's trip-wire counts an error, tells the operators once and no one else, and on the GameTest server still throws it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrashTripwireGameTests {
    private CrashTripwireGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anErrorInCrashCodeIsCountedAndToldToOperatorsOnce(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_529_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            var server = helper.getLevel().getServer();
            ServerPlayer op = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 2.5, origin.getY(), origin.getZ() + 0.5);
            // The GameTest server's own op level is 0, so op() alone would give no permission.
            server.getPlayerList().getOps().add(new net.minecraft.server.players.ServerOpListEntry(op.getGameProfile(), 4, false));
            helper.assertTrue(op.hasPermissions(2) && !guest.hasPermissions(2), "the operator is not one, or the guest is");
            List<Packet<?>> toOp = TestPlayers.recordPackets(op, ClientboundSystemChatPacket.class);
            List<Packet<?>> toGuest = TestPlayers.recordPackets(guest, ClientboundSystemChatPacket.class);
            CrashTripwire.clear();
            try {
                for (int i = 0; i < 2; i++) {
                    boolean thrown = false;
                    try {
                        CrashTripwire.guard(server, "test place", () -> {
                            throw new IllegalStateException("on purpose");
                        });
                    } catch (IllegalStateException e) {
                        thrown = true;
                    }
                    helper.assertTrue(thrown, "on the GameTest server the error was not thrown on, so a test would pass over it");
                }
                var trips = CrashTripwire.trips();
                helper.assertTrue(trips.size() == 1 && trips.get(0).count() == 2 && trips.get(0).first().equals("IllegalStateException: on purpose"),
                        "the errors were not counted at their place: " + trips);
                long told = toOp.stream().filter(p -> ((ClientboundSystemChatPacket) p).content().getString().contains("Crash code threw in test place")).count();
                helper.assertTrue(told == 1, "the operator was told " + told + " times, not once");
                helper.assertTrue(toGuest.isEmpty(), "a player who is no operator was told");
                CrashTripwire.guard(server, "test place", () -> {});
                helper.assertTrue(CrashTripwire.trips().get(0).count() == 2, "a body that threw nothing was counted");
            } finally {
                CrashTripwire.clear();
                TestPlayers.stopRecording(op);
                TestPlayers.stopRecording(guest);
                server.getPlayerList().getOps().remove(op.getGameProfile());
                TestPlayers.remove(op);
                TestPlayers.remove(guest);
            }
            helper.succeed();
        });
    }
}
