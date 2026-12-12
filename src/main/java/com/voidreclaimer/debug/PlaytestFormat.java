package com.voidreclaimer.debug;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * The text of a play-test recording ({@link PlaytestRecorder}, {@code /void_reclaimer debug record}): a {@code samples.csv} row, an
 * {@code events.jsonl} line and the folder's name. Pure, so the unit tests read exactly what the files hold; {@code tools/playtest_report.py}
 * reads the same shapes.
 */
public final class PlaytestFormat {
    /** The first line of {@code samples.csv}. */
    /**
     * Whether a {@code sable_track} line is due: the ship Sable tracks a player on (its id, empty for none) is {@code now}, and was
     * {@code before} at the last tick (null: not seen yet, when only a ship is worth a line). Pure.
     */
    public static boolean trackChanged(String before, String now) {
        return before == null ? !now.isEmpty() : !before.equals(now);
    }

    public static final String HEADER = "t_ms,tick,player,dim,x,y,z,speed_bps,top_bps,held,vessel,pullbacks,ping_ms,tps,mspt,riding";

    private static final DateTimeFormatter FOLDER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private PlaytestFormat() {}

    /**
     * One player's second: the wall clock ({@code tMs}), the server tick, where it is, its speed over the last second as the server saw it
     * (NaN when there is no last second to measure from: the first sample, or a change of dimension), its body's top speed, whether it is
     * held, the vessel it goes with (empty for none), vanilla's pull backs of it so far, its ping, the server's last second, and the type
     * of the entity it rides at the root (a Helm's seat, {@code void_reclaimer:helm_seat}; empty when it rides nothing), last so that a reader
     * of the older columns reads on as before.
     */
    public record Row(long tMs, long tick, String player, String dim, double x, double y, double z, double speedBps, double topBps,
            boolean held, String vessel, long pullbacks, int pingMs, double tps, double mspt,
            String riding) {}

    /** The {@code samples.csv} line of {@code row}, with no line end. */
    public static String row(Row row) {
        return row.tMs() + "," + row.tick() + "," + csv(row.player()) + "," + csv(row.dim()) + "," + fixed(row.x(), 2) + "," + fixed(row.y(), 2)
                + "," + fixed(row.z(), 2) + "," + fixed(row.speedBps(), 2) + "," + fixed(row.topBps(), 2) + "," + (row.held() ? "1" : "0") + ","
                + csv(row.vessel()) + "," + row.pullbacks() + "," + row.pingMs() + "," + fixed(row.tps(), 2) + "," + fixed(row.mspt(), 2)
                + "," + csv(row.riding());
    }

    /**
     * The {@code events.jsonl} line, with no line end: {@code {"t":ms,"tick":n,"player":"name","type":"...","data":{...}}}. {@code player}
     * is empty for an event of no one (a ship docking, the start). Data values may be strings, numbers, booleans or null; a number that is
     * not finite is written as null, any other value as its text.
     */
    public static String event(long tMs, long tick, String player, String type, Map<String, ?> data) {
        StringBuilder line = new StringBuilder(64);
        line.append("{\"t\":").append(tMs).append(",\"tick\":").append(tick).append(",\"player\":");
        string(line, player);
        line.append(",\"type\":");
        string(line, type);
        line.append(",\"data\":{");
        boolean first = true;
        for (Map.Entry<String, ?> entry : data.entrySet()) {
            if (!first) {
                line.append(',');
            }
            first = false;
            string(line, entry.getKey());
            line.append(':');
            value(line, entry.getValue());
        }
        return line.append("}}").toString();
    }

    /** The recording's folder name for a start at {@code at}: {@code YYYYMMDD-HHMMSS}. */
    public static String folder(LocalDateTime at) {
        return FOLDER.format(at);
    }

    private static void value(StringBuilder line, Object value) {
        if (value == null) {
            line.append("null");
        } else if (value instanceof Boolean bool) {
            line.append(bool);
        } else if (value instanceof Double || value instanceof Float) {
            double number = ((Number) value).doubleValue();
            line.append(Double.isFinite(number) ? fixed(number, 3) : "null");
        } else if (value instanceof Number number) {
            line.append(number.longValue());
        } else {
            string(line, value.toString());
        }
    }

    private static void string(StringBuilder line, String text) {
        line.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> line.append("\\\"");
                case '\\' -> line.append("\\\\");
                case '\n' -> line.append("\\n");
                case '\r' -> line.append("\\r");
                case '\t' -> line.append("\\t");
                default -> {
                    if (c < 0x20) {
                        line.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        line.append(c);
                    }
                }
            }
        }
        line.append('"');
    }

    /** A field of the CSV: quoted, its quotes doubled, when it holds a comma, a quote or a line end. */
    static String csv(String text) {
        if (text.indexOf(',') < 0 && text.indexOf('"') < 0 && text.indexOf('\n') < 0 && text.indexOf('\r') < 0) {
            return text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    /** {@code value} with {@code places} decimals and a dot; empty when it is not finite (a speed with no second to measure from). */
    static String fixed(double value, int places) {
        if (!Double.isFinite(value)) {
            return "";
        }
        String text = String.format(Locale.ROOT, "%." + places + "f", value);
        return text.startsWith("-") && Double.parseDouble(text) == 0.0 ? text.substring(1) : text;
    }
}
