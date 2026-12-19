package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.ClosingMath;
import com.voidreclaimer.ship.ClosingWarning;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The collision warning's look ahead (crash damage PR 4): a deck flown at a glass wall. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClosingWarningGameTests {
    private ClosingWarningGameTests() {}

    /**
     * A deck 7 wide, its leading edge 20 blocks short of a glass wall: at 40 b/s it is half a second off and breaks the glass, so it
     * warns; flown away from the wall it meets nothing; at the safe speed it does not look.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDeckFlownAtAWallIsWarnedOfTheTimeToImpact(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_900, 200, 7_700);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-30, -6, -6), pos.offset(40, 6, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            // The deck's blocks span x - 3 to x + 4; the wall's face is at x + 24, 20 blocks on.
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    space.setBlock(pos.offset(24, dy, dz), Blocks.GLASS.defaultBlockState(), 2);
                }
            }
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(40, 0, 0));
                ClosingWarning.Closing toward = ClosingWarning.look(space, deck.ship());
                ShipSpeed.set(deck.ship(), new Vec3(-40, 0, 0));
                ClosingWarning.Closing away = ClosingWarning.look(space, deck.ship());
                ShipSpeed.set(deck.ship(), new Vec3(5, 0, 0));
                ClosingWarning.Closing safe = ClosingWarning.look(space, deck.ship());
                ShipSpeed.set(deck.ship(), Vec3.ZERO);
                deck.remove(space);
                helper.assertTrue(toward != null, "a deck flown at a wall 20 blocks off saw nothing");
                String facts = String.format(Locale.ROOT, "%.3f s, closing %.1f, breaking at %.1f, met %s", toward.seconds(), toward.closing(),
                        toward.breakSpeed(), toward.met());
                helper.assertTrue(Math.abs(toward.seconds() - 0.5) < 0.05, "not half a second to the wall: " + facts);
                helper.assertTrue(toward.met().equals("minecraft:glass"), "it met no glass: " + facts);
                helper.assertTrue(ClosingMath.warns(toward.closing(), toward.breakSpeed(), toward.seconds()), "it would not warn: " + facts);
                helper.assertTrue(away == null, "flown away from the wall it met something: " + away);
                helper.assertTrue(safe == null, "at the safe speed it looked: " + safe);
                helper.succeed();
            });
        });
    }

    /**
     * The gap is measured from the vessel's own block that would meet the wall, not from the front of its box: a wall only the
     * deck's two-block column (3 blocks back from the deck's front) reaches is 23 blocks off, not the 20 from the box's front.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWallOnlyTheDecksColumnWouldMeetIsMeasuredFromTheColumn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_900, 200, 8_100);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-30, -6, -6), pos.offset(40, 6, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {
                level.setBlock(top, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.above(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            // The deck's layer is y + 0, its column x + 0 at y + 1 and y + 2; the wall stands at x + 24 over y + 1 and y + 2 only.
            for (int dy = 1; dy <= 2; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    space.setBlock(pos.offset(24, dy, dz), Blocks.GLASS.defaultBlockState(), 2);
                }
            }
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(40, 0, 0));
                ClosingWarning.Closing toward = ClosingWarning.look(space, deck.ship());
                ShipSpeed.set(deck.ship(), Vec3.ZERO);
                deck.remove(space);
                helper.assertTrue(toward != null, "a deck flown at a wall its column would meet saw nothing");
                helper.assertTrue(Math.abs(toward.seconds() - 23.0 / 40.0) < 0.03,
                        String.format(Locale.ROOT, "not 23 blocks (0.575 s) from the column to the wall: %.3f s", toward.seconds()));
                helper.succeed();
            });
        });
    }
}
