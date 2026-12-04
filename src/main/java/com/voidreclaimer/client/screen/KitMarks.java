package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.NonInteractiveResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;

/**
 * Kit 3's own marks on vanilla's container screens, drawn in code where vanilla blits its arrows and frames ({@code docs/design/ui.md},
 * "Vanilla screens in kit 3"; the shapes are {@link VanillaMarkShapes}). Fills only, each colour carrying its own alpha and no shader
 * colour set, so batching mods (ImmediatelyFast) draw them the same. Every draw is timed under {@link FrameCost#VANILLA_KIT}. Client thread
 * only; drawn after {@link VanillaKit#draw}, on a screen the kit claimed.
 */
public final class KitMarks {
    /** The dark of a kit 3 well, the {@code kit/slot} sprite's own middle, so a result well and its slot's well read as one. */
    public static final int WELL_FILL = 0xD706090E;
    /** The face of the cartography table's preview cards: the redo's space iron, solid (row n1203i-da-vkit-cartography). */
    public static final int CARD_FACE = Kit.HUD_GROUND;
    /**
     * The face of an effect box beside a kitted screen: the redo's space iron, solid whatever the screen opacity, so where more than five
     * boxes overlap each later one hides the one above it (row n1203i-da-vkit-inventory).
     */
    public static final int EFFECT_FACE = Kit.HUD_GROUND;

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
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        drawResultWells(graphics, screen, x, y, slot -> slot instanceof ResultSlot, wells);
        Rect arrow = VanillaMarkShapes.CRAFTING_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The crafter's slots as its wells read them: a {@link CrafterSlot} its menu has disabled is not shown
     * ({@link VanillaMarkShapes#switchedOff}), so it is bare panel and {@link #slotOff} draws its cross there (row
     * n1203i-da-vkit-crafter-marks). Every slot as {@link VanillaKit#spots} gives it on any other menu.
     */
    public static List<VanillaKitLayout.SlotSpot> crafterSpots(AbstractContainerScreen<?> screen) {
        List<VanillaKitLayout.SlotSpot> spots = VanillaKit.spots(screen);
        if (!(screen.getMenu() instanceof CrafterMenu menu)) {
            return spots;
        }
        List<Slot> slots = menu.slots;
        return VanillaMarkShapes.switchedOff(spots, index -> slots.get(index) instanceof CrafterSlot && menu.isSlotDisabled(index));
    }

    /**
     * The crafter's screen in kit 3, the image's top left at x, y on screen: the panel and wells ({@link VanillaKit#draw}, with its disabled
     * slots bare, {@link #crafterSpots}), then a result well at every shown {@link NonInteractiveResultSlot} inside the image (the crafter's
     * result, 129, 30). Its redstone mark and its disabled slots' crosses are drawn where vanilla draws them ({@link #signal},
     * {@link #slotOff}).
     */
    public static void crafter(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize(), crafterSpots(screen));
        long started = FrameCost.start();
        drawResultWells(graphics, screen, x, y, slot -> slot instanceof NonInteractiveResultSlot, new ArrayList<>());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A disabled slot's mark at its item's top left, slotX, slotY in the pose's coordinates (vanilla's slot drawing, where the image's top
     * left is 0, 0): a thin {@link Kit#DIM} cross on the bare panel ({@link VanillaMarkShapes#slotOff}).
     */
    public static void slotOff(GuiGraphics graphics, int slotX, int slotY) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.slotOff(slotX, slotY), Kit.DIM);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The crafter's redstone mark in the 16 px box at x, y on screen ({@link VanillaMarkShapes#CRAFTER_SIGNAL} from the image's top left): a
     * solid {@link Kit#OK} pip while the crafter is powered, a {@link Kit#DIM} outline of it while it is not.
     */
    public static void signal(GuiGraphics graphics, int x, int y, boolean powered) {
        long started = FrameCost.start();
        if (powered) {
            fills(graphics, VanillaMarkShapes.signalPip(x, y), Kit.OK);
        } else {
            fills(graphics, VanillaMarkShapes.signalRing(x, y), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A furnace's screen in kit 3 (the furnace, the blast furnace and the smoker, and a mod's screen that passes vanilla's texture to
     * {@code AbstractFurnaceScreen}), the image's top left at x, y on screen: the panel and wells, a result well at every shown
     * {@link FurnaceResultSlot} inside the image (116, 35 on vanilla's), then the empty flame at {@link VanillaMarkShapes#FURNACE_FLAME} and
     * the empty cook arrow at {@link VanillaMarkShapes#FURNACE_ARROW}, both {@link Kit#DIM}, each drawn only while no well overlaps it
     * ({@link VanillaMarkShapes#clear}). The lit part of each is drawn over them where vanilla draws its sprites ({@link #furnaceFlame},
     * {@link #furnaceArrow}).
     */
    public static void furnace(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        drawResultWells(graphics, screen, x, y, slot -> slot instanceof FurnaceResultSlot, wells);
        Rect flame = VanillaMarkShapes.FURNACE_FLAME;
        if (VanillaMarkShapes.clear(flame, wells)) {
            fills(graphics, VanillaMarkShapes.flame(x + flame.x(), y + flame.y()), Kit.DIM);
        }
        Rect arrow = VanillaMarkShapes.FURNACE_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The furnace's burning flame, in place of vanilla's lit sprite: the flame's box at boxX, boxY on screen (the wrapped call's x less its
     * u, its y less its v), its bottom {@code lit} rows of {@code full} lit in {@link Kit#CAUTION}, one colour for all three furnaces (row
     * n1203i-da-vkit-one-flame).
     */
    public static void furnaceFlame(GuiGraphics graphics, int boxX, int boxY, int lit, int full) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.flameLit(boxX, boxY, lit, full), Kit.CAUTION);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The furnace's cook arrow filling, in place of vanilla's burn sprite: vanilla's sprite box at boxX, boxY on screen (the wrapped call's
     * x less its u, its y less its v; {@link VanillaMarkShapes#FURNACE_BURN_SPRITE}), the kit arrow inside it ({@link VanillaMarkShapes#furnaceArrowAt}) filled from the left,
     * {@code filled} of {@code full}, in {@link Kit#CYAN}, the kit's colour for bars and marks. Nothing for 0: the empty arrow drawn with the panel shows alone.
     */
    public static void furnaceArrow(GuiGraphics graphics, int boxX, int boxY, int filled, int full) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.arrowFill(VanillaMarkShapes.furnaceArrowAt(boxX, boxY), filled, full), Kit.CYAN);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The brewing stand's screen in kit 3, the image's top left at x, y on screen: the panel and wells, then its fixed marks, each group drawn
     * only while no well overlaps it ({@link VanillaMarkShapes#clearAll}): the fuel's pipe and coil from the blaze powder's well to the trough
     * and the tubes from the ingredient's well to the three bottles' in {@link Kit#ANDESITE}; the empty trough's edge (its track
     * {@link #WELL_FILL}), the bubble column's glass and the empty down arrow in {@link Kit#DIM}. Then a {@link Kit#DIM} hint over each empty
     * bottle's and fuel's well (row n1203i-da-vkit-brewing-hints). The lit trough, the arrow's fill and the bubbles are drawn where vanilla
     * draws its three sprites ({@link #brewingFuel}, {@link #brewingArrow}, {@link #brewingBubbles}).
     */
    public static void brewing(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize());
        List<Rect> trough = new ArrayList<>(VanillaMarkShapes.troughEdge());
        trough.add(VanillaMarkShapes.BREWING_TROUGH);
        if (VanillaMarkShapes.clearAll(trough, wells)) {
            Rect track = VanillaMarkShapes.BREWING_TROUGH;
            graphics.fill(x + track.x(), y + track.y(), x + track.x() + track.width(), y + track.y() + track.height(), WELL_FILL);
            fills(graphics, shifted(VanillaMarkShapes.troughEdge(), x, y), Kit.DIM);
        }
        drawIfClear(graphics, VanillaMarkShapes.BREWING_FUEL_PIPE, wells, x, y, Kit.ANDESITE);
        drawIfClear(graphics, VanillaMarkShapes.brewingTubes(), wells, x, y, Kit.ANDESITE);
        drawIfClear(graphics, VanillaMarkShapes.bubbleGlass(), wells, x, y, Kit.DIM);
        drawIfClear(graphics, VanillaMarkShapes.arrowDown(VanillaMarkShapes.BREWING_ARROW), wells, x, y, Kit.DIM);
        Rect image = new Rect(0, 0, screen.getXSize(), screen.getYSize());
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory || !slot.isActive() || slot.hasItem()
                    || !VanillaMarkShapes.within(new Rect(slot.x - 1, slot.y - 1, VanillaKitLayout.WELL, VanillaKitLayout.WELL), image)) {
                continue;
            }
            fills(graphics, VanillaMarkShapes.brewingHint(slot.getContainerSlot(), x + slot.x, y + slot.y), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The brewing stand's fuel, in place of vanilla's fuel sprite: the trough's box at boxX, boxY on screen (the wrapped call's x less its u,
     * its y less its v), lit from the left {@code filled} of {@code full} (the call's {@code uWidth} of its texture width) in
     * {@link Kit#CAUTION}, the furnace flame's colour: heat.
     */
    public static void brewingFuel(GuiGraphics graphics, int boxX, int boxY, int filled, int full) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.troughFill(boxX, boxY, filled, full), Kit.CAUTION);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The brew's progress, in place of vanilla's progress sprite: the down arrow in the box at boxX, boxY on screen (the wrapped call's x
     * less its u, its y less its v), filled from the top {@code filled} of {@code full} (the call's {@code vHeight} of its texture height)
     * in {@link Kit#CYAN}, the furnace arrow's colour: progress.
     */
    public static void brewingArrow(GuiGraphics graphics, int boxX, int boxY, int filled, int full) {
        long started = FrameCost.start();
        Rect box = VanillaMarkShapes.BREWING_ARROW;
        fills(graphics, VanillaMarkShapes.arrowDownFill(new Rect(boxX, boxY, box.width(), box.height()), filled, full), Kit.CYAN);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The bubbles, in place of vanilla's bubbles sprite: their box at boxX, boxY on screen (the wrapped call's x less its u, its y less its
     * v), the dots wholly inside the bottom {@code shown} rows of {@code full} (the call's {@code vHeight} of its texture height) in
     * {@link Kit#ACCENT}, so the column fills from the trough up as vanilla's cycles.
     */
    public static void brewingBubbles(GuiGraphics graphics, int boxX, int boxY, int shown, int full) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.bubblesShown(boxX, boxY, shown, full), Kit.ACCENT);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The enchanting table's screen in kit 3, the image's top left at x, y on screen: the panel and wells, then a pane behind the book
     * ({@link VanillaMarkShapes#ENCHANTING_BOOK}; the book is drawn over it after) and a pane round the three options
     * ({@link VanillaMarkShapes#ENCHANTING_OPTIONS}), each only while no well overlaps it. The rows, their level chips and their text are drawn
     * where vanilla draws them ({@link #enchantingRow}, {@link #levelChip}).
     */
    public static void enchanting(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize());
        for (Rect pane : List.of(VanillaMarkShapes.ENCHANTING_BOOK, VanillaMarkShapes.ENCHANTING_OPTIONS)) {
            if (VanillaMarkShapes.clear(pane, wells)) {
                Kit.pane(graphics, x + pane.x(), y + pane.y(), x + pane.x() + pane.width(), y + pane.y() + pane.height());
            }
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * An enchanting option's row, in place of vanilla's row sprite: a kit 3 control's face and edge ({@link Kit#thin}) over the sprite's
     * own place (vanilla's click rect), {@link ThinLook#REST}, {@link ThinLook#LIT} under the mouse or {@link ThinLook#INACTIVE} for an
     * option the player cannot take. Fills only, so vanilla's blending round the call is left as it was.
     */
    public static void enchantingRow(GuiGraphics graphics, int x, int y, int width, int height, ThinLook look) {
        long started = FrameCost.start();
        Kit.thin(graphics, x, y, x + width, y + height, look, ClientConfig.SCREEN_OPACITY.get());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A level chip, in place of vanilla's level sprite, its {@link VanillaMarkShapes#CHIP} square at x, y: a well's dark in a 1 px edge with
     * 1 to 3 pips ({@link VanillaMarkShapes#chipPips}, the option's place), the edge {@link Kit#CYAN} and the pips {@link Kit#ACCENT} for an
     * option the player can take, both {@link Kit#DIM} for one they cannot.
     */
    public static void levelChip(GuiGraphics graphics, int x, int y, int pips, boolean on) {
        long started = FrameCost.start();
        int chip = VanillaMarkShapes.CHIP;
        graphics.fill(x + 1, y + 1, x + chip - 1, y + chip - 1, WELL_FILL);
        fills(graphics, VanillaMarkShapes.chipEdge(x, y), on ? Kit.CYAN : Kit.DIM);
        fills(graphics, VanillaMarkShapes.chipPips(x, y, pips), on ? Kit.ACCENT : Kit.DIM);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The beacon's screen in kit 3, the image's top left at x, y on screen: the panel and wells (the payment's and the inventory's), then,
     * each only while no well overlaps it ({@link VanillaMarkShapes#clearAll}): a {@link Kit#pane} for each half
     * ({@link VanillaMarkShapes#BEACON_PRIMARY_PANE}, {@link VanillaMarkShapes#BEACON_SECONDARY_PANE}), the four tier marks at vanilla's
     * places ({@link VanillaMarkShapes#BEACON_TIERS}: tiers 1 to 3 down the primary rows and 4 over the secondary), their beam, beacon and
     * built layers in {@link Kit#CYAN} and the layers not needed in {@link Kit#ANDESITE}, and the slashes between the payment items vanilla
     * draws next in {@link Kit#DIM}. Vanilla's buttons are restyled where they draw ({@link #beaconButton}, {@link #beaconIcon}).
     */
    public static void beacon(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize());
        for (Rect pane : List.of(VanillaMarkShapes.BEACON_PRIMARY_PANE, VanillaMarkShapes.BEACON_SECONDARY_PANE)) {
            if (VanillaMarkShapes.clear(pane, wells)) {
                Kit.pane(graphics, x + pane.x(), y + pane.y(), x + pane.x() + pane.width(), y + pane.y() + pane.height());
            }
        }
        for (int index = 0; index < VanillaMarkShapes.BEACON_TIERS.size(); index++) {
            Rect box = VanillaMarkShapes.BEACON_TIERS.get(index);
            if (VanillaMarkShapes.clear(box, wells)) {
                fills(graphics, VanillaMarkShapes.tierBuilt(x + box.x(), y + box.y(), index + 1), Kit.CYAN);
                fills(graphics, VanillaMarkShapes.tierUnbuilt(x + box.x(), y + box.y(), index + 1), Kit.ANDESITE);
            }
        }
        for (Rect slash : VanillaMarkShapes.BEACON_SLASHES) {
            drawIfClear(graphics, VanillaMarkShapes.slash(slash), wells, x, y, Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A beacon button's face in place of vanilla's sprite (the effect buttons, the confirm and the cancel): a kit 3 thin control at the
     * wrapped call's own place, in the look vanilla's sprite stood for ({@link VanillaKitLayout#beaconLook}), its face at the client
     * config's screen opacity as {@link KitButton}'s is. The button's icon is drawn on it next, as vanilla draws it.
     */
    public static void beaconButton(GuiGraphics graphics, int x, int y, int width, int height, ThinLook look) {
        long started = FrameCost.start();
        Kit.thin(graphics, x, y, x + width, y + height, look, ClientConfig.SCREEN_OPACITY.get());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The confirm button's tick or the cancel button's cross in place of vanilla's icon sprite, in the 18 px icon box at x, y on screen
     * ({@link VanillaMarkShapes#tick}, {@link VanillaMarkShapes#cross}): the tick {@link Kit#OK} and the cross {@link Kit#TEXT} while the
     * button can be pressed, both {@link Kit#DIM} while it cannot (the confirm, until an effect is picked and paid for).
     */
    public static void beaconIcon(GuiGraphics graphics, int x, int y, boolean confirm, boolean active) {
        long started = FrameCost.start();
        int colour = !active ? Kit.DIM : confirm ? Kit.OK : Kit.TEXT;
        fills(graphics, confirm ? VanillaMarkShapes.tick(x, y) : VanillaMarkShapes.cross(x, y), colour);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The anvil's or the smithing table's screen in kit 3 ({@code ItemCombinerScreen} passing vanilla's own texture), the image's top left at
     * x, y on screen: the panel and wells, a result well round the menu's result slot (the anvil's 134, 47, the smithing table's 98, 48),
     * then the screen's fixed marks ({@link VanillaMarkShapes#combinerMarks}), each only while no well overlaps it: the hammer at vanilla's
     * hammer (its head {@link Kit#DIM}, its handle {@link Kit#ANDESITE}), the anvil's plus and the arrow to the result in {@link Kit#DIM}.
     * The rename field and the refused mark are drawn where vanilla draws their sprites ({@link #field}, {@link #refused}).
     */
    public static void combiner(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y, VanillaMarkShapes.CombinerMarks marks) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        if (screen.getMenu() instanceof ItemCombinerMenu menu) {
            int result = menu.getResultSlot();
            drawResultWells(graphics, screen, x, y, slot -> slot.index == result, wells);
        }
        Rect hammer = marks.hammer();
        if (VanillaMarkShapes.clear(hammer, wells)) {
            fills(graphics, VanillaMarkShapes.hammerHandle(x + hammer.x(), y + hammer.y()), Kit.ANDESITE);
            fills(graphics, VanillaMarkShapes.hammerHead(x + hammer.x(), y + hammer.y()), Kit.DIM);
        }
        if (marks.plus() != null) {
            drawIfClear(graphics, VanillaMarkShapes.plus(marks.plus()), wells, x, y, Kit.DIM);
        }
        Rect arrow = marks.arrow();
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The anvil's rename field in place of vanilla's sprite, at the wrapped call's own place: a kit 3 text box at the client config's
     * screen opacity, in the look vanilla's sprite stood for ({@link VanillaKitLayout#fieldLook}). Vanilla's unbordered {@code EditBox}
     * draws its white text and caret on it next, as it does on vanilla's sprite.
     */
    public static void field(GuiGraphics graphics, int x, int y, int width, int height, ThinLook look) {
        long started = FrameCost.start();
        Kit.thin(graphics, x, y, x + width, y + height, look, ClientConfig.SCREEN_OPACITY.get());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The anvil's and the smithing table's refused mark in place of vanilla's error sprite, in its box at the wrapped call's own place
     * (round the arrow): a {@link Kit#CRITICAL} cross over the arrow ({@link VanillaMarkShapes#refused}), drawn while vanilla would draw its
     * sprite (an input in and no result).
     */
    public static void refused(GuiGraphics graphics, int x, int y, int width, int height) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.refused(x, y, width, height), Kit.CRITICAL);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The grindstone's screen in kit 3, the image's top left at x, y on screen: the panel and wells, a result well round the menu's result
     * slot ({@code GrindstoneMenu.RESULT_SLOT}, at 129, 34), then, each only while no well overlaps it, the housing round the two inputs as a
     * thin {@link Kit#ANDESITE} outline ({@link VanillaMarkShapes#grindstoneHousing}) and the arrow to the result in {@link Kit#DIM}. The
     * refused mark is drawn where vanilla draws its error sprite ({@link #refused}).
     */
    public static void grindstone(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        if (screen.getMenu() instanceof GrindstoneMenu) {
            drawResultWells(graphics, screen, x, y, slot -> slot.index == GrindstoneMenu.RESULT_SLOT, wells);
        }
        drawIfClear(graphics, VanillaMarkShapes.grindstoneHousing(), wells, x, y, Kit.ANDESITE);
        Rect arrow = VanillaMarkShapes.GRINDSTONE_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The cartography table's screen in kit 3, the image's top left at x, y on screen: the panel and wells, a result well round the menu's
     * result slot ({@code CartographyTableMenu.RESULT_SLOT}, at 145, 39, where vanilla's own frame stands), then, each only while no well
     * overlaps it, the plus between the two inputs and the arrow to the preview in {@link Kit#DIM}. The preview's cards, the padlock and the
     * refused mark are drawn where vanilla draws their sprites ({@link #mapCard}, {@link #padlock}, {@link #refused}).
     */
    public static void cartography(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        if (screen.getMenu() instanceof CartographyTableMenu) {
            drawResultWells(graphics, screen, x, y, slot -> slot.index == CartographyTableMenu.RESULT_SLOT, wells);
        }
        drawIfClear(graphics, VanillaMarkShapes.plus(VanillaMarkShapes.CARTOGRAPHY_PLUS), wells, x, y, Kit.DIM);
        Rect arrow = VanillaMarkShapes.CARTOGRAPHY_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * One of the cartography table's preview cards in place of vanilla's sprite, in its box at the wrapped call's own place
     * ({@link VanillaMarkShapes#mapCard}): a solid {@link Kit#HUD_GROUND} face in a 1 px {@link Kit#ANDESITE} edge, opaque so the front copy
     * hides the back one's map (vanilla draws it a step nearer); the scaled map's card also has a dashed {@link Kit#CYAN_DIM} outline round
     * the wider area and an {@link Kit#ANDESITE} frame round the old map's place. Vanilla draws the map's own pixels on it next.
     */
    public static void mapCard(GuiGraphics graphics, String sprite, int x, int y, int width, int height) {
        long started = FrameCost.start();
        Rect card = VanillaMarkShapes.mapCard(x, y, width, height);
        fills(graphics, List.of(VanillaMarkShapes.cardFace(card)), CARD_FACE);
        fills(graphics, VanillaMarkShapes.edge(card), Kit.ANDESITE);
        if (VanillaKitLayout.SCALED_SPRITE.equals(sprite)) {
            fills(graphics, VanillaMarkShapes.scaledDashes(card), Kit.CYAN_DIM);
            fills(graphics, VanillaMarkShapes.scaledFrame(card), Kit.ANDESITE);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The padlock on the map's card in place of vanilla's locked sprite, at the wrapped call's own place (drawn while a glass pane would
     * lock the map): a {@link Kit#DIM} shackle and body in a {@link Kit#OUTLINE} rim, with an {@link Kit#OUTLINE} keyhole
     * ({@link VanillaMarkShapes#padlockFace}), so it reads on the card and on any map's pixels alike.
     */
    public static void padlock(GuiGraphics graphics, int x, int y) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.padlockRim(x, y), Kit.OUTLINE);
        fills(graphics, VanillaMarkShapes.padlockFace(x, y), Kit.DIM);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The stonecutter's screen in kit 3, the image's top left at x, y on screen: the panel and wells, a result well round the result slot
     * ({@code StonecutterMenu.RESULT_SLOT}, at 143, 33), then, each only while no well overlaps it, the recipe list's pane
     * ({@link VanillaMarkShapes#STONECUTTER_LIST}) and the scroll strip's track ({@link VanillaMarkShapes#STONECUTTER_TRACK}). The cells
     * and the thumb are drawn where vanilla draws their sprites ({@link #listCell}, {@link #listThumb}).
     */
    public static void stonecutter(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        if (screen.getMenu() instanceof StonecutterMenu) {
            drawResultWells(graphics, screen, x, y, slot -> slot.index == StonecutterMenu.RESULT_SLOT, wells);
        }
        drawList(graphics, VanillaMarkShapes.STONECUTTER_LIST, VanillaMarkShapes.STONECUTTER_TRACK, wells, x, y);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The loom's screen in kit 3, the image's top left at x, y on screen: the panel and wells, a result well round the result slot (143,
     * 57), then, each only while no well overlaps it, the pattern list's pane ({@link VanillaMarkShapes#LOOM_LIST}), the scroll strip's
     * track ({@link VanillaMarkShapes#LOOM_TRACK}) and a pane round the banner preview ({@link VanillaMarkShapes#LOOM_PREVIEW}). The
     * cells, the thumb, the ghost glyphs and the refused mark are drawn where vanilla draws their sprites ({@link #listCell},
     * {@link #listThumb}, {@link #loomGhost}, {@link #refused}); the banners vanilla draws between them are its own.
     */
    public static void loom(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        if (screen.getMenu() instanceof LoomMenu menu) {
            Slot result = menu.getResultSlot();
            drawResultWells(graphics, screen, x, y, slot -> slot == result, wells);
        }
        drawList(graphics, VanillaMarkShapes.LOOM_LIST, VanillaMarkShapes.LOOM_TRACK, wells, x, y);
        Rect preview = VanillaMarkShapes.listPane(VanillaMarkShapes.LOOM_PREVIEW);
        if (VanillaMarkShapes.clear(preview, wells)) {
            Kit.pane(graphics, x + preview.x(), y + preview.y(), x + preview.x() + preview.width(), y + preview.y() + preview.height());
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A stonecutter recipe cell or a loom pattern cell in place of vanilla's sprite, at the wrapped call's own place: a face in
     * {@link Kit#ROW} ({@link Kit#ROW_SELECTED} for the chosen one, a 1 px {@link Kit#RIM} edge round it for the one under the mouse) and a
     * 1 px {@link Kit#OUTLINE} seam on its right and bottom ({@link VanillaMarkShapes#cellFace}, {@link VanillaMarkShapes#cellSeam}), solid,
     * so the item or the pattern vanilla draws next reads on it. {@code look} is one of {@link VanillaKitLayout#cellLook}'s.
     */
    public static void listCell(GuiGraphics graphics, int x, int y, int width, int height, int look) {
        long started = FrameCost.start();
        Rect face = VanillaMarkShapes.cellFace(x, y, width, height);
        fills(graphics, List.of(face), look == VanillaKitLayout.CELL_SELECTED ? Kit.ROW_SELECTED : Kit.ROW);
        if (look == VanillaKitLayout.CELL_HIGHLIGHTED) {
            fills(graphics, VanillaMarkShapes.edge(face), Kit.RIM);
        }
        fills(graphics, VanillaMarkShapes.cellSeam(x, y, width, height), Kit.OUTLINE);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The scroll thumb in place of vanilla's sprite, at the wrapped call's own place (vanilla's 12 x 15 at its travel): while the list can
     * scroll a solid {@link Kit#RIM} face ({@link Kit#CYAN} while it is dragged) with three {@link Kit#OUTLINE} grip lines
     * ({@link VanillaMarkShapes#thumbGrip}); while it cannot, a hollow {@link Kit#DIM} outline (row n1203i-da-vkit-list-thumb).
     */
    public static void listThumb(GuiGraphics graphics, int x, int y, int width, int height, boolean live, boolean held) {
        long started = FrameCost.start();
        Rect thumb = new Rect(x, y, width, height);
        if (live) {
            fills(graphics, List.of(thumb), held ? Kit.CYAN : Kit.RIM);
            fills(graphics, VanillaMarkShapes.thumbGrip(x, y), Kit.OUTLINE);
        } else {
            fills(graphics, VanillaMarkShapes.edge(thumb), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The loom's ghost glyph in place of vanilla's opaque ghost sprite over an empty input slot, its item's top left at x, y on screen: a
     * {@link Kit#DIM} banner, dye drop or pattern sheet ({@link VanillaMarkShapes#loomGhost}) on the slot's own kit well.
     */
    public static void loomGhost(GuiGraphics graphics, String sprite, int x, int y) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.loomGhost(sprite, x, y), Kit.DIM);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The villager trade screen in kit 3, the image's top left at x, y on screen (vanilla's 276 x 166, which the panel covers exactly): the
     * panel and wells, a result well round the result slot (a {@link MerchantResultSlot}, at 220, 37), then, each only while no well overlaps
     * it, a {@link Kit#pane} round the seven trade buttons ({@link VanillaMarkShapes#merchantPane}), the scroll strip's {@link Kit#OUTLINE}
     * track ({@link VanillaMarkShapes#MERCHANT_TRACK}) and the big arrow from the payments to the result in {@link Kit#DIM}. The buttons'
     * faces, the thumb, the rows' small arrows, the level bar, the sold-out cross and the discount stroke are drawn where vanilla draws them
     * ({@link #tradeButton}, {@link #merchantThumb}, {@link #merchantMark}, {@link #tradeArrow}, {@link #refused}).
     */
    public static void merchant(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        drawResultWells(graphics, screen, x, y, slot -> slot instanceof MerchantResultSlot, wells);
        Rect pane = VanillaMarkShapes.merchantPane();
        if (VanillaMarkShapes.clear(pane, wells)) {
            Kit.pane(graphics, x + pane.x(), y + pane.y(), x + pane.x() + pane.width(), y + pane.y() + pane.height());
        }
        Rect track = VanillaMarkShapes.MERCHANT_TRACK;
        if (VanillaMarkShapes.clear(track, wells)) {
            fills(graphics, List.of(new Rect(x + track.x(), y + track.y(), track.width(), track.height())), Kit.OUTLINE);
        }
        Rect arrow = VanillaMarkShapes.MERCHANT_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A trade button's face in place of vanilla's button sprite, at the button's own place (88 x 20): a kit 3 thin control at the client
     * config's screen opacity, {@link ThinLook#CHOSEN} for the trade chosen, {@link ThinLook#LIT} under the mouse. The trade's items and arrow
     * are drawn on it next, as vanilla draws them.
     */
    public static void tradeButton(GuiGraphics graphics, int x, int y, int width, int height, ThinLook look) {
        long started = FrameCost.start();
        Kit.thin(graphics, x, y, x + width, y + height, look, ClientConfig.SCREEN_OPACITY.get());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The trade list's thumb in place of vanilla's 6 x 27 scroller sprite at x, y on screen ({@link VanillaMarkShapes#merchantThumb}, 4 px
     * wide on the track): while the list can scroll a solid {@link Kit#RIM} face, {@link Kit#CYAN} while it is dragged; while it cannot, a
     * hollow {@link Kit#DIM} outline, as the stonecutter's and the loom's (row n1203i-da-vkit-list-thumb).
     */
    public static void merchantThumb(GuiGraphics graphics, int x, int y, boolean live, boolean held) {
        long started = FrameCost.start();
        Rect thumb = VanillaMarkShapes.merchantThumb(x, y);
        fills(graphics, live ? List.of(thumb) : VanillaMarkShapes.edge(thumb), !live ? Kit.DIM : held ? Kit.CYAN : Kit.RIM);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /** A trade row's small arrow in place of vanilla's 10 x 9 sprite at x, y on screen ({@link VanillaMarkShapes#tradeArrow}), in {@code colour}. */
    public static void tradeArrow(GuiGraphics graphics, int x, int y, int colour) {
        long started = FrameCost.start();
        fills(graphics, VanillaMarkShapes.tradeArrow(x, y), colour);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * One of the trade screen's flat marks filling vanilla's sprite's own place, w x h at x, y on screen, in {@code colour}
     * ({@link VanillaKitLayout#merchantColour}): the level bar's track, its filled part and the part to come, and the stroke through a
     * discounted price.
     */
    public static void merchantMark(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        long started = FrameCost.start();
        fills(graphics, List.of(new Rect(x, y, width, height)), colour);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The horse, donkey, mule and llama screen in kit 3, the image's top left at x, y on screen (vanilla's 176 x 166, which the panel covers
     * exactly): the panel and a well at every shown slot (no saddle well on a llama, donkey or mule, no armour well on a donkey or mule, as
     * {@code Slot.isActive} says), then, each only while no well overlaps it, the preview's pane ({@link VanillaMarkShapes#HORSE_PREVIEW})
     * and, only while the animal carries a chest, a 1 px {@link Kit#ANDESITE} edge round the chest's wells
     * ({@link VanillaMarkShapes#horseChestPane}). The preview's pane is solid {@link Kit#HUD_GROUND} whatever the screen opacity (row
     * n1203l-da-vkit-horse-preview), so a white horse never stands on the bright world behind a see-through panel. The animal is vanilla's
     * own, drawn next; the hints are drawn where vanilla draws its slot sprites ({@link #horseHint}).
     */
    public static void horse(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<VanillaKitLayout.SlotSpot> spots = VanillaKit.spots(screen);
        List<Rect> wells = VanillaKitLayout.wells(spots, screen.getXSize(), screen.getYSize());
        drawPreview(graphics, VanillaMarkShapes.HORSE_PREVIEW, wells, x, y);
        Rect chest = VanillaMarkShapes.horseChestPane(spots);
        if (chest != null) {
            List<Rect> edge = VanillaMarkShapes.edge(chest);
            if (VanillaMarkShapes.clearAll(edge, wells)) {
                List<Rect> placed = new ArrayList<>(edge.size());
                for (Rect part : edge) {
                    placed.add(new Rect(x + part.x(), y + part.y(), part.width(), part.height()));
                }
                fills(graphics, placed, Kit.ANDESITE);
            }
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A horse screen hint in place of vanilla's slot sprite ({@code sprite}, one of {@link VanillaKitLayout#HORSE_HINTS}) at its own 18 x 18
     * place x, y on screen: a {@link Kit#DIM} saddle, armour plate or carpet ({@link VanillaMarkShapes#horseHint}) on the slot's kit well,
     * only while the slot holds nothing ({@link VanillaKitLayout#emptyWellAt}); a filled slot shows its item on the plain well.
     */
    public static void horseHint(GuiGraphics graphics, AbstractContainerScreen<?> screen, String sprite, int x, int y) {
        long started = FrameCost.start();
        if (VanillaKitLayout.emptyWellAt(VanillaKit.spots(screen), x - screen.getGuiLeft(), y - screen.getGuiTop())) {
            fills(graphics, VanillaMarkShapes.horseHint(sprite, x, y), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * Vanilla's inventory screen in kit 3 (survival's {@code InventoryScreen}, the image's top left at x, y on screen, which the recipe book
     * moves): the panel and a well at every shown slot, a result well round the result slot (154, 28), then, each only while no well
     * overlaps it, the model's pane ({@link VanillaMarkShapes#INVENTORY_MODEL}, solid like the horse's preview, row
     * n1203l-da-vkit-inventory-effects-pane) and a static arrow ({@link VanillaMarkShapes#INVENTORY_ARROW}) in {@link Kit#DIM}: the 2 x 2
     * grid crafts at once, with nothing to fill. The player in the pane is vanilla's own, drawn next.
     */
    public static void inventory(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = new ArrayList<>(VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize()));
        drawResultWells(graphics, screen, x, y, slot -> slot instanceof ResultSlot, wells);
        drawPreview(graphics, VanillaMarkShapes.INVENTORY_MODEL, wells, x, y);
        Rect arrow = VanillaMarkShapes.INVENTORY_ARROW;
        if (VanillaMarkShapes.clear(arrow, wells)) {
            drawArrowRight(graphics, x + arrow.x(), y + arrow.y(), arrow.width(), arrow.height(), Kit.DIM);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The effect column of a kitted {@code EffectRenderingInventoryScreen}, in place of vanilla's box sprites: {@code count} boxes at x from
     * {@code top} down, {@code step} apart ({@link VanillaMarkShapes#effectBoxes}), each solid {@link #EFFECT_FACE} in a 1 px
     * {@link Kit#ANDESITE} edge whatever the screen opacity, so where more than five overlap each later box hides the one above, as
     * vanilla's do. Vanilla's icons and labels are drawn over them next.
     */
    public static void effectBoxes(GuiGraphics graphics, int x, int top, int step, int count, boolean wide) {
        long started = FrameCost.start();
        for (Rect box : VanillaMarkShapes.effectBoxes(x, top, step, count, wide)) {
            graphics.fill(box.x(), box.y(), box.x() + box.width(), box.y() + box.height(), EFFECT_FACE);
            graphics.renderOutline(box.x(), box.y(), box.width(), box.height(), Kit.ANDESITE);
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * The creative inventory in kit 3 ({@code CreativeModeInventoryScreen}, the image's top left at x, y on screen), on a tab whose
     * background is one of vanilla's three: the 195 x 136 panel and a well at every slot inside the image (the survival tab's crafting
     * wrappers at -2000 get none), then, each only while no well overlaps it: the search box's face ({@code search}, the box in the image's
     * coordinates, or null on a tab with no search bar; {@link ThinLook#TYPING} while it has the focus, as vanilla's always does there)
     * under the text vanilla draws next; the scroll strip's {@link Kit#OUTLINE} track while the tab scrolls; and on the survival inventory
     * tab the model's pane ({@link VanillaMarkShapes#CREATIVE_MODEL}, solid like the inventory's) and a {@link Kit#CRITICAL} cross on the
     * bin's well ({@code bin}, null on other tabs). The thumb and the tabs are drawn where vanilla draws their sprites ({@link #listThumb},
     * {@link #creativeTab}). Row n1203i-da-vkit-creative.
     */
    public static void creative(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y, @Nullable Rect search, boolean typing,
            boolean scroll, @Nullable Slot bin) {
        VanillaKit.draw(graphics, screen, x, y, screen.getXSize(), screen.getYSize());
        long started = FrameCost.start();
        List<Rect> wells = VanillaKitLayout.wells(VanillaKit.spots(screen), screen.getXSize(), screen.getYSize());
        if (search != null) {
            Rect face = VanillaMarkShapes.searchFace(search.x(), search.y(), search.width(), search.height());
            if (VanillaMarkShapes.clear(face, wells)) {
                Kit.thin(graphics, x + face.x(), y + face.y(), x + face.x() + face.width(), y + face.y() + face.height(),
                        typing ? ThinLook.TYPING : ThinLook.TEXT_BOX, ClientConfig.SCREEN_OPACITY.get());
            }
        }
        if (scroll) {
            Rect track = VanillaMarkShapes.CREATIVE_TRACK;
            if (VanillaMarkShapes.clear(track, wells)) {
                fills(graphics, List.of(new Rect(x + track.x(), y + track.y(), track.width(), track.height())), Kit.OUTLINE);
            }
        }
        if (bin != null) {
            drawPreview(graphics, VanillaMarkShapes.CREATIVE_MODEL, wells, x, y);
            if (bin.isActive()) {
                fills(graphics, VanillaMarkShapes.binCross(x + bin.x, y + bin.y), Kit.CRITICAL);
            }
        }
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A creative tab in place of vanilla's 26 x 32 sprite at the wrapped call's own place ({@code look} from
     * {@link VanillaKitLayout#creativeTabLook}): a kit 3 thin control that stops at the panel's edge ({@link VanillaMarkShapes#creativeTab}),
     * {@link ThinLook#CHOSEN} and open on the panel's side for the open tab, so it joins the panel's rim, {@link ThinLook#REST} a pixel
     * short of it for the others. The closed tabs are drawn before the see-through panel and never reach under it. Vanilla draws the tab's
     * icon on it next.
     */
    public static void creativeTab(GuiGraphics graphics, int x, int y, int look) {
        long started = FrameCost.start();
        Rect tab = VanillaMarkShapes.creativeTab(x, y, look);
        ThinLook thin = (look & VanillaKitLayout.TAB_SELECTED) != 0 ? ThinLook.CHOSEN : ThinLook.REST;
        graphics.fill(tab.x(), tab.y(), tab.x() + tab.width(), tab.y() + tab.height(),
                ScreenOpacity.of(thin.fill(), ClientConfig.SCREEN_OPACITY.get()));
        fills(graphics, VanillaMarkShapes.tabEdge(tab, look), thin.edge());
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /** A model's pane given in the image's coordinates at x, y on screen: solid {@link Kit#HUD_GROUND} in a 1 px {@link Kit#ANDESITE} edge, while clear. */
    private static void drawPreview(GuiGraphics graphics, Rect pane, List<Rect> wells, int x, int y) {
        if (VanillaMarkShapes.clear(pane, wells)) {
            int x0 = x + pane.x();
            int y0 = y + pane.y();
            graphics.fill(x0, y0, x0 + pane.width(), y0 + pane.height(), Kit.HUD_GROUND);
            graphics.renderOutline(x0, y0, pane.width(), pane.height(), Kit.ANDESITE);
        }
    }

    /** A list's pane (the kit's {@link Kit#pane} round its cells) and its scroll strip's {@link Kit#OUTLINE} track, each while clear. */
    private static void drawList(GuiGraphics graphics, Rect list, Rect track, List<Rect> wells, int x, int y) {
        Rect pane = VanillaMarkShapes.listPane(list);
        if (VanillaMarkShapes.clear(pane, wells)) {
            Kit.pane(graphics, x + pane.x(), y + pane.y(), x + pane.x() + pane.width(), y + pane.y() + pane.height());
        }
        if (VanillaMarkShapes.clear(track, wells)) {
            fills(graphics, List.of(new Rect(x + track.x(), y + track.y(), track.width(), track.height())), Kit.OUTLINE);
        }
    }

    /** Draws a group of marks given in the image's coordinates at x, y on screen, whole, only while no well overlaps any of it. */
    private static void drawIfClear(GuiGraphics graphics, List<Rect> marks, List<Rect> wells, int x, int y, int colour) {
        if (VanillaMarkShapes.clearAll(marks, wells)) {
            fills(graphics, shifted(marks, x, y), colour);
        }
    }

    private static List<Rect> shifted(List<Rect> rects, int x, int y) {
        List<Rect> out = new ArrayList<>(rects.size());
        for (Rect rect : rects) {
            out.add(new Rect(x + rect.x(), y + rect.y(), rect.width(), rect.height()));
        }
        return out;
    }

    /** A result well at every shown slot {@code result} picks whose well lies inside the image, each well added to {@code wells}. */
    private static void drawResultWells(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y, Predicate<Slot> result,
            List<Rect> wells) {
        Rect image = new Rect(0, 0, screen.getXSize(), screen.getYSize());
        for (Slot slot : screen.getMenu().slots) {
            if (!result.test(slot) || !slot.isActive()) {
                continue;
            }
            Rect well = VanillaMarkShapes.resultWell(slot.x, slot.y);
            if (VanillaMarkShapes.within(well, image)) {
                drawResultWell(graphics, x + well.x(), y + well.y());
                wells.add(well);
            }
        }
    }

    /**
     * The lectern's book in kit 3, the book's image's top left at x, y on screen (vanilla's 192 x 192 blit's own place): the kit's panel
     * over the page's text and its two arrows ({@link VanillaMarkShapes#bookPanel}), one page where vanilla's art shows an open book, and
     * the screen marked as drawn so its text, arrows and buttons follow ({@link VanillaKitLayout#bookText}, {@link #pageArrow}).
     */
    public static void lecternBook(GuiGraphics graphics, Screen screen, int x, int y) {
        long started = FrameCost.start();
        VanillaKit.markDrawn(screen);
        Rect panel = VanillaMarkShapes.bookPanel();
        Kit.panel(graphics, x + panel.x(), y + panel.y(), panel.width(), panel.height(), 0);
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * A page arrow in place of vanilla's 23 x 13 sprite, its top left at x, y on screen: a kit 3 thin control at the client config's screen
     * opacity, {@link ThinLook#LIT} under the mouse or the keyboard's focus, with an arrow in its middle pointing the way the page turns
     * ({@link VanillaMarkShapes#pageGlyph}) in the look's text colour.
     */
    public static void pageArrow(GuiGraphics graphics, int x, int y, VanillaKitLayout.PageArrow arrow) {
        long started = FrameCost.start();
        ThinLook look = arrow.lit() ? ThinLook.LIT : ThinLook.REST;
        Kit.thin(graphics, x, y, x + VanillaMarkShapes.PAGE_ARROW_WIDTH, y + VanillaMarkShapes.PAGE_ARROW_HEIGHT, look,
                ClientConfig.SCREEN_OPACITY.get());
        fills(graphics, VanillaMarkShapes.pageGlyph(x, y, arrow.forward()), look.text());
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
