package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The blocks a wreck is made of. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelicBlockGameTests {
    private RelicBlockGameTests() {}

    /** A locker fills from its loot table the first time anything looks, and a funnel or a computer can reach it. */
    @GameTest(template = "empty")
    public static void aLockerFillsFromItsLootTable(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, ModBlocks.RELIC_LOCKER.get());
        BlockPos world = helper.absolutePos(at);
        RandomizableContainer.setBlockEntityLootTable(helper.getLevel(), helper.getLevel().getRandom(), world, BuiltInLootTables.SIMPLE_DUNGEON);
        var items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, world, null);
        helper.assertTrue(items != null, "a locker has no item handler");
        boolean filled = false;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            filled |= !items.getStackInSlot(slot).isEmpty();
        }
        helper.assertTrue(filled, "nothing came from the loot table");
        helper.succeed();
    }

    /** What's in a locker stays through a save, and spills when it breaks. */
    @GameTest(template = "empty")
    public static void aLockerKeepsWhatItHolds(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, ModBlocks.RELIC_LOCKER.get());
        BlockPos world = helper.absolutePos(at);
        var locker = (com.voidreclaimer.relic.RelicLockerBlockEntity) helper.getLevel().getBlockEntity(world);
        locker.setItem(3, new ItemStack(Items.IRON_INGOT, 5));
        CompoundTag saved = locker.saveWithoutMetadata(helper.getLevel().registryAccess());
        locker.setItem(3, ItemStack.EMPTY);
        locker.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(locker.getItem(3).is(Items.IRON_INGOT) && locker.getItem(3).getCount() == 5, "the save kept " + locker.getItem(3));
        helper.getLevel().destroyBlock(world, false);
        int spilled = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(world).inflate(2.0)).stream().mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(spilled == 5, "spilled " + spilled);
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.setBlock(at, Blocks.AIR);
        helper.succeed();
    }

    /** A core remembers its kind, even one no pack knows, and a Data Core's kind goes on the item. */
    @GameTest(template = "empty")
    public static void aCoreKeepsItsKind(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, ModBlocks.RELIC_CORE.get());
        var core = (RelicCoreBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at));
        ResourceLocation unknown = ResourceLocation.fromNamespaceAndPath("gone_mod", "some_kind");
        core.setKind(unknown);
        CompoundTag saved = core.saveWithoutMetadata(helper.getLevel().registryAccess());
        core.setKind(null);
        core.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(unknown.equals(core.kind()), "the save kept " + core.kind());
        ItemStack item = new ItemStack(ModItems.DATA_CORE.get());
        item.set(ModDataComponents.RELIC_KIND.get(), unknown);
        ItemStack back = ItemStack.parseOptional(helper.getLevel().registryAccess(), (CompoundTag) item.save(helper.getLevel().registryAccess()));
        helper.assertTrue(unknown.equals(back.get(ModDataComponents.RELIC_KIND.get())), "the item kept " + back.get(ModDataComponents.RELIC_KIND.get()));
        helper.succeed();
    }
}
