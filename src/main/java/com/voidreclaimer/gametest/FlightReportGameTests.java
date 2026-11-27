package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightReport;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug flight} (n1126b-crawl-debug-line, replay finding 69) read from a real body: the keys last heard, the top speed, and why it does not fly. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FlightReportGameTests {
    private FlightReportGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theFlightReportNamesTheKeysHeardTheTopSpeedAndWhyABodyDoesNotFly(GameTestHelper helper) {
        BlockPos at = new BlockPos(236_800, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
                List<String> lines = FlightReport.lines(player);
                helper.assertTrue(lines.get(0).endsWith("flies by thrusters"), "the first line: " + lines.get(0));
                helper.assertTrue(lines.get(1).contains("forward (W)"), "the keys line: " + lines.get(1));
                helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("Ship frame, as the server has it: no ship's frame; Sable counts the body as on no ship; in that frame the body moves at 0.0 b/s")),
                        "the frame line of a body alone in space: " + lines);
                String top = String.format(Locale.ROOT, "%.1f", Handling.of(player).maxSpeed() * 20.0);
                helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("Top speed in force: " + top + " b/s")),
                        "the top speed line should read " + top + " b/s: " + lines);

                player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
                List<String> off = FlightReport.lines(player);
                helper.assertTrue(off.get(0).contains("does not fly by thrusters: the thrusters are switched off"), "a switched-off body: " + off.get(0));
                player.setData(ModAttachments.FLIGHT_SETTINGS, FlightSettings.DEFAULT);
                helper.assertTrue(FlightReport.lines(player).get(0).endsWith("flies by thrusters"), "the thrusters back on: " + FlightReport.lines(player).get(0));
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
