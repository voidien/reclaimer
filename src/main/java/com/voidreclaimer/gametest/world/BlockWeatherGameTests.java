package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.BlockWeather;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.DebrisRock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Block wear's weather (build order step 7, PR 3, {@code docs/design/plans.md}, "Block wear and repair"): a debris rock wears a block it
 * would break, and Earth's Acid Drizzle wears one under the open sky.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockWeatherGameTests {
    private BlockWeatherGameTests() {}

    private static void flyUntilItEnds(DebrisRock rock) {
        for (int tick = 0; tick < 60 && !rock.isRemoved(); tick++) {
            rock.tickCount++;
            rock.tick();
        }
    }

    /**
     * Cause (b): a storm's fastest rock, which breaks a light alloy plate (docs: "light alloy goes to fast debris"), wears it a stage
     * instead; a failing one it breaks, and it does not drop itself (a failing block drops a plate at most, block wear PR 5a).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDebrisRockWearsAPlateItWouldBreak(GameTestHelper helper) {
        BlockPos origin = new BlockPos(105_800, 300, 1_200);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Block plate = ModBlocks.HULL.values().stream().filter(set -> set.grade().equals(HullGrade.LIGHT_ALLOY)).findFirst().orElseThrow()
                    .block().get();
            BlockPos at = origin.offset(0, 0, 4);
            AABB around = new AABB(origin).inflate(16);
            Vec3 from = Vec3.atCenterOf(origin);
            try {
                space.setBlock(at, plate.defaultBlockState(), 3);
                flyUntilItEnds(DebrisRock.launch(space, from, new Vec3(0.0, 0.0, 1.5)));
                BlockState hit = space.getBlockState(at);
                helper.assertTrue(hit.is(plate) && BlockWearStage.of(hit) == BlockWearStage.WORN, "a fast rock left the plate as " + hit);

                space.setBlock(at, plate.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                flyUntilItEnds(DebrisRock.launch(space, from, new Vec3(0.0, 0.0, 1.5)));
                helper.assertTrue(space.getBlockState(at).isAir(), "a fast rock left a failing plate as " + space.getBlockState(at));
                helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, around).stream().noneMatch(item -> item.getItem().is(plate.asItem())),
                        "the failing plate the rock broke dropped itself");
                helper.succeed();
            } finally {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                space.getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
            }
        });
    }

    /**
     * Cause (c): on Ruined Earth, under Acid Drizzle, a block with nothing over it wears a stage on a random tick that rolls under the
     * chance; one under a roof, one over restored ground and one in deep space do not (the tick's roll and chance are given here; the
     * sector is restored and put back within the same tick, as {@code AcidDrizzleGameTests} does).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void earthsWeatherWearsABlockUnderTheOpenSkyOnly(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos open = new BlockPos(460, 220, 440);
        BlockPos roofed = open.east(4);
        BlockPos roof = roofed.above(3);
        SpireGameTests.forceChunks(earth, open, 8, true);
        helper.runAfterDelay(5, () -> {
            BlockState hull = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
            try {
                helper.assertTrue(EarthRestoration.map(earth.getServer()).count() < Sectors.COUNT, "the test needs an unrestored planet");
                earth.setBlock(open, hull, 3);
                earth.setBlock(roofed, hull, 3);
                earth.setBlock(roof, Blocks.STONE.defaultBlockState(), 3);

                helper.assertTrue(BlockWeather.weather(hull, earth, open, 0.0, 1e9), "a block under the open sky did not wear");
                helper.assertTrue(BlockWearStage.of(earth.getBlockState(open)) == BlockWearStage.WORN, "weathered, it is " + earth.getBlockState(open));
                helper.assertFalse(BlockWeather.weather(earth.getBlockState(open), earth, open, 0.5, 0.1), "a roll over the chance wore it");
                helper.assertFalse(BlockWeather.weather(hull, earth, roofed, 0.0, 1e9), "a block under a roof wore");
                helper.assertTrue(BlockWearStage.of(earth.getBlockState(roofed)) == BlockWearStage.WHOLE, "roofed, it is " + earth.getBlockState(roofed));

                int sector = Sectors.at(open.getX(), open.getZ());
                boolean wasRestored = SectorMap.of(earth).isRestored(sector);
                EarthRestoration.set(earth, SectorMap.of(earth).with(sector));
                try {
                    helper.assertFalse(BlockWeather.weather(earth.getBlockState(open), earth, open, 0.0, 1e9), "a block over restored ground wore");
                } finally {
                    if (!wasRestored) {
                        EarthRestoration.set(earth, SectorMap.of(earth).without(sector));
                    }
                }
                helper.assertTrue(BlockWearStage.of(earth.getBlockState(open)) == BlockWearStage.WORN, "over restored ground it is " + earth.getBlockState(open));

                ServerLevel space = TestPlayers.deepSpace(helper);
                BlockPos far = new BlockPos(185_000, 80, 800);
                space.setBlock(far, hull, 3);
                try {
                    helper.assertFalse(BlockWeather.weather(hull, space, far, 0.0, 1e9) || BlockWearStage.of(space.getBlockState(far)) != BlockWearStage.WHOLE,
                            "a block in deep space wore by Earth's weather: " + space.getBlockState(far));
                } finally {
                    space.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            } finally {
                for (BlockPos pos : new BlockPos[] {open, roofed, roof}) {
                    earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                SpireGameTests.forceChunks(earth, open, 8, false);
            }
        });
    }
}
