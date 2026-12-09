package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.railgun.CargoRelay;
import com.voidreclaimer.railgun.CargoRelays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Cargo Relay warns before it fails (relay-wear-warning): as its life falls to {@code railgun.relayWarnTicks}, computers listening at its
 * railgun and at its Catcher, each in its own world, hear {@code vr_relay_failing} with the relay's id and the ticks it has left, once.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRelayWarningGameTests {
    private CCRelayWarningGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRelayAboutToFailWarnsTheComputersAtBothEndsOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = space.getServer().getLevel(RuinedEarth.DIMENSION);
        var server = space.getServer();
        BlockPos gunAt = new BlockPos(227_300, 80, 0);
        BlockPos catcherAt = new BlockPos(227_300, 120, 0);
        GlobalPos gunPos = GlobalPos.of(space.dimension(), gunAt);
        GlobalPos catcherPos = GlobalPos.of(earth.dimension(), catcherAt);
        CargoRelays.of(server).stream().filter(row -> row.links(gunPos, catcherPos)).forEach(row -> CargoRelays.forget(server, row.id()));
        UUID relay = CargoRelays.launch(server, gunPos, catcherPos).orElseThrow().id();
        long warn = Config.RAILGUN_RELAY_WARN_TICKS.get();
        ServerLevel holder = CargoRelays.holder(server);
        var saved = holder.getData(ModAttachments.CARGO_RELAYS);
        holder.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(saved.read().stream()
                .map(row -> row.id().equals(relay) ? new CargoRelay(row.id(), row.railgun(), row.catcher(), row.launchedAt(), warn + 600L) : row).toList(), saved.unread()));
        var atGun = new CCPeripheralGameTests.TestComputer("left");
        var atCatcher = new CCPeripheralGameTests.TestComputer("right");
        var elsewhere = new CCPeripheralGameTests.TestComputer("top");
        ListeningComputers.listen(space, gunAt, atGun);
        ListeningComputers.listen(earth, catcherAt, atCatcher);
        // The Catcher's place, but in deep space: not where the relay leads.
        ListeningComputers.listen(space, catcherAt, elsewhere);
        try {
            CargoRelays.wear(server, CargoRelays.WEAR_CHECK_TICKS);
            long left = warn + 600L - CargoRelays.WEAR_CHECK_TICKS;
            for (var computer : java.util.List.of(atGun, atCatcher)) {
                helper.assertTrue(computer.events.size() == 1, computer.name + " heard " + computer.events.size() + " events");
                Object[] told = computer.events.get(0);
                helper.assertTrue(told.length == 4 && CCEventBridge.RELAY_FAILING.equals(told[0]) && "vr_relay_failing".equals(told[0])
                        && computer.name.equals(told[1]) && relay.toString().equals(told[2]) && Long.valueOf(left).equals(told[3]),
                        computer.name + " heard " + java.util.Arrays.toString(told));
            }
            helper.assertTrue(elsewhere.events.isEmpty(), "a computer in the wrong world heard " + elsewhere.events.size());
            CargoRelays.wear(server, CargoRelays.WEAR_CHECK_TICKS);
            helper.assertTrue(atGun.events.size() == 1 && atCatcher.events.size() == 1, "it warned again a minute later");
        } finally {
            ListeningComputers.stop(space, gunAt, atGun);
            ListeningComputers.stop(earth, catcherAt, atCatcher);
            ListeningComputers.stop(space, catcherAt, elsewhere);
            CargoRelays.forget(server, relay);
        }
        helper.succeed();
    }
}
