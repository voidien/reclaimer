package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WarmRuns;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.gametest.cc.CCRealComputerGameTests;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create Aeronautics / Sable inside deep space. Separate from the main GameTests: run with
 * {@code ./gradlew runGameTestAeronautics} (its own namespace {@value #NAMESPACE}), so an upstream problem shows up
 * as its own CI job.
 *
 * <p>Sub-levels are spawned and read through Sable's own commands. The world is cleared of ships once per run: a thruster
 * ship saved by an earlier run keeps flying when the world loads.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class AeronauticsGameTests {
    public static final String NAMESPACE = VoidReclaimer.MOD_ID + "_aero";

    private static final Pattern POSITION = Pattern.compile("Position: (-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)");
    private static final int WATCH_TICKS = 100;
    /** A sub-level that sits still reads within this many blocks of where it started. */
    private static final double STILL = 1.0;
    private static final Pattern ANGULAR = Pattern.compile("Angular Velocity: (\\S+) (\\S+) (\\S+)");
    private static final double TURNING = 0.05;
    /** A held ship is this slow (blocks per second) and this still (radians per second) after the holds have worked. */
    private static final double STOPPED = 0.6;
    /** How long the holds get to stop the shoved ship: 8 s. */
    private static final int HOLD_TICKS = 160;
    /** How long a turn test steers before it reads where the ship points. */
    private static final int TURN_TICKS = 60;
    /** Too few ticks for a ship to reach the mouse's rate: its spin is still building. */
    private static final int BUILDING_TICKS = 8;
    private static final String[] lastReadout = {""};
    private static final double STOPPED_SPIN = 0.15;
    private static final int SETTLE_TICKS = 10;
    private static final int SAMPLE_TICKS = 40;
    /** A pushed ship travels at least this far in {@link #SAMPLE_TICKS}. */
    private static final double PUSHED = 3.0;

    static {
        // The Helm speed cap the helm_cap batch put aside, which its @AfterBatch hook puts back pass or fail: a warm run starts with none
        // put aside, as a cold server does.
        WarmRuns.onBegin(() -> capBefore = Double.NaN);
    }

    private AeronauticsGameTests() {}

    /** The tag names these blocks without knowing they exist, so a rename in Simulated would quietly leave a constraint breakable. */
    @GameTest(template = "empty")
    public static void constraintBlocksCantBeBrokenByAHit(GameTestHelper helper) {
        for (String block : com.voidreclaimer.body.CrashRules.HOLDS_A_CONSTRAINT) {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", block);
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id), "no block " + id);
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id).defaultBlockState().is(com.voidreclaimer.registry.ModBlocks.CRASH_PROOF), id + " can be broken");
        }
        helper.succeed();
    }

    /**
     * CC events, PR 6: a computer listening to a Helm hears its own ship's events and no other ship's: a hit from either side with this
     * ship's share, a crash once a tick, coming to rest, and coming back. The events are posted here as the ship layer posts them, so no
     * collision has to be staged; what each says is the ship layer's own tests' business.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aListeningComputerHearsItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(197_200, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            for (int z = 0; z <= 1; z++) {
                space.setBlock(pos.south(z), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            // The hull's last block wears (block wear), so a crash can wear it rather than break it.
            space.setBlock(pos.south(2), com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
            space.setBlock(pos.above(), com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3);
            helper.runAfterDelay(10, () -> {
                var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 64, null);
                var ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "it did not assemble: " + gathered.assemblyState());
                ship.setName("vr_test_" + pos.getX());
                BlockPos helm = null;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity) {
                        helm = at.immutable();
                    }
                }
                // The Helm stands on the first block of the hull, and assembly turns nothing.
                BlockPos hull = helm != null && space.getBlockState(helm.below()).is(net.minecraft.world.level.block.Blocks.IRON_BLOCK) ? helm.below() : null;
                // The hull's last block, two along from its first, is the one that wears.
                BlockPos wearing = hull != null && com.voidreclaimer.api.blockwear.BlockWearStage.wears(space.getBlockState(hull.south(2))) ? hull.south(2) : null;
                helper.assertTrue(helm != null && hull != null && wearing != null, "the ship has no Helm, hull or block that wears: " + helm + ", " + hull + ", " + wearing);
                // A Helm in the world, on no ship, with a computer listening: it hears nothing of any ship.
                BlockPos ashore = pos.east(8);
                space.setBlock(ashore, com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3);
                var aboard = new CCPeripheralGameTests.TestComputer("back");
                var onShore = new CCPeripheralGameTests.TestComputer("left");
                java.util.UUID id = ship.getUniqueId();
                java.util.UUID stranger = java.util.UUID.randomUUID();
                var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                try {
                    CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(space, helm);
                    helper.assertTrue(Boolean.TRUE.equals(lookup.call(aboard, "listen")[0]) && Boolean.FALSE.equals(lookup.call(aboard, "listen")[0]), "listen() answered wrongly");
                    helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(space, ashore).call(onShore, "listen")[0]), "the Helm ashore would not listen");

                    bus.post(new com.voidreclaimer.api.event.ShipRestedEvent(space, stranger, Vec3.ZERO, Vec3.ZERO));
                    helper.assertTrue(aboard.events.isEmpty(), "another ship's rest was told: " + CCPeripheralGameTests.describe(aboard));
                    bus.post(new com.voidreclaimer.api.event.ShipRestedEvent(space, id, Vec3.ZERO, Vec3.ZERO));
                    var resume = new com.voidreclaimer.api.event.ShipResumeEvent(space, id, Vec3.ZERO, Vec3.ZERO);
                    resume.setCanceled(true);
                    bus.post(resume);
                    helper.assertTrue(aboard.events.size() == 1, "after a rest and a cancelled return: " + CCPeripheralGameTests.describe(aboard));
                    bus.post(new com.voidreclaimer.api.event.ShipResumeEvent(space, id, Vec3.ZERO, Vec3.ZERO));
                    // Against the world it takes the whole stop; hit by a heavier ship that takes a quarter, it takes the rest.
                    bus.post(new com.voidreclaimer.api.event.ShipHitEvent(space, id, null, Vec3.atCenterOf(pos), new Vec3(1, 0, 0), 3.0, 10.0, Double.POSITIVE_INFINITY, 1.0));
                    bus.post(new com.voidreclaimer.api.event.ShipHitEvent(space, stranger, id, Vec3.atCenterOf(pos), new Vec3(1, 0, 0), 4.0, 30.0, 10.0, 0.25));
                    bus.post(new com.voidreclaimer.api.event.ShipHitEvent(space, stranger, null, Vec3.atCenterOf(pos), new Vec3(1, 0, 0), 9.0, 30.0, Double.POSITIVE_INFINITY, 1.0));
                    // Three blocks of one hit in one tick are one event, told as the tick ends; a block that an addon keeps is none; a block of the world is nobody's.
                    var kept = new com.voidreclaimer.api.event.ShipCrashEvent(space, hull, 7.0);
                    kept.setCanceled(true);
                    bus.post(kept);
                    bus.post(new com.voidreclaimer.api.event.ShipCrashEvent(space, hull, 5.0));
                    bus.post(new com.voidreclaimer.api.event.ShipCrashEvent(space, helm, 6.0));
                    bus.post(new com.voidreclaimer.api.event.ShipCrashEvent(space, ashore, 8.0));
                    // Of them, the block that wears wears one stage and stays: one worn (n1117k-crash-worn-count). Its wear asked past
                    // failing would break it, a wear an addon cancels leaves it, and a storm's wear is no crash's: none of those count.
                    bus.post(new com.voidreclaimer.api.event.ShipCrashEvent(space, wearing, 5.5));
                    var wearState = space.getBlockState(wearing);
                    var crashWear = com.voidreclaimer.api.blockwear.BlockWearStage.CRASH;
                    bus.post(new com.voidreclaimer.api.event.BlockWearEvent(space, wearing, wearState, crashWear, 4));
                    var cancelledWear = new com.voidreclaimer.api.event.BlockWearEvent(space, wearing, wearState, crashWear, 1);
                    cancelledWear.setCanceled(true);
                    bus.post(cancelledWear);
                    bus.post(new com.voidreclaimer.api.event.BlockWearEvent(space, wearing, wearState, com.voidreclaimer.api.blockwear.BlockWearStage.WEATHER, 1));
                    bus.post(new com.voidreclaimer.api.event.BlockWearEvent(space, wearing, wearState, crashWear, 1));

                    String heard = CCPeripheralGameTests.describe(aboard);
                    helper.assertTrue(aboard.events.size() == 4, "the Helm's computer got " + heard);
                    helper.assertTrue(reads(aboard.events.get(0), "vr_ship_rested") && reads(aboard.events.get(1), "vr_ship_resumed")
                            && reads(aboard.events.get(2), "vr_ship_hit", 3.0, 1.0) && reads(aboard.events.get(3), "vr_ship_hit", 4.0, 0.75)
                            , "the events read " + heard);
                    helper.assertTrue(com.voidreclaimer.compat.cc.CCEventBridge.SHIP_HIT.equals(aboard.events.get(2)[0]) && "vr_ship_crash".equals(com.voidreclaimer.compat.cc.CCEventBridge.SHIP_CRASH)
                            && com.voidreclaimer.compat.cc.CCEventBridge.SHIP_RESTED.equals(aboard.events.get(0)[0]) && com.voidreclaimer.compat.cc.CCEventBridge.SHIP_RESUMED.equals(aboard.events.get(1)[0]), "the names changed");
                    helper.assertTrue(onShore.events.isEmpty(), "a Helm on no ship heard " + CCPeripheralGameTests.describe(onShore));
                    helper.assertTrue(Boolean.TRUE.equals(lookup.call(aboard, "stopListening")[0]), "stopListening() did not answer true");
                    bus.post(new com.voidreclaimer.api.event.ShipRestedEvent(space, id, Vec3.ZERO, Vec3.ZERO));
                    helper.assertTrue(aboard.events.size() == 4, "it heard on after it stopped listening");
                    // As this tick ends the crash is told, once, with the first block's speed, the three blocks counted and the one worn;
                    // a later tick's crash is told again, with its own counts.
                    @SuppressWarnings("unchecked")
                    List<Object[]>[] first = new List[1];
                    BlockPos helmAt = helm;
                    BlockPos hullAt = hull;
                    lookup.call(aboard, "listen");
                    helper.runAfterDelay(2, () -> {
                        first[0] = List.copyOf(aboard.events);
                        bus.post(new com.voidreclaimer.api.event.ShipCrashEvent(space, hullAt, 2.5));
                    });
                    helper.runAfterDelay(4, () -> {
                        boolean once = first[0].size() == 5 && reads(first[0].get(4), "vr_ship_crash", 5.0, 3, 1);
                        boolean again = aboard.events.size() == 6 && reads(aboard.events.get(5), "vr_ship_crash", 2.5, 1, 0);
                        String onShoreHeard = CCPeripheralGameTests.describe(onShore);
                        boolean quiet = onShore.events.isEmpty();
                        com.voidreclaimer.compat.cc.ListeningComputers.stop(space, helmAt, aboard);
                        com.voidreclaimer.compat.cc.ListeningComputers.stop(space, ashore, onShore);
                        space.setBlock(ashore, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        removeShip(server, space, pos);
                        helper.assertTrue(once, "the crash of three blocks in one tick, one worn, read " + CCPeripheralGameTests.describe(aboard));
                        helper.assertTrue(again, "a later tick's crash read " + CCPeripheralGameTests.describe(aboard));
                        helper.assertTrue(quiet, "a Helm on no ship heard " + onShoreHeard);
                        helper.succeed();
                    });
                } catch (dan200.computercraft.api.lua.LuaException | RuntimeException e) {
                    space.setBlock(ashore, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    removeShip(server, space, pos);
                    throw e instanceof RuntimeException thrown ? thrown : new IllegalStateException("Lua error: " + e.getMessage());
                }
            });
        });
    }

    /**
     * The table {@code getAutopilot} gave, without its {@code serial}, {@code vessel} and {@code phase}: the tests that print it pin the command and
     * its numbers, not the number (the serial has a test of its own, {@link #aCommandHasANumberAndItsEndSaysWhoCausedIt}; the vessel and the phase
     * are read by the tests of the matching and the docking).
     */
    private static java.util.Map<String, Object> unnumbered(@javax.annotation.Nullable java.util.Map<String, Object> autopilot) {
        if (autopilot == null) {
            return null;
        }
        java.util.Map<String, Object> out = new java.util.LinkedHashMap<>(autopilot);
        out.remove("serial");
        out.remove("vessel");
        out.remove("phase");
        out.remove("reached");
        return out;
    }

    /** An event {@code vr_autopilot_done} as the computer {@code back} heard it: the command, how it ended, then its number and whether the script caused it. */
    private static boolean readsEnd(Object[] event, String command, String reason) {
        return event.length == 6 && "vr_autopilot_done".equals(event[0]) && "back".equals(event[1]) && command.equals(event[2]) && reason.equals(event[3])
                && event[4] instanceof Number number && number.doubleValue() >= 1 && event[5] instanceof Boolean;
    }

    /** Whether a CC event is {@code name}, from the side "back", with exactly {@code values}. */
    private static boolean reads(Object[] event, String name, Object... values) {
        if (event.length != values.length + 2 || !name.equals(event[0]) || !"back".equals(event[1])) {
            return false;
        }
        for (int i = 0; i < values.length; i++) {
            if (!values[i].equals(event[i + 2])) {
                return false;
            }
        }
        return true;
    }

    /** The search finds a long ship's far end: it used to stop 8 chunks from the plot's centre, where a Helm lost its seat at a portal and a thruster went dark. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLongShipsFarEndIsFound(GameTestHelper helper) {
        BlockPos pos = new BlockPos(194_400, 200, 3_000);
        int length = 320;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunk = 0; chunk <= (length >> 4) + 1; chunk++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunk, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            for (int z = 0; z <= length; z++) {
                space.setBlock(pos.south(z), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            space.setBlock(pos.south(length).above(), com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3);
            helper.runAfterDelay(10, () -> {
                var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, length * 2, null);
                var ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "it did not assemble: " + gathered.assemblyState());
                ship.setName("vr_test_" + pos.getX());
                List<BlockPos> found = new ArrayList<>();
                com.voidreclaimer.ship.Ships.blocksOf(space, ship).forEach(found::add);
                helper.assertTrue(found.stream().anyMatch(at -> space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity),
                        "no Helm in " + found + ", " + new net.minecraft.world.level.ChunkPos(ship.getPlot().getCenterBlock()) + " the plot's centre");
                removeShip(server, space, pos);
                helper.succeed();
            });
        });
    }

    /** The shipped dimension_physics file keeps a platform from falling in deep space. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void platformStaysPutInDeepSpace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(78_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            List<String> spawn = command(server, space, pos, "sable spawn platform 2 minecraft:stone");
            helper.runAfterDelay(1, () -> {
                nameShip(server, space, pos);
                helper.runAfterDelay(WATCH_TICKS, () -> finish(helper, server, space, pos, spawn));
            });
        });
    }

    /** Aeronautics propellers need air: in vacuum a ship with a running propeller must not move. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void propellerGivesNoThrustInVacuum(GameTestHelper helper) {
        BlockPos pos = new BlockPos(79_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            log.addAll(command(server, space, pos, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone"));
            log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " create:creative_motor[facing=up]"));
            log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 2) + " " + z + " aeronautics:andesite_propeller[facing=up]"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                coasts(helper, server, space, pos, log);
            });
        });
    }

    /**
     * Names the new ship, then calls {@code then} with its positions {@value #SETTLE_TICKS} and {@value #SETTLE_TICKS} +
     * {@value #SAMPLE_TICKS} ticks later, and removes it.
     */
    private static void watch(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, List<String> log,
                              java.util.function.BiConsumer<Vec3, Vec3> then) {
        helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                Vec3 first = shipPosition(server, space, pos);
                helper.runAfterDelay(SAMPLE_TICKS, () -> {
                    Vec3 second = shipPosition(server, space, pos);
                    log.add("at the end: " + thrusterState(server, space, pos));
                    removeShip(server, space, pos);
                    if (first == null || second == null) {
                        helper.fail("lost the ship of " + pos + ": " + first + ", " + second + "; setup: " + log);
                        return;
                    }
                    then.accept(first, second);
                });
            });
        });
    }

    private static void coasts(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, List<String> log) {
        watch(helper, server, space, pos, log, (first, second) -> {
            if (first.distanceTo(second) > STILL) {
                helper.fail("something moved the ship from " + first + " to " + second + "; setup: " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * A small balanced ship: a Chemical Thruster with its nozzle east, so it pushes west, a creative motor turning its back,
     * and a redstone block as the throttle. Then it is assembled into a Sable sub-level.
     */
    private static void thrusterShip(GameTestHelper helper, BlockPos pos, boolean fuelled, boolean powered, java.util.function.Consumer<List<String>> then) {
        Object[] placed = new Object[1];
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            thrusterHull(server, space, pos, fuelled, powered, log);
            placed[0] = space.getBlockEntity(pos);
            helper.runAfterDelay(10, () -> {
                if (space.getBlockEntity(pos) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity before) {
                    log.add("before assembly: fuel " + before.tank().getFluidAmount() + " same entity " + (before == placed[0]));
                } else {
                    log.add("before assembly: no thruster at " + pos);
                }
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                log.add("just after assembly: " + thrusterState(server, space, pos));
                then.accept(log);
            });
        });
    }

    /** The blocks of the {@link #thrusterShip} ship, not yet assembled. */
    private static void thrusterHull(MinecraftServer server, ServerLevel space, BlockPos pos, boolean fuelled, boolean powered, List<String> log) {
        clearArea(server, space, pos);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        cross(server, space, pos, powered, log);
        log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + z + " create:creative_motor[facing=east]"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:chemical_thruster[facing=east]"));
        if (fuelled) {
            var thruster = (com.voidreclaimer.ship.ChemicalThrusterBlockEntity) space.getBlockEntity(pos);
            int filled = thruster.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(
                    com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), 4000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            log.add("filled " + filled);
        }
    }

    /** A cross of blocks around a thruster, redstone on top if it is powered: the force goes close to the centre of mass. */
    public static void cross(MinecraftServer server, ServerLevel space, BlockPos pos, boolean powered, List<String> log) {
        for (BlockPos arm : List.of(pos.north(), pos.south(), pos.below())) {
            log.addAll(command(server, space, pos, "setblock " + arm.getX() + " " + arm.getY() + " " + arm.getZ() + " minecraft:stone"));
        }
        BlockPos top = pos.above();
        log.addAll(command(server, space, pos, "setblock " + top.getX() + " " + top.getY() + " " + top.getZ() + " "
                + (powered ? "minecraft:redstone_block" : "minecraft:stone")));
    }

    /** The same ship with an electric thruster, nozzle east: no motor, and a charged buffer instead of fuel. */
    private static void electricShip(GameTestHelper helper, BlockPos pos, String thrusterBlock, boolean charged, java.util.function.Consumer<List<String>> then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced((pos.getX() >> 4) - chunks, pos.getZ() >> 4, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            List<String> log = new ArrayList<>();
            cross(server, space, pos, true, log);
            log.addAll(command(server, space, pos, "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + thrusterBlock + "[facing=east]"));
            if (charged) {
                var thruster = (com.voidreclaimer.ship.ElectricThrusterBlockEntity) space.getBlockEntity(pos);
                log.add("charged " + thruster.energy().receiveEnergy(8000, false));
            }
            Object placed = space.getBlockEntity(pos);
            helper.runAfterDelay(10, () -> {
                if (space.getBlockEntity(pos) instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity before) {
                    log.add("before assembly: energy " + before.storedEnergy() + " same entity " + (before == placed));
                } else {
                    log.add("before assembly: no thruster at " + pos);
                }
                log.addAll(command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
                log.add("just after assembly: " + thrusterState(server, space, pos));
                then.accept(log);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anIonThrusterPushesItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(83_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        electricShip(helper, pos, "void_reclaimer:ion_thruster", true, log -> watch(helper, server, space, pos, log, (first, second) -> {
            double west = first.x - second.x;
            if (west < PUSHED) {
                helper.fail("the ship moved " + String.format("%.2f", west) + " blocks west, from " + first + " to " + second + "; setup: " + log);
            } else {
                helper.succeed();
            }
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anIonThrusterWithoutEnergyDoesNotPush(GameTestHelper helper) {
        BlockPos pos = new BlockPos(84_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        electricShip(helper, pos, "void_reclaimer:ion_thruster", false, log -> coasts(helper, server, space, pos, log));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anRcsThrusterPushesItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(85_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        electricShip(helper, pos, "void_reclaimer:rcs_thruster", true, log -> watch(helper, server, space, pos, log, (first, second) -> {
            double west = first.x - second.x;
            if (west < PUSHED) {
                helper.fail("the ship moved " + String.format("%.2f", west) + " blocks west, from " + first + " to " + second + "; setup: " + log);
            } else {
                helper.succeed();
            }
        }));
    }

    /** What RCS is for: a jet at the end of a long ship, firing across it, starts the ship turning. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anOffCentreRcsThrusterTurnsItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(86_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            List<String> log = new ArrayList<>();
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            log.addAll(command(server, space, pos, "fill " + (x + 1) + " " + y + " " + z + " " + (x + 8) + " " + y + " " + z + " minecraft:stone"));
            log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:rcs_thruster[facing=up]"));
            log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + z + " minecraft:redstone_block"));
            var thruster = (com.voidreclaimer.ship.ElectricThrusterBlockEntity) space.getBlockEntity(pos);
            log.add("charged " + thruster.energy().receiveEnergy(2000, false));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    whenAboardTicks(helper, space, pos, SAMPLE_TICKS, () -> {
                        List<String> info = command(server, space, pos, "sable info " + shipSelector(pos));
                        double spin = angularSpeed(info);
                        removeShip(server, space, pos);
                        if (spin < TURNING) {
                            helper.fail("the ship did not turn: angular speed " + spin + "; info: " + info);
                        } else {
                            helper.succeed();
                        }
                    });
                });
            });
        });
    }

    private static double angularSpeed(List<String> info) {
        for (String line : info) {
            Matcher m = ANGULAR.matcher(line);
            if (m.find()) {
                return Math.sqrt(Math.pow(Double.parseDouble(m.group(1)), 2) + Math.pow(Double.parseDouble(m.group(2)), 2)
                        + Math.pow(Double.parseDouble(m.group(3)), 2));
            }
        }
        return 0.0;
    }

    /** The blocks of a Helm ship, fuelled and charged, not yet assembled. */
    private static void helmHull(MinecraftServer server, ServerLevel space, BlockPos pos, List<String> log) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        // Keel from the bow (z-3) to the stern (z+2); the Helm in the middle, on top of the keel.
        // Keel from the bow (z-3) to the stern; the Helm on top in the middle; the motor on the keel feeds the
        // stern thruster from its back (a south-facing nozzle takes its shaft from the north).
        log.addAll(command(server, space, pos, "fill " + x + " " + y + " " + (z - 3) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " create:creative_motor[facing=south]"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + (z + 3) + " void_reclaimer:chemical_thruster[facing=south]"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + (z - 4) + " void_reclaimer:rcs_thruster[facing=west]"));
        var main = (com.voidreclaimer.ship.ChemicalThrusterBlockEntity) space.getBlockEntity(new BlockPos(x, y, z + 3));
        main.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), 4000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var jet = (com.voidreclaimer.ship.ElectricThrusterBlockEntity) space.getBlockEntity(new BlockPos(x, y, z - 4));
        jet.energy().receiveEnergy(2000, false);
    }

    /**
     * A ship with a Helm facing north, a Chemical Thruster at the stern (nozzle south, so it pushes north) and an RCS jet at
     * the bow engineLeft east (yaw). No redstone anywhere: only the pilot's keys open throttles.
     */
    public static void helmShip(GameTestHelper helper, BlockPos pos, java.util.function.Consumer<List<String>> then) {
        helmShip(helper, pos, false, then);
    }

    /**
     * {@link #helmShip}, the Helm in a closed nook if {@code nook}: one block wide, open from the Helm's block to three blocks up, walled on
     * all eight sides and roofed four blocks over the keel, so a Mech getting up has no room on the base and none beside the chair.
     */
    private static void helmShip(GameTestHelper helper, BlockPos pos, boolean nook, java.util.function.Consumer<List<String>> then) {
        helmShip(helper, pos, nook, log -> {}, then);
    }

    /** {@link #helmShip}, with {@code more} setting blocks of its own on the hull (and adding to the log) before it is assembled. */
    static void helmShip(GameTestHelper helper, BlockPos pos, boolean nook, java.util.function.Consumer<List<String>> more,
                                 java.util.function.Consumer<List<String>> then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) - chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            helmHull(server, space, pos, log);
            more.accept(log);
            if (nook) {
                log.addAll(command(server, space, pos, "fill " + (x - 1) + " " + (y + 1) + " " + (z - 1) + " " + (x + 1) + " " + (y + 3) + " " + (z + 1)
                        + " minecraft:stone keep"));
                log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 3) + " " + z + " minecraft:air"));
                log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 4) + " " + z + " minecraft:stone"));
            }
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                then.accept(log);
            });
        });
    }

    /**
     * Seats a fresh survival player at the Helm of this test's own ship (named after {@code pos}) and gives them the keys
     * held. After assembly the Helm lives in the ship's plot, so it is found by scanning that ship's block entities; the
     * pilot stands where the Helm is in the world.
     */
    public static ServerPlayer pilot(GameTestHelper helper, ServerLevel space, BlockPos pos, com.voidreclaimer.ship.PilotInput keys) {
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = null;
        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (("vr_test_" + pos.getX()).equals(sub.getName())) {
                ship = sub;
            }
        }
        helper.assertTrue(ship != null, "no ship named vr_test_" + pos.getX());
        BlockPos helmPos = null;
        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity) {
                helmPos = p;
            }
        }
        helper.assertTrue(helmPos != null, "no Helm on ship vr_test_" + pos.getX());
        var helm = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(helmPos);
        Vec3 where = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
        ServerPlayer current = space.getServer().getPlayerList().getPlayer(player.getUUID());
        player = current != null ? current : player;
        helper.assertTrue(helm.seat(player), "the pilot could not sit at " + helmPos + " (player at " + player.position() + ")");
        // A cross-dimension teleport can hand the server a fresh ServerPlayer object for the same player: compare by id.
        if (helm.pilot() == null || !helm.pilot().getUUID().equals(player.getUUID())) {
            var seats = space.getEntities(com.voidreclaimer.registry.ModEntities.HELM_SEAT.get(), e -> true).stream()
                    .map(e -> e.position() + "->" + ((com.voidreclaimer.ship.HelmSeat) e).helmPos() + " carrying " + e.getPassengers()).toList();
            var vehicle = player.getVehicle();
            helper.fail("the Helm does not see its pilot: " + helm.pilot() + "; entityTicking " + space.isPositionEntityTicking(BlockPos.containing(where))
                    + ", chunk " + space.getChunkSource().hasChunk(BlockPos.containing(where).getX() >> 4, BlockPos.containing(where).getZ() >> 4)
                    + ", byUuid " + (vehicle == null ? "none" : space.getEntity(vehicle.getUUID())) + ", removed " + (vehicle != null && vehicle.isRemoved())
                    + "; helm at " + helmPos + " in world at " + where + ", ship " + ship
                    + " plot " + ship.getPlot().getChunkMin() + ".." + ship.getPlot().getChunkMax() + ", player at " + player.position()
                    + " riding " + player.getVehicle() + ", seats " + seats);
        }
        player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, keys);
        return player;
    }

    /** The Helm of this test's own ship (named after {@code pos}), wherever its plot put it. */
    public static com.voidreclaimer.ship.HelmBlockEntity helmOf(GameTestHelper helper, ServerLevel space, BlockPos pos) {
        var ship = shipNamed(space, pos);
        helper.assertTrue(ship != null, "no ship named vr_test_" + pos.getX());
        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                return helm;
            }
        }
        helper.fail("no Helm on ship vr_test_" + pos.getX());
        return null;
    }

    /** The stern engine of {@link #helmShip}'s ship: the one thruster that pushes it ahead. */
    private static com.voidreclaimer.ship.ChemicalThrusterBlockEntity sternEngine(GameTestHelper helper, ServerLevel space, BlockPos pos) {
        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, shipNamed(space, pos))) {
            if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity engine) {
                return engine;
            }
        }
        helper.fail("no stern engine on ship vr_test_" + pos.getX());
        return null;
    }

    /** A script's {@code setInput}, as a computer's call reaches the Helm's peripheral. */
    private static void scriptInput(GameTestHelper helper, com.voidreclaimer.ship.HelmBlockEntity helm, CCPeripheralGameTests.TestComputer computer,
                                    double surge, double sway, double heave, double roll, double pitch, double yaw) {
        try {
            new com.voidreclaimer.compat.cc.HelmPeripheral().setInput(helm, computer, surge, sway, heave, roll, pitch, yaw);
        } catch (dan200.computercraft.api.lua.LuaException e) {
            helper.fail("setInput refused: " + e.getMessage());
        }
    }

    /**
     * CC item 2, PR B: a computer flies an empty Helm. Half of surge opens the stern engine about half way, all of it moves the ship
     * ahead as a pilot's W does, and the Helm answers who flies: the last computer to set input, until it lets go. Not a number is
     * refused.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aScriptAtTheHelmFliesTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(342_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        var other = new CCPeripheralGameTests.TestComputer("left");
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                var engine = sternEngine(helper, space, pos);
                helper.assertTrue(peripheral.getInput(helm) == null && !peripheral.hasControl(helm, computer), "an untouched Helm has a script: " + peripheral.getInput(helm));
                helper.assertTrue(engine.throttle() == 0.0, "the engine runs with nobody at the Helm: " + engine.throttle());
                scriptInput(helper, helm, computer, 0.5, 0, 0, 0, 0, 0);
                helper.runAfterDelay(3, () -> {
                    double half = engine.throttle();
                    helper.assertTrue(half > 0.3 && half < 0.7, "half of surge opened the stern engine to " + half);
                    helper.assertTrue(peripheral.hasControl(helm, computer) && !peripheral.hasControl(helm, other), "the script is not said to fly");
                    // Beyond the range is held to it.
                    scriptInput(helper, helm, computer, 7, 0, 0, 0, 0, 0);
                    var said = peripheral.getInput(helm);
                    helper.assertTrue(said != null && said.get("surge").equals(1.0) && said.get("yaw").equals(0.0) && said.get("dampener").equals(true) && said.get("rcsLock").equals(true), "getInput says " + said);
                    Vec3 first = shipPosition(server, space, pos);
                    helper.runAfterDelay(SAMPLE_TICKS, () -> {
                        Vec3 second = shipPosition(server, space, pos);
                        double full = engine.throttle();
                        String[] nan = new String[1];
                        try {
                            peripheral.setInput(helm, computer, Double.NaN, 0, 0, 0, 0, 0);
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            nan[0] = e.getMessage();
                        }
                        String refused = nan[0];
                        // Another computer takes the Helm, with its own dampener; the first no longer flies and cannot let go for it.
                        peripheral.setDampener(helm, other, false);
                        var taken = peripheral.getInput(helm);
                        // Its RCS lock is its own to set too, and neither hold touches the other or an axis.
                        peripheral.setRcsLock(helm, other, false);
                        var unlocked = peripheral.getInput(helm);
                        peripheral.setDampener(helm, other, true);
                        var both = peripheral.getInput(helm);
                        boolean holds = unlocked.get("rcsLock").equals(false) && unlocked.get("dampener").equals(false) && both.get("rcsLock").equals(false)
                                && both.get("dampener").equals(true) && both.get("surge").equals(0.0);
                        boolean others = peripheral.hasControl(helm, other) && !peripheral.hasControl(helm, computer) && !peripheral.clearInput(helm, computer);
                        boolean letGo = peripheral.clearInput(helm, other) && peripheral.getInput(helm) == null && !peripheral.hasControl(helm, other);
                        helper.runAfterDelay(3, () -> {
                            double after = engine.throttle();
                            removeShip(server, space, pos);
                            if (first == null || second == null) {
                                helper.fail("lost the ship: " + first + ", " + second + "; setup: " + log);
                            } else if (first.z - second.z < PUSHED) {
                                helper.fail("under a script the ship moved " + String.format("%.2f", first.z - second.z) + " blocks north, from " + first + " to " + second + "; setup: " + log);
                            } else if (full < 0.85) {
                                helper.fail("all of surge opened the stern engine to " + full);
                            } else if (refused == null || !refused.contains("#1")) {
                                helper.fail("not a number was taken: " + refused);
                            } else if (taken == null || !taken.get("surge").equals(0.0) || !taken.get("dampener").equals(false) || !taken.get("rcsLock").equals(true) || !others) {
                                helper.fail("a second computer did not take the Helm: " + taken + ", " + others);
                            } else if (!holds) {
                                helper.fail("the script's two holds read " + unlocked + ", then " + both);
                            } else if (!letGo) {
                                helper.fail("clearInput did not empty the Helm");
                            } else if (after != 0.0) {
                                helper.fail("the engine still runs at " + after + " after the script let go");
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        }));
    }

    /**
     * {@code debug helm script} (n1116z-ap-debug-helm-script): the stand-in computer flies a Helm as a script does, with no CC and no
     * player. Half of surge opens the stern engine about half way and the Helm says the stand-in flies it; its dampener and RCS lock
     * are its own and touch no axis; cut off, it is found gone within a second and the Helm drops it, then coasts or holds as it was
     * set to; the next command makes a new stand-in that flies again, and {@code clear} lets go and answers false a second time.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDebugStandInFliesTheHelmAndIsLostLikeAComputer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(380_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                var engine = sternEngine(helper, space, pos);
                helper.assertTrue(helm.script() == null && !com.voidreclaimer.debug.HelmStandIn.lose(helm) && !com.voidreclaimer.debug.HelmStandIn.clear(helm),
                        "an untouched Helm has a stand-in to lose or clear");
                com.voidreclaimer.debug.HelmStandIn.axes(helm, new com.voidreclaimer.ship.PilotAxes(0.5, 0, 0, 0, 0, 0));
                helper.runAfterDelay(3, () -> {
                    double half = engine.throttle();
                    var said = peripheral.getInput(helm);
                    helper.assertTrue(half > 0.3 && half < 0.7, "half of surge opened the stern engine to " + half);
                    helper.assertTrue(said != null && said.get("surge").equals(0.5) && said.get("dampener").equals(true) && said.get("rcsLock").equals(true),
                            "getInput says " + said);
                    helper.assertTrue(helm.flyerLines(space.getGameTime()).stream().anyMatch(line -> line.contains("debug stand-in")),
                            "the Helm does not name the stand-in: " + helm.flyerLines(space.getGameTime()));
                    // Its two switches are its own, and touch no axis.
                    com.voidreclaimer.debug.HelmStandIn.dampener(helm, false);
                    com.voidreclaimer.debug.HelmStandIn.rcsLock(helm, false);
                    var switched = peripheral.getInput(helm);
                    helper.assertTrue(switched != null && switched.get("surge").equals(0.5) && switched.get("dampener").equals(false)
                            && switched.get("rcsLock").equals(false), "the stand-in's switches left the Helm reading " + switched);
                    // An autopilot command of its own: taken on a ship, named by getAutopilot, ended by clearCommand (which keeps the Helm).
                    boolean faced = com.voidreclaimer.debug.HelmStandIn.faceDirection(helm, 0, 0, 1);
                    var command = peripheral.getAutopilot(helm);
                    boolean named = command != null && "faceDirection".equals(command.get("command")) && Double.valueOf(1.0).equals(command.get("z"));
                    boolean ended = com.voidreclaimer.debug.HelmStandIn.clearCommand(helm) && peripheral.getAutopilot(helm) == null
                            && !com.voidreclaimer.debug.HelmStandIn.clearCommand(helm) && helm.script() != null;
                    helper.assertTrue(faced && named && ended, "the stand-in's faceDirection: taken " + faced + ", read back " + command + ", ended and kept the Helm " + ended);
                    // Cut off: told to coast, the Helm finds it gone within a second and lets the engine go.
                    com.voidreclaimer.debug.HelmStandIn.onLoss(helm, true);
                    boolean cut = com.voidreclaimer.debug.HelmStandIn.lose(helm);
                    helper.runAfterDelay(25, () -> {
                        helper.assertTrue(cut && helm.script() == null && !helm.holdsAfterScriptLoss() && engine.throttle() == 0.0,
                                "a stand-in cut off was not lost to a coasting Helm: cut " + cut + ", script " + helm.script() + ", holding "
                                        + helm.holdsAfterScriptLoss() + ", engine " + engine.throttle());
                        helper.assertTrue(!com.voidreclaimer.debug.HelmStandIn.lose(helm) && !com.voidreclaimer.debug.HelmStandIn.clear(helm),
                                "a lost stand-in can be lost or cleared again");
                        // A new command is a new stand-in, which flies again; and under "hold" a loss holds the vessel.
                        com.voidreclaimer.debug.HelmStandIn.onLoss(helm, false);
                        com.voidreclaimer.debug.HelmStandIn.axes(helm, new com.voidreclaimer.ship.PilotAxes(1, 0, 0, 0, 0, 0));
                        helper.runAfterDelay(3, () -> {
                            double full = engine.throttle();
                            boolean cutAgain = com.voidreclaimer.debug.HelmStandIn.lose(helm);
                            helper.runAfterDelay(25, () -> {
                                helper.assertTrue(full > 0.85 && cutAgain && helm.script() == null && helm.holdsAfterScriptLoss(),
                                        "a new stand-in did not fly and then hold: engine " + full + ", cut " + cutAgain + ", holding " + helm.holdsAfterScriptLoss());
                                // Let go by hand: true once, then false.
                                com.voidreclaimer.debug.HelmStandIn.axes(helm, new com.voidreclaimer.ship.PilotAxes(0.25, 0, 0, 0, 0, 0));
                                boolean first = com.voidreclaimer.debug.HelmStandIn.clear(helm);
                                boolean second = com.voidreclaimer.debug.HelmStandIn.clear(helm);
                                boolean empty = helm.script() == null;
                                removeShip(server, space, pos);
                                if (!first || second || !empty) {
                                    helper.fail("clear answered " + first + " then " + second + ", and the Helm's script is " + (empty ? "gone" : "still there"));
                                } else {
                                    helper.succeed();
                                }
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * A computer turns the ship with a Reaction Wheel Gyroscope (n1214e-q-thr-which): {@code setTurn(0, 1, 0)} on one of two gyroscopes
     * spins the ship left about its up with nobody at the Helm, and the other stays still. Then a script at the Helm yaws right: the Helm
     * turns the other gyroscope its way and leaves the computer's alone, until the computer lets go; then the Helm turns both.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aComputersGyroscopeTurnsTheShipAndTheHelmUsesTheOther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(402_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var lua = new com.voidreclaimer.compat.cc.ThrusterPeripheral();
        var pilot = new CCPeripheralGameTests.TestComputer("back");
        var engineer = new CCPeripheralGameTests.TestComputer("front");
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        helmShip(helper, pos, false, log -> {
            log.addAll(command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z - 1) + " void_reclaimer:reaction_wheel_gyroscope"));
            log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + (z - 1) + " void_reclaimer:reaction_wheel_gyroscope"));
        }, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var ship = shipNamed(space, pos);
                var gyroscopes = com.voidreclaimer.ship.Ships.gyroscopesOf(space, ship);
                helper.assertTrue(gyroscopes.size() == 2, "the ship has " + gyroscopes.size() + " gyroscopes, not 2: " + log);
                var held = gyroscopes.get(0);
                var other = gyroscopes.get(1);
                for (var gyroscope : gyroscopes) {
                    gyroscope.energy().receiveEnergy(com.voidreclaimer.Config.GYRO_FE_BUFFER.get(), false);
                }
                try {
                    lua.setTurn(held, engineer, 0, 1, 0);
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    helper.fail("setTurn refused: " + e.getMessage());
                }
                helper.runAfterDelay(10, () -> {
                    // The ship's spin in its own frame: Sable reports the world's.
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                    org.joml.Vector3d spin = body == null ? new org.joml.Vector3d() : body.getAngularVelocity(new org.joml.Vector3d());
                    new org.joml.Quaterniond(com.voidreclaimer.ship.Ships.orientation(ship)).conjugate().transform(spin);
                    double spun = spin.y;
                    double heldAlone = held.turning().y();
                    double otherAlone = other.turnNow();
                    var helm = helmOf(helper, space, pos);
                    scriptInput(helper, helm, pilot, 0, 0, 0, 0, 0, -1);
                    helper.runAfterDelay(3, () -> {
                        double heldUnderHelm = held.turning().y();
                        double otherUnderHelm = other.turning().y();
                        boolean let = lua.release(held, engineer);
                        helper.runAfterDelay(3, () -> {
                            double heldAfter = held.turning().y();
                            removeShip(server, space, pos);
                            if (heldAlone <= 0.0 || otherAlone != 0.0 || spun <= 0.0) {
                                helper.fail("setTurn(0, 1, 0) with nobody at the Helm: its turn " + heldAlone + ", the other's " + otherAlone
                                        + ", the ship's spin about up " + spun);
                            } else if (heldUnderHelm <= 0.0) {
                                helper.fail("the Helm turned the computer's gyroscope: its turn about up " + heldUnderHelm);
                            } else if (otherUnderHelm >= 0.0) {
                                helper.fail("the Helm does not yaw right with the other gyroscope: its turn about up " + otherUnderHelm);
                            } else if (!let || heldAfter >= 0.0) {
                                helper.fail("let go (" + let + "), the Helm does not turn it: its turn about up " + heldAfter);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        }));
    }

    /**
     * A thruster a computer has set is the computer's (n1214e-q-thr-helm): a script flies the ship ahead at full, a second computer sets
     * the stern engine's power to 5, and the Helm leaves it there, commanding it nothing and counting on it for no push (its acceleration
     * drops, and its readout flies one thruster fewer), until the computer lets go; then the Helm flies it again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHelmLeavesAComputersThrusterAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(399_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var thrusters = new com.voidreclaimer.compat.cc.ThrusterPeripheral();
        var pilot = new CCPeripheralGameTests.TestComputer("back");
        var engineer = new CCPeripheralGameTests.TestComputer("front");
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                var engine = sternEngine(helper, space, pos);
                scriptInput(helper, helm, pilot, 1, 0, 0, 0, 0, 0);
                helper.runAfterDelay(3, () -> {
                    double flown = engine.throttle();
                    double before = helm.acceleration();
                    int counted = helm.readout().thrusters();
                    try {
                        thrusters.setPower(engine, engineer, 5);
                    } catch (dan200.computercraft.api.lua.LuaException e) {
                        helper.fail("setPower refused: " + e.getMessage());
                    }
                    helper.runAfterDelay(3, () -> {
                        double held = engine.throttle();
                        double heldAcceleration = helm.acceleration();
                        int heldCounted = helm.readout().thrusters();
                        boolean let = thrusters.release(engine, engineer);
                        helper.runAfterDelay(3, () -> {
                            double back = engine.throttle();
                            removeShip(server, space, pos);
                            if (flown < 0.85 || before <= 0.0) {
                                helper.fail("the script does not fly the engine: throttle " + flown + ", acceleration " + before);
                            } else if (Math.abs(held - 5.0 / 15.0) > 1e-9) {
                                helper.fail("the Helm commanded the engine a computer holds: throttle " + held);
                            } else if (heldAcceleration >= before || heldCounted != counted - 1) {
                                helper.fail("the Helm counts on the engine a computer holds: acceleration " + heldAcceleration + ", before " + before
                                        + "; it flies " + heldCounted + " thrusters, before " + counted);
                            } else if (!let || back < 0.85) {
                                helper.fail("let go (" + let + "), the Helm does not fly the engine again: throttle " + back);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        }));
    }

    /**
     * CC item 2, PR B: the player wins. A pilot taking the seat flies the ship, and the script's axes are not kept, neither what it had
     * set nor what it sets while the pilot sits, so the ship does not lurch when the pilot gets up; the script is the Helm's again
     * then, and flies once it sets its input anew.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatedPilotWinsOverTheScript(GameTestHelper helper) {
        BlockPos pos = new BlockPos(343_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                var engine = sternEngine(helper, space, pos);
                scriptInput(helper, helm, computer, 1, 0, 0, 0, 0, 0);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(engine.throttle() > 0.85 && peripheral.hasControl(helm, computer), "the script does not fly: engine " + engine.throttle());
                    // The pilot holds S: back, against the script's forward. The ship has no jet for it, so the stern engine shuts.
                    ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(
                            false, true, false, false, false, false, false, false, false, false, false, false));
                    helper.runAfterDelay(3, () -> {
                        var seated = peripheral.getInput(helm);
                        boolean flies = peripheral.hasControl(helm, computer);
                        double under = engine.throttle();
                        scriptInput(helper, helm, computer, 1, 0, 0, 0, 0, 0);
                        var asked = peripheral.getInput(helm);
                        helper.runAfterDelay(3, () -> {
                            double still = engine.throttle();
                            TestPlayers.remove(player);
                            helper.runAfterDelay(5, () -> {
                                boolean back = peripheral.hasControl(helm, computer);
                                var left = peripheral.getInput(helm);
                                double empty = engine.throttle();
                                scriptInput(helper, helm, computer, 1, 0, 0, 0, 0, 0);
                                helper.runAfterDelay(3, () -> {
                                    double again = engine.throttle();
                                    removeShip(server, space, pos);
                                    if (seated == null || !seated.get("surge").equals(0.0) || flies) {
                                        helper.fail("with a pilot seated the script still has " + seated + ", flies " + flies);
                                    } else if (under > 0.05 || still > 0.05) {
                                        helper.fail("the pilot holds back and the stern engine runs at " + under + ", then " + still);
                                    } else if (asked == null || !asked.get("surge").equals(0.0)) {
                                        helper.fail("input set under a pilot was kept: " + asked);
                                    } else if (!back || left == null || !left.get("surge").equals(0.0) || empty > 0.05) {
                                        helper.fail("when the pilot left: script flies " + back + ", input " + left + ", engine " + empty);
                                    } else if (again < 0.85) {
                                        helper.fail("the script set its input again and the engine runs at " + again);
                                    } else {
                                        helper.succeed();
                                    }
                                });
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * CC item 2, PR B: a docked vessel is the station's, not the script's. While a Docking Clamp holds it, a script's input and its
     * command are not kept, {@code hasControl} says false and the stern engine stays shut; once the clamp lets go, the same input flies
     * the vessel again. The Helm looks for its clamp once a second, so each half waits that long after the clamp moves it.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aDockedVesselIsNotTheScripts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(373_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        String station = "DockScript";
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The station east of the keel, its clamp facing it across one block of air.
            command(server, space, pos, "setblock " + (x + 4) + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            command(server, space, pos, "setblock " + (x + 3) + " " + y + " " + z + " minecraft:stone");
            command(server, space, pos, "setblock " + (x + 2) + " " + y + " " + z + " void_reclaimer:docking_clamp[facing=west]");
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) space.getBlockEntity(pos.east(4));
            core.setStationName(station);
            helper.assertTrue(com.voidreclaimer.station.StationAssembly.assemble(core) == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED,
                    "station assembly failed; setup: " + log);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var visitor = shipNamed(space, pos);
                helper.assertTrue(visitor != null, "no ship named vr_test_" + x);
                // Up against the clamp's face, as a pilot would bring it in.
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor).teleport(
                        new org.joml.Vector3d(visitor.logicalPose().position()).add(0.9, 0, 0), new org.joml.Quaterniond(visitor.logicalPose().orientation()));
                helper.runAfterDelay(5, () -> {
                    var clamp = StationGameTests.clampOf(space, station);
                    helper.assertTrue(clamp != null, "no clamp aboard the station");
                    var docked = clamp.dock();
                    helper.assertTrue(docked == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                    helper.runAfterDelay(25, () -> {
                        var held = StationGameTests.shipNamed(space, station);
                        com.voidreclaimer.ship.HelmBlockEntity helm = null;
                        com.voidreclaimer.ship.ChemicalThrusterBlockEntity engine = null;
                        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, held)) {
                            if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                                helm = found;
                            } else if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity found) {
                                engine = found;
                            }
                        }
                        helper.assertTrue(helm != null && engine != null, "the docked vessel's Helm and engine are not on the station: " + helm + ", " + engine);
                        helper.assertTrue(helm.readout() != null && helm.readout().docked(), "the Helm does not know it is docked");
                        var dockedHelm = helm;
                        var dockedEngine = engine;
                        scriptInput(helper, dockedHelm, computer, 1, 0, 0, 0, 0, 0);
                        boolean faced;
                        try {
                            faced = peripheral.faceDirection(dockedHelm, computer, 0, 0, -1);
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            faced = true;
                            helper.fail("faceDirection refused: " + e.getMessage());
                        }
                        boolean commanded = faced;
                        helper.runAfterDelay(3, () -> {
                            var kept = peripheral.getInput(dockedHelm);
                            boolean flies = peripheral.hasControl(dockedHelm, computer);
                            double shut = dockedEngine.throttle();
                            var released = clamp.release();
                            helper.assertTrue(released == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "the clamp did not let go: " + released);
                            helper.runAfterDelay(25, () -> {
                                var free = helmOf(helper, space, pos);
                                var stern = sternEngine(helper, space, pos);
                                boolean freeDocked = free.readout() == null || free.readout().docked();
                                scriptInput(helper, free, computer, 1, 0, 0, 0, 0, 0);
                                helper.runAfterDelay(3, () -> {
                                    boolean again = peripheral.hasControl(free, computer);
                                    double open = stern.throttle();
                                    removeShip(server, space, pos);
                                    StationGameTests.remove(server, space, pos, station);
                                    if (flies || kept == null || !kept.get("surge").equals(0.0)) {
                                        helper.fail("a docked vessel's script flies " + flies + " with input " + kept);
                                    } else if (commanded) {
                                        helper.fail("a docked vessel took the script's faceDirection");
                                    } else if (shut > 0.01) {
                                        helper.fail("the docked vessel's stern engine runs at " + shut + " under the script");
                                    } else if (freeDocked) {
                                        helper.fail("the released Helm still reads docked");
                                    } else if (!again || open < 0.85) {
                                        helper.fail("released, the script flies " + again + " and the stern engine runs at " + open);
                                    } else {
                                        helper.succeed();
                                    }
                                });
                            });
                        });
                    });
                });
            });
        }));
    }

    /** What the game bus was told of the pilots of the Helms on {@code ship}, in order: "seated NAME" or "left NAME". */
    private static List<String> pilotsTold(java.util.UUID ship) {
        return TestEventListeners.HELM_PILOTS.stream().filter(event -> ship.equals(event.getShip()))
                .map(event -> (event instanceof com.voidreclaimer.api.event.HelmPilotEvent.Seated ? "seated " : "left ") + event.getPilotName()).toList();
    }

    /**
     * A Helm tells the game bus of its pilot ({@code HelmPilotEvent}): once when a player takes the chair, with their id and name, the
     * Helm and its ship; once when they get up; and not again for a pilot who is still seated when the Helm is read back from what it
     * saved, as it is when its vessel docks.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHelmTellsOfItsPilot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(346_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                java.util.UUID ship = shipNamed(space, pos).getUniqueId();
                helper.assertTrue(pilotsTold(ship).isEmpty(), "an empty Helm told of " + pilotsTold(ship));
                ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                String name = player.getGameProfile().getName();
                helper.runAfterDelay(5, () -> {
                    List<String> seated = pilotsTold(ship);
                    var first = TestEventListeners.HELM_PILOTS.stream().filter(event -> ship.equals(event.getShip())).findFirst().orElse(null);
                    boolean whole = first != null && first.getPilot().equals(player.getUUID()) && first.getHelm().equals(helm.getBlockPos()) && first.getLevel() == space;
                    // Read back from what it saves, as a docking does to it, the Helm knows whom it told of.
                    // It is first made to forget (read from a copy with nobody in it), so the name comes from the tag and not from memory.
                    var saved = helm.saveWithoutMetadata(space.registryAccess());
                    var nobody = saved.copy();
                    nobody.remove("told_pilot");
                    nobody.remove("told_pilot_name");
                    helm.loadWithComponents(nobody, space.registryAccess());
                    helm.loadWithComponents(saved, space.registryAccess());
                    helper.runAfterDelay(5, () -> {
                        List<String> readBack = pilotsTold(ship);
                        player.stopRiding();
                        helper.runAfterDelay(5, () -> {
                            List<String> left = pilotsTold(ship);
                            boolean forgot = !helm.saveWithoutMetadata(space.registryAccess()).contains("told_pilot");
                            // A second pilot, and the Helm is broken under them: the seat tells of them as gone.
                            ServerPlayer second = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                            String secondName = second.getGameProfile().getName();
                            helper.runAfterDelay(5, () -> {
                                space.removeBlock(helm.getBlockPos(), false);
                                helper.runAfterDelay(5, () -> {
                            List<String> broken = pilotsTold(ship);
                            TestPlayers.remove(second);
                            removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            TestEventListeners.HELM_PILOTS.removeIf(event -> ship.equals(event.getShip()));
                            if (!seated.equals(List.of("seated " + name)) || !whole) {
                                helper.fail("a pilot sat down and the bus was told " + seated + ", whole " + whole);
                            } else if (!saved.hasUUID("told_pilot") || !readBack.equals(seated)) {
                                helper.fail("read back with its pilot seated (saved " + saved + ") the Helm told " + readBack);
                            } else if (!left.equals(List.of("seated " + name, "left " + name)) || !forgot) {
                                helper.fail("the pilot got up and the bus was told " + left + "; the Helm forgot them " + forgot);
                            } else if (!broken.equals(List.of("seated " + name, "left " + name, "seated " + secondName, "left " + secondName))) {
                                helper.fail("the Helm was broken under " + secondName + " and the bus was told " + broken);
                            } else {
                                helper.succeed();
                            }
                                });
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * CC item 2, PR E: a computer listening to a Helm hears its pilot come and go ({@code vr_pilot_seated}, {@code vr_pilot_left}, each
     * with the player's name), so a script knows when its input stopped counting and when to set it again. A computer that is not
     * listening hears nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aListeningComputerHearsItsPilot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(347_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        var deaf = new CCPeripheralGameTests.TestComputer("left");
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                helper.assertTrue(peripheral.listen(helm, computer), "listen() answered false");
                // The deaf one flies the Helm, and still hears nothing: events go to those who asked.
                scriptInput(helper, helm, deaf, 0, 0, 0, 0, 0, 0);
                ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                String name = player.getGameProfile().getName();
                helper.runAfterDelay(5, () -> {
                    List<Object[]> seated = List.copyOf(computer.events);
                    player.stopRiding();
                    helper.runAfterDelay(5, () -> {
                        List<Object[]> left = List.copyOf(computer.events);
                        peripheral.stopListening(helm, computer);
                        removeShip(server, space, pos);
                        TestPlayers.remove(player);
                        boolean names = "vr_pilot_seated".equals(com.voidreclaimer.compat.cc.CCEventBridge.PILOT_SEATED)
                                && "vr_pilot_left".equals(com.voidreclaimer.compat.cc.CCEventBridge.PILOT_LEFT);
                        if (seated.size() != 1 || !reads(seated.get(0), "vr_pilot_seated", name)) {
                            helper.fail("a pilot sat down and the computer heard " + CCPeripheralGameTests.describe(computer));
                        } else if (left.size() != 2 || !reads(left.get(1), "vr_pilot_left", name)) {
                            helper.fail("the pilot got up and the computer heard " + CCPeripheralGameTests.describe(computer));
                        } else if (!deaf.events.isEmpty() || !names) {
                            helper.fail("a computer that never listened heard " + CCPeripheralGameTests.describe(deaf) + "; names kept " + names);
                        } else {
                            helper.succeed();
                        }
                    });
                });
            });
        }));
    }

    /** W at the Helm opens the stern thruster: the ship moves the way the chair faces (north, -Z). */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatedPilotPressingForwardMovesTheShipAhead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(87_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(
                    true, false, false, false, false, false, false, false, false, false, false, false));
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                Vec3 first = shipPosition(server, space, pos);
                helper.runAfterDelay(SAMPLE_TICKS, () -> {
                    Vec3 second = shipPosition(server, space, pos);
                    removeShip(server, space, pos);
                    TestPlayers.remove(player);
                    if (first == null || second == null) {
                        helper.fail("lost the ship: " + first + ", " + second + "; setup: " + log);
                        return;
                    }
                    double north = first.z - second.z;
                    if (north < PUSHED) {
                        helper.fail("the ship moved " + String.format("%.2f", north) + " blocks north, from " + first + " to " + second + "; setup: " + log);
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /**
     * The Helm's readout, which the pilot HUD shows, follows the ship: moving ahead reads as forward speed, heading north
     * with the nose lifted by the low engine. This also proves the seat rides along: the Helm only reads its ship while
     * it sees its pilot, and the ship has moved on by the time the readout is taken.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theHelmReadoutFollowsTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(
                    true, false, false, false, false, false, false, false, false, false, false, false));
            whenAboardTicks(helper, space, pos, SETTLE_TICKS + SAMPLE_TICKS, () -> {
                com.voidreclaimer.ship.HelmBlockEntity helm = helmOf(space, pos);
                com.voidreclaimer.ship.HelmBlockEntity.Readout readout = helm == null ? null : helm.readout();
                String seen = helm == null ? "no Helm" : "pilot " + helm.pilot() + ", ship " + com.voidreclaimer.ship.Ships.shipAt(space, helm.getBlockPos())
                        + ", thrusters " + com.voidreclaimer.ship.Ships.thrustersOf(space, shipNamed(space, pos)).size() + ", helm at " + helm.getBlockPos()
                        + ", player at " + player.position() + " riding " + player.getVehicle() + " in " + player.level().dimension().location()
                        + ", seats " + space.getEntities(com.voidreclaimer.registry.ModEntities.HELM_SEAT.get(), e -> true).stream()
                                .map(e -> e.position() + "->" + ((com.voidreclaimer.ship.HelmSeat) e).helmPos() + " carrying " + e.getPassengers()).toList();
                List<String> info = command(server, space, pos, "sable info " + shipSelector(pos));
                // What the readout's acceleration must lie between: the strongest single thruster's push and all of them together,
                // over the ship's mass (the pilot's point of no return at a black hole is marked by it).
                dev.ryanhcode.sable.sublevel.ServerSubLevel ship = shipNamed(space, pos);
                double mass = ship == null || ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
                double strongest = 0.0;
                double all = 0.0;
                for (com.voidreclaimer.ship.ThrusterLike t : ship == null ? List.<com.voidreclaimer.ship.ThrusterLike>of() : com.voidreclaimer.ship.Ships.thrustersOf(space, ship)) {
                    strongest = Math.max(strongest, t.maxForce());
                    all += t.maxForce();
                }
                removeShip(server, space, pos);
                TestPlayers.remove(player);
                if (readout == null) {
                    helper.fail("lost the Helm; setup: " + log);
                    return;
                }
                if (mass <= 0.0 || strongest <= 0.0 || readout.acceleration() < 0.9 * strongest / mass || readout.acceleration() > 1.1 * all / mass) {
                    helper.fail("the readout's acceleration " + readout.acceleration() + " is not the ship's push over its mass " + mass
                            + " (strongest thruster " + strongest + ", all " + all + ")");
                    return;
                }
                VoidReclaimer.LOGGER.info("HELM readout: acceleration {} b/s^2, mass {}, strongest thruster {}, all {}", readout.acceleration(), mass, strongest, all);
                double surge = readout.velocity()[0];
                double heading = readout.attitude().heading();
                if (!readout.onShip() || readout.thrusters() == 0) {
                    helper.fail("the Helm does not see its ship: " + seen + "; " + readout);
                } else if (surge < 0.3 || Math.abs(readout.speed() - linearSpeed(info)) > 0.2 * readout.speed() + 0.05) {
                    helper.fail("the readout's speed does not follow the ship: surge " + surge + ", speed " + readout.speed() + "; " + info);
                } else if (Math.min(heading, 360 - heading) > 15 || Math.abs(readout.attitude().roll()) > 15 || readout.attitude().pitch() < 5) {
                    // The stern engine sits below the centre of mass (the Helm is on top), so the push lifts the nose:
                    // the attitude must show that pitch, and no roll or turn.
                    helper.fail("the readout's attitude is off for a ship pushed north by a low stern engine: " + readout.attitude());
                } else {
                    helper.succeed();
                }
            });
        }));
    }

    /**
     * When the ship is removed under a seated pilot, the pilot is left standing in the world where the ship was, not
     * carried off to the Helm's plot position (which once dragged a player twenty million blocks away and dropped the
     * connection).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void removingTheShipUnseatsThePilotInTheWorld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            helper.runAfterDelay(5, () -> {
                // How many ships had its name, and what the removal said: a rare failure (2026-11-08) was a second ship with this name, another
                // test's, which the removal took instead. nameShip refuses a taken name now.
                long named = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                        .filter(ship -> !ship.isRemoved() && ("vr_test_" + pos.getX()).equals(ship.getName())).count();
                List<String> removed = command(server, space, pos, "sable remove " + shipSelector(pos));
                // A real player ticks and so keeps the chunks around them entity-ticking, which is what lets the seat
                // tick and notice; a test player only ticks when told to.
                tickPlayer(helper, server, player.getUUID(), UNSEAT_TICKS, () -> {
                    ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
                    Vec3 at = now == null ? null : now.position();
                    boolean riding = now != null && now.getVehicle() != null;
                    String why = "";
                    if (riding && now.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat seat) {
                        BlockPos helmPos = seat.helmPos();
                        why = "; seat removed " + seat.isRemoved() + " at " + seat.position() + ", helm " + helmPos + " entity " + space.getBlockEntity(helmPos)
                                + ", shipAt(server) " + com.voidreclaimer.ship.Ships.shipAt(space, helmPos) + ", shipAt(level) " + com.voidreclaimer.ship.Ships.shipAt((net.minecraft.world.level.Level) space, helmPos)
                                + ", inPlots " + com.voidreclaimer.ship.Ships.inPlots(space, helmPos) + ", worldSpot " + com.voidreclaimer.ship.HelmSeat.worldSpot(space, helmPos)
                                + ", seat chunk entityTicking " + space.isPositionEntityTicking(seat.blockPosition()) + ", helm chunk loaded " + space.hasChunk(helmPos.getX() >> 4, helmPos.getZ() >> 4)
                                + ", helm chunk entityTicking " + space.isPositionEntityTicking(helmPos);
                    }
                    TestPlayers.remove(player);
                    if (now == null || riding || at.distanceTo(Vec3.atCenterOf(pos)) > 16) {
                        helper.fail("the pilot was not left in the world: at " + at + ", riding " + riding + why + "; ships named for the test before the removal "
                                + named + ", the removal said " + removed + "; setup: " + log);
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /**
     * Sable gives a removed ship's plot to the next ship, so an identical ship has its Helm at the same plot position. A seat knowing
     * only that position followed the new ship, carrying its pilot off to wherever the new ship was. In a batch of its own: with other
     * tests' ships coming and going the next free plot could be any of them.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "reused_plot")
    public static void aSeatDoesNotFollowANewShipIntoItsOldPlot(GameTestHelper helper) {
        BlockPos first = new BlockPos(94_000, 200, 3_000);
        BlockPos second = new BlockPos(94_000, 200, 3_300);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(second.getX() >> 4, second.getZ() >> 4, true);
        helmShip(helper, first, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, first);
            ServerPlayer player = pilot(helper, space, first, com.voidreclaimer.ship.PilotInput.NONE);
            clearArea(server, space, second);
            helmHull(server, space, second, log);
            helper.runAfterDelay(10, () -> {
                BlockPos oldHelm = ((com.voidreclaimer.ship.HelmSeat) player.getVehicle()).helmPos();
                // The same tick: the seat has no chance to notice the first ship is gone before the second takes its plot.
                removeShip(server, space, first);
                log.addAll(command(server, space, second, "sable assemble connected " + second.getX() + " " + second.getY() + " " + second.getZ()));
                boolean sameSpot = space.getBlockEntity(oldHelm) instanceof com.voidreclaimer.ship.HelmBlockEntity;
                tickPlayer(helper, server, player.getUUID(), UNSEAT_TICKS, () -> {
                    ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
                    Vec3 at = now == null ? null : now.position();
                    boolean riding = now != null && now.getVehicle() != null;
                    TestPlayers.remove(player);
                    removeShip(server, space, second);
                    if (!sameSpot) {
                        helper.fail("the second ship did not take the first one's plot, so this checks nothing; setup: " + log);
                    } else if (now == null || riding || at.distanceTo(Vec3.atCenterOf(first)) > 16) {
                        helper.fail("the pilot went with the new ship: at " + at + ", riding " + riding);
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /** A pilot who logs back in comes back on a seat the Helm did not spawn, restored from the save. It has to stay, too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelmKnowsItsPilotOnASeatRestoredFromASave(GameTestHelper helper) {
        restoredSeat(helper, new BlockPos(97_000, 200, 3_000), true);
    }

    /**
     * When a pilot logs back in, the seat's chunk has only just loaded and entity lookups may not see the seat for a while. Here
     * no lookup ever can: the restored seat is not added to the level.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelmKnowsItsPilotBeforeEntityLookupsSeeTheSeat(GameTestHelper helper) {
        restoredSeat(helper, new BlockPos(98_000, 200, 3_000), false);
    }

    private static void restoredSeat(GameTestHelper helper, BlockPos pos, boolean addToLevel) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(seat.helmPos());
            // What a logout and a login do: the seat is saved with the player and comes back as a new entity.
            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            seat.saveAsPassenger(saved);
            player.stopRiding();
            seat.discard();
            var restored = net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, space,
                    entity -> !addToLevel || space.addWithUUID(entity) ? entity : null);
            boolean riding = restored != null && player.startRiding(restored, true);
            var atOnce = helm.pilot();
            helper.runAfterDelay(10, () -> {
                var later = helm.pilot();
                boolean stayed = restored != null && !restored.isRemoved();
                TestPlayers.remove(player);
                if (restored != null) {
                    restored.discard();
                }
                removeShip(server, space, pos);
                if (!riding) {
                    helper.fail("the restored seat could not be ridden, so this checks nothing: " + restored);
                } else if (atOnce != player || later != player) {
                    helper.fail("the Helm lost its pilot: at once " + atOnce + ", later " + later);
                } else if (!stayed) {
                    helper.fail("the restored seat was removed");
                } else {
                    helper.succeed();
                }
            });
        }));
    }

    /**
     * On a ship a Helm's block position is in the ship's plot, millions of blocks away: a pilot leaves the chair where the ship is, standing on
     * the chair's base and not in it (set a block up, a body was a quarter of a block in the base; relief-when-boxed's review, 2026-12-03). The
     * spot is the base's top in the plot, carried to the world by the ship's pose.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotLeavingAHelmStaysAtTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(99_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            Vec3 expected = setDownAt(space, pos, player, com.voidreclaimer.ship.HelmBlock.BASE_TOP);
            player.stopRiding();
            Vec3 at = player.position();
            boolean inTheChair = com.voidreclaimer.body.BodyHarm.inVessel(space, player.getBoundingBox());
            TestPlayers.remove(player);
            removeShip(server, space, pos);
            if (at.distanceTo(Vec3.atCenterOf(pos)) > 16.0) {
                helper.fail("the pilot was thrown to " + at);
            } else if (inTheChair) {
                helper.fail("the pilot was set down in the chair's base, at " + at);
            } else if (at.distanceTo(expected) > 1.0E-3) {
                helper.fail("the pilot was set down at " + at + ", not on the chair's base at " + expected);
            } else {
                helper.succeed();
            }
        }));
    }

    /**
     * A Mech getting up from a Helm in a closed nook on a ship, one block wide and three tall, has no room on the base (1.8 tall from 1.25 up)
     * nor beside the chair: it is set down a block up, its eyes clear of the roof, and relief leaves it in the cockpit on a near look and a wide
     * one. Set down on the base's top, the eyes of the Mech of then (2.16 tall) were in the roof, a vessel's block, and relief moved it out through the hull (the review of
     * relief-when-boxed's fixes, 2026-12-03).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechLeavingAHelmInAClosedNookStaysInTheCockpit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(99_200, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, true, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH));
            TestPlayers.endSpawnProtection(player);
            player.refreshDimensions();
            Vec3 expected = setDownAt(space, pos, player, 1.0);
            player.stopRiding();
            Vec3 at = player.position();
            for (int look : new int[] {com.voidreclaimer.body.BodyHarm.RELIEF_TICKS, 0}) {
                player.tickCount = look;
                com.voidreclaimer.body.BodyHarm.relieve(player);
            }
            Vec3 after = player.position();
            List<String> relief = com.voidreclaimer.body.BodyHarm.reliefLines(player);
            TestPlayers.remove(player);
            removeShip(server, space, pos);
            if (after.distanceTo(at) > 1.0E-6) {
                helper.fail("relief moved the Mech out of the nook, from " + at + " to " + after + "; " + relief);
            } else if (at.distanceTo(expected) > 1.0E-3) {
                helper.fail("the Mech was set down at " + at + ", not a block up from the Helm at " + expected);
            } else {
                helper.succeed();
            }
        }));
    }

    /** Where the Helm {@code pilot} sits at sets it down, {@code up} blocks over the Helm's block in the plot of the ship named after {@code pos}. */
    private static Vec3 setDownAt(ServerLevel space, BlockPos pos, ServerPlayer pilot, double up) {
        BlockPos helm = ((com.voidreclaimer.ship.HelmSeat) pilot.getVehicle()).helmPos();
        return shipNamed(space, pos).logicalPose().transformPosition(Vec3.atBottomCenterOf(helm).add(0.0, up, 0.0));
    }

    /**
     * The chair's turn goes out with the block entity, not as a one-off animation: a client that meets a Helm while someone is
     * sitting, out of a portal or at a relog, would otherwise have the back of the chair in front of the pilot's eyes.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theChairsTurnGoesOutWithTheHelm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(97_200, 200, 9_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(seat.helmPos());
            String key = com.voidreclaimer.ship.HelmBlockEntity.CHAIR_TURNED;
            whenAboardTicks(helper, space, pos, 3, () -> {
                boolean seated = helm.getUpdateTag(space.registryAccess()).getBoolean(key);
                player.stopRiding();
                helper.runAfterDelay(3, () -> {
                    boolean gone = helm.getUpdateTag(space.registryAccess()).getBoolean(key);
                    TestPlayers.remove(player);
                    removeShip(server, space, pos);
                    helper.assertTrue(seated, "the chair is not turned for a pilot in what clients get");
                    helper.assertFalse(gone, "the chair stays turned with nobody in it");
                    helper.succeed();
                });
            });
        }));
    }

    /**
     * A pilot who leaves a ship flies relative to it: the dampener stops them at the ship's speed, however fast that is, so they can fly round it
     * and get back aboard. Past the range the ship no longer counts, and the same dampener stops them dead.
     */
    /**
     * Replay finding 69 (2026-11-26): a ship Sable still counts a body as on (a rock that brushed it) is its frame only within
     * {@code flight.shipFrameRange}. Beyond it the body has no frame, however long Sable goes on counting, so a far tumbling rock no
     * longer sets the speed the body flies against. The test says what Sable would ({@code Aboard.trackedBy}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipSableStillCountsABodyAsOnIsItsFrameOnlyWithinRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_400, 200, 13_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            double range = com.voidreclaimer.Config.SHIP_FRAME_RANGE.get();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5 + range * 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            var sables = com.voidreclaimer.ship.Aboard.trackedBy;
            try {
                com.voidreclaimer.ship.Aboard.trackedBy = who -> who == player ? ship : sables.apply(who);
                com.voidreclaimer.flight.ShipFrame.tick(player);
                helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(player) == ship, "a ship Sable counts the body as on, half the range away, is not its frame");
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(0, 0.1, 0));
                player.setPos(pos.getX() + 0.5 + range + 40.0, pos.getY() + 2, pos.getZ() + 0.5);
                com.voidreclaimer.flight.ShipFrame.tick(player);
                helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(player) == null, "a ship " + (range + 40) + " blocks off is still the body's frame because Sable counts the body as on it");
                helper.assertTrue(com.voidreclaimer.flight.ShipFrame.speed(player).lengthSqr() == 0.0, "the far ship's turning still gives the body a frame speed: " + com.voidreclaimer.flight.ShipFrame.speed(player));
            } finally {
                com.voidreclaimer.ship.Aboard.trackedBy = sables;
                TestPlayers.remove(player);
                removeShip(server, space, pos);
            }
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDampenerStopsABodyAtTheSpeedOfTheShipItLeft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_200, 200, 12_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            com.voidreclaimer.flight.ShipFrame.tick(player);
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(player) == ship, "the seat did not count as being on the ship");
            player.stopRiding();
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -6), new org.joml.Vector3d());
            Runnable fly = () -> {
                com.voidreclaimer.flight.ShipFrame.tick(player);
                com.voidreclaimer.flight.ThrusterFlight.travel(player);
            };
            helper.startSequence().thenExecuteFor(100, fly).thenExecute(() -> {
                double behind = player.getDeltaMovement().subtract(com.voidreclaimer.flight.ShipFrame.speed(player)).length();
                double going = player.getDeltaMovement().length() * 20.0;
                helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(player) == ship, "the body lost its ship");
                helper.assertTrue(going > 5.0 && behind < 0.01, "the body goes " + going + " blocks a second, " + behind + " a tick off the ship's speed");
                player.setPos(player.getX() + 200.0, player.getY(), player.getZ());
            }).thenExecuteFor(100, fly).thenExecute(() -> {
                Vec3 speed = player.getDeltaMovement();
                boolean held = com.voidreclaimer.flight.ShipFrame.ship(player) != null;
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertFalse(held, "a ship 200 blocks off still counts");
                helper.assertTrue(speed.length() < 0.001, "out of range the dampener did not stop the body: " + speed);
                helper.succeed();
            });
        }));
    }

    /**
     * "The thrusters are out of fuel": a pilot who holds W is told once the engine that pushes that way has run dry, though the ship's turning
     * jet is still charged, and not while it has fuel or for a key no dry engine answers (play run 41, 2026-12-23: the jets' charge hid it).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotIsToldWhenTheEnginesOfTheirPushRunDry(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_700, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            var forward = com.voidreclaimer.ship.PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
            ServerPlayer player = pilot(helper, space, pos, forward);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            com.voidreclaimer.ship.HelmBlockEntity helm = null;
            com.voidreclaimer.ship.ChemicalThrusterBlockEntity engine = null;
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                helm = space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity found ? found : helm;
                engine = space.getBlockEntity(p) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity found ? found : engine;
            }
            com.voidreclaimer.ship.HelmBlockEntity chair = helm;
            com.voidreclaimer.ship.ChemicalThrusterBlockEntity main = engine;
            boolean[] told = new boolean[3];
            helper.startSequence().thenIdle(20).thenExecute(() -> {
                told[0] = chair.toldDry();
                main.tank().drain(100_000, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            }).thenIdle(20).thenExecute(() -> {
                told[1] = chair.toldDry();
                player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.NONE);
            }).thenIdle(3).thenExecute(() -> {
                told[2] = chair.toldDry();
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(!told[0], "told the engine is dry while it had fuel");
                helper.assertTrue(told[1], "the engine is dry, and its pilot, holding W, was not told");
                helper.assertTrue(!told[2], "still told after the key was let go, so the next press would say nothing");
                helper.succeed();
            });
        }));
    }

    /**
     * A pilot who gets up from a ship under way keeps its speed, dampener or none, and through the teleport vanilla sends with it: before, they
     * stood still in the world and the hull ran into them (play run 21, 2026-12-23). Two seconds on, flying in the ship's frame, they keep it
     * through a short move of the server's too (relief clearing them of a block), but not through a long one (moved-clear-keeps-speed).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotGettingUpKeepsTheShipsSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(99_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS, player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS).withDampener(false));
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -10), new org.joml.Vector3d());
            Vec3[] up = new Vec3[4];
            double[] left = new double[1];
            var inherited = ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension) player).sable$getInheritedVelocity();
            helper.startSequence().thenExecuteFor(25, () -> com.voidreclaimer.flight.ShipFrame.tick(player, true)).thenExecute(() -> {
                player.stopRiding();
                player.setDeltaMovement(Vec3.ZERO);
                // Sable's own handing over of the ship's speed, before our tick or after it in the same one, does not come on top.
                inherited.set(0.0, 0.0, -0.5);
                com.voidreclaimer.flight.ShipFrame.tick(player, true);
                up[0] = player.getDeltaMovement().scale(20.0);
                left[0] = inherited.length();
                inherited.set(0.0, 0.0, -0.5);
                com.voidreclaimer.flight.ThrusterFlight.travel(player);
                up[3] = player.getDeltaMovement().scale(20.0);
                player.setDeltaMovement(Vec3.ZERO);
                com.voidreclaimer.flight.ShipFrame.serverMoved(player, false, false, false);
                up[1] = player.getDeltaMovement().scale(20.0);
                up[2] = player.position().subtract(ship.logicalPose().transformPosition(new Vec3(ship.logicalPose().rotationPoint().x(),
                        ship.logicalPose().rotationPoint().y(), ship.logicalPose().rotationPoint().z())));
            }).thenExecuteFor(40, () -> {
                com.voidreclaimer.flight.ShipFrame.tick(player, true);
                com.voidreclaimer.flight.ThrusterFlight.travel(player);
            }).thenExecute(() -> {
                Vec3 off = player.position().subtract(ship.logicalPose().transformPosition(new Vec3(ship.logicalPose().rotationPoint().x(),
                        ship.logicalPose().rotationPoint().y(), ship.logicalPose().rotationPoint().z())));
                Vec3 was = player.position();
                Vec3[] moved = new Vec3[2];
                double[] by = {1.0, 9.0};
                for (int i = 0; i < 2; i++) {
                    player.setPos(was.add(0.0, by[i], 0.0));
                    player.setDeltaMovement(Vec3.ZERO);
                    com.voidreclaimer.flight.ShipFrame.serverMoved(player, false, false, false);
                    moved[i] = player.getDeltaMovement().scale(20.0);
                }
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(moved[0].distanceTo(up[0]) < 1.0, "moved clear by a block, the flyer goes " + moved[0] + " b/s, not the ship's " + up[0]);
                helper.assertTrue(moved[1].lengthSqr() == 0.0, "moved 9 blocks off, the flyer keeps " + moved[1] + " b/s");
                helper.assertTrue(up[0].z < -5.0, "getting up from a ship at 10 b/s leaves the pilot at " + up[0] + " b/s");
                helper.assertTrue(left[0] == 0.0, "Sable's inherited speed is still there after the pilot was given the ship's: " + left[0]);
                helper.assertTrue(up[3].distanceTo(up[0]) < 0.5, "with Sable's inherited speed on top the pilot goes " + up[3] + " b/s, not the ship's " + up[0]);
                helper.assertTrue(up[1].distanceTo(up[0]) < 0.01, "the teleport after it leaves the pilot at " + up[1] + " b/s, not " + up[0]);
                helper.assertTrue(off.distanceTo(up[2]) < 1.5, "two seconds on the pilot is " + off + " from the ship's middle, not " + up[2]);
                helper.succeed();
            });
        }));
    }

    /** A passenger who gets up from a Create seat aboard keeps the ship's speed as a pilot does: vanilla zeroes any rider's speed. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPassengerGettingUpKeepsTheShipsSpeed(GameTestHelper helper) {
        gettingUpKeepsTheShipsSpeed(helper, new BlockPos(98_700, 200, 3_000), "create:white_seat");
    }

    /** The same on our own Stool. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPassengerOnAStoolIsCarriedAndKeepsTheShipsSpeed(GameTestHelper helper) {
        gettingUpKeepsTheShipsSpeed(helper, new BlockPos(1_874_000, 200, 3_000), "void_reclaimer:stool");
    }

    private static void gettingUpKeepsTheShipsSpeed(GameTestHelper helper, BlockPos pos, String chair) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos built = pos.offset(1, 1, 0);
        helmShip(helper, pos, false, log -> log.addAll(command(server, space, pos, "setblock " + built.getX() + " " + built.getY() + " " + built.getZ()
                + " " + chair)), log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            BlockPos seat = null;
            for (BlockPos p : com.voidreclaimer.station.StationAssembly.blocksOf(space, ship)) {
                if (space.getBlockState(p).getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock) {
                    seat = p.immutable();
                }
            }
            helper.assertTrue(seat != null, "no " + chair + " aboard: " + log);
            Vec3 where = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(seat));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
            com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(space, seat, player);
            helper.assertTrue(player.isPassenger(), "the passenger could not sit at " + seat);
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -10), new org.joml.Vector3d());
            helper.startSequence().thenExecuteFor(25, () -> com.voidreclaimer.flight.ShipFrame.tick(player, true)).thenExecute(() -> {
                boolean seated = player.isPassenger();
                player.stopRiding();
                player.setDeltaMovement(Vec3.ZERO);
                com.voidreclaimer.flight.ShipFrame.tick(player, true);
                Vec3 up = player.getDeltaMovement().scale(20.0);
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(seated, "the passenger was off the seat before getting up");
                helper.assertTrue(up.z < -5.0, "getting up from a seat aboard a ship at 10 b/s leaves the passenger at " + up + " b/s");
                helper.succeed();
            });
        }));
    }

    /**
     * Who gets up from a ship under way is given its speed only where they go by their own speed: a body with its thrusters off drifts on at it,
     * one that vanilla moves (a walker on a deck over ruined Earth, here a creative body without thrusters) is left as it is, as Sable carries it
     * at the deck's speed already, and the server's side of a flyer is left alone too.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyABodyThatFliesOrDriftsGetsUpAtTheShipsSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(98_500, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var settings = com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS;
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            com.voidreclaimer.ship.HelmBlockEntity helm = null;
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                helm = space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity found ? found : helm;
            }
            com.voidreclaimer.ship.HelmBlockEntity chair = helm;
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -10), new org.joml.Vector3d());
            Vec3[] up = new Vec3[4];
            boolean[] drifts = new boolean[2];
            helper.startSequence().thenExecuteFor(25, () -> com.voidreclaimer.flight.ShipFrame.tick(player, true)).thenExecute(() -> {
                player.setData(settings, player.getData(settings).withThrustersOff(true));
                up[0] = getUp(player, true);
                drifts[0] = com.voidreclaimer.space.hold.Drift.isDrifting(player);
                com.voidreclaimer.space.hold.Drift.stop(player);
                player.setData(settings, player.getData(settings).withThrustersOff(false));
                chair.seat(player);
                com.voidreclaimer.flight.ShipFrame.tick(player, true);
                up[1] = getUp(player, false);
                chair.seat(player);
                com.voidreclaimer.flight.ShipFrame.tick(player, true);
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                player.setData(settings, player.getData(settings).withCreativeThrusters(false));
                up[2] = getUp(player, true);
                drifts[1] = com.voidreclaimer.space.hold.Drift.isDrifting(player);
                com.voidreclaimer.flight.ShipFrame.serverMoved(player, false, false, false);
                up[3] = player.getDeltaMovement().scale(20.0);
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(up[0].z < -5.0 && drifts[0], "with its thrusters off a pilot gets up at " + up[0] + " b/s, drifting " + drifts[0]);
                helper.assertTrue(up[1].lengthSqr() == 0.0, "the server gave a flyer the speed " + up[1] + ", which is its client's to hold");
                helper.assertTrue(up[2].lengthSqr() == 0.0 && !drifts[1], "a body vanilla moves gets up at " + up[2] + " b/s on top of the deck's carry");
                helper.assertTrue(up[3].lengthSqr() == 0.0, "a teleport gave a body vanilla moves " + up[3] + " b/s");
                helper.succeed();
            });
        }));
    }

    /** Gets {@code player} up as vanilla does, at no speed, and gives the speed in blocks a second a tick of its frame leaves it. */
    private static Vec3 getUp(ServerPlayer player, boolean own) {
        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        com.voidreclaimer.flight.ShipFrame.tick(player, own);
        return player.getDeltaMovement().scale(20.0);
    }

    /**
     * A body keeping up with a ship goes at the ship's speed, and what it reports when it touches the hull is that speed. The server's hull has
     * moved on from where the client drew it, and finding none ahead must not make that a crash at the ship's whole speed.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void keepingUpWithAShipIsNoCrash(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_800, 200, 15_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            com.voidreclaimer.flight.ShipFrame.tick(player);
            player.stopRiding();
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -15), new org.joml.Vector3d());
            TestPlayers.endSpawnProtection(player);
            helper.startSequence().thenExecuteFor(10, () -> {
                com.voidreclaimer.flight.ShipFrame.tick(player);
                com.voidreclaimer.flight.ThrusterFlight.travel(player);
            }).thenExecute(() -> {
                player.setPos(player.getX() + 8.0, player.getY(), player.getZ());
                com.voidreclaimer.flight.ShipFrame.tick(player);
                // Worn to half, so a crash takes health at once (G-force, step 3c: a fresh body's crash wears it first).
                CrashGameTests.wornToHalf(player);
                float health = player.getHealth();
                com.voidreclaimer.body.BodyCrash.heard(player, new Vec3(0.0, 0.0, -0.75));
                float after = player.getHealth();
                double owed = com.voidreclaimer.flight.GForceMeter.track(player).owe(0.0);
                player.setHealth(health);
                BlockPos rock = BlockPos.containing(player.position().add(0.0, 0.2, -0.85));
                space.setBlock(rock, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                com.voidreclaimer.body.BodyCrash.heard(player, new Vec3(0.0, 0.0, -0.75));
                float onRock = player.getHealth();
                space.setBlock(rock, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(after == health, "keeping up with a ship cost " + (health - after) + " health");
                helper.assertTrue(owed == 0.0, "keeping up with a ship left " + owed + " harm owed");
                helper.assertTrue(onRock < health, "real rock in the way cost nothing: a body beside a ship can still crash");
                helper.succeed();
            });
        }));
    }

    /**
     * A client's moves come in bunches, and beside a fast ship each one carries the ship's speed: that is no speeding. When a body really is too
     * fast and gets pulled back, it keeps the ship's speed, or the ship would leave it behind for good.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSpeedCheckGoesByTheShipABodyFliesWith(GameTestHelper helper) {
        BlockPos pos = new BlockPos(96_300, 200, 18_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            com.voidreclaimer.flight.ShipFrame.tick(player);
            player.stopRiding();
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -30), new org.joml.Vector3d());
            boolean[] pulled = new boolean[1];
            Vec3[] kept = new Vec3[1];
            java.util.function.DoubleConsumer step = times -> {
                Vec3 wanted = player.position().add(new Vec3(0.0, 0.0, -1.5 * times));
                player.setPos(wanted);
                player.doTick();
                if (player.position().distanceTo(wanted) > 0.5 && !pulled[0]) {
                    pulled[0] = true;
                    kept[0] = player.getDeltaMovement();
                }
            };
            helper.startSequence().thenExecuteFor(25, () -> step.accept(1.6)).thenExecute(() -> {
                helper.assertFalse(pulled[0], "a body going a little faster than its ship was pulled back");
            }).thenExecuteFor(25, () -> step.accept(2.4)).thenExecute(() -> {
                TestPlayers.remove(player);
                removeShip(server, space, pos);
                helper.assertTrue(pulled[0], "a body far faster than its ship was not pulled back");
                helper.assertTrue(kept[0].z < -1.0, "pulled back, the body lost the ship's speed: " + kept[0]);
                helper.succeed();
            });
        }));
    }

    /** The fuel of the thruster at {@code pos} as the level sees it, or -1 when the level sees no thruster there. */
    private static int fuelAt(ServerLevel space, BlockPos pos) {
        return space.getBlockEntity(pos) instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity thruster ? thruster.tank().getFluidAmount() : -1;
    }

    /**
     * Minecraft's chunk lookup remembers the last chunks it found, and Sable changes a plot's chunks without telling it. A ship
     * built in the tick another ship left that plot had its block entities' data loaded into the old ship's chunk, so it set off
     * with empty thrusters. In a batch of its own, so that the second ship is the next to want a plot.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "plot_freed_this_tick")
    public static void aShipTakingAPlotFreedThisTickKeepsItsFuel(GameTestHelper helper) {
        BlockPos first = new BlockPos(95_000, 200, 3_000);
        BlockPos second = new BlockPos(95_000, 200, 3_300);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(first.getX() >> 4, first.getZ() >> 4, true);
        space.setChunkForced(second.getX() >> 4, second.getZ() >> 4, true);
        List<String> log = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            thrusterHull(server, space, first, false, true, log);
            thrusterHull(server, space, second, true, true, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, first, "sable assemble connected " + first.getX() + " " + first.getY() + " " + first.getZ()));
                helper.runAfterDelay(5, () -> {
                    nameShip(server, space, first);
                    BlockPos spot = com.voidreclaimer.ship.Ships.thrustersOf(space, shipNamed(space, first)).get(0).getBlockPos();
                    removeShip(server, space, first);
                    // The removed ship's blocks are gone at once, not at the next tick.
                    boolean gone = space.getBlockState(spot).isAir();
                    log.addAll(command(server, space, second, "sable assemble connected " + second.getX() + " " + second.getY() + " " + second.getZ()));
                    boolean samePlot = fuelAt(space, spot) >= 0;
                    helper.runAfterDelay(20, () -> {
                        int fuel = fuelAt(space, spot);
                        nameShip(server, space, second);
                        removeShip(server, space, second);
                        if (!samePlot) {
                            helper.fail("the second ship did not take the first one's plot, so this checks nothing; setup: " + log);
                        } else if (!gone) {
                            helper.fail("the level still saw the removed ship's block at " + spot + "; setup: " + log);
                        } else if (fuel <= 0) {
                            helper.fail("the ship lost its fuel: " + fuel + " mB; setup: " + log);
                        } else {
                            helper.succeed();
                        }
                    });
                });
            });
        });
    }

    /**
     * A look at a plot chunk that does not exist yet finds Sable's shared empty chunk, and Minecraft's chunk lookup remembers
     * that. Docking clamps and Create Propulsion's thruster raycasts look at such places as they tick. Assembling a ship there
     * then lost every block entity's data: the level could not see the new block entity, so nothing was loaded into it, and the
     * old one had been emptied already. In a batch of its own: the first ship only shows which plot is next.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "plot_looked_at_first")
    public static void aShipKeepsItsContentsWhenItsPlotWasLookedAtFirst(GameTestHelper helper) {
        BlockPos first = new BlockPos(96_000, 200, 3_000);
        BlockPos second = new BlockPos(96_000, 200, 3_300);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(first.getX() >> 4, first.getZ() >> 4, true);
        space.setChunkForced(second.getX() >> 4, second.getZ() >> 4, true);
        List<String> log = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            thrusterHull(server, space, first, true, true, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, first, "sable assemble connected " + first.getX() + " " + first.getY() + " " + first.getZ()));
                helper.runAfterDelay(5, () -> {
                    nameShip(server, space, first);
                    BlockPos spot = com.voidreclaimer.ship.Ships.thrustersOf(space, shipNamed(space, first)).get(0).getBlockPos();
                    removeShip(server, space, first);
                    thrusterHull(server, space, second, true, true, log);
                    BlockPos barrel = second.north(2);
                    log.addAll(command(server, space, second, "setblock " + barrel.getX() + " " + barrel.getY() + " " + barrel.getZ() + " minecraft:barrel"));
                    ((net.minecraft.world.level.block.entity.BarrelBlockEntity) space.getBlockEntity(barrel)).setItem(0,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
                    helper.runAfterDelay(20, () -> {
                        space.getChunkAt(spot);
                        log.addAll(command(server, space, second, "sable assemble connected " + second.getX() + " " + second.getY() + " " + second.getZ()));
                        helper.runAfterDelay(20, () -> {
                            int fuel = fuelAt(space, spot);
                            int diamonds = space.getBlockEntity(spot.north(2)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity kept
                                    ? kept.getItem(0).getCount() : -1;
                            nameShip(server, space, second);
                            removeShip(server, space, second);
                            if (fuel <= 0 || diamonds != 7) {
                                helper.fail("the ship lost its contents: fuel " + fuel + ", diamonds " + diamonds + "; setup: " + log);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        });
    }

    /** Ticks per the player's turn to be left alone after the ship is gone: the chunk has to become entity-ticking first. */
    private static final int UNSEAT_TICKS = 40;

    /** Runs the player's own tick once per game tick for {@code ticks} ticks, then {@code then}. */
    private static void tickPlayer(GameTestHelper helper, MinecraftServer server, java.util.UUID player, int ticks, Runnable then) {
        ServerPlayer now = server.getPlayerList().getPlayer(player);
        if (now != null) {
            now.doTick();
        }
        if (ticks <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> tickPlayer(helper, server, player, ticks - 1, then));
        }
    }

    /** The Helm on the test ship at {@code pos}, or null. */
    private static com.voidreclaimer.ship.HelmBlockEntity helmOf(ServerLevel space, BlockPos pos) {
        var ship = shipNamed(space, pos);
        if (ship == null) {
            return null;
        }
        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                return helm;
            }
        }
        return null;
    }

    /** The arrow keys open the bow jet: the ship starts turning. No key, no turn and no move. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatedPilotYawsWithTheArrowKeysAndNothingHappensWithoutKeys(GameTestHelper helper) {
        BlockPos pos = new BlockPos(88_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            whenAboardTicks(helper, space, pos, SAMPLE_TICKS, () -> {
                List<String> idle = command(server, space, pos, "sable info " + shipSelector(pos));
                double idleSpin = angularSpeed(idle);
                Vec3 idlePos = position(idle);
                // Now hold yaw right: the jet at the bow pushes east, ahead of the centre of mass, which turns the nose
                // right (torque about -Y); the allocator refuses to open it for yaw left.
                player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT,
                        com.voidreclaimer.ship.PilotInput.of(false, false, false, false, false, false, false, false, false, false, false, true));
                helper.runAfterDelay(SAMPLE_TICKS, () -> {
                    List<String> info = command(server, space, pos, "sable info " + shipSelector(pos));
                    double spin = angularSpeed(info);
                    removeShip(server, space, pos);
                    TestPlayers.remove(player);
                    if (idleSpin > TURNING || idlePos != null && idlePos.distanceTo(Vec3.atCenterOf(pos)) > 2.0) {
                        helper.fail("the ship moved with no keys held: spin " + idleSpin + ", at " + idlePos + "; setup: " + log);
                    } else if (spin < TURNING) {
                        helper.fail("yaw did not turn the ship: angular speed " + spin + "; info: " + info);
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /**
     * The holds. A ship built like the Helm ship but with thrusters both ways (a bow thruster engineLeft back, a jet each side
     * at the bow) is given a shove and a spin after assembly; with the dampener and the RCS lock on, the seated pilot's
     * Helm brings it to a stop without any key held. With both off it keeps drifting and spinning.
     */
    private static void holdShip(GameTestHelper helper, BlockPos pos, boolean holdsOn, java.util.function.Consumer<List<String>> then) {
        holdShip(helper, pos, holdsOn, (player, ship) -> {
            // The shove and the spin, straight into the physics body.
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -3), new org.joml.Vector3d(0, 1.0, 0));
        }, then);
    }

    /**
     * Runs {@code step} for {@code ticks} ticks, then {@code done}. One task at a time: the test's task map is walked while tasks run,
     * so queuing many at once makes it grow mid-walk, which runs the current task over again.
     */
    private static void eachTick(GameTestHelper helper, int ticks, Runnable step, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        step.run();
        helper.runAfterDelay(1, () -> eachTick(helper, ticks - 1, step, done));
    }

    /** Tells a real ship to turn for a while, then reports where its nose and right wing point, in the world. */
    private static void turnTest(GameTestHelper helper, BlockPos pos, int ticks, java.util.function.Consumer<ServerPlayer> everyTick, java.util.function.Consumer<ServerPlayer> first,
                                 java.util.function.BiConsumer<org.joml.Vector3d, org.joml.Vector3d> check) {
        org.joml.Vector3d nose = new org.joml.Vector3d();
        org.joml.Vector3d wing = new org.joml.Vector3d();
        holdShip(helper, pos, true, (player, ship) -> {
            first.accept(player);
            eachTick(helper, ticks, () -> everyTick.accept(player), () -> {
                com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 0, -1), nose);
                com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(1, 0, 0), wing);
            });
        }, log -> {
            check.accept(nose, wing);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theMouseTurnsTheShipAtTheHelm(GameTestHelper helper) {
        turnTest(helper, new BlockPos(107_000, 200, 3_000), TURN_TICKS,
                player -> player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_MOUSE, new com.voidreclaimer.ship.PilotMouse(3f, 0f)),
                player -> {},
                (nose, wing) -> helper.assertTrue(nose.x > 0.1, "moving the mouse right should swing the nose east: " + nose));
    }

    /** A ship with a Helm, a gyroscope and no thrusters, held tilted so a world-frame slip would show. */
    /** A launcher on a ship faces the way the ship has turned it, and reaches from where the ship took it. A Swivel Bearing does the same to one. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTurnedLauncherFiresTheWayItFaces(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_400, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:probe_launcher[facing=north]");
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).teleport(ship.logicalPose().position(), new org.joml.Quaterniond().rotateY(Math.PI / 2.0));
                    whenAboardTicks(helper, space, pos, 3, () -> {
                        BlockPos plot = null;
                        for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                            if (space.getBlockState(block).is(com.voidreclaimer.registry.ModBlocks.PROBE_LAUNCHER.get())) {
                                plot = block.immutable();
                            }
                        }
                        helper.assertTrue(plot != null, "no launcher aboard");
                        var launcher = (com.voidreclaimer.probe.ProbeLauncherBlockEntity) space.getBlockEntity(plot);
                        var heading = launcher.heading();
                        var expected = com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0.0, 0.0, -1.0));
                        helper.assertTrue(Math.abs(heading.z) < 0.2 && Math.abs(heading.x) > 0.9, "it still faces " + heading);
                        helper.assertTrue(heading.distanceTo(new net.minecraft.world.phys.Vec3(expected.x, expected.y, expected.z)) < 0.01, "it faces " + heading + ", the ship says " + expected);
                        launcher.setBlind(true);
                        var from = ship.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(plot));
                        var aim = launcher.aim();
                        double reach = from.distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(aim));
                        helper.assertTrue(Math.abs(reach - launcher.range()) < 4.0, "it reaches " + reach + " of " + launcher.range() + ", from " + from + " to " + aim);
                        removeShip(server, space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void gyroShip(GameTestHelper helper, BlockPos pos, org.joml.Quaterniond tilt, java.util.function.Consumer<dev.ryanhcode.sable.sublevel.ServerSubLevel> check) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:reaction_wheel_gyroscope");
            ((com.voidreclaimer.ship.GyroscopeBlockEntity) space.getBlockEntity(pos.below())).energy().receiveEnergy(4000, false);
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                    body.teleport(ship.logicalPose().position(), tilt);
                    ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(false, false, false, false, false, false, false, false, false, false, false, true));
                    player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS, com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(false).withRcsLock(false));
                    // Soon: a small ship in a long turn tumbles, as any free body does, and that says nothing about the axis it was pushed on.
                    whenAboardTicks(helper, space, pos, 8, () -> {
                        check.accept(ship);
                        removeShip(server, space, pos);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void turnsAboutItsOwnUp(GameTestHelper helper, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        var spin = body.getAngularVelocity(new org.joml.Vector3d());
        var up = com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 1, 0));
        helper.assertTrue(spin.length() > 0.02, "the gyroscope did not turn the ship: spin " + spin);
        // 12 degrees per second squared for half a second at most: a raw torque on a ship this small would be many times that.
        helper.assertTrue(spin.length() < 0.25, "it spun far faster than its rate: " + spin);
        helper.assertTrue(Math.abs(spin.normalize(new org.joml.Vector3d()).dot(up)) > 0.9, "it turned about " + spin + ", not its own up " + up);
        helper.assertTrue(body.getLinearVelocity(new org.joml.Vector3d()).length() < 0.05, "it pushed the ship: " + body.getLinearVelocity(new org.joml.Vector3d()));
    }

    /** With no thrusters at all, a Helm's yaw key turns the ship about its own up, and doesn't push it. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "gyroscope")
    public static void aGyroscopeTurnsAShipWithNoThrusters(GameTestHelper helper) {
        gyroShip(helper, new BlockPos(183_000, 200, 0), new org.joml.Quaterniond(), ship -> turnsAboutItsOwnUp(helper, ship));
    }

    /** The same on a ship lying on its side: Sable's torque call is in the ship's own frame, and a turn into the world's frame first would show here. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "gyroscope")
    public static void aGyroscopeTurnsATiltedShipAboutItsOwnAxis(GameTestHelper helper) {
        gyroShip(helper, new BlockPos(183_400, 200, 0), new org.joml.Quaterniond().rotateX(Math.PI / 2.0), ship -> turnsAboutItsOwnUp(helper, ship));
    }

    /** A short ship in open space, then {@code act} with it and a big body on its way to it, the body's nose touching. */
    private static void bodyAtAShip(GameTestHelper helper, BlockPos pos, org.joml.Quaterniond tilt, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -3; chunks <= 3; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + z + " " + (x + 1) + " " + (y + 1) + " " + z + " minecraft:stone");
            helper.runAfterDelay(5, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).teleport(ship.logicalPose().position(), tilt);
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 0.5, z - 40.5);
                    com.voidreclaimer.body.Bodies.store(player, TestBodies.of(helper, TestBodies.FREIGHTER));
                    player.setYRot(0f);
                    player.setXRot(0f);
                    Vec3 on = new Vec3(0.0, 0.0, 0.05);
                    for (double back = 40.0; back > 0.0 && com.voidreclaimer.body.BoxCollision.shipAhead(player, on) == null; back -= 0.05) {
                        player.setPos(x + 0.5, y + 0.5, z - back);
                    }
                    helper.assertTrue(com.voidreclaimer.body.BoxCollision.shipAhead(player, on) != null, "the body never reached the ship");
                    act.accept(player, ship);
                    helper.runAfterDelay(10, () -> {
                        removeShip(server, space, pos);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static Vec3 velocityOf(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var speed = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /** A body that runs into a ship shoves it the way it was going, and never faster than it was going. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aBigBodyPushesAShipItHits(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(184_000, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
            helper.runAfterDelay(6, () -> {
                Vec3 speed = velocityOf(ship);
                helper.assertTrue(speed.z > 0.5, "the ship did not move away from the body: " + speed);
                helper.assertTrue(speed.z <= 5.01, "it went faster than the body, at 5 blocks a second: " + speed);
                double most = 5.0 * com.voidreclaimer.Config.BODY_PUSH_MOST.get() + 0.05;
                helper.assertTrue(speed.z <= most, "one hit gave this light ship " + speed.z + " blocks a second, over the " + most + " it may have");
            });
        });
    }

    /** The same on a ship turned a quarter of the way round: the push goes the way the body was going, not the way the ship points. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aPushGoesTheWayTheBodyWasGoing(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(185_200, 200, 0), new org.joml.Quaterniond().rotateY(Math.PI / 4.0), (player, ship) -> {
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
            helper.runAfterDelay(6, () -> {
                Vec3 speed = velocityOf(ship);
                helper.assertTrue(speed.z > 0.5 && Math.abs(speed.x) < speed.z * 0.25, "the ship went the wrong way: " + speed);
            });
        });
    }

    /** A client can't push what isn't there, and a listener can refuse. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aPushNeedsAShipInReachAndCanBeRefused(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(184_400, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            player.addTag(TestEventListeners.NO_SHIP_PUSH);
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
            player.removeTag(TestEventListeners.NO_SHIP_PUSH);
            // Towards it, from a few blocks short: a client can say what it likes, and the body isn't touching.
            player.setPos(player.getX(), player.getY(), player.getZ() - 6.0);
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
            helper.runAfterDelay(6, () -> helper.assertTrue(velocityOf(ship).length() < 0.01, "it moved: " + velocityOf(ship)));
        });
    }

    /** Sets a ship off away from the body and has the body catch it, a hair short of the hull, then {@code act}. */
    private static void catching(GameTestHelper helper, BlockPos pos, double shipSpeed, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act) {
        bodyAtAShip(helper, pos, new org.joml.Quaterniond(), (player, ship) -> {
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0.0, 0.0, shipSpeed), new org.joml.Vector3d());
            helper.runAfterDelay(4, () -> {
                Vec3 on = new Vec3(0.0, 0.0, 0.05);
                for (int step = 0; step < 200 && com.voidreclaimer.body.BoxCollision.shipAhead(player, on) == null; step++) {
                    player.setPos(player.position().add(on));
                }
                act.accept(player, ship);
            });
        });
    }

    /** The client says how fast the body was going, and it's the server that takes off the hull's speed: a big figure against a ship nearly as fast is a small push. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aPushGoesByTheClosingSpeed(GameTestHelper helper) {
        catching(helper, new BlockPos(186_000, 200, 0), 4.0, (player, ship) -> {
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
            helper.runAfterDelay(4, () -> {
                double speed = velocityOf(ship).z;
                helper.assertTrue(speed > 4.2 && speed <= 5.01, "a body at 5 caught a ship at 4 and left it at " + speed);
            });
        });
    }

    /** A hull pulling away can't be pushed, whatever the body says. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aShipPullingAwayIsNotPushed(GameTestHelper helper) {
        catching(helper, new BlockPos(186_400, 200, 0), 4.0, (player, ship) -> {
            com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.1));
            helper.runAfterDelay(4, () -> helper.assertTrue(Math.abs(velocityOf(ship).z - 4.0) < 0.1, "a body at 2 pushed a ship at 4 to " + velocityOf(ship).z));
        });
    }

    /** A hit at a speed that would hurt on rock costs nothing here: a ship this light gives way, so the body hardly loses any speed. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aLightShipGivesWayInACrash(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(186_800, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            CrashGameTests.wornToHalf(player);
            float health = player.getHealth();
            TestPlayers.endSpawnProtection(player);
            com.voidreclaimer.body.BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.75));
            helper.assertTrue(player.getHealth() == health, "a 15 block a second hit on a ship of mass " + ship.getMassTracker().getMass() + " cost " + (health - player.getHealth()) + " health");
            helper.assertTrue(com.voidreclaimer.flight.GForceMeter.track(player).owe(0.0) == 0.0, "a ship that gave way left harm owed");
        });
    }

    /** Only the share set in config acts where the hit lands. Its own batch, since it changes that setting. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPushSpin")
    public static void anOffCentreHitTurnsAShipByItsShare(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(187_200, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            double share = com.voidreclaimer.Config.BODY_PUSH_SPIN.get();
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            player.setPos(player.getX() + 1.3, player.getY(), player.getZ());
            try {
                com.voidreclaimer.Config.BODY_PUSH_SPIN.set(0.0);
                com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
                helper.runAfterDelay(2, () -> {
                    double none = body.getAngularVelocity(new org.joml.Vector3d()).length();
                    helper.assertTrue(none < 0.01, "a hit with no share in the turn still spun the ship at " + none);
                    com.voidreclaimer.Config.BODY_PUSH_SPIN.set(1.0);
                    com.voidreclaimer.ship.ShipPush.heard(player, new Vec3(0.0, 0.0, 0.25));
                    com.voidreclaimer.Config.BODY_PUSH_SPIN.set(share);
                });
                helper.runAfterDelay(4, () -> {
                    double spin = body.getAngularVelocity(new org.joml.Vector3d()).length();
                    helper.assertTrue(spin > 0.01, "an off-centre hit with its whole share in the turn did not spin the ship: " + spin);
                });
            } finally {
                helper.runAfterDelay(5, () -> com.voidreclaimer.Config.BODY_PUSH_SPIN.set(share));
            }
        });
    }

    /** Running up behind a moving hull at a closing speed under the one a crash harms from is no crash, however fast the two are going. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aCrashGoesByTheClosingSpeed(GameTestHelper helper) {
        catching(helper, new BlockPos(187_000, 200, 0), 8.0, (player, ship) -> {
            CrashGameTests.wornToHalf(player);
            float health = player.getHealth();
            TestPlayers.endSpawnProtection(player);
            com.voidreclaimer.body.BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.5));
            helper.assertTrue(player.getHealth() == health, "a closing speed of 2 cost " + (health - player.getHealth()) + " health");
            helper.assertTrue(com.voidreclaimer.flight.GForceMeter.track(player).owe(0.0) == 0.0, "a closing speed of 2 left harm owed");
        });
    }

    /** A ship that gets deep into a still body shoves it clear over a few ticks, and doesn't stop trying however deep it is. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aMovingShipShovesAStillBody(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(184_800, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            player.setPos(player.getX(), player.getY(), player.getZ() + 0.75);
            com.voidreclaimer.body.BodyTurning.turn(player);
            for (int tick = 0; tick < 12; tick++) {
                player.tickCount++;
                Vec3 push = com.voidreclaimer.body.BodyTurning.turn(player);
                helper.assertTrue(push.length() <= 0.2501, "it jumped " + push);
                player.setPos(player.position().add(push));
            }
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.shipAhead(player, Vec3.ZERO) == null, "the body is still in the ship at z " + player.getZ());
        });
    }

    /** Catching a moving ship loses only the speed the two close at: the body goes on at the hull's speed, and the hit is no harder than that. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aBodyCatchingAShipLosesOnlyTheClosingSpeed(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(185_600, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(0.0, 0.0, 4.0), new org.joml.Vector3d());
            helper.runAfterDelay(4, () -> {
                // The ship has drawn ahead: this is a body catching it, a hair short of the hull, at 10 blocks a second against its 4.
                Vec3 on = new Vec3(0.0, 0.0, 0.05);
                for (int step = 0; step < 200 && com.voidreclaimer.body.BoxCollision.shipAhead(player, on) == null; step++) {
                    player.setPos(player.position().add(on));
                }
                Vec3 kept = com.voidreclaimer.body.BoxCollision.move(player, new Vec3(0.0, 0.0, 0.5)).speed();
                helper.assertTrue(Math.abs(kept.z - 0.2) < 0.05, "it went on at " + kept + " a tick, against a hull doing 0.2");
            });
        });
    }

    /** A ship's history starts when a body comes near, not when it touches: a body back on a hull after a gap has the hull's real speed at once. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "bodyPush")
    public static void aBodyKeepsTrackOfAShipBeforeTouchingIt(GameTestHelper helper) {
        bodyAtAShip(helper, new BlockPos(187_600, 200, 0), new org.joml.Quaterniond(), (player, ship) -> {
            player.setPos(player.getX(), player.getY(), player.getZ() - 40.0);
            int before = com.voidreclaimer.body.ShipMotion.history(player.level(), ship);
            helper.assertTrue(before == 0, "the test needs a ship with no history yet, and it had " + before);
            for (int tick = 1; tick <= 6; tick++) {
                helper.runAfterDelay(tick, () -> com.voidreclaimer.body.BoxCollision.move(player, Vec3.ZERO));
            }
            helper.runAfterDelay(8, () -> {
                int seen = com.voidreclaimer.body.ShipMotion.history(player.level(), ship);
                helper.assertTrue(seen == 5, "a still body 40 blocks off saw " + seen + " ticks of the ship, not 5");
            });
        });
    }

    /** A short ship, a body 10 blocks short of it looking at it, and {@code act}. */
    private static void beamAtAShip(GameTestHelper helper, BlockPos pos, org.joml.Quaterniond tilt, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act) {
        beamAtAShip(helper, pos, tilt, 1, 1, act);
    }

    /** As above, the ship a stone block {@code 2 * half + 1} wide and high and {@code deep} long, away from the body. */
    private static void beamAtAShip(GameTestHelper helper, BlockPos pos, org.joml.Quaterniond tilt, int half, int deep,
            java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - half) + " " + (y - half) + " " + z + " " + (x + half) + " " + (y + half) + " " + (z + deep - 1) + " minecraft:stone");
            helper.runAfterDelay(5, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).teleport(ship.logicalPose().position(), tilt);
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 0.5 - 1.62, z - 9.5);
                    player.setYRot(0f);
                    player.setXRot(0f);
                    helper.runAfterDelay(2, () -> {
                        act.accept(player, ship);
                        helper.runAfterDelay(10, () -> {
                            removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    private static Vec3 beamedSpeed(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var speed = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /** A tug brings a small ship toward the body, on a ship turned to the side as well, and one tug is a small one; with no power it says so. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "tractor")
    public static void aTractorBeamTugsASmallShip(GameTestHelper helper) {
        beamAtAShip(helper, new BlockPos(186_800, 200, 0), new org.joml.Quaterniond().rotateY(Math.PI / 6.0), (player, ship) -> {
            var energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            player.setData(com.voidreclaimer.registry.ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(0f, energy.capacity(), true));
            var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            helper.assertTrue(!com.voidreclaimer.ship.TractorBeam.drag(player), "it tugged with no power");
            helper.assertTrue(said.size() == 1 && said.get(0) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay()
                    && line.content().equals(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.tractor_beam.no_power")), "with no power it said " + said);
            player.setData(com.voidreclaimer.registry.ModAttachments.ENERGY, energy);
            helper.assertTrue(com.voidreclaimer.ship.TractorBeam.drag(player), "it found no ship ahead");
            helper.runAfterDelay(5, () -> {
                Vec3 speed = beamedSpeed(ship);
                helper.assertTrue(speed.z < -0.2 && speed.z > -1.0 && Math.abs(speed.x) < 0.2, "the ship didn't come straight in at about 0.5: " + speed);
            });
        });
    }

    /** A ship over the limit stays where it is: 100 stone, 200 mass, beside a Drone's 50. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "tractorHeavy")
    public static void aTractorBeamWontDragAHeavyShip(GameTestHelper helper) {
        beamAtAShip(helper, new BlockPos(187_200, 200, 0), new org.joml.Quaterniond(), 2, 4, (player, ship) -> {
            boolean dragged = com.voidreclaimer.ship.TractorBeam.drag(player);
            helper.assertTrue(!dragged, "it dragged a ship over the limit");
            helper.runAfterDelay(5, () -> helper.assertTrue(beamedSpeed(ship).length() < 0.01, "the heavy ship moved: " + beamedSpeed(ship)));
        });
    }

    /**
     * The limit goes by the body's size class (the owner's answer, row n1207c-more-min-size): a Drone's Tractor Beam won't drag a vessel of
     * 75 stone, 150 mass (Sable weighs stone at 2), and a Mech's does.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "tractorBySize")
    public static void aDroneCantDragWhatAMechCan(GameTestHelper helper) {
        beamAtAShip(helper, new BlockPos(193_200, 200, 0), new org.joml.Quaterniond(), 2, 3, (player, ship) -> {
            double mass = ship.getMassTracker().getMass();
            helper.assertTrue(mass > 50.0 && mass <= 200.0, "the test needs a vessel between a Drone's and a Mech's limit, and it weighs " + mass);
            helper.assertTrue(com.voidreclaimer.body.Bodies.stats(player).size().equals(com.voidreclaimer.body.BuiltinBodies.DRONE_SIZE), "the body isn't a Drone");
            helper.assertTrue(com.voidreclaimer.ship.TractorBeam.mostMass(player) == 50.0, "a Drone drags up to " + com.voidreclaimer.ship.TractorBeam.mostMass(player));
            helper.assertTrue(!com.voidreclaimer.ship.TractorBeam.drag(player), "a Drone dragged a vessel of " + mass);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(beamedSpeed(ship).length() < 0.01, "the vessel moved for the Drone: " + beamedSpeed(ship));
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                helper.assertTrue(com.voidreclaimer.ship.TractorBeam.mostMass(player) == 200.0, "a Mech drags up to " + com.voidreclaimer.ship.TractorBeam.mostMass(player));
                helper.assertTrue(com.voidreclaimer.ship.TractorBeam.drag(player), "a Mech didn't drag a vessel of " + mass);
                helper.runAfterDelay(3, () -> helper.assertTrue(beamedSpeed(ship).z < -0.1, "the vessel didn't come in for the Mech: " + beamedSpeed(ship)));
            });
        });
    }

    /** Our cloth is an envelope to Aeronautics and Sable, which go by tags: the names can't drift unseen. */
    @GameTest(template = "empty")
    public static void ourAirshipBlocksCountForAeronautics(GameTestHelper helper) {
        var envelope = com.voidreclaimer.registry.ModBlocks.AIRSHIP_ENVELOPE.get().defaultBlockState();
        var airtight = net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "airtight"));
        var superLight = net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sable", "super_light"));
        var light = net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sable", "light"));
        helper.assertTrue(envelope.is(airtight), "it holds no gas");
        helper.assertTrue(envelope.is(superLight), "it weighs as much as a block");
        helper.assertTrue(com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get().defaultBlockState().is(light), "the hull is heavy");
        helper.succeed();
    }

    /**
     * The debug readout on a ship that is turning: it has to say something a person can tune from. Read while the spin still builds: a
     * ship that has reached the mouse's rate spins steadily, and a steady spin has no lag to measure.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theHelmDebugReadoutSaysWhatHappened(GameTestHelper helper) {
        BlockPos pos = new BlockPos(152_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        turnTest(helper, pos, BUILDING_TICKS,
                player -> {
                    player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_MOUSE, new com.voidreclaimer.ship.PilotMouse(3f, 0f));
                    if (player.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat seat && space.getBlockEntity(seat.helmPos()) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                        // Read while it turns: a ship that has stopped has nothing in its last two seconds.
                        lastReadout[0] = String.join(" | ", helm.trace().lines(space.getGameTime()));
                    }
                },
                player -> {},
                (nose, wing) -> {
                    helper.assertTrue(lastReadout[0].contains("Steering: mouse") && lastReadout[0].contains("Lag: about"), lastReadout[0]);
                });
    }

    /**
     * The review's case: with both engines wide open on W, a turn has to throttle one back, and this ship has nothing else to turn with.
     * Twenty ticks at 3 degrees: a ship that follows the mouse for {@link #TURN_TICKS} comes half round, its nose off east again, and
     * its engines, which push a little under its middle, have pitched it over by then with nothing to stop them.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theMouseStillTurnsAShipUnderFullThrust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(150_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        twoEngineShip(helper, pos, com.voidreclaimer.ship.PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false), (player, ship) ->
                eachTick(helper, 20, () -> player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_MOUSE, new com.voidreclaimer.ship.PilotMouse(3f, 0f)), () -> {
                    org.joml.Vector3d nose = com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 0, -1));
                    removeShip(server, space, pos);
                    TestPlayers.remove(player);
                    helper.assertTrue(nose.x > 0.1, "full thrust stopped the mouse turning the ship: " + nose);
                    helper.succeed();
                }));
    }

    /**
     * The dampener takes the last of a drift off each axis on its own. This ship pushes north and nothing else: sliding east at 2 blocks
     * a second, which it can do nothing about, it still loses a slow drift south. Waiting for every axis to be slow left that for good.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFastAxisDoesNotKeepASlowOneDrifting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(150_500, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        twoEngineShip(helper, pos, com.voidreclaimer.ship.PilotInput.NONE, (player, ship) -> {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(2, 0, 0.03), new org.joml.Vector3d());
            helper.runAfterDelay(20, () -> {
                org.joml.Vector3d speed = body.getLinearVelocity(new org.joml.Vector3d());
                removeShip(server, space, pos);
                TestPlayers.remove(player);
                helper.assertTrue(Math.abs(speed.x - 2) < 0.01, "nothing pushes west, so the slide east stays: " + speed);
                helper.assertTrue(Math.abs(speed.z) < 1e-6, "the slow drift south should be gone: " + speed);
                helper.succeed();
            });
        });
    }

    /** A bar of iron with a Helm and two engines far apart at its ends, both pushing north, and nothing else; its pilot seated, holds on. */
    private static void twoEngineShip(GameTestHelper helper, BlockPos pos, com.voidreclaimer.ship.PilotInput keys,
                                      java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = 0; chunks <= 8; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) - chunks, true);
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 3) + " " + y + " " + z + " " + (x + 3) + " " + y + " " + z + " minecraft:iron_block");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " minecraft:stone");
            List<BlockPos> engines = List.of(new BlockPos(x - 3, y, z + 1), new BlockPos(x + 3, y, z + 1));
            for (BlockPos engine : engines) {
                command(server, space, pos, "setblock " + engine.getX() + " " + engine.getY() + " " + engine.getZ() + " void_reclaimer:ion_thruster[facing=south]");
                ((com.voidreclaimer.ship.ElectricThrusterBlockEntity) space.getBlockEntity(engine)).energy().receiveEnergy(8000, false);
            }
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    ServerPlayer player = pilot(helper, space, pos, keys);
                    var ship = shipNamed(space, pos);
                    whenAboardTicks(helper, space, pos, 0, () -> act.accept(player, ship));
                });
            });
        });
    }

    /** Looking east with the aim mode on: the ship comes round by itself, with no mouse movement at all. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theAimModeSwingsTheShipToTheView(GameTestHelper helper) {
        turnTest(helper, new BlockPos(108_000, 200, 3_000), TURN_TICKS,
                player -> {
                    player.setYRot(-90f);
                    player.setXRot(0f);
                },
                player -> player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS, player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS).withAimSteering(true)),
                (nose, wing) -> helper.assertTrue(nose.x > 0.1, "looking east should swing the nose east: " + nose));
    }

    /** The direction on a real ship: the key's name, not just some jet opening. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theRollKeyRollsTheShipThatWay(GameTestHelper helper) {
        // Soon after the key: jets this strong roll past 180 degrees within a few seconds, and then the sign says nothing.
        turnTest(helper, new BlockPos(109_000, 200, 3_000), 15, player -> {},
                player -> player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.of(false, false, false, false, false, false, true, false, false, false, false, false)),
                (nose, wing) -> helper.assertTrue(wing.y < -0.02 && wing.x > 0.0, "roll right should drop the right wing: " + wing));
    }

    /**
     * The blocks of {@link #holdShip}'s ship, not yet assembled: a stone keel with a Helm on it facing north, an ion engine each way
     * and RCS jets at both ends for the drift, the yaw and the roll, each thruster given {@code charge} FE.
     */
    public static void holdHull(MinecraftServer server, ServerLevel space, BlockPos pos, int charge, List<String> log) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        log.addAll(command(server, space, pos, "fill " + x + " " + y + " " + (z - 3) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]"));
        // A keel block under the Helm balances it, so the centre of mass stays in the thrusters' plane and their
        // pushes make no roll or pitch, which this ship has no jets to hold.
        log.addAll(command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " minecraft:stone"));
        // Stern engine (pushes north) and a bow engine (pushes south), both electric so no motors are needed.
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:ion_thruster[facing=south]"));
        log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + (z - 4) + " void_reclaimer:ion_thruster[facing=north]"));
        // Side jets at both ends, engineLeft east and west: a bow and a stern jet engineLeft the same way brake sideways
        // drift, engineLeft opposite ways they yaw, so each hold can be served without feeding the other.
        log.addAll(command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z - 3) + " void_reclaimer:rcs_thruster[facing=east]"));
        log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + (z - 3) + " void_reclaimer:rcs_thruster[facing=west]"));
        log.addAll(command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z + 1) + " void_reclaimer:rcs_thruster[facing=east]"));
        log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + (z + 1) + " void_reclaimer:rcs_thruster[facing=west]"));
        // Roll jets: a pair engineLeft down on one side and up on the other rolls the ship without engineLeft it, one pair
        // each way. A tumbling body trades yaw for roll, so the lock needs roll authority to settle the spin.
        log.addAll(command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z - 1) + " void_reclaimer:rcs_thruster[facing=up]"));
        log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + (z - 1) + " void_reclaimer:rcs_thruster[facing=down]"));
        log.addAll(command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z - 2) + " void_reclaimer:rcs_thruster[facing=down]"));
        log.addAll(command(server, space, pos, "setblock " + (x - 1) + " " + y + " " + (z - 2) + " void_reclaimer:rcs_thruster[facing=up]"));
        for (BlockPos t : List.of(new BlockPos(x, y, z + 2), new BlockPos(x, y, z - 4), new BlockPos(x + 1, y, z - 3),
                new BlockPos(x - 1, y, z - 3), new BlockPos(x + 1, y, z + 1), new BlockPos(x - 1, y, z + 1),
                new BlockPos(x + 1, y, z - 1), new BlockPos(x - 1, y, z - 1), new BlockPos(x + 1, y, z - 2), new BlockPos(x - 1, y, z - 2))) {
            ((com.voidreclaimer.ship.ElectricThrusterBlockEntity) space.getBlockEntity(t)).energy().receiveEnergy(charge, false);
        }
    }

    /** A ship with engines and jets, its pilot seated, and {@code act} run once it is ready. */
    private static void holdShip(GameTestHelper helper, BlockPos pos, boolean holdsOn, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act,
                                 java.util.function.Consumer<List<String>> then) {
        holdShip(helper, pos, holdsOn, 8000, act, then);
    }

    /** The same with {@code charge} FE in each thruster: none and they can't fire. */
    private static void holdShip(GameTestHelper helper, BlockPos pos, boolean holdsOn, int charge, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act,
                                 java.util.function.Consumer<List<String>> then) {
        holdShip(helper, pos, holdsOn, charge, HOLD_TICKS, act, then);
    }

    /** The same, looked at {@code ticks} after {@code act}. Open to the package: {@code CCRealComputerGameTests} docks this ship with a real computer. */
    public static void holdShip(GameTestHelper helper, BlockPos pos, boolean holdsOn, int charge, int ticks, java.util.function.BiConsumer<ServerPlayer, dev.ryanhcode.sable.sublevel.ServerSubLevel> act,
                                 java.util.function.Consumer<List<String>> then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) - chunks, true);
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            holdHull(server, space, pos, charge, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                    player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS,
                            com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(holdsOn).withRcsLock(holdsOn));
                    whenAboardTicks(helper, space, pos, 0, () -> {
                        act.accept(player, shipNamed(space, pos));
                        log.add("acted");
                        helper.runAfterDelay(ticks, () -> {
                            List<String> info = command(server, space, pos, "sable info " + shipSelector(pos));
                            removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            log.addAll(info);
                            then.accept(log);
                        });
                    });
                });
            });
        });
    }

    public static dev.ryanhcode.sable.sublevel.ServerSubLevel shipNamed(ServerLevel space, BlockPos pos) {
        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (("vr_test_" + pos.getX()).equals(sub.getName())) {
                return sub;
            }
        }
        return null;
    }

    /**
     * Runs {@code then} {@code ticks} after every block entity of the ship named for {@code pos} is ticking, however long that takes: the test's
     * own timeout ends the wait. Sable makes a ship's chunks itself and they can start late, and a fixed window from assembly would read that as a
     * ship that didn't move. {@code tools/gametest.sh --chunk-delay} shows a test that needs this.
     */
    public static void whenAboardTicks(GameTestHelper helper, ServerLevel level, BlockPos pos, int ticks, Runnable then) {
        whenAboardTicks(helper, () -> shipNamed(level, pos), ticks, then);
    }

    /** The same for a ship found some other way ({@link com.voidreclaimer.gametest.PlotTicks#whenAboardTicks}, which paces the wait in real time). */
    public static void whenAboardTicks(GameTestHelper helper, java.util.function.Supplier<dev.ryanhcode.sable.sublevel.ServerSubLevel> ship, int ticks, Runnable then) {
        com.voidreclaimer.gametest.PlotTicks.whenAboardTicks(helper, ship, ticks, then);
    }

    public static final Pattern LINEAR = Pattern.compile("Linear Velocity: (\\S+) (\\S+) (\\S+)");

    static double linearSpeed(List<String> info) {
        for (String line : info) {
            Matcher m = LINEAR.matcher(line);
            if (m.find()) {
                return Math.sqrt(Math.pow(Double.parseDouble(m.group(1)), 2) + Math.pow(Double.parseDouble(m.group(2)), 2)
                        + Math.pow(Double.parseDouble(m.group(3)), 2));
            }
        }
        return Double.NaN;
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theHoldsStopAShovedAndSpinningShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_000, 200, 3_000);
        holdShip(helper, pos, true, log -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > STOPPED || spin > STOPPED_SPIN) {
                helper.fail("the holds did not stop the ship: speed " + speed + ", spin " + spin + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * A roll alone, about the ship's own length, is stopped by the RCS lock with no key held, by the roll jets (known issue L82: a scene
     * ship kept rolling at the Helm with the lock on after hitting other ships, its jets at full throttle). With nothing else touching
     * the ship, the lock's ask is against the roll and its jets have the authority to end it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theRcsLockStopsARollSpin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_625, 200, 3_000);
        holdShip(helper, pos, true, (player, ship) -> dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                .addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(0, 0, 1.0)), log -> {
            double spin = angularSpeed(log);
            VoidReclaimer.LOGGER.info("ROLL lock: spin {} after {} ticks", spin, HOLD_TICKS);
            if (Double.isNaN(spin)) {
                helper.fail("lost the ship: " + log);
            } else if (spin > STOPPED_SPIN) {
                helper.fail("the RCS lock did not stop a roll: spin " + spin + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * A roll of a third of a degree a second, too slow for the jets to answer: the lock takes it off whole (lock-rests). Without the lock
     * the ship rolls on.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theRcsLockStopsASpinTooSlowForTheJets(GameTestHelper helper) {
        slowRoll(helper, new BlockPos(90_125, 200, 3_000), true);
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSlowSpinGoesOnWithTheRcsLockOff(GameTestHelper helper) {
        slowRoll(helper, new BlockPos(90_375, 200, 3_000), false);
    }

    private static void slowRoll(GameTestHelper helper, BlockPos pos, boolean lock) {
        double[] spin = {Double.NaN};
        holdShip(helper, pos, lock, (player, ship) -> {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(0, 0, 0.006));
            helper.runAfterDelay(20, () -> spin[0] = body.getAngularVelocity(new org.joml.Vector3d()).length());
        }, log -> {
            VoidReclaimer.LOGGER.info("SLOW roll, lock {}: spin {}", lock, spin[0]);
            helper.assertTrue(lock ? spin[0] < 1.0E-4 : spin[0] > 0.004, "a slow roll with the RCS lock " + (lock ? "on" : "off") + " is " + spin[0] + " after a second");
            helper.succeed();
        });
    }

    /**
     * The same ship with both its jets for one way round shot off: the pair that is left can stop this roll, and does (one-way-turn).
     * The lock used to leave that pair shut. Not known issue L82's roll, whose jets were at full throttle.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theRcsLockStopsARollWithTheJetsForOneWayRoundGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_875, 200, 3_000);
        int[] gone = {0};
        holdShip(helper, pos, true, (player, ship) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
            org.joml.Vector3dc middle = ship.getMassTracker().getCenterOfMass();
            for (var thruster : List.copyOf(com.voidreclaimer.ship.Ships.thrustersOf(space, ship))) {
                var model = com.voidreclaimer.ship.HelmBlockEntity.modelOf(thruster);
                double roll = new org.joml.Vector3d(model.at()).sub(middle).cross(new org.joml.Vector3d(model.push())).z;
                if (Math.abs(model.push().y()) > 0.5 && roll > 0.5) {
                    space.setBlock(thruster.getBlockPos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    gone[0]++;
                }
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(0, 0, 1.0));
        }, log -> {
            double spin = angularSpeed(log);
            VoidReclaimer.LOGGER.info("ROLL lock, {} jets gone: spin {} after {} ticks", gone[0], spin, HOLD_TICKS);
            helper.assertTrue(gone[0] == 2, "two roll jets should have gone: " + gone[0]);
            helper.assertTrue(spin <= STOPPED_SPIN, "the RCS lock did not stop a roll its jets can stop: spin " + spin + "; " + log);
            helper.succeed();
        });
    }

    /**
     * A slow pitch on the holds ship is its jets' to stop, also while the dampener slows it. Its two engines push a hair off its middle,
     * and they used to answer the turn hold as if they were jets: one opened against the other, which the dampener had open, and the ship
     * drifted on between them at 0.19 blocks a second for good.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSlowPitchNeverSetsTheMainEnginesAgainstEachOther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_375, 200, 3_000);
        int[] fights = {0};
        holdShip(helper, pos, true, (player, ship) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -1), new org.joml.Vector3d(0.004, 0, 0));
            helper.runAfterDelay(2, () -> eachTick(helper, HOLD_TICKS - 10, () -> {
                int firing = 0;
                for (var thruster : com.voidreclaimer.ship.Ships.thrustersOf(space, ship)) {
                    if (thruster instanceof com.voidreclaimer.ship.IonThrusterBlockEntity && thruster.force() > 0.0) {
                        firing++;
                    }
                }
                if (firing > 1) {
                    fights[0]++;
                }
            }, () -> {}));
        }, log -> {
            if (Double.isNaN(linearSpeed(log))) {
                helper.fail("lost the ship: " + log);
            } else if (fights[0] > 0) {
                helper.fail("the main engines pushed against each other for " + fights[0] + " ticks; speed " + linearSpeed(log));
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The dampener brings a ship to a dead stop. It used to leave this one drifting at 0.08 blocks a second for good, every thruster
     * shut: the last of the drift was taken off only with all three axes inside the dead band, and one stayed outside it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theDampenerBringsAShipToADeadStop(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_125, 200, 3_000);
        holdShip(helper, pos, true, log -> {
            double speed = linearSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > 1e-3) {
                helper.fail("the dampener left the ship drifting at " + speed + " blocks a second; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The holds settle a ship whatever order its blocks tick in. On this rig some thrusters tick before the Helm, and they used to fire on
     * its command a tick late: the turn hold, which asks for exactly what stops the spin in one tick, then rocked the ship at 0.2 to 0.3
     * radians a second for as long as it was on. The shove comes 5 ticks after the pilot sits, as it did when that was found.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theHoldsSettleAShipWhateverItsTickOrder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(89_750, 200, 3_000);
        double[] worst = {0.0};
        holdShip(helper, pos, true, (player, ship) -> helper.runAfterDelay(5, () -> {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -3), new org.joml.Vector3d(0, 1.0, 0));
            // The last two seconds before the rig ends: a rocking ship passes through no spin twice a swing, so one reading could miss it.
            helper.runAfterDelay(HOLD_TICKS - 50, () -> eachTick(helper, 40,
                    () -> worst[0] = Math.max(worst[0], body.getAngularVelocity(new org.joml.Vector3d()).length()), () -> {}));
        }), log -> {
            if (Double.isNaN(linearSpeed(log))) {
                helper.fail("lost the ship: " + log);
            } else if (worst[0] > 0.05) {
                helper.fail("the turn hold left the ship rocking at up to " + worst[0] + " radians a second");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * A thruster that has already ticked when its Helm tells it a throttle fires on that at once, and pays for that and nothing else: the
     * push the next physics step gives is the one the Helm asked for this tick, whatever order the blocks tick in.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anElectricThrusterToldAfterItsTickFiresOnThat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_750, 200, 3_000);
        String[] wrong = {null};
        holdShip(helper, pos, false, (player, ship) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
            var thruster = (com.voidreclaimer.ship.ElectricThrusterBlockEntity) com.voidreclaimer.ship.Ships.thrustersOf(space, ship).get(0);
            thruster.setCommandedThrottle(0.0);
            com.voidreclaimer.ship.ElectricThrusterBlockEntity.serverTick(space, thruster.getBlockPos(), thruster.getBlockState(), thruster);
            int before = thruster.storedEnergy();
            double full = thruster.maxForce();
            thruster.setCommandedThrottle(1.0);
            int cost = before - thruster.storedEnergy();
            if (thruster.force() != full || full <= 0.0 || cost <= 0) {
                wrong[0] = "told full throttle after its tick it pushes " + thruster.force() + " of " + full + " for " + cost + " FE";
                return;
            }
            thruster.setCommandedThrottle(1.0);
            if (before - thruster.storedEnergy() != cost) {
                wrong[0] = "told twice in a tick it paid " + (before - thruster.storedEnergy()) + " FE, not " + cost;
                return;
            }
            thruster.setCommandedThrottle(0.0);
            if (thruster.force() != 0.0 || thruster.storedEnergy() != before) {
                wrong[0] = "told to stop in the same tick it pushes " + thruster.force() + " and is out " + (before - thruster.storedEnergy()) + " FE";
            }
        }, log -> {
            helper.assertTrue(wrong[0] == null, String.valueOf(wrong[0]));
            helper.succeed();
        });
    }

    /** The same for a Chemical Thruster, which pays in fuel. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChemicalThrusterToldAfterItsTickFiresOnThat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_250, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            thrusterHull(server, space, pos, true, false, new ArrayList<>());
            // The motor's spin takes a few ticks to reach the thruster.
            helper.runAfterDelay(20, () -> {
                var thruster = (com.voidreclaimer.ship.ChemicalThrusterBlockEntity) space.getBlockEntity(pos);
                thruster.setCommandedThrottle(0.0);
                thruster.tick();
                int before = thruster.tank().getFluidAmount();
                double full = thruster.maxForce();
                double burn = thruster.tank().getFluid().getFluidHolder().getData(com.voidreclaimer.registry.ModDataMaps.THRUSTER_FUEL).burn();
                thruster.setCommandedThrottle(1.0);
                double pushed = thruster.force();
                // Told a thousand times in one tick, it has burned one tick's fuel.
                for (int i = 0; i < 1000; i++) {
                    thruster.setCommandedThrottle(1.0);
                }
                int burned = before - thruster.tank().getFluidAmount();
                thruster.setCommandedThrottle(0.0);
                double stopped = thruster.force();
                clearArea(server, space, pos);
                helper.assertTrue(full > 0.0 && pushed == full, "told full throttle after its tick it pushes " + pushed + " of " + full);
                helper.assertTrue(burned <= Math.ceil(burn) + 1, "told a thousand times in a tick it burned " + burned + " mB at " + burn + " a tick");
                helper.assertTrue(stopped == 0.0, "told to stop in the same tick it still pushes " + stopped);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void withTheHoldsOffAShovedShipKeepsGoing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(90_000, 200, 3_000);
        holdShip(helper, pos, false, log -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed < 1.0 || spin < 0.3) {
                helper.fail("something slowed the ship with the holds off: speed " + speed + ", spin " + spin + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The parking hold: the pilot, whose own dampener and RCS lock are off, turns it on and gets up, and the empty Helm stops the shoved
     * and spinning ship by itself.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aParkedHelmStopsItsEmptyShip(GameTestHelper helper) {
        emptyShip(helper, new BlockPos(89_500, 200, 3_000), true, log -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > STOPPED || spin > STOPPED_SPIN) {
                helper.fail("the parked Helm did not stop its empty ship: speed " + speed + ", spin " + spin + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, n1116z-ap-speed-cap and n1116z-ap-acceleration: a computer reads the Helm's speed cap and the ship's acceleration, the
     * numbers the pilot's HUD is sent. The cap is the config's; the acceleration is the stern engine's push over the ship's mass, so above
     * zero on a ship that has an engine, and both read 0 on a Helm that is on no ship.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aScriptReadsTheSpeedCapAndTheAcceleration(GameTestHelper helper) {
        BlockPos pos = new BlockPos(386_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                double cap = peripheral.getSpeedCap(helm);
                double push = peripheral.getAcceleration(helm);
                // The Helm is idle (no pilot, no script): its readout looks at no thruster, and the call still tells.
                if (cap != com.voidreclaimer.Config.HELM_SPEED_CAP.get()) {
                    removeShip(server, space, pos);
                    helper.fail("getSpeedCap says " + cap + ", the config says " + com.voidreclaimer.Config.HELM_SPEED_CAP.get());
                } else if (!(push > 0.0)) {
                    removeShip(server, space, pos);
                    helper.fail("getAcceleration says " + push + " on an idle Helm of a ship with an engine");
                } else {
                    // A script at the Helm makes it look at its thrusters: the readout the pilot's HUD is sent then agrees.
                    peripheral.setDampener(helm, new CCPeripheralGameTests.TestComputer("back"), true);
                    helper.runAfterDelay(5, () -> {
                        double seen = helm.readout().acceleration();
                        removeShip(server, space, pos);
                        if (Math.abs(seen - push) > 0.01 * push) {
                            helper.fail("getAcceleration said " + push + " on an idle Helm and the readout of the Helm flying says " + seen);
                        } else {
                            helper.succeed();
                        }
                    });
                }
            });
        }));
    }

    /**
     * An idle Helm (no pilot, no script, no parking hold) still tells how its vessel drifts and turns, along its own axes, as a script's
     * {@code getVelocity} and {@code getSpin} read it: it read zero before (the T14's braking test found it, 2026-11-19). The vessel is set
     * drifting north (the Helm's facing) and up, and turning left about the world's up.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anIdleHelmTellsHowItsVesselDrifts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(441_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var ship = shipNamed(space, pos);
                if (ship == null) {
                    helper.fail("lost the ship: " + log);
                    return;
                }
                com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0.0, 0.5, -2.0));
                com.voidreclaimer.debug.ShipSpeed.spin(ship, new Vec3(0.0, 6.0, 0.0));
                helper.runAfterDelay(5, () -> {
                    var helm = helmOf(helper, space, pos);
                    java.util.Map<String, Double> velocity = peripheral.getVelocity(helm);
                    java.util.Map<String, Double> spin = peripheral.getSpin(helm);
                    // No pilot and no parking hold; no script was ever given this Helm.
                    boolean idle = helm.pilot() == null && !peripheral.isParked(helm);
                    removeShip(server, space, pos);
                    String seen = "velocity " + velocity + ", spin " + spin;
                    if (!idle) {
                        helper.fail("the Helm is not idle: pilot " + helm.pilot() + ", parked " + peripheral.isParked(helm));
                    } else if (Math.abs(velocity.get("surge") - 2.0) > 0.1 || Math.abs(velocity.get("heave") - 0.5) > 0.1 || Math.abs(velocity.get("sway")) > 0.15
                            || Math.abs(velocity.get("speed") - Math.sqrt(4.25)) > 0.1) {
                        helper.fail("an idle Helm's velocity is not its vessel's drift (2 north, 0.5 up): " + seen);
                    } else if (Math.abs(spin.get("yawRight") + 6.0) > 0.5 || Math.abs(spin.get("rollRight")) > 0.5 || Math.abs(spin.get("noseUp")) > 0.5) {
                        helper.fail("an idle Helm's spin is not its vessel's turn (6 degrees a second left): " + seen);
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /**
     * n1118c-helm-getg: a computer reads the G-force its vessel's blocks feel, in g: {@code getG()} gives the reading, the load and the
     * limit. A vessel at rest reads 0 and 0 with the config's limit; one spun at 3 radians a second reads what {@link ShipG#of} reads of
     * it, above 0, with a load above 0 and the same limit. The Helm's readout, which the pilot's hull row reads (n1118c-hud-ship-g),
     * carries that load and limit too.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aScriptReadsTheVesselsGForce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(442_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var ship = shipNamed(space, pos);
                if (ship == null) {
                    helper.fail("lost the ship: " + log);
                    return;
                }
                var helm = helmOf(helper, space, pos);
                java.util.Map<String, Double> rest = peripheral.getG(helm);
                double limit = com.voidreclaimer.Config.BLOCK_WEAR_ENABLED.get() ? com.voidreclaimer.Config.BLOCK_WEAR_G_LIMIT.get() : 0.0;
                if (rest.get("reading") != 0.0 || rest.get("load") != 0.0 || rest.get("limit") != limit) {
                    removeShip(server, space, pos);
                    helper.fail("a vessel at rest should read {reading 0, load 0, limit " + limit + "}: " + rest);
                    return;
                }
                com.voidreclaimer.debug.ShipSpeed.spin(ship, new Vec3(0.0, Math.toDegrees(3.0), 0.0));
                helper.runAfterDelay(40, () -> {
                    java.util.Map<String, Double> seen = peripheral.getG(helm);
                    var read = com.voidreclaimer.ship.motion.ShipG.of(space, ship.getUniqueId());
                    double reading = read == null ? -1.0 : read.reading();
                    double load = read == null ? -1.0 : read.load();
                    String wrong = null;
                    if (read == null || !(reading > 0.0)) {
                        wrong = "the spinning vessel was not read by ShipG: " + read + ", getG says " + seen;
                    } else if (!(seen.get("reading") > 0.0) || Math.abs(seen.get("reading") - reading) > 0.05 * reading + 1.0e-6) {
                        wrong = "getG reads " + seen + " of a vessel ShipG reads at " + reading + " g";
                    } else if (!(seen.get("load") > 0.0) || Math.abs(seen.get("load") - load) > 0.05 * load + 1.0e-6) {
                        wrong = "getG's load is " + seen.get("load") + ", ShipG's is " + load;
                    } else if (seen.get("limit") != limit) {
                        wrong = "getG's limit is " + seen.get("limit") + ", the config's is " + limit;
                    }
                    if (wrong != null) {
                        removeShip(server, space, pos);
                        helper.fail(wrong);
                        return;
                    }
                    // n1118c-hud-ship-g: the readout the pilot's HUD is sent carries the same load and limit, for the hull row. A script
                    // at the Helm makes it look (an idle Helm's readout is not worked out each tick).
                    peripheral.setDampener(helm, new CCPeripheralGameTests.TestComputer("back"), true);
                    helper.runAfterDelay(5, () -> {
                        var now = com.voidreclaimer.ship.motion.ShipG.of(space, ship.getUniqueId());
                        double held = now == null ? -1.0 : now.load();
                        var readout = helm.readout();
                        removeShip(server, space, pos);
                        if (!(held > 0.0) || Math.abs(readout.hullLoad() - held) > 0.05 * held + 1.0e-6) {
                            helper.fail("the pilot's readout says a hull load of " + readout.hullLoad() + " g, ShipG's is " + held);
                        } else if (readout.hullLimit() != limit) {
                            helper.fail("the pilot's readout says a hull limit of " + readout.hullLimit() + " g, the config's is " + limit);
                        } else {
                            helper.succeed();
                        }
                    });
                });
            });
        }));
    }

    /**
     * n1116z-ap-goggles-waits: the goggles say "A computer has the Helm" while the script flies the vessel, and "A computer waits for the
     * Helm" while a pilot sits at it (the script is there, and not kept). The state the Helm sends the goggles is 3 then, and 1 once the pilot
     * has left.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theGogglesSayAComputerWaitsWhileAPilotSits(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        int[] says = {-1, -1};
        holdShip(helper, new BlockPos(392_000, 200, 3_000), false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            var registries = player.level().registryAccess();
            peripheral.setDampener(helm, computer, true);
            says[0] = helm.getUpdateTag(registries).getCompound("goggles").getInt("script");
            player.stopRiding();
            helper.runAfterDelay(3, () -> says[1] = helm.getUpdateTag(registries).getCompound("goggles").getInt("script"));
        }, log -> {
            if (says[0] != 3) {
                helper.fail("with a pilot in the chair the goggles are sent script state " + says[0] + ", not 3 (a computer waits)");
            } else if (says[1] != 1) {
                helper.fail("once the pilot left the goggles are sent script state " + says[1] + ", not 1 (a computer has the Helm)");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1116z-ap-clear-loss-hold: after a script is lost the Helm holds the vessel, and a script's {@code setParked(false)} ends that hold
     * (the parking switch itself stays off); {@code setParked(false)} with no hold changes nothing, and {@code setParked(true)} leaves a hold
     * standing.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void setParkedFalseEndsTheHoldALostScriptLeft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(387_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                peripheral.setParked(helm, false);
                helper.assertTrue(!peripheral.isHoldingAfterScriptLoss(helm), "setParked(false) on a Helm that lost nothing started a hold");
                peripheral.setDampener(helm, computer, true);
                computer.attached = false;
                helper.runAfterDelay(25, () -> {
                    helper.assertTrue(helm.script() == null && peripheral.isHoldingAfterScriptLoss(helm), "the lost script left no hold: " + helm.script());
                    peripheral.setParked(helm, true);
                    boolean stood = peripheral.isHoldingAfterScriptLoss(helm);
                    peripheral.setParked(helm, false);
                    boolean ended = !peripheral.isHoldingAfterScriptLoss(helm) && !peripheral.isParked(helm);
                    removeShip(server, space, pos);
                    if (!stood) {
                        helper.fail("setParked(true) ended the hold a lost script left");
                    } else if (!ended) {
                        helper.fail("setParked(false) did not end the hold, or left the parking switch on");
                    } else {
                        helper.succeed();
                    }
                });
            });
        }));
    }

    /**
     * The holds ship, its pilot gone, flown by a script with its dampener off, shoved, and then the script's computer is lost.
     * {@code mode} is the Helm's {@code setOnScriptLoss}. {@code then} gets the Helm and the ship's last speeds.
     */
    private static void lostScriptShip(GameTestHelper helper, BlockPos pos, String mode, java.util.function.BiConsumer<com.voidreclaimer.ship.HelmBlockEntity, List<String>> then) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        com.voidreclaimer.ship.HelmBlockEntity[] found = new com.voidreclaimer.ship.HelmBlockEntity[1];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            found[0] = helm;
            player.stopRiding();
            try {
                peripheral.setOnScriptLoss(helm, mode);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("setOnScriptLoss refused " + mode + ": " + e.getMessage());
            }
            helper.assertTrue(mode.equals(peripheral.getOnScriptLoss(helm)), "getOnScriptLoss says " + peripheral.getOnScriptLoss(helm));
            // The script itself holds nothing, neither the drift nor the spin: what stops the ship, if anything does, is the Helm
            // after the loss.
            peripheral.setDampener(helm, computer, false);
            peripheral.setRcsLock(helm, computer, false);
            var registries = player.level().registryAccess();
            var saved = helm.saveWithoutMetadata(registries);
            boolean hold = mode.equals("hold");
            helper.assertTrue(saved.getBoolean("script_loss_hold") == hold && saved.getBoolean("script_loss_coast") == !hold,
                    "a Helm under a script, set to " + mode + ", is saved as " + saved);
            helper.assertTrue(!helm.holdsAfterScriptLoss(), "the Helm holds after a loss while its script is there");
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -3), new org.joml.Vector3d(0, 1.0, 0));
            // The computer is shut down, a little later so the script is seen to hold nothing meanwhile: nothing tells the Helm,
            // which asks within a second.
            // It must be the question that finds it, well before the dead man's switch would (100 ticks).
            helper.runAfterDelay(10, () -> {
                computer.attached = false;
                helper.runAfterDelay(25, () -> helper.assertTrue(helm.script() == null,
                        "25 ticks after its computer went the Helm still has its script: only the dead man's switch would find it"));
            });
        }, log -> then.accept(found[0], log));
    }

    /**
     * CC item 2, PR C: a Helm whose script's computer is lost holds its ship, by default. The script had its dampener off and the ship
     * was shoved and spinning; the empty Helm finds the computer gone and stops the ship as its parking hold would, its own parking
     * switch untouched. The hold ends when a script takes the Helm again, and a Helm told to coast lets go at once.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmThatLostItsScriptHoldsItsShip(GameTestHelper helper) {
        lostScriptShip(helper, new BlockPos(344_000, 200, 3_000), "hold", (helm, log) -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
            // What the goggles are sent: the rig's ship is gone by now, so the lines themselves would only say "not on a vessel".
            int says = helm.getUpdateTag(helper.getLevel().registryAccess()).getCompound("goggles").getInt("script");
            boolean held = helm.holdsAfterScriptLoss() && peripheral.isHoldingAfterScriptLoss(helm);
            var script = helm.script();
            boolean parked = helm.parked();
            // Read back from what a Helm saves, the hold is still on.
            var saved = helm.saveWithoutMetadata(helper.getLevel().registryAccess());
            helm.setCoastOnScriptLoss(true);
            boolean letGo = !helm.holdsAfterScriptLoss();
            helm.loadWithComponents(saved, helper.getLevel().registryAccess());
            boolean read = helm.holdsAfterScriptLoss() && !helm.coastsOnScriptLoss();
            // A script that takes the Helm again ends the hold.
            peripheral.setDampener(helm, new CCPeripheralGameTests.TestComputer("left"), true);
            boolean ended = !helm.holdsAfterScriptLoss();
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (script != null || !held) {
                helper.fail("the computer was lost and the Helm has script " + script + ", holding " + held);
            } else if (speed > STOPPED || spin > STOPPED_SPIN) {
                helper.fail("the Helm that lost its script did not stop its ship: speed " + speed + ", spin " + spin + "; " + log);
            } else if (parked) {
                helper.fail("losing a script turned the parking hold's own switch on");
            } else if (says != 2) {
                helper.fail("the goggles are sent script state " + says + ", not 2 (its computer was lost)");
            } else if (!letGo || !read || !ended) {
                helper.fail("told to coast it let go " + letGo + "; read back it holds " + read + "; a new script ended the hold " + ended);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The known issue of CC item 2, PR C ("Not tested: that a pilot taking the seat ends the hold after a loss"): a Helm holding its
     * ship after its script's computer went lets go for good once a pilot sits. The hold is off while the pilot sits and stays off,
     * saved too, when they leave: the shoved ship drifts on.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPilotsHandEndsTheHoldAfterALoss(GameTestHelper helper) {
        BlockPos pos = new BlockPos(375_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        String[] said = new String[1];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            var registries = player.level().registryAccess();
            player.stopRiding();
            peripheral.setDampener(helm, computer, false);
            peripheral.setRcsLock(helm, computer, false);
            helper.runAfterDelay(10, () -> computer.attached = false);
            helper.runAfterDelay(45, () -> {
                boolean lost = helm.script() == null && helm.holdsAfterScriptLoss();
                boolean sat = helm.seat(player);
                helper.runAfterDelay(3, () -> {
                    boolean seated = !helm.holdsAfterScriptLoss();
                    player.stopRiding();
                    helper.runAfterDelay(3, () -> {
                        boolean left = !helm.holdsAfterScriptLoss() && helm.pilot() == null;
                        boolean saved = helm.saveWithoutMetadata(registries).getBoolean("script_loss_hold");
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -2), new org.joml.Vector3d());
                        helper.runAfterDelay(40, () -> {
                            double speed = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
                            said[0] = "lost and holding " + lost + ", sat " + sat + ", let go while seated " + seated + ", still let go once they left "
                                    + left + ", saved holding " + saved + ", speed 40 ticks after a shove of 2 b/s " + String.format("%.3f", speed);
                            if (lost && sat && seated && left && !saved && speed > 1.5) {
                                said[0] = "ok";
                            }
                        });
                    });
                });
            });
        }, log -> {
            if ("ok".equals(said[0])) {
                helper.succeed();
            } else {
                helper.fail("a pilot sat at a Helm holding after a loss, then left: " + said[0] + "; " + log);
            }
        });
    }

    /**
     * CC item 2, PR C: set to coast, a Helm that lost its script is an empty Helm: the shoved ship keeps going and keeps turning (the
     * script had its RCS lock off, too), and nothing holds.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmSetToCoastLetsItsShipGoWhenItsScriptIsLost(GameTestHelper helper) {
        lostScriptShip(helper, new BlockPos(345_000, 200, 3_000), "coast", (helm, log) -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            String refused = null;
            try {
                new com.voidreclaimer.compat.cc.HelmPeripheral().setOnScriptLoss(helm, "drift");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                refused = e.getMessage();
            }
            var saved = helm.saveWithoutMetadata(helper.getLevel().registryAccess());
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (helm.script() != null || helm.holdsAfterScriptLoss()) {
                helper.fail("the computer was lost and the Helm, set to coast, has script " + helm.script() + ", holding " + helm.holdsAfterScriptLoss());
            } else if (speed < 1.0 || spin < 0.3) {
                helper.fail("something slowed a ship whose Helm was set to coast: speed " + speed + ", spin " + spin + "; " + log);
            } else if (refused == null || !helm.coastsOnScriptLoss()) {
                helper.fail("a mode that is neither was taken: " + refused);
            } else if (!saved.getBoolean("script_loss_coast") || saved.contains("script_loss_hold")) {
                helper.fail("a coasting Helm is saved as " + saved);
            } else {
                helper.succeed();
            }
        });
    }

    /** Where {@link #aShipSavedUnderAScriptIsHeldBeforeRestart}'s ship is built, and the ticket that keeps it loaded over the restart. */
    private static final BlockPos SCRIPT_RESTART_SPOT = new BlockPos(385_000, 200, 3_000);
    private static final java.util.UUID SCRIPT_RESTART_HOLDER = new java.util.UUID(1L, 385L);

    /**
     * CC item 2, PR C, over a real restart (its known issue: "the saved flag over a real restart"). A computer forgets its hold on a
     * Helm when the server stops, so a ship saved while a script flies it, its Helm set to hold (the default), comes back held. Before:
     * {@link #holdShip}'s ship, kept loaded by a ticket and with no pilot, is flown by a script with its dampener and RCS lock off, and
     * is saved with the script still on it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipSavedUnderAScriptIsHeldBeforeRestart(GameTestHelper helper) {
        BlockPos pos = SCRIPT_RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            List<String> log = new ArrayList<>();
            holdHull(server, space, pos, 8000, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    helper.assertTrue(ship != null, "the ship was not built: " + log);
                    helper.assertTrue(com.voidreclaimer.ship.ShipTickets.hold(space, ship, SCRIPT_RESTART_HOLDER), "the ticket was refused");
                    space.setChunkForced(chunkX, chunkZ, false);
                    whenAboardTicks(helper, space, pos, 5, () -> {
                        var helm = helmOf(helper, space, pos);
                        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
                        var computer = new CCPeripheralGameTests.TestComputer("back");
                        peripheral.setDampener(helm, computer, false);
                        peripheral.setRcsLock(helm, computer, false);
                        helper.runAfterDelay(20, () -> {
                            var saved = helm.saveWithoutMetadata(space.registryAccess());
                            helper.assertTrue(peripheral.hasControl(helm, computer) && !helm.holdsAfterScriptLoss(), "the script lost the Helm before the save");
                            helper.assertTrue(saved.getBoolean("script_loss_hold"), "a Helm under a script, set to hold, is saved as " + saved);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * After: the ship is back with no script on its Helm, which holds as after a loss and says so (goggles and Lua). Shoved and spun,
     * the ship is stopped by the Helm alone. The ship's cloud drag is off, so a dust cloud there cannot stop it instead.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipSavedUnderAScriptIsHeldAfterRestart(GameTestHelper helper) {
        BlockPos pos = SCRIPT_RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        com.voidreclaimer.Config.SHIP_CLOUD_DRAG.set(0.0);
        StationGameTests.whenShip(helper, space, "vr_test_" + pos.getX(), true, 40, () -> whenAboardTicks(helper, space, pos, 5, () -> {
            var ship = shipNamed(space, pos);
            var helm = helmOf(helper, space, pos);
            var script = helm.script();
            boolean held = helm.holdsAfterScriptLoss() && new com.voidreclaimer.compat.cc.HelmPeripheral().isHoldingAfterScriptLoss(helm);
            int says = helm.getUpdateTag(space.registryAccess()).getCompound("goggles").getInt("script");
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -2), new org.joml.Vector3d(0, 0.5, 0));
            helper.runAfterDelay(120, () -> {
                double speed = body.getLinearVelocity(new org.joml.Vector3d()).length();
                double spin = body.getAngularVelocity(new org.joml.Vector3d()).length();
                com.voidreclaimer.ship.ShipTickets.release(space, ship, SCRIPT_RESTART_HOLDER);
                removeShip(server, space, pos);
                com.voidreclaimer.Config.SHIP_CLOUD_DRAG.set(com.voidreclaimer.Config.SHIP_CLOUD_DRAG.getDefault());
                if (script != null || !held) {
                    helper.fail("saved under a script, the Helm came back with script " + script + ", holding after a loss " + held);
                } else if (says != 2) {
                    helper.fail("the goggles are sent script state " + says + ", not 2 (its computer was lost)");
                } else if (speed > STOPPED || spin > STOPPED_SPIN) {
                    helper.fail("shoved after the restart, the held ship was not stopped: speed " + speed + ", spin " + spin);
                } else {
                    helper.succeed();
                }
            });
        }));
    }

    /**
     * CC item 2, PR C, the dead man's switch (the owner's answer of 2026-11-11): a script that sets nothing for
     * {@code helmScriptTimeout} ticks has lost the Helm, its computer still attached. Anything it sets starts the time anew.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aScriptThatStopsRenewingLosesTheHelm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(348_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        int timeout = com.voidreclaimer.Config.HELM_SCRIPT_TIMEOUT.get();
        helper.assertTrue(timeout == 100 && peripheral.getScriptTimeout(null) == 5.0, "the dead man's switch is not 5 seconds: " + timeout + " ticks, Lua says " + peripheral.getScriptTimeout(null));
        helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            nameShip(server, space, pos);
            whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                var helm = helmOf(helper, space, pos);
                // The script only holds the ship, so the ship stays where it is for the test's eight seconds.
                peripheral.setDampener(helm, computer, true);
                helper.runAfterDelay(60, () -> {
                    boolean early = peripheral.hasControl(helm, computer);
                    peripheral.setRcsLock(helm, computer, true);
                    // 105 ticks after it took the Helm, 45 after it last spoke: still its.
                    helper.runAfterDelay(45, () -> {
                        boolean renewed = peripheral.hasControl(helm, computer) && !helm.holdsAfterScriptLoss();
                        // 105 ticks after it last spoke: lost, and the Helm holds, as it is set to.
                        helper.runAfterDelay(60, () -> {
                            boolean lost = helm.script() == null && !peripheral.hasControl(helm, computer) && helm.holdsAfterScriptLoss();
                            removeShip(server, space, pos);
                            if (!early || !renewed) {
                                helper.fail("a script that spoke in time lost the Helm: at 60 ticks " + early + ", 45 ticks after it spoke again " + renewed);
                            } else if (!lost) {
                                helper.fail("a script silent for 105 ticks still has the Helm: script " + helm.script() + ", holding " + helm.holdsAfterScriptLoss());
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        }));
    }

    /**
     * The autopilot's rig (CC item 2, PR F): the parking hold's ship, its pilot up from the chair, and {@code command} given to the Helm
     * two ticks later by a test computer. The script speaks again at 80 ticks (its RCS lock, on as it was, so a test's own dampener stands) so the dead man's switch leaves it the Helm, and
     * {@code look} reads the ship 150 ticks after the command, while it is still there.
     */
    private static void autopilotShip(GameTestHelper helper, BlockPos pos, java.util.function.BiConsumer<dev.ryanhcode.sable.sublevel.ServerSubLevel, com.voidreclaimer.ship.HelmBlockEntity> shove,
                                      java.util.function.BiFunction<com.voidreclaimer.ship.HelmBlockEntity, CCPeripheralGameTests.TestComputer, Boolean> command,
                                      java.util.function.BiConsumer<com.voidreclaimer.ship.HelmBlockEntity, dev.ryanhcode.sable.sublevel.ServerSubLevel> look,
                                      java.util.function.Consumer<com.voidreclaimer.ship.HelmBlockEntity> then) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        com.voidreclaimer.ship.HelmBlockEntity[] found = new com.voidreclaimer.ship.HelmBlockEntity[1];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            found[0] = helm;
            player.stopRiding();
            shove.accept(ship, helm);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(command.apply(helm, computer), "the command was not kept at an empty Helm");
                helper.runAfterDelay(80, () -> {
                    peripheral.setRcsLock(helm, computer, true);
                    helper.runAfterDelay(70, () -> look.accept(helm, ship));
                });
            });
        }, log -> then.accept(found[0]));
    }

    /** Runs {@code look} on each of the next {@code ticks} ticks: a new task each tick, each asking for the next (the `gametest` skill). */
    private static void eachTick(GameTestHelper helper, int ticks, Runnable look) {
        if (ticks > 0) {
            helper.runAfterDelay(1, () -> {
                look.run();
                eachTick(helper, ticks - 1, look);
            });
        }
    }

    private static org.joml.Vector3d noseOf(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        return com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 0, -1));
    }

    /**
     * CC item 2, PR F: {@code faceDirection} turns the ship. The rig's ship faces north; told to face east, its Helm swings the nose
     * a quarter turn with the real jets and holds it there within a degree, the ship still. The command is read back, a way with no
     * length is refused, and {@code clearAutopilot} ends it and leaves the script the Helm.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsFaceDirectionTurnsTheShip(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        org.joml.Vector3d[] nose = new org.joml.Vector3d[2];
        double[] spin = {Double.NaN};
        String[] said = new String[3];
        boolean[] cleared = new boolean[1];
        CCPeripheralGameTests.TestComputer[] script = new CCPeripheralGameTests.TestComputer[1];
        autopilotShip(helper, new BlockPos(349_000, 200, 3_000), (ship, helm) -> nose[0] = noseOf(ship), (helm, computer) -> {
            script[0] = computer;
            try {
                peripheral.faceDirection(helm, computer, 0, 0, 0);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                said[0] = e.getMessage();
            }
            try {
                boolean kept = peripheral.faceDirection(helm, computer, 30, 0, 0);
                said[1] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                return kept && peripheral.hasControl(helm, computer);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("faceDirection refused east: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> {
            nose[1] = noseOf(ship);
            spin[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getAngularVelocity(new org.joml.Vector3d()).length();
            said[2] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
            // Ending the command leaves the script the Helm; there is then none to end.
            cleared[0] = peripheral.clearAutopilot(helm, script[0]) && unnumbered(peripheral.getAutopilot(helm)) == null && peripheral.hasControl(helm, script[0])
                    && !peripheral.clearAutopilot(helm, script[0]);
        }, helm -> {
            if (nose[0] == null || nose[1] == null) {
                helper.fail("the ship was never read");
            } else if (nose[0].z > -0.99) {
                helper.fail("the rig's ship did not start facing north: " + nose[0]);
            } else if (said[0] == null) {
                helper.fail("a way with no length was taken as a direction");
            } else if (!"{command=faceDirection, x=1.0, y=0.0, z=0.0}".equals(said[1]) || !said[1].equals(said[2])) {
                helper.fail("getAutopilot said " + said[1] + ", and 150 ticks on " + said[2]);
            } else if (nose[1].x < Math.cos(Math.toRadians(1.0))) {
                helper.fail("told to face east, 150 ticks on the nose points " + nose[1] + ", " + Math.toDegrees(Math.acos(Math.min(1.0, nose[1].x))) + " degrees off");
            } else if (spin[0] > STOPPED_SPIN) {
                helper.fail("facing east the ship still turns: " + spin[0]);
            } else if (!cleared[0]) {
                helper.fail("clearAutopilot did not end the command and leave the script the Helm: " + helm.script());
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR F: {@code faceVelocity} keeps the nose along the way the ship goes. A ship with a gyroscope and no thrusters (so
     * turning it does not push it) faces north and is shoved north, east and up, its script's dampener off: the Helm turns the nose
     * onto its way, up as well as round, and that with the script's RCS lock off: a command's way is steered to whatever the lock
     * says (the lock off only leaves the roll free). Setting a hold or the axes leaves the command standing. Then a pilot takes the seat, and
     * the command is gone and a new one is not kept.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aScriptsFaceVelocityTurnsTheShipTheWayItGoes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(350_000, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:reaction_wheel_gyroscope");
            ((com.voidreclaimer.ship.GyroscopeBlockEntity) space.getBlockEntity(pos.below())).energy().receiveEnergy(1_000_000, false);
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                        var ship = shipNamed(space, pos);
                        var helm = helmOf(helper, space, pos);
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        // Slow, and mostly along the chunks the test holds.
                        body.addLinearAndAngularVelocity(new org.joml.Vector3d(0.6, 0.4, -1.5), new org.joml.Vector3d());
                        peripheral.setDampener(helm, computer, false);
                        peripheral.setRcsLock(helm, computer, false);
                        boolean kept = peripheral.faceVelocity(helm, computer);
                        String said = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                        org.joml.Vector3d before = noseOf(ship);
                        helper.runAfterDelay(80, () -> {
                            // The script speaks again, for the dead man's switch: neither a hold nor the axes take its command away.
                            peripheral.setDampener(helm, computer, false);
                            String afterDampener = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                            String afterInput;
                            try {
                                peripheral.setInput(helm, computer, 0, 0, 0, 0, 0, 0);
                                afterInput = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                            } catch (dan200.computercraft.api.lua.LuaException e) {
                                afterInput = e.getMessage();
                            }
                            String renewed = afterDampener + " and " + afterInput;
                            helper.runAfterDelay(70, () -> {
                                org.joml.Vector3d nose = noseOf(ship);
                                org.joml.Vector3d way = body.getLinearVelocity(new org.joml.Vector3d());
                                double spin = body.getAngularVelocity(new org.joml.Vector3d()).length();
                                // A pilot takes the seat: the Helm is theirs, and the command does not wait for them to get up.
                                ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                                helper.runAfterDelay(3, () -> {
                                    var script = helm.script();
                                    String after = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                                    // Nor is one given now kept: the Helm is the pilot's.
                                    boolean keptSeated = peripheral.faceVelocity(helm, computer);
                                    String seated = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                                    removeShip(server, space, pos);
                                    TestPlayers.remove(player);
                                    if (!kept || !"{command=faceVelocity}".equals(said)) {
                                        helper.fail("faceVelocity was kept " + kept + ", and getAutopilot said " + said);
                                    } else if (!"{command=faceVelocity} and {command=faceVelocity}".equals(renewed)) {
                                        helper.fail("after setDampener and setInput getAutopilot said " + renewed);
                                    } else if (before.z > -0.99) {
                                        helper.fail("the rig's ship did not start facing north: " + before);
                                    } else if (way.distance(0.6, 0.4, -1.5) > 0.1) {
                                        helper.fail("the ship did not coast as it was shoved, its script's dampener off: " + way);
                                    } else if (nose.angle(way) > Math.toRadians(1.0)) {
                                        helper.fail("150 ticks on the nose points " + nose + " and the ship goes " + way + ", " + Math.toDegrees(nose.angle(way)) + " degrees apart");
                                    } else if (spin > STOPPED_SPIN) {
                                        helper.fail("facing its way the ship still turns: " + spin);
                                    } else if (script == null || script.autopilot() != null || !"null".equals(after)) {
                                        helper.fail("a pilot took the seat and the command stands: " + after + ", script " + script);
                                    } else if (keptSeated || !"null".equals(seated)) {
                                        helper.fail("with a pilot seated faceVelocity answered " + keptSeated + " and the Helm kept " + seated);
                                    } else {
                                        helper.succeed();
                                    }
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * n1116z-ap-face-reached: {@code getAutopilot()} says in {@code reached} whether the nose is on the way a facing command wants it.
     * The rig's ship (a gyroscope, no thrusters) faces north and is told to face east: the field is not there until the Helm has
     * ticked, reads false while the nose swings (the command given again, as a script does for its dead man's switch, keeps it), then
     * true once it is on the way; another way takes it back until the next tick. A command that asks no way of the nose,
     * {@code holdPosition}, has none.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aFacingCommandSaysWhenTheNoseIsOnItsWay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(424_000, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:reaction_wheel_gyroscope");
            ((com.voidreclaimer.ship.GyroscopeBlockEntity) space.getBlockEntity(pos.below())).energy().receiveEnergy(1_000_000, false);
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                        var ship = shipNamed(space, pos);
                        var helm = helmOf(helper, space, pos);
                        String[] said = new String[6];
                        try {
                            peripheral.faceDirection(helm, computer, 1, 0, 0);
                            said[0] = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                            helper.runAfterDelay(5, () -> {
                                said[1] = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                                helper.runAfterDelay(55, () -> {
                                    try {
                                        // The same command again, as a script gives it: the field stays, it is not wiped for a tick.
                                        peripheral.faceDirection(helm, computer, 1, 0, 0);
                                        said[2] = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                                    } catch (dan200.computercraft.api.lua.LuaException e) {
                                        said[2] = e.getMessage();
                                    }
                                    helper.runAfterDelay(90, () -> {
                                        said[3] = String.valueOf(peripheral.getAutopilot(helm).get("reached")) + " at " + noseOf(ship);
                                        try {
                                            peripheral.faceDirection(helm, computer, -1, 0, 0);
                                            said[4] = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                                            helper.runAfterDelay(3, () -> {
                                                said[5] = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                                                String held;
                                                try {
                                                    peripheral.holdPosition(helm, computer, java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
                                                    held = String.valueOf(peripheral.getAutopilot(helm).get("reached"));
                                                } catch (dan200.computercraft.api.lua.LuaException e) {
                                                    held = e.getMessage();
                                                }
                                                removeShip(server, space, pos);
                                                if (!"null".equals(said[0])) {
                                                    helper.fail("before the Helm had ticked the command said reached " + said[0]);
                                                } else if (!"false".equals(said[1])) {
                                                    helper.fail("5 ticks into a quarter turn the nose was said to be on its way: " + said[1]);
                                                } else if (!"false".equals(said[2])) {
                                                    helper.fail("60 ticks in, the command given again said reached " + said[2] + ", not false");
                                                } else if (!said[3].startsWith("true")) {
                                                    helper.fail("150 ticks on, the nose was not said to be on its way: " + said[3]);
                                                } else if (!"null".equals(said[4]) || !"false".equals(said[5])) {
                                                    helper.fail("told to face west the field read " + said[4] + " at once and " + said[5] + " three ticks on, not null then false");
                                                } else if (!"null".equals(held)) {
                                                    helper.fail("holdPosition has no way for the nose, and getAutopilot said reached " + held);
                                                } else {
                                                    helper.succeed();
                                                }
                                            });
                                        } catch (dan200.computercraft.api.lua.LuaException e) {
                                            removeShip(server, space, pos);
                                            helper.fail("faceDirection west was refused: " + e.getMessage());
                                        }
                                    });
                                });
                            });
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            removeShip(server, space, pos);
                            helper.fail("faceDirection east was refused: " + e.getMessage());
                        }
                    });
                });
            });
        });
    }

    /**
     * n1116z-ap-face-velocity-matched: with a vessel matched, {@code faceVelocity} keeps the nose along the way the ship goes past that
     * vessel. The rig of {@link #aScriptsFaceVelocityTurnsTheShipTheWayItGoes} (a gyroscope and no thrusters) goes north, east and up
     * while a block of stone beside it goes north a little slower: past the stone it goes north-east, and the nose, which starts north,
     * turns onto that way and not onto the ship's own in the world.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aScriptsFaceVelocityLooksPastTheVesselItMatches(GameTestHelper helper) {
        BlockPos pos = new BlockPos(423_000, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:reaction_wheel_gyroscope");
            ((com.voidreclaimer.ship.GyroscopeBlockEntity) space.getBlockEntity(pos.below())).energy().receiveEnergy(1_000_000, false);
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                        var ship = shipNamed(space, pos);
                        var helm = helmOf(helper, space, pos);
                        dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                            if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                                    sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                                target = sub;
                            }
                        }
                        if (target == null) {
                            removeShip(server, space, pos);
                            helper.fail("the second vessel did not assemble at " + at);
                            return;
                        }
                        target.setName(targetName);
                        var other = target;
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        var otherBody = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(other);
                        body.addLinearAndAngularVelocity(new org.joml.Vector3d(0.3, 0, -1.5), new org.joml.Vector3d());
                        otherBody.addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -1.2), new org.joml.Vector3d());
                        peripheral.setDampener(helm, computer, false);
                        peripheral.setRcsLock(helm, computer, false);
                        boolean matched = peripheral.matchNearestVessel(helm);
                        boolean kept = peripheral.faceVelocity(helm, computer);
                        String named = String.valueOf(peripheral.getMatchedVessel(helm));
                        org.joml.Vector3d before = noseOf(ship);
                        helper.runAfterDelay(170, () -> {
                            org.joml.Vector3d nose = noseOf(ship);
                            org.joml.Vector3d own = body.getLinearVelocity(new org.joml.Vector3d());
                            org.joml.Vector3d past = new org.joml.Vector3d(own).sub(otherBody.getLinearVelocity(new org.joml.Vector3d()));
                            double spin = body.getAngularVelocity(new org.joml.Vector3d()).length();
                            String still = String.valueOf(peripheral.getMatchedVessel(helm));
                            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
                            removeShip(server, space, pos);
                            if (!matched || !kept || !targetName.equals(named)) {
                                helper.fail("matched " + matched + ", faceVelocity kept " + kept + ", the match named " + named);
                            } else if (before.z > -0.99) {
                                helper.fail("the rig's ship did not start facing north: " + before);
                            } else if (past.distance(0.3, 0, -0.3) > 0.1) {
                                helper.fail("the ship did not go north-east past the stone: " + past + " (its own " + own + ")");
                            } else if (!targetName.equals(still)) {
                                helper.fail("the match was lost while the nose turned: " + still);
                            } else if (nose.angle(past) > Math.toRadians(2.0)) {
                                helper.fail("170 ticks on the nose points " + nose + " and the ship goes " + past + " past the stone, " + Math.toDegrees(nose.angle(past)) + " degrees apart");
                            } else if (nose.angle(own) < Math.toRadians(10.0)) {
                                helper.fail("the nose follows the ship's own way in the world, " + own + ", not its way past the stone: " + nose);
                            } else if (spin > STOPPED_SPIN) {
                                helper.fail("facing its way the ship still turns: " + spin);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        });
    }

    /**
     * n1116z-ap-face-hysteresis: {@code faceVelocity} lets go of the way later than it takes it up. The rig of
     * {@link #aScriptsFaceVelocityTurnsTheShipTheWayItGoes} (a gyroscope and no thrusters) goes north-east at 0.42 blocks a second:
     * the nose, which starts north, turns onto that way. Then the ship, its dampener off, is slowed to 0.07 blocks a second north, below
     * the speed at which a nose takes a way up ({@code Autopilot.FaceVelocity.SLOWEST}) and above the one it keeps it down to
     * ({@code KEEPS}), and the same command given again, as a script does for its dead man's switch: the nose turns back north.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aScriptsFaceVelocityKeepsItsWayWhenTheShipSlowsDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(425_000, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z - 2) + " " + x + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:reaction_wheel_gyroscope");
            ((com.voidreclaimer.ship.GyroscopeBlockEntity) space.getBlockEntity(pos.below())).energy().receiveEnergy(1_000_000, false);
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    whenAboardTicks(helper, space, pos, SETTLE_TICKS, () -> {
                        var ship = shipNamed(space, pos);
                        var helm = helmOf(helper, space, pos);
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        body.addLinearAndAngularVelocity(new org.joml.Vector3d(0.3, 0, -0.3), new org.joml.Vector3d());
                        peripheral.setDampener(helm, computer, false);
                        peripheral.setRcsLock(helm, computer, false);
                        boolean kept = peripheral.faceVelocity(helm, computer);
                        org.joml.Vector3d before = noseOf(ship);
                        helper.runAfterDelay(90, () -> {
                            // The script speaks again, for the dead man's switch.
                            peripheral.setDampener(helm, computer, false);
                            helper.runAfterDelay(90, () -> {
                                org.joml.Vector3d first = noseOf(ship);
                                org.joml.Vector3d going = body.getLinearVelocity(new org.joml.Vector3d());
                                org.joml.Vector3d slowDown = new org.joml.Vector3d(0, 0, -0.07).sub(going);
                                body.addLinearAndAngularVelocity(slowDown, new org.joml.Vector3d());
                                boolean askedAgain = peripheral.faceVelocity(helm, computer);
                                helper.runAfterDelay(95, () -> {
                                    peripheral.setDampener(helm, computer, false);
                                    helper.runAfterDelay(95, () -> {
                                        org.joml.Vector3d nose = noseOf(ship);
                                        org.joml.Vector3d own = body.getLinearVelocity(new org.joml.Vector3d());
                                        double spin = body.getAngularVelocity(new org.joml.Vector3d()).length();
                                        removeShip(server, space, pos);
                                        if (!kept || !askedAgain) {
                                            helper.fail("faceVelocity was kept " + kept + " and again " + askedAgain);
                                        } else if (before.z > -0.99) {
                                            helper.fail("the rig's ship did not start facing north: " + before);
                                        } else if (first.angle(new org.joml.Vector3d(0.3, 0, -0.3)) > Math.toRadians(2.0)) {
                                            helper.fail("going north-east the nose points " + first + ", " + Math.toDegrees(first.angle(new org.joml.Vector3d(0.3, 0, -0.3))) + " degrees off");
                                        } else if (own.length() < 0.055 || own.length() > 0.095) {
                                            helper.fail("the ship was not slowed to between the speed a nose keeps a way down to and the one it takes it up at: " + own);
                                        } else if (nose.angle(own) > Math.toRadians(2.0)) {
                                            helper.fail("slowed to " + own + " the nose points " + nose + ", " + Math.toDegrees(nose.angle(own)) + " degrees off the way it goes");
                                        } else if (spin > STOPPED_SPIN) {
                                            helper.fail("facing its way the ship still turns: " + spin);
                                        } else {
                                            helper.succeed();
                                        }
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * CC item 2, PR G: toward a speed that is not zero the thrusters do the work, and burn for it. The rig's ship, its script's
     * dampener off, is sent to a spot six blocks north with {@code holdPosition(x, y, z)}: it gets there, and its thrusters' charge
     * pays for the way, at least {@link #HOLD_CHARGE_USED} FE of it. The last of a drift is taken off for nothing only on an axis
     * where the command wants no speed ({@code Autopilot.atRest}); taken off for nothing on every axis, the wanted speed would carry
     * the ship along with its thrusters shut (the reviewer's blocking finding of PR G).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsHoldPositionBurnsChargeOnTheWay(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[3];
        int[] charge = {-1, -1};
        autopilotShip(helper, new BlockPos(383_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            at[1] = at[0].add(0, 0, -6);
            charge[0] = thrusterCharge((ServerLevel) helm.getLevel(), helm);
            try {
                peripheral.setDampener(helm, computer, false);
                return peripheral.holdPosition(helm, computer, java.util.Optional.of(at[1].x), java.util.Optional.of(at[1].y), java.util.Optional.of(at[1].z));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition(x, y, z) was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> {
            at[2] = helm.worldSpot();
            charge[1] = thrusterCharge((ServerLevel) helm.getLevel(), helm);
        }, helm -> {
            if (at[1] == null || at[2] == null || charge[0] < 0 || charge[1] < 0) {
                helper.fail("the Helm was never read");
            } else if (at[2].distanceTo(at[1]) > 0.5) {
                helper.fail("sent to " + at[1] + " from " + at[0] + ", 150 ticks on the Helm is " + at[2].distanceTo(at[1]) + " blocks off");
            } else if (charge[0] - charge[1] < HOLD_CHARGE_USED) {
                helper.fail("six blocks there and stopped, the thrusters used " + (charge[0] - charge[1]) + " FE of " + charge[0] + ", not " + HOLD_CHARGE_USED);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * What {@link #aScriptsHoldPositionBurnsChargeOnTheWay}'s ship must spend, in FE: it spent 3,617 of its 32,000 (2026-11-15), and
     * 1,807 with the last of its drift taken off for nothing on every axis, getting there all the same.
     */
    private static final int HOLD_CHARGE_USED = 2_700;

    /** The charge in every electric thruster of {@code helm}'s ship, in FE; -1 for a Helm on no ship. */
    private static int thrusterCharge(ServerLevel level, com.voidreclaimer.ship.HelmBlockEntity helm) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(level, helm.getBlockPos());
        if (ship == null) {
            return -1;
        }
        int sum = 0;
        for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(block) instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity thruster) {
                sum += thruster.storedEnergy();
            }
        }
        return sum;
    }

    /**
     * CC item 2, PR G: {@code holdPosition()} keeps a ship where it is. The rig's ship is told to hold and is then shoved north and
     * east, hard enough to carry it blocks away under a plain dampener: 150 ticks on its Helm is back within half a block of the spot
     * and the ship is still. The command reads back with its spot, and the Helm's own position is what it was given.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsHoldPositionBringsAShovedShipBack(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[2];
        double[] speed = {Double.NaN};
        String[] said = new String[2];
        autopilotShip(helper, new BlockPos(351_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            try {
                at[0] = helm.worldSpot();
                boolean kept = peripheral.holdPosition(helm, computer, java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
                said[0] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                said[1] = String.valueOf(peripheral.getPosition(helm));
                var ship = com.voidreclaimer.ship.Ships.shipAt((ServerLevel) helm.getLevel(), helm.getBlockPos());
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(1.5, 0, -3.0), new org.joml.Vector3d());
                return kept && peripheral.hasControl(helm, computer);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition() was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> {
            at[1] = helm.worldSpot();
            speed[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
        }, helm -> {
            if (at[0] == null || at[1] == null) {
                helper.fail("the Helm was never read");
            } else if (!("{command=holdPosition, x=" + at[0].x + ", y=" + at[0].y + ", z=" + at[0].z + "}").equals(said[0])) {
                helper.fail("told to hold at " + at[0] + ", getAutopilot said " + said[0]);
            } else if (!("{x=" + at[0].x + ", y=" + at[0].y + ", z=" + at[0].z + "}").equals(said[1])) {
                helper.fail("at " + at[0] + " getPosition said " + said[1]);
            } else if (at[1].distanceTo(at[0]) > 0.5) {
                helper.fail("shoved, 150 ticks on the Helm is " + at[1].distanceTo(at[0]) + " blocks from the spot it holds: " + at[1] + ", not " + at[0]);
            } else if (speed[0] > 0.1) {
                helper.fail("back at its spot the ship still moves: " + speed[0]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR G: a command's velocity wins over a matched vessel's. The pilot matches speed with a block of stone going north at
     * 2 blocks a second beside the ship and gets up, the match still on; a script then gives {@code holdPosition()}. 150 ticks on, the
     * match still standing, the Helm is within half a block of its spot and the ship is still: the hold is against the world, and the
     * dampener does not keep pace with the stone.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsHoldPositionWinsOverThePilotsMatch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(381_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[2];
        double[] speed = {Double.NaN};
        String[] said = new String[3];
        boolean[] kept = new boolean[1];
        holdShip(helper, pos, false, 8000, 200, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            BlockPos stone = pos.east(9);
            command(server, space, pos, "setblock " + stone.getX() + " " + stone.getY() + " " + stone.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + stone.getX() + " " + stone.getY() + " " + stone.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(stone).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        target = sub;
                    }
                }
                if (target == null) {
                    helper.fail("the second vessel did not assemble at " + stone);
                    return;
                }
                target.setName(targetName);
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(target).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -2), new org.joml.Vector3d());
                com.voidreclaimer.ship.HelmBlockEntity.Match made = com.voidreclaimer.ship.HelmBlockEntity.toggleMatch(player);
                if (made == null || made.vessel() != target) {
                    helper.fail("the seated pilot did not match the vessel beside them: " + made);
                    return;
                }
                player.stopRiding();
                helper.runAfterDelay(2, () -> {
                    at[0] = helm.worldSpot();
                    said[0] = peripheral.getMatchedVessel(helm);
                    try {
                        kept[0] = peripheral.holdPosition(helm, computer, java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
                    } catch (dan200.computercraft.api.lua.LuaException e) {
                        helper.fail("holdPosition() was refused: " + e.getMessage());
                        return;
                    }
                    said[1] = peripheral.getMatchedVessel(helm);
                    // The script speaks again for the dead man's switch, and the ship is read 150 ticks after the command.
                    helper.runAfterDelay(80, () -> {
                        peripheral.setRcsLock(helm, computer, true);
                        helper.runAfterDelay(70, () -> {
                            at[1] = helm.worldSpot();
                            speed[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
                            said[2] = peripheral.getMatchedVessel(helm);
                        });
                    });
                });
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            if (at[0] == null || at[1] == null) {
                helper.fail("the Helm was never read: " + log);
            } else if (!kept[0] || !targetName.equals(said[0]) || !targetName.equals(said[1]) || !targetName.equals(said[2])) {
                helper.fail("holdPosition() was kept " + kept[0] + "; the match was " + said[0] + " before it, " + said[1] + " after it and " + said[2] + " 150 ticks on");
            } else if (at[1].distanceTo(at[0]) > 0.5) {
                helper.fail("under holdPosition() beside a matched vessel the Helm went " + at[1].distanceTo(at[0]) + " blocks from its spot: " + at[1] + ", not " + at[0]);
            } else if (speed[0] > 0.1) {
                helper.fail("at its spot beside a matched vessel the ship still moves: " + speed[0]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1116z-ap-match-end-hud: a pilot who matched speed with a vessel is told when the match is dropped because that vessel drifted past
     * the range it is kept in (one and a half times {@code ship.helmMatchRange}), and not before: beside the ship the match stands and
     * nothing was told. The pilot stays in the chair throughout.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPilotIsToldWhenTheMatchedVesselDriftsOutOfRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(422_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        long[] told = {-2, -2};
        String[] said = new String[2];
        // What the pilot's HUD is sent (L88): the matched vessel's name beside the ship and none past its range, and the parking hold.
        String[] hud = {"unread", "unread"};
        boolean[] parked = new boolean[1];
        boolean[] seated = new boolean[1];
        String[] why = {""};
        int[] forced = {0, 0};
        holdShip(helper, pos, false, 8000, 200, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            BlockPos stone = pos.east(9);
            command(server, space, pos, "setblock " + stone.getX() + " " + stone.getY() + " " + stone.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + stone.getX() + " " + stone.getY() + " " + stone.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(stone).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        target = sub;
                    }
                }
                if (target == null) {
                    helper.fail("the second vessel did not assemble at " + stone);
                    return;
                }
                target.setName(targetName);
                com.voidreclaimer.ship.HelmBlockEntity.Match made = com.voidreclaimer.ship.HelmBlockEntity.toggleMatch(player);
                if (made == null || made.vessel() != target) {
                    helper.fail("the seated pilot did not match the vessel beside them: " + made);
                    return;
                }
                var vessel = target;
                helm.setParked(true);
                helper.runAfterDelay(5, () -> {
                    said[0] = peripheral.getMatchedVessel(helm);
                    hud[0] = helm.readout().matched();
                    parked[0] = helm.readout().parked();
                    helm.setParked(false);
                    told[0] = helm.matchLostTold();
                    // Far past the range it is kept in.
                    var at = vessel.logicalPose().position();
                    double far = com.voidreclaimer.Config.HELM_MATCH_RANGE.get() * com.voidreclaimer.ship.SpeedMatch.KEEP * 2 + 40;
                    // The vessel stays loaded where it is sent: a vessel that is gone from the world is no drift out of range, and the
                    // pilot is told of nothing then.
                    forced[0] = (int) Math.floor(at.x() + far) >> 4;
                    forced[1] = (int) Math.floor(at.z()) >> 4;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            space.setChunkForced(forced[0] + dx, forced[1] + dz, true);
                        }
                    }
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(vessel).teleport(new org.joml.Vector3d(at.x() + far, at.y(), at.z()),
                            new org.joml.Quaterniond(vessel.logicalPose().orientation()));
                    helper.runAfterDelay(6, () -> {
                        seated[0] = player.getVehicle() == seat;
                        said[1] = String.valueOf(peripheral.getMatchedVessel(helm));
                        told[1] = helm.matchLostTold();
                        hud[1] = String.valueOf(helm.readout().matched());
                        why[0] = "the world has the vessel " + (dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getSubLevel(vessel.getUniqueId()) != null)
                                + ", removed " + vessel.isRemoved() + ", gap " + com.voidreclaimer.ship.SpeedMatch.gap(ship.boundingBox(), vessel.boundingBox())
                                + ", range " + com.voidreclaimer.Config.HELM_MATCH_RANGE.get() + ", pilot " + helm.pilot();
                    });
                });
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    space.setChunkForced(forced[0] + dx, forced[1] + dz, false);
                }
            }
            if (said[1] == null) {
                helper.fail("the vessel was never sent away: " + log);
            } else if (!targetName.equals(hud[0]) || !parked[0] || !"null".equals(hud[1])) {
                helper.fail("the pilot's HUD was sent the match " + hud[0] + " beside the ship and " + hud[1] + " past its range, parked "
                        + parked[0]);
            } else if (!targetName.equals(said[0]) || told[0] != -1) {
                helper.fail("beside the ship the match read " + said[0] + " and the pilot was told at " + told[0] + " (-1 is never)");
            } else if (!"null".equals(said[1]) || told[1] < 0 || !seated[0]) {
                helper.fail("past its range the match read " + said[1] + ", the pilot was told at " + told[1] + " and sat " + seated[0] + "; " + why[0]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112l, the hold's numbers are the server's: with {@code ship.helmHoldTopSpeed} at half a block a second, the rig's ship sent
     * to a spot 20 blocks north never goes faster than that (by the code's own numbers it would pass 2), and still goes: 150 ticks
     * on it is more than two blocks nearer. In a batch of its own, since every Helm reads the number.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helmHoldNumbers")
    public static void theServersTopSpeedHoldsAScriptsHoldPositionDown(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[3];
        double[] fastest = {0.0};
        double before = com.voidreclaimer.Config.HELM_HOLD_TOP_SPEED.get();
        com.voidreclaimer.Config.HELM_HOLD_TOP_SPEED.set(0.5);
        autopilotShip(helper, new BlockPos(366_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            at[1] = at[0].add(0, 0, -20);
            var ship = com.voidreclaimer.ship.Ships.shipAt((ServerLevel) helm.getLevel(), helm.getBlockPos());
            eachTick(helper, 148, () -> {
                var body = ship == null || ship.isRemoved() ? null : dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                if (body != null && body.isValid()) {
                    fastest[0] = Math.max(fastest[0], body.getLinearVelocity(new org.joml.Vector3d()).length());
                }
            });
            try {
                peripheral.setDampener(helm, computer, false);
                return peripheral.holdPosition(helm, computer, java.util.Optional.of(at[1].x), java.util.Optional.of(at[1].y), java.util.Optional.of(at[1].z));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition(x, y, z) was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> at[2] = helm.worldSpot(), helm -> {
            com.voidreclaimer.Config.HELM_HOLD_TOP_SPEED.set(before);
            if (at[1] == null || at[2] == null) {
                helper.fail("the Helm was never read");
            } else if (fastest[0] > 0.6) {
                helper.fail("with the hold's top speed at 0.5 the ship went " + fastest[0] + " blocks a second on its way");
            } else if (at[0].distanceTo(at[1]) - at[2].distanceTo(at[1]) < 2.0) {
                helper.fail("with the hold's top speed at 0.5 the ship went from " + at[0] + " to " + at[2] + " in 150 ticks, toward " + at[1]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The known issue of n1112l ("No GameTest sets {@code helmHoldArrived} or {@code helmHoldDamping} in a running server"), the
     * first: with {@code ship.helmHoldArrived} at its most, a block, the rig's ship sent to a spot six blocks north asks for no more
     * speed once it is a block off, so 150 ticks on it rests short of the spot, where by the code's own number it would be on it
     * ({@code aScriptsHoldPositionTakesTheShipToASpot}). In a batch of its own, since every Helm reads the number.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helmHoldArrived")
    public static void theServersArrivedDistanceLetsAScriptsHoldRestShort(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[3];
        double[] speed = {Double.NaN};
        double before = com.voidreclaimer.Config.HELM_HOLD_ARRIVED.get();
        com.voidreclaimer.Config.HELM_HOLD_ARRIVED.set(1.0);
        autopilotShip(helper, new BlockPos(378_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            at[1] = at[0].add(0, 0, -6);
            try {
                peripheral.setDampener(helm, computer, false);
                return peripheral.holdPosition(helm, computer, java.util.Optional.of(at[1].x), java.util.Optional.of(at[1].y), java.util.Optional.of(at[1].z));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition(x, y, z) was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> {
            at[2] = helm.worldSpot();
            speed[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
        }, helm -> {
            com.voidreclaimer.Config.HELM_HOLD_ARRIVED.set(before);
            // How far short of the spot, along the way north it came.
            double shortOf = at[2] == null || at[1] == null ? Double.NaN : at[2].z - at[1].z;
            if (at[1] == null || at[2] == null) {
                helper.fail("the Helm was never read");
            } else if (!(shortOf > 0.25 && shortOf < 1.25) || speed[0] > 0.1) {
                helper.fail(String.format("with the hold's arrival at a block, sent 6 blocks north, 150 ticks on the Helm is %.3f blocks short of its spot, going %.3f", shortOf, speed[0]));
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The same known issue, the second: with {@code ship.helmHoldDamping} at its most, 64, the rig's ship sent to a spot six blocks
     * north closes on it sixteen times more gently than by the code's own number, so 150 ticks on it is on its way, nearer by half a
     * block or more and still more than two blocks off, where by the code's own number it would be on it. In a batch of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helmHoldDamping")
    public static void theServersDampingSlowsAScriptsHold(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[3];
        double before = com.voidreclaimer.Config.HELM_HOLD_DAMPING.get();
        com.voidreclaimer.Config.HELM_HOLD_DAMPING.set(64.0);
        autopilotShip(helper, new BlockPos(379_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            at[1] = at[0].add(0, 0, -6);
            try {
                peripheral.setDampener(helm, computer, false);
                return peripheral.holdPosition(helm, computer, java.util.Optional.of(at[1].x), java.util.Optional.of(at[1].y), java.util.Optional.of(at[1].z));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition(x, y, z) was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> at[2] = helm.worldSpot(), helm -> {
            com.voidreclaimer.Config.HELM_HOLD_DAMPING.set(before);
            double left = at[2] == null || at[1] == null ? Double.NaN : at[2].distanceTo(at[1]);
            if (at[1] == null || at[2] == null) {
                helper.fail("the Helm was never read");
            } else if (!(left > 2.0 && left < 5.5)) {
                helper.fail(String.format("with the hold's damping at 64, sent 6 blocks north, 150 ticks on the Helm is %.3f blocks off its spot", left));
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR G: {@code holdPosition(x, y, z)} takes a ship to a spot. The rig's ship is told to hold a spot six blocks north
     * and two east of its Helm, its script's dampener off (the command's own hold must do it): 150 ticks on the Helm is within half a
     * block of it and the ship is still, and on the way the Helm was never more than a quarter block past it. Not three numbers, or one that is no number, is an error.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsHoldPositionTakesTheShipToASpot(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[3];
        double[] speed = {Double.NaN};
        // How far past the spot the Helm ever was, along the way it came, and how far from that line.
        double[] past = {0.0, 0.0};
        String[] refused = new String[2];
        autopilotShip(helper, new BlockPos(352_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            at[1] = at[0].add(2, 0, -6);
            net.minecraft.world.phys.Vec3 way = at[1].subtract(at[0]).normalize();
            eachTick(helper, 148, () -> {
                net.minecraft.world.phys.Vec3 now = helm.worldSpot();
                if (now != null) {
                    double along = now.subtract(at[1]).dot(way);
                    past[0] = Math.max(past[0], along);
                    past[1] = Math.max(past[1], now.subtract(at[1]).subtract(way.scale(along)).length());
                }
            });
            try {
                peripheral.holdPosition(helm, computer, java.util.Optional.of(1.0), java.util.Optional.of(2.0), java.util.Optional.empty());
            } catch (dan200.computercraft.api.lua.LuaException e) {
                refused[0] = e.getMessage();
            }
            try {
                peripheral.holdPosition(helm, computer, java.util.Optional.of(1.0), java.util.Optional.of(Double.NaN), java.util.Optional.of(3.0));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                refused[1] = e.getMessage();
            }
            try {
                peripheral.setDampener(helm, computer, false);
                return peripheral.holdPosition(helm, computer, java.util.Optional.of(at[1].x), java.util.Optional.of(at[1].y), java.util.Optional.of(at[1].z));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition(x, y, z) was refused: " + e.getMessage());
                return false;
            }
        }, (helm, ship) -> {
            at[2] = helm.worldSpot();
            speed[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
        }, helm -> {
            if (at[1] == null || at[2] == null) {
                helper.fail("the Helm was never read");
            } else if (!"holdPosition takes no numbers (here) or three (x, y, z)".equals(refused[0]) || !"bad argument #2 (number expected, got nan)".equals(refused[1])) {
                helper.fail("two numbers were answered with " + refused[0] + ", and not a number with " + refused[1]);
            } else if (past[0] > 0.25) {
                helper.fail("sent to " + at[1] + " from " + at[0] + ", the Helm swung " + past[0] + " blocks past it");
            } else if (at[2].distanceTo(at[1]) > 0.5) {
                helper.fail("sent to " + at[1] + " from " + at[0] + ", 150 ticks on the Helm is at " + at[2] + ", " + at[2].distanceTo(at[1]) + " blocks off");
            } else if (speed[0] > 0.1) {
                helper.fail("at its spot the ship still moves: " + speed[0]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR G: an axis the script holds with {@code setInput} wins on that axis under {@code holdPosition}, as a key wins over
     * a hold. The rig's ship is told to hold where it is and, in the same tick, given half of surge: it goes ahead, north, the command
     * still standing. Twenty ticks on the script lets go of the axis (all zero, not {@code clearInput}, which would end the command),
     * and the hold brings the ship back: 150 ticks after the command its Helm is within half a block of the spot and the ship is still.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsMoveAxisWinsUnderItsHoldPosition(GameTestHelper helper) {
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        net.minecraft.world.phys.Vec3[] at = new net.minecraft.world.phys.Vec3[2];
        double[] speed = {Double.NaN};
        // How far north of the spot the Helm ever was.
        double[] ahead = {0.0};
        String[] said = new String[2];
        autopilotShip(helper, new BlockPos(382_000, 200, 3_000), (ship, helm) -> { }, (helm, computer) -> {
            at[0] = helm.worldSpot();
            eachTick(helper, 148, () -> {
                net.minecraft.world.phys.Vec3 now = helm.worldSpot();
                if (now != null) {
                    ahead[0] = Math.max(ahead[0], at[0].z - now.z);
                }
            });
            boolean kept;
            try {
                kept = peripheral.holdPosition(helm, computer, java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("holdPosition() was refused: " + e.getMessage());
                return false;
            }
            scriptInput(helper, helm, computer, 0.5, 0, 0, 0, 0, 0);
            said[0] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
            helper.runAfterDelay(20, () -> {
                scriptInput(helper, helm, computer, 0, 0, 0, 0, 0, 0);
                said[1] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
            });
            return kept;
        }, (helm, ship) -> {
            at[1] = helm.worldSpot();
            speed[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length();
        }, helm -> {
            String held = "{command=holdPosition, x=" + (at[0] == null ? "?" : at[0].x + ", y=" + at[0].y + ", z=" + at[0].z) + "}";
            if (at[0] == null || at[1] == null) {
                helper.fail("the Helm was never read");
            } else if (!held.equals(said[0]) || !held.equals(said[1])) {
                helper.fail("told to hold at " + at[0] + ", getAutopilot said " + said[0] + " with the axis held and " + said[1] + " once let go");
            } else if (ahead[0] < 0.5) {
                helper.fail("half of surge under holdPosition took the Helm only " + ahead[0] + " blocks ahead of its spot");
            } else if (at[1].distanceTo(at[0]) > 0.5) {
                helper.fail("the axis let go after going " + ahead[0] + " blocks ahead, 150 ticks on the Helm is " + at[1].distanceTo(at[0]) + " blocks from its spot: " + at[1] + ", not " + at[0]);
            } else if (speed[0] > 0.1) {
                helper.fail("back at its spot the ship still moves: " + speed[0]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: {@code approachDock()} flies a vessel in to a Docking Clamp. The rig's ship, its pilot up, stands with its bow
     * three and a half blocks south of the cell in front of a station's clamp, two blocks to the east of the line in, turned 20
     * degrees off it and rolled 15. With a redstone signal at the clamp the script's command turns it square, takes it across and in, and the clamp
     * takes it: the game bus is told once ({@code HelmAutopilotEndedEvent}, {@code approachDock}, {@code docked}). Before the station
     * is there the answer is false.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockFliesInUntilTheClampTakesTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(354_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        java.util.Set<String> phases = new java.util.LinkedHashSet<>();
        approachDock(helper, pos, true, said, kept, (rig, clamp) -> notePhase(phases, rig), (docked, ended) -> {
            if (kept[0]) {
                helper.fail("approachDock answered true with no clamp in range");
            } else if (!kept[1] || !"{command=approachDock}".equals(said[0])) {
                helper.fail("beside a clamp approachDock was kept " + kept[1] + ", and the Helm said " + said[0]);
            } else if (!docked) {
                helper.fail("the clamp did not take the ship; " + said[1]);
            } else if (!ended.equals(List.of("approachDock docked"))) {
                helper.fail("the ship docked, the game bus was told " + ended);
            } else if (!phases.contains("closing") || !List.of("approaching", "waiting", "closing").containsAll(phases)) {
                // Not lined up it is on its way or waits; once the clamp would take it, it closes: the last phase before the dock.
                helper.fail("getAutopilot().phase on the way in read " + phases + ", which must hold closing and no other word than approaching and waiting");
            } else {
                helper.succeed();
            }
        });
    }

    /** Notes the phase {@code getAutopilot()} gives the Helm of {@code rig} this tick, if it gives one. */
    private static void notePhase(java.util.Set<String> phases, DockRig rig) {
        var command = rig.peripheral().getAutopilot(rig.helm());
        if (command != null && command.get("phase") != null) {
            phases.add(String.valueOf(command.get("phase")));
        }
    }

    /**
     * PROGRESS 3720, "no GameTest for a station that is turned or moves": the {@code approachDock} rig with its station turned 30 degrees
     * about the up before the watch begins, so the clamp no longer looks along a world axis and the cell in front of it is not where the
     * vessel was set to come in. The command still flies the vessel in square to the turned clamp and the clamp takes it, told once.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockDocksAtATurnedStation(GameTestHelper helper) {
        dockAtAStationThatWas(helper, new BlockPos(394_000, 200, 3_000), "turned 30 degrees", 30, ship -> {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond(ship.logicalPose().orientation()).rotateY(Math.toRadians(30)));
        });
    }

    /**
     * The rig with a Docking Collar on the station in its clamp's place and one on the vessel's bow: the command brings opening to opening, and the
     * vessel is taken, told once.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockBringsCollarToCollar(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_700, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        String[] built = {"not built"};
        approachDock(helper, pos, true, 600, station -> {
            BlockPos clamp = StationGameTests.clampOf(space, station.getName()).getBlockPos();
            var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                    .filter(ship -> !ship.isRemoved() && ship != station && new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(),
                            ship.logicalPose().position().z()).distanceTo(Vec3.atCenterOf(pos)) < 16).toList();
            helper.assertTrue(ships.size() == 1, ships.size() + " vessels beside the station, not one");
            var blocks = com.voidreclaimer.station.StationAssembly.blocksOf(space, ships.getFirst());
            BlockPos bow = blocks.stream().min(java.util.Comparator.comparingInt(net.minecraft.core.Vec3i::getZ)).orElseThrow();
            // Each ring hangs on its ship by one block, over the one behind its opening.
            space.setBlockAndUpdate(clamp.north().above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            space.setBlockAndUpdate(clamp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            CollarRig.put(space, clamp, com.voidreclaimer.hull.tube.TubeKind.COLLAR, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.DOWN);
            space.setBlockAndUpdate(clamp.above(2), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
            space.setBlockAndUpdate(bow.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            CollarRig.put(space, bow.north(), com.voidreclaimer.hull.tube.TubeKind.COLLAR, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.DOWN);
            built[0] = "a collar at " + clamp.toShortString() + " and one at " + bow.north().toShortString() + ", " + blocks.size() + " blocks before it";
        }, said, kept, null, (docked, ended) -> {
            VoidReclaimer.LOGGER.info("Collar to collar: {}; ended {}; {}", built[0], ended, said[1]);
            if (!kept[1]) {
                helper.fail("approachDock was not kept with a collar in range (" + built[0] + "); " + said[1]);
            } else if (!ended.equals(List.of("approachDock docked"))) {
                helper.fail("collar to collar the game bus was told " + ended + " (" + built[0] + "); " + said[1]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The same with the station drifting north, away from the vessel, at 2 blocks a second from before the watch, the in-game check
     * owed by "CC: {@code approachDock()}": the vessel keeps up with the clamp as it flies in, and the clamp takes it. Fast enough that
     * a hold blind to the clamp's own velocity would trail the cell by about 2 blocks ({@code ship.helmHoldClosing} is 1 a block) and
     * never reach it; north, since the rig's forced chunks run along z.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockDocksAtADriftingStation(GameTestHelper helper) {
        dockAtAStationThatWas(helper, new BlockPos(395_000, 200, 3_000), "drifting north at 2 blocks a second", 0,
                ship -> com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0, 0, -2)));
    }

    /**
     * PROGRESS 3754, "no GameTest ... for a second clamp in range": the rig, its clamp powered, and a second station built six blocks
     * west of the first before the command is given, its clamp powered and facing south as the first's does, so both are free, ready
     * and well inside the docking range. The command takes the nearer clamp ({@code DockingApproach.nearestClamp}), keeps it, and that
     * clamp takes the vessel, told once; the second holds nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockTakesTheNearerOfTwoClamps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(397_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String second = "vr_test_" + pos.getX() + "_dock_west";
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        String[] built = {"not built"};
        // In the rig's forced chunk column (x - 8 to x + 7), five blocks clear of the first station.
        int x = pos.getX() - 6, y = pos.getY(), z = pos.getZ();
        approachDock(helper, pos, true, 600, stationShip -> {
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 11) + " void_reclaimer:station_core[facing=north]");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 10) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 9) + " void_reclaimer:docking_clamp[facing=south]");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z - 9) + " minecraft:redstone_block");
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) space.getBlockEntity(new BlockPos(x, y, z - 11));
            core.setStationName(second);
            var result = com.voidreclaimer.station.StationAssembly.assemble(core);
            var near = StationGameTests.clampOf(space, "vr_test_" + pos.getX() + "_dock");
            var far = StationGameTests.clampOf(space, second);
            Vec3 nearFront = near == null ? null : com.voidreclaimer.ship.Ships.worldCentre(space, near.front());
            Vec3 farFront = far == null ? null : com.voidreclaimer.ship.Ships.worldCentre(space, far.front());
            Vec3 bow = new Vec3(pos.getX() + 2.5, pos.getY() + 0.5, pos.getZ() - 4.0);
            built[0] = result + String.format(java.util.Locale.ROOT, ", the first clamp's cell %.2f and the second's %.2f from the bow's middle",
                    nearFront == null ? Double.NaN : nearFront.distanceTo(bow), farFront == null ? Double.NaN : farFront.distanceTo(bow));
        }, said, kept, null, (docked, ended) -> {
            var far = StationGameTests.clampOf(space, second);
            boolean farHolds = far != null && far.isHolding();
            StationGameTests.remove(server, space, pos, second);
            VoidReclaimer.LOGGER.info("Two clamps: second station {}; docked {}, ended {}, the second clamp {}; {}", built[0], docked, ended,
                    far == null ? "gone" : farHolds ? "holds something" : "holds nothing", said[1]);
            if (!built[0].startsWith("ASSEMBLED") || far == null) {
                helper.fail("the second station was not built: " + built[0] + ", its clamp " + far);
            } else if (!kept[1] || !"{command=approachDock}".equals(said[0])) {
                helper.fail("with two clamps in range approachDock was kept " + kept[1] + ", and the Helm said " + said[0] + " (" + built[0] + ")");
            } else if (farHolds) {
                helper.fail("the further clamp took the vessel, not the nearer: " + built[0] + "; " + said[1]);
            } else if (!docked) {
                helper.fail("the nearer of two clamps did not take the ship (" + built[0] + "); " + said[1]);
            } else if (!ended.equals(List.of("approachDock docked"))) {
                helper.fail("the ship docked with a second clamp in range, the game bus was told " + ended);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The rig, its clamp powered, with {@code station} done to the station's ship before the watch: the clamp's face looks
     * {@code turned} degrees off south in the world as the watch begins, and the clamp takes the vessel, told once.
     */
    private static void dockAtAStationThatWas(GameTestHelper helper, BlockPos pos, String how, double turned,
                                              java.util.function.Consumer<dev.ryanhcode.sable.sublevel.ServerSubLevel> station) {
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        String[] clampSeen = new String[2];
        double[] faceOff = {Double.NaN};
        approachDock(helper, pos, true, 600, station, said, kept, (rig, clamp) -> {
            if (clamp == null) {
                return;
            }
            Vec3 at = com.voidreclaimer.ship.Ships.worldCentre(rig.space(), clamp.getBlockPos());
            if (at == null) {
                return;
            }
            String seen = String.format("%.2f %.2f %.2f", at.x, at.y, at.z);
            if (clampSeen[0] == null) {
                clampSeen[0] = seen;
                Vec3 front = com.voidreclaimer.ship.Ships.worldCentre(rig.space(), clamp.front());
                if (front != null) {
                    faceOff[0] = Math.abs(Math.toDegrees(Math.atan2(front.x - at.x, front.z - at.z)));
                }
            }
            clampSeen[1] = seen;
        }, (docked, ended) -> {
            String where = "the clamp stood at " + clampSeen[0] + " as the watch began, its face " + String.format("%.1f", faceOff[0])
                    + " degrees off south, and at " + clampSeen[1] + " at the last";
            VoidReclaimer.LOGGER.info("Dock at a station {}: docked {}, ended {}, {}; {}", how, docked, ended, where, said[1]);
            if (!(Math.abs(faceOff[0] - turned) <= 2.0)) {
                helper.fail("the station was to be " + how + ", but " + where);
            } else if (!kept[1] || !"{command=approachDock}".equals(said[0])) {
                helper.fail("beside the clamp of a station " + how + ", approachDock was kept " + kept[1] + ", and the Helm said " + said[0]);
            } else if (!docked) {
                helper.fail("the clamp of a station " + how + " did not take the ship (" + where + "); " + said[1]);
            } else if (!ended.equals(List.of("approachDock docked"))) {
                helper.fail("the ship docked at a station " + how + ", the game bus was told " + ended);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * PROGRESS 3720, "no GameTest ... for a command ended a tick before a dock telling nothing": the {@code approachDock} rig, its clamp
     * powered, and the script clears its command once the hull is at most a tick from the clamp's cell at the speed it closes. The
     * vessel coasts in, and from the clear on the test asks the clamp to dock each tick ({@code DockingClampBlockEntity.dock}, as a
     * computer on the clamp can), since the clamp's own look comes only every {@code LOOK_TICKS} of the game's time and would put the
     * dock anywhere up to five ticks on, by when the run began. So the clamp takes it within the two ticks a Helm's last word of flying
     * counts ({@code DockingAutopilots.FRESH}), but the command had already ended, told as {@code cleared}: the dock tells no
     * {@code docked} end of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aCommandClearedTheTickBeforeADockTellsNoDockedEnd(GameTestHelper helper) {
        BlockPos pos = new BlockPos(396_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] tick = {0};
        int[] clearedAt = {-1};
        int[] dockedAt = {-1};
        boolean[] cleared = new boolean[1];
        java.util.Deque<String> distances = new java.util.ArrayDeque<>();
        double[] last = {Double.NaN};
        approachDock(helper, pos, true, 600, said, kept, (rig, clamp) -> {
            tick[0]++;
            if (clamp != null && clamp.isDocked()) {
                if (dockedAt[0] < 0) {
                    dockedAt[0] = tick[0];
                }
                return;
            }
            if (clearedAt[0] < 0) {
                var approach = rig.helm().readout().approach();
                if (approach == null) {
                    return;
                }
                double distance = approach.distance();
                double step = last[0] - distance;
                last[0] = distance;
                distances.addLast(String.format("%d:%.3f", tick[0], distance));
                if (distances.size() > 6) {
                    distances.removeFirst();
                }
                if (!(step > 0 && distance <= step)) {
                    return;
                }
                cleared[0] = rig.peripheral().clearAutopilot(rig.helm(), rig.computer());
                clearedAt[0] = tick[0];
            }
            if (clamp != null && clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED) {
                dockedAt[0] = tick[0];
            }
        }, (docked, ended) -> {
            String how = "cleared " + cleared[0] + " at tick " + clearedAt[0] + ", docked at " + dockedAt[0] + ", the last distances " + distances;
            VoidReclaimer.LOGGER.info("Cleared before the dock: {}, ended {}", how, ended);
            if (!docked) {
                helper.fail("the clamp did not take the ship (" + how + "); " + said[1]);
            } else if (clearedAt[0] < 0 || !cleared[0]) {
                helper.fail("the script did not clear its command before the dock: " + how + ", ended " + ended);
            } else if (dockedAt[0] - clearedAt[0] > 2) {
                // DockingAutopilots.FRESH: a dock later than that is no command's end whatever the guard says, and proves nothing here.
                helper.fail("the dock came " + (dockedAt[0] - clearedAt[0]) + " ticks after the clear, not within the two a Helm's word counts: " + how);
            } else if (!ended.equals(List.of("approachDock cleared"))) {
                helper.fail("a command cleared " + (dockedAt[0] - clearedAt[0]) + " ticks before the dock: the game bus was told " + ended + ", not its clear alone; " + how);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112n, the docked vessel's own computer hears of the dock: docking moves the Helm and its computer into the station, where
     * CC starts the computer again with nothing listening. The end {@code approachDock docked} says where the Helm went
     * ({@code getMovedTo}), a Helm stands there, and the first computer to call {@code listen()} on it within ten seconds is
     * handed {@code vr_autopilot_done approachDock docked}; one that listens after it hears nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDockedVesselsComputerHearsOfTheDockWhenItListensAgain(GameTestHelper helper) {
        aDockedEndWaitsForAListener(helper, new BlockPos(370_000, 200, 3_000), 5);
    }

    /** The same, with nobody listening for longer than the end is kept ({@code DOCKED_END_HELD_TICKS}): the computer hears nothing. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDockedEndIsNotKeptPastItsTime(GameTestHelper helper) {
        aDockedEndWaitsForAListener(helper, new BlockPos(371_000, 200, 3_000), com.voidreclaimer.compat.cc.CCEventBridge.DOCKED_END_HELD_TICKS + 2);
    }

    /** The real computer aboard the vessel in {@link #aRealComputerDockedHearsOfTheDockAfterItsRestart}: its folder is {@code computercraft/computer/<id>}. */
    private static final int REAL_DOCK_COMPUTER = 5_226_028;

    /**
     * PROGRESS 4815, n1112n with a real computer: the two tests above stand a script in for CC, so none showed that CC really starts a
     * docked vessel's computer again at the station, or that the end is kept for it then. Here a real CC computer stands on the rig's Helm
     * as it flies in, and its {@code startup.lua} notes each boot, finds the Helm, listens and waits for {@code vr_autopilot_done}, which
     * it writes down with the boot it came to. The clamp takes the vessel: its blocks, the computer among them, are the station's, CC boots
     * the computer there, and the end the dock kept for the Helm's new place reaches the second boot: {@code 2 approachDock docked}.
     * Each tick gives CC's thread real time ({@link CCRealComputerGameTests#pace}), and from the dock on 50 ms a tick, the game's own pace, so
     * the 200 ticks the end is kept are the ten seconds a player's computer has. A batch of its own: those waits slow every test beside it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_dock")
    public static void aRealComputerDockedHearsOfTheDockAfterItsRestart(GameTestHelper helper) {
        BlockPos pos = new BlockPos(393_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        dan200.computercraft.api.filesystem.WritableMount[] folder = new dan200.computercraft.api.filesystem.WritableMount[1];
        String[] setUp = new String[1];
        int[] ticks = new int[1];
        int[] listening = {-1};
        int[] dockedAt = {-1};
        int[] heardAt = {-1};
        BlockPos[] helmAt = new BlockPos[1];
        String startup = """
                local boots = fs.open("boots.log", "a") boots.writeLine("boot") boots.close()
                local count, file = 0, fs.open("boots.log", "r")
                while file.readLine() do count = count + 1 end
                file.close()
                local function note(line) local out = fs.open("done.log", "a") out.writeLine(count .. " " .. line) out.close() end
                local helm = peripheral.find("void_reclaimer:helm")
                if not helm then note("no helm") return end
                helm.listen()
                local _, _, command, reason = os.pullEvent("vr_autopilot_done")
                note(tostring(command) .. " " .. tostring(reason))
                """;
        approachDock(helper, pos, true, 700, said, kept, (rig, clamp) -> {
            if (ticks[0]++ == 0) {
                helmAt[0] = rig.helm().getBlockPos().immutable();
                try {
                    var mount = dan200.computercraft.api.ComputerCraftAPI.createSaveDirMount(rig.server(), "computer/" + REAL_DOCK_COMPUTER, 1_000_000L);
                    for (String old : List.of("boots.log", "done.log")) {
                        if (mount.exists(old)) {
                            mount.delete(old);
                        }
                    }
                    folder[0] = CCRealComputerGameTests.startComputerWith(helper, rig.space(), helmAt[0].above(), REAL_DOCK_COMPUTER, startup);
                } catch (java.io.IOException e) {
                    setUp[0] = "setting up the computer: " + e;
                }
                return;
            }
            if (folder[0] == null) {
                return;
            }
            if (listening[0] < 0 && com.voidreclaimer.compat.cc.ListeningComputers.count(rig.space(), helmAt[0]) > 0) {
                listening[0] = ticks[0];
            }
            boolean docked = clamp != null && clamp.isDocked();
            if (docked && dockedAt[0] < 0) {
                dockedAt[0] = ticks[0];
            }
            if (!docked) {
                if (listening[0] < 0) {
                    // Until its first boot listens, the computer gets the game's own pace (50 ms a tick), not the test's 3 ms: the flight
                    // docks about 73 ticks in, and a slow CI runner's CC had not run startup.lua's helm.listen() in 73 x 3 ms (a red main,
                    // 2026-12-18, run 50231673727). The server still ticks, so a call CC hands the main thread is served.
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                } else {
                    CCRealComputerGameTests.pace();
                }
            } else if (heardAt[0] < 0) {
                if (logLines(folder[0], "done.log").stream().anyMatch(line -> line.startsWith("2 "))) {
                    heardAt[0] = ticks[0];
                } else {
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }, (docked, ended) -> {
            List<String> boots = folder[0] == null ? List.of() : logLines(folder[0], "boots.log");
            List<String> done = folder[0] == null ? List.of() : logLines(folder[0], "done.log");
            String how = "boots " + boots.size() + ", heard " + done + "; listening from tick " + listening[0] + ", docked at " + dockedAt[0]
                    + ", the second boot heard at " + heardAt[0];
            VoidReclaimer.LOGGER.info("Real dock: {}", how);
            if (setUp[0] != null) {
                helper.fail(setUp[0]);
            } else if (!docked || !ended.equals(List.of("approachDock docked"))) {
                helper.fail("the clamp took the ship " + docked + ", the game bus was told " + ended + "; " + said[1]);
            } else if (listening[0] < 0 || listening[0] > dockedAt[0]) {
                helper.fail("the real computer was not listening to the vessel's Helm before the dock: " + how);
            } else if (boots.size() != 2) {
                helper.fail("CC did not start the docked computer again at the station once: " + how);
            } else if (!done.equals(List.of("2 approachDock docked"))) {
                helper.fail("the docked computer's second boot did not hear the end the dock kept for it, once and alone: " + how);
            } else {
                helper.succeed();
            }
        });
    }

    /** The lines of a file in a real computer's folder, none when it is not there. */
    private static List<String> logLines(dan200.computercraft.api.filesystem.WritableMount folder, String name) {
        try {
            return folder.exists(name) ? CCRealComputerGameTests.read(folder, name).lines().filter(line -> !line.isEmpty()).toList() : List.of();
        } catch (java.io.IOException e) {
            return List.of("reading " + name + ": " + e);
        }
    }

    /** What a computer that starts to listen on a docked ship hears (ap-docked-here): where it is, the station's name and the clamp's middle. */
    private static final java.util.regex.Pattern HERE = java.util.regex.Pattern.compile("\\[\\[vr_docked_here, (?:back|left), [^,\\]]*, [-0-9.E]+, [-0-9.E]+, [-0-9.E]+\\]\\]");

    /**
     * A computer listens to the docked Helm {@code after} ticks after the dock, and another a tick later. Two events are kept at that Helm
     * for it: the end {@code approachDock docked} and the ship's own {@code vr_docked} (ap-docked-ship-events), both handed over once. A computer
     * that listens when none is kept (the first past the time, or the second) is told where it is instead, {@code vr_docked_here} (ap-docked-here).
     */
    private static void aDockedEndWaitsForAListener(GameTestHelper helper, BlockPos pos, int after) {
        boolean inTime = after <= com.voidreclaimer.compat.cc.CCEventBridge.DOCKED_END_HELD_TICKS;
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] since = new int[1];
        String[] found = new String[1];
        var first = new CCPeripheralGameTests.TestComputer("back");
        var second = new CCPeripheralGameTests.TestComputer("left");
        approachDock(helper, pos, true, 700, said, kept, (rig, clamp) -> {
            if (clamp == null || !clamp.isDocked() || found[0] != null && found[0].startsWith("no ")) {
                return;
            }
            since[0]++;
            if (since[0] != after && since[0] != after + 1) {
                return;
            }
            BlockPos to = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> rig.ship().getUniqueId().equals(event.getShip())
                    && com.voidreclaimer.api.event.HelmAutopilotEndedEvent.DOCKED.equals(event.getReason())).map(event -> event.getMovedTo())
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (to == null) {
                found[0] = "no docked end that says where the Helm went";
            } else if (!(rig.space().getBlockEntity(to) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) || !clamp.holds(to)) {
                found[0] = "no Helm of the docked vessel at " + to + ", where the end said it went";
            } else if (since[0] == after) {
                found[0] = "kept " + com.voidreclaimer.compat.cc.ListeningComputers.held(rig.space(), to) + " before, listening "
                        + rig.peripheral().listen(helm, first);
                found[0] += ", " + com.voidreclaimer.compat.cc.ListeningComputers.held(rig.space(), to) + " after";
            } else {
                rig.peripheral().listen(helm, second);
                rig.peripheral().stopListening(helm, first);
                rig.peripheral().stopListening(helm, second);
            }
        }, (docked, ended) -> {
            String heard = CCPeripheralGameTests.describe(first);
            if (!docked || !ended.equals(List.of("approachDock docked"))) {
                helper.fail("the clamp took the ship " + docked + ", the game bus was told " + ended + "; " + said[1]);
            } else if (!"kept 2 before, listening true, 0 after".equals(found[0])) {
                helper.fail(after + " ticks after the dock: " + found[0] + " (" + since[0] + " ticks docked)");
            } else if (inTime && !(heard.contains("[vr_autopilot_done, back, approachDock, docked, ") && heard.matches(".*\\[vr_docked, back, [^\\]]*\\].*"))) {
                helper.fail("the docked Helm's computer listened " + after + " ticks after the dock and heard " + heard);
            } else if (inTime && heard.contains("vr_docked_here")) {
                helper.fail("a computer handed the dock's own events was told where it is as well: " + heard);
            } else if (!inTime && !HERE.matcher(heard).matches()) {
                // Past the time the events are kept a computer that starts to listen is told where it is instead (ap-docked-here).
                helper.fail("a computer that listened " + after + " ticks after the dock, past the time the end is kept, heard " + heard + ", not only where it is");
            } else if (!HERE.matcher(CCPeripheralGameTests.describe(second)).matches()) {
                // The events are handed over once: the next computer to listen is told where it is, and hears nothing of the dock.
                helper.fail("the end is handed over once; a second computer heard " + CCPeripheralGameTests.describe(second) + ", not only where it is");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: a clamp with no redstone signal would not take the vessel, so {@code approachDock()} lines it up and waits
     * three blocks out, never touching: the command stands, nothing docks and no end is told.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockWaitsOffAClampThatWouldNotTakeIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(355_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        java.util.Set<String> phases = new java.util.LinkedHashSet<>();
        approachDock(helper, pos, false, said, kept, (rig, clamp) -> notePhase(phases, rig), (docked, ended) -> {
            if (!kept[1] || docked || !ended.isEmpty()) {
                helper.fail("at a clamp with no signal approachDock was kept " + kept[1] + ", docked " + docked + ", ends told " + ended);
            } else if (!"{command=approachDock}".equals(said[2])) {
                helper.fail("waiting off the clamp the Helm said " + said[2]);
            } else if (!said[1].startsWith("waits")) {
                helper.fail("the ship does not wait lined up three blocks out: " + said[1]);
            } else if (!phases.contains("waiting") || phases.contains("closing") || !List.of("approaching", "waiting").containsAll(phases)) {
                helper.fail("off a clamp that would not take it getAutopilot().phase read " + phases + ", which must hold waiting and never closing");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: a clamp that turns the vessel away for a landing cell that is taken ends {@code approachDock}
     * {@code refused}, once, and the script keeps the Helm. The cell freed and the command given again while the clamp still
     * remembers that refusal, the old refusal does not end the new command: it flies in and docks.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockIsRefusedByATakenCellAndGivenAgainDocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(356_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] step = new int[1];
        boolean[] again = new boolean[1];
        String[] after = new String[1];
        approachDock(helper, pos, true, said, kept, (rig, clamp) -> {
            if (clamp == null || clamp.isDocked()) {
                return;
            }
            // The cell behind the one at the clamp's face, where the block behind the bow would land: taken by a block nothing bumps into.
            BlockPos cell = clamp.front().south();
            if (step[0] == 0) {
                rig.space().setBlockAndUpdate(cell, net.minecraft.world.level.block.Blocks.STRUCTURE_VOID.defaultBlockState());
                step[0] = 1;
            } else if (step[0] == 1 && !rig.ended().isEmpty()) {
                after[0] = rig.reads();
                rig.space().setBlockAndUpdate(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                again[0] = rig.peripheral().approachDock(rig.helm(), rig.computer());
                step[0] = 2;
            }
        }, (docked, ended) -> {
            if (!kept[1]) {
                helper.fail("beside a clamp approachDock was not kept");
            } else if (step[0] != 2) {
                helper.fail("a landing cell taken, the command was not ended; " + said[1] + ", ends told " + ended);
            } else if (!"null true".equals(after[0]) || !again[0]) {
                helper.fail("refused, the Helm read " + after[0] + " (no command, the script's still), and the command given again was kept " + again[0]);
            } else if (!docked || !ended.equals(List.of("approachDock refused", "approachDock docked"))) {
                helper.fail("the cell freed and the command given again: docked " + docked + ", the game bus was told " + ended + "; " + said[1]);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112m: a clamp with no redstone signal never takes the vessel, and {@code approachDock} does not wait for ever: 600 ticks
     * of waiting off the clamp and it ends {@code not_ready}, once, the script keeping the Helm. Not before: a tick counts only
     * with the hull at its waiting spot, so the end comes no sooner than 600 ticks after the command, and within 650 of the first
     * tick the rig read the ship as waiting.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockGivesUpOnAClampThatStaysNotReady(GameTestHelper helper) {
        BlockPos pos = new BlockPos(369_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] tick = new int[1];
        int[] waitsFrom = {-1};
        int[] endedAt = {-1};
        String[] after = new String[1];
        approachDock(helper, pos, false, 800, said, kept, (rig, clamp) -> {
            tick[0]++;
            if (waitsFrom[0] < 0 && said[1] != null && said[1].startsWith("waits")) {
                waitsFrom[0] = tick[0];
            }
            if (endedAt[0] < 0 && !rig.ended().isEmpty()) {
                endedAt[0] = tick[0];
                after[0] = rig.reads();
            }
        }, (docked, ended) -> {
            if (!kept[1] || docked) {
                helper.fail("beside a clamp with no signal approachDock was kept " + kept[1] + ", docked " + docked + "; " + said[1]);
            } else if (waitsFrom[0] < 0) {
                helper.fail("the ship never waited off the clamp; " + said[1]);
            } else if (!ended.equals(List.of("approachDock not_ready"))) {
                helper.fail("waiting from tick " + waitsFrom[0] + " off a clamp with no signal, the game bus was told " + ended + "; " + said[1]);
            } else if (endedAt[0] < 600 || endedAt[0] > waitsFrom[0] + 650) {
                helper.fail("the command ended at tick " + endedAt[0] + ", waiting from " + waitsFrom[0] + ": not after 600 ticks of waiting");
            } else if (!"null true".equals(after[0])) {
                helper.fail("ended not_ready, the Helm read " + after[0] + " (no command, the script's still)");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The known issue of "A docking approach's wait count gets its own test" (2026-11-14): a script that gives {@code approachDock}
     * again while it stands does not start the wait again. The vessel waits off a clamp with no signal and the script renews the
     * command every 100 ticks: each renewal is kept, and the command still ends {@code not_ready}, once, within 650 ticks of the
     * first tick the rig read the ship as waiting, as one given only once does.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRenewedApproachDockKeepsItsWaitCount(GameTestHelper helper) {
        BlockPos pos = new BlockPos(374_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] tick = new int[1];
        int[] waitsFrom = {-1};
        int[] endedAt = {-1};
        List<Boolean> renewals = new ArrayList<>();
        approachDock(helper, pos, false, 800, said, kept, (rig, clamp) -> {
            tick[0]++;
            if (waitsFrom[0] < 0 && said[1] != null && said[1].startsWith("waits")) {
                waitsFrom[0] = tick[0];
            }
            if (endedAt[0] < 0 && !rig.ended().isEmpty()) {
                endedAt[0] = tick[0];
            }
            if (waitsFrom[0] >= 0 && endedAt[0] < 0 && (tick[0] - waitsFrom[0]) % 100 == 50) {
                renewals.add(rig.peripheral().approachDock(rig.helm(), rig.computer()));
            }
        }, (docked, ended) -> {
            if (!kept[1] || docked) {
                helper.fail("beside a clamp with no signal approachDock was kept " + kept[1] + ", docked " + docked + "; " + said[1]);
            } else if (waitsFrom[0] < 0) {
                helper.fail("the ship never waited off the clamp; " + said[1]);
            } else if (renewals.size() < 5 || renewals.contains(false)) {
                helper.fail("waiting from tick " + waitsFrom[0] + ", the command given again was kept " + renewals + "; " + said[1]);
            } else if (!ended.equals(List.of("approachDock not_ready"))) {
                helper.fail("given again every 100 ticks while it waited (from tick " + waitsFrom[0] + "), the command was told " + ended
                        + ": a renewal started the wait again; " + said[1]);
            } else if (endedAt[0] > waitsFrom[0] + 650) {
                helper.fail("the command ended at tick " + endedAt[0] + ", waiting from " + waitsFrom[0] + ": a renewal started the wait again");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: the station gone while the vessel waits off its clamp, {@code approachDock} ends {@code out_of_range},
     * once, and the script keeps the Helm.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockEndsWhenItsClampIsGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(357_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] step = new int[1];
        String[] after = new String[1];
        approachDock(helper, pos, false, said, kept, (rig, clamp) -> {
            if (step[0] == 0 && said[1] != null && said[1].startsWith("waits")) {
                StationGameTests.remove(rig.server(), rig.space(), rig.pos(), rig.station());
                step[0] = 1;
            } else if (step[0] > 0 && ++step[0] == 12) {
                after[0] = rig.reads();
            }
        }, (docked, ended) -> {
            if (step[0] == 0) {
                helper.fail("the ship never waited off the clamp: " + said[1]);
            } else if (docked || !ended.equals(List.of("approachDock out_of_range"))) {
                helper.fail("the station gone: docked " + docked + ", the game bus was told " + ended);
            } else if (!"null true".equals(after[0])) {
                helper.fail("ten ticks after the station went the Helm read " + after[0] + " (no command, the script's still)");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: the command keeps its clamp, so a clamp that takes another vessel ends it {@code out_of_range} too. While
     * the rig's ship waits, a block of stone is made a vessel in the cell at the clamp's face and the clamp docks it by hand: the
     * command ends once, nothing is told {@code docked} for the ship that still flies, and the script keeps the Helm.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aScriptsApproachDockEndsWhenItsClampTakesAnotherVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(358_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] step = new int[1];
        String[] after = new String[2];
        approachDock(helper, pos, false, said, kept, (rig, clamp) -> {
            if (clamp == null) {
                return;
            }
            if (step[0] == 0 && said[1] != null && said[1].startsWith("waits")) {
                var approach = rig.helm().readout().approach();
                if (approach != null) {
                    BlockPos at = BlockPos.containing(approach.point());
                    command(rig.server(), rig.space(), rig.pos(), "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
                    command(rig.server(), rig.space(), rig.pos(), "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
                    step[0] = 1;
                }
            } else if (step[0] > 0 && ++step[0] == 7) {
                // The new vessel has ticked: the clamp, which has no signal, is worked by hand.
                after[0] = String.valueOf(clamp.dock());
            } else if (step[0] == 18) {
                after[1] = rig.reads();
            }
        }, (docked, ended) -> {
            if (step[0] == 0) {
                helper.fail("the ship never waited off the clamp: " + said[1]);
            } else if (!"DOCKED".equals(after[0])) {
                // Not taken, the stone is a vessel of its own still, with no name to remove it by: the next run starts with no ships.
                helper.fail("the clamp did not take the stone at its face: " + after[0]);
            } else if (!ended.equals(List.of("approachDock out_of_range"))) {
                helper.fail("its clamp took another vessel, the game bus was told " + ended);
            } else if (!"null true".equals(after[1])) {
                helper.fail("ten ticks after its clamp took another vessel the Helm read " + after[1] + " (no command, the script's still)");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: a dock is told as the command's end only while the command stands. The rig's ship, waiting off a clamp
     * with no signal, is set with its bow in the cell at the clamp's face; two ticks on, in one tick, the script ends its command
     * and the clamp is worked by hand. The clamp takes the ship and the one end told is the script's own ({@code cleared}), not
     * {@code docked}: the Helm said it flew in a tick before, and that alone is not the command.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd(GameTestHelper helper) {
        BlockPos pos = new BlockPos(359_000, 200, 3_000);
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] step = new int[1];
        String[] after = new String[1];
        approachDock(helper, pos, false, said, kept, (rig, clamp) -> {
            if (clamp == null || clamp.isDocked()) {
                return;
            }
            if (step[0] == 0 && said[1] != null && said[1].startsWith("waits")) {
                var approach = rig.helm().readout().approach();
                if (approach == null) {
                    return;
                }
                var pose = rig.ship().logicalPose();
                Vec3 local = pose.transformPositionInverse(approach.point());
                BlockPos bow = null;
                double least = Double.MAX_VALUE;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(rig.space(), rig.ship())) {
                    double far = block.distToCenterSqr(local.x, local.y, local.z);
                    if (far < least) {
                        least = far;
                        bow = block.immutable();
                    }
                }
                Vec3 middle = pose.transformPosition(Vec3.atCenterOf(bow));
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(rig.ship()).teleport(new org.joml.Vector3d(pose.position())
                        .add(approach.point().x - middle.x, approach.point().y - middle.y, approach.point().z - middle.z), new org.joml.Quaterniond(pose.orientation()));
                step[0] = 1;
            } else if (step[0] > 0 && ++step[0] == 4) {
                boolean stood = rig.peripheral().getAutopilot(rig.helm()) != null;
                after[0] = stood + " " + rig.peripheral().clearAutopilot(rig.helm(), rig.computer()) + " " + clamp.dock();
            }
        }, (docked, ended) -> {
            if (step[0] == 0) {
                helper.fail("the ship never waited off the clamp: " + said[1]);
            } else if (!"true true DOCKED".equals(after[0]) || !docked) {
                helper.fail("the command stood, was ended and the clamp took the ship: " + after[0] + ", docked " + docked);
            } else if (!ended.equals(List.of("approachDock cleared"))) {
                helper.fail("the script ended its command before the dock, the game bus was told " + ended);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * CC item 2, PR I: a vessel may have more than one Helm, each with its own script and command, and a clamp that takes it ends
     * each command once ({@code DockingAutopilots} knows a Helm by its vessel and its place). A vessel of stone and two Helms, each
     * flown by a script of its own under {@code faceDirection}, is slid up to a clamp with no signal and docked by hand: the game bus
     * is told {@code faceDirection docked} twice, once at each Helm and each saying where its Helm went, and nothing more ten ticks on.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClampThatTakesAVesselWithTwoHelmsEndsEachCommandOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(384_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String station = "vr_test_" + pos.getX() + "_dock";
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The vessel first, two cells clear of where the clamp's face will be: a stone at its bow, then two Helms.
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 6) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 7) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                nameShip(server, space, pos.south(6));
                // The station: core, one stone, the clamp facing south at the end; its face is the cell z + 3.
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                var core = (com.voidreclaimer.station.StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(station);
                if (com.voidreclaimer.station.StationAssembly.assemble(core) != com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED) {
                    removeShip(server, space, pos);
                    helper.fail("station assembly failed");
                    return;
                }
                whenAboardTicks(helper, space, pos, 5, () -> {
                    var vessel = shipNamed(space, pos);
                    List<com.voidreclaimer.ship.HelmBlockEntity> helms = new java.util.ArrayList<>();
                    if (vessel != null) {
                        for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, vessel)) {
                            if (space.getBlockEntity(block) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                                helms.add(helm);
                            }
                        }
                    }
                    if (helms.size() != 2) {
                        StationGameTests.remove(server, space, pos, station);
                        removeShip(server, space, pos);
                        helper.fail("the vessel " + vessel + " has " + helms.size() + " Helms, not two");
                        return;
                    }
                    java.util.UUID id = vessel.getUniqueId();
                    BlockPos first = helms.get(0).getBlockPos().immutable(), second = helms.get(1).getBlockPos().immutable();
                    TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id.equals(event.getShip()));
                    // Its bow into the clamp's face, just short of touching.
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(vessel).teleport(new org.joml.Vector3d(vessel.logicalPose().position()).add(0, 0, -1.9),
                            new org.joml.Quaterniond(vessel.logicalPose().orientation()));
                    // Each Helm its own script, and each script the same command: the nose north, as it lies.
                    var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
                    var computers = List.of(new CCPeripheralGameTests.TestComputer("back"), new CCPeripheralGameTests.TestComputer("left"));
                    boolean[] kept = new boolean[2];
                    try {
                        for (int i = 0; i < 2; i++) {
                            kept[i] = peripheral.faceDirection(helms.get(i), computers.get(i), 0, 0, -1);
                        }
                    } catch (dan200.computercraft.api.lua.LuaException e) {
                        helper.fail("faceDirection refused: " + e.getMessage());
                    }
                    helper.runAfterDelay(5, () -> {
                        var clamp = StationGameTests.clampOf(space, station);
                        // Both commands stand as the clamp takes the vessel, five ticks of flying on.
                        String stood = unnumbered(peripheral.getAutopilot(helms.get(0))) + ", " + unnumbered(peripheral.getAutopilot(helms.get(1)));
                        String took = clamp == null ? "no clamp" : String.valueOf(clamp.dock());
                        java.util.function.Supplier<List<String>> ends = () -> TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id.equals(event.getShip()))
                                .map(event -> event.getCommand() + " " + event.getReason() + " at " + (event.getHelm().equals(first) ? "the first" : event.getHelm().equals(second) ? "the second" : event.getHelm())
                                        + (event.getMovedTo() != null && space.getBlockEntity(event.getMovedTo()) instanceof com.voidreclaimer.ship.HelmBlockEntity ? ", moved to a Helm" : ", moved to " + event.getMovedTo()))
                                .sorted().toList();
                        List<String> told = ends.get();
                        java.util.Set<BlockPos> movedTo = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id.equals(event.getShip()))
                                .map(com.voidreclaimer.api.event.HelmAutopilotEndedEvent::getMovedTo).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
                        helper.runAfterDelay(10, () -> {
                            List<String> later = ends.get();
                            StationGameTests.remove(server, space, pos, station);
                            if (!"DOCKED".equals(took)) {
                                // Not taken, the vessel is a ship of its own still.
                                removeShip(server, space, pos);
                            }
                            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id.equals(event.getShip()));
                            List<String> each = List.of("faceDirection docked at the first, moved to a Helm", "faceDirection docked at the second, moved to a Helm");
                            if (!kept[0] || !kept[1] || stood.contains("null")) {
                                helper.fail("the commands were kept " + kept[0] + " and " + kept[1] + ", and stood " + stood + " at the dock");
                            } else if (!"DOCKED".equals(took)) {
                                helper.fail("the clamp did not take the vessel: " + took);
                            } else if (!told.equals(each) || movedTo.size() != 2) {
                                helper.fail("the clamp took a vessel with two Helms under commands, the game bus was told " + told + " (" + movedTo.size() + " places)");
                            } else if (!later.equals(each)) {
                                helper.fail("ten ticks after the dock the game bus had been told " + later);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        });
    }

    /**
     * The rig for {@code approachDock}: the autopilot's ship, a station built north of it with a clamp facing it ({@code powered} or
     * not), the ship then set two blocks east, 20 degrees off and rolled 15, and a script that gives the command and renews it. {@code said[1]}
     * is how the approach read at the end ("waits" first when the hull is 2.5 to 3.5 blocks out and lined up within 3 degrees).
     */
    private static void approachDock(GameTestHelper helper, BlockPos pos, boolean powered, String[] said, boolean[] kept,
                                     java.util.function.BiConsumer<Boolean, List<String>> check) {
        approachDock(helper, pos, powered, said, kept, null, check);
    }

    /** What a test's own step in the {@code approachDock} rig works with; {@code said[1]} is how the approach read a tick ago. */
    private record DockRig(MinecraftServer server, ServerLevel space, BlockPos pos, String station, com.voidreclaimer.compat.cc.HelmPeripheral peripheral,
                           CCPeripheralGameTests.TestComputer computer, com.voidreclaimer.ship.HelmBlockEntity helm,
                           dev.ryanhcode.sable.sublevel.ServerSubLevel ship, String[] said) {
        /** The ends told of this rig's ship so far, as "command reason". */
        List<String> ended() {
            return TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> ship.getUniqueId().equals(event.getShip()))
                    .map(event -> event.getCommand() + " " + event.getReason()).toList();
        }

        /** What the script reads of its command and of the Helm: "null true" for no command and the Helm still its own. */
        String reads() {
            return unnumbered(peripheral.getAutopilot(helm)) + " " + peripheral.hasControl(helm, computer);
        }
    }

    /**
     * The same, with {@code each} run first on every tick the rig watches: the rig and the station's clamp (null once the station is
     * gone). Once the clamp holds a vessel the rig's Helm may be no more: a step looks at {@code clamp.isDocked()} before it asks the Helm.
     */
    private static void approachDock(GameTestHelper helper, BlockPos pos, boolean powered, String[] said, boolean[] kept,
                                     @javax.annotation.Nullable java.util.function.BiConsumer<DockRig, com.voidreclaimer.station.DockingClampBlockEntity> each,
                                     java.util.function.BiConsumer<Boolean, List<String>> check) {
        approachDock(helper, pos, powered, 480, said, kept, each, check);
    }

    /** The same, watched for {@code watch} ticks (480 as a rule) and checked 20 ticks after. */
    private static void approachDock(GameTestHelper helper, BlockPos pos, boolean powered, int watch, String[] said, boolean[] kept,
                                     @javax.annotation.Nullable java.util.function.BiConsumer<DockRig, com.voidreclaimer.station.DockingClampBlockEntity> each,
                                     java.util.function.BiConsumer<Boolean, List<String>> check) {
        approachDock(helper, pos, powered, watch, null, said, kept, each, check);
    }

    /**
     * The same with {@code stationShip} run once on the station's ship, five ticks after it is assembled and before the rig watches: a
     * test turns the station or sets it going. With no station ship by then (or two), the test fails there.
     */
    private static void approachDock(GameTestHelper helper, BlockPos pos, boolean powered, int watch,
                                     @javax.annotation.Nullable java.util.function.Consumer<dev.ryanhcode.sable.sublevel.ServerSubLevel> stationShip,
                                     String[] said, boolean[] kept,
                                     @javax.annotation.Nullable java.util.function.BiConsumer<DockRig, com.voidreclaimer.station.DockingClampBlockEntity> each,
                                     java.util.function.BiConsumer<Boolean, List<String>> check) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String station = "vr_test_" + pos.getX() + "_dock";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        java.util.UUID[] id = new java.util.UUID[1];
        BlockPos[] helmAt = new BlockPos[1];
        boolean[] docked = new boolean[1];
        String[] gone = new String[1];
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        holdShip(helper, pos, false, 8000, watch + 20, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            helmAt[0] = seat.helmPos().immutable();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            kept[0] = peripheral.approachDock(helm, computer);
            // The bow's face is at z - 4: the clamp at z - 9 looks south at the cell z - 8.
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 11) + " void_reclaimer:station_core[facing=north]");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 10) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 9) + " void_reclaimer:docking_clamp[facing=south]");
            if (powered) {
                command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z - 9) + " minecraft:redstone_block");
            }
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) space.getBlockEntity(pos.north(11));
            core.setStationName(station);
            if (com.voidreclaimer.station.StationAssembly.assemble(core) != com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED) {
                said[1] = "station assembly failed";
                return;
            }
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.teleport(new org.joml.Vector3d(ship.logicalPose().position()).add(2, 0, 0), new org.joml.Quaterniond(ship.logicalPose().orientation()).rotateY(Math.toRadians(20)).rotateZ(Math.toRadians(15)));
            helper.runAfterDelay(5, () -> {
                if (stationShip != null) {
                    var stationShips = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                            .filter(sub -> !sub.isRemoved() && station.equals(sub.getName())).toList();
                    helper.assertTrue(stationShips.size() == 1, stationShips.size() + " station ships named " + station + ", not one");
                    stationShip.accept(stationShips.get(0));
                }
                kept[1] = peripheral.approachDock(helm, computer) && peripheral.hasControl(helm, computer);
                said[0] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                // Every tick: the script speaks every 60 for the dead man's switch, until the clamp has the ship and the Helm is no more.
                int[] tick = new int[1];
                var rig = new DockRig(server, space, pos, station, peripheral, computer, helm, ship, said);
                eachTick(helper, watch, () -> {
                    var clamp = StationGameTests.clampOf(space, station);
                    if (each != null) {
                        each.accept(rig, clamp);
                    }
                    if (docked[0]) {
                        return;
                    }
                    if (clamp != null && clamp.isDocked()) {
                        docked[0] = true;
                        said[1] = "docked after " + tick[0] + " ticks";
                        return;
                    }
                    var approach = helm.readout().approach();
                    said[1] = approach == null ? "no approach" : (Math.abs(approach.distance() - 3.0) <= 0.5 && approach.yaw() <= 3.0 && approach.level() <= 3.0 ? "waits " : "flies ")
                            + approach.distance() + " blocks out, yaw " + approach.yaw() + ", level " + approach.level() + ", drift " + java.util.Arrays.toString(approach.drift())
                            + ", ready " + approach.ready() + ", refused " + approach.refused() + " at " + tick[0];
                    said[2] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                    if (gone[0] == null && unnumbered(peripheral.getAutopilot(helm)) == null) {
                        gone[0] = "no command from tick " + tick[0] + " (the script's still " + peripheral.hasControl(helm, computer) + ")";
                    }
                    if (++tick[0] % 60 == 0) {
                        peripheral.setRcsLock(helm, computer, true);
                    }
                });
            });
        }, log -> {
            StationGameTests.remove(server, space, pos, station);
            List<String> ended = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id[0].equals(event.getShip()))
                    .map(event -> event.getCommand() + " " + event.getReason() + (event.getHelm().equals(helmAt[0]) ? "" : " at " + event.getHelm() + ", not the Helm's " + helmAt[0])).toList();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            // Every failure's message says how the rig stood, so a run that went wrong before the test's own step can be read.
            said[1] += "; the command was kept " + kept[1] + ", the Helm said " + said[0] + " then and " + said[2] + " at the end, "
                    + (gone[0] == null ? "a command to the last" : gone[0]) + ", ends told " + ended;
            check.accept(docked[0], ended);
        });
    }

    /**
     * CC item 2, PR H: {@code matchVelocity()} keeps pace under a script, and tells of its end. The rig's ship, its pilot up and its
     * script's dampener off, is told to match a block of stone going north at 2 blocks a second beside it: 80 ticks on it goes north
     * at that speed. Then the stone is gone: the command ends by itself, the game bus is told once ({@code HelmAutopilotEndedEvent},
     * {@code matchVelocity}, {@code out_of_range}), and the script still has the Helm. With no vessel in range the answer is false. The
     * command keeps its own vessel (n1116z-ap-match-owns-target): the Helm's own match is never made by it, and ending the match by hand
     * leaves the command standing. Ending the command and giving another in its place are told as ends, with their own reasons
     * ({@code cleared}, {@code replaced}), in order.
     * The computer listens, and hears every end once as {@code vr_autopilot_done} with the command's name and the reason.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd(GameTestHelper helper) {
        BlockPos pos = new BlockPos(353_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        boolean[] kept = new boolean[4];
        String[] said = new String[7];
        String[] named = new String[1];
        org.joml.Vector3d[] pace = new org.joml.Vector3d[2];
        java.util.UUID[] id = new java.util.UUID[1];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            // The script listens (H's second PR): a pilot getting up is heard too, so only the autopilot's events are counted.
            peripheral.listen(helm, computer);
            // Nothing beside it yet: nothing to match.
            kept[0] = peripheral.matchVelocity(helm, computer);
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        target = sub;
                    }
                }
                if (target == null) {
                    helper.fail("the second vessel did not assemble at " + at);
                    return;
                }
                target.setName(targetName);
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(target).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -2), new org.joml.Vector3d());
                var paced = target;
                peripheral.setDampener(helm, computer, false);
                kept[1] = peripheral.matchVelocity(helm, computer) && peripheral.hasControl(helm, computer);
                said[0] = unnumbered(peripheral.getAutopilot(helm)) + " of " + vesselOf(peripheral.getAutopilot(helm)) + ", the Helm's match " + peripheral.getMatchedVessel(helm);
                // The table names the vessel itself (n1116z-ap-autopilot-match-vessel), so a script needs no second call.
                var standing = peripheral.getAutopilot(helm);
                named[0] = standing == null ? "no command" : String.valueOf(standing.get("vessel"));
                // The command's vessel is its own: the Helm has no match of it to keep or to lose when the command ends or another takes its place.
                said[4] = peripheral.clearAutopilot(helm, computer) + " " + peripheral.getMatchedVessel(helm);
                peripheral.matchVelocity(helm, computer);
                peripheral.faceVelocity(helm, computer);
                said[5] = unnumbered(peripheral.getAutopilot(helm)) + " of " + peripheral.getMatchedVessel(helm);
                // And when the script ends the Helm's match by hand: the command has its own vessel and stands.
                peripheral.matchVelocity(helm, computer);
                peripheral.clearMatchedVessel(helm);
                said[6] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                kept[3] = peripheral.matchVelocity(helm, computer);
                helper.runAfterDelay(80, () -> {
                    // The script speaks again, for the dead man's switch.
                    peripheral.setRcsLock(helm, computer, true);
                    pace[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
                    pace[1] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(paced).getLinearVelocity(new org.joml.Vector3d());
                    said[1] = String.valueOf(unnumbered(peripheral.getAutopilot(helm)));
                    said[2] = String.valueOf(TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id[0].equals(event.getShip())).count());
                    remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
                    helper.runAfterDelay(25, () -> {
                        said[3] = unnumbered(peripheral.getAutopilot(helm)) + " of " + peripheral.getMatchedVessel(helm);
                        kept[2] = peripheral.hasControl(helm, computer);
                        peripheral.stopListening(helm, computer);
                    });
                });
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            List<String> ended = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id[0].equals(event.getShip()))
                    .map(event -> event.getCommand() + " " + event.getReason() + " " + (event.getLevel() == space)).toList();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            List<Object[]> heard = computer.events.stream().filter(event -> String.valueOf(event[0]).startsWith("vr_autopilot")).toList();
            if (kept[0]) {
                helper.fail("matchVelocity answered true with no vessel in range");
            } else if (!kept[1] || !("{command=matchVelocity} of " + targetName + ", the Helm's match null").equals(said[0])) {
                helper.fail("beside a vessel matchVelocity was kept " + kept[1] + ", and the Helm said " + said[0]);
            } else if (!targetName.equals(named[0])) {
                helper.fail("getAutopilot().vessel read " + named[0] + ", not the matched vessel " + targetName);
            } else if (!"true null".equals(said[4])) {
                helper.fail("clearAutopilot ended matchVelocity and left the match: " + said[4]);
            } else if (!"{command=faceVelocity} of null".equals(said[5]) || !kept[3]) {
                helper.fail("another command in matchVelocity's place left the Helm saying " + said[5] + "; matchVelocity again was kept " + kept[3]);
            } else if (!"{command=matchVelocity}".equals(said[6])) {
                helper.fail("the Helm's match cleared by hand, the matchVelocity command with its own vessel did not stand: " + said[6]);
            } else if (pace[0] == null || pace[1].distance(0, 0, -2) > 0.1 || pace[0].distance(pace[1]) > 1.0E-3) {
                // To the vessel's speed exactly: a command that keeps pace has the last of the drift taken off, as a pilot's match has.
                helper.fail("80 ticks on the ship does not keep pace with a vessel going north at 2: " + pace[0] + " beside " + pace[1]);
            } else if (!"{command=matchVelocity}".equals(said[1]) || !"3".equals(said[2])) {
                // The three the script made itself; keeping pace for 80 ticks, renewed, tells of none.
                helper.fail("while it kept pace the command read " + said[1] + ", and " + said[2] + " ends were told");
            } else if (!"null of null".equals(said[3])) {
                helper.fail("the matched vessel gone, the Helm still said " + said[3]);
            } else if (!ended.equals(List.of("matchVelocity cleared true", "matchVelocity replaced true", "faceVelocity replaced true",
                    "matchVelocity out_of_range true"))) {
                helper.fail("ended by the script, replaced twice and the vessel gone, the game bus was told " + ended);
            } else if (heard.size() != 4 || !readsEnd(heard.get(0), "matchVelocity", "cleared") || !readsEnd(heard.get(1), "matchVelocity", "replaced")
                    || !readsEnd(heard.get(2), "faceVelocity", "replaced") || !readsEnd(heard.get(3), "matchVelocity", "out_of_range")
                    || !"vr_autopilot_done".equals(com.voidreclaimer.compat.cc.CCEventBridge.AUTOPILOT_DONE)) {
                helper.fail("the matched vessel gone, the listening computer heard " + CCPeripheralGameTests.describe(computer));
            } else if (!kept[2]) {
                helper.fail("its command ended, the script lost the Helm");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The known issue of CC item 2, PR H ("nor for a refused {@code matchVelocity()} leaving a match that is past the picking range
     * and inside the keeping one"): with {@code ship.helmMatchRange} at 10, the script's ship matches a stone 7 blocks off; the stone
     * is moved to 13 blocks off, past where a match starts and inside where one is kept (15). {@code matchVelocity()} given again
     * there is refused, and the command and its match stand: nothing is told, and ten ticks on they still stand. In a batch of its
     * own, since every Helm reads the range.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helmMatchRange")
    public static void aRefusedMatchVelocityKeepsTheMatchItHad(GameTestHelper helper) {
        BlockPos pos = new BlockPos(376_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        double before = com.voidreclaimer.Config.HELM_MATCH_RANGE.get();
        com.voidreclaimer.Config.HELM_MATCH_RANGE.set(10.0);
        String[] said = new String[1];
        java.util.UUID[] id = new java.util.UUID[1];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        target = sub;
                    }
                }
                if (target == null) {
                    said[0] = "the second vessel did not assemble at " + at;
                    return;
                }
                target.setName(targetName);
                var paced = target;
                double near = com.voidreclaimer.ship.SpeedMatch.gap(ship.boundingBox(), paced.boundingBox());
                peripheral.setDampener(helm, computer, false);
                boolean first = peripheral.matchVelocity(helm, computer);
                String matched = unnumbered(peripheral.getAutopilot(helm)) + " of " + vesselOf(peripheral.getAutopilot(helm));
                // Six blocks further east, still at rest: past the picking range, inside the keeping one.
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(paced);
                body.teleport(new org.joml.Vector3d(paced.logicalPose().position()).add(6, 0, 0), new org.joml.Quaterniond(paced.logicalPose().orientation()));
                helper.runAfterDelay(5, () -> {
                    double far = com.voidreclaimer.ship.SpeedMatch.gap(ship.boundingBox(), paced.boundingBox());
                    String standing = unnumbered(peripheral.getAutopilot(helm)) + " of " + vesselOf(peripheral.getAutopilot(helm));
                    boolean again = peripheral.matchVelocity(helm, computer);
                    String refused = unnumbered(peripheral.getAutopilot(helm)) + " of " + vesselOf(peripheral.getAutopilot(helm));
                    helper.runAfterDelay(10, () -> {
                        String later = unnumbered(peripheral.getAutopilot(helm)) + " of " + vesselOf(peripheral.getAutopilot(helm));
                        List<String> ended = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id[0].equals(event.getShip()))
                                .map(event -> event.getCommand() + " " + event.getReason()).toList();
                        String wanted = "{command=matchVelocity} of " + targetName;
                        said[0] = String.format("the stone %.2f blocks off then %.2f", near, far) + "; matchVelocity kept " + first + " (" + matched
                                + "), moved " + standing + ", given again kept " + again + " (" + refused + "), 10 ticks on " + later + ", ends told " + ended;
                        if (near < 10.0 && far > 10.5 && far < 14.5 && first && !again && wanted.equals(matched) && wanted.equals(standing)
                                && wanted.equals(refused) && wanted.equals(later) && ended.isEmpty() && peripheral.hasControl(helm, computer)) {
                            said[0] = "ok";
                        }
                    });
                });
            });
        }, log -> {
            com.voidreclaimer.Config.HELM_MATCH_RANGE.set(before);
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0] != null && id[0].equals(event.getShip()));
            if ("ok".equals(said[0])) {
                helper.succeed();
            } else {
                helper.fail("with the match range at 10, a refused matchVelocity: " + said[0] + "; " + log);
            }
        });
    }

    /**
     * n1112l, every end is told: a clamp that takes the vessel under a command other than {@code approachDock} ends that command
     * {@code docked}. The rig's ship, waiting off a clamp with no signal, is set with its bow in the cell at the clamp's face and
     * the script ends its approach ({@code cleared}). Six ticks on, the Helm long since under no command, in one tick the script
     * gives {@code holdPosition} and the clamp is worked by hand: the hold, which the Helm never ticked under, is told
     * {@code docked}, at the Helm's place in the vessel's plot.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aClampTakingAShipUnderAnotherCommandEndsThatCommandDocked(GameTestHelper helper) {
        aClampTakesAHoldingShip(helper, new BlockPos(365_000, 200, 3_000), 0);
    }

    /**
     * The same with the hold standing ten ticks before the clamp is worked: by then only the Helm's own tick has said, tick by
     * tick, that it flies under a command (the call's word is long stale), and the hold is still told {@code docked}.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aClampTakingAShipThatHeldAWhileEndsItsHoldDocked(GameTestHelper helper) {
        aClampTakesAHoldingShip(helper, new BlockPos(367_000, 200, 3_000), 10);
    }

    /** The script gives {@code holdPosition} and the clamp is worked {@code holdTicks} ticks later, 0 for the same tick. */
    private static void aClampTakesAHoldingShip(GameTestHelper helper, BlockPos pos, int holdTicks) {
        String[] said = new String[3];
        boolean[] kept = new boolean[2];
        int[] step = new int[1];
        String[] after = new String[1];
        approachDock(helper, pos, false, said, kept, (rig, clamp) -> {
            if (clamp == null || clamp.isDocked()) {
                return;
            }
            if (step[0] == 0 && said[1] != null && said[1].startsWith("waits")) {
                var approach = rig.helm().readout().approach();
                if (approach == null) {
                    return;
                }
                var pose = rig.ship().logicalPose();
                Vec3 local = pose.transformPositionInverse(approach.point());
                BlockPos bow = null;
                double least = Double.MAX_VALUE;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(rig.space(), rig.ship())) {
                    double far = block.distToCenterSqr(local.x, local.y, local.z);
                    if (far < least) {
                        least = far;
                        bow = block.immutable();
                    }
                }
                Vec3 middle = pose.transformPosition(Vec3.atCenterOf(bow));
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(rig.ship()).teleport(new org.joml.Vector3d(pose.position())
                        .add(approach.point().x - middle.x, approach.point().y - middle.y, approach.point().z - middle.z), new org.joml.Quaterniond(pose.orientation()));
                rig.peripheral().clearAutopilot(rig.helm(), rig.computer());
                step[0] = 1;
            } else if (step[0] > 0 && ++step[0] == 7) {
                try {
                    after[0] = String.valueOf(rig.peripheral().holdPosition(rig.helm(), rig.computer(), java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()));
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    after[0] = e.getMessage();
                }
            }
            if (step[0] == 7 + holdTicks && after[0] != null && !after[0].contains(" ")) {
                after[0] += " " + clamp.dock();
            }
        }, (docked, ended) -> {
            if (step[0] == 0) {
                helper.fail("the ship never waited off the clamp: " + said[1]);
            } else if (!"true DOCKED".equals(after[0]) || !docked) {
                helper.fail("holdPosition was kept and the clamp took the ship: " + after[0] + ", docked " + docked);
            } else if (!ended.equals(List.of("approachDock cleared", "holdPosition docked"))) {
                helper.fail("the clamp took a ship that held its position, the game bus was told " + ended);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112l, the match is the command's own: a second computer's {@code matchVelocity} takes the Helm from a first one's, which is
     * told {@code replaced}, and the vessel the second one picked stands: five ticks on it still keeps pace and nothing more was told (the
     * takeover dropped the first one's match, and once took the new one with it, so the command ended {@code out_of_range} a tick
     * later; since n1116z-ap-match-owns-target the vessel is in the command and nothing is shared). Then a player takes the chair: the
     * command ends {@code pilot}, and the pilot's dampener does not keep pace with a vessel the script picked.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anotherComputersMatchVelocityKeepsItsMatchUntilAPilotSits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(368_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var first = new CCPeripheralGameTests.TestComputer("back");
        var second = new CCPeripheralGameTests.TestComputer("left");
        java.util.UUID[] id = new java.util.UUID[1];
        List<String> steps = new ArrayList<>();
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        sub.setName(targetName);
                    }
                }
                steps.add("first: " + peripheral.matchVelocity(helm, first) + " " + vesselOf(peripheral.getAutopilot(helm)));
                steps.add("second: " + peripheral.matchVelocity(helm, second) + " " + vesselOf(peripheral.getAutopilot(helm)) + " " + endsOf(id[0]));
                helper.runAfterDelay(5, () -> {
                    steps.add("five ticks on: " + unnumbered(peripheral.getAutopilot(helm)) + " " + vesselOf(peripheral.getAutopilot(helm)) + " " + endsOf(id[0]));
                    steps.add("sat: " + helm.seat(player));
                    helper.runAfterDelay(5, () -> steps.add("a pilot: " + unnumbered(peripheral.getAutopilot(helm)) + " " + vesselOf(peripheral.getAutopilot(helm)) + " " + endsOf(id[0])));
                });
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            List<String> wanted = List.of("first: true " + targetName, "second: true " + targetName + " [matchVelocity replaced]",
                    "five ticks on: {command=matchVelocity} " + targetName + " [matchVelocity replaced]", "sat: true",
                    "a pilot: null null [matchVelocity replaced, matchVelocity pilot]");
            if (!steps.equals(wanted)) {
                helper.fail("step by step the Helm said " + steps + ", not " + wanted);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1116z-ap-match-owns-target: a script's {@code matchNearestVessel()} match and its {@code matchVelocity()} command no longer share
     * one slot. The match is made and the command given: the command is made of its own vessel and leaves the match standing. The match is
     * cleared by hand: the command stands. The match is made again and the command ended: the match stands.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMatchVelocityCommandAndTheHelmsMatchAreTwoThings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(428_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        java.util.UUID[] id = new java.util.UUID[1];
        List<String> steps = new ArrayList<>();
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        sub.setName(targetName);
                    }
                }
                steps.add("match: " + peripheral.matchNearestVessel(helm) + " " + peripheral.getMatchedVessel(helm));
                steps.add("command: " + peripheral.matchVelocity(helm, computer) + " " + vesselOf(peripheral.getAutopilot(helm)) + ", the match " + peripheral.getMatchedVessel(helm));
                peripheral.clearMatchedVessel(helm);
                steps.add("match cleared: " + vesselOf(peripheral.getAutopilot(helm)) + ", the match " + peripheral.getMatchedVessel(helm) + " " + endsOf(id[0]));
                steps.add("match again: " + peripheral.matchNearestVessel(helm));
                steps.add("command ended: " + peripheral.clearAutopilot(helm, computer) + ", the match " + peripheral.getMatchedVessel(helm));
                peripheral.clearMatchedVessel(helm);
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            List<String> wanted = List.of("match: true " + targetName, "command: true " + targetName + ", the match " + targetName,
                    "match cleared: " + targetName + ", the match null []", "match again: true", "command ended: true, the match " + targetName);
            if (!steps.equals(wanted)) {
                helper.fail("step by step the Helm said " + steps + ", not " + wanted);
            } else {
                helper.succeed();
            }
        });
    }

    /** The vessel a standing {@code matchVelocity} command keeps pace with, as {@code getAutopilot} names it; null with none. */
    private static Object vesselOf(@javax.annotation.Nullable java.util.Map<String, Object> autopilot) {
        return autopilot == null ? null : autopilot.get("vessel");
    }

    /** The ends told of the ship {@code id} so far, as "command reason", for the tests of n1112l. */
    private static List<String> endsOf(java.util.UUID id) {
        return TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id.equals(event.getShip())).map(event -> event.getCommand() + " " + event.getReason()).toList();
    }

    /** What {@code computer} heard of autopilot commands ending, as "command reason". */
    private static List<String> endsHeard(CCPeripheralGameTests.TestComputer computer) {
        return computer.events.stream().filter(event -> "vr_autopilot_done".equals(event[0])).map(event -> event[2] + " " + event[3]).toList();
    }

    /**
     * n1112l, every end is told: a player taking the chair ends the script's command {@code pilot}, once, on the game bus and to a
     * listening computer. The script keeps the Helm, with no command.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPilotTakingTheSeatEndsAScriptsCommandAndTellsOfIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(362_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        java.util.UUID[] id = new java.util.UUID[1];
        String[] said = new String[4];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            helper.runAfterDelay(3, () -> {
                peripheral.listen(helm, computer);
                said[0] = String.valueOf(peripheral.faceVelocity(helm, computer));
                helper.runAfterDelay(5, () -> {
                    // Five ticks under the command and nothing is told: only its end is.
                    said[1] = unnumbered(peripheral.getAutopilot(helm)) + " " + endsOf(id[0]);
                    said[2] = String.valueOf(helm.seat(player));
                    helper.runAfterDelay(5, () -> {
                        said[3] = unnumbered(peripheral.getAutopilot(helm)) + " " + (helm.script() != null);
                        peripheral.stopListening(helm, computer);
                    });
                });
            });
        }, log -> {
            List<String> ended = endsOf(id[0]);
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            if (!"true".equals(said[0]) || !"{command=faceVelocity} []".equals(said[1])) {
                helper.fail("at an empty Helm faceVelocity was kept " + said[0] + "; five ticks on the Helm said, and the bus was told, " + said[1]);
            } else if (!"true".equals(said[2]) || !"null true".equals(said[3])) {
                helper.fail("the player sat " + said[2] + "; five ticks on the command and whether the Helm has a script read " + said[3]);
            } else if (!ended.equals(List.of("faceVelocity pilot"))) {
                helper.fail("a pilot took the seat under a command, the game bus was told " + ended);
            } else if (!endsHeard(computer).equals(ended)) {
                helper.fail("a pilot took the seat under a command, the listening computer heard " + CCPeripheralGameTests.describe(computer));
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The reviewer's list of n1112l ("{@code pilot} told from a script's own call while a pilot sits"): a player takes the chair and,
     * in the same tick, before the Helm's own tick has seen them, the script gives another command. That call is refused, and it is
     * the call that tells of the old command's end: {@code pilot}, once, on the game bus and to the listening computer; the tick
     * after tells nothing more.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aScriptsCallUnderANewPilotTellsThePilotEndOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(377_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        java.util.UUID[] id = new java.util.UUID[1];
        String[] said = new String[4];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            helper.runAfterDelay(3, () -> {
                peripheral.listen(helm, computer);
                try {
                    said[0] = String.valueOf(peripheral.faceDirection(helm, computer, 0, 0, -1));
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    said[0] = "refused: " + e.getMessage();
                }
                helper.runAfterDelay(5, () -> {
                    said[1] = String.valueOf(helm.seat(player));
                    // The same tick: the Helm has not ticked since the player sat.
                    said[2] = peripheral.faceVelocity(helm, computer) + " " + endsOf(id[0]);
                    helper.runAfterDelay(5, () -> {
                        said[3] = unnumbered(peripheral.getAutopilot(helm)) + " " + (helm.script() != null);
                        peripheral.stopListening(helm, computer);
                        player.stopRiding();
                    });
                });
            });
        }, log -> {
            List<String> ended = endsOf(id[0]);
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            if (!"true".equals(said[0]) || !"true".equals(said[1])) {
                helper.fail("at an empty Helm faceDirection was kept " + said[0] + "; the player sat " + said[1]);
            } else if (!"false [faceDirection pilot]".equals(said[2])) {
                helper.fail("a script's faceVelocity in the tick a pilot sat answered, and the bus had been told, " + said[2]);
            } else if (!"null true".equals(said[3])) {
                helper.fail("five ticks on the command and whether the Helm has a script read " + said[3]);
            } else if (!ended.equals(List.of("faceDirection pilot"))) {
                helper.fail("a script's call in the tick a pilot sat, then the Helm's own ticks: the game bus was told " + ended);
            } else if (!endsHeard(computer).equals(ended)) {
                helper.fail("a script's call in the tick a pilot sat: the listening computer heard " + CCPeripheralGameTests.describe(computer));
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112l, every end is told: a Helm that loses its script (its computer cut off) ends the command {@code script_lost}, once.
     * The lost computer listens too, and hears nothing (it is cut off, so CC would refuse it the event) and is dropped from the Helm's
     * list when the end is told; another that listens to the Helm does hear it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aLostScriptsCommandIsToldAsEnded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(363_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var computer = new CCPeripheralGameTests.TestComputer("back");
        var ear = new CCPeripheralGameTests.TestComputer("left");
        java.util.UUID[] id = new java.util.UUID[1];
        String[] said = new String[3];
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            helper.runAfterDelay(3, () -> {
                peripheral.listen(helm, computer);
                peripheral.listen(helm, ear);
                said[0] = String.valueOf(peripheral.faceVelocity(helm, computer));
                helper.runAfterDelay(5, () -> {
                    computer.attached = false;
                    // The Helm asks after its computer once a second.
                    helper.runAfterDelay(30, () -> {
                        said[1] = String.valueOf(helm.script());
                        said[2] = String.valueOf(com.voidreclaimer.compat.cc.ListeningComputers.count(player.level(), helm.getBlockPos()));
                        peripheral.stopListening(helm, ear);
                    });
                });
            });
        }, log -> {
            List<String> ended = endsOf(id[0]);
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            if (!"true".equals(said[0]) || !"null".equals(said[1])) {
                helper.fail("faceVelocity was kept " + said[0] + "; 30 ticks after its computer was cut off the Helm's script was " + said[1]);
            } else if (!ended.equals(List.of("faceVelocity script_lost"))) {
                helper.fail("the script lost under a command, the game bus was told " + ended);
            } else if (!endsHeard(ear).equals(ended)) {
                helper.fail("the script lost under a command, another listening computer heard " + CCPeripheralGameTests.describe(ear));
            } else if (!endsHeard(computer).isEmpty()) {
                helper.fail("the script lost under a command, the lost computer heard " + CCPeripheralGameTests.describe(computer));
            } else if (!"1".equals(said[2])) {
                helper.fail("the script lost under a command, the Helm kept " + said[2] + " computers listening, not only the one still attached");
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1112l, every end is told, and only an end: a command of the same name given again by the same computer goes on untold
     * (new numbers or not); one of another name tells the old {@code replaced}; another computer taking the Helm, with no
     * command of its own, tells {@code replaced}; and a script letting go of the Helm ({@code clearInput}) tells {@code cleared}.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aCommandGivenAgainGoesOnAndOneTakenAwayIsToldReplaced(GameTestHelper helper) {
        BlockPos pos = new BlockPos(364_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var first = new CCPeripheralGameTests.TestComputer("back");
        var second = new CCPeripheralGameTests.TestComputer("left");
        java.util.UUID[] id = new java.util.UUID[1];
        List<String> steps = new ArrayList<>();
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            helper.runAfterDelay(3, () -> {
                try {
                    var none = java.util.Optional.<Double>empty();
                    peripheral.faceDirection(helm, first, 1, 0, 0);
                    peripheral.faceDirection(helm, first, 0, 0, 1);
                    peripheral.setDampener(helm, first, true);
                    steps.add("faced twice: " + endsOf(id[0]));
                    peripheral.holdPosition(helm, first, none, none, none);
                    peripheral.holdPosition(helm, first, java.util.Optional.of(1.0), java.util.Optional.of(2.0), java.util.Optional.of(3.0));
                    steps.add("held twice: " + endsOf(id[0]));
                    peripheral.setDampener(helm, second, true);
                    steps.add("another computer: " + endsOf(id[0]) + " " + unnumbered(peripheral.getAutopilot(helm)));
                    peripheral.faceVelocity(helm, second);
                    peripheral.clearInput(helm, second);
                    steps.add("let go: " + endsOf(id[0]) + " " + helm.script());
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    steps.add(e.getMessage());
                }
            });
        }, log -> {
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            List<String> wanted = List.of("faced twice: []", "held twice: [faceDirection replaced]",
                    "another computer: [faceDirection replaced, holdPosition replaced] null",
                    "let go: [faceDirection replaced, holdPosition replaced, faceVelocity cleared] null");
            if (!steps.equals(wanted)) {
                helper.fail("the ends told step by step were " + steps + ", not " + wanted);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * n1116z-ap-command-serial, -last-end and -self-flag: each new autopilot command takes the next number and a command given again by the
     * same computer under its name keeps its own; {@code getLastAutopilotEnd} says how the last command ended and whether the script caused
     * it, and the game bus and a listening computer hear the same two things with the end. The script's own {@code clearAutopilot}, its
     * taking a command's place and its letting go of the Helm are its own doing; another computer taking the Helm is not.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aCommandHasANumberAndItsEndSaysWhoCausedIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(421_000, 200, 3_000);
        var peripheral = new com.voidreclaimer.compat.cc.HelmPeripheral();
        var first = new CCPeripheralGameTests.TestComputer("back");
        var second = new CCPeripheralGameTests.TestComputer("left");
        java.util.UUID[] id = new java.util.UUID[1];
        List<String> steps = new ArrayList<>();
        holdShip(helper, pos, false, (player, ship) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) player.level().getBlockEntity(seat.helmPos());
            id[0] = ship.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            player.stopRiding();
            helper.runAfterDelay(3, () -> {
                try {
                    var none = java.util.Optional.<Double>empty();
                    peripheral.listen(helm, first);
                    steps.add("start: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.faceDirection(helm, first, 1, 0, 0);
                    peripheral.faceDirection(helm, first, 0, 0, 1);
                    peripheral.setDampener(helm, first, true);
                    steps.add("faced twice: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.faceVelocity(helm, first);
                    steps.add("another command: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.clearAutopilot(helm, first);
                    steps.add("cleared: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.holdPosition(helm, first, none, none, none);
                    steps.add("held: " + serialOf(peripheral, helm));
                    peripheral.setDampener(helm, second, true);
                    steps.add("taken: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.faceVelocity(helm, second);
                    steps.add("its own: " + serialOf(peripheral, helm));
                    peripheral.clearInput(helm, second);
                    steps.add("let go: " + serialOf(peripheral, helm) + " " + peripheral.getLastAutopilotEnd(helm));
                    peripheral.stopListening(helm, first);
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    steps.add(e.getMessage());
                }
            });
        }, log -> {
            List<String> bus = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> id[0].equals(event.getShip()))
                    .map(event -> event.getCommand() + " " + event.getReason() + " " + event.getSerial() + " " + event.isByScript()).toList();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> id[0].equals(event.getShip()));
            List<String> heard = first.events.stream().filter(event -> "vr_autopilot_done".equals(event[0]))
                    .map(event -> event[2] + " " + event[3] + " " + ((Number) event[4]).longValue() + " " + event[5]).toList();
            List<String> wanted = List.of("start: null null", "faced twice: 1 null",
                    "another command: 2 {serial=1, command=faceDirection, reason=replaced, byScript=true}",
                    "cleared: null {serial=2, command=faceVelocity, reason=cleared, byScript=true}", "held: 3",
                    "taken: null {serial=3, command=holdPosition, reason=replaced, byScript=false}", "its own: 4",
                    "let go: null {serial=4, command=faceVelocity, reason=cleared, byScript=true}");
            List<String> ends = List.of("faceDirection replaced 1 true", "faceVelocity cleared 2 true", "holdPosition replaced 3 false", "faceVelocity cleared 4 true");
            if (!steps.equals(wanted)) {
                helper.fail("the numbers and ends step by step were " + steps + ", not " + wanted);
            } else if (!bus.equals(ends)) {
                helper.fail("the game bus was told " + bus + ", not " + ends);
            } else if (!heard.equals(ends)) {
                helper.fail("a listening computer heard " + heard + ", not " + ends);
            } else {
                helper.succeed();
            }
        });
    }

    /** The number of the command that stands at the Helm, as {@code getAutopilot} says it, or "null" with none. */
    private static String serialOf(com.voidreclaimer.compat.cc.HelmPeripheral peripheral, com.voidreclaimer.ship.HelmBlockEntity helm) {
        var autopilot = peripheral.getAutopilot(helm);
        return autopilot == null ? "null" : String.valueOf(autopilot.get("serial"));
    }

    /** Without the parking hold an empty ship coasts, as it always has, whatever its last pilot's holds were. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anEmptyShipNotParkedKeepsGoing(GameTestHelper helper) {
        emptyShip(helper, new BlockPos(90_500, 200, 3_000), false, log -> {
            double speed = linearSpeed(log), spin = angularSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed < 1.0 || spin < 0.3) {
                helper.fail("something slowed an empty ship that was not parked: speed " + speed + ", spin " + spin + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * Matching speed: a second vessel coasts by at 2 blocks a second, and the pilot, dampener on, matches it. Shoved to 3 and spinning,
     * the ship comes back to the other's 2; it does not stop dead.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmMatchingAVesselHoldsItsSpeed(GameTestHelper helper) {
        matchShip(helper, new BlockPos(89_250, 200, 3_000), true, (speed, log) -> {
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (Math.abs(speed - 2.0) > 0.3) {
                helper.fail("the Helm did not hold the matched vessel's 2 blocks a second: speed " + speed + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /** Beside the same coasting vessel with no match, the dampener stops the ship dead, as it always has. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmNotMatchingStopsDeadBesideAVessel(GameTestHelper helper) {
        matchShip(helper, new BlockPos(90_250, 200, 3_000), false, (speed, log) -> {
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > STOPPED) {
                helper.fail("the dampener did not stop the ship beside a vessel it does not match: speed " + speed + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    private interface Ended {
        void accept(double speed, List<String> log);
    }

    /**
     * The holds ship with its holds on, and a block of stone assembled 9 blocks to its east and sent north at 2 blocks a second. These
     * tests read the speed only: {@link #theHoldsStopAShovedAndSpinningShip} and {@link #theHoldsSettleAShipWhateverItsTickOrder} are the
     * tests of the spin.
     */
    private static void matchShip(GameTestHelper helper, BlockPos pos, boolean match, Ended then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String targetName = "vr_test_" + pos.getX() + "_target";
        holdShip(helper, pos, true, (player, ship) -> {
            BlockPos at = pos.east(9);
            command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
            // The new vessel has no bounds until it has ticked: the rest waits for it.
            helper.runAfterDelay(5, () -> {
                dev.ryanhcode.sable.sublevel.ServerSubLevel target = null;
                for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (sub != ship && !sub.isRemoved() && sub.getName() == null && Vec3.atCenterOf(at).distanceToSqr(sub.logicalPose().position().x(),
                            sub.logicalPose().position().y(), sub.logicalPose().position().z()) < 9.0) {
                        target = sub;
                    }
                }
                if (target == null) {
                    helper.fail("the second vessel did not assemble at " + at);
                    return;
                }
                target.setName(targetName);
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(target).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -2), new org.joml.Vector3d());
                if (match) {
                    com.voidreclaimer.ship.HelmBlockEntity.Match made = com.voidreclaimer.ship.HelmBlockEntity.toggleMatch(player);
                    if (made == null || made.vessel() != target) {
                        helper.fail("the seated pilot did not match the vessel beside them: " + made);
                    }
                }
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -3), new org.joml.Vector3d(0, 1.0, 0));
            });
        }, log -> {
            remove(server, space, pos, "@e[name=" + targetName + ",limit=1]");
            then.accept(linearSpeed(log), log);
        });
    }

    /** The holds ship, its pilot gone before the shove; {@code parked} is whether they flipped the Helm's parking hold first, as the key does. */
    private static void emptyShip(GameTestHelper helper, BlockPos pos, boolean parked, java.util.function.Consumer<List<String>> then) {
        holdShip(helper, pos, !parked, (player, ship) -> {
            com.voidreclaimer.ship.HelmBlockEntity helm = parked ? com.voidreclaimer.ship.HelmBlockEntity.togglePark(player) : null;
            if (parked && (helm == null || !helm.parked())) {
                helper.fail("the seated pilot could not turn the parking hold on");
            }
            player.stopRiding();
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -3), new org.joml.Vector3d(0, 1.0, 0));
        }, then);
    }

    /**
     * A ship drifting and turning slower than the holds' dead band, its pilot seated with the dampener and the RCS lock on: the holds
     * don't push, so the Helm takes the drift off itself (the precision corrector would keep a drifting ship awake), and once Sable puts
     * the ship to sleep the ship layer, told the Helm holds it still, lets it rest rather than keeping it moving.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmHoldingItsShipStillLetsItRest(GameTestHelper helper) {
        double[] end = {Double.NaN, Double.NaN};
        holdShip(helper, new BlockPos(93_500, 200, 3_000), true, (player, ship) -> {
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -0.03), new org.joml.Vector3d(0, 0.03, 0));
            helper.runAfterDelay(HOLD_TICKS - 5, () -> {
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                end[0] = body.getLinearVelocity(new org.joml.Vector3d()).length() + body.getAngularVelocity(new org.joml.Vector3d()).length();
                var keep = com.voidreclaimer.ship.motion.ShipKeeper.keep(ship);
                end[1] = keep == null ? 0 : keep.kept;
            });
        }, log -> {
            if (Double.isNaN(end[0])) {
                helper.fail("lost the ship: " + log);
            } else if (end[0] > 0.0 || end[1] > 0) {
                helper.fail("a Helm holding its ship still: it drifts and turns at " + end[0] + " a second, kept moving " + (long) end[1] + " times; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The same slow drift with every thruster dry: nothing could push against it, so the Helm doesn't stop it for free. A ship can only
     * hold the axes it has working jets for.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHelmWithDryThrustersCannotStopADrift(GameTestHelper helper) {
        double[] end = {Double.NaN};
        holdShip(helper, new BlockPos(93_700, 200, 3_000), true, 0, (player, ship) -> {
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -0.03), new org.joml.Vector3d());
            helper.runAfterDelay(HOLD_TICKS - 5, () -> end[0] = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d()).length());
        }, log -> {
            if (Double.isNaN(end[0])) {
                helper.fail("lost the ship: " + log);
            } else if (Math.abs(end[0] - 0.03) > 0.0015) {
                helper.fail("a Helm with dry thrusters changed a 0.03 drift to " + end[0] + "; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /** What the Helm tests' cap was, for {@link #restoreTheCap}. */
    private static volatile double capBefore = Double.NaN;

    /** After the batch, not after the test: a test that fails or times out never gets to its last line, and the cap goes for every ship in the run. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "helm_cap")
    public static void restoreTheCap(ServerLevel level) {
        if (!Double.isNaN(capBefore)) {
            com.voidreclaimer.Config.HELM_SPEED_CAP.set(capBefore);
        }
    }

    private static void lowCap() {
        if (Double.isNaN(capBefore)) {
            capBefore = com.voidreclaimer.Config.HELM_SPEED_CAP.get();
        }
        com.voidreclaimer.Config.HELM_SPEED_CAP.set(1.0);
    }

    /** With the throttle held down, a ship stops speeding up at the cap, with the dampener off and nothing else holding it back. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm_cap")
    public static void aHeldKeyStopsAtTheSpeedCap(GameTestHelper helper) {
        lowCap();
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        double[] engineLeft = {Double.NaN};
        holdShip(helper, new BlockPos(90_800, 200, 3_000), false, (player, ship) -> {
            player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false));
            // Near the end. The overspeed brake would hold the speed down by itself, burning against the key until the engine ran dry: what it has left shows the key was capped.
            helper.runAfterDelay(HOLD_TICKS - 5, () -> {
                for (com.voidreclaimer.ship.ThrusterLike thruster : com.voidreclaimer.ship.Ships.thrustersOf(space, ship)) {
                    if (thruster.pushDirection() == net.minecraft.core.Direction.NORTH && thruster instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity electric) {
                        engineLeft[0] = electric.storedEnergy();
                    }
                }
            });
        }, log -> {
            double speed = linearSpeed(log);
            if (Double.isNaN(speed) || Double.isNaN(engineLeft[0])) {
                helper.fail("lost the ship: " + log);
            } else if (speed > 1.4) {
                helper.fail("the ship is doing " + speed + " with the key held, against a cap of 1; " + log);
            } else if (engineLeft[0] < 4000.0) {
                helper.fail("the engine has " + engineLeft[0] + " FE left of 8000: it burned against the brake at the cap; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The cap holds for a ship that cannot brake across its heading (the owner's answer of 2026-11-10: at the cap the keys only turn
     * the drift). The ship drifts east at the cap with its side jets dry and only its bow and stern engines fed, and the pilot holds
     * forward. Turning that drift north needs a push west, and those jets are dry, so the stern engine could only add speed:
     * {@code ThrustAllocator.capShare} leaves it shut, and the ship stays at its cap. Before, it settled at 1.56 against this cap of 1.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm_cap")
    public static void aShipThatCannotBrakeSidewaysKeepsItsCap(GameTestHelper helper) {
        lowCap();
        double cap = 1.0;
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        // A slow cap and a start at the west edge of its chunk: eight seconds of drift east stay inside the chunks held.
        holdShip(helper, new BlockPos(90_593, 200, 3_000), false, 0, (player, ship) -> {
            for (com.voidreclaimer.ship.ThrusterLike thruster : com.voidreclaimer.ship.Ships.thrustersOf(space, ship)) {
                if (thruster.pushDirection().getAxis() == net.minecraft.core.Direction.Axis.Z && thruster instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity electric) {
                    electric.energy().receiveEnergy(8000, false);
                }
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(cap, 0, 0), new org.joml.Vector3d());
            player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false));
        }, log -> {
            double speed = linearSpeed(log);
            com.voidreclaimer.VoidReclaimer.LOGGER.info("Helm cap, side jets dry: {} b/s after {} ticks of forward across a drift at the cap of {}", speed, HOLD_TICKS, cap);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > 1.1) {
                helper.fail("the ship is doing " + speed + " against a cap of " + cap + " with its side jets dry; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * {@code debug helm}'s cap line (n1201d-debug-helm-cap, n1201d-debug-helm-turn-held): {@link #holdShip}'s ship drifts east at the cap with
     * yaw held and the dampener off. A yaw opens a side jet pushing east at one end, along the drift; with the jets pushing west fed, those
     * could brake, so the cap holds the turn and the line says "turn held". With them dry nothing pushes against the drift, the turn is let
     * through, and the line says so. The line is read each tick for the first few: once the ship has turned a few degrees an engine points
     * against the drift and becomes a brake.
     */
    private static void capLineWhileYawing(GameTestHelper helper, BlockPos pos, boolean westJetsFed, String expected) {
        lowCap();
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<String> seen = new ArrayList<>();
        holdShip(helper, pos, false, 0, 12, (player, ship) -> {
            com.voidreclaimer.ship.HelmBlockEntity helm = null;
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                    helm = found;
                }
            }
            for (com.voidreclaimer.ship.ThrusterLike thruster : com.voidreclaimer.ship.Ships.thrustersOf(space, ship)) {
                if ((westJetsFed || thruster.pushDirection() != net.minecraft.core.Direction.WEST) && thruster instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity electric) {
                    electric.energy().receiveEnergy(8000, false);
                }
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(1.0, 0, 0), new org.joml.Vector3d());
            player.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.of(false, false, false, false, false, false, false, false, false, false, false, true));
            if (helm == null) {
                seen.add("no Helm aboard");
            } else {
                readCapLine(helper, helm, seen, 10);
            }
        }, log -> {
            // Read while the ship flies, the line's sample is this tick's or the last one's, never stale.
            if (seen.stream().anyMatch(line -> line.contains(expected) && !line.contains("stale"))) {
                helper.succeed();
            } else {
                helper.fail("debug helm never said \"" + expected + "\" from a fresh sample: " + seen + "; " + log);
            }
        });
    }

    /** Reads the Helm's cap line, as {@code debug helm} prints it, once a tick for {@code ticks} ticks: a new task each tick. */
    private static void readCapLine(GameTestHelper helper, com.voidreclaimer.ship.HelmBlockEntity helm, List<String> seen, int ticks) {
        if (ticks > 0) {
            helper.runAfterDelay(1, () -> {
                helm.trace().lines(helm.getLevel().getGameTime()).stream().filter(line -> line.startsWith("Cap")).forEach(seen::add);
                readCapLine(helper, helm, seen, ticks - 1);
            });
        }
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm_cap")
    public static void debugHelmSaysTheCapHoldsTheTurn(GameTestHelper helper) {
        capLineWhileYawing(helper, new BlockPos(91_300, 200, 3_000), true, "turn held");
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm_cap")
    public static void debugHelmSaysTheTurnIsLetThroughWithNoBrake(GameTestHelper helper) {
        capLineWhileYawing(helper, new BlockPos(91_700, 200, 3_000), false, "turn let through: no brake");
    }

    /** A ship over the Helm's cap comes back down to it with the dampener off. Its own batch: the cap is a config value for every ship in the run. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm_cap")
    public static void aHelmHoldsItsShipToTheSpeedCap(GameTestHelper helper) {
        lowCap();
        holdShip(helper, new BlockPos(90_400, 200, 3_000), false, log -> {
            double speed = linearSpeed(log);
            if (Double.isNaN(speed)) {
                helper.fail("lost the ship: " + log);
            } else if (speed > 1.4) {
                helper.fail("the ship is doing " + speed + " against a cap of 1; " + log);
            } else {
                helper.succeed();
            }
        });
    }

    /** A plain stone ship with a glass nose, flown north at {@code speed} into a wall of glass with obsidian behind it, then {@code check}. */
    private static void crashShip(GameTestHelper helper, BlockPos pos, double speed, Runnable check) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 1; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 2) + " minecraft:glass");
            command(server, space, pos, "fill " + (x - 3) + " " + (y - 3) + " " + (z - 12) + " " + (x + 3) + " " + (y + 3) + " " + (z - 12) + " minecraft:glass");
            command(server, space, pos, "fill " + (x - 3) + " " + (y - 3) + " " + (z - 13) + " " + (x + 3) + " " + (y + 3) + " " + (z - 13) + " minecraft:obsidian");
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(10, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -speed), new org.joml.Vector3d());
                    // The ship goes when the check ends, failed or not: left loaded, it stayed listed after the batch (VR_LEFT_SHIPS).
                    helper.runAfterDelay(80, () -> {
                        try {
                            check.run();
                        } finally {
                            removeShip(server, space, pos);
                        }
                    });
                });
            });
        });
    }

    private static int count(ServerLevel space, BlockPos from, BlockPos to, net.minecraft.world.level.block.Block block) {
        int found = 0;
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            found += space.getBlockState(at).is(block) ? 1 : 0;
        }
        return found;
    }

    /** At speed the wall's glass goes where the ship hit it, and the obsidian behind it stays. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_crash")
    public static void aShipCrashBreaksTheWeakBlocksItHits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(158_000, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos from = pos.offset(-3, -3, -12), to = pos.offset(3, 3, -12);
        crashShip(helper, pos, 18.0, () -> {
            int glass = count(space, from, to, net.minecraft.world.level.block.Blocks.GLASS);
            int obsidian = count(space, from.north(), to.north(), net.minecraft.world.level.block.Blocks.OBSIDIAN);
            helper.assertTrue(glass < 49, "no glass broke");
            helper.assertTrue(obsidian == 49, 49 - obsidian + " obsidian broke");
            helper.succeed();
        });
    }

    /** The same against a ship: the glass on the far hull goes, as it would in the world, and the obsidian behind it stays. Glass and obsidian float, so it's a ship in open space. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_crash")
    public static void aShipCrashBreaksTheShipItHits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(159_600, 200, 3_000);
        BlockPos other = pos.offset(1, 0, -13);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 1; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z - 2) + " minecraft:glass");
            command(server, space, pos, "fill " + (x - 3) + " " + (y - 3) + " " + (z - 12) + " " + (x + 3) + " " + (y + 3) + " " + (z - 12) + " minecraft:glass");
            command(server, space, pos, "fill " + (x - 3) + " " + (y - 3) + " " + (z - 13) + " " + (x + 3) + " " + (y + 3) + " " + (z - 13) + " minecraft:obsidian");
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                command(server, space, pos, "sable assemble connected " + other.getX() + " " + other.getY() + " " + other.getZ());
                helper.runAfterDelay(10, () -> {
                    nameShip(server, space, pos);
                    nameShip(server, space, other);
                    var ship = shipNamed(space, pos);
                    var target = shipNamed(space, other);
                    helper.assertTrue(ship != null && target != null && ship != target, "two ships were not made: " + ship + ", " + target);
                    int blocks = com.voidreclaimer.station.StationAssembly.blocksOf(space, target).size();
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -18.0), new org.joml.Vector3d());
                    helper.runAfterDelay(80, () -> {
                        int left = com.voidreclaimer.station.StationAssembly.blocksOf(space, target).size();
                        int obsidian = 0;
                        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(space, target)) {
                            obsidian += space.getBlockState(block).is(net.minecraft.world.level.block.Blocks.OBSIDIAN) ? 1 : 0;
                        }
                        removeShip(server, space, pos);
                        removeShip(server, space, other);
                        helper.assertTrue(left < blocks, "nothing on the other ship broke, of " + blocks);
                        helper.assertTrue(obsidian == 49, 49 - obsidian + " obsidian broke");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A heavy ship hardly notices a light one, so it's the light one's sudden speed that has to count as the crash. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_crash")
    public static void aLightShipRammedByAHeavyOneBreaks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(160_400, 200, 3_000);
        BlockPos other = pos.offset(1, 0, -14);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -8; chunks <= 1; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 3) + " " + (y - 3) + " " + (z - 3) + " " + (x + 3) + " " + (y + 3) + " " + (z + 3) + " minecraft:stone");
            command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 14) + " " + (x + 1) + " " + (y + 1) + " " + (z - 14) + " minecraft:glass");
            command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + (z - 15) + " minecraft:obsidian");
            helper.runAfterDelay(10, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                command(server, space, pos, "sable assemble connected " + other.getX() + " " + other.getY() + " " + other.getZ());
                helper.runAfterDelay(10, () -> {
                    nameShip(server, space, pos);
                    nameShip(server, space, other);
                    var ship = shipNamed(space, pos);
                    var target = shipNamed(space, other);
                    helper.assertTrue(ship != null && target != null && ship != target, "two ships were not made: " + ship + ", " + target);
                    int blocks = com.voidreclaimer.station.StationAssembly.blocksOf(space, target).size();
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -18.0), new org.joml.Vector3d());
                    // Soon after the hit, with the chunks ahead held: a ship flown out of what's loaded would read as having lost its blocks.
                    helper.runAfterDelay(25, () -> {
                        int left = com.voidreclaimer.station.StationAssembly.blocksOf(space, target).size();
                        removeShip(server, space, pos);
                        removeShip(server, space, other);
                        helper.assertTrue(left < blocks, "nothing on the light ship broke, of " + blocks);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** However hard it hits, a ship stops at a wall: its blocks and the wall's stay solid to each other. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_crash")
    public static void aCrashingShipStopsAtTheObsidianBehindTheGlass(GameTestHelper helper) {
        BlockPos pos = new BlockPos(158_800, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        crashShip(helper, pos, 18.0, () -> {
            var ship = shipNamed(space, pos);
            double reached = ship.logicalPose().position().z();
            helper.assertTrue(reached > pos.getZ() - 13.0, "the ship went through the wall, to " + reached + " from " + pos.getZ());
            helper.succeed();
        });
    }

    /** Under the safe speed a ship bumps and everything stays. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_crash")
    public static void aGentleShipBumpBreaksNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(158_400, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        crashShip(helper, pos, 4.0, () -> {
            int glass = count(space, pos.offset(-3, -3, -12), pos.offset(3, 3, -12), net.minecraft.world.level.block.Blocks.GLASS);
            helper.assertTrue(glass == 49, 49 - glass + " glass broke at 4 blocks a second");
            helper.succeed();
        });
    }

    /**
     * Enough holes at the bottom of a pit, and a slab of the floor comes away as a ship, and really leaves: a piece can jam in the rock it came from.
     * Its own X, and the piece removed at the end: at 92,000 it shared {@link #removingTheShipUnseatsThePilotInTheWorld}'s ship name, and that
     * test's removal sometimes took this piece instead of its own ship.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "fracture")
    public static void tooMuchDrillingBreaksOffAPieceThatDrifts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(91_500, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz, true);
            }
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 8) + " " + (pos.getY() - 8) + " " + (pos.getZ() - 8) + " " + (pos.getX() + 8) + " " + (pos.getY() + 8) + " "
                    + (pos.getZ() + 8) + " void_reclaimer:asteroid_metallic");
            command(server, space, pos, "fill " + (pos.getX() - 5) + " " + (pos.getY() + 3) + " " + (pos.getZ() - 5) + " " + (pos.getX() + 5) + " " + (pos.getY() + 8) + " "
                    + (pos.getZ() + 5) + " minecraft:air");
            var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
            int before = ships.getAllSubLevels().size();
            java.util.Set<Object> was = new java.util.HashSet<>(ships.getAllSubLevels());
            BlockPos hole = pos.above(3);
            for (int drilled = 0; drilled < com.voidreclaimer.Config.ASTEROID_FRACTURE_HOLES.get(); drilled++) {
                com.voidreclaimer.asteroid.Fracture.drilled(space, hole);
            }
            List<dev.ryanhcode.sable.sublevel.ServerSubLevel> pieces = madeSince(space, was);
            int after = ships.getAllSubLevels().size();
            helper.assertTrue(after == before + 1, "ships went from " + before + " to " + after);
            nameShip(server, space, pos);
            var piece = shipNamed(space, pos);
            double start = piece.logicalPose().position().y();
            helper.runAfterDelay(240, () -> {
                double moved = piece.logicalPose().position().y() - start;
                removeShip(server, space, pos);
                // Any other piece the drilling broke off, which no name finds.
                removeAll(space, pieces);
                helper.assertTrue(moved > 6.0, "the piece is wedged: it moved " + moved + " blocks");
                helper.succeed();
            });
        });
    }

    /** A listener can keep a rock whole, and the holes stand for the next try. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fracture_kept")
    public static void anAddonCanKeepARockWhole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 3) + " " + (pos.getY() - 3) + " " + (pos.getZ() - 3) + " " + (pos.getX() + 3) + " " + pos.getY() + " "
                    + (pos.getZ() + 3) + " void_reclaimer:asteroid_metallic");
            var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
            int before = ships.getAllSubLevels().size();
            TestEventListeners.noFractures = true;
            try {
                for (int drilled = 0; drilled < com.voidreclaimer.Config.ASTEROID_FRACTURE_HOLES.get(); drilled++) {
                    com.voidreclaimer.asteroid.Fracture.drilled(space, pos.above());
                }
            } finally {
                TestEventListeners.noFractures = false;
            }
            helper.assertTrue(ships.getAllSubLevels().size() == before, "the rock split all the same");
            java.util.Set<Object> was = new java.util.HashSet<>(ships.getAllSubLevels());
            com.voidreclaimer.asteroid.Fracture.drilled(space, pos.above());
            boolean split = ships.getAllSubLevels().size() == before + 1;
            // The piece that broke off is a ship no name finds: removed here, so it is not left behind for the next run.
            List<dev.ryanhcode.sable.sublevel.ServerSubLevel> pieces = madeSince(space, was);
            int removed = removeAll(space, pieces);
            helper.assertTrue(split, "the next hole did not try again");
            helper.assertTrue(removed == 1 && pieces.stream().allMatch(dev.ryanhcode.sable.sublevel.ServerSubLevel::isRemoved),
                    "the broken-off piece was left behind: " + pieces.size() + " made, " + removed + " removed");
            helper.succeed();
        });
    }

    /** The debug speed goes along the world's axes whichever way the ship points, and doesn't turn it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDebugShipSpeedGoesAlongTheWorldsAxes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(190_400, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            helper.runAfterDelay(5, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                    body.teleport(ship.logicalPose().position(), new org.joml.Quaterniond().rotateY(Math.PI / 3.0).rotateX(0.5));
                    com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(1.0, 0.0, 3.0));
                    helper.runAfterDelay(3, () -> {
                        var speed = body.getLinearVelocity(new org.joml.Vector3d());
                        helper.assertTrue(speed.distance(1.0, 0.0, 3.0) < 0.01, "it went at " + speed);
                        helper.assertTrue(body.getAngularVelocity(new org.joml.Vector3d()).length() < 0.01, "it turned: " + body.getAngularVelocity(new org.joml.Vector3d()));
                        removeShip(server, space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A ship can reach chunks that aren't ticking yet, at a Helm's top speed in new space, and a seat in one doesn't tick. Its pilot and the
     * pilot's tickets have to go with it all the same: left behind, they never load the chunks that would let the seat tick again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "seat_far")
    public static void aPilotGoesWithTheirShipIntoAChunkThatIsNotTicking(GameTestHelper helper) {
        BlockPos pos = new BlockPos(192_400, 200, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + (x - 1) + " " + y + " " + (z - 2) + " " + (x + 1) + " " + y + " " + (z + 2) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=north]");
            helper.runAfterDelay(5, () -> {
                command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    var ship = shipNamed(space, pos);
                    ServerPlayer player = pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
                    var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
                    // What a chunk that isn't ticking leaves: a pilot and their tickets behind a seat that has gone on. Whether a chunk is
                    // ticking on a given tick isn't something a test can hold steady, so this is the state itself, and only follow() can mend it.
                    player.setPos(seat.getX(), seat.getY(), seat.getZ() + 40.0);
                    space.getChunkSource().move(player);
                    net.minecraft.core.SectionPos behind = player.getLastSectionPos();
                    seat.setPos(seat.getX() + 0.5, seat.getY(), seat.getZ());
                    seat.follow();
                    helper.assertTrue(player.position().distanceTo(seat.position()) < 3.0, "the pilot is at " + player.position() + ", the seat at " + seat.position());
                    helper.assertTrue(!player.getLastSectionPos().equals(behind), "the pilot's tickets stayed at " + behind);
                    helper.assertTrue(player.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(player)), "the pilot's tickets are at " + player.getLastSectionPos() + ", the pilot in " + net.minecraft.core.SectionPos.of(player));
                    TestPlayers.remove(player);
                    removeShip(server, space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /** A fuelled, turning, open thruster pushes its ship away from the nozzle, through vacuum. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChemicalThrusterPushesItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(80_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        // It leaves its own chunk within a second; a ship in unloaded chunks cannot be read.
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced((pos.getX() >> 4) - chunks, pos.getZ() >> 4, true);
        }
        thrusterShip(helper, pos, true, true, log -> watch(helper, server, space, pos, log, (first, second) -> {
            // Watched early and from rest: the ship is never perfectly balanced, so it soon starts to turn with its thrust.
            double west = first.x - second.x;
            if (west < PUSHED) {
                helper.fail("the ship moved " + String.format("%.2f", west) + " blocks west, from " + first + " to " + second + "; setup: " + log);
            } else {
                helper.succeed();
            }
        }));
    }

    /** What a Chemical Thruster aboard the named test ship has right now: an exact zero push means one of these is missing. */
    private static String thrusterState(MinecraftServer server, ServerLevel space, BlockPos pos) {
        StringBuilder state = new StringBuilder("thrusters:");
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel server2 && !server2.isRemoved()
                    && pos.getCenter().distanceTo(new net.minecraft.world.phys.Vec3(server2.logicalPose().position().x(),
                    server2.logicalPose().position().y(), server2.logicalPose().position().z())) < 64.0) {
                for (var thruster : com.voidreclaimer.ship.Ships.thrustersOf(space, server2)) {
                    if (thruster instanceof com.voidreclaimer.ship.ChemicalThrusterBlockEntity chemical) {
                        state.append(" speed ").append(chemical.getSpeed()).append(" network ").append(chemical.hasNetwork())
                                .append(" source ").append(chemical.hasSource()).append(" throttle ").append(chemical.throttle())
                                .append(" fuel ").append(chemical.tank().getFluidAmount()).append(" force ").append(chemical.force());
                    } else if (thruster instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity electric) {
                        state.append(" throttle ").append(electric.throttle()).append(" energy ").append(electric.storedEnergy())
                                .append(" force ").append(electric.force());
                    }
                }
            }
        }
        return state.toString();
    }

    /**
     * The Create Propulsion spike: its thrusters scale their push by Sable's air pressure (full at none, a fifth at sea
     * level), and deep space has none, so a powered Creative Thruster pushes a ship through vacuum with no bridge of ours.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCreatePropulsionThrusterPushesItsShipInVacuum(GameTestHelper helper) {
        BlockPos pos = new BlockPos(93_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced((pos.getX() >> 4) - chunks, pos.getZ() >> 4, true);
            space.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            List<String> log = new ArrayList<>();
            cross(server, space, pos, true, log);
            log.addAll(command(server, space, pos, "setblock " + x + " " + y + " " + z + " createpropulsion:creative_thruster[facing=east]"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                watch(helper, server, space, pos, log, (first, second) -> {
                    double along = Math.abs(first.x - second.x);
                    if (along < PUSHED) {
                        helper.fail("Propulsion's thruster moved the ship " + String.format("%.2f", along) + " blocks along its axis, from "
                                + first + " to " + second + "; setup: " + log);
                    } else {
                        helper.succeed();
                    }
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aThrusterWithoutFuelDoesNotPush(GameTestHelper helper) {
        stays(helper, new BlockPos(81_000, 200, 3_000), false, true);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aThrusterWithoutRedstoneDoesNotPush(GameTestHelper helper) {
        stays(helper, new BlockPos(82_000, 200, 3_000), true, false);
    }

    private static void stays(GameTestHelper helper, BlockPos pos, boolean fuelled, boolean powered) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        thrusterShip(helper, pos, fuelled, powered, log -> coasts(helper, server, space, pos, log));
    }

    /** Deep space has asteroids now, and a fresh world may put one where a test wants its sub-level. */
    public static void clearArea(MinecraftServer server, ServerLevel space, BlockPos pos) {
        space.getChunk(pos);
        command(server, space, pos, "fill " + (pos.getX() - 10) + " " + (pos.getY() - 10) + " " + (pos.getZ() - 10) + " "
                + (pos.getX() + 10) + " " + (pos.getY() + 10) + " " + (pos.getZ() + 10) + " minecraft:air");
    }

    /** Sable answers a bad selector with a message, not an exception, and a remove that does nothing poisons later runs. */
    private static void remove(MinecraftServer server, ServerLevel space, BlockPos pos, String selector) {
        List<String> out = command(server, space, pos, "sable remove " + selector);
        if (out.stream().anyMatch(line -> line.contains("Invalid"))) {
            throw new IllegalStateException("sable remove " + selector + ": " + out);
        }
    }

    /**
     * Tests run side by side, so each names its ship and reads and removes it by that name: selectors by position reach
     * other tests' ships. The name comes from the test's own coordinates.
     */
    public static String shipSelector(BlockPos pos) {
        return "@e[name=vr_test_" + pos.getX() + ",limit=1]";
    }

    /**
     * Fails at once unless Sable tracks {@code entity} on no ship. Our crew counts ({@code ShipPortalTravel.crewOf}, {@code BlackHoleShips.crewOf})
     * take whoever Sable tracks as aboard and add by hand the bodies it does not track, held ones; a test of that second half proves nothing
     * when Sable tracks its body anyway, and only a fault run would show it (idea n1130t-sable-tracks-helper, 2026-12-09).
     */
    public static void assertUntracked(GameTestHelper helper, net.minecraft.world.entity.Entity entity, String what) {
        Object tracked = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
        helper.assertTrue(tracked == null, what + " is tracked by Sable on " + tracked
                + ", so this test of a body Sable does not track proves nothing");
    }

    /** How far from its test position a freshly assembled ship may sit and still be that test's ship. */
    private static final double OWN_SHIP_RANGE = 32.0;

    /**
     * Names the ship assembled at {@code pos} after the test's position, so every later command finds it by name. The
     * ship is found through Sable's API, not a selector: on a slow machine {@code sable name set @n} once named another
     * test's ship, three thousand blocks away, and that test's pilot sat down on it.
     */
    public static void nameShip(MinecraftServer server, ServerLevel space, BlockPos pos) {
        dev.ryanhcode.sable.sublevel.ServerSubLevel nearest = null;
        double best = OWN_SHIP_RANGE * OWN_SHIP_RANGE;
        Vec3 centre = Vec3.atCenterOf(pos);
        for (dev.ryanhcode.sable.sublevel.ServerSubLevel ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            var at = ship.logicalPose().position();
            double distance = centre.distanceToSqr(at.x(), at.y(), at.z());
            if (distance < best) {
                best = distance;
                nearest = ship;
            }
        }
        if (nearest == null) {
            throw new IllegalStateException("no ship within " + OWN_SHIP_RANGE + " blocks of " + pos + " to name");
        }
        // The name goes by X alone, so a second live ship with it is another test's at the same X, or one a test left behind, and a command by
        // name can reach either: a removal once took the other test's ship and left this one's pilot seated.
        String name = "vr_test_" + pos.getX();
        for (dev.ryanhcode.sable.sublevel.ServerSubLevel ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship != nearest && !ship.isRemoved() && name.equals(ship.getName())) {
                throw new IllegalStateException("another ship is already named " + name + ", at " + ship.logicalPose().position()
                        + ": two tests at X " + pos.getX() + ", or a test left its ship; give each test its own X and remove its ships");
            }
        }
        nearest.setName(name);
    }

    public static Vec3 shipPosition(MinecraftServer server, ServerLevel space, BlockPos pos) {
        return position(command(server, space, pos, "sable info " + shipSelector(pos)));
    }

    public static void removeShip(MinecraftServer server, ServerLevel space, BlockPos pos) {
        remove(server, space, pos, shipSelector(pos));
    }

    /**
     * The ships in {@code space} that are not in {@code before}: taken in the same tick as {@code before}, with no tick between, they are
     * the ones the test's own code just made, such as a fracture's broken-off pieces, which no name finds (the 2026-11-09 idea, "Tests
     * leak unnamed fracture pieces"). Tests run side by side, so a later look would take other tests' ships.
     */
    public static List<dev.ryanhcode.sable.sublevel.ServerSubLevel> madeSince(ServerLevel space, java.util.Set<?> before) {
        List<dev.ryanhcode.sable.sublevel.ServerSubLevel> made = new java.util.ArrayList<>();
        for (var any : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!before.contains(any) && any instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
                made.add(ship);
            }
        }
        return made;
    }

    /** Removes each of {@code ships} still there, and says how many it removed. */
    public static int removeAll(ServerLevel space, List<dev.ryanhcode.sable.sublevel.ServerSubLevel> ships) {
        int removed = 0;
        for (var ship : ships) {
            if (!ship.isRemoved()) {
                dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                removed++;
            }
        }
        return removed;
    }

    /**
     * As a warm run begins ({@link WarmRuns#begin}), before any of its tests has a ship: clears every loaded ship in deep space and over
     * Ruined Earth that the run before left on the warm server. A thruster ship left so keeps firing and flying, far beyond its own test's
     * area, into the other tests' ships. A cold server needs none: {@code tools/gametest.sh} deletes Sable's saved ships before every run
     * on a kept world, CI starts with no world, and a restart test's second half needs the ships its first half saved, so the clear at
     * the server's start of 8cc1c9c97 failed every restart test (the full CI of 2026-12-02). It ran at the first {@link #clearArea} of a
     * run until 2026-12-02, which in the main suite came while other tests' ships stood: ShipShadeLookGameTests called it five ticks in
     * and took the decks of the jump drive and block wear tests in its batch (the full CI on b6c6f2bc2).
     */
    public static void clearEarlierRuns(MinecraftServer server) {
        for (net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key
                : List.of(ModDimensions.DEEP_SPACE, com.voidreclaimer.earth.RuinedEarth.DIMENSION)) {
            ServerLevel level = server.getLevel(key);
            if (level != null) {
                try {
                    remove(server, level, BlockPos.ZERO, "@e");
                } catch (IllegalStateException e) {
                    // At a server's start a throw would end the run before its first test: say it, and let the tests show what is left.
                    com.voidreclaimer.VoidReclaimer.LOGGER.warn("VR_TEST an earlier run's ships were not cleared in {}", key.location(), e);
                }
            }
        }
    }

    private static void finish(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos start, List<String> setup) {
        Vec3 now = shipPosition(server, space, start);
        removeShip(server, space, start);
        if (now == null) {
            helper.fail("lost the ship near " + start + "; setup: " + setup);
            return;
        }
        double drift = now.distanceTo(Vec3.atCenterOf(start));
        if (drift > STILL) {
            helper.fail("sub-level moved " + String.format("%.2f", drift) + " blocks from " + start + " to " + now);
            return;
        }
        helper.succeed();
    }

    private static Vec3 position(List<String> info) {
        for (String line : info) {
            Matcher m = POSITION.matcher(line);
            if (m.find()) {
                return new Vec3(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)), Double.parseDouble(m.group(3)));
            }
        }
        return null;
    }

    public static List<String> command(MinecraftServer server, ServerLevel level, BlockPos pos, String command) {
        return TestCommands.run(server.createCommandSourceStack()
                .withLevel(level)
                .withPosition(Vec3.atCenterOf(pos))
                .withPermission(4), command);
    }
}
