package com.voidreclaimer.client.screen;

import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An empty slot's ghost: what it accepts, from the item tag of its slot group (the UI redo's machine standard, row
 * n1202k-ui-machine-standard: "an empty slot shows what it accepts"). The tag's items take turns, a second each, so a datapack that adds
 * a payload or a coil shows it too; each is drawn veiled, as it is no item, under anything the cursor carries.
 */
public final class SlotGhost {
    /** How long each of a tag's items shows. */
    static final long TURN_MILLIS = 1000;
    /** The veil over the ghost: the slot's own dark, most of the way. */
    static final int VEIL = 0xB01E182F;
    /** Over the ghost item (drawn at 150, a block's model reaching 8 either way), under a carried item (232) and tooltips. */
    private static final float VEIL_Z = 160;

    private SlotGhost() {
    }

    /** Which of {@code count} items has its turn at {@code millis}, each for {@link #TURN_MILLIS}; -1 with none. */
    static int turn(int count, long millis) {
        return count <= 0 ? -1 : (int) (Math.floorMod(millis / TURN_MILLIS, (long) count));
    }

    /** The item of {@code tag} whose turn it is now, or an empty stack for a tag with no items. */
    public static ItemStack now(TagKey<Item> tag) {
        List<Holder<Item>> items = BuiltInRegistries.ITEM.getTag(tag).map(set -> set.stream().toList()).orElse(List.of());
        int turn = turn(items.size(), Util.getMillis());
        return turn < 0 ? ItemStack.EMPTY : new ItemStack(items.get(turn));
    }

    /** Draws {@code ghost} veiled at x, y (where the slot's item would be); nothing for an empty stack. */
    public static void draw(GuiGraphics graphics, int x, int y, ItemStack ghost) {
        if (ghost.isEmpty()) {
            return;
        }
        graphics.renderFakeItem(ghost, x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, VEIL_Z);
        graphics.fill(x, y, x + 16, y + 16, VEIL);
        graphics.pose().popPose();
    }
}
