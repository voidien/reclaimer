package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BalanceScene;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.balance.ShipBalance;
import com.voidreclaimer.ship.balance.ShipBalances;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BalanceSceneGameTests {
    private BalanceSceneGameTests() {}

    /**
     * The balance scene builds what its note says, once: one deck whose balanced pair's combined line (south) runs through the centre and
     * whose corner thruster is off centre, its way's combined line (up) too, and whose keel thruster (north) is not; built again, still one deck.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBalanceSceneHasABalancedPairAndOneOffCentreThruster(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos origin = TestScenes.origin(TestScenes.Scene.BALANCE);
        TestAreas.inEntityTickingArea(helper, space, origin, 1, () -> {
            TestScenes.build(space, TestScenes.Scene.BALANCE, null);
            TestScenes.build(space, TestScenes.Scene.BALANCE, null);
            helper.runAfterDelay(20, () -> {
                var ships = BalanceScene.ships(space);
                helper.assertTrue(ships.size() == 1, "the scene built " + ships.size() + " decks, not one");
                ShipBalance balance = ShipBalances.read(space, ships.get(0));
                helper.assertTrue(balance != null, "no balance read for the scene's deck");
                String facts = balance.thrusters().stream().map(t -> t.push() + " miss " + t.miss()).collect(Collectors.joining("; "))
                        + " | " + balance.combined();
                helper.assertTrue(balance.thrusters().size() == 4, "the deck has not 4 thrusters: " + facts);
                helper.assertTrue(balance.thrusters().stream().filter(ShipBalance.Thruster::offCentre).count() == 3,
                        "not exactly the pair's and the corner's lines off centre on their own: " + facts);
                List<ShipBalance.Combined> combined = balance.combined();
                ShipBalance.Combined south = combined.stream().filter(c -> c.way() == Direction.SOUTH).findFirst().orElse(null);
                ShipBalance.Combined north = combined.stream().filter(c -> c.way() == Direction.NORTH).findFirst().orElse(null);
                ShipBalance.Combined up = combined.stream().filter(c -> c.way() == Direction.UP).findFirst().orElse(null);
                helper.assertTrue(combined.size() == 3 && south != null && north != null && up != null, "the deck does not push south, north and up alone: " + facts);
                helper.assertTrue(!south.offCentre(), "the balanced pair's combined line misses the centre: " + facts);
                helper.assertTrue(!north.offCentre(), "the keel thruster's line misses the centre: " + facts);
                helper.assertTrue(up.offCentre(), "the corner thruster's combined line runs through the centre: " + facts);
                BalanceScene.remove(space, origin);
                helper.succeed();
            });
        });
    }
}
