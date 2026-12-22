package com.voidreclaimer.gametest.earth;

import com.simibubi.create.api.stress.BlockStressValues;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.DysonTiers;
import com.voidreclaimer.dyson.MirroredLight;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.terraform.SpireAssembly;
import com.voidreclaimer.terraform.SpireBlockEntity;
import com.voidreclaimer.terraform.Spires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.ArrayList;
import java.util.List;

/**
 * What a Genesis Pulse costs: a catalyst, two tanks and rotation while charging. Towers stand high over sector 14 of ruined
 * Earth, which nothing restores, and every test takes its tower down in the tick it ends, before a wave can touch the ground.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpireCostGameTests {
    private SpireCostGameTests() {}

    private interface Test {
        void run(ServerLevel earth, SpireBlockEntity spire, BlockPos pos);
    }

    private static void inTower(GameTestHelper helper, int x, Test test) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos pos = new BlockPos(x, 200, 300);
        SpireGameTests.forceChunks(earth, pos, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, pos, () -> {
            try {
                SpireTowerGameTests.clear(earth, pos);
                test.run(earth, SpireTowerGameTests.build(helper, earth, pos), pos);
            } finally {
                SpireTowerGameTests.clear(earth, pos);
                SpireGameTests.forceChunks(earth, pos, 8, false);
            }
        }));
    }

    private static void load(SpireBlockEntity spire) {
        spire.catalyst().setStackInSlot(0, new ItemStack(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get(), 2));
        spire.waterTank().fill(new FluidStack(ModFluids.PURIFIED_WATER.source().get(), Config.SPIRE_WATER.get() + 100), IFluidHandler.FluidAction.EXECUTE);
        spire.slurryTank().fill(new FluidStack(ModFluids.BIO_NUTRIENT_SLURRY.source().get(), Config.SPIRE_SLURRY.get() + 100), IFluidHandler.FluidAction.EXECUTE);
        spire.oxygenTank().fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), Config.SPIRE_OXYGEN.get() + 100), IFluidHandler.FluidAction.EXECUTE);
    }

    /** Create drops the speed of a block with no source every so often, so the count is a little short of the ticks asked for. */
    private static void turn(SpireBlockEntity spire, float rpm, int ticks) {
        for (int i = 0; i < ticks; i++) {
            spire.setSpeed(rpm);
            spire.tick();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPulseNeedsEveryPartOfItsCost(GameTestHelper helper) {
        inTower(helper, 20, (earth, spire, pos) -> {
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_CATALYST, "no catalyst");
            spire.catalyst().setStackInSlot(0, new ItemStack(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get()));
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_WATER, "no water");
            spire.waterTank().fill(new FluidStack(ModFluids.PURIFIED_WATER.source().get(), Config.SPIRE_WATER.get() - 1), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_WATER, "one millibucket short of water");
            spire.waterTank().fill(new FluidStack(ModFluids.PURIFIED_WATER.source().get(), 1), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_SLURRY, "no slurry");
            spire.slurryTank().fill(new FluidStack(ModFluids.BIO_NUTRIENT_SLURRY.source().get(), Config.SPIRE_SLURRY.get()), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_OXYGEN, "no oxygen");
            // The Electrolyzer's oxygen, as a pipe brings it: any fluid of #c:oxygen counts (the Oxygen Calls page, 2026-11-19).
            spire.fluids().fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), Config.SPIRE_OXYGEN.get() - 1), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_OXYGEN, "one millibucket short of oxygen");
            spire.fluids().fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), 1), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_ROTATION, "no rotation");
            spire.setSpeed(Config.SPIRE_MIN_RPM.get() - 1);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_ROTATION, "too slow");
            spire.setSpeed(-Config.SPIRE_MIN_RPM.get());
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start with everything there");
            helper.assertTrue(spire.charging() && !spire.running(), "a pulse should charge first");
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.BUSY, "a second start during the charge");
            helper.succeed();
        });
    }

    /** The batch of the mirrored-light tests: they set the swarm's count, which every Spire and Greenhouse on Earth reads. */
    public static final String LIGHT_BATCH = "earth_mirrored_light";

    /** The most one tick at {@code rpm} moved the charge in {@code ticks} ticks (Create drops a sourceless speed now and then). */
    private static float steepest(SpireBlockEntity spire, float rpm, int ticks) {
        float most = 0f;
        for (int i = 0; i < ticks; i++) {
            spire.setSpeed(rpm);
            float before = spire.chargeProgress();
            spire.tick();
            most = Math.max(most, spire.chargeProgress() - before);
        }
        return most;
    }

    /**
     * Mirrored light (row n1206f-swarm-earth-speed): with 500 light satellites in the swarm a tower on Earth charges half as fast
     * again as with none, at the same shaft speed; satellites set to mapping beam no light and add nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = LIGHT_BATCH)
    public static void aFullSwarmsMirroredLightChargesATowerFaster(GameTestHelper helper) {
        inTower(helper, 20, (earth, spire, pos) -> {
            DysonSphereData saved = DysonSphereData.of(earth.getServer());
            try {
                load(spire);
                spire.setSpeed(64f);
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start");
                Dyson.set(earth.getServer(), saved.withMappingShare(0).withSatellites(0));
                float dark = steepest(spire, 64f, 10);
                Dyson.set(earth.getServer(), saved.withMappingShare(0).withSatellites(DysonTiers.SWARM_FULL));
                float lit = steepest(spire, 64f, 10);
                double told = new com.voidreclaimer.compat.cc.SpirePeripheral().getMirroredLight(spire);
                Dyson.set(earth.getServer(), saved.withMappingShare(1).withSatellites(DysonTiers.SWARM_FULL));
                float mapping = steepest(spire, 64f, 10);
                double want = MirroredLight.factor(DysonTiers.SWARM_FULL, Config.DYSON_EARTH_LIGHT_BONUS.get());
                helper.assertTrue(dark > 0f && want > 1.4, "no charge at 64 RPM (" + dark + ") or no bonus in the config (" + want + ")");
                helper.assertTrue(Math.abs(lit / dark - want) < 1e-3, "a full swarm charged " + lit / dark + " times as fast, wanted " + want);
                helper.assertTrue(Math.abs(told - want) < 1e-9, "getMirroredLight said " + told + ", wanted " + want);
                helper.assertTrue(Math.abs(mapping / dark - 1.0) < 1e-3, "a swarm all mapping charged " + mapping / dark + " times as fast, wanted 1");
                helper.assertTrue(spire.charging(), "the charge ended inside the test");
            } finally {
                Dyson.set(earth.getServer(), saved);
            }
            helper.succeed();
        });
    }

    /** A Spire at work on its charge says what the charge does and how far it is (a waiting one is full, so it gives no number), on the goggles' first line and to a hand that asks for a pulse again. */
    private static void assertSays(GameTestHelper helper, SpireBlockEntity spire, String key, float charge) {
        List<Component> lines = new ArrayList<>();
        spire.addMachineLines(lines);
        for (String told : List.of("goggles", "message")) {
            Component line = told.equals("goggles") ? lines.getFirst() : spire.line(spire.tryStart());
            String want = told + ".void_reclaimer.spire." + key;
            helper.assertTrue(line.getContents() instanceof TranslatableContents words && words.getKey().equals(want)
                    && (key.equals("waiting") || words.getArgs().length == 1 && words.getArgs()[0].equals(Math.round(charge * 100f))), "wanted " + want + " at " + charge + ", read " + line);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theChargeNeedsRotationAndPaysWhenItEnds(GameTestHelper helper) {
        inTower(helper, 52, (earth, spire, pos) -> {
            load(spire);
            spire.setSpeed(64f);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start");
            int ticks = Config.SPIRE_CHARGE_TICKS.get();
            turn(spire, 64f, ticks / 2);
            float half = spire.chargeProgress();
            helper.assertTrue(half > 0.4f && half < 0.6f, "half the ticks gave " + half);
            assertSays(helper, spire, "charging", half);
            turn(spire, 0f, 50);
            assertSays(helper, spire, "charge_stalled", half);
            helper.assertTrue(spire.charging() && spire.chargeProgress() == half, "a still shaft moved the charge: " + spire.chargeProgress());
            helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 2 && spire.waterTank().getFluidAmount() == Config.SPIRE_WATER.get() + 100,
                    "paid before the charge ended");
            for (int i = 0; i < ticks && spire.charging(); i++) {
                turn(spire, 128f, 1);
            }
            helper.assertTrue(!spire.charging() && spire.running(), "the pulse did not leave: " + spire.chargeProgress());
            helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 2 - Config.SPIRE_CATALYSTS.get(), "catalysts left " + spire.catalyst().getStackInSlot(0));
            helper.assertTrue(spire.waterTank().getFluidAmount() == 100, "water left " + spire.waterTank().getFluidAmount());
            helper.assertTrue(spire.slurryTank().getFluidAmount() == 100, "slurry left " + spire.slurryTank().getFluidAmount());
            helper.assertTrue(spire.oxygenTank().getFluidAmount() == 100, "oxygen left " + spire.oxygenTank().getFluidAmount());
            helper.succeed();
        });
    }

    /**
     * Just before a pulse is paid, an addon may refuse it or change its cost ({@code SpirePulseCostEvent}): refused, nothing is taken, no
     * pulse leaves and the tower can start again; made free, the pulse leaves and the stock is untouched. The test listener acts only on
     * this test's Spire.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonCanRefuseOrChangeAPulsesCost(GameTestHelper helper) {
        inTower(helper, 276, (earth, spire, pos) -> {
            TestEventListeners.SPIRE_COSTS.clear();
            TestEventListeners.SPIRE_COST_AT = spire.getBlockPos();
            try {
                load(spire);
                int ticks = Config.SPIRE_CHARGE_TICKS.get();
                TestEventListeners.SPIRE_COST_MODE = "refuse";
                spire.setSpeed(64f);
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start");
                for (int i = 0; i <= ticks && spire.charging(); i++) {
                    turn(spire, 128f, 1);
                }
                helper.assertTrue(!spire.charging() && !spire.running(), "a refused pulse: charging " + spire.charging() + ", running " + spire.running());
                helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 2 && spire.waterTank().getFluidAmount() == Config.SPIRE_WATER.get() + 100
                        && spire.slurryTank().getFluidAmount() == Config.SPIRE_SLURRY.get() + 100 && spire.oxygenTank().getFluidAmount() == Config.SPIRE_OXYGEN.get() + 100,
                        "a refused pulse took its cost");
                helper.assertTrue(TestEventListeners.SPIRE_COSTS.size() == 1 && TestEventListeners.SPIRE_COSTS.get(0).getCatalysts() == Config.SPIRE_CATALYSTS.get()
                        && TestEventListeners.SPIRE_COSTS.get(0).getWater() == Config.SPIRE_WATER.get()
                        && TestEventListeners.SPIRE_COSTS.get(0).getOxygen() == Config.SPIRE_OXYGEN.get(), "asked of the cost: " + TestEventListeners.SPIRE_COSTS.size());
                TestEventListeners.SPIRE_COST_MODE = "free";
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start again after a refusal");
                for (int i = 0; i <= ticks && spire.charging(); i++) {
                    turn(spire, 128f, 1);
                }
                helper.assertTrue(!spire.charging() && spire.running(), "the free pulse did not leave");
                helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 2 && spire.waterTank().getFluidAmount() == Config.SPIRE_WATER.get() + 100
                        && spire.slurryTank().getFluidAmount() == Config.SPIRE_SLURRY.get() + 100 && spire.oxygenTank().getFluidAmount() == Config.SPIRE_OXYGEN.get() + 100,
                        "a free pulse took something");
                helper.assertTrue(TestEventListeners.SPIRE_COSTS.size() == 2, "asked twice: " + TestEventListeners.SPIRE_COSTS.size());
                helper.succeed();
            } finally {
                TestEventListeners.SPIRE_COST_AT = null;
                TestEventListeners.SPIRE_COST_MODE = "";
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFallenTowerEndsTheChargeAndKeepsTheCost(GameTestHelper helper) {
        inTower(helper, 84, (earth, spire, pos) -> {
            load(spire);
            spire.setSpeed(64f);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "did not start");
            turn(spire, 64f, 5);
            SpireAssembly.disassemble(spire);
            turn(spire, 64f, 1);
            helper.assertFalse(spire.charging(), "still charging with no tower");
            helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 2, "the catalyst was spent");
            helper.succeed();
        });
    }

    /** Pipes and funnels only ever feed it, and only what its tags allow. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void automationOnlyPutsThingsIn(GameTestHelper helper) {
        inTower(helper, 116, (earth, spire, pos) -> {
            IItemHandler items = earth.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            IFluidHandler fluids = earth.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            helper.assertTrue(items != null && fluids != null, "no capabilities on the Spire");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "took dirt");
            helper.assertTrue(items.insertItem(0, new ItemStack(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get()), false).isEmpty(), "refused a catalyst");
            helper.assertTrue(items.extractItem(0, 1, false).isEmpty(), "gave a catalyst back");
            helper.assertTrue(fluids.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "took lava");
            helper.assertTrue(fluids.fill(new FluidStack(ModFluids.PURIFIED_WATER.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "refused water");
            helper.assertTrue(fluids.fill(new FluidStack(ModFluids.BIO_NUTRIENT_SLURRY.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "refused slurry");
            helper.assertTrue(fluids.fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "refused oxygen");
            helper.assertTrue(fluids.fill(new FluidStack(ModFluids.HYDROGEN_GAS.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "took hydrogen");
            helper.assertTrue(spire.waterTank().getFluidAmount() == 1000 && spire.slurryTank().getFluidAmount() == 1000 && spire.oxygenTank().getFluidAmount() == 1000,
                    "the fluids went to the wrong tanks");
            helper.assertTrue(fluids.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "gave fluid back");
            helper.succeed();
        });
    }

    /** The GameTest datapack adds the amethyst shard and vanilla water to the tags: no code names them. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTagsDecideWhatItTakes(GameTestHelper helper) {
        inTower(helper, 148, (earth, spire, pos) -> {
            helper.assertTrue(spire.items().insertItem(0, new ItemStack(Items.AMETHYST_SHARD), false).isEmpty(), "a tagged item was refused");
            helper.assertTrue(spire.fluids().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "a tagged fluid was refused");
            helper.assertTrue(spire.slurryTank().getFluid().is(Fluids.WATER), "the tag names the slurry tank: " + spire.slurryTank().getFluid());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerLoadsItByHand(GameTestHelper helper) {
        inTower(helper, 180, (earth, spire, pos) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5);
            try {
                player.teleportTo(earth, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5, 0f, 0f);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get(), 3));
                earth.getBlockState(pos).useItemOn(player.getMainHandItem(), earth, player, InteractionHand.MAIN_HAND, hit);
                helper.assertTrue(spire.catalyst().getStackInSlot(0).getCount() == 3 && player.getMainHandItem().isEmpty(), "the catalysts did not go in");

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModFluids.PURIFIED_WATER.bucket().get()));
                earth.getBlockState(pos).useItemOn(player.getMainHandItem(), earth, player, InteractionHand.MAIN_HAND, hit);
                helper.assertTrue(spire.waterTank().getFluidAmount() == 1000, "the bucket did not empty: " + spire.waterTank().getFluidAmount());
                helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "no empty bucket back: " + player.getMainHandItem());

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModFluids.OXYGEN_GAS.bucket().get()));
                earth.getBlockState(pos).useItemOn(player.getMainHandItem(), earth, player, InteractionHand.MAIN_HAND, hit);
                helper.assertTrue(spire.oxygenTank().getFluidAmount() == 1000, "the oxygen bucket did not empty: " + spire.oxygenTank().getFluidAmount());
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theStockAndTheChargeSurviveAReload(GameTestHelper helper) {
        inTower(helper, 212, (earth, spire, pos) -> {
            load(spire);
            spire.setSpeed(64f);
            spire.tryStart();
            turn(spire, 64f, 10);
            CompoundTag tag = spire.saveWithFullMetadata(earth.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(pos, earth.getBlockState(pos), tag, earth.registryAccess());
            helper.assertTrue(loaded instanceof SpireBlockEntity back && back.charging() && back.chargeProgress() == spire.chargeProgress()
                    && back.catalyst().getStackInSlot(0).getCount() == 2 && back.waterTank().getFluidAmount() == spire.waterTank().getFluidAmount()
                    && back.slurryTank().getFluidAmount() == spire.slurryTank().getFluidAmount()
                    && back.oxygenTank().getFluidAmount() == spire.oxygenTank().getFluidAmount() && back.oxygenTank().getFluidAmount() > 0,
                    "the Spire did not come back whole");
            helper.assertTrue(BlockStressValues.getImpact(ModBlocks.TERRAFORMING_SPIRE.get()) == Config.SPIRE_STRESS.get(), "stress impact");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void breakingTheSpireDropsItsCatalysts(GameTestHelper helper) {
        inTower(helper, 244, (earth, spire, pos) -> {
            load(spire);
            earth.destroyBlock(pos, false);
            int found = earth.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                    .filter(item -> item.getItem().is(ModMaterials.ATMOSPHERIC_CATALYST_CORE.get())).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(found == 2, "catalysts dropped: " + found);
            earth.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    /**
     * One tower at work per sector (the review's bug: two towers both paid for one sector). Two towers stand in sector 14, away from the
     * others' row. While one charges the other is refused; a tower that is already charging when the other pulses (its chunk was
     * unloaded when this one started) holds its full charge and pays nothing until that pulse is gone.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneTowerAtWorkPerSector(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos firstPos = new BlockPos(20, 200, 420);
        BlockPos secondPos = new BlockPos(52, 200, 420);
        SpireGameTests.forceChunks(earth, firstPos, 8, true);
        SpireGameTests.forceChunks(earth, secondPos, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, firstPos, () -> {
            try {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                SpireBlockEntity first = SpireTowerGameTests.build(helper, earth, firstPos);
                SpireBlockEntity second = SpireTowerGameTests.build(helper, earth, secondPos);
                helper.assertTrue(first.sector() == second.sector() && first.sector() != com.voidreclaimer.earth.Sectors.NONE, "the towers are not in one sector");
                load(first);
                load(second);
                first.setSpeed(64f);
                second.setSpeed(64f);
                helper.assertTrue(first.tryStart() == SpireBlockEntity.Start.STARTED, "the first tower did not start");
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.SECTOR_BUSY, "a second tower started while the first charged");
                helper.assertFalse(second.charging(), "the refused tower is charging");

                // Taking the first tower down ends its charge, so the second may start; then the first, standing again, pulses over the
                // sector, as a tower whose chunk was unloaded when the second started would once it loads.
                SpireAssembly.disassemble(first);
                turn(first, 64f, 1);
                helper.assertFalse(first.charging(), "the fallen tower still charges");
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.STARTED, "the second tower did not start once the first fell");
                helper.assertTrue(SpireAssembly.assemble(first) == SpireAssembly.Result.ASSEMBLED, "the first tower did not stand again");
                first.start(1, 1_000, first.sector());
                Spires.note(first);
                // Without the saved claim, so the wait below is the list's doing.
                Spires.release(earth, firstPos);
                int ticks = Config.SPIRE_CHARGE_TICKS.get();
                for (int i = 0; i < ticks * 2; i++) {
                    turn(second, 128f, 1);
                }
                helper.assertTrue(second.charging() && second.waiting() && !second.running(), "the second tower did not wait: charging "
                        + second.charging() + ", running " + second.running());
                assertSays(helper, second, "waiting", 1f);
                helper.assertTrue(second.catalyst().getStackInSlot(0).getCount() == 2 && second.waterTank().getFluidAmount() == Config.SPIRE_WATER.get() + 100,
                        "the waiting tower paid");

                // The pulse is gone: the held charge pays and leaves at once.
                SpireTowerGameTests.clear(earth, firstPos);
                turn(second, 128f, 1);
                helper.assertTrue(!second.charging() && second.running(), "the held charge did not fire once the sector was free");
                helper.assertTrue(second.catalyst().getStackInSlot(0).getCount() == 2 - Config.SPIRE_CATALYSTS.get(), "catalysts left " + second.catalyst().getStackInSlot(0));
                helper.succeed();
            } finally {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                SpireGameTests.forceChunks(earth, firstPos, 8, false);
                SpireGameTests.forceChunks(earth, secondPos, 8, false);
            }
        }));
    }

    /**
     * A pulse carries on when its tower's frame falls, so that tower still holds its sector: a second tower there is refused until the
     * pulse is gone (the reviewer's finding on the one-tower rule: the fallen tower left the list, and the second one paid as well).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPulsingTowerWhoseFrameFellStillHoldsItsSector(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos firstPos = new BlockPos(20, 200, 460);
        BlockPos secondPos = new BlockPos(52, 200, 460);
        SpireGameTests.forceChunks(earth, firstPos, 8, true);
        SpireGameTests.forceChunks(earth, secondPos, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, firstPos, () -> {
            try {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                SpireBlockEntity first = SpireTowerGameTests.build(helper, earth, firstPos);
                SpireBlockEntity second = SpireTowerGameTests.build(helper, earth, secondPos);
                load(second);
                second.setSpeed(64f);
                first.start(1, 1_000, first.sector());
                Spires.note(first);
                SpireAssembly.disassemble(first);
                // The tower's own tick writes its row; written here, so the wave never takes a step toward the ground.
                Spires.note(first);
                helper.assertTrue(first.running() && !first.assembled(), "the pulse did not carry on without its frame");
                // The saved claim would refuse the second tower by itself: taken away, so this is the list's doing.
                Spires.release(earth, firstPos);
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.SECTOR_BUSY, "a second tower started under a pulse whose frame fell");
                // A debug pulse that names no sector restores nothing, and holds nothing.
                first.start(1, 1_000);
                Spires.note(first);
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.STARTED, "a pulse with no sector held the sector");
                helper.succeed();
            } finally {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                SpireGameTests.forceChunks(earth, firstPos, 8, false);
                SpireGameTests.forceChunks(earth, secondPos, 8, false);
            }
        }));
    }

    /**
     * A pulse holds its sector by a claim saved with the level, so a tower pulsing in an unloaded chunk still refuses a second one (the
     * gap the one-tower rule left: only towers in loaded chunks were seen). A claim on a loaded spot with no pulsing Spire is stale and
     * is dropped; a pulse that names no sector, and a Spire that is broken, hold nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPulseHoldsItsSectorByASavedClaim(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos firstPos = new BlockPos(20, 200, 380);
        BlockPos secondPos = new BlockPos(52, 200, 380);
        // The far corner of sector 14, where no test stands a tower: its chunk is not loaded.
        BlockPos far = new BlockPos(255, 200, 511);
        SpireGameTests.forceChunks(earth, firstPos, 8, true);
        SpireGameTests.forceChunks(earth, secondPos, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, firstPos, () -> {
            try {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                SpireBlockEntity first = SpireTowerGameTests.build(helper, earth, firstPos);
                SpireBlockEntity second = SpireTowerGameTests.build(helper, earth, secondPos);
                int sector = second.sector();
                helper.assertTrue(com.voidreclaimer.earth.Sectors.at(far.getX(), far.getZ()) == sector, "the far spot is in another sector");
                helper.assertTrue(earth.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "the far spot's chunk is loaded, so this proves nothing");
                earth.setData(com.voidreclaimer.registry.ModAttachments.SPIRE_CLAIMS, Spires.claims(earth).without(sector));
                load(second);
                second.setSpeed(64f);

                Spires.claim(earth, sector, far);
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.SECTOR_BUSY, "a tower started under a pulse claimed from an unloaded chunk");
                helper.assertTrue(Spires.claims(earth).holder(sector).filter(far::equals).isPresent(), "a claim in an unloaded chunk was dropped");
                Spires.release(earth, far);

                // A claim that its loaded chunk does not bear out holds nothing, and goes.
                Spires.claim(earth, sector, firstPos.below(40));
                helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.STARTED, "a stale claim held the sector");
                helper.assertTrue(Spires.claims(earth).holder(sector).isEmpty(), "the stale claim stayed: " + Spires.claims(earth));

                first.start(1, 1_000, sector);
                helper.assertTrue(Spires.claims(earth).holder(sector).filter(firstPos::equals).isPresent(), "the pulse did not claim its sector: " + Spires.claims(earth));
                // The second tower's own pulse, were one forced, takes nothing from the first.
                Spires.claim(earth, sector, secondPos);
                helper.assertTrue(Spires.claims(earth).holder(sector).filter(firstPos::equals).isPresent(), "a second claim took the sector");
                first.start(1, 1_000);
                helper.assertTrue(Spires.claims(earth).holder(sector).isEmpty(), "a pulse with no sector kept the claim");
                // A chunk loading puts the claim right by what the Spire says (onLoad, called here as the level does): a pulse saved before
                // claims takes its sector, and a Spire that is not pulsing over a sector lets go of one it held.
                first.start(1, 1_000, sector);
                Spires.release(earth, firstPos);
                first.onLoad();
                helper.assertTrue(Spires.claims(earth).holder(sector).filter(firstPos::equals).isPresent(), "a loaded pulse did not take its sector: " + Spires.claims(earth));
                first.start(1, 1_000);
                Spires.claim(earth, sector, firstPos);
                first.onLoad();
                helper.assertTrue(Spires.claims(earth).holder(sector).isEmpty(), "a loaded Spire that is not pulsing over a sector kept a claim");
                first.start(1, 1_000, sector);
                SpireTowerGameTests.clear(earth, firstPos);
                helper.assertTrue(Spires.claims(earth).holder(sector).isEmpty(), "a broken Spire still holds its sector: " + Spires.claims(earth));
                helper.succeed();
            } finally {
                SpireTowerGameTests.clear(earth, firstPos);
                SpireTowerGameTests.clear(earth, secondPos);
                earth.setData(com.voidreclaimer.registry.ModAttachments.SPIRE_CLAIMS, Spires.claims(earth).without(com.voidreclaimer.earth.Sectors.at(far.getX(), far.getZ())));
                SpireGameTests.forceChunks(earth, firstPos, 8, false);
                SpireGameTests.forceChunks(earth, secondPos, 8, false);
            }
        }));
    }

    private static final BlockPos HELD_TOWER = new BlockPos(20, 200, 300);
    private static final BlockPos LATER_TOWER = new BlockPos(200, 200, 480);

    /** A tower pays, its pulse leaves, and the server stops with the tower's chunk unloaded: the claim and the pulse are both on disk. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPulseHoldsItsSectorOverARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        SpireGameTests.forceChunks(earth, HELD_TOWER, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, HELD_TOWER, () -> {
            SpireTowerGameTests.clear(earth, HELD_TOWER);
            SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, HELD_TOWER);
            load(spire);
            int ticks = Config.SPIRE_CHARGE_TICKS.get();
            spire.setSpeed(128f);
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.STARTED, "the tower did not start");
            for (int i = 0; i < ticks && !spire.running(); i++) {
                turn(spire, 128f, 1);
            }
            helper.assertTrue(spire.running(), "the tower did not pay and pulse");
            helper.assertTrue(Spires.claims(earth).holder(spire.sector()).filter(HELD_TOWER::equals).isPresent(), "the pulse did not claim its sector");
            // A restart test keeps its forced chunks: let this one go, so the tower is in an unloaded chunk when the server comes back.
            SpireGameTests.forceChunks(earth, HELD_TOWER, 8, false);
            helper.succeed();
        }));
    }

    /** The sector is still held with the pulsing tower's chunk unloaded, still held once it loads, and free when that Spire is broken. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPulseHoldsItsSectorOverARestartAfterRestart(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        int sector = com.voidreclaimer.earth.Sectors.at(HELD_TOWER.getX(), HELD_TOWER.getZ());
        helper.assertTrue(Spires.claims(earth).holder(sector).filter(HELD_TOWER::equals).isPresent(), "the claim did not come back: " + Spires.claims(earth));
        SpireGameTests.forceChunks(earth, LATER_TOWER, 8, true);
        helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, LATER_TOWER, () -> {
            SpireTowerGameTests.clear(earth, LATER_TOWER);
            SpireBlockEntity second = SpireTowerGameTests.build(helper, earth, LATER_TOWER);
            helper.assertTrue(second.sector() == sector, "the towers are not in one sector");
            load(second);
            second.setSpeed(64f);
            helper.assertTrue(earth.getChunkSource().getChunkNow(HELD_TOWER.getX() >> 4, HELD_TOWER.getZ() >> 4) == null, "the pulsing tower's chunk is loaded, so this proves nothing");
            helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.SECTOR_BUSY, "a second tower started while the first pulses in an unloaded chunk");
            SpireGameTests.forceChunks(earth, HELD_TOWER, 8, true);
            helper.runAfterDelay(5, () -> TestAreas.whenEntitiesTick(helper, earth, HELD_TOWER, () -> {
                try {
                    helper.assertTrue(earth.getBlockEntity(HELD_TOWER) instanceof SpireBlockEntity first && first.running(), "the pulse did not come back");
                    second.setSpeed(64f);
                    helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.SECTOR_BUSY, "a second tower started beside the loaded, pulsing first");
                    SpireTowerGameTests.clear(earth, HELD_TOWER);
                    second.setSpeed(64f);
                    helper.assertTrue(second.tryStart() == SpireBlockEntity.Start.STARTED, "the sector stayed held after the pulsing Spire was broken");
                    helper.succeed();
                } finally {
                    SpireTowerGameTests.clear(earth, HELD_TOWER);
                    SpireTowerGameTests.clear(earth, LATER_TOWER);
                    SpireGameTests.forceChunks(earth, HELD_TOWER, 8, false);
                    SpireGameTests.forceChunks(earth, LATER_TOWER, 8, false);
                }
            }));
        }));
    }
}
