package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.TractorBeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Tractor Beam draws in. Dragging ships is tested with the ships, in the Aeronautics suite. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TractorBeamGameTests {
    private TractorBeamGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at, int delay) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT));
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(delay);
        level.addFreshEntity(item);
        return item;
    }

    /** The first thing a Beam draws in must not land in the empty hand that holds it, or that thing is all it ever draws. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void whatABeamDrawsInLeavesTheHandEmpty(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_640, 300, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView view = Bodies.view(player);
            BodyData.Mount mount = view.toolMounts().getFirst();
            Bodies.store(player, view.data().withModule(mount, new ItemStack(ModItems.TRACTOR_BEAM.get())));
            Inventory inventory = player.getInventory();
            inventory.clearContent();
            inventory.selected = 0;
            helper.assertTrue(Modules.activeType(player) == ToolModules.TRACTOR_BEAM.get(), "the test needs a Beam in hand: " + Modules.activeType(player));

            inventory.add(new ItemStack(Items.IRON_INGOT));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the first item went into the hand: " + player.getMainHandItem());
            helper.assertTrue(inventory.getItem(1).is(Items.IRON_INGOT), "the item should be in the next slot: " + inventory.getItem(1));
            helper.assertTrue(Modules.activeType(player) == ToolModules.TRACTOR_BEAM.get(), "the first item switched the Beam off");

            for (int slot = 1; slot < inventory.items.size(); slot++) {
                if (!InventoryLock.isLocked(player, slot)) {
                    inventory.setItem(slot, new ItemStack(Items.STICK, 64));
                }
            }
            ItemStack last = new ItemStack(Items.GOLD_INGOT);
            helper.assertTrue(inventory.add(last) && last.isEmpty(), "an item was refused with the hand free: " + last);
            helper.assertTrue(player.getMainHandItem().is(Items.GOLD_INGOT), "the last free slot went unused: " + player.getMainHandItem());

            inventory.clearContent();
            Bodies.store(player, view.data().withModule(mount, ItemStack.EMPTY));
            helper.assertTrue(Modules.activeType(player) == null, "the test needs no tool now: " + Modules.activeType(player));
            inventory.add(new ItemStack(Items.IRON_INGOT));
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_INGOT), "a hand with no tool in it should still fill: " + player.getMainHandItem());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBeamDrawsInItemsNearAndForEnergy(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_600, 300, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 middle = player.getBoundingBox().getCenter();
            ItemEntity near = item(space, middle.add(10.0, 0.0, 0.0), 0);
            ItemEntity far = item(space, middle.add(0.0, 0.0, 20.0), 0);
            ItemEntity dropped = item(space, middle.add(-10.0, 0.0, 0.0), 40);
            float energy = player.getData(ModAttachments.ENERGY).energy();

            helper.assertTrue(TractorBeam.draw(player) == 1, "it should draw only the near item");
            helper.assertTrue(near.getDeltaMovement().x < -0.3, "the near item did not come in: " + near.getDeltaMovement());
            helper.assertTrue(far.getDeltaMovement().lengthSqr() == 0.0, "it reached past its range");
            helper.assertTrue(dropped.getDeltaMovement().lengthSqr() == 0.0, "it took an item just dropped");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() < energy, "it drew for nothing");

            near.discard();
            energy = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(TractorBeam.draw(player) == 0, "it found something else");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == energy, "it spent energy with nothing to draw");

            ItemEntity again = item(space, middle.add(10.0, 0.0, 0.0), 0);
            EnergyData full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, full.capacity(), true));
            helper.assertTrue(TractorBeam.draw(player) == 0, "it drew with no power");
            for (ItemEntity left : java.util.List.of(far, dropped, again)) {
                left.discard();
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * Replay finding 63 (the Omen, 2026-11-26): a Deployer a Harvester had mined hung beside a Mech with a full pack, the Mech flew off a
     * few blocks and lower, freed a slot and ran the Beam, and the item was gone, with no entity within 300 blocks and nothing in the pack,
     * inside three minutes. The Beam sets an item's motion toward the body and nothing else (no age, no pickup delay), so what it can do is
     * bring the item against a block on its way. A Create Basin or Depot takes in an item that lands on its top
     * ({@code updateEntityAfterFallOn}, which Create calls for any vertical hit on its top face), whatever pushed the item there: here the
     * Beam, with the body below the block, draws an iron ingot down onto it, and the ingot is in the Basin's input, not on the floor. The
     * item is not lost: it is in the machine. This test records that, so a later change to the Beam's pull sees it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBeamDrawsAnItemDownIntoABasinOrDepotInItsWay(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_680, 300, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(origin, com.simibubi.create.AllBlocks.BASIN.getDefaultState(), 3);
            space.setBlock(origin.east(20), com.simibubi.create.AllBlocks.DEPOT.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() - 3, origin.getZ() + 0.5);
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 20.5, origin.getY() - 3, origin.getZ() + 0.5);
            ItemEntity overBasin = item(space, Vec3.atCenterOf(origin).add(0.0, 2.0, 0.0), 0);
            ItemEntity overDepot = item(space, Vec3.atCenterOf(origin.east(20)).add(0.0, 2.0, 0.0), 0);
            overBasin.setNoGravity(true);
            overDepot.setNoGravity(true);
            helper.startSequence().thenExecuteFor(60, () -> {
                TractorBeam.draw(player);
                TractorBeam.draw(other);
            }).thenExecute(() -> {
                var basin = (com.simibubi.create.content.processing.basin.BasinBlockEntity) space.getBlockEntity(origin);
                var depot = (com.simibubi.create.content.logistics.depot.DepotBlockEntity) space.getBlockEntity(origin.east(20));
                boolean inBasin = basin != null && basin.getInputInventory().getStackInSlot(0).is(Items.IRON_INGOT)
                        || basin != null && basin.getInputInventory().getStackInSlot(1).is(Items.IRON_INGOT);
                boolean onDepot = depot != null && depot.getHeldItem().is(Items.IRON_INGOT);
                String where = "basin " + (basin == null ? "none" : basin.getInputInventory().getStackInSlot(0)) + ", depot "
                        + (depot == null ? "none" : depot.getHeldItem()) + ", basin entity " + overBasin.isAlive() + " at " + overBasin.position()
                        + ", depot entity " + overDepot.isAlive() + " at " + overDepot.position();
                for (ItemEntity left : java.util.List.of(overBasin, overDepot)) {
                    left.discard();
                }
                space.setBlock(origin, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(origin.east(20), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
                TestPlayers.remove(other);
                helper.assertTrue(inBasin && onDepot, "the Beam's pull did not put the items into the machines in their way: " + where);
            }).thenSucceed();
        });
    }
}
