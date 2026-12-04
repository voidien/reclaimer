package com.voidreclaimer.gametest;

import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Extensibility rule 9 for a block whose slots are NeoForge item handlers, each saved as its handler saves it ({@code Size}, and
 * {@code Items} with an int {@code Slot} on each stack) under a key of its own (n1201a-x-machine-unread): a saved stack it can't read whole
 * is kept as saved, written back after the handler's own stacks, never sent to a client, carried by the block's own item when it breaks
 * and kept again when that item is set down; what it kept and can read now drops with its slots.
 */
public final class KeptHandlerChecks {
    private static final List<String> UNREAD = List.of("gone_mod:part", "minecraft:iron_pickaxe");

    private KeptHandlerChecks() {
    }

    /** One of a block's item handlers: the key it is saved under, and the handler. */
    public record Slots(String key, Function<BlockEntity, ItemStackHandler> of) {
    }

    /**
     * Each of {@code slots} saved with a stick in its first slot, and a gone mod's item and an iron pickaxe with a gone mod's component in its
     * last: loaded, the stick is read and the other two are kept as saved; saved, they are written back whole after the stick, with their
     * slot, and a client is sent neither; an apple put into their slot keeps it through a save and a load; {@code debug unreadable} lists
     * them, a list a handler. Broken by a player, the block's item carries them, a list a handler; set down from that item, the block keeps
     * them again, and broken by the world its item carries them again. Saved full, with a diamond that has no room, broken it drops every
     * stick and the diamond and its item carries the gone parts; emptied first (as Sable empties a block it copied into a ship), it drops none
     * of them and its item carries nothing. With {@code sendsSlots}, a client is sent the stick in each handler (only the kept stacks are
     * left out of what it is sent); without, a client is sent no slots at all.
     */
    public static void check(GameTestHelper helper, BlockPos pos, BlockState state, boolean sendsSlots, List<Slots> slots) {
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HolderLookup.Provider registries = level.registryAccess();
            place(level, pos, state);
            BlockEntity be = level.getBlockEntity(pos);
            CompoundTag saved = new CompoundTag();
            for (Slots handler : slots) {
                int last = handler.of().apply(be).getSlots() - 1;
                ListTag items = new ListTag();
                items.add(entry(new ItemStack(Items.STICK).save(registries), 0));
                items.add(entry(KeptItemsGameTests.gone("gone_mod:part"), last));
                items.add(entry(KeptItemsGameTests.goneComponent("minecraft:iron_pickaxe"), last));
                saved.put(handler.key(), handlerTag(items, last + 1));
            }
            be.loadCustomOnly(saved, registries);
            helper.assertTrue(com.voidreclaimer.registry.KeepsUnread.keepsAny(be), "keeping what it can't read, the block counts as keeping none");
            for (Slots handler : slots) {
                ItemStackHandler read = handler.of().apply(be);
                int last = read.getSlots() - 1;
                helper.assertTrue(read.getStackInSlot(0).is(Items.STICK) && (last == 0 || read.getStackInSlot(last).isEmpty()),
                        handler.key() + " read as " + describe(read));
            }
            CompoundTag written = be.saveCustomOnly(registries);
            for (Slots handler : slots) {
                int size = handler.of().apply(be).getSlots();
                CompoundTag tag = written.getCompound(handler.key());
                ListTag items = tag.getList(SavedStacks.ITEMS, Tag.TAG_COMPOUND);
                helper.assertTrue(KeptItemsGameTests.ids(items, entry -> entry).equals(List.of("minecraft:stick", "gone_mod:part", "minecraft:iron_pickaxe"))
                        && tag.getInt("Size") == size, handler.key() + " was written back as " + tag);
                helper.assertTrue(items.getCompound(2).getCompound("components").contains("gone_mod:affix") && items.getCompound(1).getInt("Slot") == size - 1
                        && items.getCompound(2).getInt("Slot") == size - 1, "what " + handler.key() + " can't read wasn't kept whole, as saved: " + tag);
            }
            CompoundTag update = be.getUpdateTag(registries);
            String sent = update.toString();
            helper.assertTrue(!sent.contains("gone_mod"), "a client was sent what the block keeps: " + sent);
            for (Slots handler : slots) {
                List<String> shown = KeptItemsGameTests.ids(update.getCompound(handler.key()).getList(SavedStacks.ITEMS, Tag.TAG_COMPOUND), entry -> entry);
                helper.assertTrue(shown.equals(sendsSlots ? List.of("minecraft:stick") : List.of()), "a client was sent " + handler.key() + " as " + shown);
            }
            var lists = com.voidreclaimer.debug.DebugUnreadable.read(level, pos);
            helper.assertTrue(lists != null && lists.stream().map(com.voidreclaimer.debug.DebugUnreadable.Read::key).toList().equals(keys(slots))
                    && lists.stream().allMatch(list -> list.entries().size() == 2), "debug unreadable read the block as " + lists);

            for (Slots handler : slots) {
                ItemStackHandler read = handler.of().apply(be);
                if (read.getSlots() > 1) {
                    read.setStackInSlot(read.getSlots() - 1, new ItemStack(Items.APPLE));
                }
            }
            be.loadCustomOnly(be.saveCustomOnly(registries), registries);
            CompoundTag twice = be.saveCustomOnly(registries);
            for (Slots handler : slots) {
                ItemStackHandler read = handler.of().apply(be);
                List<String> expected = read.getSlots() > 1 ? List.of("minecraft:stick", "minecraft:apple", "gone_mod:part", "minecraft:iron_pickaxe")
                        : List.of("minecraft:stick", "gone_mod:part", "minecraft:iron_pickaxe");
                List<String> ids = KeptItemsGameTests.ids(twice.getCompound(handler.key()).getList(SavedStacks.ITEMS, Tag.TAG_COMPOUND), entry -> entry);
                helper.assertTrue(ids.equals(expected) && (read.getSlots() == 1 || read.getStackInSlot(read.getSlots() - 1).is(Items.APPLE)),
                        "saved and loaded again, " + handler.key() + " left " + ids);
            }

            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            helper.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "the player did not break the block");
            TestPlayers.remove(player);
            ItemStack item = own(helper, level, pos, state, slots, "broken by a player");
            dropped(level, pos).forEach(Entity::discard);
            level.setBlock(pos, state, 3);
            level.getBlockEntity(pos).applyComponentsFromItemStack(item);
            CompoundTag setDown = level.getBlockEntity(pos).saveCustomOnly(registries);
            for (Slots handler : slots) {
                List<String> ids = KeptItemsGameTests.ids(setDown.getCompound(handler.key()).getList(SavedStacks.ITEMS, Tag.TAG_COMPOUND), entry -> entry);
                helper.assertTrue(ids.equals(UNREAD), "set down, " + handler.key() + " keeps " + ids + ", not " + UNREAD);
            }
            level.destroyBlock(pos, true);
            own(helper, level, pos, state, slots, "broken again by the world");
            dropped(level, pos).forEach(Entity::discard);

            brokenFull(helper, level, pos, state, slots);
            helper.succeed();
        });
    }

    /**
     * Saved full, with a diamond that has no room: broken, it drops it all; emptied first, none of it, and its item carries nothing. A block
     * that can't be emptied ({@code Clearable}) is only broken full.
     */
    private static void brokenFull(GameTestHelper helper, ServerLevel level, BlockPos pos, BlockState state, List<Slots> slots) {
        HolderLookup.Provider registries = level.registryAccess();
        for (boolean emptied : new boolean[] {false, true}) {
            place(level, pos, state);
            BlockEntity be = level.getBlockEntity(pos);
            if (emptied && !(be instanceof net.minecraft.world.Clearable)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, pos).forEach(Entity::discard);
                continue;
            }
            CompoundTag full = new CompoundTag();
            int sticks = 0;
            for (Slots handler : slots) {
                int size = handler.of().apply(be).getSlots();
                ListTag items = new ListTag();
                for (int slot = 0; slot < size; slot++) {
                    items.add(entry(new ItemStack(Items.STICK).save(registries), slot));
                }
                if (full.isEmpty()) {
                    items.add(entry(new ItemStack(Items.DIAMOND).save(registries), 0));
                }
                items.add(entry(KeptItemsGameTests.gone("gone_mod:part"), 0));
                full.put(handler.key(), handlerTag(items, size));
                sticks += size;
            }
            be.loadCustomOnly(full, registries);
            if (emptied) {
                ((net.minecraft.world.Clearable) be).clearContent();
            }
            level.destroyBlock(pos, true);
            List<ItemEntity> dropped = dropped(level, pos);
            int droppedSticks = count(dropped, Items.STICK);
            int diamonds = count(dropped, Items.DIAMOND);
            helper.assertTrue(emptied ? droppedSticks == 0 && diamonds == 0 : droppedSticks == sticks && diamonds == 1,
                    (emptied ? "emptied first, " : "saved full, ") + "the broken block dropped " + droppedSticks + " sticks and " + diamonds + " diamonds");
            List<ItemStack> own = dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
            int carried = own.stream().mapToInt(SavedStacks::carriedUnread).sum();
            helper.assertTrue(own.size() == 1 && carried == (emptied ? 0 : slots.size()), (emptied ? "emptied first, " : "saved full, ")
                    + "the broken block's own item (" + own.size() + ") carries " + carried + " of " + slots.size() + " it can't read");
            dropped.forEach(Entity::discard);
        }
    }

    /** The broken block's one item, which must carry, for each of {@code slots} under its key, the two stacks it can't read, and nothing else. */
    private static ItemStack own(GameTestHelper helper, ServerLevel level, BlockPos pos, BlockState state, List<Slots> slots, String how) {
        List<ItemStack> own = dropped(level, pos).stream().map(ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
        helper.assertTrue(own.size() == 1, how + ", the block dropped " + own.size() + " of its own items");
        var carried = own.get(0).get(ModDataComponents.KEPT_UNREAD.get());
        CompoundTag tag = carried == null ? new CompoundTag() : carried.copyTag();
        boolean each = tag.getAllKeys().equals(new java.util.HashSet<>(keys(slots))) && slots.stream().allMatch(handler ->
                KeptItemsGameTests.ids(tag.getList(handler.key(), Tag.TAG_COMPOUND), entry -> entry).equals(UNREAD));
        helper.assertTrue(each && SavedStacks.carriedUnread(own.get(0)) == UNREAD.size() * slots.size(), how + ", its item carries " + tag);
        return own.get(0);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        dropped(level, pos).forEach(Entity::discard);
        level.setBlock(pos, state, 3);
    }

    private static List<String> keys(List<Slots> slots) {
        return slots.stream().map(Slots::key).toList();
    }

    /** A handler's save as NeoForge writes it. */
    private static CompoundTag handlerTag(ListTag items, int size) {
        CompoundTag tag = new CompoundTag();
        tag.put(SavedStacks.ITEMS, items);
        tag.putInt("Size", size);
        return tag;
    }

    /** A saved stack in {@code slot}, as an item handler saves it (an int slot). */
    private static CompoundTag entry(Tag item, int slot) {
        CompoundTag entry = ((CompoundTag) item).copy();
        entry.putInt("Slot", slot);
        return entry;
    }

    private static String describe(ItemStackHandler handler) {
        List<String> shown = new ArrayList<>();
        for (int slot = 0; slot < Math.min(5, handler.getSlots()); slot++) {
            shown.add(handler.getStackInSlot(slot).toString());
        }
        return shown.toString();
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
    }

    private static int count(List<ItemEntity> dropped, net.minecraft.world.item.Item item) {
        return dropped.stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }
}
