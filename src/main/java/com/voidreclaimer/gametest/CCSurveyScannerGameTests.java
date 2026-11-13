package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.compat.cc.SurveyScannerPeripheral;
import com.voidreclaimer.registry.ModBlocks;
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
        for (String name : new String[] {"scan", "getRange", "getLimit"}) {
            helper.assertTrue(Arrays.stream(SurveyScannerPeripheral.class.getMethods()).anyMatch(m -> m.getName().equals(name) && m.isAnnotationPresent(LuaFunction.class)),
                    "the Survey Scanner's " + name + " is not a Lua function");
        }
        return (SurveyScannerPeripheral) found;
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
        NaniteGameTests.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SurveyScannerPeripheral scanner = scannerAt(helper, level, pos);
            helper.assertTrue(scanner.getRange() > 0 && scanner.getLimit() >= 1, "the scanner reaches nowhere or lists nothing: " + scanner.getRange() + ", " + scanner.getLimit());
            helper.assertTrue(scanner.scan().isEmpty(), "a scanner among air lists ore: " + scanner.scan());

            level.setBlock(pos.north(5), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.east(3), ModBlocks.ASTEROID_GOLD_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.south(2).above(), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.west(4).below(), ModBlocks.RICH_ASTEROID_ICE.get().defaultBlockState(), 3);
            // Plain rock is not ore: it is not listed.
            level.setBlock(pos.above(2), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);

            List<Map<String, Object>> scan = scanner.scan();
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
            helper.assertTrue(markAt(scanner.scan(), GOLD, 3, 0, 0) == null && scanner.scan().size() == 3, "the mined ore is still on the scan: " + scanner.scan());

            level.removeBlock(pos, false);
            helper.succeed();
        });
    }
}
