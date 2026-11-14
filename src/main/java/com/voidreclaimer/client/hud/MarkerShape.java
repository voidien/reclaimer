package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The shape of a mark on the HUD, five pixels square and centred on the mark. Each kind of mark has its own shape, so a
 * mark reads by its shape as well as its colour (`docs/design/ui.md`, "Marker shapes"). A label goes 5 px under the mark
 * or 12 px over it, clear of the shape either way.
 */
public final class MarkerShape {
    public static final int SIZE = 5;
    public static final int HALF = SIZE / 2;

    public static final MarkerShape DOT = of("dot", ".....", ".###.", ".###.", ".###.", ".....");
    public static final MarkerShape SQUARE = of("square", "#####", "#####", "#####", "#####", "#####");
    public static final MarkerShape RING = of("ring", "#####", "#...#", "#...#", "#...#", "#####");
    public static final MarkerShape DIAMOND = of("diamond", "..#..", ".###.", "#####", ".###.", "..#..");
    public static final MarkerShape PLUS = of("plus", "..#..", "..#..", "#####", "..#..", "..#..");
    public static final MarkerShape CROSS = of("cross", "#...#", ".#.#.", "..#..", ".#.#.", "#...#");
    public static final MarkerShape TRIANGLE = of("triangle", "..#..", "..#..", ".###.", ".###.", "#####");
    public static final MarkerShape BARS = of("bars", ".#.#.", ".#.#.", ".#.#.", ".#.#.", ".#.#.");

    /** A debris rock (Storm Scanner): small, since there are many. */
    public static final MarkerShape ROCK = DOT;
    /** An ore the Ore Prospector found. */
    public static final MarkerShape ORE = SQUARE;
    /** A dust cloud the Dust Sensor found. */
    public static final MarkerShape DUST_CLOUD = PLUS;
    /** A station the player named. */
    public static final MarkerShape STATION = RING;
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

    /** Every kind of mark, each of which must have a shape of its own. */
    public static final List<MarkerShape> KINDS = List.of(ROCK, ORE, DUST_CLOUD, STATION, DEATH, RELIC, WRECK, GATE, BLACK_HOLE);

    private final String name;
    private final List<String> rows;
    private final List<int[]> spans;

    private MarkerShape(String name, List<String> rows) {
        this.name = name;
        this.rows = rows;
        this.spans = spans(rows);
    }

    private static MarkerShape of(String name, String... rows) {
        if (rows.length != SIZE) {
            throw new IllegalArgumentException(name + " has " + rows.length + " rows, not " + SIZE);
        }
        for (String row : rows) {
            if (row.length() != SIZE || !row.matches("[.#]+")) {
                throw new IllegalArgumentException(name + " has a bad row: " + row);
            }
        }
        return new MarkerShape(name, List.of(rows));
    }

    /** Each run of set pixels in a row as {left, row, right}, offsets from the mark, right exclusive. */
    private static List<int[]> spans(List<String> rows) {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < SIZE; y++) {
            String row = rows.get(y);
            int x = 0;
            while (x < SIZE) {
                if (row.charAt(x) != '#') {
                    x++;
                    continue;
                }
                int start = x;
                while (x < SIZE && row.charAt(x) == '#') {
                    x++;
                }
                out.add(new int[] {start - HALF, y - HALF, x - HALF});
            }
        }
        return List.copyOf(out);
    }

    public String name() {
        return name;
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

    @Override
    public String toString() {
        return name;
    }
}
