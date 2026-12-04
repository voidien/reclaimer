package com.voidreclaimer.client.debug;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * The plain arithmetic of {@code /vrphoto twinsheet} ({@link TwinSheet}): which twins go on the sheet, which part of a shot is a twin's
 * panel, and where each panel stands on the sheet. No Minecraft object is touched here, so the unit tests read it as it is.
 */
public final class TwinSheetLayout {
    /** The words a twin's name starts with: the vanilla screens' twins ({@link VanillaScreens}), not our own screens. */
    public static final String TWIN_PREFIX = "vanilla_";
    /** The margin kept round a panel, in GUI pixels, and the strip over it where the label is drawn. */
    public static final int PAD = 6;
    public static final int LABEL_STRIP = 12;
    /** The gap between two panels on the sheet, in pixels. */
    public static final int GAP = 6;

    private TwinSheetLayout() {}

    /** One picture of the sheet: a twin's screen and, if not its plain picture, the state that asks for another look. */
    public record Shot(DebugScreens.Entry entry, @Nullable DebugScreens.State state) {
        /** What the label says, as {@code /vrphoto screen} takes it: {@code vanilla_horse} or {@code vanilla_horse saddled}. */
        public String label() {
            return state == null ? entry.name() : entry.name() + " " + state.name();
        }

        public java.util.function.Function<net.minecraft.client.Minecraft, net.minecraft.client.gui.screens.Screen> maker() {
            return state == null ? entry.make() : state.make();
        }
    }

    /** A part of an image, in pixels. */
    public record Rect(int x, int y, int w, int h) {}

    /** A panel's place on the sheet. */
    public record Placed(int x, int y) {}

    /** The sheet as a whole: its size and where each of its panels goes. */
    public record Sheet(int width, int height, List<Placed> places) {}

    /** Every twin in {@code entries}' order, each with its plain picture, and with {@code states} each of its states after it. */
    public static List<Shot> shots(List<DebugScreens.Entry> entries, boolean states) {
        List<Shot> shots = new ArrayList<>();
        for (DebugScreens.Entry entry : entries) {
            if (!entry.name().startsWith(TWIN_PREFIX)) {
                continue;
            }
            shots.add(new Shot(entry, null));
            if (states) {
                for (DebugScreens.State state : entry.states()) {
                    shots.add(new Shot(entry, state));
                }
            }
        }
        return shots;
    }

    /**
     * The part of a window shot that holds a panel and its margin: the panel's image from {@code left}, {@code top} of {@code xSize} by
     * {@code ySize} GUI pixels, {@link #PAD} round it and the label's strip over it, times the GUI scale, cut to the window.
     */
    public static Rect crop(int left, int top, int xSize, int ySize, int scale, int windowWidth, int windowHeight) {
        int x = Math.max(0, (left - PAD) * scale);
        int y = Math.max(0, (top - PAD - LABEL_STRIP) * scale);
        int right = Math.min(windowWidth, (left + xSize + PAD) * scale);
        int bottom = Math.min(windowHeight, (top + ySize + PAD) * scale);
        return new Rect(x, y, Math.max(1, right - x), Math.max(1, bottom - y));
    }

    /** A screen that is no container screen (a book) has no image to read: this much of the window's middle, in GUI pixels, is its panel. */
    public static final int FALLBACK_WIDTH = 220;

    /** The middle of a window {@code guiWidth} by {@code guiHeight} GUI pixels, whole height: the box of a screen with no image of its own. */
    public static Rect fallbackBox(int guiWidth, int guiHeight, int scale, int windowWidth, int windowHeight) {
        int left = Math.max(0, (guiWidth - FALLBACK_WIDTH) / 2);
        return crop(left, LABEL_STRIP + PAD, FALLBACK_WIDTH, Math.max(1, guiHeight - LABEL_STRIP - 2 * PAD), scale, windowWidth, windowHeight);
    }

    /**
     * The width a row of panels is filled to, so the sheet comes out about as wide as a 16 by 9 screen is tall: the area of every panel
     * with its gap, times 16 over 9, square-rooted; never narrower than the widest panel.
     */
    public static int rowWidth(List<Rect> sizes) {
        double area = 0;
        int widest = 1;
        for (Rect size : sizes) {
            area += (double) (size.w() + GAP) * (size.h() + GAP);
            widest = Math.max(widest, size.w());
        }
        return Math.max(widest + 2 * GAP, (int) Math.ceil(Math.sqrt(area * 16.0 / 9.0)));
    }

    /**
     * Where {@code sizes}' panels go: in order, left to right, a new row when the next panel would pass {@code rowWidth}; a row is as tall
     * as its tallest panel, with {@link #GAP} between and round, so no two panels touch whatever their sizes.
     */
    public static Sheet place(List<Rect> sizes, int rowWidth) {
        List<Placed> places = new ArrayList<>();
        int x = GAP;
        int y = GAP;
        int rowHeight = 0;
        int width = 2 * GAP;
        for (Rect size : sizes) {
            if (x > GAP && x + size.w() + GAP > rowWidth) {
                y += rowHeight + GAP;
                x = GAP;
                rowHeight = 0;
            }
            places.add(new Placed(x, y));
            x += size.w() + GAP;
            rowHeight = Math.max(rowHeight, size.h());
            width = Math.max(width, x);
        }
        return new Sheet(width, y + rowHeight + GAP, places);
    }

    /** The sheet's file name without its extension: {@code twin-sheet-NAME}, the name cut to letters, digits, dashes and underscores. */
    public static String fileName(@Nullable String name) {
        String clean = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        return clean.isEmpty() ? "twin-sheet" : "twin-sheet-" + clean;
    }
}
