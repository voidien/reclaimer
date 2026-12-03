package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.camera.OrbitCamera;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The body's toggles as a row of small icons at the top of its cluster (the UI redo, row n1202k-ui-hud-layout: SE's suit row of toggle
 * icons; docs/design/ui.md, "Redo (2026-12)"), lit when on and dim when off, always in the same order so each keeps its place: the
 * thrusters (X, or the creative thrusters key in creative), the dampener (Z), the orbit camera (O), and the black hole marks once one has
 * been found (their key is unbound by default). Not while seated: the body's toggles don't fly a Helm. The glyphs are placeholders drawn
 * from masks, as the HUD's marks are ({@link MarkerShape}), each draw its own colour, until the art swap. Hidden alone by its id
 * {@code toggle_icons} ({@link HiddenLayers#hides}).
 */
public final class ToggleIcons {
    public static final ResourceLocation ID = VoidReclaimer.id("toggle_icons");
    /** A glyph's side in pixels. */
    static final int SIZE = 7;
    /** The space between two glyphs. */
    static final int GAP = 3;
    /** The row's height: a glyph, a pixel over it and its shadow under it, in a text line's height so the plate's steps stay even. */
    static final int HEIGHT = HudPiece.ROW;
    static final int LIT = Kit.ACCENT;
    static final int DIM = Kit.DIM & 0x00FFFFFF | 0x99000000;
    private static final int SHADOW = 0xFF101418;

    /** One toggle's glyph: a fixed set, not an enum, as the HUD's marks are ({@link MarkerShape}). */
    public static final class Glyph {
        // A nozzle and its flame.
        public static final Glyph THRUSTERS = new Glyph("thrusters", ".#####.", "..###..", "..###..", ".#####.", "..#.#..", ".#.#.#.", "..#.#..");
        // Two wedges pressed against a bar: the drift held.
        public static final Glyph DAMPENER = new Glyph("dampener", ".......", "#..#..#", "##.#.##", "#######", "##.#.##", "#..#..#", ".......");
        // A camera.
        public static final Glyph ORBIT_CAMERA = new Glyph("orbit_camera", ".......", ".##....", "#######", "#.###.#", "#.#.#.#", "#.###.#", "#######");
        // The black hole's mark, a disc in a ring.
        public static final Glyph BLACK_HOLE_MARKS = new Glyph("black_hole_marks", "..###..", ".#...#.", "#.....#", "#..#..#", "#.....#", ".#...#.", "..###..");
        public static final List<Glyph> ALL = List.of(THRUSTERS, DAMPENER, ORBIT_CAMERA, BLACK_HOLE_MARKS);

        private final String name;
        private final List<String> rows;
        /** Each run of set pixels as {left, row, right}, from the glyph's top left, right exclusive. */
        private final List<int[]> spans;

        private Glyph(String name, String... rows) {
            if (rows.length != SIZE) {
                throw new IllegalArgumentException(name + " has " + rows.length + " rows, not " + SIZE);
            }
            List<int[]> out = new ArrayList<>();
            for (int y = 0; y < SIZE; y++) {
                String row = rows[y];
                if (row.length() != SIZE || !row.matches("[.#]+")) {
                    throw new IllegalArgumentException(name + " has a bad row: " + row);
                }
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
                    out.add(new int[] {start, y, x});
                }
            }
            this.name = name;
            this.rows = List.of(rows);
            this.spans = List.copyOf(out);
        }

        public String name() {
            return name;
        }

        /** The rows top first, '#' for a set pixel. */
        public List<String> rows() {
            return rows;
        }

        /** The fills that draw it: {left, row, right} from its top left, right exclusive. */
        List<int[]> spans() {
            return spans;
        }

        void draw(GuiGraphics graphics, int x, int y, int argb) {
            for (int[] span : spans) {
                graphics.fill(x + span[0], y + span[1], x + span[2], y + span[1] + 1, argb);
            }
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** A toggle shown in the row: its glyph and whether it is on. */
    public record Toggle(Glyph glyph, boolean on) {}

    private ToggleIcons() {}

    /**
     * The row's toggles, left to right, or none while seated. The black hole marks' toggle shows only where its marks would (deep space,
     * with one found): elsewhere its key does nothing to see. Pure, for the unit test.
     */
    static List<Toggle> toggles(boolean seated, boolean thrustersOn, boolean dampener, boolean orbitCamera, boolean blackHolesKnown,
            boolean marksShown) {
        if (seated) {
            return List.of();
        }
        List<Toggle> out = new ArrayList<>(4);
        out.add(new Toggle(Glyph.THRUSTERS, thrustersOn));
        out.add(new Toggle(Glyph.DAMPENER, dampener));
        out.add(new Toggle(Glyph.ORBIT_CAMERA, orbitCamera));
        if (blackHolesKnown) {
            out.add(new Toggle(Glyph.BLACK_HOLE_MARKS, marksShown));
        }
        return out;
    }

    /** The row's width for {@code count} icons. */
    static int width(int count) {
        return count <= 0 ? 0 : count * SIZE + (count - 1) * GAP;
    }

    /**
     * Whether the thrusters' switch is on: not switched off with X, and in creative switched on with the creative thrusters key. Not
     * whether they fire this moment (a Mech walking, no power): those the flight readout says in words.
     */
    static boolean thrustersOn(boolean switchedOff, boolean creative, boolean creativeThrusters) {
        return !switchedOff && (!creative || creativeThrusters);
    }

    /** The row for this player, or null when it shows nothing. */
    static HudPiece piece(Player player) {
        if (player.isSpectator()) {
            return null;
        }
        var settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
        var known = BlackHoleMarkLayer.known();
        List<Toggle> toggles = toggles(player.isPassenger(),
                thrustersOn(ThrusterFlight.switchedOff(player), player.isCreative(), settings.creativeThrusters()), settings.dampener(),
                OrbitCamera.isOn(), known.here() && !known.holes().isEmpty(), !BlackHoleMarkLayer.hidden());
        if (toggles.isEmpty()) {
            return null;
        }
        return new HudPiece(width(toggles.size()), HEIGHT, (graphics, x, y, room) -> {
            int left = x;
            for (Toggle toggle : toggles) {
                if (left + SIZE > x + room) {
                    return;
                }
                toggle.glyph().draw(graphics, left + 1, y + 2, SHADOW);
                toggle.glyph().draw(graphics, left, y + 1, toggle.on() ? LIT : DIM);
                left += SIZE + GAP;
            }
        });
    }
}
