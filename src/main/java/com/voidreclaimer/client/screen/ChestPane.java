package com.voidreclaimer.client.screen;

import com.voidreclaimer.station.PagedChestMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * A station chest's pane on the machine standard (the UI redo, plan step 4; the Station Anchor's first, the Station Core's next): a
 * header naming the chest and, past one page, the page it shows ("CHEST, PAGE 2/19"), with how many of that page's open slots hold
 * something and its bar, as SE's inventory panes show their volume; the page buttons at the header's right; the page's rows under it.
 * The whole line the screens said before ("512 slots, page 19 of 19") shows under the mouse on the header.
 */
public final class ChestPane {
    /** The page buttons' size, and the gap between the two. */
    public static final int BUTTON = 12;
    static final int BUTTON_GAP = 2;
    /** The least room between the header's end and the first page button. */
    static final int HEADER_GAP = 4;
    /** From the pane's top: the header's line. */
    public static final int HEADER_Y = 3;
    /** From the pane's top: the first row of slots, 2 px under the header's bar. */
    public static final int FIRST_ROW = HEADER_Y + PaneHeader.HEIGHT + 2;
    /** The pane's height: the header, the page's rows with their 1 px outline, and 2 px under the last. */
    public static final int HEIGHT = FIRST_ROW + (PagedChestMenu.ROWS - 1) * PagedChestMenu.STEP + 17 + 2;

    private ChestPane() {}

    /** Where the header ends, for a pane whose text ends at {@code x1}: short of the page buttons when there is more than one page. */
    public static int headerRight(int x1, boolean paged) {
        return paged ? previousX(x1) - HEADER_GAP : x1;
    }

    /** The previous page button's left, for a pane whose text ends at {@code x1}. */
    public static int previousX(int x1) {
        return nextX(x1) - BUTTON_GAP - BUTTON;
    }

    /** The next page button's left: its right edge is the text's. */
    public static int nextX(int x1) {
        return x1 - BUTTON;
    }

    /** The page buttons' top, in a pane whose top is {@code top}: level with the header's line. */
    public static int buttonY(int top) {
        return top + HEADER_Y - 2;
    }

    /** The header's words: "Chest", or "Chest, page 2/19" past one page ({@code page} counts from 0). */
    public static Component title(int page, int pages) {
        return pages > 1 ? Component.translatable("screen.void_reclaimer.chest.paged", page + 1, pages) : Component.translatable("screen.void_reclaimer.chest");
    }

    /**
     * The shown page's slots: how many are open, then how many of those hold something. A closed slot that still holds something (a chest
     * that shrank) counts in neither: the bar says how full the room the player can use is.
     */
    public static int[] count(PagedChestMenu menu) {
        // Not isActive(): a closed slot that still holds something is active, to give it up.
        return count(menu::open, index -> menu.slots.get(index).hasItem());
    }

    /** {@link #count(PagedChestMenu)} for a page whose slot {@code index} is {@code open} and {@code held}. */
    static int[] count(java.util.function.IntPredicate open, java.util.function.IntPredicate held) {
        int opened = 0;
        int used = 0;
        for (int index = 0; index < PagedChestMenu.PAGE_SLOTS; index++) {
            if (open.test(index)) {
                opened++;
                used += held.test(index) ? 1 : 0;
            }
        }
        return new int[] {opened, used};
    }

    /** Draws the header across {@code x0} to {@code x1} at {@code y}, the pane's top plus {@link #HEADER_Y}. */
    public static void draw(GuiGraphics graphics, Font font, int x0, int y, int x1, PagedChestMenu menu) {
        int[] count = count(menu);
        PaneHeader.draw(graphics, font, x0, y, headerRight(x1, menu.pages() > 1), title(menu.page(), menu.pages()), count[1], count[0]);
    }

    /** Whether the mouse, inside the screen, is over the header drawn across {@code x0} to {@code x1} at {@code y}. */
    public static boolean overHeader(int x, int y, int x0, int headerY, int x1, boolean paged) {
        return x >= x0 && x < headerRight(x1, paged) && y >= headerY - 1 && y < headerY + PaneHeader.HEIGHT;
    }

    /** The line under the mouse on the header, from the block's own keys ({@code key} ends in a dot): "Chest: 5 slots", "512 slots, page 19 of 19". */
    public static Component slotsLine(String key, PagedChestMenu menu) {
        return menu.pages() > 1 ? Component.translatable(key + "slots_paged", menu.openSlots(), menu.page() + 1, menu.pages())
                : Component.translatable(key + "slots", menu.openSlots());
    }
}
