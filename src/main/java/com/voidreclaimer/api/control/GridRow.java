package com.voidreclaimer.api.control;

import java.util.Objects;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

/**
 * One row of a Control Panel grid, as {@link com.voidreclaimer.api.event.GridGatherEvent} gives it: what is listed, where, and what kind
 * of row it is. The Control Panel's census lists every block entity of the grid as a {@link #BLOCK} row (less the block tag
 * {@code #void_reclaimer:control_panel_hidden}); an addon adds its own rows, or drops rows, through the event.
 *
 * @param place where it is: the level and the block's position. A ship's own block stands in the ship's plot, as Sable keeps it, not
 *              where the ship is seen in the world
 * @param block the id of the block there (for a row of another kind, the block it is shown as)
 * @param kind  what kind of row it is, an id in its maker's namespace: {@link #BLOCK} for a block entity of the grid
 */
public record GridRow(GlobalPos place, ResourceLocation block, ResourceLocation kind) {
    /** The kind of the census's own rows: a block entity of the grid. */
    public static final ResourceLocation BLOCK = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "block");

    public GridRow {
        Objects.requireNonNull(place, "place");
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(kind, "kind");
    }

    /** A {@link #BLOCK} row: the block entity of {@code block} at {@code place}. */
    public static GridRow block(GlobalPos place, ResourceLocation block) {
        return new GridRow(place, block, BLOCK);
    }
}
