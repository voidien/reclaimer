package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicBeacons;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.WreckLights;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wrecks in the world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelicGameTests {
    private static final ResourceLocation STONE_WRECK = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "stone_wreck");

    private RelicGameTests() {}

    /** A wreck with a core, well away from anything another test uses. */
    private static RelicField.Spot wreckWithACore(RelicField field, List<Relics.Entry> designs) {
        return wreckWithACore(field, designs, -60);
    }

    /** The same in a row of its own: a test that writes near its wreck must not share one with a test that reads a wreck block for block. */
    private static RelicField.Spot wreckWithACore(RelicField field, List<Relics.Entry> designs, int row) {
        for (int rx = 60; rx < 120; rx++) {
            RelicField.Spot spot = field.in(rx, row);
            Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
            if (entry != null && entry.design().palette().containsKey(RelicShape.CORE)) {
                return spot;
            }
        }
        throw new IllegalStateException("no wreck with a core in sixty regions");
    }

    /** A chunk that generates holds its share of its wreck, block for block, with its core's kind set. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFreshChunkHoldsItsWreck(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        helper.assertTrue(field != null, "deep space has no wrecks");
        List<Relics.Entry> designs = Relics.designs(space);
        RelicField.Spot spot = wreckWithACore(field, designs);
        Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
        List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
        // Not inLoadedArea, which clears the middle of what this test looks at.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((spot.at().getX() >> 4) + dx, (spot.at().getZ() >> 4) + dz, true);
            }
        }
        helper.runAfterDelay(5, () -> TestAreas.waitTicking(helper, space, spot.at(), 0, () -> {
            int checked = 0;
            boolean core = false;
            for (Relics.Placed block : blocks) {
                if (Math.abs((block.at().getX() >> 4) - (spot.at().getX() >> 4)) <= 1 && Math.abs((block.at().getZ() >> 4) - (spot.at().getZ() >> 4)) <= 1) {
                    BlockState found = space.getBlockState(block.at());
                    helper.assertTrue(found.equals(block.state()), entry.id() + " has " + block.state() + " at " + block.at() + ", and found " + found);
                    checked++;
                    BlockEntity entity = space.getBlockEntity(block.at());
                    if (entity instanceof RelicCoreBlockEntity held) {
                        helper.assertTrue(entry.design().kind().equals(held.kind()), "the core holds " + held.kind());
                        core = true;
                    }
                    if (entity instanceof RandomizableContainerBlockEntity locker) {
                        var loot = java.util.Optional.ofNullable(locker.getLootTable());
                        helper.assertTrue(entry.design().loot().equals(locker.getLootTable()) || entry.design().prize().equals(loot)
                                        || block.loot() != null && block.loot().equals(locker.getLootTable()),
                                "a locker has " + locker.getLootTable());
                    }
                }
            }
            helper.assertTrue(checked > 0, "nothing of " + entry.id() + " to check at " + spot.at());
            helper.assertTrue(core, "no core near the middle of " + entry.id());
            helper.succeed();
        }));
    }

    /** The first wreck of a design from a template, looking out from spawn. */
    private static RelicField.Spot templateWreck(RelicField field, List<Relics.Entry> designs, String name) {
        for (int range = 2_000; range < 200_000; range += 2_000) {
            for (RelicField.Spot spot : field.near(0, 0, range)) {
                Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
                if (entry != null && entry.id().getPath().equals(name)) {
                    return spot;
                }
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("no " + name + " anywhere");
    }

    /** A chunk that generates holds its share of a wreck from a template, block for block, its rooms and its damage too, with its core's kind and its lockers' loot. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFreshChunkHoldsItsTemplateWreck(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        RelicField.Spot spot = templateWreck(field, designs, "cargo_section");
        Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
        List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
        helper.assertTrue(!blocks.isEmpty(), "the template gave nothing");
        // Not inLoadedArea, which clears the middle of what this test looks at.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((spot.at().getX() >> 4) + dx, (spot.at().getZ() >> 4) + dz, true);
            }
        }
        helper.runAfterDelay(5, () -> TestAreas.waitTicking(helper, space, spot.at(), 0, () -> {
            int checked = 0;
            boolean core = false;
            for (Relics.Placed block : blocks) {
                if (Math.abs((block.at().getX() >> 4) - (spot.at().getX() >> 4)) <= 1 && Math.abs((block.at().getZ() >> 4) - (spot.at().getZ() >> 4)) <= 1) {
                    BlockState found = space.getBlockState(block.at());
                    helper.assertTrue(found.equals(block.state()), entry.id() + " has " + block.state() + " at " + block.at() + ", and found " + found);
                    checked++;
                    if (space.getBlockEntity(block.at()) instanceof RelicCoreBlockEntity held) {
                        helper.assertTrue(entry.design().kind().equals(held.kind()), "the core holds " + held.kind());
                        core = true;
                    }
                    if (space.getBlockEntity(block.at()) instanceof RandomizableContainerBlockEntity locker) {
                        helper.assertTrue(locker.getLootTable() != null, "a locker has no loot");
                    }
                }
            }
            helper.assertTrue(checked > 0, "nothing of " + entry.id() + " to check at " + spot.at());
            helper.assertTrue(core, "no core in " + entry.id());
            helper.succeed();
        }));
    }

    /**
     * The three ship stories (relic-stories-ships) are built-in designs drawn from their templates, and each comes out whole with its
     * story's props, its lockers (one holds the prize) and its data core: the survey ship's smashed instruments and crossed-out charts, the
     * ore freighter's racks of rock, the lots ship's forty seats and eight empty pod cradles.
     */
    @GameTest(template = "empty")
    public static void eachShipStoryCarriesItsProps(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<Relics.Entry> designs = Relics.designs(server.registryAccess());
        record Story(String name, net.minecraft.world.level.block.Block prop, int props, net.minecraft.world.level.block.Block other, int others) {}
        List<Story> stories = List.of(
                new Story("survey_ship", ModBlocks.RELIC_SMASHED_INSTRUMENTS.get(), 3, ModBlocks.RELIC_CROSSED_CHART.get(), 3),
                new Story("ore_freighter", ModBlocks.RELIC_CARGO_RACK.get(), 36, ModBlocks.ASTEROID_METALLIC.get(), 5),
                new Story("lots_ship", ModBlocks.RELIC_POD_CRADLE.get(), 8, ModBlocks.RELIC_SEAT.get(), 41));
        for (Story story : stories) {
            Relics.Entry registered = designs.stream().filter(entry -> entry.id().equals(VoidReclaimer.id(story.name()))).findFirst().orElse(null);
            helper.assertTrue(registered != null, "no design " + story.name());
            helper.assertTrue(registered.design().shape().template().equals(java.util.Optional.of(VoidReclaimer.id("relic/" + story.name()))),
                    story.name() + " is not drawn from its template");
            List<Relics.Placed> blocks = Relics.build(server, new RelicField.Spot(0, 0, new BlockPos(202_600, 300, 8), 5L, 2),
                    fromTemplate(registered.design().shape().template().orElseThrow().toString(), 0f));
            long props = blocks.stream().filter(block -> block.state().is(story.prop())).count();
            long others = blocks.stream().filter(block -> block.state().is(story.other())).count();
            long lockers = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).count();
            long cores = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CORE.get())).count();
            helper.assertTrue(props == story.props(), story.name() + " has " + props + " of " + story.prop() + ", not " + story.props());
            helper.assertTrue(others == story.others(), story.name() + " has " + others + " of " + story.other() + ", not " + story.others());
            helper.assertTrue(lockers >= 2, story.name() + " has " + lockers + " lockers: one for the prize and one more");
            helper.assertTrue(cores == 1, story.name() + " has " + cores + " data cores");
            helper.assertTrue(blocks.stream().anyMatch(block -> block.state().is(ModBlocks.RELIC_PROPS)), story.name() + " has no story prop");
        }
        helper.succeed();
    }

    /** A design a pack could write: {@code template}, undamaged or not, with a loot table and a prize. */
    private static Relics.Entry fromTemplate(String template, float damage) {
        return new Relics.Entry(VoidReclaimer.id("test_template"), new RelicDesign(RelicDesign.DEEP_SPACE, Relics.SHIP, 1, 0.0,
                RelicDesign.ANY_DISTANCE, damage, BuiltinRelics.SMALL_LOOT, java.util.Optional.of(BuiltinRelics.SHIP_SHARDS), java.util.Map.of(),
                RelicDesign.Shape.ofTemplate(net.minecraft.resources.ResourceLocation.parse(template), 5)));
    }

    /** A template from a pack loads, and comes out turned with its wreck, blocks and all: its air writes, its gaps don't, and one thing in it holds the prize, written in two halves. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTemplateIsTurnedAndWritten(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(202_408, 300, 8);
        TestAreas.inLoadedArea(helper, at, 6, () -> {
            Relics.Entry entry = fromTemplate("void_reclaimer_test:relic/test_box", 0f);
            RelicField.Spot spot = new RelicField.Spot(0, 0, at, 7L, 1);
            List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
            helper.assertTrue(blocks.size() == 42, "the box has " + blocks.size() + " cells");
            // In the file (1, 1, 2), a stair facing north, around the middle (2, 1, 2). A quarter turn takes it to (0, 0, -1), and east.
            BlockPos stair = at.offset(0, 0, -1);
            helper.assertTrue(blocks.stream().anyMatch(block -> block.at().equals(stair)
                    && block.state().equals(Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST))), "the stair did not turn");
            // (2, 1, 1) is air, (1, 0, 4) a gap: stone in both shows which one writes.
            BlockPos room = at.offset(1, 0, 0), gap = at.offset(-2, -1, -1);
            space.setBlock(room, Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(gap, Blocks.STONE.defaultBlockState(), 3);
            Relics.write(space, entry, blocks, pos -> pos.getZ() < at.getZ());
            Relics.write(space, entry, blocks, pos -> pos.getZ() >= at.getZ());
            helper.assertTrue(space.getBlockState(room).isAir(), "a template's air did not write");
            helper.assertTrue(space.getBlockState(gap).is(Blocks.STONE), "a template's gap wrote");
            helper.assertTrue(space.getBlockState(stair).is(Blocks.OAK_STAIRS), "the stair is not there");
            List<RandomizableContainerBlockEntity> lockers = blocks.stream().map(block -> space.getBlockEntity(block.at()))
                    .filter(RandomizableContainerBlockEntity.class::isInstance).map(RandomizableContainerBlockEntity.class::cast).toList();
            helper.assertTrue(lockers.size() == 2, "a locker and a chest, and found " + lockers.size());
            long prizes = lockers.stream().filter(locker -> BuiltinRelics.SHIP_SHARDS.equals(locker.getLootTable())).count();
            helper.assertTrue(prizes == 1, prizes + " things hold the prize");
            helper.assertTrue(lockers.stream().allMatch(locker -> locker.getLootTable() != null), "something has no loot");
            helper.assertTrue(blocks.stream().map(block -> space.getBlockEntity(block.at())).anyMatch(entity -> entity instanceof RelicCoreBlockEntity core && Relics.SHIP.equals(core.kind())), "no core with its kind");
            helper.assertTrue(Relics.build(helper.getLevel().getServer(), spot, fromTemplate("void_reclaimer_test:relic/no_such_template", 0f)).isEmpty(), "a template that isn't there gave blocks");
            helper.succeed();
        });
    }

    /**
     * A lit wreck keeps two to five working lights in empty cells against its hull, the same every time, and they are written with it; an
     * unlit one has none (seed 2 is lit and 7 is not, at the default share of one in four).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLitWreckKeepsItsLights(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(202_640, 300, 8);
        TestAreas.inLoadedArea(helper, at, 6, () -> {
            Relics.Entry entry = fromTemplate("void_reclaimer_test:relic/test_box", 0f);
            var server = helper.getLevel().getServer();
            List<Relics.Placed> blocks = Relics.build(server, new RelicField.Spot(0, 0, at, 2L, 1), entry);
            List<Relics.Placed> lights = blocks.stream().filter(block -> isLight(block.state())).toList();
            helper.assertTrue(lights.size() >= 2 && lights.size() <= 5, "a lit wreck has " + lights.size() + " lights");
            helper.assertTrue(blocks.equals(Relics.build(server, new RelicField.Spot(0, 0, at, 2L, 1), entry)), "the lights came out differently");
            for (Relics.Placed light : lights) {
                helper.assertTrue(blocks.stream().filter(block -> block.at().equals(light.at())).count() == 1, "a light shares its cell at " + light.at());
                helper.assertTrue(blocks.stream().anyMatch(block -> !block.state().isAir() && !isLight(block.state()) && block.at().distManhattan(light.at()) == 1),
                        "the light at " + light.at() + " touches no hull");
            }
            helper.assertTrue(Relics.build(server, new RelicField.Spot(0, 0, at, 7L, 1), entry).stream().noneMatch(block -> isLight(block.state())),
                    "an unlit wreck has lights");
            Relics.write(space, entry, blocks, pos -> true);
            for (Relics.Placed light : lights) {
                helper.assertTrue(space.getBlockState(light.at()).equals(light.state()), "the light at " + light.at() + " was not written");
                helper.assertTrue(space.getBlockState(light.at()).getLightEmission(space, light.at()) > 0, "the light at " + light.at() + " gives no light");
            }
            helper.succeed();
        });
    }

    private static boolean isLight(BlockState state) {
        return java.util.stream.IntStream.range(0, WreckLights.KINDS).anyMatch(kind -> state.is(Relics.lightBlock(kind)));
    }

    /** Damage goes over a template as it does a built shape, the same every time for the same wreck, and what holds something survives it. */
    @GameTest(template = "empty")
    public static void damageGoesOverATemplate(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        BlockPos at = new BlockPos(202_500, 300, 8);
        Relics.Entry whole = fromTemplate("void_reclaimer:relic/cargo_section", 0f);
        Relics.Entry damaged = fromTemplate("void_reclaimer:relic/cargo_section", 0.8f);
        long solid = Relics.build(server, new RelicField.Spot(0, 0, at, 3L, 2), whole).stream().filter(block -> !block.state().isAir()).count();
        boolean some = false;
        for (long seed = 0; seed < 20; seed++) {
            RelicField.Spot spot = new RelicField.Spot(0, 0, at, seed, 2);
            List<Relics.Placed> blocks = Relics.build(server, spot, damaged);
            helper.assertTrue(blocks.equals(Relics.build(server, spot, damaged)), "the same wreck came out differently");
            some |= blocks.stream().filter(block -> !block.state().isAir()).count() < solid;
            long kept = blocks.stream().filter(block -> block.state().hasBlockEntity()).count();
            helper.assertTrue(kept == Relics.build(server, spot, whole).stream().filter(block -> block.state().hasBlockEntity()).count(), "damage took a locker or a core");
        }
        helper.assertTrue(some, "no damage at all");
        helper.succeed();
    }

    /** Near spawn lie small wrecks, with no core, and the great ones only far out. */
    @GameTest(template = "empty")
    public static void distanceDecidesWhatLiesThere(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space).stream().filter(entry -> entry.id().getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
        boolean great = false;
        for (int rx = -30; rx < 30; rx++) {
            for (int rz = 8; rz < 38; rz++) {
                RelicField.Spot spot = field.in(rx, rz);
                RelicDesign near = Relics.designOf(spot, 800.0, designs).design();
                helper.assertTrue(near.minDistance() == 0.0 && !near.palette().containsKey(RelicShape.CORE), "near spawn lies " + near);
                great |= Relics.designOf(spot, 30_000.0, designs).design().shape().maxLength() >= 100;
            }
        }
        helper.assertTrue(great, "no great wreck in nine hundred far spots");
        helper.succeed();
    }

    /**
     * The extension point {@code void_reclaimer:relic_signal} (relic-signal-kinds): the test pack's signal kind loads beside the three that
     * ship, the pack's design sends it, and each built-in wreck sends the signal of n1207d-signal-kinds.
     */
    @GameTest(template = "empty")
    public static void aPacksSignalKindLoadsAndItsDesignSendsIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var signals = space.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.RELIC_SIGNAL);
        ResourceLocation hum = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "hum");
        com.voidreclaimer.api.relic.RelicSignal humming = signals.get(hum);
        helper.assertTrue(humming != null && humming.color() == 0x33CC99 && humming.nameOf(hum).getString().equals("Test Hum"), "the pack's signal kind: " + humming);
        for (ResourceLocation builtin : com.voidreclaimer.api.relic.RelicSignal.BUILTIN.keySet()) {
            helper.assertTrue(signals.containsKey(builtin), "no " + builtin + " signal");
        }
        java.util.Map<ResourceLocation, ResourceLocation> sent = new java.util.HashMap<>();
        // Every design, Ruined Earth's crashed ships too (the deep space list holds only its own).
        Relics.designs(space.registryAccess()).forEach(entry -> sent.put(entry.id(), entry.design().signal()));
        helper.assertTrue(hum.equals(sent.get(STONE_WRECK)), "the pack's design sends " + sent.get(STONE_WRECK));
        java.util.Map<String, ResourceLocation> wanted = java.util.Map.ofEntries(
                java.util.Map.entry("escape_pod", com.voidreclaimer.api.relic.RelicSignal.DISTRESS),
                java.util.Map.entry("cargo_section", com.voidreclaimer.api.relic.RelicSignal.INDUSTRIAL),
                java.util.Map.entry("probe", com.voidreclaimer.api.relic.RelicSignal.ANOMALY),
                java.util.Map.entry("hulk", com.voidreclaimer.api.relic.RelicSignal.DISTRESS),
                java.util.Map.entry("lattice", com.voidreclaimer.api.relic.RelicSignal.ANOMALY),
                java.util.Map.entry("crashed_skiff", com.voidreclaimer.api.relic.RelicSignal.DISTRESS),
                java.util.Map.entry("ore_freighter", com.voidreclaimer.api.relic.RelicSignal.INDUSTRIAL),
                java.util.Map.entry("survey_ship", com.voidreclaimer.api.relic.RelicSignal.DISTRESS),
                java.util.Map.entry("lots_ship", com.voidreclaimer.api.relic.RelicSignal.DISTRESS),
                java.util.Map.entry("watch_post", com.voidreclaimer.api.relic.RelicSignal.ANOMALY),
                java.util.Map.entry("unfinished_order", com.voidreclaimer.api.relic.RelicSignal.ANOMALY));
        wanted.forEach((name, signal) -> helper.assertTrue(signal.equals(sent.get(com.voidreclaimer.VoidReclaimer.id(name))),
                "the " + name + " sends " + sent.get(com.voidreclaimer.VoidReclaimer.id(name)) + ", not " + signal));
        helper.succeed();
    }

    /** A design from a datapack is built from its own palette, with what the palette doesn't have left out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPacksDesignIsBuilt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Relics.Entry entry = Relics.designs(space).stream().filter(known -> known.id().equals(STONE_WRECK)).findFirst().orElse(null);
        helper.assertTrue(entry != null, "the pack's design did not load");
        BlockPos at = new BlockPos(198_400, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            RelicField.Spot spot = new RelicField.Spot(0, 0, at, 7L, 1);
            List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
            helper.assertTrue(blocks.stream().anyMatch(block -> block.state().is(Blocks.STONE)), "no stone in it");
            helper.assertFalse(blocks.stream().anyMatch(block -> block.state().is(ModBlocks.RELIC_HULL.get()) || block.state().is(ModBlocks.RELIC_SEAT.get())),
                    "a part from outside its palette");
            Relics.write(space, entry, blocks, pos -> true);
            Relics.Placed core = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CORE.get())).findFirst().orElseThrow();
            helper.assertTrue(space.getBlockEntity(core.at()) instanceof RelicCoreBlockEntity held && entry.design().kind().equals(held.kind()), "the core has no kind");
            blocks.forEach(block -> space.setBlock(block.at(), Blocks.AIR.defaultBlockState(), 2));
            helper.succeed();
        });
    }

    /**
     * A wreck in range blinks, one with its core out doesn't, and a coreless one stops when a locker of its own is opened, not when a
     * derelict satellite's locker beside it is (derelict-locker-darkens-near-wreck).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWreckGoesDarkWhenItsGivenUpItsCore(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        RelicField.Spot cored = wreckWithACore(field, designs);
        RelicField.Spot coreless = null;
        for (int rz = 40; coreless == null; rz++) {
            RelicField.Spot spot = field.in(70, rz);
            Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
            coreless = entry != null && !entry.design().palette().containsKey(RelicShape.CORE) ? spot : null;
        }
        RelicField.Spot open = coreless;
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        helper.assertTrue(RelicBeacons.lit(space, cored.at()).contains(cored.at()), "a whole wreck does not blink");
        helper.assertTrue(RelicBeacons.lit(space, open.at()).contains(open.at()), "a small wreck does not blink");
        helper.assertFalse(RelicBeacons.lit(space, cored.at().offset(Config.RELIC_BEACON_RANGE.get() + 1, 0, 0)).contains(cored.at()), "it blinks out of range");
        RelicBeacons.coreTaken(space, cored.at().east(30));
        helper.assertFalse(RelicBeacons.lit(space, cored.at()).contains(cored.at()), "it blinks with its core out");
        Relics.Entry openEntry = Relics.designOf(open, field.distance(open.at()), designs);
        RelicBeacons.lockerOpened(space, open.at().east(20), com.voidreclaimer.relic.BuiltinRelics.DERELICT_SATELLITE_LOOT);
        helper.assertTrue(RelicBeacons.lit(space, open.at()).contains(open.at()), "a derelict satellite's locker beside it put out a small wreck");
        RelicBeacons.lockerOpened(space, open.at(), openEntry.design().loot());
        helper.assertFalse(RelicBeacons.lit(space, open.at()).contains(open.at()), "it blinks with a locker opened");
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        RelicBeacons.lockerOpened(space, cored.at(), Relics.designOf(cored, field.distance(cored.at()), designs).design().loot());
        helper.assertTrue(RelicBeacons.lit(space, cored.at()).contains(cored.at()), "a locker put out a wreck that still has its core");
        BlockPos far = cored.at().offset(600, 0, 0);
        RelicBeacons.coreTaken(space, far);
        helper.assertTrue(RelicBeacons.lit(space, cored.at()).contains(cored.at()), "a core far from it put it out");
        helper.succeed();
    }

    /** Taking a core out of the world puts its wreck out, however it goes. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void breakingACorePutsItsWreckOut(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        RelicField.Spot spot = wreckWithACore(field, Relics.designs(space), -70);
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        space.setChunkForced(spot.at().getX() >> 4, spot.at().getZ() >> 4, true);
        helper.runAfterDelay(5, () -> TestAreas.waitTicking(helper, space, spot.at(), 0, () -> {
            BlockPos core = spot.at().above(4);
            space.setBlock(core, ModBlocks.RELIC_CORE.get().defaultBlockState(), 3);
            space.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(RelicBeacons.lit(space, spot.at()).contains(spot.at()), "it still blinks");
            space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
            helper.succeed();
        }));
    }

    /** The first look in a locker puts out a wreck with no core. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void openingALockerPutsOutACorelessWreck(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        RelicField field = Relics.fieldOf(space);
        List<Relics.Entry> designs = Relics.designs(space);
        RelicField.Spot found = null;
        for (int rz = 40; found == null; rz++) {
            RelicField.Spot spot = field.in(74, rz);
            Relics.Entry entry = spot == null ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
            found = entry != null && !entry.design().palette().containsKey(RelicShape.CORE) ? spot : null;
        }
        RelicField.Spot spot = found;
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        space.setChunkForced(spot.at().getX() >> 4, spot.at().getZ() >> 4, true);
        helper.runAfterDelay(5, () -> TestAreas.waitTicking(helper, space, spot.at(), 0, () -> {
            BlockPos at = spot.at().above(5);
            space.setBlock(at, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
            net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(space, space.getRandom(), at, BuiltinRelics.SMALL_LOOT);
            helper.assertTrue(RelicBeacons.lit(space, spot.at()).contains(spot.at()), "dark before anyone looked");
            ((RandomizableContainerBlockEntity) space.getBlockEntity(at)).getItem(0);
            helper.assertFalse(RelicBeacons.lit(space, spot.at()).contains(spot.at()), "it still blinks with its locker opened");
            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
            helper.succeed();
        }));
    }

    /** A ship that never got off lies half in the ground on ruined Earth, and only such ships lie there. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "relic_earth")
    public static void aCrashedShipLiesOnEarth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        RelicField field = Relics.fieldOf(earth);
        helper.assertTrue(field != null, "Earth has no wrecks");
        List<Relics.Entry> designs = Relics.designs(earth);
        helper.assertTrue(!designs.isEmpty() && designs.stream().allMatch(entry -> entry.id().getPath().startsWith("crashed_")), "Earth's designs are " + designs.stream().map(Relics.Entry::id).toList());
        helper.assertTrue(Relics.designs(space(helper)).stream().noneMatch(entry -> entry.id().getPath().startsWith("crashed_")), "a crashed ship in deep space");
        RelicField.Spot spot = field.near(0, 0, 2_000).get(0);
        helper.assertTrue(field.near(0, 0, 4_000).size() <= 4, "more than four on the planet: " + field.near(0, 0, 4_000));
        helper.assertTrue(com.voidreclaimer.earth.RuinedTerrain.onPlanet(spot.at().getX(), spot.at().getZ()), "off the planet at " + spot.at());
        Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
        List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
        SpireGameTests.forceChunks(earth, spot.at(), 1, true);
        helper.runAfterDelay(5, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(earth.isLoaded(spot.at()), "the chunk did not load"))
                .thenExecute(() -> {
                    int checked = 0;
                    for (Relics.Placed block : blocks) {
                        if (Math.abs((block.at().getX() >> 4) - (spot.at().getX() >> 4)) <= 1 && Math.abs((block.at().getZ() >> 4) - (spot.at().getZ() >> 4)) <= 1) {
                            helper.assertTrue(earth.getBlockState(block.at()).equals(block.state()), entry.id() + " has " + block.state() + " at " + block.at() + ", and found " + earth.getBlockState(block.at()));
                            checked++;
                        }
                    }
                    helper.assertTrue(checked > 0, "nothing of " + entry.id() + " to check");
                    SpireGameTests.forceChunks(earth, spot.at(), 1, false);
                })
                .thenSucceed());
    }

    private static ServerLevel space(GameTestHelper helper) {
        return TestPlayers.deepSpace(helper);
    }

    /** The built-in shapes are in their registry, and every built-in design names one. */
    @GameTest(template = "empty")
    public static void everyDesignNamesAShape(GameTestHelper helper) {
        for (Relics.Entry entry : Relics.designs(TestPlayers.deepSpace(helper).registryAccess())) {
            helper.assertTrue(entry.design().shape().built().map(com.voidreclaimer.registry.ModRegistries.RELIC_SHAPES::containsKey)
                    .or(() -> entry.design().shape().template().map(id -> helper.getLevel().getServer().getStructureManager().get(id).isPresent())).orElse(false), entry.id() + " names no shape");
        }
        helper.assertTrue(BuiltinRelics.SHIP_HULL.isBound() && BuiltinRelics.MIND_ARRAY.isBound(), "a built-in shape did not register");
        helper.succeed();
    }

    /**
     * The earlier minds' two stories (relic-stories-minds) are built-in designs drawn from their templates, each whole with its props, its
     * lockers and its data core: the watch post's dish of 31 arrays and its two smashed instruments; the unfinished order's racks of cut
     * rock, its drill stopped in a lane of rock, its two smashed instruments.
     */
    @GameTest(template = "empty")
    public static void eachMindStoryCarriesItsProps(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<Relics.Entry> designs = Relics.designs(server.registryAccess());
        record Story(String name, net.minecraft.world.level.block.Block prop, int props, net.minecraft.world.level.block.Block other, int others) {}
        List<Story> stories = List.of(
                new Story("watch_post", ModBlocks.RELIC_SMASHED_INSTRUMENTS.get(), 2, ModBlocks.RELIC_ARRAY.get(), 34),
                new Story("unfinished_order", ModBlocks.RELIC_CARGO_RACK.get(), 10, ModBlocks.ASTEROID_SILICATE.get(), 188));
        for (Story story : stories) {
            Relics.Entry registered = designs.stream().filter(entry -> entry.id().equals(VoidReclaimer.id(story.name()))).findFirst().orElse(null);
            helper.assertTrue(registered != null, "no design " + story.name());
            // Its core holds its own story's log (relic-story-logs); its signal still says an earlier mind's.
            helper.assertTrue(registered.design().kind().equals(VoidReclaimer.id(story.name())), story.name() + " holds logs of " + registered.design().kind());
            helper.assertTrue(registered.design().signal().equals(com.voidreclaimer.api.relic.RelicSignal.ANOMALY), story.name() + " is not an earlier mind's");
            helper.assertTrue(registered.design().shape().template().equals(java.util.Optional.of(VoidReclaimer.id("relic/" + story.name()))),
                    story.name() + " is not drawn from its template");
            List<Relics.Placed> blocks = Relics.build(server, new RelicField.Spot(0, 0, new BlockPos(202_600, 300, 8), 5L, 2),
                    fromTemplate(registered.design().shape().template().orElseThrow().toString(), 0f));
            long props = blocks.stream().filter(block -> block.state().is(story.prop())).count();
            long others = blocks.stream().filter(block -> block.state().is(story.other())).count();
            long lockers = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).count();
            long cores = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CORE.get())).count();
            helper.assertTrue(props == story.props(), story.name() + " has " + props + " of " + story.prop() + ", not " + story.props());
            helper.assertTrue(others == story.others(), story.name() + " has " + others + " of " + story.other() + ", not " + story.others());
            helper.assertTrue(lockers >= 2, story.name() + " has " + lockers + " lockers: one for the prize and one more");
            helper.assertTrue(cores == 1, story.name() + " has " + cores + " data cores");
        }
        helper.succeed();
    }

    /**
     * The watch post, in {@code #void_reclaimer:faces_black_hole}, turns its dish to the nearest black hole: built 300 blocks east of one
     * with a spot that would leave it facing north, its dish lies west of its middle. The unfinished order, not in the tag, keeps its spot's
     * heading at the same place: its lane of rock stays north.
     */
    @GameTest(template = "empty")
    public static void theWatchPostFacesTheNearestBlackHole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var hole = com.voidreclaimer.blackhole.BlackHoles.nearest(space,
                new net.minecraft.world.phys.Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole near spawn");
        BlockPos at = BlockPos.containing(hole.centre().x + 300, hole.centre().y, hole.centre().z);
        RelicField.Spot spot = new RelicField.Spot(0, 0, at, 11L, 0);
        List<Relics.Entry> designs = Relics.designs(space.registryAccess());
        Relics.Entry watch = designs.stream().filter(entry -> entry.id().equals(VoidReclaimer.id("watch_post"))).findFirst().orElseThrow();
        Relics.Entry order = designs.stream().filter(entry -> entry.id().equals(VoidReclaimer.id("unfinished_order"))).findFirst().orElseThrow();
        List<Relics.Placed> dish = Relics.build(space.getServer(), spot, watch).stream().filter(block -> block.state().is(ModBlocks.RELIC_ARRAY.get())).toList();
        helper.assertTrue(dish.size() > 10, "the watch post kept only " + dish.size() + " arrays");
        double dishX = dish.stream().mapToInt(block -> block.at().getX()).average().orElseThrow() - at.getX();
        double dishZ = dish.stream().mapToInt(block -> block.at().getZ()).average().orElseThrow() - at.getZ();
        helper.assertTrue(dishX < -2 && Math.abs(dishZ) < Math.abs(dishX),
                "the watch post's dish lies " + dishX + ", " + dishZ + " from its middle, not toward the hole to the west");
        List<Relics.Placed> rock = Relics.build(space.getServer(), spot, order).stream().filter(block -> block.state().is(ModBlocks.ASTEROID_SILICATE.get())).toList();
        double rockZ = rock.stream().mapToInt(block -> block.at().getZ()).average().orElseThrow() - at.getZ();
        helper.assertTrue(rockZ < -2, "the unfinished order's rock lies " + rockZ + " from its middle, not north as its spot turns it");
        helper.succeed();
    }
}
