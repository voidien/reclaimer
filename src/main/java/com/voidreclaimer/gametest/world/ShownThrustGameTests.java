package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.flight.ShownThrust;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What others are shown of a player's thrusters ({@link ShownThrust}, {@link ModAttachments#SHOWN_THRUST}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShownThrustGameTests {
    private static final FlightInput FORWARD_UP = FlightInput.of(true, false, false, false, true, false);

    private ShownThrustGameTests() {}

    /** A player firing its thrusters is shown its direction keys, without its flags, and nothing once it lets go. */
    @GameTest(template = "empty")
    public static void othersAreShownTheKeysAPlayerThrustsWith(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_567_000.5, 80, 0.5);
        ServerPlayer watcher = TestPlayers.survivalInDeepSpace(helper, 1_567_004.5, 80, 0.5);
        try {
            player.setData(ModAttachments.FLIGHT_INPUT, FORWARD_UP.withBoost(true).withSpeedLimit(true));
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FORWARD_UP),
                    "thrusting forward and up showed " + player.getData(ModAttachments.SHOWN_THRUST));
            helper.assertTrue(ShownThrust.sendsTo(player, watcher), "the player beside it is not sent what it is shown");
            helper.assertTrue(!ShownThrust.sendsTo(player, player), "the player is sent its own keys back");
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withBoost(true));
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                    "after letting go it still showed " + player.getData(ModAttachments.SHOWN_THRUST));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
            TestPlayers.remove(watcher);
        }
    }

    /** Keys held with no power, or with the thrusters switched off, fire nothing, so nothing is shown. */
    @GameTest(template = "empty")
    public static void keysThatFireNoThrusterShowNothing(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_568_000.5, 80, 0.5);
        try {
            EnergyData full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, full.capacity(), true));
            player.setData(ModAttachments.FLIGHT_INPUT, FORWARD_UP);
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                    "in low power it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            player.setData(ModAttachments.ENERGY, full);
            FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
            player.setData(ModAttachments.FLIGHT_SETTINGS, new FlightSettings(settings.dampener(), settings.creativeThrusters(),
                    settings.rcsLock(), settings.aimSteering(), true));
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FlightInput.NONE),
                    "with the thrusters off it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            player.setData(ModAttachments.FLIGHT_SETTINGS, settings);
            player.doTick();
            helper.assertTrue(player.getData(ModAttachments.SHOWN_THRUST).equals(FORWARD_UP),
                    "powered, with the thrusters on, it showed " + player.getData(ModAttachments.SHOWN_THRUST));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
