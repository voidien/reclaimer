package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.machine.GreenhouseBlockEntity;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Everything that runs on sunlight says "Shaded" as the Solar Trackers do (the owner's answer on row n1126h-shade-rule-for-all-sunlight). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShadedLineGameTests {
    private ShadedLineGameTests() {}

    private static final BlockPos PANEL = new BlockPos(325_508, 80, 8);
    private static final BlockPos GREENHOUSE = PANEL.east(3);
    private static final BlockPos CORE = PANEL.east(6);
    private static final List<BlockPos> ALL = List.of(PANEL, GREENHOUSE, CORE);
    /** A lone block this far above is within {@code sunShadeReach} (8) and takes one step of light. */
    private static final int ABOVE = 4;

    private static boolean saysShaded(MachineGoggles.Readout readout) {
        List<Component> lines = new ArrayList<>();
        readout.addMachineLines(lines);
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents words
                && words.getKey().equals("goggles.void_reclaimer.shaded"));
    }

    private static boolean sky(ServerLevel level, int wanted) {
        return ALL.stream().allMatch(pos -> level.getBrightness(LightLayer.SKY, pos.above()) == wanted);
    }

    private static void clear(ServerLevel level) {
        BlockPos.betweenClosed(PANEL.offset(-2, 0, -2), CORE.offset(2, ABOVE + 1, 2)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
    }

    /**
     * A Solar Panel, a Greenhouse and a Backup Core under an open sky say nothing of shade; with a block four above each, which takes a
     * step of their light, the goggles and Jade lines of all three say "Shaded".
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPanelAGreenhouseAndABackupCoreSayShadedUnderABlock(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, GREENHOUSE, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level);
            level.setBlock(PANEL, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            level.setBlock(GREENHOUSE, ModBlocks.GREENHOUSE.get().defaultBlockState(), 3);
            level.setBlock(CORE, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            SolarPanelBlockEntity panel = (SolarPanelBlockEntity) level.getBlockEntity(PANEL);
            GreenhouseBlockEntity greenhouse = (GreenhouseBlockEntity) level.getBlockEntity(GREENHOUSE);
            BackupCoreBlockEntity core = (BackupCoreBlockEntity) level.getBlockEntity(CORE);
            Runnable tidy = () -> clear(level);
            Runnable read = () -> {
                panel.refresh();
                greenhouse.work(level);
            };
            SpireGameTests.until(helper, 100, () -> sky(level, 15), () -> {
                read.run();
                helper.assertTrue(panel.light() > 0 && greenhouse.sun() > 0f, "under an open sky the panel reads " + panel.light() + " and the greenhouse " + greenhouse.sun());
                helper.assertTrue(!saysShaded(panel) && !saysShaded(greenhouse) && !saysShaded(core),
                        "under an open sky: panel " + saysShaded(panel) + ", greenhouse " + saysShaded(greenhouse) + ", core " + saysShaded(core));
                int open = panel.light();
                ALL.forEach(pos -> level.setBlock(pos.above(ABOVE), Blocks.STONE.defaultBlockState(), 3));
                SpireGameTests.until(helper, 100, () -> sky(level, 14), () -> {
                    read.run();
                    helper.assertTrue(panel.light() == open - 1, "a block " + ABOVE + " above left the panel's light at " + panel.light());
                    helper.assertTrue(saysShaded(panel), "a panel under a block close above does not say Shaded");
                    helper.assertTrue(saysShaded(greenhouse), "a greenhouse under a block close above does not say Shaded (sun " + greenhouse.sun() + ")");
                    helper.assertTrue(saysShaded(core), "a Backup Core under a block close above does not say Shaded");
                    tidy.run();
                    helper.succeed();
                }, () -> {
                    tidy.run();
                    helper.fail("the game's light under the blocks never came to 14");
                });
            }, () -> {
                tidy.run();
                helper.fail("the game's light over the three never came to 15");
            });
        });
    }
}
