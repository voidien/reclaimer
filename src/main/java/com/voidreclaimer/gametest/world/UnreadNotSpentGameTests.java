package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.replicator.RecipeInputs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * An item that carries stacks its block kept and could not read (L134) is never spent as an ingredient, as a print never pays with one: not
 * by the Replicator, not by the Fabricator, not as a probe's payload, and a block that keeps such stacks is never taken apart for its dust
 * (the owner's answer of 2026-11-28, {@code n1128q-ingredient-carrying}). Each would lose what it carries.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnreadNotSpentGameTests {
    private UnreadNotSpentGameTests() {}

    /** {@code plain} carrying one gone mod's item, as a broken block's item carries it. */
    static ItemStack carrying(ItemStack plain) {
        ListTag items = new ListTag();
        items.add(KeptItemsGameTests.gone("gone_mod:part"));
        CompoundTag carried = new CompoundTag();
        carried.put(SavedStacks.ITEMS, items);
        ItemStack stack = plain.copy();
        stack.set(ModDataComponents.KEPT_UNREAD.get(), CustomData.of(carried));
        return stack;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anItemCarryingWhatItCantReadIsNeverSpentNorFired(GameTestHelper helper) {
        BlockPos pos = new BlockPos(471_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ItemStack plain = new ItemStack(ModItems.RELAY.get());
            ItemStack carrying = carrying(plain);
            helper.assertTrue(SavedStacks.carriesUnread(carrying) && !SavedStacks.carriesUnread(plain), "the test's relay carries nothing");
            List<SizedIngredient> relay = List.of(SizedIngredient.of(ModItems.RELAY.get(), 1));

            // The Replicator (and a Fabricator's tree of recipes, which pays the same way) passes it by for a plain one.
            helper.assertTrue(RecipeInputs.plan(new ArrayList<>(List.of(carrying.copy())), relay) == null,
                    "the Replicator would spend a relay carrying what it kept");
            RecipeInputs.Plan plan = RecipeInputs.plan(new ArrayList<>(List.of(carrying.copy(), plain.copy())), relay);
            helper.assertTrue(plan != null && plan.slots().equals(Map.of(1, 1)), "the Replicator pays a relay from " + (plan == null ? "nothing" : plan.slots()));
            helper.assertTrue(RecipeInputs.held(List.of(carrying.copy(), plain.copy()), relay.get(0)) == 1, "the Replicator counts the carrying relay as held");

            // The Fabricator, for every recipe it runs.
            helper.assertTrue(!Fabricator.usable(carrying) && Fabricator.usable(plain), "the Fabricator would use a carrying relay: " + Fabricator.usable(carrying));

            // A Probe Launcher's payload slot takes a plain relay only: one fired lands as a plain block.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            ProbeLauncherBlockEntity launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(pos);
            ItemStack left = launcher.payload().insertItem(0, carrying.copy(), false);
            helper.assertTrue(left.getCount() == 1 && launcher.payload().getStackInSlot(0).isEmpty(), "a launcher took a relay carrying what it kept");
            helper.assertTrue(launcher.payload().insertItem(0, plain.copy(), false).isEmpty(), "a launcher refused a plain relay");
            launcher.payload().setStackInSlot(0, ItemStack.EMPTY);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            dropped(level, pos).forEach(Entity::discard);
            helper.succeed();
        });
    }

    /**
     * The Salvage Tool passes by a Relic Locker that keeps a stack it can't read: it breaks as any block, its item carrying the stack, and
     * gives no dust; one that keeps none is taken apart for its dust as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLockerThatKeepsWhatItCantReadIsNeverSalvaged(GameTestHelper helper) {
        BlockPos pos = new BlockPos(472_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.SALVAGE_TOOL.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

                // One that keeps none: salvaged, gone with no item of its own.
                level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
                helper.assertTrue(!com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(pos)), "an empty locker keeps something");
                player.gameMode.destroyBlock(pos);
                helper.assertTrue(level.getBlockState(pos).isAir() && count(dropped(level, pos), ModItems.RELIC_LOCKER.get()) == 0,
                        "a locker keeping nothing was not salvaged: " + level.getBlockState(pos) + ", dropped " + dropped(level, pos));
                dropped(level, pos).forEach(Entity::discard);

                // One that keeps a gone mod's item: broken whole, its item carrying it, and no dust for it.
                level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
                level.getBlockEntity(pos).loadCustomOnly(KeptItemsGameTests.plainSaved(registries), registries);
                helper.assertTrue(com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(pos)), "the locker keeps nothing it can't read");
                DustData before = player.getData(ModAttachments.DUST);
                helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player did not break the locker");
                List<ItemStack> own = dropped(level, pos).stream().map(ItemEntity::getItem).filter(stack -> stack.is(ModItems.RELIC_LOCKER.get())).toList();
                helper.assertTrue(own.size() == 1 && SavedStacks.carriedUnread(own.get(0)) == 2, "the locker came out as " + own);
                helper.assertTrue(player.getData(ModAttachments.DUST).equals(before), "breaking a locker that keeps what it can't read gave dust");
                dropped(level, pos).forEach(Entity::discard);

                // One set down from an item carrying only a key it has no list for (kept-unread-other-keys): kept in its components, so
                // broken whole too, its item carrying that key.
                level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
                net.minecraft.nbt.ListTag later = new net.minecraft.nbt.ListTag();
                later.add(KeptItemsGameTests.gone("gone_mod:plate"));
                net.minecraft.nbt.CompoundTag carried = new net.minecraft.nbt.CompoundTag();
                carried.put("kept_by_a_later_version", later);
                ItemStack given = new ItemStack(ModItems.RELIC_LOCKER.get());
                given.set(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(carried));
                level.getBlockEntity(pos).applyComponentsFromItemStack(given);
                helper.assertTrue(com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(pos)),
                        "a locker keeping only a key it has no list for keeps nothing, by keepsAny");
                helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player did not break the later version's locker");
                List<ItemStack> whole = dropped(level, pos).stream().map(ItemEntity::getItem).filter(stack -> stack.is(ModItems.RELIC_LOCKER.get())).toList();
                var carries = whole.size() == 1 ? whole.get(0).get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()) : null;
                helper.assertTrue(carries != null && carries.copyTag().contains("kept_by_a_later_version"),
                        "the locker keeping a later version's key came out as " + whole + ", carrying " + carries);
                dropped(level, pos).forEach(Entity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
    }

    private static int count(List<ItemEntity> dropped, net.minecraft.world.item.Item item) {
        return dropped.stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }
}
