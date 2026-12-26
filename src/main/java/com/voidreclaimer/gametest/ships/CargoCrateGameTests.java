package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.railgun.CargoCrate;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A crate out in the world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CargoCrateGameTests {
    private CargoCrateGameTests() {}

    private static List<net.minecraft.nbt.Tag> stacks(ServerLevel level) {
        return java.util.stream.Stream.of(new ItemStack(Items.IRON_INGOT, 40), new ItemStack(Items.COPPER_INGOT, 12), new ItemStack(Items.GOLD_INGOT, 3))
                .map(stack -> stack.save(level.registryAccess())).toList();
    }

    /** It gives what fits, keeps the rest, and goes when it is empty. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateGivesWhatFits(GameTestHelper helper) {
        BlockPos at = new BlockPos(212_600, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), UUID.randomUUID(), player.getUUID());
                helper.assertTrue(crate.load() == 3, "it holds " + crate.load());
                var inventory = player.getInventory();
                inventory.clearContent();
                // Slot 0 stays free: a small body's pack has locked rows, so the last slot isn't one it can use.
                for (int slot = 1; slot < inventory.items.size(); slot++) {
                    inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
                }
                crate.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(crate.load() == 2 && !crate.isRemoved(), "with one slot free it holds " + crate.load());
                helper.assertTrue(inventory.countItem(Items.IRON_INGOT) == 40, "the player has " + inventory.countItem(Items.IRON_INGOT) + " iron");
                inventory.clearContent();
                crate.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(crate.isRemoved(), "the empty crate stayed");
                helper.assertTrue(inventory.countItem(Items.COPPER_INGOT) == 12 && inventory.countItem(Items.GOLD_INGOT) == 3, "the rest didn't arrive");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A stack it can't read whole (a gone mod's component) stays in the crate as saved, and the rest is handed over (extensibility rule 9). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateKeepsWhatItCantReadWhole(GameTestHelper helper) {
        BlockPos at = new BlockPos(213_100, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                List<net.minecraft.nbt.Tag> stacks = new java.util.ArrayList<>(stacks(space));
                net.minecraft.nbt.CompoundTag pickaxe = (net.minecraft.nbt.CompoundTag) new ItemStack(Items.IRON_PICKAXE).save(space.registryAccess());
                net.minecraft.nbt.CompoundTag components = new net.minecraft.nbt.CompoundTag();
                components.putInt("gone_mod:affix", 1);
                pickaxe.put("components", components);
                stacks.add(pickaxe);
                var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks, UUID.randomUUID(), player.getUUID());
                player.getInventory().clearContent();
                crate.interact(player, InteractionHand.MAIN_HAND);
                net.minecraft.nbt.ListTag left = crate.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND);
                helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 40 && player.getInventory().countItem(Items.IRON_PICKAXE) == 0,
                        "the pickaxe was handed over stripped of its gone component, or the rest wasn't handed over");
                helper.assertTrue(!crate.isRemoved() && left.size() == 1 && left.getCompound(0).getCompound("components").contains("gone_mod:affix"),
                        "the crate kept " + left);
                crate.discard();
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** All it holds is saved, whatever it is, and it stays one crate if it is made twice. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateIsSavedWhole(GameTestHelper helper) {
        BlockPos at = new BlockPos(213_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            UUID id = UUID.randomUUID();
            UUID owner = UUID.randomUUID();
            var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), id, owner);
            helper.assertTrue(CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), id, owner) == crate, "made twice, it is two crates");
            CompoundTag saved = new CompoundTag();
            crate.saveWithoutId(saved);
            var read = new CargoCrate(com.voidreclaimer.registry.ModEntities.CARGO_CRATE.get(), space);
            read.load(saved);
            helper.assertTrue(read.load() == 3 && owner.equals(read.owner()), "it came back with " + read.load() + " stacks for " + read.owner());
            crate.discard();
            helper.succeed();
        });
    }

    /** An empty hand with a tool active fires the tool, unless what it points at wants a hand: a crate always does, a wreck and a shell too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateAndAWreckGetAHand(GameTestHelper helper) {
        BlockPos at = new BlockPos(214_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), UUID.randomUUID(), null);
                helper.assertTrue(crate.usedByHand(player), "a crate doesn't want a hand");
                var shell = com.voidreclaimer.link.BodyHost.spawn(space, Vec3.atCenterOf(at), com.voidreclaimer.link.HostRole.SHELL, com.voidreclaimer.body.Bodies.data(player), player.getUUID());
                helper.assertTrue(shell.usedByHand(player), "a right-click on a shell doesn't reach it, to climb in");
                player.setShiftKeyDown(true);
                helper.assertTrue(shell.usedByHand(player), "a shell can't be scrapped");
                player.setShiftKeyDown(false);
                shell.setRole(com.voidreclaimer.link.HostRole.WRECK);
                helper.assertTrue(shell.usedByHand(player), "a wreck can't be salvaged");
                shell.discard();
                crate.discard();
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A creative body with no room takes nothing: its pack would swallow the stack and keep none of it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFullCreativePackLeavesACrateAlone(GameTestHelper helper) {
        BlockPos at = new BlockPos(214_200, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
                var inventory = player.getInventory();
                for (int slot = 0; slot < inventory.items.size(); slot++) {
                    inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
                }
                var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), UUID.randomUUID(), null);
                crate.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(crate.load() == 3 && !crate.isRemoved(), "a full creative pack left it holding " + crate.load());
                crate.discard();
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A level that refuses it leaves the stacks with whoever asked: an addon can cancel an entity joining. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRefusedCrateWaitsInItsFlight(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(214_600, TestEventListeners.REFUSED_CRATE_Y, 8);
        var link = new com.voidreclaimer.railgun.SensorLink(net.minecraft.core.GlobalPos.of(space.dimension(), at), Vec3.atCenterOf(at));
        var stack = (net.minecraft.nbt.CompoundTag) new ItemStack(Items.IRON_INGOT).save(space.registryAccess());
        com.voidreclaimer.railgun.RailgunFlights.launch(space, List.of(stack), link, null, Vec3.ZERO, 1);
        helper.startSequence()
                .thenExecuteAfter(60, () -> {
                    var flight = com.voidreclaimer.railgun.RailgunFlights.of(space).stream().filter(each -> each.link().catcher().pos().equals(at)).findFirst().orElse(null);
                    helper.assertTrue(flight != null && !flight.done(), "a refused crate ended its flight: " + flight);
                    com.voidreclaimer.railgun.RailgunFlights.forget(space, flight.id());
                })
                .thenSucceed();
    }

    /** One in an unloaded chunk can't be found any other way, so a crate keeps a row: added as it is made, updated as it goes, and gone when it is. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateIsOnTheList(GameTestHelper helper) {
        BlockPos at = new BlockPos(214_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            UUID owner = UUID.randomUUID();
            var crate = CargoCrate.make(space, Vec3.atCenterOf(at), new Vec3(0.5, 0.0, 0.0), stacks(space), UUID.randomUUID(), owner);
            var row = com.voidreclaimer.railgun.CrateList.of(space).stream().filter(each -> each.id().equals(crate.getUUID())).findFirst().orElse(null);
            helper.assertTrue(row != null && row.at().equals(at) && row.stacks() == 3 && row.owner().filter(owner::equals).isPresent(), "its row is " + row);
            for (int tick = 0; tick < 110; tick++) {
                crate.tick();
            }
            var moved = com.voidreclaimer.railgun.CrateList.of(space).stream().filter(each -> each.id().equals(crate.getUUID())).findFirst().orElseThrow();
            helper.assertTrue(moved.at().getX() > at.getX() + 40, "the list has it at " + moved.at() + ", and it is at " + crate.blockPosition());
            crate.discard();
            helper.assertTrue(com.voidreclaimer.railgun.CrateList.of(space).stream().noneMatch(each -> each.id().equals(crate.getUUID())), "a gone crate stayed on the list");
            helper.succeed();
        });
    }

    /** {@code debug crates make} sets down one drifting crate, named as the game names it, holding what was asked for; without the permission it makes none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDebugCommandMakesAFilledCrate(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_937_000, 300, 8);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
            ServerLevel space = player.serverLevel();
            var here = new net.minecraft.world.phys.AABB(at).inflate(8);
            space.getEntitiesOfClass(CargoCrate.class, here).forEach(Entity::discard);
            try {
                String command = "void_reclaimer debug crates make minecraft:copper_ingot 2 " + at.getX() + " " + at.getY() + " " + at.getZ();
                TestCommands.run(player.createCommandSourceStack().withPermission(0), command);
                helper.assertTrue(space.getEntitiesOfClass(CargoCrate.class, here).isEmpty(), "a player with no permission made a crate");
                var said = TestCommands.run(player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS), command);
                var crates = space.getEntitiesOfClass(CargoCrate.class, here);
                helper.assertTrue(crates.size() == 1, "it made " + crates.size() + " crates and said " + said);
                CargoCrate crate = crates.getFirst();
                helper.assertTrue(crate.position().equals(Vec3.atCenterOf(at)), "it stands at " + crate.position());
                helper.assertTrue(crate.getName().getString().equals("Railgun Crate"), "it is named " + crate.getName().getString());
                helper.assertTrue(crate.getDeltaMovement().length() > 0.01, "it drifts at " + crate.getDeltaMovement());
                player.getInventory().clearContent();
                crate.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getInventory().countItem(Items.COPPER_INGOT) == 128 && crate.isRemoved(),
                        "it gave " + player.getInventory().countItem(Items.COPPER_INGOT) + " copper and has " + crate.load() + " stacks left");
                helper.succeed();
            } finally {
                space.getEntitiesOfClass(CargoCrate.class, here).forEach(Entity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    /** Nothing can destroy it: what it holds is the only copy. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateCantBeDestroyed(GameTestHelper helper) {
        BlockPos at = new BlockPos(213_400, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var crate = CargoCrate.make(space, Vec3.atCenterOf(at), Vec3.ZERO, stacks(space), UUID.randomUUID(), null);
            helper.assertFalse(crate.hurt(space.damageSources().generic(), 1_000.0f), "it took damage");
            crate.setPos(at.getX(), space.getMinBuildHeight() - 100.0, at.getZ());
            crate.baseTick();
            helper.assertFalse(crate.isRemoved(), "the void took it");
            helper.assertTrue(crate.getY() >= space.getMinBuildHeight(), "it stayed at " + crate.getY());
            crate.discard();
            helper.succeed();
        });
    }

    /** With nothing to pull it, it keeps going the way it was knocked. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateDriftsInSpace(GameTestHelper helper) {
        BlockPos at = new BlockPos(213_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var crate = CargoCrate.make(space, Vec3.atCenterOf(at), new Vec3(0.2, 0.0, 0.0), stacks(space), UUID.randomUUID(), null);
            double from = crate.getX();
            for (int tick = 0; tick < 10; tick++) {
                crate.tick();
            }
            helper.assertTrue(Math.abs(crate.getX() - from - 2.0) < 0.5, "it went " + (crate.getX() - from));
            helper.assertTrue(Math.abs(crate.getDeltaMovement().x - 0.2) < 0.001, "it slowed to " + crate.getDeltaMovement());
            crate.discard();
            helper.succeed();
        });
    }

    /** Where things fall it comes down, and rests on the ground. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrateFallsWhereThingsFall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        var crate = CargoCrate.make(level, Vec3.atBottomCenterOf(floor.above(2)), Vec3.ZERO, stacks(level), UUID.randomUUID(), null);
        for (int tick = 0; tick < 60; tick++) {
            crate.tick();
        }
        helper.assertTrue(Math.abs(crate.getY() - (floor.getY() + 1)) < 0.1, "it stopped at " + crate.getY() + " over a floor at " + floor.getY());
        crate.discard();
        helper.succeed();
    }
}
