package com.voidreclaimer.fabricator;

import com.voidreclaimer.api.storage.StorageLabel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;

/**
 * The labels on one container ({@link StorageLabel}: our plate, or an addon's block), looked for on every face of every block it has, a double
 * chest's two halves and all of a vault. A blank one is left out, as it says nothing, and one in a chunk that is not loaded is not seen.
 * An addon's label that throws is never let into a put half done, where items would be doubled or lost: what it was asked is a no ({@link #asks}).
 */
record StorageLabels(List<StorageLabel> labels) {
    static final StorageLabels NONE = new StorageLabels(List.of());

    /** The label classes whose failure was logged, each once: a label is asked every few ticks. */
    private static final Set<Class<?>> BROKEN = ConcurrentHashMap.newKeySet();

    static StorageLabels of(Level level, StoredContainer container) {
        List<StorageLabel> labels = new ArrayList<>(0);
        for (BlockPos cell : container.cells()) {
            for (Direction side : Direction.values()) {
                BlockPos at = cell.relative(side);
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof StorageLabel label && asks(label, there -> there.labelledSide() == side.getOpposite())
                        && !asks(label, StorageLabel::isBlank)) {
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
        return labels.stream().anyMatch(label -> asks(label, there -> !there.overflow() && there.matches(stack.copy())));
    }

    /** Whether an overflow label takes {@code stack}. */
    boolean takeOver(ItemStack stack) {
        return labels.stream().anyMatch(label -> asks(label, there -> there.overflow() && there.matches(stack.copy())));
    }

    private static boolean asks(StorageLabel label, Predicate<StorageLabel> question) {
        try {
            return question.test(label);
        } catch (RuntimeException broken) {
            if (BROKEN.add(label.getClass())) {
                LoggerFactory.getLogger(StorageLabels.class).error("Storage label {} threw; it matches nothing", label.getClass().getName(), broken);
            }
            return false;
        }
    }
}
