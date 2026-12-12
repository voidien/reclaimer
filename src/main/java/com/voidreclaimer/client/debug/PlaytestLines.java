package com.voidreclaimer.client.debug;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The play-test recorder's file names and lines ({@code /vrclient record}, {@link PlaytestRecorder}), pure so a test reads them: a CSV row a
 * second under {@link #HEADER}, and a JSON object a line for each moment. {@code tools/playtest_report.py} reads both, so the header and
 * the event shape are fixed: add a column at the end, never move one.
 */
public final class PlaytestLines {
    private PlaytestLines() {}

    /** The CSV's first line, word for word. */
    public static final String HEADER = "t_ms,player,fps,frame_ms_max,x,y,z,speed_bps,held,corrections,ping_ms";

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    /** The files' shared start, from when recording began: {@code 20261212-140501}. */
    public static String stamp(LocalDateTime when) {
        return STAMP.format(when);
    }

    public static String csvName(String stamp) {
        return stamp + "-client.csv";
    }

    /**
     * Whether leaving a world makes the bundle on its own: only with {@code -Dvoid_reclaimer.record=true} (the tester asked for
     * every game to be recorded) and only when a recording ran in that world, so a leave with nothing recorded writes no zip.
     */
    public static boolean bundleOnLeave(boolean autoStart, boolean recorded) {
        return autoStart && recorded;
    }

    /**
     * The data of a {@code held} line. A let-go also carries where the client let go ({@code x}, {@code y}, {@code z}) and its velocity
     * then in blocks a second ({@code vx}, {@code vy}, {@code vz}, from blocks a tick), for the report to set beside the server's
     * {@code release} line: how far behind the server's carry the client let go, and at what speed. A grab carries only {@code held}.
     */
    public static Map<String, Object> heldData(boolean held, double x, double y, double z, double vxPerTick, double vyPerTick, double vzPerTick) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("held", held);
        if (!held) {
            data.put("x", x);
            data.put("y", y);
            data.put("z", z);
            data.put("vx", vxPerTick * 20.0);
            data.put("vy", vyPerTick * 20.0);
            data.put("vz", vzPerTick * 20.0);
        }
        return data;
    }

    /** The ticks after a let-go at which the client writes a {@code letgo_after} line with its place and velocity then. */
    public static final int[] LETGO_AFTER_TICKS = {5, 20};

    /** Whether {@code ticks} after a let-go is one of {@link #LETGO_AFTER_TICKS}. */
    public static boolean letGoAfter(int ticks) {
        for (int at : LETGO_AFTER_TICKS) {
            if (at == ticks) {
                return true;
            }
        }
        return false;
    }

    public static String eventsName(String stamp) {
        return stamp + "-client-events.jsonl";
    }

    /** One CSV row; {@code pingMs} is -1 when the tab list doesn't know it. */
    public static String row(long tMs, String player, PlaytestSecond.Numbers numbers, double x, double y, double z, boolean held, int pingMs) {
        return String.format(Locale.ROOT, "%d,%s,%.1f,%.1f,%.2f,%.2f,%.2f,%.2f,%d,%d,%d", tMs, csv(player), numbers.fps(), numbers.frameMsMax(),
                x, y, z, numbers.speedBps(), held ? 1 : 0, numbers.corrections(), pingMs);
    }

    /** One event line: {@code {"t":ms,"tick":n,"player":"name","type":"...","data":{...}}}; data's values are numbers, booleans or text. */
    public static String event(long tMs, long tick, String player, String type, Map<String, ?> data) {
        StringBuilder out = new StringBuilder(96);
        out.append("{\"t\":").append(tMs).append(",\"tick\":").append(tick).append(",\"player\":");
        string(out, player);
        out.append(",\"type\":");
        string(out, type);
        out.append(",\"data\":{");
        boolean first = true;
        for (Map.Entry<String, ?> entry : data.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            string(out, entry.getKey());
            out.append(':');
            value(out, entry.getValue());
        }
        return out.append("}}").toString();
    }

    private static void value(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Boolean || value instanceof Integer || value instanceof Long) {
            out.append(value);
        } else if (value instanceof Number number) {
            double d = number.doubleValue();
            out.append(Double.isFinite(d) ? number(d) : "null");
        } else {
            string(out, value.toString());
        }
    }

    /** A number to three decimals at most, without trailing zeros: 1.5, 12, -0.125. */
    static String number(double d) {
        String text = String.format(Locale.ROOT, "%.3f", d);
        text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        return text.equals("-0") ? "0" : text;
    }

    private static void string(StringBuilder out, String text) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    /** A CSV cell: quoted, with its quotes doubled, when it holds a comma, a quote or a line break. */
    static String csv(String cell) {
        if (cell.indexOf(',') < 0 && cell.indexOf('"') < 0 && cell.indexOf('\n') < 0 && cell.indexOf('\r') < 0) {
            return cell;
        }
        return '"' + cell.replace("\"", "\"\"") + '"';
    }
}
