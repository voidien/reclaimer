package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.compat.cc.SurveyScannerPeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 12: the Survey Scanner, a plain block, is a peripheral CC finds through the block capability; its {@code scan()} lists every
 * ore and rich rock block in reach, nearest first, as offsets from the block, where the Ore Prospector marks one a kind.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCSurveyScannerGameTests {
    private static final String IRON = "void_reclaimer:asteroid_iron_ore";
    private static final String GOLD = "void_reclaimer:asteroid_gold_ore";
    private static final String RICH = "void_reclaimer:rich_asteroid_ice";

    private CCSurveyScannerGameTests() {}

    private static SurveyScannerPeripheral scannerAt(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.SURVEY_SCANNER.get().defaultBlockState(), 3);
        var found = level.getCapability(PeripheralCapability.get(), pos, Direction.UP);
        helper.assertTrue(found instanceof SurveyScannerPeripheral && "void_reclaimer:survey_scanner".equals(found.getType()),
                "CC finds no Survey Scanner peripheral at " + pos + ": " + found);
        for (String name : new String[] {"scan", "getRange", "getLimit", "getCooldown"}) {
            helper.assertTrue(Arrays.stream(SurveyScannerPeripheral.class.getMethods()).anyMatch(m -> m.getName().equals(name) && m.isAnnotationPresent(LuaFunction.class)),
                    "the Survey Scanner's " + name + " is not a Lua function");
        }
        return (SurveyScannerPeripheral) found;
    }

    /** A scan with the block's cooldown ended first, for a test that reads one block more than once. */
    private static List<Map<String, Object>> scanNow(GameTestHelper helper, SurveyScannerPeripheral scanner, ServerLevel level, BlockPos pos) {
        SurveyScannerPeripheral.endCooldown(level, pos);
        try {
            return scanner.scan();
        } catch (LuaException e) {
            helper.fail("a scanner with no cooldown refused its scan: " + e.getMessage());
            return List.of();
        }
    }

    /** The mark of this block at this offset, or null. */
    private static Map<String, Object> markAt(List<Map<String, Object>> scan, String block, int x, int y, int z) {
        for (Map<String, Object> mark : scan) {
            if (block.equals(mark.get("block")) && Integer.valueOf(x).equals(mark.get("x")) && Integer.valueOf(y).equals(mark.get("y")) && Integer.valueOf(z).equals(mark.get("z"))) {
                return mark;
            }
        }
        return null;
    }

    /**
     * It lists every ore block (two of one kind both come, where a prospector marks the nearer), rich rock too, nearest first, as offsets and
     * distances; a mined one is gone; and the limit and the range cut the list, keeping the nearest.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSurveyScannerListsEveryOreInReachNearestFirst(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SurveyScannerPeripheral scanner = scannerAt(helper, level, pos);
            helper.assertTrue(scanner.getRange() > 0 && scanner.getLimit() >= 1, "the scanner reaches nowhere or lists nothing: " + scanner.getRange() + ", " + scanner.getLimit());
            helper.assertTrue(scanNow(helper, scanner, level, pos).isEmpty(), "a scanner among air lists ore: " + scanNow(helper, scanner, level, pos));

            level.setBlock(pos.north(5), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.east(3), ModBlocks.ASTEROID_GOLD_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.south(2).above(), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.west(4).below(), ModBlocks.RICH_ASTEROID_ICE.get().defaultBlockState(), 3);
            // Plain rock is not ore: it is not listed.
            level.setBlock(pos.above(2), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);

            List<Map<String, Object>> scan = scanNow(helper, scanner, level, pos);
            helper.assertTrue(scan.size() == 4, "the scan lists " + scan.size() + " blocks, not the 4 ore and rich rock: " + scan);
            Map<String, Object> nearIron = markAt(scan, IRON, 0, 1, 2);
            Map<String, Object> gold = markAt(scan, GOLD, 3, 0, 0);
            Map<String, Object> rich = markAt(scan, RICH, -4, -1, 0);
            Map<String, Object> farIron = markAt(scan, IRON, 0, 0, -5);
            helper.assertTrue(nearIron != null && gold != null && rich != null && farIron != null, "the scan misses an ore, or has its offset wrong (x east, y up, z south): " + scan);
            helper.assertTrue(scan.get(0) == nearIron && scan.get(1) == gold && scan.get(2) == rich && scan.get(3) == farIron, "the scan is not nearest first: " + scan);
            helper.assertTrue(gold.get("distance") instanceof Double d && Math.abs(d - 3.0) < 1e-6, "the gold is 3 blocks off, not " + gold.get("distance"));
            helper.assertTrue(nearIron.get("distance") instanceof Double d && Math.abs(d - Math.sqrt(5.0)) < 1e-6, "the near iron is root 5 off, not " + nearIron.get("distance"));

            // The limit keeps the nearest; the range cuts what lies beyond it.
            Vec3 from = Vec3.atCenterOf(pos);
            List<OreProspector.Mark> two = OreProspector.survey(level, from, scanner.getRange(), 2);
            helper.assertTrue(two.size() == 2 && two.get(0).at().equals(pos.south(2).above()) && two.get(1).at().equals(pos.east(3)), "a limit of 2 keeps " + two);
            helper.assertTrue(OreProspector.survey(level, from, scanner.getRange(), 0).isEmpty(), "a limit of 0 lists ore");
            List<OreProspector.Mark> near = OreProspector.survey(level, from, 4, 10);
            helper.assertTrue(near.size() == 2 && near.get(0).at().equals(pos.south(2).above()) && near.get(1).at().equals(pos.east(3)), "a range of 4 keeps " + near);

            // It reads the real blocks: a mined ore is gone from the scan.
            level.setBlock(pos.east(3), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(markAt(scanNow(helper, scanner, level, pos), GOLD, 3, 0, 0) == null && scanNow(helper, scanner, level, pos).size() == 3, "the mined ore is still on the scan: " + scanNow(helper, scanner, level, pos));

            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A scan starts the block's cooldown, even one that finds nothing: a scan before it ends is refused with the time left, a scanner beside it
     * scans at will, and once the wait has passed the block scans again.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aSurveyScannerWaitsBetweenScans(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SurveyScannerPeripheral scanner = scannerAt(helper, level, pos);
            int seconds = Config.SURVEY_COOLDOWN.get();
            helper.assertTrue(seconds > 0 && seconds <= 30, "this test wants a cooldown of 1 to 30 s, not " + seconds);
            helper.assertTrue(scanner.getCooldown() == 0.0, "a scanner that has not scanned waits " + scanner.getCooldown() + " s");
            try {
                helper.assertTrue(scanner.scan().isEmpty(), "a scanner among air lists ore");
            } catch (LuaException e) {
                helper.fail("a scanner that has not scanned was refused: " + e.getMessage());
            }
            helper.assertTrue(scanner.getCooldown() == seconds, "after a scan the scanner waits " + scanner.getCooldown() + " s, not the config's " + seconds);
            try {
                scanner.scan();
                helper.fail("a second scan at once was not refused");
            } catch (LuaException e) {
                helper.assertTrue(e.getMessage() != null && e.getMessage().startsWith("Cooling down: ") && e.getMessage().endsWith(" s left"),
                        "the refusal does not say the time left: " + e.getMessage());
            }
            // The wait is the block's own: one beside it scans.
            BlockPos besidePos = pos.east(2);
            SurveyScannerPeripheral beside = scannerAt(helper, level, besidePos);
            try {
                beside.scan();
            } catch (LuaException e) {
                helper.fail("a scanner beside a cooling one was refused: " + e.getMessage());
            }
            // One tick spare, whichever comes first in a tick: the test's clock or the level's.
            helper.runAfterDelay(seconds * 20L + 1, () -> {
                helper.assertTrue(scanner.getCooldown() == 0.0, "after the wait the scanner still waits " + scanner.getCooldown() + " s");
                try {
                    scanner.scan();
                } catch (LuaException e) {
                    helper.fail("after the wait the scanner was refused: " + e.getMessage());
                }
                helper.assertTrue(scanner.getCooldown() == seconds, "the scan after the wait did not start the cooldown again: " + scanner.getCooldown());
                level.removeBlock(pos, false);
                level.removeBlock(besidePos, false);
                SurveyScannerPeripheral.endCooldown(level, pos);
                SurveyScannerPeripheral.endCooldown(level, besidePos);
                helper.succeed();
            });
        });
    }
}
