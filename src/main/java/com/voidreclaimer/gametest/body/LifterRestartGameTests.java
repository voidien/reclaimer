package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A crash after each write of a Lifter's move: a chest of diamonds is in the world or in the pack, whole, and never in both. The world is saved
 * before each move and nothing but the Lifter's own writes comes after, but in the two "saved" tests, where the whole world is.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LifterRestartGameTests {
    private static final BlockPos HOME = new BlockPos(1_744_008, 80, 8);
    /** The first block of its chunk: a chest's other half north of it is in the next. */
    private static final BlockPos EDGE = new BlockPos(1_744_248, 80, 0);
    private static final UUID PLAYER = UUID.fromString("7a1c6c0e-52f1-4b0e-9d0b-3f8a7be11476");

    private LifterRestartGameTests() {}

    /** The chest stands and all is saved; then {@code moves}, which ends the game or lets the test do it. */
    private static void crashAfter(GameTestHelper helper, BlockPos home, Consumer<LifterRig> moves) {
        TestAreas.inLoadedArea(helper, home, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            player.teleportTo(TestPlayers.deepSpace(helper), home.getX() + 0.5, home.getY(), home.getZ() + 3.5, 0f, 0f);
            player.hasChangedDimension();
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            LifterRig rig = LifterRig.of(helper, player, home).build();
            save(rig);
            moves.accept(rig);
            RestartTests.crash();
        });
    }

    private static void save(LifterRig rig) {
        rig.player.server.saveEverything(true, true, true);
    }

    /** After the crash every diamond is in the pack, or every one in a single chest. The area is asked for well above it: it is cleared first. */
    private static void after(GameTestHelper helper, BlockPos home, boolean inThePack) {
        TestAreas.inLoadedArea(helper, home.above(40), 0, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            LifterRig rig = LifterRig.of(helper, player, home);
            int carried = rig.carried();
            List<BlockPos> chests = new ArrayList<>();
            int standing = rig.standing(8, chests);
            boolean pack = !Bodies.data(player).section(LifterRig.BACK).isEmpty();
            boolean doubt = rig.load() != null && rig.load().saved().contains("at");
            chests.forEach(rig.level::removeBlockEntity);
            TestPlayers.remove(player);
            helper.assertTrue(pack && !doubt && carried == (inThePack ? LifterRig.DIAMONDS : 0) && standing == (inThePack ? 0 : LifterRig.DIAMONDS) && chests.size() == (inThePack ? 0 : 1),
                    "of " + LifterRig.DIAMONDS + " diamonds the pack has " + carried + " and the world " + standing + " in " + chests + "; pack " + pack + ", in doubt " + doubt);
            helper.succeed();
        });
    }

    private static void setDown(LifterRig rig) {
        rig.click(rig.home.east(3), false);
        rig.helper.assertTrue(rig.load() == null, "not set down");
    }

    /** Lifted, and nothing saved since but by the lift itself. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLiftOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, LifterRig::lift);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLiftOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, HOME, true);
    }

    /** Lifted, and the whole world saved. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSavedLiftOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, rig -> {
            rig.lift();
            save(rig);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSavedLiftOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, HOME, true);
    }

    /** Half of a double chest that stands on the border of two chunks: the half that stays is a single chest after the crash too. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHalfLiftOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, EDGE, rig -> {
            rig.pair();
            save(rig);
            rig.lift();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHalfLiftOutlivesACrashAfterRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, EDGE.north().above(40), 0, () -> TestAreas.inLoadedArea(helper, EDGE.above(40), 0, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            LifterRig rig = LifterRig.of(helper, player, EDGE);
            int carried = rig.carried();
            int standing = rig.standing(8, new ArrayList<>());
            boolean single = rig.leftSingle(EDGE.north());
            var other = rig.level.getBlockState(EDGE.north());
            rig.level.removeBlockEntity(EDGE.north());
            TestPlayers.remove(player);
            helper.assertTrue(carried == LifterRig.DIAMONDS && standing == 0 && single, "the pack has " + carried + " diamonds and the world " + standing + "; the other half is " + other);
            helper.succeed();
        }));
    }

    /** The player is written with the chest in the pack, the world still with the chest in it: the chest stands, and the pack forgets it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLiftCutInTwoNeverHappenedBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, rig -> {
            TestEventListeners.AS_IT_CHANGES.put(rig.home, RestartTests::crash);
            rig.lift();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLiftCutInTwoNeverHappenedAfterRestart(GameTestHelper helper) {
        after(helper, HOME, false);
    }

    /** Lifted, saved, set down, and nothing saved since but by the Lifter itself. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSetDownOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, rig -> {
            rig.lift();
            save(rig);
            setDown(rig);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSetDownOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, HOME, false);
    }

    /** Set down, and the whole world saved. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSavedSetDownOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, rig -> {
            rig.lift();
            setDown(rig);
            save(rig);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSavedSetDownOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, HOME, false);
    }

    /** The player is written with the cell the chest is on its way to, the world still without it there: the pack has it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSetDownCutInTwoNeverHappenedBeforeRestart(GameTestHelper helper) {
        crashAfter(helper, HOME, rig -> {
            rig.lift();
            save(rig);
            BlockPos.betweenClosed(rig.home.offset(1, -1, -1), rig.home.offset(4, 1, 1)).forEach(pos -> TestEventListeners.AS_IT_CHANGES.put(pos.immutable(), RestartTests::crash));
            setDown(rig);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSetDownCutInTwoNeverHappenedAfterRestart(GameTestHelper helper) {
        after(helper, HOME, true);
    }
}
