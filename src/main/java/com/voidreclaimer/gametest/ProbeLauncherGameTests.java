package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Probe Launcher. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProbeLauncherGameTests {
    private ProbeLauncherGameTests() {}

    private static ProbeLauncherBlockEntity place(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, ModBlocks.PROBE_LAUNCHER.get());
        return (ProbeLauncherBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at));
    }

    /** Coils lift its range, and only coils go in their slots. */
    @GameTest(template = "empty")
    public static void coilsTakeALauncherFurther(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        double base = Config.PROBE_BASE_RANGE.get();
        helper.assertTrue(launcher.range() == base, "it starts at " + launcher.range());
        helper.assertFalse(launcher.coils().isItemValid(0, new ItemStack(Items.DIRT)), "dirt is a coil");
        for (int slot = 0; slot < 3; slot++) {
            launcher.coils().setStackInSlot(slot, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        }
        helper.assertTrue(launcher.range() == base + 3 * Config.PROBE_RANGE_PER_COIL.get(), "three coils reach " + launcher.range());
        helper.succeed();
    }

    /** A shell and a Relay can be fired, and nothing else. */
    @GameTest(template = "empty")
    public static void aLauncherFiresShellsAndRelays(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        helper.assertTrue(launcher.payload().isItemValid(0, new ItemStack(ModItems.DRONE_SHELL.get())), "it won't take a shell");
        helper.assertTrue(launcher.payload().isItemValid(0, new ItemStack(ModItems.RELAY.get())), "it won't take a Relay");
        helper.assertFalse(launcher.payload().isItemValid(0, new ItemStack(Items.TNT)), "it took TNT");
        helper.succeed();
    }

    /** All it holds and where it is aimed survive a save, and it spills what it holds when it breaks. */
    @GameTest(template = "empty")
    public static void aLauncherKeepsItsState(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        ProbeLauncherBlockEntity launcher = place(helper, at);
        var level = helper.getLevel();
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get(), 5));
        launcher.coils().setStackInSlot(2, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        launcher.energy().receiveEnergy(777, false);
        launcher.setTarget(new BlockPos(100, 64, -200));
        CompoundTag saved = launcher.saveWithoutMetadata(level.registryAccess());
        launcher.payload().setStackInSlot(0, ItemStack.EMPTY);
        launcher.casings().setStackInSlot(0, ItemStack.EMPTY);
        launcher.coils().setStackInSlot(2, ItemStack.EMPTY);
        launcher.setTarget(null);
        launcher.loadWithComponents(saved, level.registryAccess());
        helper.assertTrue(launcher.payload().getStackInSlot(0).is(ModItems.DRONE_SHELL.get()) && launcher.casings().getStackInSlot(0).getCount() == 5 && launcher.coilCount() == 1, "it lost what it held");
        helper.assertTrue(launcher.storedEnergy() == 777, "energy came back as " + launcher.storedEnergy());
        helper.assertTrue(new BlockPos(100, 64, -200).equals(launcher.target()), "the target came back as " + launcher.target());
        var world = helper.absolutePos(at);
        level.destroyBlock(world, false);
        int spilled = level.getEntitiesOfClass(ItemEntity.class, new AABB(world).inflate(2.0)).stream().mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(spilled == 7, "it spilled " + spilled);
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    /** A shift-click finds the right slot, and adding to a stack still marks the launcher to be saved. */
    @GameTest(template = "empty")
    public static void aShiftClickSortsWhatGoesIntoALauncher(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        var player = TestPlayers.join(helper);
        var menu = (ProbeMenu) launcher.createMenu(1, player.getInventory(), player);
        int firstPack = menu.slots.size() - 36;
        player.getInventory().setItem(9, new ItemStack(ModItems.PROBE_CASING.get(), 4));
        player.getInventory().setItem(10, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        player.getInventory().setItem(11, new ItemStack(ModItems.RELAY.get()));
        player.getInventory().setItem(12, new ItemStack(Items.DIRT));
        for (int slot = firstPack; slot < firstPack + 4; slot++) {
            menu.quickMoveStack(player, slot);
        }
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 4, "the casings went to " + launcher.casings().getStackInSlot(0));
        helper.assertTrue(launcher.coilCount() == 1, launcher.coilCount() + " coils went in");
        helper.assertTrue(launcher.payload().getStackInSlot(0).is(ModItems.RELAY.get()), "the payload is " + launcher.payload().getStackInSlot(0));
        helper.assertTrue(player.getInventory().getItem(12).is(Items.DIRT), "the dirt left the pack");
        var chunk = helper.getLevel().getChunkAt(launcher.getBlockPos());
        player.getInventory().setItem(13, new ItemStack(ModItems.PROBE_CASING.get(), 3));
        chunk.setUnsaved(false);
        menu.quickMoveStack(player, firstPack + 4);
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 7, "the slot holds " + launcher.casings().getStackInSlot(0));
        helper.assertTrue(chunk.isUnsaved(), "casings added to a stack went in unsaved");
        helper.succeed();
    }

    /** Forge Energy goes in up to its buffer, and funnels reach its payload and casings but not its coils. */
    @GameTest(template = "empty")
    public static void aLauncherTakesPowerAndItems(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        ProbeLauncherBlockEntity launcher = place(helper, at);
        var level = helper.getLevel();
        var world = helper.absolutePos(at);
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, world, null);
        helper.assertTrue(energy != null && energy.receiveEnergy(Integer.MAX_VALUE, false) == launcher.energyCapacity(), "it took " + launcher.storedEnergy());
        helper.assertTrue(energy.extractEnergy(100, false) == 0, "energy came back out");
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, world, null);
        helper.assertTrue(items != null && items.getSlots() == 2, "a funnel sees " + (items == null ? 0 : items.getSlots()) + " slots");
        helper.succeed();
    }
}
