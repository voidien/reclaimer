package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.earth.AcidDrizzle;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.weather.DebrisRock;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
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
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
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
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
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

    private static int cartridges(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack -> stack.is(ModTags.AIR_FILTERS)).mapToInt(ItemStack::getCount).sum();
    }

    private static boolean worn(ServerPlayer player) {
        return Bodies.data(player).sections().values().stream().anyMatch(stack -> Wear.condition(stack) < 1f);
    }

    /** It burns a filter a stretch while the air reaches the body, and only then, and with none left the air gets in. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aToxicAirFilterKeepsTheAirOutWhileItHasFilters(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos pos = new BlockPos(160, 220, 440);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 100, 0.5);
            try {
                player.teleportTo(earth, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                Bodies.store(player, Bodies.starter());
                BodyView bare = Bodies.view(player);
                Bodies.store(player, bare.data().withModule(utilityMount(bare), new ItemStack(ModItems.TOXIC_AIR_FILTER.get())));
                player.getInventory().add(new ItemStack(ModItems.FILTER_CARTRIDGE.get(), 2));

                AcidDrizzle.second(player);
                helper.assertTrue(cartridges(player) == 1, "the first second burned " + (2 - cartridges(player)) + " filters");
                for (int second = 1; second < 600; second++) {
                    AcidDrizzle.second(player);
                }
                helper.assertTrue(cartridges(player) == 1, "a filter lasted less than ten minutes");
                AcidDrizzle.second(player);
                helper.assertTrue(cartridges(player) == 0, "a filter lasted more than ten minutes");
                helper.assertFalse(worn(player), "the air got in with a filter burning");

                // A roof spares it: the air doesn't reach the body, so the last filter's time stays where it is.
                int left = player.getData(ModAttachments.AIR_FILTER_SECONDS);
                BlockPos roof = pos.above(4);
                earth.setBlock(roof, Blocks.STONE.defaultBlockState(), 3);
                AcidDrizzle.second(player);
                earth.setBlock(roof, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(player.getData(ModAttachments.AIR_FILTER_SECONDS) == left, "a filter burned under a roof");

                player.setData(ModAttachments.AIR_FILTER_SECONDS, 0);
                for (int second = 0; second < 1200; second++) {
                    AcidDrizzle.second(player);
                }
                helper.assertTrue(worn(player), "the air stayed out with no filter left");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, pos, 2, false);
            }
        });
    }

    /** It answers only the kinds it names, so other weather gets through and burns nothing. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "air_filter_other")
    public static void aToxicAirFilterLeavesOtherWeatherAlone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(189_152, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            BodyView bare = Bodies.view(player);
            Bodies.store(player, bare.data().withModule(utilityMount(bare), new ItemStack(ModItems.TOXIC_AIR_FILTER.get())));
            player.getInventory().add(new ItemStack(ModItems.FILTER_CARTRIDGE.get(), 2));
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
            SpaceWeatherTicker.start(space, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm"));
            for (int second = 0; second < 3; second++) {
                SpaceWeatherTicker.second(space);
            }
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() < energy.capacity(), "the filter stopped a storm it doesn't name");
            helper.assertTrue(cartridges(player) == 2, "it burned a filter on a storm it doesn't name");
            SpaceWeatherTicker.stop(space);
            space.setData(ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Each sensor is a different job: a second of the same one is refused, and another kind goes on beside it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStormScannerIsItsOwnSensor(GameTestHelper helper) {
        BlockPos origin = new BlockPos(189_568, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView view = Bodies.view(player);
            java.util.List<BodyData.Mount> mounts = view.mounts().stream().filter(found -> found.kind() == ModuleKind.SENSOR).toList();
            helper.assertTrue(mounts.size() >= 2, "a Mech has " + mounts.size() + " sensor mounts");
            ItemStack scanner = new ItemStack(ModItems.STORM_SCANNER.get());
            helper.assertFalse(com.voidreclaimer.weather.StormScanner.has(player), "a bare Mech has a Scanner");
            BodyData.Mount core = view.mounts().stream().filter(found -> found.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            Bodies.store(player, view.data().withModule(core, new ItemStack(ModItems.CORE_MK2.get())).withModule(mounts.get(0), scanner));
            helper.assertTrue(com.voidreclaimer.weather.StormScanner.has(player), "the Scanner did not count");

            BodyView fitted = Bodies.view(player);
            helper.assertTrue(BodyRules.canInstallModule(fitted, mounts.get(1), new ItemStack(ModItems.STORM_SCANNER.get())) == BodyRules.Check.REPEATED, "a second Scanner went on");
            helper.assertTrue(BodyRules.canInstallModule(fitted, mounts.get(0), new ItemStack(ModItems.STORM_SCANNER.get())) == BodyRules.Check.OK, "a Scanner could not replace itself");
            helper.assertTrue(BodyRules.canInstallModule(fitted, mounts.get(1), new ItemStack(ModItems.DUST_SENSOR.get())) == BodyRules.Check.OK, "another kind of sensor was refused");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The seconds left in a burning air filter are kept on death, as the body that burns it is. */
    @GameTest(template = "empty")
    public static void aBurningFilterOutlivesADeath(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 12_000.5, 80, 600.5);
        ServerPlayer respawned = null;
        try {
            player.setData(ModAttachments.AIR_FILTER_SECONDS, 37);
            respawned = player.server.getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            int left = respawned.getData(ModAttachments.AIR_FILTER_SECONDS);
            helper.assertTrue(left == 37, "the filter had 37 seconds left, and " + left + " after the respawn");
            helper.succeed();
        } finally {
            TestPlayers.remove(respawned != null ? respawned : player);
        }
    }
}
