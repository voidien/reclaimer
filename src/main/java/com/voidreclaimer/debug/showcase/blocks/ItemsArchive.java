package com.voidreclaimer.debug.showcase.blocks;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModCreativeTabs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Chests holding one of every item in our namespace: first the creative tab's items in its order, then any item the tab leaves out, in the
 * order they were registered. Each chest's projector says which items it holds.
 */
final class ItemsArchive implements Exhibit {
    private static final int SLOTS = 27;

    @Override
    public String id() {
        return "items_archive";
    }

    @Override
    public Wing wing() {
        return Wing.BLOCKS;
    }

    @Override
    public int slot() {
        return 7;
    }

    @Override
    public Footprint bounds() {
        return Pedestals.footprint(chests(registered().size()));
    }

    @Override
    public List<String> label() {
        return List.of("One of every item in the mod, in chests,",
                "in creative tab order; items the tab leaves",
                "out come last. Each chest's holo says what",
                "it holds, first to last.");
    }

    @Override
    public void plan(Site site, Plan plan) {
        pedestals(ordered(site.level())).plan(site, plan);
    }

    @Override
    public List<String> check(Site site) {
        Pedestals pedestals = pedestals(ordered(site.level()));
        List<String> problems = new ArrayList<>(pedestals.check(site));
        Set<Item> found = new HashSet<>();
        for (int i = 0; i < pedestals.pieces().size(); i++) {
            if (site.level().getBlockEntity(site.at(pedestals.place(i))) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    found.add(chest.getItem(slot).getItem());
                }
            }
        }
        List<String> missing = registered().stream().filter(item -> !found.contains(item)).map(item -> BuiltInRegistries.ITEM.getKey(item).getPath()).toList();
        if (!missing.isEmpty()) {
            problems.add("the archive lacks " + missing);
        }
        return problems;
    }

    private static int chests(int items) {
        return Math.max(1, (items + SLOTS - 1) / SLOTS);
    }

    /** Every item of ours, in the order the registry has them. */
    private static List<Item> registered() {
        return BuiltInRegistries.ITEM.stream().filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
    }

    /** Every item of ours, the creative tab's first in its order. */
    private static List<Item> ordered(ServerLevel level) {
        Set<Item> items = new LinkedHashSet<>();
        CreativeModeTab tab = ModCreativeTabs.MAIN.get();
        // The tab's contents as a player with no cheats sees them; this only swaps in a fresh copy of what the tab holds.
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
        for (ItemStack stack : tab.getDisplayItems()) {
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(VoidReclaimer.MOD_ID)) {
                items.add(stack.getItem());
            }
        }
        items.addAll(registered());
        return List.copyOf(items);
    }

    @Override
    public Optional<String> what(Site site, BlockPos at) {
        return pedestals(ordered(site.level())).what(site, at);
    }

    private static Pedestals pedestals(List<Item> items) {
        List<Pedestals.Piece> pieces = new ArrayList<>();
        for (int first = 0, n = 1; first < items.size(); first += SLOTS, n++) {
            List<Item> held = items.subList(first, Math.min(items.size(), first + SLOTS));
            String name = "Chest " + n + ": " + new ItemStack(held.get(0)).getHoverName().getString() + " to "
                    + new ItemStack(held.get(held.size() - 1)).getHoverName().getString();
            pieces.add(new Pedestals.Piece(name, Pedestals.Kind.BLOCK, Blocks.CHEST.defaultBlockState(), List.of(BlockPos.ZERO), new Holds(held)));
        }
        return new Pedestals(pieces, 1);
    }

    /** A chest's share of the items, one each. */
    private record Holds(List<Item> items) implements Pedestals.Fill {
        @Override
        public void fill(ServerLevel level, BlockPos at) {
            if (level.getBlockEntity(at) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < items.size(); slot++) {
                    chest.setItem(slot, new ItemStack(items.get(slot)));
                }
            }
        }

        @Nullable
        @Override
        public String problem(ServerLevel level, BlockPos at) {
            if (!(level.getBlockEntity(at) instanceof ChestBlockEntity chest)) {
                return "no chest at " + at.toShortString();
            }
            for (int slot = 0; slot < items.size(); slot++) {
                if (!chest.getItem(slot).is(items.get(slot))) {
                    return "slot " + slot + " holds " + chest.getItem(slot) + ", not " + items.get(slot);
                }
            }
            return null;
        }
    }
}
