package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.List;

/**
 * Where kit 3 draws on a vanilla container screen ({@link VanillaKit}, {@code docs/design/ui.md}, "Vanilla screens in kit 3"): the panel and a
 * well at every slot the menu shows. Pure, in the image's own coordinates (0, 0 is the image's top left, as a slot's x and y are), so it is
 * unit tested without the game.
 */
public final class VanillaKitLayout {
    /** How far the panel reaches out round vanilla's image: none, so it is vanilla's exact footprint (row n1203i-da-vkit-margin). */
    public static final int MARGIN = 0;
    /** A well's size: a slot's 16 px item and 1 px round it, as {@link Kit#slot} draws it. */
    public static final int WELL = 18;

    private VanillaKitLayout() {}

    /**
     * One slot of the menu as the screen sees it: its item's top left in the image, whether it is shown ({@code Slot.isActive}), whether
     * its container is the player's own {@code Inventory}, whether the body locks that inventory slot, and whether it holds a stack.
     */
    public record SlotSpot(int x, int y, boolean active, boolean inPlayerInventory, boolean locked, boolean hasItem) {}

    /** A rectangle in the image's coordinates. */
    public record Rect(int x, int y, int width, int height) {}

    /**
     * The panel round an image of this size: the image itself (margin {@link #MARGIN}), so a click on the panel's rim is inside the screen
     * ({@code hasClickedOutside} reads the same image rect) and JEI's list keeps clear of it.
     */
    public static Rect panelRect(int imageWidth, int imageHeight) {
        return new Rect(-MARGIN, -MARGIN, imageWidth + 2 * MARGIN, imageHeight + 2 * MARGIN);
    }

    /**
     * Whether a slot's inventory place is locked for this screen: only a slot of the player's own inventory can be (a chest's slot 20 is
     * never one of the body's locked places, whatever the body), as {@code ClientBodyController} reads it.
     */
    public static boolean locked(SlotSpot slot) {
        return slot.inPlayerInventory() && slot.locked();
    }

    /**
     * The wells to draw, one 18 x 18 rect at each shown slot's x - 1, y - 1. None for a slot that is not active, for one wholly outside the
     * image (the creative inventory's crafting wrappers sit at -2000), or for an empty locked slot of the player's inventory, which shows
     * bare panel as the body's inventory does (`docs/design/ui.md`, give-only slots); a locked slot that still holds a stack keeps its well.
     */
    public static List<Rect> wells(List<SlotSpot> slots, int imageWidth, int imageHeight) {
        List<Rect> wells = new ArrayList<>();
        for (SlotSpot slot : slots) {
            if (!slot.active() || (locked(slot) && !slot.hasItem())) {
                continue;
            }
            int x = slot.x() - 1;
            int y = slot.y() - 1;
            if (x + WELL <= 0 || y + WELL <= 0 || x >= imageWidth || y >= imageHeight) {
                continue;
            }
            wells.add(new Rect(x, y, WELL, WELL));
        }
        return wells;
    }
}
