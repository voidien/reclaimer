package com.voidreclaimer.gametest.body;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * A Diver with a Runner beside its home, a Fabricator with a barrel on either side, for the Runner's tests: {@link #tick} ticks the player,
 * which a test server does not, and counts the {@link #watched} items wherever they are, so a stack lost or doubled for a single tick fails.
 */
final class RunnerRig {
    static final String BACK = "pack";
    /** How far from its home the Diver stands: near enough for a short trip, far enough for one of a second and a half. */
    private static final double AWAY = 9.0;

    final GameTestHelper helper;
    final ServerLevel level;
    final ServerPlayer player;
    final BlockPos home;
    private Item watched = Items.AIR;
    private int total;
    /** The first thing found wrong: a wait tries again, so what was wrong for one tick is kept until the test ends. */
    private String broken = "";

    private RunnerRig(GameTestHelper helper, ServerPlayer player, BlockPos home) {
        this.helper = helper;
        this.level = player.serverLevel();
        this.player = player;
        this.home = home;
    }

    /** Builds one at {@code home}, the middle of a chunk, and hands it on once its blocks tick. */
    static void at(GameTestHelper helper, BlockPos home, Consumer<RunnerRig> body) {
        TestAreas.inLoadedArea(helper, home, 5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.getX() + 0.5, home.getY(), home.getZ() + AWAY);
            body.accept(new RunnerRig(helper, player, home).build());
        });
    }

    /** The same body and home for a player already there (a restart test's). */
    static RunnerRig of(GameTestHelper helper, ServerPlayer player, BlockPos home) {
        return new RunnerRig(helper, player, home);
    }

    RunnerRig build() {
        // Air first: a barrel set over an earlier run's keeps what that one held.
        for (BlockPos pos : BlockPos.betweenClosed(home.west(), home.east())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(home, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        level.setBlock(home.west(), Blocks.BARREL.defaultBlockState(), 3);
        level.setBlock(home.east(), Blocks.BARREL.defaultBlockState(), 3);
        player.getInventory().clearContent();
        ItemStack pack = new ItemStack(ModItems.RUNNER_PACK.get());
        pack.set(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY.withDestination(home).madeIn(level.dimension()));
        Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection(BACK, pack));
        charge(1f);
        return this;
    }

    /** Sets the body's energy to {@code share} of what it holds. */
    void charge(float share) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        player.setData(ModAttachments.ENERGY, new EnergyData(energy.capacity() * share, energy.capacity(), share <= 0f));
    }

    void filters(ItemStack bring, ItemStack sendHome) {
        BodyData body = Bodies.data(player);
        ItemStack pack = body.section(BACK);
        pack.set(ModDataComponents.RUNNER_FILTERS.get(), new RunnerFilters(bring, sendHome));
        Bodies.store(player, body.withSection(BACK, pack));
    }

    Container west() {
        return (Container) level.getBlockEntity(home.west());
    }

    Container east() {
        return (Container) level.getBlockEntity(home.east());
    }

    /** Fills {@code container} but for its first {@code free} slots with stone, one stack a slot. */
    static void fill(Container container, int free) {
        for (int slot = free; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(Items.STONE, 64));
        }
    }

    /** Puts one stack of stone in every empty slot of the inventory. */
    void fillInventory() {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().items.get(slot).isEmpty()) {
                player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
            }
        }
    }

    RunnerTrip trip() {
        return Runners.trip(Bodies.data(player).section(BACK));
    }

    boolean on(RunnerTrip.Leg leg) {
        RunnerTrip trip = trip();
        return trip != null && trip.leg() == leg;
    }

    int carried(Item item) {
        RunnerTrip trip = trip();
        return trip != null && trip.carried().is(item) ? trip.carried().getCount() : 0;
    }

    int inventory(Item item) {
        return player.getInventory().countItem(item);
    }

    static int held(Container container, Item item) {
        return container == null ? 0 : container.countItem(item);
    }

    int everywhere(Item item) {
        return inventory(item) + carried(item) + held(west(), item) + held(east(), item);
    }

    /** From now on every {@link #tick} fails unless there are as many of {@code item} as now, in the inventory, on the bot and in the storage. */
    void watch(Item item) {
        watched = item;
        total = everywhere(item);
    }

    void tick() {
        player.doTick();
        if (watched != Items.AIR) {
            int now = everywhere(watched);
            check(now == total, "there were " + total + " " + watched + ", now " + inventory(watched) + " in the inventory, " + carried(watched)
                    + " on the bot, " + (held(west(), watched) + held(east(), watched)) + " in the storage; the trip: " + trip());
        }
    }

    private void check(boolean good, String what) {
        if (!good && broken.isEmpty()) {
            broken = what;
        }
    }

    /** Ticks the player until {@code done}. */
    void until(GameTestSequence steps, BooleanSupplier done, Supplier<String> what) {
        boolean[] over = {false};
        steps.thenWaitUntil(() -> {
            if (!over[0] && broken.isEmpty()) {
                tick();
                over[0] = done.getAsBoolean();
            }
            helper.assertTrue(broken.isEmpty(), broken);
            helper.assertTrue(over[0], what.get() + "; status " + Runners.status(player) + ", trip " + trip());
        });
    }

    /** Ticks the player {@code ticks} times, checking {@code holds} after each. */
    void during(GameTestSequence steps, int ticks, BooleanSupplier holds, Supplier<String> what) {
        int[] left = {ticks};
        until(steps, () -> {
            check(holds.getAsBoolean(), what.get() + "; status " + Runners.status(player) + ", trip " + trip());
            return --left[0] <= 0;
        }, () -> "it never ran " + ticks + " ticks");
    }

    /** Ends the test, passed. */
    void done(GameTestSequence steps) {
        steps.thenExecute(() -> {
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
