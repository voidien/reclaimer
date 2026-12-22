package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.storage.StorageLabel;
import com.voidreclaimer.machine.MachineGoggles;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * {@code /void_reclaimer fabricator sort <pos> <item>} (n1222z-idea-fabricator-sort, the owner's answer of 2026-12-22): the container one of an
 * item would go into, and why, then every container the Fabricator reaches in the order it is asked. Read only, and asked of the very
 * {@link StoragePut} a real put goes through, so the two cannot differ.
 */
public final class FabricatorSort {
    private FabricatorSort() {}

    public static List<String> lines(ServerLevel level, FabricatorBlockEntity fabricator, ItemStack stack) {
        ItemStack one = stack.copyWithCount(1);
        StoragePut storage = new StoragePut(level, fabricator.getBlockPos());
        List<StoragePut.Look> looks = storage.look(one);
        List<String> lines = new ArrayList<>();
        lines.add("1 " + one.getHoverName().getString() + ": " + looks.stream().filter(look -> look.answer() == StoragePut.Answer.TAKES).findFirst()
                .map(look -> "goes into " + place(level, look) + ", " + rule(look)).orElseGet(() -> "goes nowhere. " + storage.why().line(one).getString()));
        if (!Config.FABRICATOR_STORAGE.get()) {
            lines.add("Storage links are off (fabricator.storageLinks)");
        }
        if (!Config.FABRICATOR_SORT_STORAGE.get()) {
            lines.add("Sorting is off (fabricator.sortStorage), so no label is read");
        }
        if (fabricator.outputTo() != OutputTo.STORAGE) {
            lines.add("Its own output goes to its slots, so only what a player puts away is sorted");
        }
        lines.add("Containers: " + looks.size() + ", in the order they are asked");
        for (int i = 0; i < looks.size(); i++) {
            StoragePut.Look look = looks.get(i);
            lines.add("  " + (i + 1) + ". " + place(level, look) + (look.acrossClamp() ? ", across a Docking Clamp" : "") + labels(look.labels())
                    + ": " + (look.rule() == null ? never(look) : rule(look) + ": " + answer(look.answer())));
        }
        return lines;
    }

    private static String place(ServerLevel level, StoragePut.Look look) {
        BlockPos at = look.container().at();
        return level.getBlockState(at).getBlock().getName().getString() + " at " + at.toShortString();
    }

    /** What each label says it is for, in the words of its goggles; one that has none is named by its block. */
    private static String labels(StorageLabels labels) {
        return labels.labels().stream().map(label -> ", label [" + label(label) + "]").collect(Collectors.joining());
    }

    private static String label(StorageLabel label) {
        if (label instanceof MachineGoggles.Readout readout) {
            List<Component> says = new ArrayList<>();
            readout.addMachineLines(says);
            return says.stream().map(line -> line.getString().strip()).collect(Collectors.joining("; "));
        }
        return label instanceof BlockEntity block ? block.getBlockState().getBlock().getName().getString() : label.getClass().getSimpleName();
    }

    private static String rule(StoragePut.Look look) {
        return switch (look.rule()) {
            case LABEL -> "its label is for it";
            case HOLDS -> "it holds some already";
            case OVERFLOW -> "its overflow label takes it";
            case EMPTY -> "it is empty and has no label";
            case ANY -> "no label sorts here, so any with room will do";
        };
    }

    private static String never(StoragePut.Look look) {
        return look.labels().any() ? "never asked, its label is not for it and it holds none" : "never asked, it has no label and holds only other items";
    }

    private static String answer(StoragePut.Answer answer) {
        return switch (answer) {
            case TAKES -> "takes it";
            case FULL -> "full";
            case WILL_NOT -> "has a free slot but does not take this item";
            case SPARE -> "asked only when those above are full";
            case NEVER -> "never asked";
        };
    }
}
