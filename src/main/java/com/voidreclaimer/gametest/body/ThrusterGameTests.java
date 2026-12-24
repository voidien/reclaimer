package com.voidreclaimer.gametest.body;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.ship.ThrusterFuel;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.ClimateShieldGameTests;
import com.voidreclaimer.hull.LightPower;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlockEntity;
import com.voidreclaimer.ship.RcsThrusterBlockEntity;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The thrusters as blocks: its tank, fuel burn and force. That it really moves a ship is in {@link AeronauticsGameTests}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThrusterGameTests {
    private static final float FULL_SPIN_RPM = 64f;

    private ThrusterGameTests() {}

    /** The gyroscope spends energy only while a Helm asks, and turns no harder than it can pay for. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGyroscopeTurnsOnlyWhenAskedAndForEnergy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(182_400, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            var gyroscope = (com.voidreclaimer.ship.GyroscopeBlockEntity) level.getBlockEntity(pos);
            helper.assertTrue(gyroscope.maxTurn(0.0) == 0.0, "it can turn with no energy");
            int perTick = Config.GYRO_FE_PER_TICK.get();
            gyroscope.energy().receiveEnergy(perTick * 2, false);
            double rate = gyroscope.maxTurn(0.0);
            helper.assertTrue(rate > 0.0, "it can't turn with energy");
            helper.assertTrue(gyroscope.maxTurn(Config.GYRO_TURN_MASS.get()) < rate * 0.51, "a heavy ship turns as fast as a light one");
            com.voidreclaimer.ship.GyroscopeBlockEntity.serverTick(level, pos, gyroscope.getBlockState(), gyroscope);
            helper.assertTrue(gyroscope.turnNow() == 0.0 && gyroscope.storedEnergy() == perTick * 2, "it ran with nobody asking");
            gyroscope.command(new org.joml.Vector3d(0.0, 1.0, 0.0), rate, new org.joml.Vector3d(), gyroscope.storedEnergy());
            helper.assertTrue(Math.abs(gyroscope.turnNow() - Math.toDegrees(rate)) < 1e-6 && gyroscope.storedEnergy() == perTick, "turn " + gyroscope.turnNow() + ", energy " + gyroscope.storedEnergy());
            // Its goggles, and the turn a client is sent, which only the server knows.
            helper.assertTrue(ClimateShieldGameTests.goggles(gyroscope::addMachineLines).contains("Turning the vessel"), "a turning Gyroscope's goggles: " + ClimateShieldGameTests.goggles(gyroscope::addMachineLines));
            helper.assertTrue(gyroscope.getUpdateTag(level.registryAccess()).getDouble("turn") == gyroscope.turnNow(), "the client is not sent the turn: " + gyroscope.getUpdateTag(level.registryAccess()));
            gyroscope.command(new org.joml.Vector3d(0.0, 0.005, 0.0), rate, new org.joml.Vector3d(), gyroscope.storedEnergy());
            helper.assertTrue(gyroscope.turnNow() == 0.0 && gyroscope.storedEnergy() == perTick, "a ship at rest bled a tiny throttle: " + gyroscope.storedEnergy());
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * Stopping costs the same however many wheels share it, so the reserve goes by all the energy on the ship at one wheel's rate. A strong
     * wheel beside an empty one must not spend what it will need alone.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFullWheelBesideAnEmptyOneKeepsTheShipsReserve(GameTestHelper helper) {
        BlockPos pos = new BlockPos(182_700, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            var strong = (com.voidreclaimer.ship.GyroscopeBlockEntity) level.getBlockEntity(pos);
            int perTick = Config.GYRO_FE_PER_TICK.get();
            strong.energy().receiveEnergy(4000, false);
            double rate = strong.maxTurn(0.0);
            // Stopping this spin takes 4 s of one wheel, with a quarter to spare: more than the ship has in the first call, though this wheel alone holds it.
            var spin = new org.joml.Vector3d(0.0, rate * 4.0, 0.0);
            int needed = (int) (4.0 * 20.0 * perTick * 1.25);
            strong.command(new org.joml.Vector3d(0.0, 1.0, 0.0), rate, spin, needed - 1);
            helper.assertTrue(strong.turnNow() == 0.0, "it spun up on what the ship needs to stop: " + strong.turnNow());
            strong.command(new org.joml.Vector3d(0.0, 1.0, 0.0), rate, spin, needed);
            helper.assertTrue(strong.turnNow() > 0.0, "it held back with enough on the ship");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** Nothing else slows a ship in space: with only enough left to stop, it won't add to a spin, and it will still brake. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGyroscopeKeepsEnoughToStop(GameTestHelper helper) {
        BlockPos pos = new BlockPos(182_600, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            var gyroscope = (com.voidreclaimer.ship.GyroscopeBlockEntity) level.getBlockEntity(pos);
            gyroscope.energy().receiveEnergy(Config.GYRO_FE_PER_TICK.get() * 10, false);
            double rate = gyroscope.maxTurn(0.0);
            int low = gyroscope.storedEnergy();
            var spin = new org.joml.Vector3d(0.0, rate * 4.0, 0.0);
            gyroscope.command(new org.joml.Vector3d(0.0, 1.0, 0.0), rate, spin, low);
            helper.assertTrue(gyroscope.turnNow() == 0.0, "it spun up on the energy it needs to stop: " + gyroscope.turnNow());
            // A key across the spin spends the brake's energy just as well.
            gyroscope.command(new org.joml.Vector3d(1.0, 0.0, 0.0), rate, spin, low);
            helper.assertTrue(gyroscope.turnNow() == 0.0, "a turn across the spin spent the reserve: " + gyroscope.turnNow());
            gyroscope.command(new org.joml.Vector3d(1.0, 1.0, 0.0), rate, spin, low);
            helper.assertTrue(gyroscope.turnNow() == 0.0, "two keys spent the reserve: " + gyroscope.turnNow());
            int kept = gyroscope.storedEnergy();
            helper.assertTrue(kept == low, "it spent " + (low - kept) + " FE doing nothing");
            gyroscope.command(new org.joml.Vector3d(1.0, -1.0, 0.0), rate, spin, low);
            helper.assertTrue(gyroscope.turnNow() > 0.0, "it won't brake");
            helper.assertTrue(gyroscope.storedEnergy() < kept, "braking cost nothing");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** It takes only its own fuels, and it won't fire in space however much it has. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBioEngineWontFireInSpace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(182_800, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.BIO_ENGINE.get().defaultBlockState(), 3);
            var engine = (com.voidreclaimer.ship.BioEngineBlockEntity) level.getBlockEntity(pos);
            int propellant = engine.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), 1000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(propellant == 0, "it took " + propellant + " mB of a thruster's fuel");
            int slurry = engine.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(), 1000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(slurry == 1000, "it took " + slurry + " mB of slurry");
            // Asked directly: with no shaft a test engine has no spin, and it would stay still for that reason whatever the rule said.
            helper.assertTrue(!engine.works(), "it would fire in space");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    private static void withThruster(GameTestHelper helper, BlockPos pos, Consumer<ChemicalThrusterBlockEntity> body) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState(), 3);
            ChemicalThrusterBlockEntity thruster = (ChemicalThrusterBlockEntity) level.getBlockEntity(pos);
            thruster.tick(); // Create attaches the block to the kinetic network on its first tick, which resets the speed
            try {
                body.accept(thruster);
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /** Create resets the speed of a block with no source, so it is set before every tick. */
    private static void tick(KineticBlockEntity machine, float rpm, int ticks) {
        for (int i = 0; i < ticks; i++) {
            machine.setSpeed(rpm);
            machine.tick();
        }
    }

    private static void fuel(ChemicalThrusterBlockEntity thruster, int amount) {
        thruster.tank().fill(new FluidStack(ModFluids.NEBULITE_PROPELLANT.source().get(), amount), IFluidHandler.FluidAction.EXECUTE);
    }

    private static void openThrottle(ChemicalThrusterBlockEntity thruster) {
        thruster.getLevel().setBlock(thruster.getBlockPos().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
    }

    /** Asked what it could do somewhere else, a thruster counts its shaft at full speed, not at what it turns at now; with no fuel nothing is known. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aThrusterThatIsAskedAboutElsewhereCountsAFullShaft(GameTestHelper helper) {
        withThruster(helper, new BlockPos(1_828_000, 80, 0), thruster -> {
            ServerLevel level = (ServerLevel) thruster.getLevel();
            org.joml.Vector3d there = new org.joml.Vector3d(0.0, 80.0, 0.0);
            helper.assertTrue(thruster.maxForceAt(level, there) == 0.0, "no fuel, yet a force is given: " + thruster.maxForceAt(level, there));
            fuel(thruster, 1000);
            thruster.setSpeed(64f);
            double full = thruster.maxForce();
            thruster.setSpeed(16f);
            double slow = thruster.maxForce(), elsewhere = thruster.maxForceAt(level, there);
            helper.assertTrue(slow < full * 0.5 && elsewhere == full, "at 64 RPM " + full + ", at 16 RPM " + slow + ", asked about elsewhere at 16 RPM " + elsewhere);
        });
    }

    /** Who sees a thruster is sent how hard it burns, within a few ticks of it starting and of it stopping, and nothing more while it burns on. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFiringThrustersPlumeIsSentToWhoSeesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_829_000, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            var thruster = (com.voidreclaimer.ship.IonThrusterBlockEntity) level.getBlockEntity(pos);
            var near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 3.5);
            var sent = TestPlayers.blockEntityUpdates(near, pos);
            java.util.function.Supplier<List<Integer>> plumes = () -> sent.stream().filter(tag -> tag.contains("plume")).map(tag -> tag.getInt("plume")).toList();
            List<List<Integer>> seen = new java.util.ArrayList<>();
            // From the tick before a whole second: its charge is told then, with the plume of the tick before, which is still out.
            helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(level.getGameTime() % 20 == 19, "waiting for the second")).thenExecute(() -> {
                thruster.energy().receiveEnergy(Integer.MAX_VALUE, false);
                sent.clear();
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            }).thenIdle(6).thenExecute(() -> {
                seen.add(plumes.get());
                thruster.energy().receiveEnergy(Integer.MAX_VALUE, false);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                sent.clear();
            }).thenIdle(12).thenExecute(() -> {
                seen.add(plumes.get());
                TestPlayers.remove(near);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(seen.get(0).equals(List.of(0, 5)), "a thruster at full throttle should be shown at step 5 within 6 ticks, once, after the second's word of its charge: " + seen);
                helper.assertTrue(!seen.get(1).isEmpty() && seen.get(1).getLast() == 0, "one that stopped should be shown out within 12 ticks: " + seen);
            }).thenSucceed();
        });
    }

    /** The Chemical Thruster tells clients of its plume on Create's own update, not the electric ones' path. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBurningChemicalThrustersPlumeIsSentToWhoSeesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_830_000, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState(), 3);
            var thruster = (ChemicalThrusterBlockEntity) level.getBlockEntity(pos);
            thruster.tick();
            var near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 3.5);
            var sent = TestPlayers.blockEntityUpdates(near, pos);
            var steps = helper.startSequence().thenIdle(5).thenExecute(() -> {
                fuel(thruster, 1000);
                openThrottle(thruster);
                sent.clear();
            });
            for (int i = 0; i < 8; i++) {
                steps = steps.thenExecuteAfter(1, () -> tick(thruster, FULL_SPIN_RPM, 1));
            }
            steps.thenIdle(1).thenExecute(() -> {
                List<Integer> plumes = sent.stream().filter(tag -> tag.contains("plume")).map(tag -> tag.getInt("plume")).toList();
                TestPlayers.remove(near);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(plumes.contains(5), "a Chemical Thruster at full throttle on a full shaft should be shown at step 5 within 9 ticks: " + plumes);
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void onlyFuelsGoInTheTank(GameTestHelper helper) {
        withThruster(helper, new BlockPos(561_000, 80, 0), thruster -> {
            helper.assertTrue(thruster.fluids().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "water went in");
            int filled = thruster.fluids().fill(new FluidStack(ModFluids.NEBULITE_PROPELLANT.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 1000, "Nebulite Propellant did not go in: " + filled);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFullThrottleBurnsFuelAndPushes(GameTestHelper helper) {
        withThruster(helper, new BlockPos(61_100, 80, 0), thruster -> {
            fuel(thruster, 1000);
            openThrottle(thruster);
            tick(thruster, FULL_SPIN_RPM, 100);
            helper.assertTrue(Math.abs(thruster.force() - Config.CHEMICAL_THRUST.get()) < 1e-6, "full force expected, got " + thruster.force());
            // 2 mB a tick; the kinetic network can take a tick to pick up the speed.
            int left = thruster.tank().getFluidAmount();
            helper.assertTrue(left >= 800 && left <= 802, "2 mB a tick for 100 ticks, left " + left);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void noThrottleMeansNoForceAndNoBurn(GameTestHelper helper) {
        withThruster(helper, new BlockPos(61_200, 80, 0), thruster -> {
            fuel(thruster, 1000);
            tick(thruster, FULL_SPIN_RPM, 50);
            helper.assertTrue(thruster.force() == 0.0, "force without redstone " + thruster.force());
            helper.assertTrue(thruster.tank().getFluidAmount() == 1000, "burned without redstone");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShaftBelowTheMinimumSpeedDoesNothing(GameTestHelper helper) {
        withThruster(helper, new BlockPos(61_300, 80, 0), thruster -> {
            fuel(thruster, 1000);
            openThrottle(thruster);
            tick(thruster, Config.MACHINE_MIN_RPM.get() - 1, 50);
            helper.assertTrue(thruster.force() == 0.0, "force below the minimum speed " + thruster.force());
            helper.assertTrue(thruster.tank().getFluidAmount() == 1000, "burned below the minimum speed");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDryTankStopsThePush(GameTestHelper helper) {
        withThruster(helper, new BlockPos(61_400, 80, 0), thruster -> {
            fuel(thruster, 10);
            openThrottle(thruster);
            tick(thruster, FULL_SPIN_RPM, 2);
            helper.assertTrue(thruster.force() > 0.0, "not firing with fuel in the tank");
            tick(thruster, FULL_SPIN_RPM, 20);
            helper.assertTrue(thruster.tank().isEmpty(), "fuel left: " + thruster.tank().getFluidAmount());
            helper.assertTrue(thruster.force() == 0.0, "still pushing on an empty tank: " + thruster.force());
        });
    }

    /** An Ion Thruster at {@code pos}, ticked by hand through its server tick. */
    private static void withIon(GameTestHelper helper, BlockPos pos, Consumer<IonThrusterBlockEntity> body) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            try {
                body.accept((IonThrusterBlockEntity) level.getBlockEntity(pos));
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    private static void tickIon(IonThrusterBlockEntity thruster, int ticks) {
        for (int i = 0; i < ticks; i++) {
            IonThrusterBlockEntity.serverTick(thruster.getLevel(), thruster.getBlockPos(), thruster.getBlockState(), thruster);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theIonBufferOnlyTakesEnergyIn(GameTestHelper helper) {
        withIon(helper, new BlockPos(61_500, 80, 0), thruster -> {
            int buffer = Config.ION_FE_BUFFER.get();
            helper.assertTrue(thruster.energy().receiveEnergy(Integer.MAX_VALUE, false) == buffer, "the buffer is not bounded");
            helper.assertTrue(thruster.energy().receiveEnergy(1, false) == 0, "a full buffer took more");
            helper.assertTrue(thruster.energy().extractEnergy(100, false) == 0 && !thruster.energy().canExtract(), "energy came back out");
            helper.assertTrue(thruster.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, thruster.getBlockPos(), null) != null,
                    "energy mods cannot reach it");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOpenIonThrusterDrawsEnergyAndPushes(GameTestHelper helper) {
        withIon(helper, new BlockPos(61_600, 80, 0), thruster -> {
            thruster.energy().receiveEnergy(1000, false);
            tickIon(thruster, 10);
            helper.assertTrue(thruster.force() == 0.0 && thruster.storedEnergy() == 1000, "it ran with the throttle shut");
            thruster.getLevel().setBlock(thruster.getBlockPos().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            tickIon(thruster, 10);
            helper.assertTrue(Math.abs(thruster.force() - Config.ION_THRUST.get()) < 1e-6, "full force expected, got " + thruster.force());
            helper.assertTrue(thruster.storedEnergy() == 1000 - 10 * Config.ION_FE_PER_TICK.get(), "energy left " + thruster.storedEnergy());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEmptyIonThrusterStopsPushing(GameTestHelper helper) {
        withIon(helper, new BlockPos(61_700, 80, 0), thruster -> {
            thruster.energy().receiveEnergy(100, false);
            thruster.getLevel().setBlock(thruster.getBlockPos().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            tickIon(thruster, 1);
            helper.assertTrue(thruster.force() > 0.0, "not firing on a charged buffer");
            tickIon(thruster, 5);
            helper.assertTrue(thruster.storedEnergy() == 0 && thruster.force() == 0.0, "still pushing on an empty buffer: " + thruster.force());
        });
    }

    /**
     * Air weakens an Ion Thruster ({@code ionAirThrust}): on Earth it pushes with its share of the air there, a Helm counts on no more,
     * it draws the same share of its energy ({@code n1116i-ion-draw}), and the goggles say why. In space it pushes in full ({@link #anOpenIonThrusterDrawsEnergyAndPushes}).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anIonThrusterIsWeakInAir(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos pos = new BlockPos(32, 200, 9_000);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                earth.setBlock(pos, ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
                IonThrusterBlockEntity thruster = (IonThrusterBlockEntity) earth.getBlockEntity(pos);
                double pressure = dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getAirPressure(earth,
                        new org.joml.Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                double full = Config.ION_THRUST.get();
                double expected = full * com.voidreclaimer.ship.ThrusterMath.airShare(pressure, Config.ION_AIR_THRUST.get());
                helper.assertTrue(expected < full * 0.9, "the air at " + pos + " is too thin to test: " + pressure);
                thruster.energy().receiveEnergy(1000, false);
                earth.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                tickIon(thruster, 10);
                helper.assertTrue(Math.abs(thruster.force() - expected) < 1e-6, "in air of " + pressure + " it pushes " + thruster.force() + ", not " + expected);
                helper.assertTrue(Math.abs(thruster.maxForce() - expected) < 1e-6, "a Helm counts on " + thruster.maxForce() + ", not " + expected);
                double share = com.voidreclaimer.ship.ThrusterMath.airShare(pressure, Config.ION_AIR_THRUST.get());
                int perTick = (int) Math.ceil(Config.ION_FE_PER_TICK.get() * share - 1e-9);
                int drew = 1000 - thruster.storedEnergy();
                helper.assertTrue(drew == 10 * perTick && drew < 10 * Config.ION_FE_PER_TICK.get(),
                        "in air of " + pressure + " it drew " + drew + " FE, not " + 10 * perTick + " (the air's share of a full draw)");
                List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
                thruster.addMachineLines(lines);
                helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                        && said.getKey().equals("goggles.void_reclaimer.thruster.in_air")), "the goggles don't say the air weakens it: " + lines);
                helper.succeed();
            } finally {
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRcsThrusterIsAWeakerElectricThruster(GameTestHelper helper) {
        BlockPos pos = new BlockPos(61_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            RcsThrusterBlockEntity thruster = (RcsThrusterBlockEntity) level.getBlockEntity(pos);
            try {
                thruster.energy().receiveEnergy(1000, false);
                ElectricThrusterBlockEntity.serverTick(level, pos, thruster.getBlockState(), thruster);
                helper.assertTrue(Math.abs(thruster.force() - Config.RCS_THRUST.get()) < 1e-6, "force " + thruster.force());
                helper.assertTrue(thruster.force() < Config.ION_THRUST.get(), "RCS is not weaker than an Ion Thruster");
                helper.assertTrue(thruster.storedEnergy() == 1000 - Config.RCS_FE_PER_TICK.get(), "energy left " + thruster.storedEnergy());
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * Touching electric thrusters pass charge on, as ship lights do (i099): a charged RCS jet fills the jet beside it and, through that one,
     * the Ion Thruster beyond, so one cable feeds a cluster; a jet past a gap gets nothing, and no charge is made or lost on the way.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void touchingThrustersShareTheirCharge(GameTestHelper helper) {
        BlockPos first = new BlockPos(62_200, 80, 0);
        TestAreas.inLoadedArea(helper, first, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockPos> at = List.of(first, first.east(), first.east(2), first.east(4));
            level.setBlock(at.get(0), ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(at.get(1), ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(at.get(2), ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(at.get(3), ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            List<ElectricThrusterBlockEntity> row = at.stream().map(p -> (ElectricThrusterBlockEntity) level.getBlockEntity(p)).toList();
            int full = Config.RCS_FE_BUFFER.get();
            row.get(0).energy().receiveEnergy(full, false);
            // No redstone, so none fires: the level ticks them, and each shares on a step of its own.
            helper.runAfterDelay(4 * LightPower.STEP + 1, () -> {
                List<Integer> stored = row.stream().map(ElectricThrusterBlockEntity::storedEnergy).toList();
                try {
                    helper.assertTrue(stored.get(1) > 0, "the jet beside a charged one got nothing: " + stored);
                    helper.assertTrue(stored.get(2) > 0, "the Ion Thruster got nothing through the jet: " + stored);
                    helper.assertTrue(stored.get(3) == 0, "a jet past a gap got charge: " + stored);
                    helper.assertTrue(stored.get(0) + stored.get(1) + stored.get(2) == full, "charge was made or lost: " + stored);
                    helper.succeed();
                } finally {
                    at.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                }
            });
        });
    }

    /** It stayed a material of the Sequenced Assembly chain with the same id, and it can now be placed. */
    @GameTest(template = "empty")
    public static void theRcsItemKeepsItsIdAndPlacesTheBlock(GameTestHelper helper) {
        var item = ModMaterials.RCS_THRUSTER.get();
        helper.assertTrue(BuiltInRegistries.ITEM.getKey(item).equals(VoidReclaimer.id("rcs_thruster")), "the item id changed");
        helper.assertTrue(item.getBlock() == ModBlocks.RCS_THRUSTER.get(), "it does not place the block");
        helper.assertTrue(ModMaterials.ALL.stream().anyMatch(m -> m.item().get() == item), "it left the material list");
        helper.succeed();
    }

    /** Every TFMG fuel is a real fluid, goes in the tank and pushes weaker than Nebulite Propellant. A wrong id in the data map fails here. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void tfmgFuelsBurnAtTheirOwnStrengths(GameTestHelper helper) {
        withThruster(helper, new BlockPos(61_900, 80, 0), thruster -> {
            openThrottle(thruster);
            for (String id : List.of("kerosene", "lpg", "gasoline", "diesel")) {
                Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("tfmg", id));
                helper.assertTrue(fluid != Fluids.EMPTY, "no fluid tfmg:" + id);
                ThrusterFuel fuel = fluid.builtInRegistryHolder().getData(ModDataMaps.THRUSTER_FUEL);
                helper.assertTrue(fuel != null, "tfmg:" + id + " is not a thruster fuel");
                thruster.tank().setFluid(FluidStack.EMPTY);
                helper.assertTrue(thruster.fluids().fill(new FluidStack(fluid, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, id + " did not go in");
                tick(thruster, FULL_SPIN_RPM, 3);
                double expected = Config.CHEMICAL_THRUST.get() * fuel.thrust();
                helper.assertTrue(Math.abs(thruster.force() - expected) < 1e-3, id + ": force " + thruster.force() + ", expected " + expected);
                helper.assertTrue(thruster.force() < Config.CHEMICAL_THRUST.get(), id + " is as strong as Nebulite Propellant");
            }
        });
    }
}
