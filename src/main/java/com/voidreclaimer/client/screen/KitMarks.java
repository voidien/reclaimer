package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;

/**
 * Kit 3's own marks on vanilla's container screens, drawn in code where vanilla blits its arrows and frames ({@code docs/design/ui.md},
 * "Vanilla screens in kit 3"; the shapes are {@link VanillaMarkShapes}). Fills only, each colour carrying its own alpha and no shader
 * colour set, so batching mods (ImmediatelyFast) draw them the same. Every draw is timed under {@link FrameCost#VANILLA_KIT}. Client thread
 * only; drawn after {@link VanillaKit#draw}, on a screen the kit claimed.
 */
public final class KitMarks {
    /** The dark of a kit 3 well, the {@code kit/slot} sprite's own middle, so a result well and its slot's well read as one. */
    public static final int WELL_FILL = 0xD706090E;

    private KitMarks() {}

    /** An arrow pointing right that fills w x h at x, y on screen ({@link VanillaMarkShapes#arrowRight}), in {@code fill}. */
    public static void arrowRight(GuiGraphics graphics, int x, int y, int width, int height, int fill) {
        long started = FrameCost.start();
        drawArrowRight(graphics, x, y, width, height, fill);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A result well with its top left at x, y on screen, {@link VanillaMarkShapes#RESULT_WELL} square: a thin {@link Kit#ANDESITE} edge round
     * a dark inside of 24 x 24, the size the recipe book's ghost result tints. Its middle 16 px is left to the slot's own well, drawn first.
     */
    public static void resultWell(GuiGraphics graphics, int x, int y) {
        long started = FrameCost.start();
        drawResultWell(graphics, x, y);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The crafting table's marks over the kit's panel and wells, the image's top left at x, y on screen: a result well at every shown
     * {@link ResultSlot} inside the image, then the arrow at {@link VanillaMarkShapes#CRAFTING_ARROW} in {@link Kit#DIM}, a static mark (the
     * table crafts at once, with nothing to fill), drawn only while no well overlaps it ({@link VanillaMarkShapes#clear}).
     */
    public static void crafting(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        long started = FrameCost.start();
        int width = screen.getXSize();
        int height = screen.getYSize();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), width, height));
        for (Slot slot : screen.getMenu().slots) {
            if (!(slot instanceof ResultSlot) || !slot.isActive()) {
                continue;
            }
            Rect well = VanillaMarkShapes.resultWell(slot.x, slot.y);
            if (VanillaMarkShapes.within(well, new Rect(0, 0, width, height))) {
                drawResultWell(graphics, x + well.x(), y + well.y());
                wells.add(well);
            }
        }
        Rect arrow = VanillaMarkShapes.CRAFTING_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    // The untimed draws, so a timed caller is not counted twice under the one row.
    private static void drawArrowRight(GuiGraphics graphics, int x, int y, int width, int height, int fill) {
        fills(graphics, VanillaMarkShapes.arrowRight(x, y, width, height), fill);
    }

    private static void drawResultWell(GuiGraphics graphics, int x, int y) {
        Rect well = new Rect(x, y, VanillaMarkShapes.RESULT_WELL, VanillaMarkShapes.RESULT_WELL);
        fills(graphics, VanillaMarkShapes.ring(well), WELL_FILL);
        fills(graphics, VanillaMarkShapes.edge(well), Kit.ANDESITE);
    }

    private static void fills(GuiGraphics graphics, List<Rect> rects, int colour) {
        for (Rect rect : rects) {
            graphics.fill(rect.x(), rect.y(), rect.x() + rect.width(), rect.y() + rect.height(), colour);
        }
    }
}
