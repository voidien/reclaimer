package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dan200.computercraft.api.lua.LuaException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Helm's computer and the black holes (black holes Phase 3 PR 6): {@code getBlackHoles()} lists the level's found black holes, and a
 * listening Helm of the vessel whose crew found one hears {@code vr_black_hole_found} once for it (the owner's answer of 2026-11-14).
 * Other tests find black holes of their own at the same time, so every check here looks for this test's black hole by its middle and
 * ignores the rest.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCBlackHoleGameTests {
    private CCBlackHoleGameTests() {}

    /**
     * Before it is found the black hole is not listed; found with no finder (as a decoded log finds one), no computer hears of it, though
     * one listens to this Helm, which stands alone; the list then has it, with its kind, edge, reach and distance from the Helm, nearest
     * first.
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

                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
                helper.assertTrue(told(listening, hole).isEmpty() && told(stopped, hole).isEmpty() && told(notAHelm, hole).isEmpty(),
                        "a find with no finder was told: " + CCPeripheralGameTests.describe(listening) + CCPeripheralGameTests.describe(stopped)
                                + CCPeripheralGameTests.describe(notAHelm));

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

    /**
     * Found by a pilot seated at a vessel's Helm, the black hole is told once to the computer listening to that Helm, with its middle,
     * kind and how it was found, and not to one listening to a Helm that stands alone, aboard no vessel (the owner's answer of
     * 2026-11-14). Found again, nobody is told again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void onlyTheFindersOwnVesselHearsOfAFoundBlackHole(GameTestHelper helper) {
        BlockPos at = new BlockPos(340_600, 80, 0);
        BlockPos alone = at.offset(0, 0, 4);
        NaniteGameTests.inEntityTickingArea(helper, at, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 33);
            helper.assertTrue(hole != null, "no black hole 33 regions east of spawn");
            BlackHoles.forget(space, hole.spot());
            for (BlockPos pos : BlockPos.betweenClosed(at.west(), at.east())) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(alone, ModBlocks.HELM.get().defaultBlockState(), 3);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel was not made");
            ship.setName("vr_test_found_own_vessel");
            BlockPos helmPos = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    helmPos = pos.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            Vec3 seat = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
            var aboard = new CCPeripheralGameTests.TestComputer("top");
            var elsewhere = new CCPeripheralGameTests.TestComputer("top");
            BlockPos listenedAboard = helmPos;
            try {
                helper.assertTrue(((HelmBlockEntity) space.getBlockEntity(helmPos)).seat(pilot), "the pilot could not sit at the Helm");
                helper.assertTrue(BlackHoleShips.vesselOf(pilot) == ship, "the seated pilot is not aboard the vessel: " + BlackHoleShips.vesselOf(pilot));
                ListeningComputers.listen(space, helmPos, aboard);
                ListeningComputers.listen(space, alone, elsewhere);

                helper.assertTrue(BlackHoles.find(space, hole, BlackHoleFoundEvent.REACHED, pilot), "the black hole was found already");
                List<Object[]> heard = told(aboard, hole);
                helper.assertTrue(heard.size() == 1, "the vessel's Helm heard of the found black hole " + heard.size() + " times: "
                        + CCPeripheralGameTests.describe(aboard));
                Object[] event = heard.get(0);
                helper.assertTrue(event.length == 7 && "vr_black_hole_found".equals(event[0]) && CCEventBridge.BLACK_HOLE_FOUND.equals(event[0])
                        && "top".equals(event[1]) && hole.kindId().toString().equals(event[5]) && BlackHoleFoundEvent.REACHED.toString().equals(event[6]),
                        "the event reads " + CCPeripheralGameTests.describe(aboard));
                helper.assertTrue(told(elsewhere, hole).isEmpty(), "a Helm aboard no vessel heard " + CCPeripheralGameTests.describe(elsewhere));

                helper.assertTrue(!BlackHoles.find(space, hole, BlackHoleFoundEvent.REACHED, pilot) && told(aboard, hole).size() == 1,
                        "a black hole found again was told again: " + CCPeripheralGameTests.describe(aboard));
                helper.succeed();
            } finally {
                ListeningComputers.stop(space, listenedAboard, aboard);
                ListeningComputers.stop(space, alone, elsewhere);
                TestPlayers.remove(pilot);
                BlackHoles.forget(space, hole.spot());
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                space.setBlock(alone, Blocks.AIR.defaultBlockState(), 3);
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
