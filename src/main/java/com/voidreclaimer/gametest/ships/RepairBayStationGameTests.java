package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Repair Bay aboard a vessel (bay-blocks): it does not form in v1 (the default of n1218k-q-bay-on-ship), and says so. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RepairBayStationGameTests {
    private RepairBayStationGameTests() {}

    /** A bay built in the world and assembled into a station forms aboard it (bay-on-ship: it did not, reading on_ship, until 2026-12-19). */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRepairBayAboardAStationForms(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_490_000, 200, 3_000);
        String name = "Bay aboard " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var result = StationRigs.anchorStation(level.getServer(), level, anchor, name, StationRigs.DECK, (space, deck) -> {
                // A closed 3 x 3 x 3 box standing on the deck, the bay at its lowest corner.
                BlockPos min = deck.above();
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, min.offset(2, 2, 2), min);
                bay.recheck();
                helper.assertTrue(bay.isFormed(), "the box did not form in the world before assembly: " + bay.status());
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.runAfterDelay(5, () -> {
                try {
                    RepairBayBlockEntity bay = StationGameTests.heartOf(level, name, RepairBayBlockEntity.class);
                    helper.assertTrue(bay != null, "no Repair Bay aboard " + name);
                    bay.recheck();
                    helper.assertTrue(bay.isFormed() && bay.status() == RepairBayBlockEntity.Status.FORMED, "aboard, the bay reads " + bay.status());
                } finally {
                    StationRigs.remove(level.getServer(), level, anchor, name);
                }
                helper.succeed();
            });
        });
    }
}
