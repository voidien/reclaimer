package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.PerfScenes;
import com.voidreclaimer.debug.ShipCost;
import com.voidreclaimer.debug.TickCost;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.jump.JumpClear;
import com.voidreclaimer.ship.jump.JumpMath;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.SpinFields;
import com.voidreclaimer.space.hold.BigBoxes;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.weather.DebrisRock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Tick costs four known issues named and nobody had measured (2026-12-01, {@code measure-tick-costs}): a jump whose far end shows no clear
 * spot (L117), big bodies parked on decks (L45), loose things among spinning ships (L49) and many Gravity Generators (L60); what
 * each loose thing's tick asks of the black holes and the fields ({@code loose-tick-lookups}); and one the 2026-12-01 perf sweep found:
 * a Helm flying a hull of thousands of block entities ({@link #aPlatedShipFlownByAScriptBench}). Each case
 * makes its cost happen at a realistic worst, times the code in question directly, and logs {@code debug tickcost}'s report and the
 * ship-cost readout over {@link #WINDOW} ticks, all as {@code BENCH <case>:} lines in {@code build/gametest-main.log}: compare the whole
 * tick with {@code quietSpaceBench}'s from the same run. Each case has a batch of its own and takes away what it made. Benchmarks run only
 * when named: {@code tools/gametest.sh main aJumpWithNoClearSpotBench,parkedBigBodiesBench,...}, or {@code bench} for all of them.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TickCostBench {
    /** Ticks each case is watched for: the ship-cost readout's window, so both readouts cover the same ticks. */
    private static final int WINDOW = ShipCost.Window.SIZE;
    private static final String JUMP_BATCH = "bench_10_jump";
    /** Ticks the jump spools for here before its looks for a clear spot start: the default's 200 would only lengthen the case. */
    private static final int SPOOL = 20;
    /** Half the jumping deck's width: a deck 33 blocks square, as big a hull as the field's chunks fit a candidate of. */
    private static final int DECK_HALF = 16;
    /** Blocks the jump goes: within the range at no Dyson tier, as {@code JumpGoGameTests}' jumps. */
    private static final int JUMP = 600;
    /** One rock at the middle of each 16-block cube of the far end, give or take {@link #JITTER}: no box a hull needs can miss them all. */
    private static final int LATTICE = 16;
    private static final int JITTER = 2;
    /** Blocks above and below the target the field reaches: the highest and lowest candidate's box and margin. */
    private static final int FIELD_HEIGHT = 272;

    /** Half the plated ship's width: a deck 33 blocks square. */
    private static final int PLATED_HALF = 16;
    /** Times the plated ship's Helm tick, and each walk, is called in a row for its direct timing. */
    private static final int HELM_CALLS = 1000;

    private TickCostBench() {}

    @AfterBatch(batch = JUMP_BATCH)
    public static void afterJump(ServerLevel level) {
        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
    }

    /**
     * Known issue L117: a jump due with no clear spot at its far end runs {@link JumpClear#find} again at each look (every 10 ticks) until
     * it gives up. A deck 33 blocks square with a Helm and a charged Jump Drive spools for a target 600 blocks off, in the middle of a
     * field of small rocks that fills every chunk the spool loads there (a rock in each 16-block cube, so every spot the search tries
     * touches one), and its looks are watched for the whole wait. Logs the search's own time a look, for this hull and for one 16 blocks
     * tall, then the window's tick costs.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = JUMP_BATCH)
    public static void aJumpWithNoClearSpotBench(GameTestHelper helper) {
        String name = "jump no clear spot";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(352_000, 230, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 3);
        helper.runAfterDelay(10, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, DECK_HALF, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                Vec3 from = JumpGoGameTests.middle(deck);
                Vec3 target = from.add(0, 0, JUMP);
                untilFarEndLoaded(helper, space, target, 0, () -> {
                    List<BlockPos> rocks = rockField(space, target);
                    UUID id = deck.ship().getUniqueId();
                    Runnable tidy = () -> {
                        Jumps.cancel(space.getServer(), id);
                        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
                        Jumps.holdFarEnd(space, target);
                        for (BlockPos rock : rocks) {
                            space.setBlock(rock, Blocks.AIR.defaultBlockState(), 2);
                        }
                        deck.remove(space);
                        held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                    };
                    AABB box = JumpGoGameTests.hull(deck);
                    double margin = Config.JUMP_CLEAR_MARGIN.get();
                    double reach = Config.JUMP_CLEAR_REACH.get();
                    double range = JumpMath.fromConfig().range(SignalMath.fromConfig(), DysonSphereData.of(space.getServer()).tier());
                    // As the spool's look asks it (Jumps.clearSpot): in range and out of a black hole's pull.
                    Predicate<Vec3> allowed = spot -> from.distanceTo(spot) <= range && !inPull(space, spot);
                    Supplier<Vec3> find = () -> JumpClear.find(space, deck.ship(), box, from, target, margin, reach, allowed, List.of());
                    Vec3 found = find.get();
                    if (found != null) {
                        tidy.run();
                        helper.fail("the rock field left the deck a clear spot at " + found + ", so no look would search in vain");
                        return;
                    }
                    AABB tall = box.expandTowards(0.0, 14.0, 0.0);
                    Vec3 tallFound = JumpClear.find(space, deck.ship(), tall, from, target, margin, reach, allowed, List.of());
                    double size = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) + 2.0 * margin;
                    log(name, String.format(Locale.ROOT, "%d rock blocks round the target; hull %.0f x %.0f x %.0f, %d spots to try out to %.0f blocks",
                            rocks.size(), box.getXsize(), box.getYsize(), box.getZsize(), JumpClear.candidates(target, size, reach).size(), reach));
                    double[] look = time(20, find::get);
                    double[] tallLook = time(20, () -> JumpClear.find(space, deck.ship(), tall, from, target, margin, reach, allowed, List.of()));
                    log(name, String.format(Locale.ROOT, "the search a look: %.3f ms mean, %.3f ms worst; for a hull 16 tall %.3f ms mean, %.3f ms worst (found %s)",
                            look[0], look[1], tallLook[0], tallLook[1], tallFound));
                    log(name, String.format(Locale.ROOT, "a look every 10 ticks: %.4f ms a tick mean, %.4f ms a tick for the hull 16 tall",
                            look[0] / 10.0, tallLook[0] / 10.0));
                    Config.JUMP_SPOOL_TICKS.set(SPOOL);
                    // A deck this heavy costs more than one drive holds for 600 blocks: charged past its buffer, as a save could hold it.
                    JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Math.max(Config.JUMP_BUFFER.get(), 4 * Jumps.cost(deck.ship(), JUMP + reach)));
                    JumpRefusal refused = Jumps.start(space, deck.ship(), space.dimension(), target, "Rock field", null);
                    if (refused != null) {
                        tidy.run();
                        helper.fail("the jump did not spool: " + refused);
                        return;
                    }
                    helper.runAfterDelay(SPOOL, () -> window(helper, space, name, () -> {
                        boolean spooling = Jumps.spooling(id) != null;
                        double moved = JumpGoGameTests.middle(deck).distanceTo(from);
                        log(name, String.format(Locale.ROOT, "after the wait: still spooling %s, the deck moved %.2f blocks", spooling, moved));
                        tidy.run();
                        if (moved > 1.0) {
                            helper.fail("the deck jumped, so its looks did not all search in vain: it moved " + moved);
                            return;
                        }
                        helper.succeed();
                    }));
                });
            });
        });
    }

    /**
     * Known issue L45: a parked big body's boxes are built anew at each place that asks for them ({@code Holds.bigBody}). Two of
     * the test pack's leviathans, three freighters and three skiffs ({@link TestBodies}, with the boxes and numbers of the Titan, the
     * Frigate and the Shuttle this bench was first measured with), each on a deck of its own with a Gravity Generator, as {@code HeldBigLetGoGameTests} parks them, are
     * parked by the hold rule. Logs their held ticks' cost ({@code Holds.cost}), how many times their boxes were built a tick and what one
     * build costs, how many of their sweeps were answered at rest ({@code RestSweep}, known issue {@code measure-tick-costs}), the hold
     * rule's own look for each ({@code Holds.decide}), then the window's tick costs.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_10_parked")
    public static void parkedBigBodiesBench(GameTestHelper helper) {
        String name = "parked big bodies";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(353_000, 230, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 6);
        // The perf scene `perf_bodies` stands walkers on the same decks.
        List<PerfScenes.Parking> parkings = PerfScenes.parkings(at, TestBodies.LEVIATHAN, TestBodies.FREIGHTER, TestBodies.SKIFF);
        untilTicking(helper, space, parkings.stream().map(PerfScenes.Parking::middle).toList(), 0, () -> {
            List<HeldDecks.Deck> decks = new ArrayList<>();
            for (PerfScenes.Parking parking : parkings) {
                decks.add(HeldDecks.build(space, parking.middle(), parking.half(), parking.clear(), new Quaterniond(),
                        (level, top) -> HeldDecks.generatorOn(level, top, parking.generator(), parking.field())));
            }
            helper.runAfterDelay(5, () -> {
                List<BodyHost> bodies = new ArrayList<>();
                for (int i = 0; i < parkings.size(); i++) {
                    bodies.add(shell(helper, space, decks.get(i), parkings.get(i).size(), parkings.get(i).x(), parkings.get(i).z()));
                }
                boolean[] done = {false};
                List<GravityGeneratorBlockEntity> generators = decks.stream().map(deck -> HeldDecks.generatorAboard(space, deck)).filter(java.util.Objects::nonNull).toList();
                keepPowered(helper, generators, done);
                Runnable tidy = () -> {
                    done[0] = true;
                    for (BodyHost body : bodies) {
                        Holds.release(body);
                        body.discard();
                    }
                    decks.forEach(deck -> deck.remove(space));
                    held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                };
                // Room to fall the block onto its deck and be parked where it fits.
                helper.runAfterDelay(80, () -> {
                    List<BodyHost> parked = bodies.stream().filter(TickCostBench::parkedBig).toList();
                    long byRule = parked.stream().filter(body -> Holds.of(body).byRule).count();
                    log(name, String.format(Locale.ROOT, "%d of %d bodies parked big, %d by the hold rule; %d generators kept running", parked.size(), bodies.size(), byRule,
                            generators.size()));
                    bodies.forEach(body -> log(name, "  " + sizeOf(body) + ": " + readout(body)));
                    if (parked.size() < bodies.size()) {
                        tidy.run();
                        helper.fail("only " + parked.size() + " of " + bodies.size() + " bodies were parked, so this is not the case its baseline measured");
                        return;
                    }
                    Holds.resetCost();
                    window(helper, space, name, () -> {
                        double[] cost = Holds.cost();
                        long builds = Holds.bigBodyBuilds();
                        long still = bodies.stream().filter(TickCostBench::parkedBig).count();
                        log(name, String.format(Locale.ROOT, "held ticks: %.0f, %.2f us mean, %.2f us at the 99th percentile, %.2f us slowest; %.4f ms a tick for all",
                                cost[3], cost[0], cost[1], cost[2], cost[0] * cost[3] / WINDOW / 1000.0));
                        log(name, String.format(Locale.ROOT, "box builds: %d in %d ticks, %.2f a parked body a tick; %d parked as it began, %d at the end",
                                builds, WINDOW, builds / (double) WINDOW / Math.max(1L, still), parked.size(), still));
                        // At rest a parked body's sweep is answered from its last one (RestSweep), one in RestSweep.RECHECK made anew.
                        long rested = Holds.restAnswers();
                        log(name, String.format(Locale.ROOT, "sweeps answered at rest: %d in %d ticks, %.2f a parked body a tick", rested, WINDOW,
                                rested / (double) WINDOW / Math.max(1L, still)));
                        bodies.stream().filter(body -> !parkedBig(body)).forEach(body -> log(name, "  at the end, " + sizeOf(body) + ": " + readout(body)));
                        double perTickBuilds = 0.0;
                        double decides = 0.0;
                        for (BodyHost body : bodies) {
                            double[] decide = time(100, () -> Holds.decide(body));
                            decides += decide[0];
                            Hold hold = Holds.of(body);
                            if (!parkedBig(body)) {
                                log(name, String.format(Locale.ROOT, "  a %s, not parked: the hold rule's look %.2f us mean, %.2f us worst", sizeOf(body),
                                        decide[0] * 1000.0, decide[1] * 1000.0));
                                continue;
                            }
                            int[] boxes = {0};
                            double[] build = time(2000, () -> boxes[0] = boxes(body, hold).size());
                            perTickBuilds += build[0] * builds / (double) WINDOW / Math.max(1L, still);
                            // Its held tick, the one LivingEntityTravelMixin runs: at rest on its deck it stays where it is.
                            double[] travel = time(20, () -> Holds.travel(body));
                            log(name, String.format(Locale.ROOT, "  a %s, parked: %d boxes, a build %.2f us mean, %.2f us worst; the hold rule's look %.2f us mean, %.2f us worst; its held tick %.1f us mean, %.1f us worst; its rest %d answers in a row",
                                    sizeOf(body), boxes[0], build[0] * 1000.0, build[1] * 1000.0, decide[0] * 1000.0, decide[1] * 1000.0, travel[0] * 1000.0, travel[1] * 1000.0,
                                    Holds.restAnswers(body)));
                        }
                        log(name, String.format(Locale.ROOT, "the builds: about %.4f ms a tick for all of them; the hold rule's looks %.4f ms a tick", perTickBuilds, decides));
                        tidy.run();
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Fills each of {@code generators} every ten ticks until {@code done}: a field as wide as a leviathan's (56) burns about 320 FE a tick, so
     * a full buffer lasts some 60 ticks, and a body is let go when its field goes.
     */
    private static void keepPowered(GameTestHelper helper, List<GravityGeneratorBlockEntity> generators, boolean[] done) {
        if (done[0]) {
            return;
        }
        generators.forEach(generator -> generator.energy().receiveEnergy(generator.energyCapacity(), false));
        helper.runAfterDelay(10, () -> keepPowered(helper, generators, done));
    }

    private static boolean parkedBig(Entity body) {
        Hold hold = Holds.of(body);
        return hold != null && hold.big();
    }

    /** The first two lines {@code debug held} shows for {@code body}: held how, or why the rule does not take it. */
    private static String readout(BodyHost body) {
        List<String> lines = com.voidreclaimer.space.hold.HoldReadout.lines(body);
        return String.join(" / ", lines.subList(0, Math.min(2, lines.size())));
    }

    private static String sizeOf(BodyHost body) {
        return Bodies.view(body).stats().size().location().getPath();
    }

    /**
     * Known issue L49: each loose thing asks Sable for the ships at its place every tick, twice (the hold rule's look for a spinning ship,
     * then the pull), with no cache. Sixteen decks with a mast each, four of them spinning at a radian a second, among 300 loose items,
     * 256 of them inside the decks' bounds. Logs the ask's own time ({@link SpinFields#at}, and the whole pull,
     * {@link GravityFields#pull}) at every item's place, then the window's tick costs ({@code space/ZeroGravity}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_10_spin")
    public static void spinningShipsAmongLooseThingsBench(GameTestHelper helper) {
        String name = "spinning ships among loose things";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(354_000, 230, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 5);
        List<BlockPos> middles = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            middles.add(at.offset((i % 4) * 28 - 42, 0, (i / 4) * 28 - 42));
        }
        untilTicking(helper, space, middles, 0, () -> {
            List<HeldDecks.Deck> decks = new ArrayList<>();
            for (BlockPos middle : middles) {
                decks.add(HeldDecks.build(space, middle, 5, new Quaterniond(), (level, top) -> {
                    for (int y = 0; y < 6; y++) {
                        level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }));
            }
            helper.runAfterDelay(5, () -> {
                List<ItemStack> kinds = List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GLASS));
                List<ItemEntity> items = new ArrayList<>();
                for (HeldDecks.Deck deck : decks) {
                    for (int i = 0; i < 16; i++) {
                        Vec3 where = deck.world(deck.local((i % 4) * 2.5 - 3.75, 2.5, (i / 4) * 2.5 - 3.75));
                        items.add(item(space, where, kinds.get(i % kinds.size())));
                    }
                }
                for (int i = 0; items.size() < 300; i++) {
                    // Between the decks: on the lines halfway from one to the next.
                    Vec3 where = Vec3.atCenterOf(at.offset((i % 11) * 9 - 45, 3 + (i / 11) % 2 * 3, (i / 22) * 28 - 28));
                    items.add(item(space, where, kinds.get(i % kinds.size())));
                }
                for (int i = 0; i < decks.size(); i += 5) {
                    HeldDecks.setMoving(decks.get(i), 1.0, Vec3.ZERO);
                }
                AABB area = new AABB(at).inflate(90);
                Runnable tidy = () -> {
                    items.forEach(Entity::discard);
                    space.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
                    decks.forEach(deck -> deck.remove(space));
                    held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                };
                helper.runAfterDelay(20, () -> {
                    List<Vec3> places = items.stream().map(Entity::position).toList();
                    long inside = places.stream().filter(place -> !SpinFields.at(space, place).isEmpty()).count();
                    double[] spin = time(50, () -> places.forEach(place -> SpinFields.at(space, place)));
                    double[] pull = time(50, () -> places.forEach(place -> GravityFields.pull(space, place)));
                    log(name, String.format(Locale.ROOT, "%d items, %d of them where a spinning ship pulls; %d ships in the level",
                            places.size(), inside, dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().size()));
                    log(name, String.format(Locale.ROOT, "the ask for ships at each item once: %.4f ms mean, %.4f ms worst (%.2f us an ask); the whole pull at each once: %.4f ms mean",
                            spin[0], spin[1], spin[0] * 1000.0 / places.size(), pull[0]));
                    log(name, String.format(Locale.ROOT, "asked twice a tick for each: about %.4f ms a tick", spin[0] * 2.0));
                    window(helper, space, name, () -> {
                        long held2 = items.stream().filter(Holds::isHeld).count();
                        log(name, String.format(Locale.ROOT, "after the window: %d items held in a spinning frame, %d gone", held2, items.stream().filter(Entity::isRemoved).count()));
                        tidy.run();
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Known issue L60: the fields are built anew from every generator loaded once a game tick, on the first ask. 48 running Gravity
     * Generators, 32 in the world and 16 aboard one deck, with 60 loose items in their fields to ask each tick. Logs how long a build of
     * them all takes ({@link GravityFields#fields} after {@link GravityFields#changed}), then the window's tick costs
     * ({@code space/ZeroGravity} holds the build each tick).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_10_fields")
    public static void manyGravityFieldsBench(GameTestHelper helper) {
        String name = "many gravity fields";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(355_000, 230, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 4);
        BlockPos onDeck = at.offset(0, 0, 30);
        BlockPos inWorld = at.offset(0, 0, -24);
        untilTicking(helper, space, List.of(onDeck, inWorld), 0, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, onDeck, 12, new Quaterniond(), (level, top) -> {
                for (int i = 0; i < 16; i++) {
                    HeldDecks.generatorOn(level, top, new BlockPos((i % 4) * 6 - 9, 0, (i / 4) * 6 - 9), 12);
                }
            });
            ShipCostBench.clear(space, inWorld, 34, 8, 18);
            List<BlockPos> generators = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                BlockPos pos = inWorld.offset((i % 8) * 8 - 28, 0, (i / 8) * 8 - 12);
                space.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                if (space.getBlockEntity(pos) instanceof GravityGeneratorBlockEntity generator) {
                    generator.setRadius(12);
                    generator.energy().receiveEnergy(generator.energyCapacity(), false);
                }
                generators.add(pos);
            }
            List<ItemEntity> items = new ArrayList<>();
            for (int i = 0; i < 60; i++) {
                Vec3 where = i < 40 ? Vec3.atCenterOf(inWorld.offset((i % 8) * 8 - 27, 4, (i / 8) * 6 - 12))
                        : deck.world(deck.local(((i - 40) % 5) * 4 - 8, 4.0, ((i - 40) / 5) * 4 - 6));
                items.add(item(space, where, new ItemStack(Items.COBBLESTONE)));
            }
            Runnable tidy = () -> {
                items.forEach(Entity::discard);
                generators.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                deck.remove(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            // The generators light on their first ticks.
            helper.runAfterDelay(10, () -> {
                int fields = GravityFields.fields(space).size();
                log(name, String.format(Locale.ROOT, "%d generators loaded, %d fields running", GravityFields.generators(space), fields));
                if (fields < 40) {
                    tidy.run();
                    helper.fail("only " + fields + " of the 48 fields run");
                    return;
                }
                double[] build = time(200, () -> {
                    GravityFields.changed(space);
                    GravityFields.fields(space);
                });
                List<Vec3> places = items.stream().map(Entity::position).toList();
                double[] pulls = time(50, () -> places.forEach(place -> GravityFields.pull(space, place)));
                log(name, String.format(Locale.ROOT, "a build of every field: %.4f ms mean, %.4f ms worst (%.2f us a field); the pull at each item once: %.4f ms (%.2f us a pull)",
                        build[0], build[1], build[0] * 1000.0 / fields, pulls[0], pulls[0] * 1000.0 / places.size()));
                window(helper, space, name, () -> {
                    log(name, String.format(Locale.ROOT, "after the window: %d fields running", GravityFields.fields(space).size()));
                    tidy.run();
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The 2026-12-01 perf sweep's {@code helm-walks-ship-block-entities-thrice}: each tick it flies, a Helm walked every block entity of its
     * ship to find its thrusters and gyroscopes, three times. A deck {@value #PLATED_HALF} * 2 + 1 blocks square with two layers of Wired
     * Hull Plates over its iron (2,178 block entities), six RCS Thrusters, two Gyroscopes, two Create Propulsion creative thrusters and a
     * Helm, flown by a script that holds it still. Logs the block entities aboard and the window's tick costs ({@code ship/HelmBlockEntity}
     * is every Helm's own tick); then, warm, the Helm's tick called {@value #HELM_CALLS} times in a row on one game tick (one with no
     * look-up of the vessel's name, which comes once a second), and as many of each walk: the three by place the Helm made before
     * ({@link com.voidreclaimer.ship.Ships#thrustersOf}, Propulsion's by place, {@link com.voidreclaimer.ship.Ships#gyroscopesOf}) and the
     * one it makes now ({@link com.voidreclaimer.ship.Ships#partsOf}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_10_helm")
    public static void aPlatedShipFlownByAScriptBench(GameTestHelper helper) {
        String name = "plated ship flown";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(708_000, 230, 13_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 4);
        untilTicking(helper, space, List.of(at), 0, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, PLATED_HALF, new Quaterniond(), (level, top) -> {
                BlockState plate = ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState();
                for (BlockPos pos : BlockPos.betweenClosed(top.offset(-PLATED_HALF, 0, -PLATED_HALF), top.offset(PLATED_HALF, 1, PLATED_HALF))) {
                    level.setBlock(pos, plate, 2);
                }
                BlockPos up = top.above(2);
                level.setBlock(up, ModBlocks.HELM.get().defaultBlockState(), 3);
                Direction[] ways = Direction.values();
                for (int i = 0; i < ways.length; i++) {
                    level.setBlock(up.offset(i * 2 - 8, 0, 6), ModBlocks.RCS_THRUSTER.get().defaultBlockState()
                            .setValue(com.voidreclaimer.ship.IonThrusterBlock.FACING, ways[i]), 3);
                }
                level.setBlock(up.offset(4, 0, -6), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
                level.setBlock(up.offset(-4, 0, -6), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
                net.minecraft.world.level.block.Block propulsion = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("createpropulsion", "creative_thruster"));
                level.setBlock(up.offset(8, 0, 0), propulsion.defaultBlockState(), 3);
                level.setBlock(up.offset(-8, 0, 0), propulsion.defaultBlockState(), 3);
            });
            com.voidreclaimer.ship.HelmBlockEntity helm = null;
            int aboard = 0;
            for (BlockPos pos : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                aboard++;
                if (space.getBlockEntity(pos) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                    helm = found;
                }
            }
            Runnable tidy = () -> {
                deck.remove(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            if (helm == null) {
                tidy.run();
                helper.fail("no Helm aboard the plated deck");
                return;
            }
            log(name, String.format(Locale.ROOT, "%d block entities aboard", aboard));
            com.voidreclaimer.ship.HelmBlockEntity flown = helm;
            CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("back");
            boolean[] done = {false};
            keepFlying(helper, flown, computer, done);
            // The script takes the Helm, and the vessel settles under its holds.
            int count = aboard;
            helper.runAfterDelay(20, () -> window(helper, space, name, () -> timeHelm(helper, space, name, flown, count, () -> {
                done[0] = true;
                tidy.run();
                helper.succeed();
            })));
        });
    }

    /**
     * Calls the Helm's tick {@value #HELM_CALLS} times in a row on one game tick and logs its time, then runs {@code then}. Not on a tick
     * the Helm looks up its vessel's name (once a second, when the game time is a whole second): every call would then pay for it.
     */
    private static void timeHelm(GameTestHelper helper, ServerLevel space, String name, com.voidreclaimer.ship.HelmBlockEntity helm, int aboard, Runnable then) {
        if (space.getGameTime() % 20 == 0) {
            helper.runAfterDelay(1, () -> timeHelm(helper, space, name, helm, aboard, then));
            return;
        }
        double[] tick = time(HELM_CALLS, () -> com.voidreclaimer.ship.HelmBlockEntity.serverTick(space, helm.getBlockPos(), helm.getBlockState(), helm));
        log(name, String.format(Locale.ROOT, "the Helm's tick, %d calls on game tick %d: %.4f ms mean, %.4f ms worst (%.1f ns a block entity aboard)",
                HELM_CALLS, space.getGameTime(), tick[0], tick[1], tick[0] * 1.0E6 / aboard));
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = com.voidreclaimer.ship.Ships.shipAt(space, helm.getBlockPos());
        int[] found = new int[2];
        double[] byPlace = time(HELM_CALLS, () -> {
            found[0] = com.voidreclaimer.ship.Ships.thrustersOf(space, ship).size();
            for (BlockPos pos : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity thruster
                        && thruster.isController()) {
                    found[0]++;
                }
            }
            found[0] += com.voidreclaimer.ship.Ships.gyroscopesOf(space, ship).size();
        });
        double[] once = time(HELM_CALLS, () -> {
            com.voidreclaimer.ship.Ships.Parts parts = com.voidreclaimer.ship.Ships.partsOf(space, ship);
            found[1] = parts.thrusters().size() + parts.propulsion().size() + parts.gyroscopes().size();
        });
        log(name, String.format(Locale.ROOT, "the three walks by place: %.4f ms mean, %.4f ms worst; the one walk: %.4f ms mean, %.4f ms worst (%d and %d parts found)",
                byPlace[0], byPlace[1], once[0], once[1], found[0], found[1]));
        then.run();
    }

    /** Sets the script's input again every 20 ticks, inside its dead man's switch, until {@code done}. */
    private static void keepFlying(GameTestHelper helper, com.voidreclaimer.ship.HelmBlockEntity helm, CCPeripheralGameTests.TestComputer computer, boolean[] done) {
        if (done[0] || helm.isRemoved()) {
            return;
        }
        try {
            new com.voidreclaimer.compat.cc.HelmPeripheral().setInput(helm, computer, 0, 0, 0, 0, 0, 0);
        } catch (dan200.computercraft.api.lua.LuaException e) {
            helper.fail("setInput refused: " + e.getMessage());
            return;
        }
        helper.runAfterDelay(20, () -> keepFlying(helper, helm, computer, done));
    }

    /** Whether {@code at} lies inside the pull of the black hole nearest it, as {@code Jumps.inPull} asks. */
    private static boolean inPull(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }

    /** Holds the jump's far end as its spool does, until every chunk there is loaded; fails after 200 ticks. */
    private static void untilFarEndLoaded(GameTestHelper helper, ServerLevel space, Vec3 target, int waited, Runnable then) {
        Jumps.holdFarEnd(space, target);
        ChunkPos middle = new ChunkPos(BlockPos.containing(target));
        int reach = Config.JUMP_FAR_CHUNKS.get();
        boolean loaded = true;
        for (int dx = -reach; dx <= reach && loaded; dx++) {
            for (int dz = -reach; dz <= reach && loaded; dz++) {
                loaded = space.getChunkSource().getChunkNow(middle.x + dx, middle.z + dz) != null;
            }
        }
        if (loaded) {
            then.run();
        } else if (waited > 200) {
            helper.fail("the jump's far end did not load in 200 ticks");
        } else {
            helper.runAfterDelay(1, () -> untilFarEndLoaded(helper, space, target, waited + 1, then));
        }
    }

    /**
     * A field of small rocks shaped as the field shapes them, one in each {@value #LATTICE}-block cube of the chunks a jump's spool loads
     * round {@code target}, from {@value #FIELD_HEIGHT} blocks under it to as far over: every block placed, to take them away again.
     */
    private static List<BlockPos> rockField(ServerLevel space, Vec3 target) {
        ChunkPos middle = new ChunkPos(BlockPos.containing(target));
        int reach = Config.JUMP_FAR_CHUNKS.get();
        int minX = (middle.x - reach) * 16;
        int minZ = (middle.z - reach) * 16;
        int maxX = (middle.x + reach) * 16 + 15;
        int maxZ = (middle.z + reach) * 16 + 15;
        int minY = Mth.floor(target.y) - FIELD_HEIGHT;
        int maxY = Mth.floor(target.y) + FIELD_HEIGHT;
        RandomSource random = RandomSource.create(BlockPos.containing(target).asLong());
        BlockState stone = AsteroidChunkGenerator.blockFor(DustKinds.SILICATE);
        List<BlockPos> placed = new ArrayList<>();
        for (int x = minX + LATTICE / 2; x <= maxX; x += LATTICE) {
            for (int z = minZ + LATTICE / 2; z <= maxZ; z += LATTICE) {
                for (int y = minY + LATTICE / 2; y <= maxY; y += LATTICE) {
                    Vec3 centre = new Vec3(x + random.nextInt(2 * JITTER + 1) - JITTER + 0.5, y + random.nextInt(2 * JITTER + 1) - JITTER + 0.5,
                            z + random.nextInt(2 * JITTER + 1) - JITTER + 0.5);
                    double r = Mth.lerp(random.nextDouble(), 2.5, 4.0);
                    AsteroidBody body = new AsteroidBody(centre, r, r * Mth.lerp(random.nextDouble(), 0.8, 1.0), r * Mth.lerp(random.nextDouble(), 0.8, 1.0),
                            DustKinds.SILICATE, random.nextLong(), AsteroidBody.Size.SMALL);
                    List<BlockPos> blocks = DriftingRocks.blocksOf(body);
                    if (blocks.isEmpty()) {
                        blocks = List.of(BlockPos.containing(centre));
                    }
                    for (BlockPos pos : blocks) {
                        if (pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ && space.getBlockState(pos).isAir()) {
                            space.setBlock(pos, stone, 2);
                            placed.add(pos.immutable());
                        }
                    }
                }
            }
        }
        return placed;
    }

    /** A shell of a body of {@code size} a block over the deck at {@code x}, {@code z} from its middle, to fall onto it and be parked. */
    private static BodyHost shell(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, ResourceKey<Chassis> size, double x, double z) {
        return BodyHost.spawn(space, deck.world(deck.local(x, 1.0, z)), HostRole.SHELL, TestBodies.of(helper, size), null);
    }

    /** A parked big body's boxes, built as {@code Holds.bigBody} builds them. */
    private static List<BodyBoxes.Box> boxes(BodyHost body, Hold hold) {
        BodyView view = Bodies.view(body);
        BodyData data = view.data();
        return BigBoxes.stand(view.chassis(), socket -> !data.section(socket).isEmpty(), FrameLook.basis(hold.up), hold.feet, hold.yaw, view.stats().scale());
    }

    private static ItemEntity item(ServerLevel space, Vec3 where, ItemStack stack) {
        ItemEntity item = new ItemEntity(space, where.x, where.y, where.z, stack.copy(), 0.0, 0.0, 0.0);
        space.addFreshEntity(item);
        return item;
    }

    /** Runs {@code then} once every one of {@code places} ticks entities; fails after 300 ticks. */
    public static void untilTicking(GameTestHelper helper, ServerLevel space, List<BlockPos> places, int waited, Runnable then) {
        if (places.stream().allMatch(space::isPositionEntityTicking)) {
            then.run();
        } else if (waited > 300) {
            helper.fail("the area did not tick entities in 300 ticks");
        } else {
            helper.runAfterDelay(1, () -> untilTicking(helper, space, places, waited + 1, then));
        }
    }

    /**
     * What each loose thing's tick asks of the black holes and the fields (the 2026-12-01 sweep, {@code loose-tick-lookups}): 300 loose
     * items and 50 still debris rocks, as {@link ShipCostBench#manyLooseThingsBench} sets them. Logs one ask at every one's place of
     * the nearest black hole ({@link BlackHolePull#nearest}), of the fields with natural gravity paused as on this server and running as
     * in a world ({@link GravityFields#at}) and of the dust ({@link DustField#sample}), then the window's tick costs, where the edge
     * ({@code blackhole/BlackHoleLoose}) and the pull inside {@code space/ZeroGravity} have rows of their own.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_10_loose")
    public static void looseThingsLookupsBench(GameTestHelper helper) {
        String name = "loose things' lookups";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(359_000, 230, 41_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 5);
        AABB area = new AABB(at).inflate(40);
        untilTicking(helper, space, List.of(at), 0, () -> {
            ShipCostBench.clear(space, at, 30, 12, 30);
            List<ItemStack> kinds = List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GLASS));
            for (int i = 0; i < 300; i++) {
                // Two blocks apart, so no two merge into one stack.
                item(space, Vec3.atCenterOf(at.offset((i % 20) * 2 - 20, (i / 20 % 3) * 2, (i / 60) * 2 - 5)), kinds.get(i % kinds.size()));
            }
            boolean[] done = {false};
            ShipCostBench.keepRocks(helper, space, at, area, done);
            Runnable tidy = () -> {
                done[0] = true;
                space.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
                space.getEntitiesOfClass(DebrisRock.class, area).forEach(Entity::discard);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            helper.runAfterDelay(20, () -> {
                List<Vec3> places = space.getEntitiesOfClass(Entity.class, area, entity -> entity instanceof ItemEntity || entity instanceof DebrisRock)
                        .stream().map(entity -> entity.getBoundingBox().getCenter()).toList();
                if (places.size() < 340) {
                    tidy.run();
                    helper.fail("only " + places.size() + " loose things to measure");
                    return;
                }
                double[] hole = time(50, () -> places.forEach(place -> BlackHolePull.nearest(space, place.x, place.z)));
                double[] paused = time(50, () -> places.forEach(place -> GravityFields.at(space, place)));
                double[] natural;
                NaturalFields.pause(false);
                try {
                    natural = time(50, () -> places.forEach(place -> GravityFields.at(space, place)));
                } finally {
                    NaturalFields.pause(true);
                }
                double[] dust = time(50, () -> places.forEach(place -> {
                    DustField field = DustField.of(space);
                    if (field != null) {
                        field.sample(place);
                    }
                }));
                int n = places.size();
                log(name, String.format(Locale.ROOT, "%d loose things; one ask at each, mean over 50 (us an ask): the nearest black hole %.3f, "
                        + "the fields %.3f, with natural gravity running %.3f, the dust %.3f", n, hole[0] * 1000.0 / n, paused[0] * 1000.0 / n,
                        natural[0] * 1000.0 / n, dust[0] * 1000.0 / n));
                window(helper, space, name, () -> {
                    tidy.run();
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Times the next {@link #WINDOW} ticks with {@code debug tickcost} and logs its report, then the ship-cost readout over the same ticks,
     * then runs {@code after}.
     */
    public static void window(GameTestHelper helper, ServerLevel space, String name, Runnable after) {
        String refused = TickCost.begin(space.getServer(), WINDOW, lines -> lines.forEach(line -> log(name, line)));
        if (refused != null) {
            log(name, "no tick cost: " + refused);
        }
        helper.runAfterDelay(WINDOW + 2, () -> {
            ShipCost.lines(space.getServer()).forEach(line -> log(name, line));
            after.run();
        });
    }

    /** Warms {@code work} with {@link BenchWarm#warm}, then runs it {@code times} times; its mean and worst time a run, in milliseconds. */
    public static double[] time(int times, Runnable work) {
        BenchWarm.warm(times, work);
        double total = 0.0;
        double worst = 0.0;
        for (int i = 0; i < times; i++) {
            long started = System.nanoTime();
            work.run();
            double ms = (System.nanoTime() - started) / 1.0E6;
            total += ms;
            worst = Math.max(worst, ms);
        }
        return new double[] {total / times, worst};
    }

    public static void log(String name, String line) {
        VoidReclaimer.LOGGER.info("BENCH {}: {}", name, line);
    }
}
