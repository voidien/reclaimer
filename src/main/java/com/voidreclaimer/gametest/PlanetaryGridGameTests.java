package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.PlanetaryGridItem;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.earth.PlanetMarks;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.terraform.SpireBlockEntity;
import com.voidreclaimer.terraform.Spires;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Planetary Grid carries the planet's map, and what stands on it, to wherever it is held. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlanetaryGridGameTests {
    /** Where the in-progress test's tower stands, on Earth. */
    private static final BlockPos WORKING_TOWER = new BlockPos(-400, 200, -440);
    private static final int LONG_PULSE = 100_000;

    private PlanetaryGridGameTests() {}

    /**
     * UI 6.4a: a tower charging or pulsing puts its sector in progress on the grid, over a sector not yet restored; breaking its Spire takes
     * the tower off the planet's list at once.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTowerAtWorkShowsOnTheGrid(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        SectorMap before = SectorMap.of(earth);
        int sector = Sectors.at(WORKING_TOWER.getX(), WORKING_TOWER.getZ());
        SpireGameTests.forceChunks(earth, WORKING_TOWER, 12, true);
        Runnable cleanup = () -> {
            SpireTowerGameTests.clear(earth, WORKING_TOWER);
            Spires.forget(earth, WORKING_TOWER);
            EarthRestoration.set(earth, before);
            SpireGameTests.forceChunks(earth, WORKING_TOWER, 12, false);
        };
        helper.runAfterDelay(5, () -> {
            try {
                EarthRestoration.set(earth, SectorMap.NONE);
                SpireTowerGameTests.clear(earth, WORKING_TOWER);
                SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, WORKING_TOWER);
                spire.tick();
                var row = Spires.of(earth).at(WORKING_TOWER);
                helper.assertTrue(row.isPresent() && row.get().sector() == sector && !row.get().working(), "an idle tower's row: " + row);

                // Noted by hand rather than ticked: a tick of the pulse would rewrite the planet's ground under the tower.
                spire.start(1, LONG_PULSE);
                Spires.note(spire);
                ItemStack grid = new ItemStack(ModItems.PLANETARY_GRID.get());
                PlanetaryGridItem.refresh(grid, earth.getServer());
                PlanetMarks marks = PlanetaryGridItem.marks(grid);
                // Its own sector only: another test's tower may be at work elsewhere on the planet meanwhile.
                helper.assertTrue(marks.isWorking(sector) && marks.inProgress() >= 1, "a pulsing tower's sector is not in progress: " + marks);
                helper.assertTrue(marks.hasTower(sector), "the tower is not marked: " + marks);
                // A Holo Projector's Earth globe samples the same marks (UI 6.4d).
                PlanetMarks globe = com.voidreclaimer.display.HoloGlobes.sample(earth.getServer()).marks();
                helper.assertTrue(globe.isWorking(sector) && globe.hasTower(sector), "the globe does not mark the tower at work: " + globe);

                EarthRestoration.set(earth, SectorMap.NONE.with(sector));
                PlanetaryGridItem.refresh(grid, earth.getServer());
                helper.assertTrue(!PlanetaryGridItem.marks(grid).isWorking(sector), "a restored sector shows in progress: " + PlanetaryGridItem.marks(grid));

                earth.setBlock(WORKING_TOWER, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Spires.of(earth).at(WORKING_TOWER).isEmpty(), "a broken tower kept its row: " + Spires.of(earth));
                PlanetaryGridItem.refresh(grid, earth.getServer());
                helper.assertTrue(!PlanetaryGridItem.marks(grid).hasTower(sector), "the grid still marks a broken tower: " + PlanetaryGridItem.marks(grid));
                helper.succeed();
            } finally {
                cleanup.run();
            }
        });
    }
}
