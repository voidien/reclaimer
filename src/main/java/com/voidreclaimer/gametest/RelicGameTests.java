package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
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
        List<Relics.Entry> designs = Relics.designs(space.registryAccess());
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
        List<Relics.Entry> designs = Relics.designs(space.registryAccess()).stream().filter(entry -> entry.id().getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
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
        Relics.Entry entry = Relics.designs(space.registryAccess()).stream().filter(known -> known.id().equals(STONE_WRECK)).findFirst().orElse(null);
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
