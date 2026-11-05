package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * One of every body section and module the mod registers, found by their data components ({@link Parts}) so a new part is in the locker
 * without anyone listing it: sections in the front row of chests, modules behind, each in tier order. The Body Blueprint is in the chest.
 */
final class PartsLockerExhibit extends BodiesExhibit {
    private static final int CHEST_SLOTS = 27;
    private static final int SECTION_Z = -1;
    private static final int MODULE_Z = 4;
    /** Chests are two apart, so neighbours never join into a double chest. */
    static final int CHEST_GAP = 2;
    /** The most chests in one row before the next row starts, behind it. */
    static final int PER_ROW = 9;

    PartsLockerExhibit() {
        super("parts_locker", 9);
    }

    /** Every section item, lowest tier first. */
    static List<ItemStack> sections() {
        List<ItemStack> all = new ArrayList<>();
        for (Item item : ours()) {
            ItemStack stack = new ItemStack(item);
            if (Parts.section(stack) != null) {
                all.add(stack);
            }
        }
        all.sort(Comparator.comparingInt((ItemStack stack) -> Parts.section(stack).tier()));
        return all;
    }

    /** Every module item, by kind and then tier. */
    static List<ItemStack> modules() {
        List<ItemStack> all = new ArrayList<>();
        for (Item item : ours()) {
            ItemStack stack = new ItemStack(item);
            if (Parts.section(stack) == null && Parts.module(stack) != null) {
                all.add(stack);
            }
        }
        all.sort(Comparator.comparing((ItemStack stack) -> Parts.module(stack).kind()).thenComparingInt(stack -> Parts.module(stack).tier()));
        return all;
    }

    /** Our items in id order, so the locker is laid out the same every build. */
    private static List<Item> ours() {
        return BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(VoidReclaimer.MOD_ID)).sorted()
                .map(BuiltInRegistries.ITEM::get).toList();
    }

    /** How many chests {@code stacks} take. */
    static int chests(int stacks) {
        return (stacks + CHEST_SLOTS - 1) / CHEST_SLOTS;
    }

    /** Where the {@code i}th of {@code count} chests of a row starting at {@code z} stands: centred along x, {@link #PER_ROW} to a row. */
    static BlockPos chestAt(int i, int count, int z) {
        int row = i / PER_ROW;
        int inRow = Math.min(PER_ROW, count - row * PER_ROW);
        int first = -(inRow - 1) * CHEST_GAP / 2;
        return new BlockPos(first + i % PER_ROW * CHEST_GAP, 0, z + row * CHEST_GAP);
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-14, -2, -10, 13, 8, 11);
    }

    @Override
    public List<String> label() {
        return List.of("Parts locker: one of every body section (front",
                "chests) and module (back chests), by tier.",
                "Fit them in your inventory's Body tab, or its",
                "3D assembly view. A section needs a core of",
                "its tier; a module needs a free mount of its",
                "kind. The Body Blueprint (chest) saves your",
                "body, and builds it again from your parts.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.BODY_BLUEPRINT.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(12, 10);
        plan.then("fill the parts locker", at -> {
            fill(at, sections(), SECTION_Z, "Sections");
            fill(at, modules(), MODULE_Z, "Modules");
        });
    }

    private static void fill(Site site, List<ItemStack> stacks, int z, String title) {
        int count = chests(stacks.size());
        for (int i = 0; i < count; i++) {
            BlockPos place = site.at(chestAt(i, count, z));
            site.level().setBlock(place, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            Container chest = (Container) site.level().getBlockEntity(place);
            List<ItemStack> part = stacks.subList(i * CHEST_SLOTS, Math.min(stacks.size(), (i + 1) * CHEST_SLOTS));
            for (int slot = 0; slot < part.size(); slot++) {
                chest.setItem(slot, part.get(slot).copy());
            }
        }
        BlockPos first = chestAt(0, count, z);
        var holo = Labels.projector(site, site.at(first.offset(-3, 0, 0)));
        holo.setLines(List.of(title));
        holo.setBillboard(true);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        check(site, sections(), SECTION_Z, "section", problems);
        check(site, modules(), MODULE_Z, "module", problems);
        return problems;
    }

    private static void check(Site site, List<ItemStack> stacks, int z, String what, List<String> problems) {
        if (stacks.isEmpty()) {
            problems.add("no " + what + " items found");
        }
        List<Item> held = new ArrayList<>();
        int count = chests(stacks.size());
        for (int i = 0; i < count; i++) {
            if (site.level().getBlockEntity(site.at(chestAt(i, count, z))) instanceof Container chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    held.add(chest.getItem(slot).getItem());
                }
            } else {
                problems.add("no " + what + " chest at " + site.at(chestAt(i, count, z)).toShortString());
            }
        }
        List<String> missing = stacks.stream().map(ItemStack::getItem).filter(item -> !held.contains(item)).map(item -> BuiltInRegistries.ITEM.getKey(item).getPath()).toList();
        if (!missing.isEmpty()) {
            problems.add("the " + what + " chests lack " + missing);
        }
    }
}
