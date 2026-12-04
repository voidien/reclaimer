package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.screen.VanillaKitLayout.Rect;
import com.voidreclaimer.client.screen.VanillaKitLayout.SlotSpot;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * The marks kit 3 draws on vanilla's container screens in place of vanilla's own ({@link KitMarks}; {@code docs/design/ui.md}, "Vanilla
 * screens in kit 3"): each mark a list of rectangles, in the image's own coordinates as a slot's x and y are, so the unit tests check where
 * they fall without the game. Designed fresh as plain rectangles, not traced from Mojang's pixels. Pure.
 */
public final class VanillaMarkShapes {
    /**
     * The crafting table's arrow, where vanilla's stands (between the grid and the result, 22 x 15 at 90, 35 of {@code CraftingScreen}'s
     * 176 x 166 image): inside JEI's "Show all recipes" area on that screen, so a hover over the mark still finds it.
     */
    public static final Rect CRAFTING_ARROW = new Rect(90, 35, 22, 15);
    /** A result well's side: the 24 px vanilla's recipe book tints for a ghost result, in a 1 px edge. */
    public static final int RESULT_WELL = 26;
    /** From a result well's top left to its slot's item: the edge and the 4 px the ghost tint reaches round the 16 px item. */
    public static final int RESULT_INSET = 5;
    /** A slot's item, and the dark middle of a kit 3 well ({@code kit/slot}: 16 px inside a clear 1 px margin). */
    public static final int ITEM = 16;
    /**
     * The crafter's redstone mark, where vanilla's stands (16 x 16 at 97, 35 of {@code CrafterScreen}'s 176 x 166 image: vanilla draws it at
     * the screen's middle plus 9, less 48, which is that spot for its image), between the grid and the result well.
     */
    public static final Rect CRAFTER_SIGNAL = new Rect(97, 35, 16, 16);
    /** The signal pip's side, a square with its corners cut, centred in {@link #CRAFTER_SIGNAL}'s 16 px. */
    public static final int PIP = 10;
    /** How far a disabled slot's cross stands in from its 16 px item on every side: a 10 px cross, clear of the well's edge. */
    public static final int CROSS_INSET = 3;

    /**
     * The furnace's flame box, where vanilla's lit sprite stands (14 x 14 at 56, 36 of {@code AbstractFurnaceScreen}'s 176 x 166 image,
     * between the input and the fuel), the same box for the furnace, the blast furnace and the smoker.
     */
    public static final Rect FURNACE_FLAME = new Rect(56, 36, 14, 14);
    /** Vanilla's cook arrow sprite box ({@code renderBg}'s burn sprite: 24 x 16 at 79, 34), from which the sprite wrap's x and y are given. */
    public static final Rect FURNACE_BURN_SPRITE = new Rect(79, 34, 24, 16);
    /**
     * The kit's cook arrow, inside vanilla's sprite box ({@link #FURNACE_BURN_SPRITE}) less its bottom row: 15 px tall, odd, so its tip
     * sits on one middle row ({@link #arrowRight}), and inside JEI's "Show all recipes" area on the furnaces (78, 32, 28 x 23).
     */
    public static final Rect FURNACE_ARROW = new Rect(79, 35, 24, 15);
    /**
     * The flame's width on each of its 14 rows, top to bottom, centred in {@link #FURNACE_FLAME}: a tongue that widens to the box's
     * width and rounds in at its foot. Even widths, so every row sits on the box's middle with no half pixel. Designed fresh.
     */
    private static final int[] FLAME_ROWS = {2, 2, 4, 4, 6, 8, 8, 10, 12, 12, 14, 14, 12, 8};

    /*
     * The brewing stand ({@code BrewingStandScreen}'s 176 x 166 image; its slots: the bottles at 56, 51, 79, 58 and 102, 51, the ingredient
     * at 79, 17 and the blaze powder at 17, 17). Laid out where vanilla's marks stand, so the same places mean the same things, and drawn as
     * plain rectangles designed fresh: the fuel's pipe, coil and outlet in {@link Kit#ANDESITE}, the trough, the bubble column's glass and the
     * arrow in {@link Kit#DIM}.
     */
    /** Vanilla's fuel bar sprite box (18 x 4 at 60, 44): the kit's trough is lit inside it, as far as the sprite would show. */
    public static final Rect BREWING_TROUGH = new Rect(60, 44, 18, 4);
    /** The bubbles' box, vanilla's sprite's (12 x 29 at 63, 14), standing on the trough's edge: the dots rise inside it. */
    public static final Rect BREWING_BUBBLES = new Rect(63, 14, 12, 29);
    /** Vanilla's brew progress sprite box (9 x 28 at 97, 16), right of the ingredient: the kit's down arrow fills it. */
    public static final Rect BREWING_ARROW = new Rect(97, 16, 9, 28);
    /**
     * The fuel's way from the blaze powder's well to the trough, each tube 2 px: out of the well's right side, the coil (five bars, joined
     * at alternate ends, so it reads as one pipe wound back and forth), then down and along into the trough's left edge.
     */
    public static final List<Rect> BREWING_FUEL_PIPE = List.of(
            new Rect(34, 24, 6, 2),
            new Rect(40, 24, 10, 2), new Rect(48, 26, 2, 2),
            new Rect(40, 28, 10, 2), new Rect(40, 30, 2, 2),
            new Rect(40, 32, 10, 2), new Rect(48, 34, 2, 2),
            new Rect(40, 36, 10, 2), new Rect(40, 38, 2, 2),
            new Rect(40, 40, 10, 2),
            new Rect(48, 42, 2, 3), new Rect(48, 45, 11, 2));
    /**
     * The tubes from the ingredient's well to the three bottles' wells, each 2 px: the trunk straight down from the ingredient's well to
     * the middle bottle's, and an arm off it on each side into the left and right bottles' inner edges. Each ends on its well's edge pixel
     * and overlaps no well.
     */
    public static final Rect BREWING_TRUNK = new Rect(86, 34, 2, 23);
    public static final Rect BREWING_LEFT_ARM = new Rect(73, 52, 13, 2);
    public static final Rect BREWING_RIGHT_ARM = new Rect(88, 52, 13, 2);
    /**
     * The bubbles, in their box's own coordinates (0, 0 its top left; {@link #BREWING_BUBBLES}): 2 px near the trough, 1 px higher up, as
     * if they shrank rising, none sharing a pixel or touching. Designed fresh.
     */
    private static final List<Rect> BUBBLE_DOTS = List.of(new Rect(2, 26, 2, 2), new Rect(8, 25, 2, 2), new Rect(5, 22, 2, 2),
            new Rect(1, 19, 2, 2), new Rect(9, 18, 2, 2), new Rect(6, 15, 2, 2), new Rect(3, 12, 1, 1), new Rect(8, 10, 1, 1),
            new Rect(5, 7, 1, 1), new Rect(2, 4, 1, 1), new Rect(9, 2, 1, 1));
    /** The brewing stand's container slots that hold a bottle (its menu's 0, 1 and 2), and the blaze powder's (4). */
    public static final int BREWING_LAST_BOTTLE = 2;
    public static final int BREWING_FUEL_SLOT = 4;

    /*
     * The beacon ({@code BeaconScreen}'s 230 x 219 image; its payment slot at 136, 110, the inventory from 36, 137; its effect buttons, 22 px
     * squares, from 53, 22 on the left and 144, 47 on the right, the confirm and cancel at 164 and 190, 107). Laid out where vanilla's marks
     * stand and drawn as plain rectangles designed fresh: a pane for each half, a tier mark left of each primary row and above the secondary
     * one, and a slash between the payment items vanilla draws.
     */
    /** The primary half's pane, round the three primary rows and their tier marks, its label inside at the top. */
    public static final Rect BEACON_PRIMARY_PANE = new Rect(8, 5, 107, 95);
    /** The secondary half's pane, 2 px right of the primary one, round its row and the fourth tier mark. */
    public static final Rect BEACON_SECONDARY_PANE = new Rect(117, 5, 105, 95);
    /**
     * The four tier marks' boxes, vanilla's places (19 x 20): left of the primary rows for tiers 1 to 3, top to bottom, and the fourth over
     * the secondary row.
     */
    public static final List<Rect> BEACON_TIERS = List.of(new Rect(18, 22, 19, 20), new Rect(18, 47, 19, 20), new Rect(18, 72, 19, 20),
            new Rect(158, 22, 19, 20));
    /** The slashes between the five payment items vanilla draws on the panel (5 x 18 at vanilla's places): "or". */
    public static final List<Rect> BEACON_SLASHES = List.of(new Rect(36, 108, 5, 18), new Rect(58, 108, 5, 18), new Rect(80, 108, 5, 18),
            new Rect(102, 108, 5, 18));
    /** The layers a tier mark's pyramid has: a full beacon's four. */
    public static final int BEACON_LAYERS = 4;
    /** The side of a beacon button's icon box ({@code BeaconSpriteScreenButton}: 18 px, 2 px in from the button's 22). */
    public static final int BEACON_ICON = 18;

    /*
     * The anvil and the smithing table ({@code ItemCombinerScreen}'s 176 x 166 image; the anvil's slots at 27, 47, 76, 47 and the result
     * 134, 47, the smithing table's at 8, 48, 26, 48, 44, 48 and the result 98, 48). Laid out where vanilla's marks stand and drawn as plain
     * rectangles designed fresh: a hammer at vanilla's hammer, the anvil's plus between its two inputs, the arrow to the result, the rename
     * field's face and the refused mark over the arrow (row n1203i-da-vkit-anvil).
     */
    /** The hammer's side: a square, 30 px, the anvil's hammer box and the top 30 rows of the smithing table's 30 x 31. */
    public static final int HAMMER = 30;
    /** The anvil's hammer box, vanilla's (top left of the image, clear of the title at x 60). */
    public static final Rect ANVIL_HAMMER = new Rect(17, 7, HAMMER, HAMMER);
    /** The anvil's plus between its two inputs, vanilla's 13 x 13. */
    public static final Rect ANVIL_PLUS = new Rect(53, 49, 13, 13);
    /** The anvil's arrow to its result: vanilla's 22 x 15, which is JEI's anvil recipe area on that screen too. */
    public static final Rect ANVIL_ARROW = new Rect(102, 48, 22, 15);
    /** The anvil's rename field, vanilla's sprite box ({@code AnvilScreen.renderBg}: 110 x 16 at 59, 20); the kit's face fills the same. */
    public static final Rect ANVIL_FIELD = new Rect(59, 20, 110, 16);
    /**
     * What the anvil's unbordered {@code EditBox} draws ({@code AnvilScreen.subInit} places it 103 x 12 at 62, 24): its text from its top
     * and the caret from a row above that to 10 below ({@code EditBox.renderWidget}), so 103 x 11 at 62, 23, inside the field's edge.
     */
    public static final Rect ANVIL_EDIT_BOX = new Rect(62, 23, 103, 11);
    /** The anvil's error box ({@code AnvilScreen.renderErrorIcon}: 28 x 21 at 99, 45), round the arrow. */
    public static final Rect ANVIL_ERROR = new Rect(99, 45, 28, 21);
    /** The smithing table's hammer box: vanilla's 30 x 31 at 7, 7 less its bottom row, clear of the title at x 44. */
    public static final Rect SMITHING_HAMMER = new Rect(7, 7, HAMMER, HAMMER);
    /** The smithing table's arrow to its result: vanilla's 22 x 15, which is JEI's smithing recipe area on that screen too. */
    public static final Rect SMITHING_ARROW = new Rect(68, 49, 22, 15);
    /** The smithing table's error box ({@code SmithingScreen.renderErrorIcon}: 28 x 21 at 65, 46), round the arrow. */
    public static final Rect SMITHING_ERROR = new Rect(65, 46, 28, 21);
    /** The side of the refused mark's cross ({@link #refused}): taller than the arrow, so it reads as crossing it out. */
    public static final int REFUSED_CROSS = 19;

    /**
     * The fixed marks of one item-combiner screen, in its image's coordinates: the hammer's box, the plus's (null where there is none:
     * the smithing table) and the arrow's.
     */
    public record CombinerMarks(Rect hammer, Rect plus, Rect arrow) {}

    /** The anvil's marks ({@link VanillaKitLayout#ANVIL_TEXTURE}). */
    public static final CombinerMarks ANVIL = new CombinerMarks(ANVIL_HAMMER, ANVIL_PLUS, ANVIL_ARROW);
    /** The smithing table's marks ({@link VanillaKitLayout#SMITHING_TEXTURE}). */
    public static final CombinerMarks SMITHING = new CombinerMarks(SMITHING_HAMMER, null, SMITHING_ARROW);

    /**
     * The marks for the texture an {@code ItemCombinerScreen} passes: the anvil's or the smithing table's, by vanilla's own texture id
     * ({@link VanillaKitLayout#COMBINER_TEXTURES}), or null for any other, which then keeps its art.
     */
    public static CombinerMarks combinerMarks(String texture) {
        if (VanillaKitLayout.ANVIL_TEXTURE.equals(texture)) {
            return ANVIL;
        }
        return VanillaKitLayout.SMITHING_TEXTURE.equals(texture) ? SMITHING : null;
    }

    /**
     * A plus filling the w x h box at x, y: a bar across its middle rows and the upright above and below it, each a third of the box (odd,
     * so it sits on the middle), as three rectangles sharing no pixel.
     */
    public static List<Rect> plus(int x, int y, int width, int height) {
        int across = Math.max(1, (height / 4) | 1);
        int upright = Math.max(1, (width / 4) | 1);
        int barTop = y + (height - across) / 2;
        int uprightLeft = x + (width - upright) / 2;
        return List.of(new Rect(x, barTop, width, across), new Rect(uprightLeft, y, upright, barTop - y),
                new Rect(uprightLeft, barTop + across, upright, y + height - barTop - across));
    }

    /** {@link #plus(int, int, int, int)} filling the box {@code at}. */
    public static List<Rect> plus(Rect at) {
        return plus(at.x(), at.y(), at.width(), at.height());
    }

    /**
     * The refused mark in the error box at x, y of w x h (the anvil's and smithing table's, where vanilla draws its error sprite over the
     * arrow): a cross ({@link #crossIn}) of {@link #REFUSED_CROSS}, or the box's height if less, centred on the box, over the arrow.
     */
    public static List<Rect> refused(int x, int y, int width, int height) {
        int side = Math.min(REFUSED_CROSS, Math.min(width, height));
        return crossIn(x + (width - side) / 2, y + (height - side) / 2, side);
    }

    /*
     * The hammer, designed fresh in its HAMMER square: a handle from the bottom left up to the head, at 45 degrees, and the head across the
     * handle's top end, each a rotated rectangle filled where a pixel's centre falls inside it. Both in the square's own coordinates.
     */
    /** The head's centre, half length along its axis (down to the right) and half thickness across it. */
    private static final double HEAD_X = 20;
    private static final double HEAD_Y = 10;
    private static final double HEAD_HALF_LENGTH = 8;
    private static final double HEAD_HALF_THICK = 4;
    /** The handle's foot (its end at the bottom left) and half thickness; it runs up to the head's centre. */
    private static final double HANDLE_X = 3;
    private static final double HANDLE_Y = 27;
    private static final double HANDLE_HALF_THICK = 1.6;

    /** The hammer's head in its {@link #HAMMER} square at x, y: one rectangle a row. */
    public static List<Rect> hammerHead(int x, int y) {
        return runs(x, y, HAMMER, HAMMER, VanillaMarkShapes::inHead);
    }

    /** The hammer's handle in its {@link #HAMMER} square at x, y, up to the head and not under it: one or two rectangles a row. */
    public static List<Rect> hammerHandle(int x, int y) {
        return runs(x, y, HAMMER, HAMMER, (px, py) -> inHandle(px, py) && !inHead(px, py));
    }

    private static boolean inHead(double px, double py) {
        double dx = px - HEAD_X;
        double dy = py - HEAD_Y;
        // Its axis runs down to the right, (1, 1); across it is (1, -1), the handle's way.
        double along = (dx + dy) / Math.sqrt(2);
        double across = (dx - dy) / Math.sqrt(2);
        return Math.abs(along) <= HEAD_HALF_LENGTH && Math.abs(across) <= HEAD_HALF_THICK;
    }

    private static boolean inHandle(double px, double py) {
        double dx = px - HANDLE_X;
        double dy = py - HANDLE_Y;
        double length = Math.hypot(HEAD_X - HANDLE_X, HEAD_Y - HANDLE_Y);
        double along = (dx - dy) / Math.sqrt(2);
        double across = (dx + dy) / Math.sqrt(2);
        return along >= 0 && along <= length && Math.abs(across) <= HANDLE_HALF_THICK;
    }

    /** A shape over a w x h box at x, y as runs of pixels a row, a pixel in when its centre is: no pixel in two runs. */
    static List<Rect> runs(int x, int y, int width, int height, java.util.function.BiPredicate<Double, Double> in) {
        List<Rect> rects = new ArrayList<>();
        for (int row = 0; row < height; row++) {
            int start = -1;
            for (int column = 0; column <= width; column++) {
                boolean filled = column < width && in.test(column + 0.5, row + 0.5);
                if (filled && start < 0) {
                    start = column;
                } else if (!filled && start >= 0) {
                    rects.add(new Rect(x + start, y + row, column - start, 1));
                    start = -1;
                }
            }
        }
        return rects;
    }

    private VanillaMarkShapes() {}

    /**
     * The built part of tier {@code tier}'s mark in its 19 x 20 box at x, y ({@link #BEACON_TIERS}): the beam (1 px up the middle), the
     * beacon on top (3 x 3) and the top {@code tier} of the pyramid's {@link #BEACON_LAYERS} layers, each 2 px tall, 4 px wider than the one
     * above, a row apart, the widest the box's width at its foot ({@link #tierLayer}). The rest of the layers are {@link #tierUnbuilt}.
     * Designed fresh: a stepped pyramid whose built layers count the tier.
     */
    public static List<Rect> tierBuilt(int x, int y, int tier) {
        List<Rect> rects = new ArrayList<>();
        rects.add(new Rect(x + 9, y, 1, 5));
        rects.add(new Rect(x + 8, y + 5, 3, 3));
        for (int layer = 0; layer < Math.min(tier, BEACON_LAYERS); layer++) {
            rects.add(tierLayer(x, y, layer));
        }
        return rects;
    }

    /** The layers of tier {@code tier}'s mark below its built ones ({@link #tierBuilt}): none for tier 4. */
    public static List<Rect> tierUnbuilt(int x, int y, int tier) {
        List<Rect> rects = new ArrayList<>();
        for (int layer = Math.max(tier, 0); layer < BEACON_LAYERS; layer++) {
            rects.add(tierLayer(x, y, layer));
        }
        return rects;
    }

    /** Layer {@code layer} (0 the top) of a tier mark's pyramid in its box at x, y: 7 + 4 x layer wide, centred, 2 tall, from row 9 + 3 x layer. */
    static Rect tierLayer(int x, int y, int layer) {
        int width = 7 + 4 * layer;
        return new Rect(x + (19 - width) / 2, y + 9 + 3 * layer, width, 2);
    }

    /**
     * A 1 px slash from the bottom left of the box {@code at} to its top right, as one rectangle a column ({@link #BEACON_SLASHES}): the
     * box's height shared out over its columns, the right column at the top. Designed fresh.
     */
    public static List<Rect> slash(Rect at) {
        List<Rect> rects = new ArrayList<>(at.width());
        for (int column = 0; column < at.width(); column++) {
            int from = column * at.height() / at.width();
            int to = (column + 1) * at.height() / at.width();
            rects.add(new Rect(at.x() + at.width() - 1 - column, at.y() + from, 1, to - from));
        }
        return rects;
    }

    /**
     * The confirm button's tick in the {@link #BEACON_ICON} px icon box at x, y: a short stroke down to the right, then a long one up to
     * the right, 2 px tall in each of its twelve columns, one rectangle a column. Designed fresh.
     */
    public static List<Rect> tick(int x, int y) {
        int[] tops = {9, 10, 11, 12, 11, 10, 9, 8, 7, 6, 5, 4};
        List<Rect> rects = new ArrayList<>(tops.length);
        for (int column = 0; column < tops.length; column++) {
            rects.add(new Rect(x + 3 + column, y + tops[column], 1, 2));
        }
        return rects;
    }

    /** The side of the cancel button's cross ({@link #cross}), centred in the icon box. */
    public static final int BEACON_CROSS = 10;

    /**
     * The cancel button's cross in the {@link #BEACON_ICON} px icon box at x, y: two 2 px strokes corner to corner of a {@link #BEACON_CROSS}
     * px square in its middle (each a run of 2 x 2 steps), each row's pixels as one or two runs, so no pixel is filled twice. Designed fresh.
     */
    public static List<Rect> cross(int x, int y) {
        return crossIn(x + (BEACON_ICON - BEACON_CROSS) / 2, y + (BEACON_ICON - BEACON_CROSS) / 2, BEACON_CROSS);
    }

    /**
     * Two 2 px strokes corner to corner of the square of {@code side} at left, top (each a run of 2 x 2 steps), each row's pixels as one
     * or two runs, so no pixel is filled twice: the beacon's cancel ({@link #cross}) and the anvil's and smithing table's refused mark
     * ({@link #refused}).
     */
    public static List<Rect> crossIn(int left, int top, int side) {
        List<Rect> rects = new ArrayList<>();
        for (int row = 0; row < side; row++) {
            // The falling stroke's columns in this row, then the rising one's, its mirror.
            int aFrom = Math.max(0, row - 1);
            int aTo = Math.min(side - 1, row + 1);
            int bFrom = Math.max(0, side - 2 - row);
            int bTo = Math.min(side - 1, side - row);
            if (bFrom > aTo + 1 || aFrom > bTo + 1) {
                rects.add(new Rect(left + aFrom, top + row, aTo - aFrom + 1, 1));
                rects.add(new Rect(left + bFrom, top + row, bTo - bFrom + 1, 1));
            } else {
                int from = Math.min(aFrom, bFrom);
                int to = Math.max(aTo, bTo);
                rects.add(new Rect(left + from, top + row, to - from + 1, 1));
            }
        }
        return rects;
    }

    /**
     * The flame, whole, in the 14 x 14 box at x, y ({@link #FURNACE_FLAME}): one rectangle a row, or one for a run of rows of the same
     * width ({@link #FLAME_ROWS}), sharing no pixel.
     */
    public static List<Rect> flame(int x, int y) {
        List<Rect> rects = new ArrayList<>();
        int box = FLAME_ROWS.length;
        int row = 0;
        while (row < box) {
            int width = FLAME_ROWS[row];
            int run = 1;
            while (row + run < box && FLAME_ROWS[row + run] == width) {
                run++;
            }
            rects.add(new Rect(x + (box - width) / 2, y + row, width, run));
            row += run;
        }
        return rects;
    }

    /**
     * The lit part of the flame in the box at x, y: its rows from the bottom up, {@code lit} of {@code full} (vanilla's lit sprite height
     * of its 14, the wrapped call's {@code vHeight} and texture height, so vanilla's fuel maths is not repeated here), rounded up so a
     * flame that burns at all shows at least one row. None for {@code lit} 0 or less; the whole flame from {@code full} up.
     */
    public static List<Rect> flameLit(int x, int y, int lit, int full) {
        int box = FLAME_ROWS.length;
        return below(flame(x, y), y + box - revealed(lit, full, box));
    }

    /**
     * The filled part of the cook arrow, the arrow's box at {@code arrow} on screen: its columns from the left, {@code filled} of
     * {@code full} (vanilla's burn sprite width of its 24, the wrapped call's {@code uWidth} and texture width), rounded up. None for
     * {@code filled} 0 or less, so a furnace that is not cooking shows only the empty arrow; the whole arrow, tip and all, from
     * {@code full} up.
     */
    public static List<Rect> arrowFill(Rect arrow, int filled, int full) {
        return leftOf(arrowRight(arrow), arrow.x() + revealed(filled, full, arrow.width()));
    }

    /**
     * The kit's cook arrow on screen for vanilla's burn sprite box at spriteX, spriteY (the wrapped call's x less its u, its y less its v):
     * {@link #FURNACE_ARROW} where {@link #FURNACE_BURN_SPRITE} stands, so the arrow follows the screen wherever the recipe book moves it.
     */
    public static Rect furnaceArrowAt(int spriteX, int spriteY) {
        return new Rect(spriteX + FURNACE_ARROW.x() - FURNACE_BURN_SPRITE.x(), spriteY + FURNACE_ARROW.y() - FURNACE_BURN_SPRITE.y(),
                FURNACE_ARROW.width(), FURNACE_ARROW.height());
    }

    /** The brewing stand's empty trough's 1 px edge, round {@link #BREWING_TROUGH}, the fuel's outlet ending on its left side. */
    public static List<Rect> troughEdge() {
        Rect t = BREWING_TROUGH;
        return edge(new Rect(t.x() - 1, t.y() - 1, t.width() + 2, t.height() + 2));
    }

    /**
     * How far below the bubbles' box's top the glass starts: the screen's title stands just above that box, and a wall reaching up to it
     * read as touching the title's letters.
     */
    public static final int GLASS_DROP = 2;

    /**
     * The bubble column's glass: a 1 px wall each side of {@link #BREWING_BUBBLES}, from {@link #GLASS_DROP} below its top down to the
     * trough's edge, which it stands on.
     */
    public static List<Rect> bubbleGlass() {
        Rect b = BREWING_BUBBLES;
        int top = b.y() + GLASS_DROP;
        int tall = b.height() - GLASS_DROP;
        return List.of(new Rect(b.x() - 1, top, 1, tall), new Rect(b.x() + b.width(), top, 1, tall));
    }

    /** The tubes from the ingredient to the bottles: the left arm, the trunk and the right arm. */
    public static List<Rect> brewingTubes() {
        return List.of(BREWING_LEFT_ARM, BREWING_TRUNK, BREWING_RIGHT_ARM);
    }

    /**
     * The trough's lit part on screen, vanilla's fuel sprite box at boxX, boxY (the wrapped call's x less its u, its y less its v): from
     * the left, {@code filled} of {@code full} (the call's {@code uWidth} of its texture width, 18), rounded up; none for 0.
     */
    public static List<Rect> troughFill(int boxX, int boxY, int filled, int full) {
        int width = revealed(filled, full, BREWING_TROUGH.width());
        return width == 0 ? List.of() : List.of(new Rect(boxX, boxY, width, BREWING_TROUGH.height()));
    }

    /** All the bubbles in their box at x, y on screen ({@link #BUBBLE_DOTS}). */
    public static List<Rect> bubbles(int x, int y) {
        List<Rect> rects = new ArrayList<>(BUBBLE_DOTS.size());
        for (Rect dot : BUBBLE_DOTS) {
            rects.add(new Rect(x + dot.x(), y + dot.y(), dot.width(), dot.height()));
        }
        return rects;
    }

    /**
     * The bubbles shown, their box at x, y on screen (the wrapped call's x less its u, its y less its v): only the dots wholly inside the
     * bottom {@code shown} rows of {@code full} (the call's {@code vHeight} of its texture height, 29), so the column fills from the trough up
     * as vanilla's does, each dot whole or not at all. None for 0.
     */
    public static List<Rect> bubblesShown(int x, int y, int shown, int full) {
        int top = y + BREWING_BUBBLES.height() - revealed(shown, full, BREWING_BUBBLES.height());
        List<Rect> out = new ArrayList<>();
        for (Rect dot : bubbles(x, y)) {
            if (dot.y() >= top) {
                out.add(dot);
            }
        }
        return out;
    }

    /**
     * The brewing arrow's filled part, its box at {@code arrow} on screen: its rows from the top, {@code filled} of {@code full} (the call's
     * {@code vHeight} of its texture height, 28), rounded up; the whole arrow, tip and all, from {@code full} up; none for 0.
     */
    public static List<Rect> arrowDownFill(Rect arrow, int filled, int full) {
        return above(arrowDown(arrow), arrow.y() + revealed(filled, full, arrow.height()));
    }

    /**
     * An arrow pointing down that fills a box of w x h at x, y: {@link #arrowRight}'s shape turned, a shaft down the middle a third of the
     * width (odd, so it sits on the box's middle column) and a head of (w + 1) / 2 rows, each 2 px narrower than the one above.
     */
    public static List<Rect> arrowDown(int x, int y, int width, int height) {
        List<Rect> rects = new ArrayList<>();
        int head = (width + 1) / 2;
        int shaftHeight = height - head;
        int shaft = Math.max(1, (width / 3) | 1);
        if (shaftHeight > 0) {
            rects.add(new Rect(x + (width - shaft) / 2, y, shaft, shaftHeight));
        }
        for (int row = 0; row < head; row++) {
            int wide = width - 2 * row;
            if (wide <= 0) {
                break;
            }
            rects.add(new Rect(x + row, y + shaftHeight + row, wide, 1));
        }
        return rects;
    }

    /** {@link #arrowDown(int, int, int, int)} filling the box {@code at}. */
    public static List<Rect> arrowDown(Rect at) {
        return arrowDown(at.x(), at.y(), at.width(), at.height());
    }

    /**
     * The hint drawn over an empty brewing stand well, its item's top left at slotX, slotY: a bottle's outline over a bottle's well
     * (container slots 0 to {@link #BREWING_LAST_BOTTLE}), blaze powder over the fuel's ({@link #BREWING_FUEL_SLOT}), none over another
     * (row n1203i-da-vkit-brewing-hints).
     */
    public static List<Rect> brewingHint(int containerSlot, int slotX, int slotY) {
        if (containerSlot >= 0 && containerSlot <= BREWING_LAST_BOTTLE) {
            return bottle(slotX, slotY);
        }
        return containerSlot == BREWING_FUEL_SLOT ? blaze(slotX, slotY) : List.of();
    }

    /**
     * A bottle's 1 px outline in the 16 px item square at x, y: a lip, a narrow neck, sloping shoulders, a round body and a flat foot, its
     * pixels shared by no two rectangles. Designed fresh.
     */
    public static List<Rect> bottle(int x, int y) {
        int[][] parts = {{5, 2, 6, 1}, {6, 3, 1, 3}, {9, 3, 1, 3}, {5, 6, 1, 1}, {10, 6, 1, 1}, {4, 7, 1, 1}, {11, 7, 1, 1}, {3, 8, 1, 5},
                {12, 8, 1, 5}, {4, 13, 1, 1}, {11, 13, 1, 1}, {5, 14, 6, 1}};
        return offset(parts, x, y);
    }

    /**
     * Blaze powder in the 16 px item square at x, y: a low heap's 1 px outline with four sparks rising off it, its pixels shared by no two
     * rectangles. Designed fresh.
     */
    public static List<Rect> blaze(int x, int y) {
        int[][] parts = {{3, 13, 10, 1}, {4, 12, 1, 1}, {11, 12, 1, 1}, {5, 11, 1, 1}, {10, 11, 1, 1}, {6, 10, 4, 1}, {7, 6, 2, 2},
                {4, 7, 1, 1}, {11, 5, 1, 1}, {8, 3, 1, 1}};
        return offset(parts, x, y);
    }

    private static List<Rect> offset(int[][] parts, int x, int y) {
        List<Rect> rects = new ArrayList<>(parts.length);
        for (int[] part : parts) {
            rects.add(new Rect(x + part[0], y + part[1], part[2], part[3]));
        }
        return rects;
    }

    /** The parts of {@code rects} above row {@code bottom} (each cut there), in order; a rect wholly at or below it is left out. */
    public static List<Rect> above(List<Rect> rects, int bottom) {
        List<Rect> out = new ArrayList<>();
        for (Rect rect : rects) {
            int to = Math.min(rect.y() + rect.height(), bottom);
            if (to > rect.y()) {
                out.add(new Rect(rect.x(), rect.y(), rect.width(), to - rect.y()));
            }
        }
        return out;
    }

    /**
     * Whether two rectangles meet side to side: they share no pixel, and one's edge runs along the other's for at least a pixel (a tube
     * ending on a well's edge pixel). A corner touch alone is not meeting.
     */
    public static boolean abut(Rect a, Rect b) {
        if (overlaps(a, b)) {
            return false;
        }
        boolean xShared = a.x() < b.x() + b.width() && b.x() < a.x() + a.width();
        boolean yShared = a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
        boolean yTouch = a.y() + a.height() == b.y() || b.y() + b.height() == a.y();
        boolean xTouch = a.x() + a.width() == b.x() || b.x() + b.width() == a.x();
        return (xShared && yTouch) || (yShared && xTouch);
    }

    /** Whether no well overlaps any of {@code marks}: a mark group that would give way in part gives way whole ({@link #clear}). */
    public static boolean clearAll(List<Rect> marks, List<Rect> wells) {
        for (Rect mark : marks) {
            if (!clear(mark, wells)) {
                return false;
            }
        }
        return true;
    }

    /** How many of {@code size} pixels show for {@code part} of {@code full}: rounded up, at least 0 and at most {@code size}. */
    static int revealed(int part, int full, int size) {
        if (part <= 0 || full <= 0) {
            return 0;
        }
        if (part >= full) {
            return size;
        }
        return Math.min(size, (int) Math.ceil(part * (double) size / full));
    }

    /** The parts of {@code rects} at or below row {@code top} (each cut at that row), in order; a rect wholly above it is left out. */
    public static List<Rect> below(List<Rect> rects, int top) {
        List<Rect> out = new ArrayList<>();
        for (Rect rect : rects) {
            int from = Math.max(rect.y(), top);
            int to = rect.y() + rect.height();
            if (from < to) {
                out.add(new Rect(rect.x(), from, rect.width(), to - from));
            }
        }
        return out;
    }

    /** The parts of {@code rects} left of column {@code right} (each cut there), in order; a rect wholly right of it is left out. */
    public static List<Rect> leftOf(List<Rect> rects, int right) {
        List<Rect> out = new ArrayList<>();
        for (Rect rect : rects) {
            int to = Math.min(rect.x() + rect.width(), right);
            if (to > rect.x()) {
                out.add(new Rect(rect.x(), rect.y(), to - rect.x(), rect.height()));
            }
        }
        return out;
    }

    /**
     * An arrow pointing right that fills a box of w x h at x, y: a shaft through the middle, a third of the height (odd, so it sits on the
     * box's middle row), and a head of (h + 1) / 2 columns, each 2 px shorter than the one before, so its sides run at 45 degrees.
     */
    public static List<Rect> arrowRight(int x, int y, int width, int height) {
        List<Rect> rects = new ArrayList<>();
        int head = (height + 1) / 2;
        int shaftWidth = width - head;
        int shaft = Math.max(1, (height / 3) | 1);
        if (shaftWidth > 0) {
            rects.add(new Rect(x, y + (height - shaft) / 2, shaftWidth, shaft));
        }
        for (int column = 0; column < head; column++) {
            int tall = height - 2 * column;
            if (tall <= 0) {
                break;
            }
            rects.add(new Rect(x + shaftWidth + column, y + column, 1, tall));
        }
        return rects;
    }

    /** {@link #arrowRight(int, int, int, int)} filling the box {@code at}. */
    public static List<Rect> arrowRight(Rect at) {
        return arrowRight(at.x(), at.y(), at.width(), at.height());
    }

    /** The result well round a result slot whose item stands at slotX, slotY: {@link #RESULT_WELL} square, {@link #RESULT_INSET} out. */
    public static Rect resultWell(int slotX, int slotY) {
        return new Rect(slotX - RESULT_INSET, slotY - RESULT_INSET, RESULT_WELL, RESULT_WELL);
    }

    /** A result well's inside: the well less its 1 px edge, the 24 px the recipe book's ghost result tints. */
    public static Rect inside(Rect well) {
        return new Rect(well.x() + 1, well.y() + 1, well.width() - 2, well.height() - 2);
    }

    /** A result well's 1 px edge, as four rectangles: top, bottom, left and right, the sides between the top and the bottom. */
    public static List<Rect> edge(Rect well) {
        int x = well.x();
        int y = well.y();
        int w = well.width();
        int h = well.height();
        return List.of(new Rect(x, y, w, 1), new Rect(x, y + h - 1, w, 1), new Rect(x, y + 1, 1, h - 2), new Rect(x + w - 1, y + 1, 1, h - 2));
    }

    /**
     * A result well's dark inside less the 16 px middle where its slot's own kit 3 well is already dark ({@link VanillaKit#draw}), as four
     * rectangles round it: so the two meet edge to edge into one even well, with no darker square in the middle where they would overlap.
     */
    public static List<Rect> ring(Rect well) {
        Rect in = inside(well);
        int itemX = well.x() + RESULT_INSET;
        int itemY = well.y() + RESULT_INSET;
        int band = RESULT_INSET - 1;
        return List.of(new Rect(in.x(), in.y(), in.width(), band),
                new Rect(in.x(), itemY + ITEM, in.width(), in.y() + in.height() - itemY - ITEM),
                new Rect(in.x(), itemY, band, ITEM),
                new Rect(itemX + ITEM, itemY, in.x() + in.width() - itemX - ITEM, ITEM));
    }

    /**
     * A disabled slot's cross (the crafter's, row n1203i-da-vkit-crafter-marks), its item's top left at slotX, slotY: two 1 px diagonals
     * corner to corner of the {@link #ITEM} square less {@link #CROSS_INSET} on each side, one pixel each, with no pixel shared (the cross's
     * side is even, so its two lines pass between each other's pixels rather than meeting on one), so a fill with alpha is even all over.
     */
    public static List<Rect> slotOff(int slotX, int slotY) {
        List<Rect> rects = new ArrayList<>();
        int side = ITEM - 2 * CROSS_INSET;
        int left = slotX + CROSS_INSET;
        int top = slotY + CROSS_INSET;
        for (int step = 0; step < side; step++) {
            rects.add(new Rect(left + step, top + step, 1, 1));
            rects.add(new Rect(left + side - 1 - step, top + step, 1, 1));
        }
        return rects;
    }

    /**
     * The crafter's signal pip, solid, in the 16 px box at x, y ({@link #CRAFTER_SIGNAL}): a {@link #PIP} px square centred in it with its
     * four corner pixels cut, as three rectangles that share no pixel (the top row, the middle, the bottom row).
     */
    public static List<Rect> signalPip(int x, int y) {
        int left = x + (16 - PIP) / 2;
        int top = y + (16 - PIP) / 2;
        return List.of(new Rect(left + 1, top, PIP - 2, 1), new Rect(left, top + 1, PIP, PIP - 2), new Rect(left + 1, top + PIP - 1, PIP - 2, 1));
    }

    /**
     * The pip's outline, for the crafter unpowered: the edge of {@link #signalPip}'s shape, 1 px, as four rectangles that share no pixel
     * (the top and bottom rows, then the sides between them), its cut corners left open.
     */
    public static List<Rect> signalRing(int x, int y) {
        int left = x + (16 - PIP) / 2;
        int top = y + (16 - PIP) / 2;
        return List.of(new Rect(left + 1, top, PIP - 2, 1), new Rect(left + 1, top + PIP - 1, PIP - 2, 1), new Rect(left, top + 1, 1, PIP - 2),
                new Rect(left + PIP - 1, top + 1, 1, PIP - 2));
    }

    /*
     * The enchanting table ({@code EnchantmentScreen}'s 176 x 166 image; its slots: the item at 15, 47 and the lapis at 35, 47). Its three
     * option rows are vanilla's own 108 x 19 click rects at 60, 14 + 19 x row ({@code mouseClicked}), drawn at the wrapped sprite call's own
     * place, so the kit's row is exactly where a click takes it.
     */
    /** The pane round the three option rows: 1 px out from them on every side, so its edge frames them and the rows fill its inside. */
    public static final Rect ENCHANTING_OPTIONS = new Rect(59, 13, 110, 59);
    /**
     * The pane behind the book ({@code renderBook} draws it about 33, 31 of the image, over the background): above the item's and the lapis'
     * wells with a row clear of them, 4 px out from them on each side, its top level with the options' pane.
     */
    public static final Rect ENCHANTING_BOOK = new Rect(10, 13, 47, 31);
    /** An option row, vanilla's click rect ({@code EnchantmentScreen.mouseClicked}: 108 x 19 at 60, 14 + 19 x row), for row 0 to 2. */
    public static Rect enchantingRow(int row) {
        return new Rect(60, 14 + 19 * row, 108, 19);
    }

    /** A level chip's side: vanilla's 16 px level sprite, drawn 1 px in from its row's top left. */
    public static final int CHIP = 16;
    /** A level chip's pip: a square this wide. */
    public static final int CHIP_PIP = 4;
    /**
     * The top left of each pip of a level chip, from the chip's own top left, as a die shows its one, two and three: one in the middle, two
     * on a diagonal, three down the diagonal. Each set is centred on the chip's middle and keeps a pixel clear of its 1 px edge.
     */
    private static final int[][][] CHIP_PIPS = {
            {{6, 6}},
            {{3, 3}, {9, 9}},
            {{2, 2}, {6, 6}, {10, 10}}};

    /** A level chip's 1 px edge round its {@link #CHIP} square at x, y, as four rectangles that share no pixel. */
    public static List<Rect> chipEdge(int x, int y) {
        return List.of(new Rect(x, y, CHIP, 1), new Rect(x, y + CHIP - 1, CHIP, 1), new Rect(x, y + 1, 1, CHIP - 2),
                new Rect(x + CHIP - 1, y + 1, 1, CHIP - 2));
    }

    /** The pips of a level chip at x, y for an option's place {@code pips} (1 to 3; none for any other). */
    public static List<Rect> chipPips(int x, int y, int pips) {
        if (pips < 1 || pips > CHIP_PIPS.length) {
            return List.of();
        }
        List<Rect> rects = new ArrayList<>(pips);
        for (int[] pip : CHIP_PIPS[pips - 1]) {
            rects.add(new Rect(x + pip[0], y + pip[1], CHIP_PIP, CHIP_PIP));
        }
        return rects;
    }

    /**
     * The slots as the wells read them, with every slot {@code off} says is switched off (the crafter's disabled slots, by menu index)
     * marked as not shown, so it gets no well and is bare panel under its cross. The list keeps its order and size.
     */
    public static List<SlotSpot> switchedOff(List<SlotSpot> slots, IntPredicate off) {
        List<SlotSpot> out = new ArrayList<>(slots.size());
        for (int index = 0; index < slots.size(); index++) {
            SlotSpot slot = slots.get(index);
            out.add(off.test(index) ? new SlotSpot(slot.x(), slot.y(), false, slot.inPlayerInventory(), slot.locked(), slot.hasItem()) : slot);
        }
        return out;
    }

    /*
     * The grindstone (GrindstoneScreen's 176 x 166 image; its inputs at 49, 19 and 49, 40, the result 129, 34) and the cartography table
     * (CartographyTableScreen's 176 x 166; the map at 15, 15, the paper, map or pane at 15, 52, the result 145, 39). Laid out where vanilla's
     * marks stand and drawn as plain rectangles designed fresh: the grindstone's housing a thin outline, the arrows, the cartography table's
     * plus, and the map preview's cards and padlock (row n1203i-da-vkit-cartography).
     */
    /** The grindstone's arrow to its result, vanilla's 22 x 15: inside JEI's grindstone recipe area there (92, 31, 28 x 21). */
    public static final Rect GRINDSTONE_ARROW = new Rect(95, 34, 22, 15);
    /** The grindstone's error box ({@code GrindstoneScreen.renderBg}: 28 x 21 at 92, 31), round the arrow; JEI's recipe area is the same box. */
    public static final Rect GRINDSTONE_ERROR = new Rect(92, 31, 28, 21);
    /** The grindstone's housing: the body round both inputs' wells, vanilla's 34 x 45 at 40, 15, below the title's row. */
    public static final Rect GRINDSTONE_BODY = new Rect(40, 15, 34, 45);
    /** Its two legs, each 11 x 46, sharing a side column with the body and standing 11 px below it (vanilla's places). */
    public static final Rect GRINDSTONE_LEFT_LEG = new Rect(30, 25, 11, 46);
    public static final Rect GRINDSTONE_RIGHT_LEG = new Rect(73, 25, 11, 46);
    /** The cartography table's plus between its two inputs, vanilla's 13 x 13. */
    public static final Rect CARTOGRAPHY_PLUS = new Rect(16, 35, 13, 13);
    /** The cartography table's arrow, from the inputs to the preview, vanilla's 22 x 15. */
    public static final Rect CARTOGRAPHY_ARROW = new Rect(38, 34, 22, 15);
    /** The cartography table's error box ({@code CartographyTableScreen.renderBg}: 28 x 21 at 35, 31), round the arrow. */
    public static final Rect CARTOGRAPHY_ERROR = new Rect(35, 31, 28, 21);
    /*
     * Where CartographyTableScreen.renderResultingMap draws its cards (each sprite's box) and the map on each (128 px scaled by the call's
     * own factor, rounded up): the map alone or with a pane (66 x 66 at 67, 13; the map at 0.45, at 71, 17), the scaled map's (the same
     * card; the map at 0.226, at 85, 31) and the two copies (50 x 66 boxes at 83, 13 and 67, 29, of which vanilla's sprite fills the top
     * 50 x 50; the maps at 0.34, at 86, 16 and 70, 32).
     */
    /** The map card's box, for the map alone, with a pane, and scaled. */
    public static final Rect MAP_CARD = new Rect(67, 13, 66, 66);
    /** The map on it, alone or with a pane: 4 px in from the card's sides. */
    public static final Rect MAP_ART = new Rect(71, 17, 58, 58);
    /** The map on the scaled card: the old map, smaller, in the wider one's middle. */
    public static final Rect SCALED_MAP_ART = new Rect(85, 31, 29, 29);
    /** The copies' boxes and maps: the back one first, then the front one vanilla draws a step nearer. */
    public static final Rect COPY_BACK_CARD = new Rect(83, 13, 50, 66);
    public static final Rect COPY_BACK_ART = new Rect(86, 16, 44, 44);
    public static final Rect COPY_FRONT_CARD = new Rect(67, 29, 50, 66);
    public static final Rect COPY_FRONT_ART = new Rect(70, 32, 44, 44);
    /** How far the scaled map's dashed outline stands in from its card's outer side: inside the card's edge, round the wider area. */
    public static final int SCALED_DASH_INSET = 4;
    /** The dashed outline's dash and gap, in pixels along its line. */
    public static final int DASH = 3;
    public static final int DASH_GAP = 2;
    /** The padlock's box, vanilla's locked sprite's: 10 x 14, at the map card's bottom right (118, 60). */
    public static final Rect PADLOCK = new Rect(118, 60, 10, 14);

    /**
     * The grindstone's housing outline, 1 px, in the image: the body's four sides and each leg's three outer sides with its inner side below
     * the body (above it the body's side is the leg's), as rectangles sharing no pixel.
     */
    public static List<Rect> grindstoneHousing() {
        List<Rect> rects = new ArrayList<>(edge(GRINDSTONE_BODY));
        int bodyBottom = GRINDSTONE_BODY.y() + GRINDSTONE_BODY.height();
        for (Rect leg : List.of(GRINDSTONE_LEFT_LEG, GRINDSTONE_RIGHT_LEG)) {
            boolean left = leg.x() < GRINDSTONE_BODY.x();
            int outer = left ? leg.x() : leg.x() + leg.width() - 1;
            int inner = left ? leg.x() + leg.width() - 1 : leg.x();
            int bottom = leg.y() + leg.height() - 1;
            // The top stops short of the body's side, which runs through that pixel; the bottom runs the leg's whole width.
            rects.add(new Rect(left ? leg.x() : leg.x() + 1, leg.y(), leg.width() - 1, 1));
            rects.add(new Rect(leg.x(), bottom, leg.width(), 1));
            rects.add(new Rect(outer, leg.y() + 1, 1, bottom - leg.y() - 1));
            rects.add(new Rect(inner, bodyBottom, 1, bottom - bodyBottom));
        }
        return rects;
    }

    /**
     * A map preview card in vanilla's sprite box at x, y of w x h: the square of the box's width at its top left, so the copies' 50 x 66
     * boxes give 50 x 50 cards (the part vanilla's sprite fills) and no card reaches down over the inventory's wells.
     */
    public static Rect mapCard(int x, int y, int width, int height) {
        int side = Math.min(width, height);
        return new Rect(x, y, side, side);
    }

    /** {@link #mapCard(int, int, int, int)} for the sprite box {@code box}. */
    public static Rect mapCard(Rect box) {
        return mapCard(box.x(), box.y(), box.width(), box.height());
    }

    /** The card's face: the card less its 1 px edge ({@link #edge}), where its map lies. */
    public static Rect cardFace(Rect card) {
        return inside(card);
    }

    /**
     * The scaled map's dashed outline on its card ({@link #mapCard}): the square {@link #SCALED_DASH_INSET} in from the card's side, as
     * dashes of {@link #DASH} with gaps of {@link #DASH_GAP} walked round it clockwise from its top left, a dash that turns a corner split
     * there, so no pixel is filled twice.
     */
    public static List<Rect> scaledDashes(Rect card) {
        Rect line = new Rect(card.x() + SCALED_DASH_INSET, card.y() + SCALED_DASH_INSET, card.width() - 2 * SCALED_DASH_INSET,
                card.height() - 2 * SCALED_DASH_INSET);
        int right = line.x() + line.width() - 1;
        int bottom = line.y() + line.height() - 1;
        List<Rect> rects = new ArrayList<>();
        // Top left to right, the right side down, the bottom right to left, the left side up: each corner pixel walked once.
        int step = dashRun(rects, 0, line.x(), line.y(), 1, 0, line.width());
        step = dashRun(rects, step, right, line.y() + 1, 0, 1, line.height() - 1);
        step = dashRun(rects, step, right - 1, bottom, -1, 0, line.width() - 1);
        dashRun(rects, step, line.x(), bottom - 1, 0, -1, line.height() - 2);
        return rects;
    }

    /** One side of {@link #scaledDashes}: {@code count} pixels from x, y by dx, dy, those on a dash as runs; the walk's step after it. */
    private static int dashRun(List<Rect> rects, int step, int x, int y, int dx, int dy, int count) {
        int runStart = -1;
        for (int index = 0; index <= count; index++) {
            boolean on = index < count && (step + index) % (DASH + DASH_GAP) < DASH;
            if (on && runStart < 0) {
                runStart = index;
            } else if (!on && runStart >= 0) {
                int fromX = x + dx * runStart;
                int fromY = y + dy * runStart;
                int toX = x + dx * (index - 1);
                int toY = y + dy * (index - 1);
                rects.add(new Rect(Math.min(fromX, toX), Math.min(fromY, toY), Math.abs(toX - fromX) + 1, Math.abs(toY - fromY) + 1));
                runStart = -1;
            }
        }
        return step + count;
    }

    /**
     * The scaled map's own place on its card: a 1 px frame round where the smaller map is drawn ({@link #SCALED_MAP_ART}), at its offset
     * from the card's top left, so it reads as the old map inside the wider one even before the map's pixels are drawn.
     */
    public static List<Rect> scaledFrame(Rect card) {
        int dx = SCALED_MAP_ART.x() - MAP_CARD.x();
        int dy = SCALED_MAP_ART.y() - MAP_CARD.y();
        return edge(new Rect(card.x() + dx - 1, card.y() + dy - 1, SCALED_MAP_ART.width() + 2, SCALED_MAP_ART.height() + 2));
    }

    /**
     * The padlock, designed fresh in its {@link #PADLOCK} box, a row a string: {@code D} its face (a 2 px shackle on a body with a keyhole),
     * {@code #} the dark rim round it that keeps it readable on any map's pixels, and the keyhole; {@code .} bare (the corners and the
     * shackle's opening, where the card or the map shows).
     */
    private static final String[] PADLOCK_ROWS = {
            ".########.",
            ".#DDDDDD#.",
            ".#DDDDDD#.",
            ".#DD..DD#.",
            ".#DD..DD#.",
            "##DD##DD##",
            "#DDDDDDDD#",
            "#DDDDDDDD#",
            "#DDD##DDD#",
            "#DDD##DDD#",
            "#DDD##DDD#",
            "#DDDDDDDD#",
            "#DDDDDDDD#",
            "##########"};

    /** The padlock's face in its box at x, y: the shackle and the body, one run a row a piece ({@link #PADLOCK_ROWS}'s {@code D}). */
    public static List<Rect> padlockFace(int x, int y) {
        return glyphRuns(PADLOCK_ROWS, 'D', x, y);
    }

    /** The padlock's dark rim and keyhole in its box at x, y ({@link #PADLOCK_ROWS}'s {@code #}), sharing no pixel with its face. */
    public static List<Rect> padlockRim(int x, int y) {
        return glyphRuns(PADLOCK_ROWS, '#', x, y);
    }

    /** The runs of {@code mark} in a glyph's rows, the first row's first column at x, y: one rectangle a run, sharing no pixel. */
    private static List<Rect> glyphRuns(String[] rows, char mark, int x, int y) {
        List<Rect> rects = new ArrayList<>();
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            int col = 0;
            while (col < line.length()) {
                if (line.charAt(col) != mark) {
                    col++;
                    continue;
                }
                int from = col;
                while (col < line.length() && line.charAt(col) == mark) {
                    col++;
                }
                rects.add(new Rect(x + from, y + row, col - from, 1));
            }
        }
        return rects;
    }

    /*
     * The stonecutter (StonecutterScreen's 176 x 166 image; the input at 20, 33, the result 143, 33) and the loom (LoomScreen's 176 x 166;
     * the banner at 13, 26, the dye 33, 26, the pattern 23, 45, the result 143, 57). Each has a list of cells and a scroll strip, at the
     * places vanilla's own maths draws and clicks them (row n1203i-da-vkit-list-thumb): the list pane round the cells, the track under the
     * thumb's whole travel, and the loom's preview pane round the banner it draws.
     */
    /** The stonecutter's 4 x 3 recipe cells, 16 x 18 each, edge to edge: where {@code renderButtons} draws them (from 52, 14 + 2 - 1). */
    public static final Rect STONECUTTER_LIST = new Rect(52, 15, 64, 54);
    /** The loom's 4 x 4 pattern cells, 14 x 14 each, edge to edge, where {@code renderBg} draws and {@code mouseClicked} reads them. */
    public static final Rect LOOM_LIST = new Rect(60, 13, 56, 56);
    /** The stonecutter's recipe cell: 16 x 18, and its columns and rows. */
    public static final int RECIPE_CELL_WIDTH = 16;
    public static final int RECIPE_CELL_HEIGHT = 18;
    /** The loom's pattern cell, square. */
    public static final int PATTERN_CELL = 14;
    public static final int LIST_COLUMNS = 4;
    /** The scroll strip's width, the thumb's height and how far it travels: vanilla's {@code (int) (41 * scrollOffs)} on both screens. */
    public static final int SCROLL_STRIP = 12;
    public static final int THUMB = 15;
    public static final int THUMB_TRAVEL = 41;
    /**
     * The track under the thumb's whole travel, the strip's width at x 119, where both screens' {@code mouseClicked} starts its strip (from
     * the image's y 9): from the thumb's top at the list's top ({@code renderBg}: 15 on the stonecutter, 13 on the loom) down by the
     * thumb and its travel.
     */
    public static final Rect STONECUTTER_TRACK = new Rect(119, 15, SCROLL_STRIP, THUMB + THUMB_TRAVEL);
    public static final Rect LOOM_TRACK = new Rect(119, 13, SCROLL_STRIP, THUMB + THUMB_TRAVEL);
    /** The x of the click strip both screens' {@code mouseClicked} reads (12 wide from 119). */
    public static final int SCROLL_STRIP_X = 119;
    /** Where the loom draws its banner preview (a 20 x 40 flag from 139 + 12 - 10, 52 - 12 - 32 at 2/3 of 24 px a block). */
    public static final Rect LOOM_PREVIEW = new Rect(141, 8, 20, 40);
    /** The thumb's grip: three 1 px lines this wide, centred, two rows apart, in the thumb's middle. */
    public static final int GRIP = 6;

    /** A list's pane: the list's cells and a 1 px edge round them, outside the cells, so no cell covers it. */
    public static Rect listPane(Rect list) {
        return new Rect(list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2);
    }

    /** The thumb on {@code track} at vanilla's {@code scrollOffs} (0 to 1): the strip's width, {@link #THUMB} tall, down by its travel. */
    public static Rect thumb(Rect track, float scrollOffs) {
        return new Rect(track.x(), track.y() + (int) (THUMB_TRAVEL * scrollOffs), track.width(), THUMB);
    }

    /**
     * The stonecutter's recipe cell {@code index} of those shown (0 to 11, row by row), as {@code renderButtons} draws it: from the list's
     * 52, 14, the row's 18 px, plus 2, less 1.
     */
    public static Rect recipeCell(int index) {
        return new Rect(52 + index % LIST_COLUMNS * RECIPE_CELL_WIDTH, 14 + index / LIST_COLUMNS * RECIPE_CELL_HEIGHT + 2 - 1,
                RECIPE_CELL_WIDTH, RECIPE_CELL_HEIGHT);
    }

    /** Where the stonecutter's {@code mouseClicked} reads recipe {@code index} of those shown: 16 x 18 from 52, 14, a pixel above the cell. */
    public static Rect recipeClick(int index) {
        return new Rect(52 + index % LIST_COLUMNS * RECIPE_CELL_WIDTH, 14 + index / LIST_COLUMNS * RECIPE_CELL_HEIGHT, RECIPE_CELL_WIDTH,
                RECIPE_CELL_HEIGHT);
    }

    /** The loom's pattern cell {@code index} of those shown (0 to 15, row by row), where it is drawn and clicked alike. */
    public static Rect patternCell(int index) {
        return new Rect(60 + index % LIST_COLUMNS * PATTERN_CELL, 13 + index / LIST_COLUMNS * PATTERN_CELL, PATTERN_CELL, PATTERN_CELL);
    }

    /** A list cell's face at x, y of w x h: the cell less its right column and bottom row, the seam. */
    public static Rect cellFace(int x, int y, int width, int height) {
        return new Rect(x, y, width - 1, height - 1);
    }

    /**
     * A list cell's 1 px seam at x, y of w x h: its right column and its bottom row, darker, so cells laid edge to edge read apart and every
     * click still lands on the cell it shows; two rectangles sharing no pixel with each other or with the face.
     */
    public static List<Rect> cellSeam(int x, int y, int width, int height) {
        return List.of(new Rect(x + width - 1, y, 1, height), new Rect(x, y + height - 1, width - 1, 1));
    }

    /** The thumb's grip at x, y (the thumb's top left): three 1 px lines {@link #GRIP} wide, centred across it, rows 5, 7 and 9. */
    public static List<Rect> thumbGrip(int x, int y) {
        int left = x + (SCROLL_STRIP - GRIP) / 2;
        return List.of(new Rect(left, y + 5, GRIP, 1), new Rect(left, y + 7, GRIP, 1), new Rect(left, y + 9, GRIP, 1));
    }

    /*
     * The loom's three ghost glyphs, designed fresh in the 16 px item square, a row a string, '#' drawn: a banner hanging from its bar with a
     * swallowtail foot, a drop of dye, and a pattern sheet with a turned corner and a diamond on it. 1 px outlines, as the brewing stand's
     * hints are.
     */
    private static final String[] BANNER_GLYPH = {
            "................",
            ".##############.",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#..........#..",
            "..#....##....#..",
            "..#...#..#...#..",
            "..#..#....#..#..",
            "..####....####.."};
    private static final String[] DYE_GLYPH = {
            "................",
            ".......##.......",
            "......#..#......",
            "......#..#......",
            ".....#....#.....",
            ".....#....#.....",
            "....#......#....",
            "....#......#....",
            "...#........#...",
            "...#........#...",
            "...#........#...",
            "...#........#...",
            "....#......#....",
            ".....#....#.....",
            "......####......",
            "................"};
    private static final String[] PATTERN_GLYPH = {
            "................",
            "..#########.....",
            "..#.......##....",
            "..#.......#.#...",
            "..#.......####..",
            "..#..........#..",
            "..#....##....#..",
            "..#...#..#...#..",
            "..#..#....#..#..",
            "..#..#....#..#..",
            "..#...#..#...#..",
            "..#....##....#..",
            "..#..........#..",
            "..#..........#..",
            "..############..",
            "................"};

    /**
     * The loom's ghost glyph for vanilla's ghost sprite {@code sprite} in the 16 px item square at x, y: the banner's, the dye's or the
     * pattern's, as runs sharing no pixel; none for another id.
     */
    public static List<Rect> loomGhost(String sprite, int x, int y) {
        return switch (sprite) {
            case VanillaKitLayout.LOOM_BANNER_GHOST -> glyphRuns(BANNER_GLYPH, '#', x, y);
            case VanillaKitLayout.LOOM_DYE_GHOST -> glyphRuns(DYE_GLYPH, '#', x, y);
            case VanillaKitLayout.LOOM_PATTERN_GHOST -> glyphRuns(PATTERN_GLYPH, '#', x, y);
            default -> List.of();
        };
    }

    /*
     * The villager trade screen (MerchantScreen's 276 x 166 image; the two payments at 136, 37 and 162, 37, the result at 220, 37, the
     * player's inventory from 108, 84). Its trade list on the left is seven 88 x 20 buttons and a 6 px scroll strip, at the places vanilla's
     * own maths draws and clicks them (row n1203i-da-vkit-merchant).
     */
    /** The trade screen's image, which the kit's panel covers exactly. */
    public static final int MERCHANT_WIDTH = 276;
    public static final int MERCHANT_HEIGHT = 166;
    /** The seven trade buttons, 88 x 20 each, edge to edge down from 5, 18 ({@code MerchantScreen.init}: {@code topPos + 16 + 2}). */
    public static final Rect MERCHANT_LIST = new Rect(5, 18, 88, 140);
    /**
     * The scroll strip {@code mouseClicked} reads: from x 94, 6 wide, from y 18 down by {@code SCROLL_BAR_HEIGHT} 139 and one more row
     * ({@code mouseY <= topPos + 18 + 139 + 1}), as vanilla's thumb ({@code renderScroller}: 6 x 27 at 94, its top 18 to 18 + 113) stands.
     */
    public static final Rect MERCHANT_STRIP = new Rect(94, 18, 6, 140);
    /** The kit's thumb and track: 4 px wide, a pixel in from each side of vanilla's 6 px strip, so they sit on what a press grabs. */
    public static final int MERCHANT_THUMB_WIDTH = 4;
    /** The thumb's height and its travel, vanilla's: 27 px, down by at most 113 ({@code renderScroller}). */
    public static final int MERCHANT_THUMB = 27;
    public static final int MERCHANT_THUMB_TRAVEL = 113;
    /** The track under the thumb's whole travel: x 95, 4 wide, from 18 down by the thumb and its travel. */
    public static final Rect MERCHANT_TRACK = new Rect(95, 18, MERCHANT_THUMB_WIDTH, MERCHANT_THUMB + MERCHANT_THUMB_TRAVEL);
    /** The big arrow from the payments to the result, 22 x 15, 3 px inside the box vanilla's sold-out cross fills. */
    public static final Rect MERCHANT_ARROW = new Rect(185, 38, 22, 15);
    /** Where vanilla draws its sold-out cross ({@code renderBg}: 28 x 21 at 83 + 99, 35), round the arrow. */
    public static final Rect MERCHANT_ERROR = new Rect(182, 35, 28, 21);
    /** A trade row's small arrow, vanilla's 10 x 9 between the payments and the result. */
    public static final int TRADE_ARROW_WIDTH = 10;
    public static final int TRADE_ARROW_HEIGHT = 9;

    /** The trade list's pane: the seven buttons and a 1 px edge round them, outside the buttons, so no button covers it. */
    public static Rect merchantPane() {
        return listPane(MERCHANT_LIST);
    }

    /** The kit's thumb in place of vanilla's 6 x 27 scroller sprite at x, y: a pixel in from its left, {@link #MERCHANT_THUMB_WIDTH} wide. */
    public static Rect merchantThumb(int spriteX, int spriteY) {
        return new Rect(spriteX + (6 - MERCHANT_THUMB_WIDTH) / 2, spriteY, MERCHANT_THUMB_WIDTH, MERCHANT_THUMB);
    }

    /**
     * Where {@code MerchantScreen.renderScroller} puts its thumb's top, in the image, for {@code offers} trades scrolled by {@code scrollOff}:
     * vanilla's own sums, for the tests (the kit draws at the wrapped call's place), so the thumb is checked at every place it stands.
     */
    public static int merchantThumbTop(int offers, int scrollOff) {
        int steps = offers + 1 - 7;
        if (steps <= 1) {
            return 18;
        }
        int spare = 139 - (27 + (steps - 1) * 139 / steps);
        int step = 1 + spare / steps + 139 / steps;
        int down = Math.min(MERCHANT_THUMB_TRAVEL, scrollOff * step);
        if (scrollOff == steps - 1) {
            down = MERCHANT_THUMB_TRAVEL;
        }
        return 18 + down;
    }

    /** A trade row's small arrow at x, y on screen ({@link #arrowRight}, 10 x 9). */
    public static List<Rect> tradeArrow(int x, int y) {
        return arrowRight(x, y, TRADE_ARROW_WIDTH, TRADE_ARROW_HEIGHT);
    }

    /*
     * The horse, donkey, mule and llama screen (HorseInventoryScreen's 176 x 166 image; the saddle slot at 8, 18, the armour or carpet slot
     * at 8, 36, the chest's 3 rows of up to 5 columns from 80, 18, the player's inventory from 8, 84). The animal stands in its preview,
     * which renderEntityInInventoryFollowsMouse clips to 26, 18 to 78, 70 (row n1203i-da-vkit-horse).
     */
    /** The horse screen's image, which the kit's panel covers exactly. */
    public static final int HORSE_WIDTH = 176;
    public static final int HORSE_HEIGHT = 166;
    /** The preview's pane: vanilla's clip (26, 18 to 78, 70) and a 1 px edge round it, 25, 17 to 79, 71. */
    public static final Rect HORSE_PREVIEW = new Rect(25, 17, 54, 54);
    /** {@code HorseInventoryMenu}'s first chest slot: the saddle and the armour slot come first ({@code SLOT_HORSE_INVENTORY_START}). */
    public static final int HORSE_CHEST_START = 2;

    /**
     * The chest's pane on the horse screen: a 1 px edge just outside the wells of the chest's shown slots (the menu's slots from
     * {@link #HORSE_CHEST_START} that are not the player's), or null when the animal carries no chest, so a horse shows no empty pane.
     */
    public static Rect horseChestPane(List<VanillaKitLayout.SlotSpot> slots) {
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (int index = HORSE_CHEST_START; index < slots.size(); index++) {
            VanillaKitLayout.SlotSpot slot = slots.get(index);
            if (slot.inPlayerInventory() || !slot.active()) {
                continue;
            }
            left = Math.min(left, slot.x() - 1);
            top = Math.min(top, slot.y() - 1);
            right = Math.max(right, slot.x() - 1 + VanillaKitLayout.WELL);
            bottom = Math.max(bottom, slot.y() - 1 + VanillaKitLayout.WELL);
        }
        if (left == Integer.MAX_VALUE) {
            return null;
        }
        return listPane(new Rect(left, top, right - left, bottom - top));
    }

    /*
     * The horse screen's three hints, designed fresh in the 16 px item square, a row a string, '#' drawn: a saddle from the side with its
     * stirrup hanging, a horse's head plate (a chamfron) with its ear guards and eye holes, and a llama's carpet with its fringe. 1 px
     * outlines, as the loom's and the brewing stand's hints are.
     */
    private static final String[] SADDLE_GLYPH = {
            "................",
            "................",
            ".##..........##.",
            ".#.#........#.#.",
            ".#..########..#.",
            ".#............#.",
            ".##############.",
            ".......##.......",
            ".......##.......",
            "......####......",
            ".....#....#.....",
            ".....#....#.....",
            ".....######.....",
            "................",
            "................",
            "................"};
    private static final String[] ARMOR_GLYPH = {
            "................",
            "...##......##...",
            "...#.#....#.#...",
            "...#..####..#...",
            "...#........#...",
            "...#.##..##.#...",
            "...#........#...",
            "....#......#....",
            "....#......#....",
            "....#..##..#....",
            ".....#....#.....",
            ".....#....#.....",
            ".....#....#.....",
            "......####......",
            "................",
            "................"};
    private static final String[] CARPET_GLYPH = {
            "................",
            "................",
            "................",
            "................",
            ".##############.",
            ".#............#.",
            ".#.#..#..#..#.#.",
            ".#............#.",
            ".#.#..#..#..#.#.",
            ".#............#.",
            ".##############.",
            "..#.#.#..#.#.#..",
            "..#.#.#..#.#.#..",
            "................",
            "................",
            "................"};

    /**
     * The horse screen's hint for vanilla's slot sprite {@code sprite} at x, y (the sprite's own 18 x 18 place, the slot's well), drawn in
     * the 16 px item square a pixel in: the saddle's, the horse armour's or the carpet's, as runs sharing no pixel; none for another id.
     */
    public static List<Rect> horseHint(String sprite, int x, int y) {
        return switch (sprite) {
            case VanillaKitLayout.HORSE_SADDLE -> glyphRuns(SADDLE_GLYPH, '#', x + 1, y + 1);
            case VanillaKitLayout.HORSE_ARMOR -> glyphRuns(ARMOR_GLYPH, '#', x + 1, y + 1);
            case VanillaKitLayout.HORSE_LLAMA_ARMOR -> glyphRuns(CARPET_GLYPH, '#', x + 1, y + 1);
            default -> List.of();
        };
    }

    /*
     * Vanilla's inventory screen (InventoryScreen's 176 x 166 image; the armour slots at 8, 8 to 8, 62, the offhand at 77, 62, the 2 x 2
     * grid from 98, 18, the result at 154, 28, the player's inventory from 8, 84). The player stands in its model pane, which
     * renderEntityInInventoryFollowsMouse clips to 26, 8 to 75, 78 (row n1203i-da-vkit-inventory).
     */
    /** The model's pane: vanilla's clip (26, 8 to 75, 78) and a 1 px edge round it, 25, 7 to 76, 79, between the armour and offhand wells. */
    public static final Rect INVENTORY_MODEL = new Rect(25, 7, 51, 72);
    /**
     * The inventory's arrow, where vanilla's stands (from 135, 29), between the grid's wells (to 133) and the result well (from 149), 2 px
     * clear of each; 13 px tall, odd, so its tip sits on one middle row, and over JEI's "Show all recipes" area there (137, 29, 10 x 13).
     */
    public static final Rect INVENTORY_ARROW = new Rect(135, 29, 12, 13);

    /*
     * The creative inventory (CreativeModeInventoryScreen's 195 x 136 image). renderTabButton draws each tab as a 26 x 32 sprite from 28
     * above the image's top (the top row) or from 4 above its foot (the bottom row), so vanilla's tab reaches 4 px into the image; the box a
     * click picks a tab in (checkTabClicked) is 26 x 32 from 32 above the top, or from the foot down. The scroll thumb, 12 x 15, travels
     * 95 px from 175, 18, and the strip a press grabs (insideScrollbar) is 14 x 112 there. The search box is an unbordered EditBox at 82, 6,
     * its tab's search width by 9. On the survival inventory tab the player stands in renderEntityInInventoryFollowsMouse's clip, 73, 6 to
     * 105, 49, and the bin is a slot at 173, 112. Row n1203i-da-vkit-creative.
     */
    /** The creative inventory's image. */
    public static final int CREATIVE_WIDTH = 195;
    public static final int CREATIVE_HEIGHT = 136;
    /** A creative tab's width, vanilla's. */
    public static final int TAB_WIDTH = 26;
    /** Vanilla's creative tab sprite's height, and how far into the image it reaches. */
    public static final int TAB_SPRITE = 32;
    public static final int TAB_INTO_IMAGE = 4;
    /** A kit tab's height: vanilla's sprite less the part over the image, so the tab stops at the panel's edge and never under it. */
    public static final int TAB_HEIGHT = TAB_SPRITE - TAB_INTO_IMAGE;
    /** The gap between a closed tab and the panel's edge, so only the open tab joins the panel (row n1203i-da-vkit-creative). */
    public static final int TAB_GAP = 1;
    /** The scroll thumb's travel: vanilla's track (112) less 17. */
    public static final int CREATIVE_THUMB_TRAVEL = 95;
    /** The scroll strip's track, the thumb's whole reach: 12 x 110 from 175, 18. */
    public static final Rect CREATIVE_TRACK = new Rect(175, 18, SCROLL_STRIP, THUMB + CREATIVE_THUMB_TRAVEL);
    /** The strip a press on the scroll bar grabs ({@code insideScrollbar}): 14 x 112 from 175, 18. */
    public static final Rect CREATIVE_SCROLL_CLICK = new Rect(175, 18, 14, 112);
    /** The survival inventory tab's model pane: vanilla's clip (73, 6 to 105, 49) and a 1 px edge, between the armour wells. */
    public static final Rect CREATIVE_MODEL = new Rect(72, 5, 34, 45);
    /** The search box's place on the search tab, as {@code init} builds it (its width is the tab's, 89 for vanilla's). */
    public static final Rect CREATIVE_SEARCH_BOX = new Rect(82, 6, 89, 9);

    /**
     * A kit tab for vanilla's tab sprite at spriteX, spriteY ({@code look} from {@link VanillaKitLayout#creativeTabLook}): vanilla's 26 px
     * wide, {@link #TAB_HEIGHT} tall, so it ends at the panel's edge (a top tab at the sprite's foot less 4, a bottom tab from the sprite's
     * top plus 4) and never lies under the see-through panel drawn over the closed tabs; a closed tab stops {@link #TAB_GAP} short of it.
     */
    public static Rect creativeTab(int spriteX, int spriteY, int look) {
        boolean top = (look & VanillaKitLayout.TAB_TOP) != 0;
        boolean open = (look & VanillaKitLayout.TAB_SELECTED) != 0;
        int y = top ? spriteY : spriteY + TAB_INTO_IMAGE;
        int height = TAB_HEIGHT;
        if (!open) {
            height -= TAB_GAP;
            if (!top) {
                y += TAB_GAP;
            }
        }
        return new Rect(spriteX, y, TAB_WIDTH, height);
    }

    /**
     * A kit tab's 1 px edge: a closed tab's all round; the open tab's three sides away from the panel, so its face runs into the panel's rim
     * and the two read as one.
     */
    public static List<Rect> tabEdge(Rect tab, int look) {
        if ((look & VanillaKitLayout.TAB_SELECTED) == 0) {
            return edge(tab);
        }
        int x = tab.x();
        int y = tab.y();
        int w = tab.width();
        int h = tab.height();
        if ((look & VanillaKitLayout.TAB_TOP) != 0) {
            return List.of(new Rect(x, y, w, 1), new Rect(x, y + 1, 1, h - 1), new Rect(x + w - 1, y + 1, 1, h - 1));
        }
        return List.of(new Rect(x, y + h - 1, w, 1), new Rect(x, y, 1, h - 1), new Rect(x + w - 1, y, 1, h - 1));
    }

    /** The scroll thumb where vanilla draws it at {@code scrollOffs} (0 to 1), in the image: 12 x 15 from 175, 18 plus its travel. */
    public static Rect creativeThumb(float scrollOffs) {
        return new Rect(CREATIVE_TRACK.x(), CREATIVE_TRACK.y() + (int) (CREATIVE_THUMB_TRAVEL * scrollOffs), SCROLL_STRIP, THUMB);
    }

    /**
     * The search box's face round vanilla's unbordered {@code EditBox} at boxX, boxY of boxWidth x boxHeight: 2 px out on the left and top,
     * 1 px past its right, as far as its foot plus 2, so the white text and caret vanilla draws sit inside the face's edge. Vanilla's box at
     * 82, 6 of 89 x 9 gives 80, 4 of 90 x 11, where vanilla's own field stands; a mod tab's wider search bar widens it.
     */
    public static Rect searchFace(int boxX, int boxY, int boxWidth, int boxHeight) {
        return new Rect(boxX - 2, boxY - 2, boxWidth + 1, boxHeight + 2);
    }

    /** The bin's cross on its well, the slot's item at slotX, slotY: two 2 px strokes corner to corner of the item square less 3 a side. */
    public static List<Rect> binCross(int slotX, int slotY) {
        return crossIn(slotX + CROSS_INSET, slotY + CROSS_INSET, ITEM - 2 * CROSS_INSET);
    }

    /*
     * The effect column right of an EffectRenderingInventoryScreen (vanilla's inventory, the creative inventory, a mod's screen built on
     * it): a box per effect, from the screen's top down, each yOffset below the last. Vanilla's own flag for a box with the name beside its
     * icon is called isSmall, but it means the wide box: 120 px when it is set, 32 px (the icon alone) when it is not.
     */
    /** An effect box's width with the name and time beside the icon (vanilla's isSmall set). */
    public static final int EFFECT_WIDE = 120;
    /** An effect box's width with the icon alone, the name in a tooltip (vanilla's isSmall not set). */
    public static final int EFFECT_NARROW = 32;
    /** An effect box's height, either way. */
    public static final int EFFECT_HEIGHT = 32;

    /** The effect box at x, y on screen: {@link #EFFECT_WIDE} wide with vanilla's flag set ({@code isSmall}, which means wide), else narrow. */
    public static Rect effectBox(int x, int y, boolean wide) {
        return new Rect(x, y, wide ? EFFECT_WIDE : EFFECT_NARROW, EFFECT_HEIGHT);
    }

    /**
     * The column's {@code count} boxes at x, from {@code top} down, each {@code step} below the last (vanilla's yOffset: 33, or less once
     * more than five effects must fit, so the boxes then overlap), in vanilla's drawing order: each later box lies over the one above it.
     */
    public static List<Rect> effectBoxes(int x, int top, int step, int count, boolean wide) {
        List<Rect> boxes = new ArrayList<>(Math.max(0, count));
        for (int index = 0; index < count; index++) {
            boxes.add(effectBox(x, top + index * step, wide));
        }
        return boxes;
    }

    /*
     * The lectern's book (BookViewScreen's 192 x 192 image, its top left at the screen's middle less 96 and y 2): one page, the page
     * indicator's line at y 16 (vanilla's screen y 18) ending at x 148, up to fourteen 9 px lines of text 114 wide from 36, 30 (screen y 32),
     * and the two page arrows, 23 x 13, at 43 and 116, y 157 (screen y 159). Row n1203i-da-vkit-lectern.
     */
    /** The book's image, square. */
    public static final int BOOK_SIZE = 192;
    /** The page's text: from the indicator's line to the fourteenth line's foot, 114 wide ({@code BookViewScreen}'s TEXT_WIDTH). */
    public static final Rect BOOK_TEXT = new Rect(36, 16, 114, 140);
    /** The page arrows' buttons ({@code createPageControlButtons}: x 43 and 116 of the image, screen y 159), {@code PageButton}'s 23 x 13. */
    public static final Rect BOOK_BACK = new Rect(43, 157, 23, 13);
    public static final Rect BOOK_FORWARD = new Rect(116, 157, 23, 13);
    /** A page arrow's button's size ({@code PageButton}). */
    public static final int PAGE_ARROW_WIDTH = 23;
    public static final int PAGE_ARROW_HEIGHT = 13;
    /** The arrow drawn on a page arrow's face: 11 x 7, centred in the 23 x 13 button, clear of its 1 px edge. */
    public static final int PAGE_GLYPH_WIDTH = 11;
    public static final int PAGE_GLYPH_HEIGHT = 7;

    /**
     * The kit's panel over the book, in the image: round the page's text and its two arrows, out by {@link Kit#THIN_MARGIN} (the thin
     * panel's frame and 4 px), one page where vanilla's art shows an open book.
     */
    public static Rect bookPanel() {
        int left = Math.min(BOOK_TEXT.x(), BOOK_BACK.x());
        int top = BOOK_TEXT.y();
        int right = Math.max(BOOK_TEXT.x() + BOOK_TEXT.width(), BOOK_FORWARD.x() + BOOK_FORWARD.width());
        int bottom = Math.max(BOOK_BACK.y() + BOOK_BACK.height(), BOOK_FORWARD.y() + BOOK_FORWARD.height());
        return new Rect(left - Kit.THIN_MARGIN, top - Kit.THIN_MARGIN, right - left + 2 * Kit.THIN_MARGIN, bottom - top + 2 * Kit.THIN_MARGIN);
    }

    /**
     * The arrow on a page arrow's face, its button's top left at x, y on screen: {@link #arrowRight} for forward, the same mirrored for
     * back, {@link #PAGE_GLYPH_WIDTH} x {@link #PAGE_GLYPH_HEIGHT} in the button's middle.
     */
    public static List<Rect> pageGlyph(int x, int y, boolean forward) {
        Rect box = new Rect(x + (PAGE_ARROW_WIDTH - PAGE_GLYPH_WIDTH) / 2, y + (PAGE_ARROW_HEIGHT - PAGE_GLYPH_HEIGHT) / 2, PAGE_GLYPH_WIDTH,
                PAGE_GLYPH_HEIGHT);
        List<Rect> right = arrowRight(box);
        if (forward) {
            return right;
        }
        List<Rect> left = new ArrayList<>(right.size());
        for (Rect rect : right) {
            left.add(new Rect(2 * box.x() + box.width() - rect.x() - rect.width(), rect.y(), rect.width(), rect.height()));
        }
        return left;
    }

    /** Whether two rectangles share a pixel. */
    public static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }

    /** Whether {@code inner} lies wholly within {@code outer}. */
    public static boolean within(Rect inner, Rect outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y() && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    /**
     * Whether a mark may be drawn at {@code mark}: no well overlaps it. A mod's menu on a vanilla screen class may put slots where vanilla's
     * mark stands, and the mark then gives way rather than draw over a slot.
     */
    public static boolean clear(Rect mark, List<Rect> wells) {
        for (Rect well : wells) {
            if (overlaps(mark, well)) {
                return false;
            }
        }
        return true;
    }
}
