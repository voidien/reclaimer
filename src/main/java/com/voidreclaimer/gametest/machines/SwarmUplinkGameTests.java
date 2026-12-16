package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.SwarmUplink;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.SwarmStatusPayload;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Swarm Uplink (the Dyson plan's swarm-hud-module): a wearer is told the swarm, a body without one is told nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwarmUplinkGameTests {
    private SwarmUplinkGameTests() {}

    /**
     * Two bodies side by side, one with a Swarm Uplink in a sensor slot: a second of the sender tells the wearer the live satellites and
     * the tier, and the other nothing; told once, it is not told the same again; with the module out, the wearer is told none once.
     */
    @GameTest(template = "empty")
    public static void aWearerIsToldTheSwarmAndABodyWithoutOneIsNot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer wearer = TestPlayers.survivalInDeepSpace(helper, 143_700.5, 100.0, 0.5);
        ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, 143_704.5, 100.0, 0.5);
        try {
            TestPlayers.Recorder toWearer = TestPlayers.record(wearer, SwarmStatusPayload.TYPE);
            TestPlayers.Recorder toOther = TestPlayers.record(other, SwarmStatusPayload.TYPE);
            TestPlayers.installModule(wearer, ModuleKind.SENSOR, 0, new ItemStack(ModItems.SWARM_UPLINK.get()));
            helper.assertTrue(SwarmUplink.has(wearer) && !SwarmUplink.has(other), "the module did not count on the wearer alone");

            DysonSphereData sphere = DysonSphereData.of(space);
            SwarmUplink.tell(space.getServer());
            helper.assertTrue(toWearer.count(SwarmStatusPayload.class) == 1, "the wearer was sent " + toWearer.count(SwarmStatusPayload.class) + " readings, not one");
            SwarmStatusPayload.Status status = toWearer.all(SwarmStatusPayload.class).get(0).status().orElse(null);
            helper.assertTrue(status != null && status.live() == sphere.satellites() && status.tier() == sphere.tier(),
                    "the wearer read " + status + " of " + sphere.satellites() + " live at tier " + sphere.tier());
            helper.assertTrue(toOther.count(SwarmStatusPayload.class) == 0, "a body without an Uplink was sent " + toOther);

            SwarmUplink.tell(space.getServer());
            helper.assertTrue(toWearer.count(SwarmStatusPayload.class) == 1 || !toWearer.all(SwarmStatusPayload.class).get(1).equals(toWearer.all(SwarmStatusPayload.class).get(0)), "the same reading was sent twice");

            TestPlayers.installModule(wearer, ModuleKind.SENSOR, 0, ItemStack.EMPTY);
            int before = toWearer.count(SwarmStatusPayload.class);
            SwarmUplink.tell(space.getServer());
            helper.assertTrue(toWearer.count(SwarmStatusPayload.class) == before + 1 && toWearer.all(SwarmStatusPayload.class).get(before).equals(SwarmStatusPayload.NONE),
                    "with the module out the wearer was sent " + toWearer.all(SwarmStatusPayload.class).subList(before, toWearer.count(SwarmStatusPayload.class)));
            helper.assertTrue(toOther.count(SwarmStatusPayload.class) == 0, "a body that never wore one was sent " + toOther);
            helper.succeed();
        } finally {
            TestPlayers.remove(wearer);
            TestPlayers.remove(other);
        }
    }
}
