package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * An exhibit's label and supply chest, each on a pale plinth by the front of its room: a Holo Projector (it needs no power) with the
 * label's lines turned to whoever looks, and chests of what the exhibit needs to run, as many as its supplies fill.
 */
public final class Labels {
    private static final int CHEST_SLOTS = 27;
    /** Readable from an exhibit's view, a dozen blocks off. */
    private static final float LABEL_SCALE = 1.5f;

    private Labels() {}

    /** Puts up the exhibit's label; nothing if it has no lines. */
    public static void label(Site site, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        BlockPos at = site.labelPos();
        plinth(site, at);
        HoloProjectorBlockEntity holo = projector(site, at.above());
        holo.setLines(lines);
        holo.setBillboard(true);
        holo.setScale(LABEL_SCALE);
    }

    /** A Holo Projector at {@code at}, fresh. */
    public static HoloProjectorBlockEntity projector(Site site, BlockPos at) {
        site.level().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        site.level().setBlock(at, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        return (HoloProjectorBlockEntity) site.level().getBlockEntity(at);
    }

    /** Fills supply chests, side by side eastward from the exhibit's chest place, 27 stacks each; nothing if there are no supplies. */
    public static void chest(Site site, List<ItemStack> supplies) {
        List<ItemStack> stacks = supplies.stream().filter(stack -> !stack.isEmpty()).toList();
        for (int first = 0, n = 0; first < stacks.size(); first += CHEST_SLOTS, n++) {
            // Two apart, so neighbouring chests don't join into a double chest.
            BlockPos at = site.chestPos().east(2 * n);
            plinth(site, at);
            BlockPos place = at.above();
            site.level().setBlock(place, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            site.level().setBlock(place, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            ChestBlockEntity chest = (ChestBlockEntity) site.level().getBlockEntity(place);
            List<ItemStack> part = stacks.subList(first, Math.min(stacks.size(), first + CHEST_SLOTS));
            for (int slot = 0; slot < part.size(); slot++) {
                chest.setItem(slot, part.get(slot).copy());
            }
        }
    }

    private static void plinth(Site site, BlockPos at) {
        site.level().setBlock(at, ModBlocks.HULL.get(HullGrade.PALE.name()).block().get().defaultBlockState(), Block.UPDATE_ALL);
    }
}
