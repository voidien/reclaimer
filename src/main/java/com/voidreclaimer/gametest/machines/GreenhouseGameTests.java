package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.DysonTiers;
import com.voidreclaimer.dyson.MirroredLight;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SkyEra;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireCostGameTests;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.machine.GreenhouseBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Greenhouse (oxygen, PR 2): water and sunlight on its top make oxygen, a real pump takes it, shade stops it, and Earth's sky era dims it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GreenhouseGameTests {
    private GreenhouseGameTests() {}

    private static final BlockPos AREA = new BlockPos(333_008, 80, 8);
    private static final BlockPos ON_EARTH = new BlockPos(32, 220, 9_800);
    private static final BlockPos LIT_ON_EARTH = new BlockPos(64, 220, 9_800);
    private static final String BATCH = "greenhouse";
    private static final String EARTH_BATCH = "greenhouse_earth";

    @AfterBatch(batch = BATCH)
    public static void switchItBackOn(ServerLevel level) {
        Config.TOGGLES.get("greenhouse").set(true);
    }

    private static GreenhouseBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.GREENHOUSE.get().defaultBlockState(), 3);
        return (GreenhouseBlockEntity) level.getBlockEntity(pos);
    }

    private static FluidStack water(int amount) {
        return new FluidStack(Fluids.WATER, amount);
    }

    private static String lines(GreenhouseBlockEntity greenhouse) {
        return greenhouse.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
    }

    /**
     * In deep space's sun it makes its full rate from water, takes plain and Purified Water but not lava, keeps its tanks through a save,
     * makes nothing switched off, and a real Create pump draws its oxygen into a tank.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aGreenhouseInTheSunTurnsWaterIntoOxygenForAPump(GameTestHelper helper) {
        BlockPos pos = AREA;
        BlockPos pipe = pos.east();
        BlockPos pump = pipe.east();
        BlockPos tank = pump.east();
        BlockPos cog = pump.below();
        BlockPos motor = cog.east();
        TestAreas.inLoadedArea(helper, pos.east(2), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GreenhouseBlockEntity greenhouse = place(level, pos);
            IFluidHandler pipes = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.EAST);
            helper.assertTrue(pipes != null, "a greenhouse offers pipes no handler");
            helper.assertTrue(pipes.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.SIMULATE) == 0, "it took lava");
            helper.assertTrue(pipes.fill(new FluidStack(ModFluids.PURIFIED_WATER.source().get(), 1000), IFluidHandler.FluidAction.SIMULATE) == 1000,
                    "it would not take Purified Water");
            helper.assertTrue(pipes.fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), 1000), IFluidHandler.FluidAction.SIMULATE) == 0,
                    "it took oxygen in");
            helper.assertTrue(pipes.fill(water(2000), IFluidHandler.FluidAction.EXECUTE) == 2000, "it would not take water");
            Runnable clear = () -> {
                for (BlockPos at : List.of(pipe, pump, tank, cog, motor, pos)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(greenhouse.made() > 0, "it made no oxygen in deep space's sun (sun " + greenhouse.sun() + ")"))
                    .thenExecute(() -> {
                        int rate = Config.GREENHOUSE_OXYGEN.get();
                        helper.assertTrue(greenhouse.sun() == 1f && greenhouse.made() == rate,
                                "in full sun it made " + greenhouse.made() + " mB at a share of " + greenhouse.sun() + ", wanted " + rate);
                        int water = greenhouse.waterTank().getFluidAmount();
                        int oxygen = greenhouse.oxygenTank().getFluidAmount();
                        helper.assertTrue(water < 2000 && water >= 2000 - 2 * Config.GREENHOUSE_WATER.get() && oxygen > 0,
                                "after a second or two it holds " + water + " mB of water and " + oxygen + " mB of oxygen");

                        var saved = greenhouse.saveWithoutMetadata(level.registryAccess());
                        GreenhouseBlockEntity loaded = new GreenhouseBlockEntity(pos, level.getBlockState(pos));
                        loaded.loadWithComponents(saved, level.registryAccess());
                        helper.assertTrue(loaded.waterTank().getFluidAmount() == water && loaded.oxygenTank().getFluidAmount() == oxygen,
                                "a save kept " + loaded.waterTank().getFluidAmount() + " and " + loaded.oxygenTank().getFluidAmount());

                        // A client reads each later update through onDataPacket, not handleUpdateTag (2026-11-21).
                        GreenhouseBlockEntity client = new GreenhouseBlockEntity(pos, level.getBlockState(pos));
                        client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(greenhouse), level.registryAccess());
                        helper.assertTrue(client.sun() == 1f && client.made() == rate,
                                "a client's update shows a share of " + client.sun() + " and " + client.made() + " mB made, wanted 1 and " + rate);

                        var toggle = Config.TOGGLES.get("greenhouse");
                        toggle.set(false);
                        greenhouse.work(level);
                        int off = greenhouse.made();
                        String offLines = lines(greenhouse);
                        toggle.set(true);
                        helper.assertTrue(offLines.contains("Switched off in the settings") && !offLines.contains("Sunlight"), "switched off its goggles say " + offLines);
                        helper.assertTrue(off == 0, "switched off it made " + off + " mB");
                        helper.assertTrue(greenhouse.waterTank().getFluidAmount() == water, "switched off it used water");

                        // A full oxygen tank stops it: its goggles say so instead of "0 mB of oxygen a second".
                        FluidStack held = greenhouse.oxygenTank().getFluid().copy();
                        greenhouse.work(level);
                        String working = lines(greenhouse);
                        helper.assertTrue(working.contains(rate + " mB of oxygen a second") && !working.contains("Stopped"), "at work its goggles say " + working);
                        greenhouse.oxygenTank().setFluid(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), greenhouse.capacity()));
                        greenhouse.work(level);
                        String full = lines(greenhouse);
                        helper.assertTrue(greenhouse.made() == 0 && full.contains("Stopped: its oxygen is full, pipe some out") && !full.contains("a second"),
                                "full of oxygen its goggles say " + full);
                        greenhouse.oxygenTank().setFluid(held);

                        level.setBlock(pipe, com.simibubi.create.AllBlocks.FLUID_PIPE.getDefaultState(), 3);
                        level.setBlock(tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState(), 3);
                        level.setBlock(pump, com.simibubi.create.AllBlocks.MECHANICAL_PUMP.getDefaultState()
                                .setValue(com.simibubi.create.content.fluids.pump.PumpBlock.FACING, Direction.EAST), 3);
                        level.setBlock(cog, com.simibubi.create.AllBlocks.COGWHEEL.getDefaultState()
                                .setValue(com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock.AXIS, Direction.Axis.X), 3);
                        level.setBlock(motor, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                                .setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, Direction.WEST), 3);
                    })
                    .thenWaitUntil(() -> {
                        IFluidHandler into = level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null);
                        FluidStack got = into == null ? FluidStack.EMPTY : into.getFluidInTank(0);
                        helper.assertTrue(got.is(ModFluids.OXYGEN_GAS.source().get()) && got.getAmount() > 0, "the pump drew " + got.getAmount()
                                + " mB of " + got.getHoverName().getString() + " into its tank; it turns at "
                                + (level.getBlockEntity(pump) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic ? kinetic.getSpeed() : -1f)
                                + " RPM");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(greenhouse.waterTank().getFluidAmount() > 0, "the pump took its water too");
                        clear.run();
                    })
                    .thenSucceed();
        });
    }

    /** A block on its top shades it: with water in, it makes nothing and uses none. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGreenhouseWithItsTopCoveredMakesNothing(GameTestHelper helper) {
        BlockPos pos = AREA.east(400);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GreenhouseBlockEntity greenhouse = place(level, pos);
            greenhouse.fluids().fill(water(1000), IFluidHandler.FluidAction.EXECUTE);
            level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), 3);
            Runnable clear = () -> {
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            SpireGameTests.until(helper, 200, () -> greenhouse.sun() == 0f && greenhouse.made() == 0 && greenhouse.waterTank().getFluidAmount() > 0, () -> {
                int water = greenhouse.waterTank().getFluidAmount();
                int oxygen = greenhouse.oxygenTank().getFluidAmount();
                helper.runAfterDelay(45, () -> {
                    int nowWater = greenhouse.waterTank().getFluidAmount();
                    int nowOxygen = greenhouse.oxygenTank().getFluidAmount();
                    float sun = greenhouse.sun();
                    clear.run();
                    helper.assertTrue(sun == 0f, "a covered top still sees a share of " + sun);
                    helper.assertTrue(nowWater == water && nowOxygen == oxygen,
                            "covered, water went " + water + " to " + nowWater + " and oxygen " + oxygen + " to " + nowOxygen);
                    helper.succeed();
                });
            }, () -> {
                clear.run();
                helper.fail("a covered greenhouse still works: share " + greenhouse.sun() + ", made " + greenhouse.made());
            });
        });
    }

    /** On Ruined Earth, in the same open sky, it makes a quarter while the planet is ruined and all of it once it is restored. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = EARTH_BATCH)
    public static void aGreenhouseOnRuinedEarthWorksByTheSkyEra(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "ruined_earth is not loaded");
        SkyEra before = SkyEra.of(earth);
        SpireGameTests.forceChunks(earth, ON_EARTH, 3, true);
        Runnable done = () -> {
            earth.setBlock(ON_EARTH, Blocks.AIR.defaultBlockState(), 3);
            earth.setData(ModAttachments.EARTH_SKY_ERA, before);
            SpireGameTests.forceChunks(earth, ON_EARTH, 3, false);
        };
        helper.runAfterDelay(5, () -> {
            earth.setData(ModAttachments.EARTH_SKY_ERA, SkyEra.RUINED);
            GreenhouseBlockEntity greenhouse = place(earth, ON_EARTH);
            greenhouse.fluids().fill(water(4000), IFluidHandler.FluidAction.EXECUTE);
            int rate = Config.GREENHOUSE_OXYGEN.get();
            int ruined = Math.round((float) (Config.GREENHOUSE_EARTH_RUINED.get() * rate));
            SpireGameTests.until(helper, 200, () -> greenhouse.made() > 0, () -> {
                float ruinedSun = greenhouse.sun();
                int ruinedMade = greenhouse.made();
                earth.setData(ModAttachments.EARTH_SKY_ERA, SkyEra.RESTORED);
                greenhouse.work(earth);
                float restoredSun = greenhouse.sun();
                int restoredMade = greenhouse.made();
                done.run();
                helper.assertTrue(Math.abs(ruinedSun - Config.GREENHOUSE_EARTH_RUINED.get()) < 1e-3 && ruinedMade == ruined,
                        "under the ruined sky it worked at " + ruinedSun + " and made " + ruinedMade + " mB, wanted " + ruined);
                helper.assertTrue(restoredSun == 1f && restoredMade == rate,
                        "under the restored sky it worked at " + restoredSun + " and made " + restoredMade + " mB, wanted " + rate);
                helper.succeed();
            }, () -> {
                done.run();
                helper.fail("on Earth under an open sky it made nothing: share " + greenhouse.sun());
            });
        });
    }

    /**
     * Mirrored light (row n1206f-swarm-earth-speed): under Earth's restored sky, with 500 light satellites in the swarm, a Greenhouse
     * makes half as much oxygen again from half as much water again in a second.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = SpireCostGameTests.LIGHT_BATCH)
    public static void aFullSwarmsMirroredLightSpeedsAGreenhouseOnEarth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "ruined_earth is not loaded");
        SkyEra before = SkyEra.of(earth);
        DysonSphereData saved = DysonSphereData.of(earth.getServer());
        SpireGameTests.forceChunks(earth, LIT_ON_EARTH, 3, true);
        Runnable done = () -> {
            Dyson.set(earth.getServer(), saved);
            earth.setBlock(LIT_ON_EARTH, Blocks.AIR.defaultBlockState(), 3);
            earth.setData(ModAttachments.EARTH_SKY_ERA, before);
            SpireGameTests.forceChunks(earth, LIT_ON_EARTH, 3, false);
        };
        helper.runAfterDelay(5, () -> {
            earth.setData(ModAttachments.EARTH_SKY_ERA, SkyEra.RESTORED);
            Dyson.set(earth.getServer(), saved.withMappingShare(0).withSatellites(0));
            GreenhouseBlockEntity greenhouse = place(earth, LIT_ON_EARTH);
            greenhouse.fluids().fill(water(4000), IFluidHandler.FluidAction.EXECUTE);
            SpireGameTests.until(helper, 200, () -> greenhouse.made() > 0, () -> {
                int dark = greenhouse.made();
                Dyson.set(earth.getServer(), saved.withMappingShare(0).withSatellites(DysonTiers.SWARM_FULL));
                int waterBefore = greenhouse.waterTank().getFluidAmount();
                greenhouse.work(earth);
                int lit = greenhouse.made();
                int drunk = waterBefore - greenhouse.waterTank().getFluidAmount();
                float sun = greenhouse.sun();
                double told = new com.voidreclaimer.compat.cc.GreenhousePeripheral().getMirroredLight(greenhouse);
                done.run();
                double factor = MirroredLight.factor(DysonTiers.SWARM_FULL, Config.DYSON_EARTH_LIGHT_BONUS.get());
                int wantOxygen = (int) Math.round(Config.GREENHOUSE_OXYGEN.get() * factor);
                int wantWater = (int) Math.round(Config.GREENHOUSE_WATER.get() * factor);
                helper.assertTrue(sun == 1f && dark == Config.GREENHOUSE_OXYGEN.get(), "with no swarm it worked at " + sun + " and made " + dark + " mB");
                helper.assertTrue(Math.abs(told - factor) < 1e-9, "getMirroredLight said " + told + ", wanted " + factor);
                helper.assertTrue(factor > 1.4 && lit == wantOxygen && drunk == wantWater,
                        "a full swarm made " + lit + " mB from " + drunk + " mB of water, wanted " + wantOxygen + " from " + wantWater);
                helper.succeed();
            }, () -> {
                done.run();
                helper.fail("on Earth under an open sky it made nothing: share " + greenhouse.sun());
            });
        });
    }
}
