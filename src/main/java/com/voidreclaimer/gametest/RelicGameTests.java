package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicBeacons;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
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
        for (int rx = 60; rx < 120; rx++) {
            RelicField.Spot spot = field.in(rx, -60);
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
        List<Relics.Placed> blocks = Relics.build(spot, entry);
        // Not inLoadedArea, which clears the middle of what this test looks at.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((spot.at().getX() >> 4) + dx, (spot.at().getZ() >> 4) + dz, true);
            }
        }
        helper.runAfterDelay(5, () -> NaniteGameTests.waitTicking(helper, space, spot.at(), 0, () -> {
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
                        helper.assertTrue(entry.design().loot().equals(locker.getLootTable()) || entry.design().prize().equals(java.util.Optional.ofNullable(locker.getLootTable())),
                                "a locker has " + locker.getLootTable());
                    }
                }
            }
            helper.assertTrue(checked > 0, "nothing of " + entry.id() + " to check at " + spot.at());
            helper.assertTrue(core, "no core near the middle of " + entry.id());
            helper.succeed();
        }));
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

    /** A design from a datapack is built from its own palette, with what the palette doesn't have left out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPacksDesignIsBuilt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Relics.Entry entry = Relics.designs(space).stream().filter(known -> known.id().equals(STONE_WRECK)).findFirst().orElse(null);
        helper.assertTrue(entry != null, "the pack's design did not load");
        BlockPos at = new BlockPos(198_400, 300, 8);
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
            RelicField.Spot spot = new RelicField.Spot(0, 0, at, 7L, 1);
            List<Relics.Placed> blocks = Relics.build(spot, entry);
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

    /** A wreck in range blinks, one with its core out doesn't, and a coreless one stops when a locker is opened. */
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
        RelicBeacons.lockerOpened(space, open.at());
        helper.assertFalse(RelicBeacons.lit(space, open.at()).contains(open.at()), "it blinks with a locker opened");
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        RelicBeacons.lockerOpened(space, cored.at());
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
        RelicField.Spot spot = wreckWithACore(field, Relics.designs(space));
        space.setData(ModAttachments.RELICS_CLEARED, com.voidreclaimer.relic.RelicsCleared.NONE);
        space.setChunkForced(spot.at().getX() >> 4, spot.at().getZ() >> 4, true);
        helper.runAfterDelay(5, () -> NaniteGameTests.waitTicking(helper, space, spot.at(), 0, () -> {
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
        helper.runAfterDelay(5, () -> NaniteGameTests.waitTicking(helper, space, spot.at(), 0, () -> {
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
        List<Relics.Placed> blocks = Relics.build(spot, entry);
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
            helper.assertTrue(com.voidreclaimer.registry.ModRegistries.RELIC_SHAPES.containsKey(entry.design().shape().built()), entry.id() + " names no shape");
        }
        helper.assertTrue(BuiltinRelics.SHIP_HULL.isBound() && BuiltinRelics.MIND_ARRAY.isBound(), "a built-in shape did not register");
        helper.succeed();
    }
}
