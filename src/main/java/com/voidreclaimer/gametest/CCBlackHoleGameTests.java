package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Helm's computer and the black holes (black holes Phase 3 PR 6): {@code getBlackHoles()} lists the level's found black holes, and a
 * listening Helm hears {@code vr_black_hole_found} once for each. Other tests find black holes of their own at the same time, so every
 * check here looks for this test's black hole by its middle and ignores the rest.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCBlackHoleGameTests {
    private CCBlackHoleGameTests() {}

    /**
     * Before it is found the black hole is not listed and nobody hears of it; found, every computer listening to a Helm of the level hears
     * it once, with its middle, kind and how it was found, and one that stopped listening or listens to no Helm does not; the list then
     * has it, with its kind, edge, reach and distance from the Helm, nearest first. Found again, nobody is told again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmsComputerHearsOfAndListsAFoundBlackHole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(316_600, 80, 0);
        BlockPos plain = pos.east();
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 31);
            helper.assertTrue(hole != null, "no black hole 31 regions east of spawn");
            BlackHoles.forget(space, hole.spot());
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(pos);
            HelmPeripheral lua = new HelmPeripheral();
            var listening = new CCPeripheralGameTests.TestComputer("top");
            var stopped = new CCPeripheralGameTests.TestComputer("left");
            var notAHelm = new CCPeripheralGameTests.TestComputer("right");
            try {
                helper.assertTrue(row(lua.getBlackHoles(helm), hole) == null, "a black hole not yet found is listed");
                var lookup = CCPeripheralGameTests.Lookup.whole(space, pos);
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(listening, "listen")[0]) && Boolean.TRUE.equals(lookup.call(stopped, "listen")[0]),
                        "listen() answered wrongly");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(stopped, "stopListening")[0]), "stopListening() answered wrongly");
                // A listened-to place with no Helm in it: the event is the Helms' alone.
                ListeningComputers.listen(space, plain, notAHelm);

                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.COMMAND, null), "the black hole was found already");
                List<Object[]> heard = told(listening, hole);
                helper.assertTrue(heard.size() == 1, "the listening Helm heard of the found black hole " + heard.size() + " times: "
                        + CCPeripheralGameTests.describe(listening));
                Object[] event = heard.get(0);
                helper.assertTrue(event.length == 7 && "vr_black_hole_found".equals(event[0]) && CCEventBridge.BLACK_HOLE_FOUND.equals(event[0])
                        && "top".equals(event[1]) && hole.kindId().toString().equals(event[5]) && BlackHoleFoundEvent.COMMAND.toString().equals(event[6]),
                        "the event reads " + CCPeripheralGameTests.describe(listening));
                helper.assertTrue(told(stopped, hole).isEmpty() && told(notAHelm, hole).isEmpty(),
                        "others heard " + CCPeripheralGameTests.describe(stopped) + CCPeripheralGameTests.describe(notAHelm));

                List<Map<String, Object>> list = lua.getBlackHoles(helm);
                Map<String, Object> row = row(list, hole);
                helper.assertTrue(row != null, "the found black hole is not listed: " + list);
                Vec3 here = helm.worldSpot();
                helper.assertTrue(here != null && hole.kindId().toString().equals(row.get("kind")) && Double.valueOf(hole.edge()).equals(row.get("edge"))
                        && Double.valueOf(hole.reach()).equals(row.get("reach")) && row.get("distance") instanceof Double distance
                        && Math.abs(distance - hole.centre().distanceTo(here)) < 1e-6, "the row reads " + row);
                for (int i = 1; i < list.size(); i++) {
                    helper.assertTrue((double) list.get(i - 1).get("distance") <= (double) list.get(i).get("distance"), "the list is not nearest first: " + list);
                }

                helper.assertTrue(!BlackHoles.find(space, hole, BlackHoleFoundEvent.COMMAND, null) && told(listening, hole).size() == 1,
                        "a black hole found again was told again: " + CCPeripheralGameTests.describe(listening));
                helper.succeed();
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                ListeningComputers.stop(space, pos, listening);
                ListeningComputers.stop(space, pos, stopped);
                ListeningComputers.stop(space, plain, notAHelm);
                BlackHoles.forget(space, hole.spot());
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /** The {@code vr_black_hole_found} events {@code computer} heard of {@code hole}, found by its middle. */
    private static List<Object[]> told(CCPeripheralGameTests.TestComputer computer, BlackHoles.Hole hole) {
        Vec3 centre = hole.centre();
        List<Object[]> out = new ArrayList<>();
        for (Object[] event : computer.events) {
            if (CCEventBridge.BLACK_HOLE_FOUND.equals(event[0]) && event.length >= 5 && Double.valueOf(centre.x).equals(event[2])
                    && Double.valueOf(centre.y).equals(event[3]) && Double.valueOf(centre.z).equals(event[4])) {
                out.add(event);
            }
        }
        return out;
    }

    /** The row of {@code list} for {@code hole}, by its middle, or null. */
    @Nullable
    private static Map<String, Object> row(List<Map<String, Object>> list, BlackHoles.Hole hole) {
        Vec3 centre = hole.centre();
        for (Map<String, Object> row : list) {
            if (Double.valueOf(centre.x).equals(row.get("x")) && Double.valueOf(centre.y).equals(row.get("y")) && Double.valueOf(centre.z).equals(row.get("z"))) {
                return row;
            }
        }
        return null;
    }
}
