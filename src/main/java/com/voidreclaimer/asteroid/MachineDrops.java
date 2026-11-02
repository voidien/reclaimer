package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a machine with nobody behind it gets from ore. Only a Mining Laser takes ore cleanly, so a Create drill gets a share of it
 * ({@code asteroids.machineOreShare}). A body or a ship breaking ore in a crash goes through the world and keeps the whole drop.
 */
public final class MachineDrops {
    private MachineDrops() {}

    /** {@code drops} of {@code state}, broken by a machine. */
    public static List<ItemStack> of(BlockState state, List<ItemStack> drops, RandomSource random) {
        if (!state.is(ModBlocks.ASTEROID_ORES)) {
            return drops;
        }
        double share = Config.MACHINE_ORE_SHARE.get();
        List<ItemStack> kept = new ArrayList<>();
        for (ItemStack drop : drops) {
            int count = kept(drop.getCount(), share, random.nextDouble());
            if (count > 0) {
                kept.add(drop.copyWithCount(count));
            }
        }
        return kept;
    }

    /** {@code share} of {@code count} items: the whole part, and one more when {@code roll}, 0 to 1, falls within what is left over. */
    static int kept(int count, double share, double roll) {
        double exact = count * share;
        int whole = (int) exact;
        return whole + (roll < exact - whole ? 1 : 0);
    }
}
