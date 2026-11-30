package com.voidreclaimer.gametest;

import static com.voidreclaimer.gametest.AeronauticsGameTests.LINEAR;
import static com.voidreclaimer.gametest.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.AeronauticsGameTests.command;
import static com.voidreclaimer.gametest.AeronauticsGameTests.cross;
import static com.voidreclaimer.gametest.AeronauticsGameTests.nameShip;
import static com.voidreclaimer.gametest.AeronauticsGameTests.removeShip;
import static com.voidreclaimer.gametest.AeronauticsGameTests.shipPosition;
import static com.voidreclaimer.gametest.AeronauticsGameTests.shipSelector;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.BlockWeather;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.earth.RoverExhibit;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.EarthWind;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ships over ruined Earth, where Sable has gravity, air and (ours) wind: thrusters lift, Aeronautics propellers push,
 * and free hulls drift. Part of the Aeronautics suite ({@code ./gradlew runGameTestAeronautics}); the helpers are
 * {@link AeronauticsGameTests}'. Tests sit 200 blocks up, well above the ruined terrain, and far apart along x.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RuinedEarthShipGameTests {
    private static final int SETTLE_TICKS = 10;
    private static final int SAMPLE_TICKS = 40;
    /** A pushed ship travels at least this far in {@link #SAMPLE_TICKS}. */
    private static final double PUSHED = 3.0;
    /** A lifting ship rises at least this far in {@link #SAMPLE_TICKS}; an unlifted one falls about 20 blocks. */
    private static final double CLIMBED = 2.0;
    /** A drifting hull has at least this much horizontal speed (blocks per second) after {@link #DRIFT_TICKS}. */
    private static final double DRIFTING = 0.1;
    private static final int DRIFT_TICKS = 40;
    /** Long enough for a hull dropped three blocks to land and Sable to put it to sleep. */
    private static final int LANDED_TICKS = 300;
    private static final AtomicBoolean EARLIER_RUNS_CLEARED = new AtomicBoolean();

    static {
        // "Once per run" means each warm run too.
        WarmRuns.onBegin(() -> EARLIER_RUNS_CLEARED.set(false));
    }

    private RuinedEarthShipGameTests() {}

    /** A Chemical Thruster with its nozzle down lifts its ship against Earth's gravity: the ship climbs instead of falling. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aThrusterShipClimbsAgainstEarthGravity(GameTestHelper helper) {
        climbs(helper, new BlockPos(95_000, 200, 3_000), "void_reclaimer:chemical_thruster", com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get());
    }

    /** The Bio Engine does what a thruster does, on Earth, on the fuel the Spire runs on. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBioEngineClimbsOnSlurry(GameTestHelper helper) {
        climbs(helper, new BlockPos(99_000, 200, 3_000), "void_reclaimer:bio_engine", com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get());
    }

    private static void climbs(GameTestHelper helper, BlockPos pos, String engine, net.minecraft.world.level.material.Fluid fuel) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            // A symmetric plus round the thruster so the thrust line passes through the centre of mass (an uneven hull
            // tips over and flies sideways): redstone blocks north and south as the throttle, stone east and west, the
            // motor on the thruster's back (above), on the same axis.
            for (BlockPos arm : List.of(pos.east(), pos.west())) {
                log.addAll(command(server, earth, pos, "setblock " + arm.getX() + " " + arm.getY() + " " + arm.getZ() + " minecraft:stone"));
            }
            for (BlockPos arm : List.of(pos.north(), pos.south())) {
                log.addAll(command(server, earth, pos, "setblock " + arm.getX() + " " + arm.getY() + " " + arm.getZ() + " minecraft:redstone_block"));
            }
            log.addAll(command(server, earth, pos, "setblock " + x + " " + (y + 1) + " " + z + " create:creative_motor[facing=down]"));
            // A creative motor turns at 16 rpm until scrolled up; the thruster wants its full 256 to lift against gravity.
            log.addAll(command(server, earth, pos, "data merge block " + x + " " + (y + 1) + " " + z + " {ScrollValue:256}"));
            log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + z + " " + engine + "[facing=down]"));
            var thruster = (com.voidreclaimer.ship.ChemicalThrusterBlockEntity) earth.getBlockEntity(pos);
            helper.assertTrue(thruster.works(), "it won't fire on Earth");
            log.add("filled " + thruster.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(
                    fuel, 4000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
                watch(helper, server, earth, pos, log, () -> thrusterState(earth, pos), (first, second, state) -> {
                    double climbed = second.y - first.y;
                    if (climbed < CLIMBED) {
                        helper.fail("the ship climbed " + String.format("%.2f", climbed) + " blocks, from " + first + " to " + second
                                + "; thruster " + state + "; setup: " + log);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    /** A burner under a shell of our cloth makes a real balloon: Aeronautics' own code holds the five by five by five inside. How fast it fills is its business. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBurnerFillsOurEnvelope(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_500, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            log.addAll(command(server, earth, pos, "fill " + (x - 3) + " " + (y + 1) + " " + (z - 3) + " " + (x + 3) + " " + (y + 7) + " " + (z + 3) + " void_reclaimer:airship_envelope hollow"));
            log.addAll(command(server, earth, pos, "setblock " + x + " " + (y + 1) + " " + z + " minecraft:air"));
            log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + z + " aeronautics:adjustable_burner"));
            for (BlockPos arm : List.of(pos.east(), pos.west(), pos.south())) {
                log.addAll(command(server, earth, pos, "setblock " + arm.getX() + " " + arm.getY() + " " + arm.getZ() + " void_reclaimer:gondola_hull"));
            }
            log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + (z - 1) + " minecraft:redstone_block"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
                watch(helper, server, earth, pos, log, () -> balloonState(earth, pos), (first, second, state) -> {
                    if (!state.contains("a balloon of 126")) {
                        helper.fail(state + "; setup: " + log);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    private static String balloonState(ServerLevel earth, BlockPos pos) {
        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getAllSubLevels()) {
            if (("vr_test_" + pos.getX()).equals(sub.getName())) {
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(earth, sub)) {
                    if (earth.getBlockEntity(block) instanceof dev.eriksonn.aeronautics.content.blocks.hot_air.BlockEntityLiftingGasProvider burner) {
                        var balloon = burner.getBalloon();
                        return balloon == null ? "a burner with no balloon" : "a balloon of " + balloon.getCapacity();
                    }
                }
                return "no burner on the ship";
            }
        }
        return "no ship";
    }

    /** An Aeronautics wooden propeller on a creative motor pushes its ship through Earth's air (it gives nothing in vacuum). */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPropellerPushesItsShipInEarthsAir(GameTestHelper helper) {
        propellerPush(helper, new BlockPos(96_000, 200, 3_000), "aeronautics:wooden_propeller");
    }

    /** Ours is Aeronautics' code with our numbers, on a shaft like theirs. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void ourPropellerPushesItsShipInEarthsAir(GameTestHelper helper) {
        propellerPush(helper, new BlockPos(98_000, 200, 3_000), "void_reclaimer:airship_propeller");
    }

    /** The same hull and propeller twice, in the air of a ruined planet and of a healed one. Its own batch, since the air is the whole planet's. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "thinAir")
    public static void aPropellerPushesHarderInThickerAir(GameTestHelper helper) {
        ServerLevel earth = earth(helper.getLevel().getServer());
        SectorMap before = SectorMap.of(earth);
        SectorMap healed = SectorMap.NONE;
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            healed = healed.with(sector);
        }
        SectorMap all = healed;
        EarthRestoration.set(earth, SectorMap.NONE);
        propellerPush(helper, new BlockPos(100_000, 200, 3_000), "void_reclaimer:airship_propeller", thin -> {
            EarthRestoration.set(earth, all);
            propellerPush(helper, new BlockPos(102_000, 200, 3_000), "void_reclaimer:airship_propeller", thick -> {
                EarthRestoration.set(earth, before);
                helper.assertTrue(thick > thin * 1.25, "the ship went " + String.format("%.2f", thin) + " blocks in thin air and " + String.format("%.2f", thick) + " in full air");
                helper.succeed();
            });
        });
    }

    /** Ticks a hull of {@link #thinAirHoldsAVesselBackLess} coasts for after its push: five seconds. */
    private static final int COAST_TICKS = 100;

    /**
     * Earth's thin air holds a vessel back less (the owner's answer of 2026-11-14, i041): the same stone hull, wind off, given
     * {@link #COAST_SPEED} blocks a second and its fall taken off each tick as a balloon would, loses speed at Earth's full drag a second
     * in a healed planet's air and at that drag times the thin air's share in a ruined one's ({@code earth/EarthDrag}). Its own batch,
     * since the air is the whole planet's.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "earthDrag")
    public static void thinAirHoldsAVesselBackLess(GameTestHelper helper) {
        ServerLevel earth = earth(helper.getLevel().getServer());
        SectorMap before = SectorMap.of(earth);
        SectorMap healed = SectorMap.NONE;
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            healed = healed.with(sector);
        }
        SectorMap all = healed;
        double wind = Config.EARTH_WIND_SPEED.get();
        Runnable undo = () -> {
            EarthRestoration.set(earth, before);
            Config.EARTH_WIND_SPEED.set(wind);
        };
        Config.EARTH_WIND_SPEED.set(0.0);
        EarthRestoration.set(earth, SectorMap.NONE);
        double thinShare = com.voidreclaimer.earth.EarthAir.share(earth);
        coastRate(helper, earth, new BlockPos(112_000, 200, 3_000), undo, thin -> {
            EarthRestoration.set(earth, all);
            coastRate(helper, earth, new BlockPos(114_000, 200, 3_000), undo, full -> {
                undo.run();
                double drag = com.voidreclaimer.earth.EarthDrag.drag();
                String seen = String.format(Locale.ROOT, "drag %.4f a second in thin air (%.2f of full) and %.4f in full air; Earth's drag %.4f",
                        thin, thinShare, full, drag);
                helper.assertTrue(drag > 0.0, "no drag was read from the dimension_physics files; " + seen);
                helper.assertTrue(thinShare < 0.99, "the test's ruined air is full; " + seen);
                helper.assertTrue(Math.abs(full - drag) < 0.01, "full air holds a vessel back by Earth's drag; " + seen);
                helper.assertTrue(Math.abs(thin - drag * thinShare) < 0.01, "thin air holds it back by its share of that; " + seen);
                helper.succeed();
            });
        });
    }

    /** Builds the five-stone cross hull at {@code pos}, pushes it west at {@link #COAST_SPEED} and gives {@code rate} the drag a second it measured. */
    private static void coastRate(GameTestHelper helper, ServerLevel earth, BlockPos pos, Runnable undo, java.util.function.DoubleConsumer rate) {
        MinecraftServer server = earth.getServer();
        for (int chunks = -3; chunks <= 1; chunks++) {
            earth.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        Runnable unforce = () -> {
            for (int chunks = -3; chunks <= 1; chunks++) {
                earth.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, false);
            }
        };
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            cross(server, earth, pos, false, log);
            log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + z + " minecraft:stone"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
                helper.runAfterDelay(1, () -> {
                    nameShip(server, earth, pos);
                    whenAboardTicksAsBuilt(helper, earth, pos, SETTLE_TICKS, () -> {
                        var ship = AeronauticsGameTests.shipNamed(earth, pos);
                        if (ship == null) {
                            unforce.run();
                            undo.run();
                            helper.fail("no hull at " + pos + "; setup: " + log);
                            return;
                        }
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        body.addLinearAndAngularVelocity(new org.joml.Vector3d(-COAST_SPEED, 0, 0), new org.joml.Vector3d());
                        double start = -body.getLinearVelocity(new org.joml.Vector3d()).x;
                        coastTick(helper, ship, 0, () -> {
                            double end = -body.getLinearVelocity(new org.joml.Vector3d()).x;
                            removeShip(server, earth, pos);
                            unforce.run();
                            if (!(start > 0.0) || !(end > 0.0)) {
                                undo.run();
                                helper.fail("the hull at " + pos + " went from " + start + " to " + end + " blocks a second west");
                                return;
                            }
                            rate.accept(Math.log(start / end) / (COAST_TICKS / 20.0));
                        }, () -> {
                            unforce.run();
                            undo.run();
                        });
                    });
                });
            });
        });
    }

    /** One tick of a coast: takes off the hull's fall and spin, as a balloon would, for {@link #COAST_TICKS} ticks. */
    private static void coastTick(GameTestHelper helper, dev.ryanhcode.sable.sublevel.ServerSubLevel ship, int ticks, Runnable then, Runnable undo) {
        if (ship.isRemoved()) {
            undo.run();
            helper.fail("the hull was removed after " + ticks + " ticks of its coast");
            return;
        }
        if (ticks >= COAST_TICKS) {
            then.run();
            return;
        }
        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        org.joml.Vector3d velocity = body.getLinearVelocity(new org.joml.Vector3d());
        body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, -velocity.y, 0), body.getAngularVelocity(new org.joml.Vector3d()).negate());
        helper.runAfterDelay(1, () -> coastTick(helper, ship, ticks + 1, then, undo));
    }

    /** Ticks each case of {@link #aPropellerSpeedBench} is watched for. */
    private static final int SPEED_BENCH_TICKS = 600;
    /** The speed along x, blocks a second, a coasting case of {@link #aPropellerSpeedBench} starts at. */
    private static final double COAST_SPEED = 5.0;

    /**
     * Measures only (i041: thrust 96 at 64 rpm moved a 120.8 mass balloon ship 0.7 blocks a second): the cross hull with Aeronautics'
     * wooden propeller on a creative motor, its fall and spin taken off every tick as a balloon would, its speed along the axis logged
     * each second for {@link #SPEED_BENCH_TICKS} ticks, as {@code PROPBENCH} lines. The cases, one after another at one place, with Earth's
     * wind off: the motor still (nothing should move it), 64, 128 and 256 rpm, then at 64 rpm three heavier ships: a tail of five more stone
     * blocks behind the motor (in the propeller's intake), a column of five on top (out of it), the cross's arms of iron blocks, and those
     * arms with a block of 5 x 3 x 2 iron on top (about the mass of the T14's balloon ship). Last, the light hull, the iron one and the
     * heavy one again at 64 rpm with the wind on (its own drift is up to half a block a second either way, and turns over the minute). Then
     * two coasts with the wind off and the motor still: the light hull and the heavy one started at {@link #COAST_SPEED} blocks a second,
     * to show how Earth's air slows each with no push. Run it with {@code tools/gametest.sh aero aPropellerSpeedBench}.
     */
    @GameTest(template = "empty", timeoutTicks = 11000, batch = "propeller_bench")
    public static void aPropellerSpeedBench(GameTestHelper helper) {
        BlockPos pos = new BlockPos(104_000, 200, 9_000);
        ServerLevel earth = earth(helper.getLevel().getServer());
        // The propeller faces east and pushes the ship west, up to about 600 blocks in a case.
        for (int chunks = -48; chunks <= 2; chunks++) {
            earth.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        // rpm, blocks behind the motor, blocks on top, stone arms (0), iron arms (1) or iron arms and an iron block on top (2), wind on (1)
        // or off (0), started at rest (0) or coasting at COAST_SPEED (1)
        int[][] cases = {{0, 0, 0, 0, 0, 0}, {64, 0, 0, 0, 0, 0}, {128, 0, 0, 0, 0, 0}, {256, 0, 0, 0, 0, 0}, {64, 5, 0, 0, 0, 0}, {64, 0, 5, 0, 0, 0},
                {64, 0, 0, 1, 0, 0}, {64, 0, 0, 2, 0, 0}, {64, 0, 0, 0, 1, 0}, {64, 0, 0, 1, 1, 0}, {64, 0, 0, 2, 1, 0},
                {0, 0, 0, 0, 0, 1}, {0, 0, 0, 2, 0, 1}};
        double wind = Config.EARTH_WIND_SPEED.get();
        Runnable undo = () -> {
            Config.EARTH_WIND_SPEED.set(wind);
            for (int chunks = -48; chunks <= 2; chunks++) {
                earth.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, false);
            }
        };
        helper.runAfterDelay(5, () -> speedCase(helper, earth, pos, cases, 0, wind, undo));
    }

    private static void speedCase(GameTestHelper helper, ServerLevel earth, BlockPos pos, int[][] cases, int index, double wind, Runnable undo) {
        if (index >= cases.length) {
            undo.run();
            helper.succeed();
            return;
        }
        MinecraftServer server = earth.getServer();
        int rpm = cases[index][0];
        int behind = cases[index][1];
        int top = cases[index][2];
        boolean iron = cases[index][3] >= 1;
        boolean heavy = cases[index][3] == 2;
        boolean windy = cases[index][4] == 1;
        boolean coast = cases[index][5] == 1;
        Config.EARTH_WIND_SPEED.set(windy ? wind : 0.0);
        String tail = behind + " behind, " + top + " on top" + (heavy ? ", iron arms and block" : iron ? ", iron arms" : "") + (windy ? ", wind " + wind : ", no wind") + (coast ? ", coasting from " + COAST_SPEED : "");
        prepare(server, earth, pos);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        List<String> log = new ArrayList<>();
        BlockPos motor = pos.west();
        cross(server, earth, motor, false, log);
        if (iron) {
            for (BlockPos arm : List.of(motor.north(), motor.south(), motor.below(), motor.above())) {
                log.addAll(command(server, earth, pos, "setblock " + arm.getX() + " " + arm.getY() + " " + arm.getZ() + " minecraft:iron_block"));
            }
        }
        if (heavy) {
            log.addAll(command(server, earth, pos, "fill " + (x - 2) + " " + (y + 2) + " " + (z - 2) + " " + (x - 1) + " " + (y + 4) + " " + (z + 2) + " minecraft:iron_block"));
        }
        for (int i = 1; i <= behind; i++) {
            log.addAll(command(server, earth, pos, "setblock " + (x - 1 - i) + " " + y + " " + z + " minecraft:stone"));
        }
        for (int i = 2; i <= top + 1; i++) {
            log.addAll(command(server, earth, pos, "setblock " + (x - 1) + " " + (y + i) + " " + z + " minecraft:stone"));
        }
        log.addAll(command(server, earth, pos, "setblock " + (x - 1) + " " + y + " " + z + " create:creative_motor[facing=east]"));
        log.addAll(command(server, earth, pos, "data merge block " + (x - 1) + " " + y + " " + z + " {ScrollValue:" + rpm + "}"));
        log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + z + " aeronautics:wooden_propeller[facing=east]"));
        helper.runAfterDelay(10, () -> {
            log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(1, () -> {
                nameShip(server, earth, pos);
                whenAboardTicksAsBuilt(helper, earth, pos, SETTLE_TICKS, () -> {
                    var ship = AeronauticsGameTests.shipNamed(earth, pos);
                    if (ship == null) {
                        undo.run();
                        helper.fail("PROPBENCH rpm " + rpm + ", " + tail + ": no ship; setup: " + log);
                        return;
                    }
                    double mass = ship.getMassTracker() == null ? -1.0 : ship.getMassTracker().getMass();
                    double startX = ship.logicalPose().position().x();
                    double startY = ship.logicalPose().position().y();
                    StringBuilder speeds = new StringBuilder();
                    if (coast) {
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(-COAST_SPEED, 0, 0), new org.joml.Vector3d());
                    }
                    speedTick(helper, earth, pos, ship, 0, speeds, undo, () -> {
                        double went = ship.logicalPose().position().x() - startX;
                        double sank = startY - ship.logicalPose().position().y();
                        VoidReclaimer.LOGGER.info("PROPBENCH rpm {}, {}: mass {}, went {} blocks along x in {} ticks, sank {}; speed along x each second: {}; kinetics {}",
                                rpm, tail, String.format(Locale.ROOT, "%.1f", mass), String.format(Locale.ROOT, "%.2f", went), SPEED_BENCH_TICKS,
                                String.format(Locale.ROOT, "%.2f", sank), speeds.toString().trim(), shipKinetics(earth, pos));
                        removeShip(server, earth, pos);
                        helper.runAfterDelay(5, () -> speedCase(helper, earth, pos, cases, index + 1, wind, undo));
                    });
                });
            });
        });
    }

    /** One tick of a case: takes off the ship's fall and spin, and notes its speed along x every 20 ticks. */
    private static void speedTick(GameTestHelper helper, ServerLevel earth, BlockPos pos, dev.ryanhcode.sable.sublevel.ServerSubLevel ship,
                                  int ticks, StringBuilder speeds, Runnable undo, Runnable then) {
        if (ship.isRemoved()) {
            undo.run();
            helper.fail("PROPBENCH: the ship was removed after " + ticks + " ticks");
            return;
        }
        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        org.joml.Vector3d velocity = body.getLinearVelocity(new org.joml.Vector3d());
        if (ticks % 20 == 0) {
            speeds.append(String.format(Locale.ROOT, "%.2f ", velocity.x));
        }
        body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, -velocity.y, 0), body.getAngularVelocity(new org.joml.Vector3d()).negate());
        if (ticks >= SPEED_BENCH_TICKS) {
            then.run();
            return;
        }
        helper.runAfterDelay(1, () -> speedTick(helper, earth, pos, ship, ticks + 1, speeds, undo, then));
    }

    private static void propellerPush(GameTestHelper helper, BlockPos pos, String propeller) {
        propellerPush(helper, pos, propeller, along -> helper.succeed());
    }

    /** {@code pushed} gets how far the ship went along the propeller's axis. */
    private static void propellerPush(GameTestHelper helper, BlockPos pos, String propeller, java.util.function.DoubleConsumer pushed) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        for (int chunks = -8; chunks <= 8; chunks++) {
            earth.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            // The hull is a cross around the motor; the propeller sits on the motor's shaft with nothing round its blades.
            BlockPos motor = pos.west();
            cross(server, earth, motor, false, log);
            log.addAll(command(server, earth, pos, "setblock " + (x - 1) + " " + y + " " + z + " create:creative_motor[facing=east]"));
            // A wooden propeller's push is about its rpm (times the air pressure, a third of sea level's up here): the
            // motor's 16 rpm default would barely move the hull; 256 does.
            log.addAll(command(server, earth, pos, "data merge block " + (x - 1) + " " + y + " " + z + " {ScrollValue:256}"));
            log.addAll(command(server, earth, pos, "setblock " + x + " " + y + " " + z + " " + propeller + "[facing=east]"));
            helper.runAfterDelay(10, () -> {
                log.add("before assembly: " + kinetics(earth, List.of(pos.west(), pos)));
                log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
                watch(helper, server, earth, pos, log, () -> shipKinetics(earth, pos), (first, second, state) -> {
                    double along = Math.abs(second.x - first.x);
                    if (along < PUSHED) {
                        helper.fail("the propeller moved the ship " + String.format("%.2f", along) + " blocks along its axis, from " + first
                                + " to " + second + "; kinetics " + state + "; setup: " + log);
                    } else {
                        pushed.accept(along);
                    }
                });
            });
        });
    }

    /**
     * A free hull over Earth is carried the way the wind blows (while it falls); nothing drifts in deep space. At the spot of
     * {@link #windiest} for the drift's ticks, so a lull never decides it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFreeHullDriftsWithTheWindOverEarth(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        BlockPos pos = windiest(earth.getGameTime(), DRIFT_TICKS + 20);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            List<String> log = new ArrayList<>(command(server, earth, pos, "sable spawn platform 2 minecraft:stone"));
            helper.runAfterDelay(1, () -> {
                nameShip(server, earth, pos);
                helper.runAfterDelay(DRIFT_TICKS, () -> {
                    List<String> info = command(server, earth, pos, "sable info " + shipSelector(pos));
                    Vec3 velocity = linearVelocity(info);
                    Vec3 where = shipPosition(server, earth, pos);
                    removeShip(server, earth, pos);
                    if (velocity == null || where == null) {
                        helper.fail("lost the hull: " + info + "; setup: " + log);
                        return;
                    }
                    Vec3 wind = EarthWind.field(where.x, where.z, earth.getGameTime(), EarthWind.maxSpeedPerSecond());
                    Vec3 sideways = new Vec3(velocity.x, 0, velocity.z);
                    if (sideways.length() < DRIFTING || sideways.dot(wind) <= 0) {
                        helper.fail("the hull is not carried by the wind: moving " + sideways + " in wind " + wind + " at " + pos + "; " + info);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    /**
     * Of an 8 by 8 grid of spots 64 blocks apart from (97_000, 200, 3_000), the one whose wind is strongest at its stillest over the
     * {@code ticks} ticks from {@code from}. The wind is a pure function of place and time ({@link EarthWind#field}), so a test can choose
     * a spot where it surely blows instead of reading whatever lull it starts in: a hull heavier than {@code earth.windVesselMass} reaches
     * only part of the wind's speed in {@link #DRIFT_TICKS} (i041), and in a 0.335 b/s lull one drifted at 0.093 b/s, under
     * {@link #DRIFTING} (2026-11-14). Over any start, some spot of the grid keeps at least 1 b/s (two thirds of the default top speed)
     * for 60 ticks. The grid's cleared boxes reach no other test's.
     */
    static BlockPos windiest(long from, int ticks) {
        BlockPos best = null;
        double strongest = -1.0;
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                BlockPos spot = new BlockPos(97_000 + 64 * i, 200, 3_000 + 64 * j);
                double weakest = Double.MAX_VALUE;
                for (int t = 0; t < ticks; t++) {
                    Vec3 wind = EarthWind.field(spot.getX() + 0.5, spot.getZ() + 0.5, from + t, EarthWind.maxSpeedPerSecond());
                    weakest = Math.min(weakest, wind.horizontalDistance());
                }
                if (weakest > strongest) {
                    strongest = weakest;
                    best = spot;
                }
            }
        }
        return best;
    }

    /**
     * The wind pulls a heavy hull less, by its mass (i041, the owner's answer of 2026-11-14): a small stone platform and a big one, one above
     * the other so they stand in the same wind (it has no height in it), start from rest and drift for {@link #DRIFT_TICKS}; the big one's speed
     * along the small one's is the share its mass gives it of theirs ({@code earth.windVesselMass}). A lull too still to read is tried again,
     * both hulls put back where they were.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHeavyHullDriftsLessThanALightOne(GameTestHelper helper) {
        BlockPos light = new BlockPos(108_000, 200, 3_000);
        BlockPos heavy = light.above(30);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        earth.setChunkForced(light.getX() >> 4, light.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, light);
            clearArea(server, earth, heavy);
            List<String> log = new ArrayList<>(command(server, earth, light, "sable spawn platform 1 minecraft:stone"));
            helper.runAfterDelay(1, () -> {
                nameShip(server, earth, light);
                log.addAll(command(server, earth, heavy, "sable spawn platform 4 minecraft:stone"));
                helper.runAfterDelay(1, () -> {
                    var small = AeronauticsGameTests.shipNamed(earth, light);
                    var big = nearestOther(earth, heavy, small);
                    if (small == null || big == null) {
                        removeShip(server, earth, light);
                        if (big != null) {
                            big.setName(HEAVY_NAME);
                            command(server, earth, heavy, "sable remove @e[name=" + HEAVY_NAME + ",limit=1]");
                        }
                        helper.fail("lost a hull: " + small + ", " + big + "; setup: " + log);
                        return;
                    }
                    big.setName(HEAVY_NAME);
                    driftBoth(helper, server, earth, light, heavy, small, big, 0);
                });
            });
        });
    }

    private static final String HEAVY_NAME = "vr_test_108000_heavy";

    private static dev.ryanhcode.sable.sublevel.ServerSubLevel nearestOther(ServerLevel earth, BlockPos pos, Object not) {
        dev.ryanhcode.sable.sublevel.ServerSubLevel nearest = null;
        double best = 8.0 * 8.0;
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getAllSubLevels()) {
            var at = ship.logicalPose().position();
            double distance = Vec3.atCenterOf(pos).distanceToSqr(at.x(), at.y(), at.z());
            if (ship != not && !ship.isRemoved() && distance < best) {
                best = distance;
                nearest = ship;
            }
        }
        return nearest;
    }

    private static void driftBoth(GameTestHelper helper, MinecraftServer server, ServerLevel earth, BlockPos light, BlockPos heavy,
                                  dev.ryanhcode.sable.sublevel.ServerSubLevel small, dev.ryanhcode.sable.sublevel.ServerSubLevel big, int tries) {
        var smallAt = new org.joml.Vector3d(small.logicalPose().position());
        var smallFacing = new org.joml.Quaterniond(small.logicalPose().orientation());
        var bigAt = new org.joml.Vector3d(big.logicalPose().position());
        var bigFacing = new org.joml.Quaterniond(big.logicalPose().orientation());
        helper.runAfterDelay(DRIFT_TICKS, () -> {
            var smallBody = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(small);
            var bigBody = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(big);
            var a = smallBody.getLinearVelocity(new org.joml.Vector3d());
            var b = bigBody.getLinearVelocity(new org.joml.Vector3d());
            double lightMass = small.getMassTracker() == null ? 0.0 : small.getMassTracker().getMass();
            double heavyMass = big.getMassTracker() == null ? 0.0 : big.getMassTracker().getMass();
            double lightSpeed = Math.hypot(a.x, a.z);
            if (lightSpeed < 0.05 && tries < 4) {
                for (var body : List.of(smallBody, bigBody)) {
                    body.addLinearAndAngularVelocity(body.getLinearVelocity(new org.joml.Vector3d()).negate(), body.getAngularVelocity(new org.joml.Vector3d()).negate());
                }
                smallBody.teleport(smallAt, smallFacing);
                bigBody.teleport(bigAt, bigFacing);
                driftBoth(helper, server, earth, light, heavy, small, big, tries + 1);
                return;
            }
            removeShip(server, earth, light);
            command(server, earth, heavy, "sable remove @e[name=" + HEAVY_NAME + ",limit=1]");
            double full = Config.EARTH_WIND_VESSEL_MASS.get();
            double expected = Math.min(1.0, full / heavyMass) / Math.min(1.0, full / lightMass);
            double along = (b.x * a.x + b.z * a.z) / (lightSpeed * lightSpeed);
            String seen = String.format(Locale.ROOT, "masses %.1f and %.1f (full pull up to %.1f), light hull at %.3f b/s, heavy at %.2f of it, expected %.2f, %d lulls",
                    lightMass, heavyMass, full, lightSpeed, along, expected, tries);
            VoidReclaimer.LOGGER.info("aHeavyHullDriftsLessThanALightOne: {}", seen);
            if (lightSpeed < 0.05) {
                helper.fail("the wind was too still to read five times: " + seen);
            } else if (heavyMass < 2.0 * lightMass) {
                helper.fail("the big platform is not twice the small one's mass: " + seen);
            } else if (along > (1.0 + expected) / 2.0) {
                helper.fail("the heavy hull drifted nearly as fast as the light one: " + seen);
            } else if (along < expected / 2.0) {
                helper.fail("the heavy hull drifted far slower than its mass says: " + seen);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * A hull that lands on Earth's ground goes to sleep there (i119, 2026-11-12): the wind's nudge every tick must not keep it
     * awake for ever, or it never comes to rest ({@code ShipRestedEvent}) and Sable simulates it for good. Asleep is speeds of
     * exactly nothing, as Sable leaves them: its drift, read from {@code sable info}, and its spin, read from its handle, since a hull
     * rocking on the ground with no drift is awake too. Clear of every other test's cleared box: at (98_008, 200, 3_008) it lay inside
     * {@link #ourPropellerPushesItsShipInEarthsAir}'s (98_000, 200, 3_000, cleared 10 blocks each way), whose clearing took its floor
     * away whenever the two ran in one batch and the propeller's came second, and the hull fell through to y -806 (2026-11-14).
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aLandedHullSleepsOnEarth(GameTestHelper helper) {
        BlockPos pos = new BlockPos(98_008, 200, 6_008);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            // Ground three blocks under the hull, wider than it.
            for (BlockPos floor : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, -4, 4))) {
                earth.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            List<String> log = new ArrayList<>(command(server, earth, pos, "sable spawn platform 2 minecraft:stone"));
            helper.runAfterDelay(1, () -> {
                nameShip(server, earth, pos);
                helper.runAfterDelay(LANDED_TICKS, () -> {
                    List<String> info = command(server, earth, pos, "sable info " + shipSelector(pos));
                    Vec3 velocity = linearVelocity(info);
                    Vec3 where = shipPosition(server, earth, pos);
                    var hull = AeronauticsGameTests.shipNamed(earth, pos);
                    var spin = hull == null ? null
                            : dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(hull).getAngularVelocity(new org.joml.Vector3d());
                    removeShip(server, earth, pos);
                    for (BlockPos floor : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, -4, 4))) {
                        earth.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    if (velocity == null || where == null || spin == null) {
                        helper.fail("lost the hull: " + info + "; setup: " + log);
                    } else if (where.y < pos.getY() - 4.5) {
                        helper.fail("the hull fell past the ground, to " + where + "; " + info);
                    } else if (velocity.lengthSqr() > 0.0) {
                        helper.fail("the landed hull is still awake, moving " + velocity + " at " + where + "; " + info);
                    } else if (spin.lengthSquared() > 0.0) {
                        helper.fail("the landed hull is still awake, turning " + spin + " (radians a second) at " + where + "; " + info);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    /**
     * Block wear's weather aboard a vessel that stands under a roof in the world (the idea {@code t1123b-weather-aboard-roof}, built on
     * the owner's answer of 2026-11-23). {@code BlockWeather.openAbove} reads the heightmap at the block's own position, a column of the
     * vessel's plot where only the vessel's own blocks stand, and now also at the block's place in the world ({@code Ships.worldCentre}):
     * so a hull block with nothing over it on the vessel is sheltered by a roof the world has over the vessel, one with a block of the
     * vessel over it is sheltered by that, and a world block under the same roof is sheltered too. The same vessel with the roof taken
     * away weathers its open hull block one stage and still not the roofed one. Every value is read before anything is cleaned up.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVesselUnderAWorldRoofIsShelteredBecauseTheCheckReadsItsWorldColumn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(136_000, 200, 3_008);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        for (int dx : new int[] {-16, 0, 16}) {
            for (int dz : new int[] {-16, 0, 16}) {
                earth.setChunkForced((pos.getX() + dx) >> 4, (pos.getZ() + dz) >> 4, true);
            }
        }
        helper.runAfterDelay(10, () -> {
            prepare(server, earth, pos);
            BlockState hull = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
            BlockState stone = Blocks.STONE.defaultBlockState();
            BlockPos ashore = pos.east(8);
            BlockPos roofFrom = pos.offset(-2, 5, -2), roofTo = pos.offset(10, 5, 2);
            // The vessel: two hull blocks side by side, a stone block over the first. The second has nothing over it on the vessel.
            earth.setBlock(pos, hull, 3);
            earth.setBlock(pos.south(), hull, 3);
            earth.setBlock(pos.above(), stone, 3);
            // A hull block in the world, to stand under the same roof as the control.
            earth.setBlock(ashore, hull, 3);
            helper.runAfterDelay(10, () -> {
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, earth, 64, null);
                var ship = SubLevelAssemblyHelper.assembleBlocks(earth, pos, gathered.blocks(), gathered.boundingBox());
                if (ship == null) {
                    helper.fail("it did not assemble: " + gathered.assemblyState());
                    return;
                }
                ship.setName("vr_test_" + pos.getX());
                // Where the hull blocks are in the vessel's own plot: the one with a block over it, and the one with none.
                var box = ship.getPlot().getBoundingBox();
                BlockPos roofedAboard = null, openAboard = null;
                for (BlockPos at : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)) {
                    if (earth.getBlockState(at).is(hull.getBlock())) {
                        if (earth.getBlockState(at.above()).isAir()) {
                            openAboard = at.immutable();
                        } else {
                            roofedAboard = at.immutable();
                        }
                    }
                }
                if (openAboard == null || roofedAboard == null) {
                    removeShip(server, earth, pos);
                    helper.fail("no hull block with and without a block over it in the plot " + box + ": " + openAboard + ", " + roofedAboard);
                    return;
                }
                // The roof, in the world, over the vessel and over the control block, the same tick: the vessel has not yet fallen from where it was made.
                for (BlockPos at : BlockPos.betweenClosed(roofFrom, roofTo)) {
                    earth.setBlock(at, stone, 3);
                }
                Vec3 centre = Ships.worldCentre(earth, openAboard);
                int worldHeight = centre == null ? Integer.MIN_VALUE
                        : earth.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(centre.x), Mth.floor(centre.z));
                int plotHeight = earth.getHeight(Heightmap.Types.MOTION_BLOCKING, openAboard.getX(), openAboard.getZ());
                boolean unrestored = EarthRestoration.map(server).count() < Sectors.COUNT;
                // The checks, all read before anything is cleaned up (the weather wears the block it reaches). First under the roof:
                // the vessel's open hull block, the one with a block of the vessel over it, and the control in the world.
                boolean openRoofedWore = BlockWeather.weather(earth.getBlockState(openAboard), earth, openAboard, 0.0, 1e9);
                int openRoofedStage = BlockWearStage.of(earth.getBlockState(openAboard));
                boolean roofedWore = BlockWeather.weather(earth.getBlockState(roofedAboard), earth, roofedAboard, 0.0, 1e9);
                int roofedStage = BlockWearStage.of(earth.getBlockState(roofedAboard));
                boolean ashoreWore = BlockWeather.weather(hull, earth, ashore, 0.0, 1e9);
                int ashoreStage = BlockWearStage.of(earth.getBlockState(ashore));
                int ashoreHeight = earth.getHeight(Heightmap.Types.MOTION_BLOCKING, ashore.getX(), ashore.getZ());
                // Then with the roof taken away, the same tick, so the vessel is where it was: its open hull block weathers one stage, the
                // one under its own block still does not.
                for (BlockPos at : BlockPos.betweenClosed(roofFrom, roofTo)) {
                    earth.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                int bareHeight = centre == null ? Integer.MAX_VALUE
                        : earth.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(centre.x), Mth.floor(centre.z));
                boolean openBareWore = BlockWeather.weather(earth.getBlockState(openAboard), earth, openAboard, 0.0, 1e9);
                int openBareStage = BlockWearStage.of(earth.getBlockState(openAboard));
                boolean roofedBareWore = BlockWeather.weather(earth.getBlockState(roofedAboard), earth, roofedAboard, 0.0, 1e9);
                int roofedBareStage = BlockWearStage.of(earth.getBlockState(roofedAboard));
                boolean drizzleOn = Config.EARTH_ACID_DRIZZLE.get();
                // Clean up first: a failed assert leaves nothing in the world for the next test.
                removeShip(server, earth, pos);
                earth.setBlock(ashore, Blocks.AIR.defaultBlockState(), 3);
                String seen = "the vessel's open hull block " + openAboard + " (plot column height " + plotHeight + ") is at " + centre
                        + " in the world, under a roof (world column height " + worldHeight + ", " + bareHeight + " without it); the control hull block at "
                        + ashore + " has column height " + ashoreHeight;
                if (!unrestored || !drizzleOn) {
                    helper.fail("the test needs an unrestored planet and Acid Drizzle on: " + unrestored + ", " + drizzleOn);
                } else if (centre == null || worldHeight <= centre.y || plotHeight > openAboard.getY() + 1 || bareHeight > Mth.floor(centre.y) + 1) {
                    helper.fail("the setup is not a vessel under a world roof, open in its plot column and in the world without the roof: " + seen);
                } else if (ashoreWore || ashoreStage != BlockWearStage.WHOLE) {
                    helper.fail("a world hull block under the roof weathered (stage " + ashoreStage + "), so the roof does not shelter anything: " + seen);
                } else if (openRoofedWore || openRoofedStage != BlockWearStage.WHOLE) {
                    helper.fail("the vessel's open hull block under the world roof weathered (stage " + openRoofedStage + "): the check read its own plot column, not "
                            + "where the vessel is: " + seen);
                } else if (roofedWore || roofedStage != BlockWearStage.WHOLE) {
                    helper.fail("a vessel hull block under a block of its own vessel weathered (stage " + roofedStage + "): " + seen);
                } else if (!openBareWore || openBareStage != BlockWearStage.WORN) {
                    helper.fail("the vessel's open hull block with no roof did not weather (stage " + openBareStage + "): " + seen);
                } else if (roofedBareWore || roofedBareStage != BlockWearStage.WHOLE) {
                    helper.fail("a vessel hull block under a block of its own vessel weathered with no world roof (stage " + roofedBareStage + "): " + seen);
                } else {
                    helper.succeed();
                }
            });
        });
    }

    /**
     * Block wear's weather under another vessel's hull (L169, 2026-11-30): a vessel of one hull block, and a hull block in the world beside
     * it, each weather a stage with nothing over them; then a second vessel, a stone plate, is assembled four blocks over both, so its
     * blocks stand in its own plot and the world's column over them is open again, and neither weathers further: a hull is a roof, as it
     * is for a body. Every value is read before anything is cleaned up.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockUnderAnotherVesselsHullIsShelteredByIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(138_000, 200, 3_008);
        BlockPos plate = pos.offset(1, 5, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        for (int dx : new int[] {-16, 0, 16}) {
            for (int dz : new int[] {-16, 0, 16}) {
                earth.setChunkForced((pos.getX() + dx) >> 4, (pos.getZ() + dz) >> 4, true);
            }
        }
        helper.runAfterDelay(10, () -> {
            prepare(server, earth, pos);
            BlockState hull = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
            BlockPos ashore = pos.east(3);
            earth.setBlock(pos, hull, 3);
            earth.setBlock(ashore, hull, 3);
            helper.runAfterDelay(10, () -> {
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, earth, 64, null);
                var ship = SubLevelAssemblyHelper.assembleBlocks(earth, pos, gathered.blocks(), gathered.boundingBox());
                if (ship == null) {
                    helper.fail("the hull block did not assemble: " + gathered.assemblyState());
                    return;
                }
                ship.setName("vr_test_" + pos.getX());
                var box = ship.getPlot().getBoundingBox();
                BlockPos aboard = null;
                for (BlockPos at : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)) {
                    if (earth.getBlockState(at).is(hull.getBlock())) {
                        aboard = at.immutable();
                    }
                }
                if (aboard == null) {
                    removeShip(server, earth, pos);
                    helper.fail("no hull block in the plot " + box);
                    return;
                }
                BlockPos onVessel = aboard;
                boolean unrestored = EarthRestoration.map(server).count() < Sectors.COUNT;
                boolean drizzleOn = Config.EARTH_ACID_DRIZZLE.get();
                // With nothing over them: each weathers one stage.
                boolean openWore = BlockWeather.weather(earth.getBlockState(onVessel), earth, onVessel, 0.0, 1e9);
                boolean ashoreOpenWore = BlockWeather.weather(earth.getBlockState(ashore), earth, ashore, 0.0, 1e9);
                // The plate, over both, made a vessel of its own a few ticks later.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 5, -1), pos.offset(4, 5, 1))) {
                    earth.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                }
                helper.runAfterDelay(3, () -> {
                    var roofBlocks = SubLevelAssemblyHelper.gatherConnectedBlocks(plate, earth, 64, null);
                    var roof = SubLevelAssemblyHelper.assembleBlocks(earth, plate, roofBlocks.blocks(), roofBlocks.boundingBox());
                    if (roof == null) {
                        removeShip(server, earth, pos);
                        helper.fail("the plate did not assemble: " + roofBlocks.assemblyState());
                        return;
                    }
                    roof.setName("vr_test_" + plate.getX());
                    // A new vessel is seen by a look up only once Sable has it in place, a few ticks under load: wait for that, not a number of ticks.
                    helper.startSequence()
                            .thenWaitUntil(() -> helper.assertTrue(hullOver(earth, onVessel) && hullOver(earth, ashore), "no look up sees the plate over the blocks yet"))
                            .thenExecute(() -> {
                                Vec3 centre = Ships.worldCentre(earth, onVessel);
                                int worldHeight = centre == null ? Integer.MAX_VALUE
                                        : earth.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(centre.x), Mth.floor(centre.z));
                                int ashoreHeight = earth.getHeight(Heightmap.Types.MOTION_BLOCKING, ashore.getX(), ashore.getZ());
                                var plateBox = roof.getPlot().getBoundingBox();
                                Vec3 plateAt = Ships.worldCentre(earth, new BlockPos((plateBox.minX() + plateBox.maxX()) / 2, (plateBox.minY() + plateBox.maxY()) / 2,
                                        (plateBox.minZ() + plateBox.maxZ()) / 2));
                                int openStage = BlockWearStage.of(earth.getBlockState(onVessel));
                                int ashoreOpenStage = BlockWearStage.of(earth.getBlockState(ashore));
                                boolean underWore = BlockWeather.weather(earth.getBlockState(onVessel), earth, onVessel, 0.0, 1e9);
                                boolean ashoreUnderWore = BlockWeather.weather(earth.getBlockState(ashore), earth, ashore, 0.0, 1e9);
                                int underStage = BlockWearStage.of(earth.getBlockState(onVessel));
                                int ashoreUnderStage = BlockWearStage.of(earth.getBlockState(ashore));
                                // Clean up first: a failed assert leaves nothing in the world for the next test.
                                removeShip(server, earth, plate);
                                removeShip(server, earth, pos);
                                earth.setBlock(ashore, Blocks.AIR.defaultBlockState(), 3);
                                String seen = "the vessel's hull block " + onVessel + " is at " + centre + " in the world (world column height " + worldHeight
                                        + "), the control at " + ashore + " (column height " + ashoreHeight + "), the plate's middle at " + plateAt;
                                if (!unrestored || !drizzleOn) {
                                    helper.fail("the test needs an unrestored planet and Acid Drizzle on: " + unrestored + ", " + drizzleOn);
                                } else if (!openWore || openStage != BlockWearStage.WORN || !ashoreOpenWore || ashoreOpenStage != BlockWearStage.WORN) {
                                    helper.fail("with nothing over them they did not weather a stage: the vessel's " + openStage + ", the control's " + ashoreOpenStage + "; " + seen);
                                } else if (centre == null || plateAt == null || worldHeight > Mth.floor(centre.y) + 1 || ashoreHeight > ashore.getY() + 1 || plateAt.y < centre.y + 2) {
                                    helper.fail("the setup is not two blocks open in the world's columns under a vessel over them: " + seen);
                                } else if (underWore || underStage != BlockWearStage.WORN) {
                                    helper.fail("the vessel's hull block under the other vessel weathered (stage " + underStage + "): " + seen);
                                } else if (ashoreUnderWore || ashoreUnderStage != BlockWearStage.WORN) {
                                    helper.fail("the world's hull block under the vessel weathered (stage " + ashoreUnderStage + "): " + seen);
                                } else {
                                    helper.succeed();
                                }
                            });
                });
            });
        });
    }

    /** Whether a look straight up in the world, from just over the block at {@code pos} (aboard or not), meets a vessel's or the world's block. */
    private static boolean hullOver(ServerLevel level, BlockPos pos) {
        Vec3 at = Ships.worldCentre(level, pos);
        if (at == null) {
            return false;
        }
        Vec3 from = at.add(0, 0.9, 0);
        return level.clip(new net.minecraft.world.level.ClipContext(from, new Vec3(at.x, level.getMaxBuildHeight(), at.z), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** How far a driven rover rolls along its wheels in {@link #SAMPLE_TICKS} at the least: at {@link #ROVER_RPM} it rolls about three. */
    private static final double ROVER_ROLLED = 2.0;
    /** How far it may stray across its wheels in that time. */
    private static final double ROVER_STRAYED = 0.5;
    /** Its motor's speed: slow, so it stays on its floor (at 64 it rolled 23 blocks in two seconds, 2026-11-16). */
    private static final int ROVER_RPM = 8;

    /**
     * Offroad's wheels drive a rover over Earth's ground ({@code n1116r-rover-walker}): the showcase's rover ({@link RoverExhibit}), four
     * Wheel Mounts facing out with a Tire put on each by a player's click, both axles turned by one creative motor, assembled into a vessel
     * standing on a stone floor. Built from Offroad's blocks and items by their ids alone: Offroad belongs to the Simulated Project, whose code we do not read.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aRoverDrivesOnEarth(GameTestHelper helper) {
        BlockPos pos = new BlockPos(124_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = earth(server);
        for (int dx : new int[] {-16, 0, 16}) {
            earth.setChunkForced((pos.getX() + dx) >> 4, pos.getZ() >> 4, true);
        }
        helper.runAfterDelay(5, () -> {
            prepare(server, earth, pos);
            List<String> log = new ArrayList<>();
            BlockPos floorFrom = pos.offset(-9, -2, -4), floorTo = pos.offset(9, -2, 4);
            for (BlockPos floor : BlockPos.betweenClosed(floorFrom, floorTo)) {
                earth.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The showcase's rover, built a block lower so its axles are at pos: its one motor turns both axles the same way through a row
            // of three cogwheels. With a motor per side, facing away from each other, the same speed on both turned it on the spot (2026-11-16).
            BlockPos anchor = pos.below(RoverExhibit.AXLE);
            for (Placed part : RoverExhibit.blocks()) {
                earth.setBlockAndUpdate(anchor.offset(part.at()), part.state());
            }
            BlockPos motor = anchor.offset(RoverExhibit.MOTOR);
            log.addAll(command(server, earth, pos, "data merge block " + motor.getX() + " " + motor.getY() + " " + motor.getZ() + " {ScrollValue:" + ROVER_RPM + "}"));
            List<BlockPos> mounts = RoverExhibit.MOUNTS.stream().map(anchor::offset).toList();
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, x + 0.5, y + 3, z + 0.5);
            RoverExhibit.putTiresOn(earth, anchor, player);
            TestPlayers.remove(player);
            helper.runAfterDelay(10, () -> {
                for (BlockPos mount : mounts) {
                    log.add("mount " + mount + " " + kinetics(earth, List.of(mount)) + " nbt " + command(server, earth, pos, "data get block " + mount.getX() + " " + mount.getY() + " " + mount.getZ()));
                }
                log.addAll(command(server, earth, pos, "sable assemble connected " + x + " " + y + " " + z));
                watch(helper, server, earth, pos, log, () -> shipKinetics(earth, pos) + command(server, earth, pos, "sable info " + shipSelector(pos)), (first, second, state) -> {
                    for (BlockPos floor : BlockPos.betweenClosed(floorFrom, floorTo)) {
                        earth.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    double rolled = Math.abs(second.x - first.x);
                    double strayed = Math.abs(second.z - first.z);
                    if (rolled < ROVER_ROLLED) {
                        helper.fail("the rover rolled " + String.format("%.2f", rolled) + " blocks, from " + first + " to " + second
                                + "; " + state + "; setup: " + log);
                    } else if (strayed > ROVER_STRAYED) {
                        helper.fail("the rover strayed " + String.format("%.2f", strayed) + " blocks across its wheels, from " + first + " to " + second + "; " + state);
                    } else if (second.y < floorFrom.getY() + 1) {
                        helper.fail("the rover fell through the floor, to " + second + "; " + state);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    /** The Create speed of the kinetic blocks at {@code positions}, for a failure message. */
    private static String kinetics(ServerLevel level, List<BlockPos> positions) {
        StringBuilder out = new StringBuilder();
        for (BlockPos p : positions) {
            if (level.getBlockEntity(p) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic) {
                out.append(level.getBlockState(p).getBlock().getClass().getSimpleName()).append('@').append(p).append(" speed ").append(kinetic.getSpeed());
                try {
                    var active = kinetic.getClass().getMethod("isActive");
                    out.append(" active ").append(active.invoke(kinetic));
                } catch (ReflectiveOperationException ignored) {
                    // not a propeller
                }
                out.append("; ");
            }
        }
        return out.toString();
    }

    /** The kinetic blocks of the test ship named after {@code pos}, with their speeds. */
    private static String shipKinetics(ServerLevel earth, BlockPos pos) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getAllSubLevels()) {
            if (("vr_test_" + pos.getX()).equals(ship.getName())) {
                List<BlockPos> blocks = new ArrayList<>();
                com.voidreclaimer.ship.Ships.blocksOf(earth, ship).forEach(blocks::add);
                return kinetics(earth, blocks);
            }
        }
        return "no ship";
    }

    /** What the test ship's Chemical Thruster reports: rpm, throttle, force and fuel, for a failure message. */
    private static String thrusterState(ServerLevel earth, BlockPos pos) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getAllSubLevels()) {
            if (!("vr_test_" + pos.getX()).equals(ship.getName())) {
                continue;
            }
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(earth, ship)) {
                if (earth.getBlockEntity(p) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity thruster) {
                    return "rpm " + thruster.getSpeed() + ", throttle " + thruster.throttle() + ", force " + thruster.force()
                            + ", fuel " + thruster.tank().getFluidAmount() + ", at " + p;
                }
            }
            return "no thruster on the ship";
        }
        return "no ship";
    }

    private static ServerLevel earth(MinecraftServer server) {
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        if (earth == null) {
            throw new IllegalStateException("ruined_earth is not loaded");
        }
        return earth;
    }

    /** Clears the area, and once per run every ship left over Earth by an earlier run. */
    private static void prepare(MinecraftServer server, ServerLevel earth, BlockPos pos) {
        if (EARLIER_RUNS_CLEARED.compareAndSet(false, true)) {
            command(server, earth, pos, "sable remove @e");
        }
        clearArea(server, earth, pos);
    }

    @FunctionalInterface
    private interface Watched {
        void accept(Vec3 first, Vec3 second, String state);
    }

    /**
     * Names the ship, reads where it is after settling and again {@link #SAMPLE_TICKS} later, reads {@code state} (for
     * the failure message) while the ship still exists, and removes it.
     */
    private static void watch(GameTestHelper helper, MinecraftServer server, ServerLevel earth, BlockPos pos, List<String> log,
                              java.util.function.Supplier<String> state, Watched then) {
        helper.runAfterDelay(1, () -> {
            nameShip(server, earth, pos);
            whenAboardTicksAsBuilt(helper, earth, pos, SETTLE_TICKS, () -> {
                Vec3 first = shipPosition(server, earth, pos);
                helper.runAfterDelay(SAMPLE_TICKS, () -> {
                    Vec3 second = shipPosition(server, earth, pos);
                    String seen = state.get() + "; " + command(server, earth, pos, "sable info " + shipSelector(pos)).stream()
                            .filter(line -> line.contains("Mass")).toList();
                    removeShip(server, earth, pos);
                    if (first == null || second == null) {
                        helper.fail("lost the ship of " + pos + ": " + first + ", " + second + "; setup: " + log);
                        return;
                    }
                    then.accept(first, second, seen);
                });
            });
        });
    }

    /**
     * As {@code AeronauticsGameTests.whenAboardTicks}, with the ship back where it was built and at rest first: gravity doesn't wait for a ship's
     * blocks, and the air thickens on the way down, so a late start would measure a lower, faster ship.
     */
    private static void whenAboardTicksAsBuilt(GameTestHelper helper, ServerLevel earth, BlockPos pos, int ticks, Runnable then) {
        var ship = AeronauticsGameTests.shipNamed(earth, pos);
        var at = ship == null ? null : new org.joml.Vector3d(ship.logicalPose().position());
        var facing = ship == null ? null : new org.joml.Quaterniond(ship.logicalPose().orientation());
        AeronauticsGameTests.whenAboardTicks(helper, earth, pos, 0, () -> {
            if (ship != null) {
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                body.addLinearAndAngularVelocity(body.getLinearVelocity(new org.joml.Vector3d()).negate(), body.getAngularVelocity(new org.joml.Vector3d()).negate());
                body.teleport(at, facing);
            }
            helper.runAfterDelay(ticks, then);
        });
    }

    private static Vec3 linearVelocity(List<String> info) {
        for (String line : info) {
            Matcher m = LINEAR.matcher(line);
            if (m.find()) {
                return new Vec3(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)), Double.parseDouble(m.group(3)));
            }
        }
        return null;
    }
}
