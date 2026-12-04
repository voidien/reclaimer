package com.voidreclaimer.gametest;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * An item-count fuzzer for menus (the reviewer's idea, p1116-debug-batch): random clicks of every kind a survival player can make (pick
 * up, a right-click's half, shift-click, a number key or the off hand, throw one or a stack, a double-click, a drag) and the menu's
 * buttons, each checked at once against the items in the block, the player's inventory, the cursor and the items thrown into the world:
 * none may be made or lost. Seeded, so a failure can be run again.
 */
public final class MenuFuzz {
    /** How far from the player thrown items are counted, in blocks. */
    private static final double THROWN = 16.0;
    /** How many of the last clicks a failure names. */
    private static final int REMEMBERED = 6;

    private MenuFuzz() {}

    /**
     * Fires {@code clicks} random clicks from {@code seed} at {@code player}'s open {@code menu}, the block's items in {@code block}, and
     * buttons 0 to {@code buttons} - 1 now and then. Null when every count held; otherwise which click changed which items, with the
     * clicks before it.
     */
    @Nullable
    public static String fuzz(ServerPlayer player, AbstractContainerMenu menu, IItemHandler block, int clicks, long seed, int buttons) {
        Random random = new Random(seed);
        Map<Item, Integer> before = count(player, menu, block);
        Deque<String> last = new ArrayDeque<>();
        for (int i = 0; i < clicks; i++) {
            String done = click(player, menu, random, buttons);
            menu.broadcastChanges();
            last.addLast(done);
            while (last.size() > REMEMBERED) {
                last.pollFirst();
            }
            Map<Item, Integer> now = count(player, menu, block);
            if (!now.equals(before)) {
                return String.format("click %d of %d (seed %d) changed the items: %s; the clicks up to it: %s", i + 1, clicks, seed, difference(before, now), last);
            }
        }
        return null;
    }

    /** One random click or button, and what it was. */
    private static String click(ServerPlayer player, AbstractContainerMenu menu, Random random, int buttons) {
        int slots = menu.slots.size();
        int slot = random.nextInt(slots);
        int kind = random.nextInt(16);
        if (kind < 5) {
            int button = random.nextInt(2);
            // Now and then outside the window: what the cursor holds is thrown.
            int at = random.nextInt(10) == 0 ? AbstractContainerMenu.SLOT_CLICKED_OUTSIDE : slot;
            menu.clicked(at, button, ClickType.PICKUP, player);
            return "pick up " + at + (button == 0 ? "" : " (right)");
        } else if (kind < 8) {
            menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
            return "shift-click " + slot;
        } else if (kind < 10) {
            // A number key's hotbar slot, or 40 for the off hand.
            int key = random.nextInt(5) == 0 ? 40 : random.nextInt(9);
            menu.clicked(slot, key, ClickType.SWAP, player);
            return "swap " + slot + " with " + key;
        } else if (kind < 11) {
            int button = random.nextInt(2);
            menu.clicked(slot, button, ClickType.THROW, player);
            return "throw " + (button == 0 ? "one" : "the stack") + " from " + slot;
        } else if (kind < 12) {
            menu.clicked(slot, 0, ClickType.PICKUP_ALL, player);
            return "double-click " + slot;
        } else if (kind < 14) {
            // A drag across a few slots, split evenly or one each.
            int type = random.nextInt(2);
            menu.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, type), ClickType.QUICK_CRAFT, player);
            StringBuilder across = new StringBuilder();
            for (int j = 1 + random.nextInt(4); j > 0; j--) {
                int over = random.nextInt(slots);
                menu.clicked(over, AbstractContainerMenu.getQuickcraftMask(1, type), ClickType.QUICK_CRAFT, player);
                across.append(' ').append(over);
            }
            menu.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, type), ClickType.QUICK_CRAFT, player);
            return "drag" + (type == 0 ? " (split)" : " (one each)") + " over" + across;
        } else {
            int id = buttons <= 0 ? 0 : random.nextInt(buttons + 2);
            boolean took = menu.clickMenuButton(player, id);
            return "button " + id + (took ? "" : " (refused)");
        }
    }

    /** Every item in the block, the player's inventory, the cursor and thrown near the player, by kind. */
    public static Map<Item, Integer> count(ServerPlayer player, AbstractContainerMenu menu, IItemHandler block) {
        Map<Item, Integer> counts = new HashMap<>();
        for (int i = 0; i < block.getSlots(); i++) {
            add(counts, block.getStackInSlot(i));
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            add(counts, inventory.getItem(i));
        }
        add(counts, menu.getCarried());
        for (ItemEntity thrown : player.level().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(THROWN))) {
            if (!thrown.isRemoved()) {
                add(counts, thrown.getItem());
            }
        }
        return counts;
    }

    private static void add(Map<Item, Integer> counts, ItemStack stack) {
        if (!stack.isEmpty()) {
            counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
    }

    private static String difference(Map<Item, Integer> before, Map<Item, Integer> now) {
        StringBuilder out = new StringBuilder();
        java.util.Set<Item> all = new java.util.HashSet<>(before.keySet());
        all.addAll(now.keySet());
        for (Item item : all) {
            int was = before.getOrDefault(item, 0);
            int is = now.getOrDefault(item, 0);
            if (was != is) {
                out.append(BuiltInRegistries.ITEM.getKey(item)).append(' ').append(was).append(" -> ").append(is).append("; ");
            }
        }
        return out.toString();
    }
}
