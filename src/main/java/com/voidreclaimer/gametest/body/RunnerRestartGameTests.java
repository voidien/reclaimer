package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A crash at each point of a Runner's trip: 64 of the item before it, and 64 after it, in one place. The player's file and the storage's
 * chunk are saved at different times, so the hand-over at the storage writes both itself ({@code body.runner.HandOver}); the other steps
 * are within the player's file.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RunnerRestartGameTests {
    private static final BlockPos HOME = new BlockPos(1_719_008, 80, 8);
    private static final UUID PLAYER = UUID.fromString("7a1c6c0e-52f1-4b0e-9d0b-3f8a7be11222");

    private RunnerRestartGameTests() {}

    /** Has a Runner send 64 cobblestone home, or bring 64 torches, with the world saved before it leaves, and crashes once {@code at} holds. */
    private static void crashOnce(GameTestHelper helper, boolean sends, java.util.function.Predicate<RunnerRig> at, Consumer<RunnerRig> last) {
        TestAreas.inLoadedArea(helper, HOME, 5, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            player.teleportTo(TestPlayers.deepSpace(helper), HOME.getX() + 0.5, HOME.getY(), HOME.getZ() + 9.0, 0f, 0f);
            player.hasChangedDimension();
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            RunnerRig rig = RunnerRig.of(helper, player, HOME).build();
            if (sends) {
                player.getInventory().items.set(10, new ItemStack(Items.COBBLESTONE, 64));
                rig.filters(ItemStack.EMPTY, new ItemStack(Items.COBBLESTONE));
            } else {
                rig.west().setItem(0, new ItemStack(Items.TORCH, 64));
                rig.filters(new ItemStack(Items.TORCH), ItemStack.EMPTY);
            }
            rig.watch(sends ? Items.COBBLESTONE : Items.TORCH);
            player.server.saveEverything(true, true, true);
            GameTestSequence steps = helper.startSequence();
            rig.until(steps, () -> at.test(rig), () -> "the bot never got there");
            steps.thenExecute(() -> {
                last.accept(rig);
                RestartTests.crash();
            });
        });
    }

    /** After the crash: {@code inventory} of the item with the player, none on the bot, the rest of the 64 in the storage. */
    private static void after(GameTestHelper helper, Item item, int inventory) {
        TestAreas.inLoadedArea(helper, HOME.offset(0, 40, 0), 0, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, PLAYER);
            RunnerRig rig = RunnerRig.of(helper, player, HOME);
            int has = rig.inventory(item);
            int stored = RunnerRig.held(rig.west(), item) + RunnerRig.held(rig.east(), item);
            RunnerTrip trip = rig.trip();
            boolean pack = !com.voidreclaimer.body.Bodies.data(player).section(RunnerRig.BACK).isEmpty();
            TestPlayers.remove(player);
            helper.assertTrue(pack && has == inventory && stored == 64 - inventory && trip == null,
                    "of 64, the player has " + has + " and the storage " + stored + "; the pack is " + (pack ? "on" : "gone") + ", its trip " + trip);
            helper.succeed();
        });
    }

    private static void save(RunnerRig rig) {
        rig.player.server.saveEverything(true, true, true);
    }

    /** On its way home, saved so: the stack is on the bot in the save, and with the player once they are back. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSavedTripHomeOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashOnce(helper, true, rig -> rig.on(RunnerTrip.Leg.OUT) && rig.carried(Items.COBBLESTONE) == 64, RunnerRestartGameTests::save);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSavedTripHomeOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, Items.COBBLESTONE, 64);
    }

    /** On its way home and never saved: the stack is where it was before the trip. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anUnsavedTripHomeOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashOnce(helper, true, rig -> rig.on(RunnerTrip.Leg.OUT), rig -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUnsavedTripHomeOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, Items.COBBLESTONE, 64);
    }

    /** The tick the stack went in the storage, with no save but the bot's own: it is there and nowhere else. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRunnersPutOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashOnce(helper, true, rig -> rig.on(RunnerTrip.Leg.BACK), rig -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRunnersPutOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, Items.COBBLESTONE, 0);
    }

    /** The tick the bot took a stack out of the storage, with no save but the bot's own: the player has it and the storage does not. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRunnersTakeOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashOnce(helper, false, rig -> rig.on(RunnerTrip.Leg.BACK) && rig.carried(Items.TORCH) == 64, rig -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRunnersTakeOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, Items.TORCH, 64);
    }

    /** On its way back, saved so. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSavedTripBackOutlivesACrashBeforeRestart(GameTestHelper helper) {
        crashOnce(helper, false, rig -> rig.on(RunnerTrip.Leg.BACK) && rig.carried(Items.TORCH) == 64, RunnerRestartGameTests::save);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSavedTripBackOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, Items.TORCH, 64);
    }
}
