package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The storage a Fabricator pays a job from after the body: the containers touching it, by their item handlers (a chest, a barrel, a
 * Create vault, a storage block on a vessel, another Fabricator's output). A container has to touch one of its six faces, so a chain of
 * belts or funnels into a chest beside it reaches farther, as in any Create factory. A double chest touching with both halves counts once.
 */
public final class StorageLinks {
    private StorageLinks() {}

    /** The handlers of the containers touching {@code pos}, none when {@code fabricator.storageLinks} is off. Reads nothing in an unloaded chunk. */
    public static List<IItemHandler> around(Level level, BlockPos pos) {
        List<IItemHandler> found = new ArrayList<>();
        if (!Config.FABRICATOR_STORAGE.get()) {
            return found;
        }
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side.getOpposite());
            if (handler != null && !found.contains(handler)) {
                found.add(handler);
            }
        }
        return found;
    }

    /** Copies of what the storage touching {@code pos} holds, the slots a job could take from: for a screen to count and a computer to read. */
    public static List<ItemStack> stacks(Level level, BlockPos pos) {
        return PayPool.of(List.of(), around(level, pos), Config.FABRICATOR_STORAGE_SLOTS.get()).stacks();
    }
}
