package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A recording of a player's own mouse and keys for {@code /vrclient camcheck replay} (camcheck-replay, 2026-12-14, row
 * n1213a-idea-camcheck-replay): every frame's cursor move in pixels at its time from the start, and the keys held each client tick, with
 * the seat it was made in, the perspective and the mouse sensitivity. Written and read as plain text, a line a record:
 * <pre>
 * # void_reclaimer camcheck recording 1
 * seat helm            (helm or free)
 * third 0              (1: third person)
 * sensitivity 0.500000
 * f MS DX DY           (a frame's cursor move: ms from the start, pixels right and down)
 * k TICK BITS          (the keys from this tick on: KEY_* bits)
 * ticks N              (how long, in client ticks)
 * </pre>
 * Pure logic: no game state, so a unit test can feed it.
 */
public final class CamCheckRecording {
    public static final String HEADER = "# void_reclaimer camcheck recording 1";

    public static final int FORWARD = 1;
    public static final int BACK = 1 << 1;
    public static final int LEFT = 1 << 2;
    public static final int RIGHT = 1 << 3;
    public static final int UP = 1 << 4;
    public static final int DOWN = 1 << 5;
    public static final int ROLL_LEFT = 1 << 6;
    public static final int ROLL_RIGHT = 1 << 7;
    public static final int FREE_LOOK = 1 << 8;
    public static final int THRUSTERS = 1 << 9;

    /** One frame's cursor move: ms from the start, pixels. */
    public record Move(double ms, double dx, double dy) {}

    /** The keys from {@code tick} on. */
    public record Keys(int tick, int bits) {}

    public final boolean helm;
    public final boolean third;
    public final double sensitivity;
    private final List<Move> moves = new ArrayList<>();
    private final List<Keys> keys = new ArrayList<>();
    private int ticks;

    public CamCheckRecording(boolean helm, boolean third, double sensitivity) {
        this.helm = helm;
        this.third = third;
        this.sensitivity = sensitivity;
    }

    /** A frame's cursor move; one of nothing is left out. */
    public void move(double ms, double dx, double dy) {
        if (dx != 0.0 || dy != 0.0) {
            moves.add(new Move(ms, dx, dy));
        }
    }

    /** The keys held at {@code tick}, kept only when they changed; the recording lasts at least to it. */
    public void keys(int tick, int bits) {
        if (keys.isEmpty() || keys.get(keys.size() - 1).bits() != bits) {
            keys.add(new Keys(tick, bits));
        }
        ticks = Math.max(ticks, tick + 1);
    }

    public int ticks() {
        return ticks;
    }

    public List<Move> moves() {
        return List.copyOf(moves);
    }

    /** The keys held at {@code tick}: the last change at or before it, 0 before the first. */
    public int keysAt(int tick) {
        int bits = 0;
        for (Keys k : keys) {
            if (k.tick() > tick) {
                break;
            }
            bits = k.bits();
        }
        return bits;
    }

    /** The cursor's moves from {@code fromMs} (exclusive) to {@code toMs} (inclusive), summed: pixels right and down. */
    public double[] cursorBetween(double fromMs, double toMs) {
        double dx = 0.0;
        double dy = 0.0;
        for (Move m : moves) {
            if (m.ms() > fromMs && m.ms() <= toMs) {
                dx += m.dx();
                dy += m.dy();
            }
        }
        return new double[] {dx, dy};
    }

    /** The whole cursor move, pixels right and down. */
    public double[] cursorTotal() {
        return cursorBetween(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** The text of the file. */
    public String write() {
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        out.append("seat ").append(helm ? "helm" : "free").append('\n');
        out.append("third ").append(third ? 1 : 0).append('\n');
        out.append(String.format(Locale.ROOT, "sensitivity %.6f%n", sensitivity));
        for (Move m : moves) {
            out.append(String.format(Locale.ROOT, "f %.3f %.4f %.4f%n", m.ms(), m.dx(), m.dy()));
        }
        for (Keys k : keys) {
            out.append("k ").append(k.tick()).append(' ').append(k.bits()).append('\n');
        }
        out.append("ticks ").append(ticks).append('\n');
        return out.toString().replace("\r\n", "\n");
    }

    /** Reads a file's text; throws {@link IllegalArgumentException} naming the line that cannot be read. */
    public static CamCheckRecording read(String text) {
        String[] lines = text.split("\\R");
        if (lines.length == 0 || !lines[0].trim().equals(HEADER)) {
            throw new IllegalArgumentException("not a camcheck recording (its first line is not \"" + HEADER + "\")");
        }
        Boolean helm = null;
        boolean third = false;
        double sensitivity = Double.NaN;
        List<String[]> rest = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] w = line.split("\\s+");
            try {
                switch (w[0]) {
                    case "seat" -> helm = switch (w[1]) {
                        case "helm" -> true;
                        case "free" -> false;
                        default -> throw new IllegalArgumentException("seat " + w[1]);
                    };
                    case "third" -> third = Integer.parseInt(w[1]) != 0;
                    case "sensitivity" -> sensitivity = Double.parseDouble(w[1]);
                    case "f", "k", "ticks" -> rest.add(w);
                    default -> throw new IllegalArgumentException("unknown record " + w[0]);
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("line " + (i + 1) + " cannot be read: " + line, e);
            }
        }
        if (helm == null || Double.isNaN(sensitivity)) {
            throw new IllegalArgumentException("no seat or sensitivity line");
        }
        CamCheckRecording r = new CamCheckRecording(helm, third, sensitivity);
        int ticks = 0;
        for (String[] w : rest) {
            try {
                switch (w[0]) {
                    case "f" -> r.move(Double.parseDouble(w[1]), Double.parseDouble(w[2]), Double.parseDouble(w[3]));
                    case "k" -> r.keys(Integer.parseInt(w[1]), Integer.parseInt(w[2]));
                    default -> ticks = Integer.parseInt(w[1]);
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("a record cannot be read: " + String.join(" ", w), e);
            }
        }
        r.ticks = Math.max(r.ticks, ticks);
        return r;
    }
}
