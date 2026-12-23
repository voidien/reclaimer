package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The shape of a mark on the HUD, five pixels square and centred on the mark. Each kind of mark has its own shape, so a
 * mark reads by its shape as well as its colour (`docs/design/ui.md`, "Marker shapes"). A label goes 5 px under the mark
 * or 12 px over it, clear of the shape either way. The flight marks (prograde, retrograde, the docking target, the lead
 * marker) are larger, {@link #FLIGHT_SIZE} px square, and carry no label but the lead marker.
 */
public final class MarkerShape {
    public static final int SIZE = 5;
    public static final int HALF = SIZE / 2;
    /** The flight marks' size: a flight instrument's mark, larger than a thing's. */
    public static final int FLIGHT_SIZE = 11;

    public static final MarkerShape DOT = of("dot", ".....", ".###.", ".###.", ".###.", ".....");
    public static final MarkerShape SQUARE = of("square", "#####", "#####", "#####", "#####", "#####");
    public static final MarkerShape RING = of("ring", "#####", "#...#", "#...#", "#...#", "#####");
    public static final MarkerShape DIAMOND = of("diamond", "..#..", ".###.", "#####", ".###.", "..#..");
    public static final MarkerShape PLUS = of("plus", "..#..", "..#..", "#####", "..#..", "..#..");
    public static final MarkerShape CROSS = of("cross", "#...#", ".#.#.", "..#..", ".#.#.", "#...#");
    public static final MarkerShape TRIANGLE = of("triangle", "..#..", "..#..", ".###.", ".###.", "#####");
    public static final MarkerShape BARS = of("bars", ".#.#.", ".#.#.", ".#.#.", ".#.#.", ".#.#.");
    public static final MarkerShape BLOB = of("blob", ".###.", "#####", "#####", "#####", ".###.");

    /**
     * A debris rock (Storm Scanner, a watch drone): the full five pixels, drawn with a dark outline ({@link #drawOutlined}), as it is often
     * one among the stars at the screen's edge. It was a three-pixel dot, hard to find at GUI scale 2 (the owner, 2026-11-19,
     * n1119j-rock-mark-size).
     */
    public static final MarkerShape ROCK = BLOB;
    /** The outline round a mark drawn with {@link #drawOutlined}: opaque, so where its four copies overlap it stays one shade. */
    public static final int OUTLINE = 0xFF141414;
    /** An ore the Ore Prospector found. */
    public static final MarkerShape ORE = SQUARE;
    /** A dust cloud the Dust Sensor found. */
    public static final MarkerShape DUST_CLOUD = PLUS;
    /** A station the player named. */
    public static final MarkerShape STATION = RING;
    /** A vessel the HUD Link Mk II sees: a chevron. */
    public static final MarkerShape VESSEL = of("vessel", "..#..", ".###.", "##.##", "#...#", "#...#");
    /** A body the HUD Link Mk II sees: a small figure, its arms out. */
    public static final MarkerShape BODY = of("body", "..#..", "#####", "..#..", ".#.#.", "#...#");
    /** Where the body was lost. */
    public static final MarkerShape DEATH = CROSS;
    /** A relic the Relic Scanner heard. */
    public static final MarkerShape RELIC = DIAMOND;
    /** A wreck, a shell or home (the Wreck Finder); their colours tell them apart. */
    public static final MarkerShape WRECK = TRIANGLE;
    /** The way home on Earth: the return gate's two posts. */
    public static final MarkerShape GATE = BARS;
    /** A black hole found (black holes Phase 3): a disc in a ring, as it looks from far off. */
    public static final MarkerShape BLACK_HOLE = of("black_hole", ".###.", "#...#", "#.#.#", "#...#", ".###.");

    /** A block the player pinned to the HUD from the Control tab: a map pin, its head over its point (placeholder art). */
    public static final MarkerShape PIN = of("pin", ".###.", "##.##", ".###.", "..#..", "..#..");

    /** Where the Orbital Computer says to point the thrust for a circle: a hollow diamond round a dot, a target to put the nose on. */
    public static final MarkerShape BURN = of("burn", "..#..", ".#.#.", "#.#.#", ".#.#.", "..#..");
    /** A discovery under way (a comet, a rogue wreck, a rock shower): a hash, as of something to chart. Its entry's colour tells them apart. */
    public static final MarkerShape DISCOVERY = of("discovery", ".#.#.", "#####", ".#.#.", "#####", ".#.#.");
    /** The prograde mark (where a piloted ship is going): a ring with a dot and three fins, as a flight instrument draws it. */
    public static final MarkerShape PROGRADE = of("prograde", FLIGHT_SIZE,
            ".....#.....",
            ".....#.....",
            "....###....",
            "...#...#...",
            "..#.....#..",
            "###..#..###",
            "..#.....#..",
            "...#...#...",
            "....###....",
            "...........",
            "...........");
    /** The retrograde mark (where a piloted ship comes from): the prograde ring crossed through, without the fins. */
    public static final MarkerShape RETROGRADE = of("retrograde", FLIGHT_SIZE,
            "...........",
            "...........",
            "....###....",
            "...#...#...",
            "..#.#.#.#..",
            "..#..#..#..",
            "..#.#.#.#..",
            "...#...#...",
            "....###....",
            "...........",
            "...........");

    /** Where to point to meet the target contact: four corners, which the prograde ring fits into (code art). */
    public static final MarkerShape LEAD = of("lead", FLIGHT_SIZE,
            "###.....###",
            "#.........#",
            "#.........#",
            "...........",
            "...........",
            "...........",
            "...........",
            "...........",
            "#.........#",
            "#.........#",
            "###.....###");

    /** Every kind of mark, each of which must have a shape of its own. */
    public static final List<MarkerShape> KINDS = List.of(ROCK, ORE, DUST_CLOUD, STATION, DEATH, RELIC, WRECK, GATE, BLACK_HOLE, PIN, BURN, DISCOVERY);

    private final String name;
    private final List<String> rows;
    private final List<int[]> spans;

    private MarkerShape(String name, List<String> rows) {
        this.name = name;
        this.rows = rows;
        this.spans = spans(rows);
    }

    private static MarkerShape of(String name, String... rows) {
        return of(name, SIZE, rows);
    }

    /** A shape {@code size} px square (odd, so it centres on its mark), its rows top first, '#' for a set pixel. */
    static MarkerShape of(String name, int size, String... rows) {
        if (rows.length != size) {
            throw new IllegalArgumentException(name + " has " + rows.length + " rows, not " + size);
        }
        for (String row : rows) {
            if (row.length() != size || !row.matches("[.#]+")) {
                throw new IllegalArgumentException(name + " has a bad row: " + row);
            }
        }
        return new MarkerShape(name, List.of(rows));
    }

    /** Each run of set pixels in a row as {left, row, right}, offsets from the mark, right exclusive. */
    private static List<int[]> spans(List<String> rows) {
        int size = rows.size();
        int half = size / 2;
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            String row = rows.get(y);
            int x = 0;
            while (x < size) {
                if (row.charAt(x) != '#') {
                    x++;
                    continue;
                }
                int start = x;
                while (x < size && row.charAt(x) == '#') {
                    x++;
                }
                out.add(new int[] {start - half, y - half, x - half});
            }
        }
        return List.copyOf(out);
    }

    public String name() {
        return name;
    }

    /** How many pixels square it is: {@link #SIZE}, or {@link #FLIGHT_SIZE} for a flight mark. */
    public int size() {
        return rows.size();
    }

    /** The rows top first, '#' for a set pixel. */
    public List<String> rows() {
        return rows;
    }

    /** The fills that draw it: {left, row, right} offsets from the mark, right exclusive. */
    public List<int[]> spans() {
        return spans;
    }

    /** Draws the shape centred on (x, y). */
    public void draw(GuiGraphics graphics, int x, int y, int argb) {
        for (int[] span : spans) {
            graphics.fill(x + span[0], y + span[1], x + span[2], y + span[1] + 1, argb);
        }
    }

    /** Draws the shape centred on (x, y) inside a one-pixel ring of {@code outline}: the shape a pixel off each way, then the shape. */
    public void drawOutlined(GuiGraphics graphics, int x, int y, int argb, int outline) {
        draw(graphics, x - 1, y, outline);
        draw(graphics, x + 1, y, outline);
        draw(graphics, x, y - 1, outline);
        draw(graphics, x, y + 1, outline);
        draw(graphics, x, y, argb);
    }

    @Override
    public String toString() {
        return name;
    }
}
