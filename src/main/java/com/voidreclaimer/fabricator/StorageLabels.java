package com.voidreclaimer.fabricator;

import com.voidreclaimer.api.storage.StorageLabel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The labels on one container ({@link StorageLabel}: our plate, or an addon's block), looked for on every face of every block it has, a double
 * chest's two halves and all of a vault. A blank one is left out, as it says nothing, and one in a chunk that is not loaded is not seen.
 */
record StorageLabels(List<StorageLabel> labels) {
    static final StorageLabels NONE = new StorageLabels(List.of());

    static StorageLabels of(Level level, StoredContainer container) {
        List<StorageLabel> labels = new ArrayList<>(0);
        for (BlockPos cell : container.cells()) {
            for (Direction side : Direction.values()) {
                BlockPos at = cell.relative(side);
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof StorageLabel label && label.labelledSide() == side.getOpposite() && !label.isBlank()) {
                    labels.add(label);
                }
            }
        }
        return labels.isEmpty() ? NONE : new StorageLabels(labels);
    }

    /** Whether the container has a label that says something. */
    boolean any() {
        return !labels.isEmpty();
    }

    /** Whether a label says the container is for {@code stack}; an overflow label never does. */
    boolean match(ItemStack stack) {
        return labels.stream().anyMatch(label -> !label.overflow() && label.matches(stack));
    }

    /** Whether an overflow label takes {@code stack}. */
    boolean takeOver(ItemStack stack) {
        return labels.stream().anyMatch(label -> label.overflow() && label.matches(stack));
    }
}
