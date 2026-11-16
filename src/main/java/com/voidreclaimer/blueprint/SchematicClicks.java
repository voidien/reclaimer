package com.voidreclaimer.blueprint;

import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which right-clicks Create's schematic tools leave alone. Create's client takes every right-click made with a schematic in the main
 * hand, on any block but its own Schematicannon and Deployer, and cancels it, so a schematic could never be used on a Blueprint Printer.
 * {@code mixin/SchematicClickMixin} lets the click through to a block of {@code #void_reclaimer:takes_schematics} when the schematic is
 * deployed. A schematic not yet deployed keeps Create's deploy tool wherever it is aimed.
 */
public final class SchematicClicks {
    private SchematicClicks() {
    }

    /** Whether a right-click with {@code held} in the main hand, aimed at {@code target}, goes past Create's schematic tools to the block. */
    public static boolean takes(ItemStack held, BlockState target) {
        return SchematicPrint.isDeployed(held) && target.is(ModTags.TAKES_SCHEMATICS);
    }
}
