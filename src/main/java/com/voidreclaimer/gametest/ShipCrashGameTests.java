package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.ship.motion.ShipSpeedLimit;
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

/**
 * Fast ships' crashes ({@code ship/ShipCrash}): the owner's answer of 2026-11-05, a hit over 150 blocks a second breaks more than 32 blocks,
 * and a bounce breaks no more than a dead stop. A 9 by 9 iron deck flown flat into a 9 by 9 glass plate: glass is the weakest, so the glass
 * broken is the hit's count of blocks, 32 up to 150 and 42 at 200.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCrashGameTests {
    private static volatile Integer mostBefore;
    private static volatile Double pastBefore;
    private static volatile Double safeBefore;
    private static volatile Boolean breaksBefore;

    private ShipCrashGameTests() {}

    /** The sweep's setup, then crashes on with the owner's numbers, whatever an older config file says. */
    private static void setup() {
        ShipSpeedLimitGameTests.sweepSetup();
        if (mostBefore == null) {
            mostBefore = Config.CRASH_MOST_BLOCKS.get();
            pastBefore = Config.CRASH_MORE_PAST.get();
            safeBefore = Config.CRASH_SAFE_SPEED.get();
            breaksBefore = Config.CRASH_BREAKS_BLOCKS.get();
        }
        Config.CRASH_BREAKS_BLOCKS.set(true);
        Config.CRASH_MOST_BLOCKS.set(32);
        Config.CRASH_MORE_PAST.set(150.0);
        Config.CRASH_SAFE_SPEED.set(5.0);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_crash_fast")
    public static void afterCrashes(ServerLevel level) {
        if (mostBefore != null) {
            Config.CRASH_MOST_BLOCKS.set(mostBefore);
            Config.CRASH_MORE_PAST.set(pastBefore);
            Config.CRASH_SAFE_SPEED.set(safeBefore);
            Config.CRASH_BREAKS_BLOCKS.set(breaksBefore);
        }
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /** At the limit, 200, a hit breaks 42 blocks: a third more than 32. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aShipHitAt200BreaksMoreThan32Blocks(GameTestHelper helper) {
        setup();
        crash(helper, new BlockPos(5_000, 200, 4_600), null, "a dead stop at 200");
    }

    /** With a full bounce the deck's speed changes by 400, but it closed at 200: it breaks what a dead stop would, 42, not 85. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aBounceBreaksNoMoreThanADeadStop(GameTestHelper helper) {
        setup();
        crash(helper, new BlockPos(5_000, 200, 4_800), TestEventListeners.BOUNCE, "a full bounce at 200");
    }

    /**
     * Crashes switched off and on again: a ship that stopped meanwhile is not taken for one that has just hit something, at the speed it
     * had before they went off. A deck flies at 60, crashes go off, it stops beside a glass wall, crashes come back on: nothing breaks.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSpeedFromBeforeCrashesWentOffIsNotAHit(GameTestHelper helper) {
        setup();
        BlockPos pos = new BlockPos(5_000, 200, 5_000);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(40, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(10, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(60, 0, 0));
                helper.runAfterDelay(5, () -> {
                    Config.CRASH_BREAKS_BLOCKS.set(false);
                    helper.runAfterDelay(2, () -> {
                        ShipSpeed.set(deck.ship(), Vec3.ZERO);
                        helper.runAfterDelay(2, () -> {
                            // A glass wall along the deck's leading edge, where a hit at its old speed would look.
                            Vec3 middle = deck.world(deck.local(0, -0.5, 0));
                            java.util.List<BlockPos> wall = new java.util.ArrayList<>();
                            for (int dz = -4; dz <= 4; dz++) {
                                BlockPos at = BlockPos.containing(middle.add(5.0, 0, dz));
                                space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                                wall.add(at);
                            }
                            Config.CRASH_BREAKS_BLOCKS.set(true);
                            helper.runAfterDelay(5, () -> {
                                long broken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
                                String facts = String.format(Locale.ROOT, "%d of 9 glass broke, the deck going %.2f", broken,
                                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d()).length());
                                VoidReclaimer.LOGGER.info("SHIPCRASH crashes back on: {}", facts);
                                if (!deck.ship().isRemoved()) {
                                    deck.remove(space);
                                }
                                helper.assertTrue(broken == 0, "a speed from before crashes went off was taken for a hit: " + facts);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    private static void crash(GameTestHelper helper, BlockPos pos, @javax.annotation.Nullable String name, String what) {
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 20, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            if (name != null) {
                deck.ship().setName(name);
            }
            helper.runAfterDelay(20, () -> {
                BlockPos from = pos.offset(-4, 12, -4);
                BlockPos to = pos.offset(4, 12, 4);
                for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                    space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                }
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(deck.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(20, () -> {
                    int glass = 0;
                    for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                        glass += space.getBlockState(at).is(Blocks.GLASS) ? 1 : 0;
                    }
                    int broken = 81 - glass;
                    int expected = com.voidreclaimer.body.CrashRules.mostForShip(limit, 32, 150.0);
                    String facts = String.format(Locale.ROOT, "%s: %d of 81 glass broke, the rule at %.1f says %d", what, broken, limit, expected);
                    VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
                    helper.assertTrue(broken >= expected - 2 && broken <= expected + 1, "a fast hit's crash: " + facts);
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }
}
