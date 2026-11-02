package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.weather.DebrisRock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The modules that answer the weather. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WeatherModuleGameTests {
    private WeatherModuleGameTests() {}

    private static BodyData.Mount utilityMount(BodyView view) {
        return view.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
    }

    /** A rock from just off the body's chest, flown until it ends. */
    private static void hit(ServerLevel level, ServerPlayer player) {
        Vec3 chest = player.getBoundingBox().getCenter();
        DebrisRock rock = DebrisRock.launch(level, chest.add(0.0, 0.0, 6.0), new Vec3(0.0, 0.0, -1.0));
        for (int tick = 0; tick < 12 && !rock.isRemoved(); tick++) {
            rock.tick();
        }
    }

    /** A rock costs energy instead of health until there isn't enough to pay, when it hurts again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDeflectorStopsRocksForEnergyAndDropsAtEmpty(GameTestHelper helper) {
        BlockPos origin = new BlockPos(188_320, 300, 8);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = utilityMount(bare);
            ItemStack deflector = new ItemStack(ModItems.DEFLECTOR.get());
            Bodies.store(player, bare.data().withModule(mount, deflector));
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            float whole = player.getHealth();
            EnergyData full = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(full.capacity(), full.capacity(), false), true);

            hit(space, player);
            helper.assertTrue(player.getHealth() == whole, "a rock got through: " + player.getHealth() + " of " + whole);
            float used = full.capacity() - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(used - 6f) < 0.01f, "a rock cost " + used + " energy, not 6");

            Energy.update(player, new EnergyData(5f, full.capacity(), false), true);
            hit(space, player);
            helper.assertTrue(player.getHealth() < whole, "a rock stopped with too little energy to pay for it");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == 5f, "a rock it could not stop still cost energy");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** With none fitted a rock hurts as ever, and a Drone is too small to carry one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDeflectorNeedsAMechOrLarger(GameTestHelper helper) {
        BlockPos origin = new BlockPos(188_736, 300, 8);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            float whole = player.getHealth();
            hit(space, player);
            helper.assertTrue(player.getHealth() < whole, "a rock did nothing to a bare body");

            Bodies.store(player, Bodies.starter());
            BodyView drone = Bodies.view(player);
            helper.assertTrue(BodyRules.canInstallModule(drone, utilityMount(drone), new ItemStack(ModItems.DEFLECTOR.get())) != BodyRules.Check.OK, "a Drone took a Deflector");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
