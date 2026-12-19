package com.voidreclaimer.debug;

import com.voidreclaimer.station.BayCopy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug bay datacheck [ship]} (the copy-saved review's idea, built under the standing yes for read-only debug
 * commands): which block data a Repair Bay's copy of a vessel keeps (bay-copy-saved), and whether each would load if a repair put its block
 * back now. Each kept tag is loaded, as a repair loads it, into a block entity of its own made apart from the level and dropped: nothing is placed, marked or
 * saved. A kept tag that holds items is named, as a copy must never keep them (the owner's answer of 2026-12-19).
 */
public final class BayDataCheck {
    /** How many blocks a readout names in one list, and how many kinds of block it counts by name. */
    public static final int MOST_NAMED = 5;
    public static final int MOST_KINDS = 8;

    private BayDataCheck() {}

    /**
     * What a copy's kept data reads as now.
     *
     * @param copied   the blocks the copy holds
     * @param kept     how many of them keep block data
     * @param byBlock  the blocks keeping data, counted by block id
     * @param loads    how many kept tags load into their block's entity
     * @param wontLoad the places (and block ids) whose tag does not load
     * @param gone     how many keep data for a block of a mod that is gone
     * @param noEntity how many keep data for a block that has no block entity
     * @param items    the places (and block ids) whose kept data holds items
     */
    public record Check(int copied, int kept, Map<String, Integer> byBlock, int loads, List<String> wontLoad, int gone, int noEntity,
            List<String> items) {}

    /** Reads {@code copy}'s kept data in {@code level}'s registries. */
    public static Check check(ServerLevel level, BayCopy copy) {
        HolderGetter<Block> blocks = level.holderLookup(Registries.BLOCK);
        Map<String, Integer> byBlock = new TreeMap<>();
        List<String> wontLoad = new ArrayList<>();
        List<String> items = new ArrayList<>();
        int kept = 0;
        int loads = 0;
        int gone = 0;
        int noEntity = 0;
        for (int i = 0; i < copy.size(); i++) {
            CompoundTag tag = copy.data(i);
            if (tag == null) {
                continue;
            }
            kept++;
            CompoundTag stateTag = copy.state(i);
            String id = stateTag.getString("Name");
            byBlock.merge(id, 1, Integer::sum);
            String where = copy.place(i).toShortString() + " (" + id + ")";
            BlockState state;
            try {
                state = NbtUtils.readBlockState(blocks, stateTag);
            } catch (RuntimeException unreadable) {
                state = Blocks.AIR.defaultBlockState();
            }
            if (state.isAir()) {
                gone++;
                continue;
            }
            BlockEntity entity = state.getBlock() instanceof EntityBlock block ? block.newBlockEntity(copy.place(i), state) : null;
            if (entity == null) {
                noEntity++;
                continue;
            }
            // As a repair puts it back: the block's own entity, loaded with the kept tag (Create's placeSchematicBlock).
            try {
                entity.loadWithComponents(tag, level.registryAccess());
                loads++;
            } catch (RuntimeException unread) {
                wontLoad.add(where);
            }
            if (holdsItems(tag) || entity instanceof Container container && !container.isEmpty()) {
                items.add(where);
            }
        }
        return new Check(copy.size(), kept, byBlock, loads, wontLoad, gone, noEntity, items);
    }

    /** Whether a kept tag carries an inventory by the usual keys. */
    static boolean holdsItems(CompoundTag tag) {
        return tag.contains("Items") || tag.contains("Inventory") || tag.contains("Item");
    }

    /** The lines for a vessel called {@code name} whose copy's data reads as {@code check}. */
    public static List<String> lines(String name, Check check) {
        List<String> lines = new ArrayList<>();
        StringBuilder first = new StringBuilder("Copy of " + name + ": " + check.copied() + " blocks, " + check.kept() + " keep block data");
        if (check.kept() > 0) {
            first.append(": ");
            List<String> kinds = new ArrayList<>();
            check.byBlock().entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(MOST_KINDS)
                    .forEach(entry -> kinds.add(entry.getKey() + " " + entry.getValue()));
            first.append(String.join(", ", kinds));
            if (check.byBlock().size() > MOST_KINDS) {
                first.append(", and ").append(check.byBlock().size() - MOST_KINDS).append(" kinds more");
            }
        }
        lines.add(first.toString());
        if (check.kept() > 0) {
            lines.add("  " + check.loads() + " would load; " + check.wontLoad().size() + " would not" + named(check.wontLoad()) + "; "
                    + check.gone() + " of a mod that is gone (kept as saved); " + check.noEntity() + " for a block with no block entity.");
        }
        lines.add(check.items().isEmpty() ? "  None holds items (a copy never keeps them)."
                : "  " + check.items().size() + " hold items, which a copy must never keep" + named(check.items()) + ".");
        lines.add("  Nothing was placed, marked or saved.");
        return lines;
    }

    private static String named(List<String> places) {
        if (places.isEmpty()) {
            return "";
        }
        String some = String.join(", ", places.subList(0, Math.min(MOST_NAMED, places.size())));
        return ": " + some + (places.size() > MOST_NAMED ? " and " + (places.size() - MOST_NAMED) + " more" : "");
    }
}
