package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.RangeModule;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Range Module ({@link RangeModule}): the body wearing it is a moving node of the signal network. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RangeModuleGameTests {
    private RangeModuleGameTests() {}

    /**
     * A body past a seat's reach and inside its own module's: fitted and powered, it carries the signal on to a shell beyond, in one hop,
     * and pays its drain each second; not past its own range; not in low power; not unfitted; and never to itself. All in one tick,
     * so no other test reads the network while this body is on it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyWearingARangeModuleCarriesTheSignalOn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        LinkState.Place seat = new LinkState.Place(space.dimension(), new Vec3(211_700.5, 80.5, 610_000.5), 0f, 0f);
        double seatRange = Signal.range(server, seat);
        double range = RangeModule.range();
        Vec3 body = seat.position().add(seatRange * 0.9, 0.0, 0.0);
        LinkState.Place shell = new LinkState.Place(space.dimension(), body.add(range * 0.5, 0.0, 0.0), 0f, 0f);
        LinkState.Place tooFar = new LinkState.Place(space.dimension(), body.add(range * 1.1, 0.0, 0.0), 0f, 0f);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
        try {
            helper.assertTrue(seatRange * 0.9 + range * 0.5 > seatRange, "the shell is in the seat's own reach");
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "the seat reaches the shell with no module: " + Signal.read(server, seat, shell));

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RANGE_MODULE.get()));
            helper.assertTrue(RangeModule.has(player) && RangeModule.carries(player), "the fitted module does not count");
            RelayGraph.Reading carried = Signal.read(server, seat, shell);
            helper.assertTrue(carried.reachable() && carried.hops() == 1, "the body did not carry the signal on: " + carried);
            helper.assertTrue(!Signal.read(server, seat, tooFar).reachable(), "the body carried the signal past its own range");

            float before = player.getData(ModAttachments.ENERGY).energy();
            RangeModule.second(player);
            float drained = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(drained - Config.RANGE_MODULE_ENERGY.get().floatValue()) < 0.01f, "a second drained " + drained);

            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            boolean dark = Signal.read(server, seat, shell).reachable();
            player.setData(ModAttachments.ENERGY, energy);
            helper.assertTrue(!dark, "a body in low power carried the signal on");

            Vec3 alone = seat.position().add(seatRange * 1.2, 0.0, 0.0);
            player.teleportTo(alone.x, alone.y, alone.z);
            helper.assertTrue(!Signal.read(server, seat, new LinkState.Place(space.dimension(), player.position(), 0f, 0f)).reachable(), "a body past the seat's reach was reached through itself");

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, ItemStack.EMPTY);
            player.teleportTo(body.x, body.y, body.z);
            helper.assertTrue(!RangeModule.has(player) && !Signal.read(server, seat, shell).reachable(), "an unfitted body carried the signal on");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
