package com.voidreclaimer.client.render.holo;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.earth.Sectors;

/** What each part of a globe looks like (pure): which sector a cell shows, which shell panels stand, and the colours. */
public final class GlobeLook {
    public static final int EARTH_ROWS = 16;
    public static final int EARTH_COLS = 32;
    public static final int SHELL_ROWS = 12;
    public static final int SHELL_COLS = 24;
    /** The most satellites drawn: past this the swarm only gets its count in the caption. */
    public static final int MAX_SATELLITES = 200;
    /** A sector being restored now: the Planetary Grid's amber for work in progress ({@code Kit.CAUTION}, the owner's answer of 2026-11-07). */
    public static final int WORKING = Kit.CAUTION & 0xFFFFFF;
    /** A tower's needle and a Monolith's pillar, in the accent of the Earth marks ({@code Kit.ACCENT}). */
    public static final int MARK = Kit.ACCENT & 0xFFFFFF;

    private static final int RUINED = 0xB0683C;
    private static final int HEALED = 0x3CD07A;
    private static final int STAR = 0xFFE7A0;
    private static final int SHELL = 0xFFC860;
    private static final int[] ATMOSPHERE = {0xC06030, 0x90A060, 0x60B0FF};
    private static final float GOLDEN = 0.618034f;

    private GlobeLook() {}

    /** The planet's sector under a cell of the Earth mesh: columns run west to east and rows north to south, as in {@link Sectors}. */
    public static int sector(int row, int col) {
        return row * Sectors.GRID / EARTH_ROWS * Sectors.GRID + col * Sectors.GRID / EARTH_COLS;
    }

    /** A cell's colour; every other sector is a little darker, so the grid shows. */
    public static int earthColor(int sector, boolean restored) {
        return earthColor(sector, restored, false);
    }

    /** A cell's colour, amber while the sector's tower is at work; a restored sector is green whatever its tower does. */
    public static int earthColor(int sector, boolean restored, boolean working) {
        int base = restored ? HEALED : working ? WORKING : RUINED;
        boolean dark = (Sectors.row(sector) + Sectors.column(sector)) % 2 == 0;
        return dark ? scale(base, 0.75f) : base;
    }

    public static int atmosphere(int era) {
        return ATMOSPHERE[Math.max(0, Math.min(ATMOSPHERE.length - 1, era))];
    }

    public static int star() {
        return STAR;
    }

    public static int shell() {
        return SHELL;
    }

    /** Whether a shell panel stands at this progress. Panels fill in a scattered order, not row by row. */
    public static boolean panelStands(int row, int col, float progress) {
        return (row * SHELL_COLS + col + 1) * GOLDEN % 1f < progress;
    }

    /** How many satellites to draw. */
    public static int satellitesShown(long launched) {
        return (int) Math.min(launched, MAX_SATELLITES);
    }

    /** Where satellite {@code index} is at a time: x, y, z in units of the shell's radius. Each keeps its own tilted orbit. */
    public static float[] satellite(int index, float time) {
        float seed = index * GOLDEN % 1f;
        float angle = (float) (2 * Math.PI * (seed * 7f % 1f)) + time * (0.01f + 0.02f * seed);
        float tilt = (seed - 0.5f) * 2.4f;
        float radius = 1.2f + 0.3f * (seed * 13f % 1f);
        float x = (float) Math.cos(angle) * radius;
        float z = (float) Math.sin(angle) * radius;
        return new float[] {x, z * (float) Math.sin(tilt), z * (float) Math.cos(tilt)};
    }

    /**
     * Where a sector's mark stands on the globe, as a point on the unit sphere: a tower's needle in the lower right of the sector and a
     * Monolith's pillar in the lower left, as on the Planetary Grid, both inside the sector's cells.
     */
    public static float[] mark(int sector, boolean tower) {
        float rowsPerSector = (float) EARTH_ROWS / Sectors.GRID;
        float colsPerSector = (float) EARTH_COLS / Sectors.GRID;
        double row = (Sectors.row(sector) + 0.65) * rowsPerSector;
        double col = (Sectors.column(sector) + (tower ? 0.75 : 0.25)) * colsPerSector;
        double polar = Math.PI * row / EARTH_ROWS;
        double around = 2 * Math.PI * col / EARTH_COLS;
        return new float[] {(float) (Math.sin(polar) * Math.cos(around)), (float) Math.cos(polar), (float) (Math.sin(polar) * Math.sin(around))};
    }

    /** A mark's colour at the globe's flicker: drawn solid, a mark pulses by its brightness, not its alpha. */
    public static int markLit(float flicker) {
        return scale(MARK, Math.max(0, Math.min(1, flicker)));
    }

    private static int scale(int rgb, float by) {
        int r = Math.round((rgb >> 16 & 0xFF) * by);
        int g = Math.round((rgb >> 8 & 0xFF) * by);
        int b = Math.round((rgb & 0xFF) * by);
        return r << 16 | g << 8 | b;
    }
}
