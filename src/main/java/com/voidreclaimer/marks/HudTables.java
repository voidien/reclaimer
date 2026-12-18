package com.voidreclaimer.marks;

import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArTables;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * The {@code "hud"} display's tables, as a program writes them (docs/CC_PERIPHERALS.md, "The display API"; the {@code display-hud2d} PR):
 * a {@code text} object is a panel line ({@code text}, {@code colour}) at a {@code row}, a {@code gauge} a bar ({@code label},
 * {@code value} held to 0..1, {@code colour}) at a {@code slot}; either may give {@code y} from 0 to 1 down the display instead, read as the
 * nearest row or slot; a {@code feed} is the panel's one camera picture ({@code camera}, a Hull Camera's id), under its gauges. A layer's options are {@code frame} ({@code "panel"}, the only one) and {@code shown}. Read on the computer's thread,
 * placed on the server's ({@link Spec#place}, which reads the limits then). A field of the wrong type is {@code bad_object} or
 * {@code bad_layer}; a field it does not know is let be. Pure.
 */
public final class HudTables {
    /** The kinds it draws, as a program writes them. */
    public static final String TEXT = "text";
    public static final String GAUGE = "gauge";
    /** A camera's picture under the panel's gauges ({@code cam-display-feed}). */
    public static final String FEED = "feed";
    /** Its only frame: the computer's own panel. */
    public static final String PANEL = "panel";
    /** The unit of its places: rows (and gauge slots). */
    public static final String ROWS = "rows";

    private HudTables() {}

    /** What a table read as: {@code value}, or null and {@code why} not. */
    public record Read<T>(@Nullable T value, @Nullable String why) {
        static <T> Read<T> of(T value) {
            return new Read<>(value, null);
        }

        static <T> Read<T> no(String why) {
            return new Read<>(null, why);
        }
    }

    /**
     * An object as read, not yet placed.
     *
     * @param gauge    a gauge, or a text line
     * @param index    its row or slot as given, from 1, or 0 when placed by {@code fraction}
     * @param fraction where down the display from 0 to 1 when {@code index} is 0
     * @param text     a line's text or a gauge's label
     * @param value    a gauge's value
     * @param colour   0xRRGGBB, or {@link ProgramPanel#NO_COLOUR} for the HUD's own
     * @param camera   a feed's camera id, from 1; {@link ProgramPanel#NO_FEED} for a line or gauge
     */
    public record Spec(boolean gauge, int index, double fraction, String text, float value, int colour, int camera) {
        /**
         * The object at its row (from {@code rows}) or slot (from {@code slots}): {@code y} 0 is the first, 1 the last, between them the
         * nearest. A row or slot past them, or a {@code y} outside 0 to 1, is {@code no_such_line} or {@code no_such_gauge}.
         */
        public Read<HudScene.Item> place(int rows, int slots) {
            if (camera != ProgramPanel.NO_FEED) {
                return Read.of(new HudScene.Feed(camera));
            }
            int most = gauge ? slots : rows;
            int at = index != 0 ? index : nearest(fraction, most);
            if (at < 1 || at > most) {
                return Read.no(gauge ? ProgramPanels.NO_SUCH_GAUGE : ProgramPanels.NO_SUCH_LINE);
            }
            return Read.of(gauge ? new HudScene.Bar(new ProgramPanel.Gauge(at, text, value, colour))
                    : new HudScene.Text(new ProgramPanel.Line(at, text, colour)));
        }
    }

    /** The row or slot from 1 to {@code most} nearest {@code y} down the display, 0 to 1; -1 outside that. */
    public static int nearest(double y, int most) {
        if (!(y >= 0 && y <= 1) || most < 1) {
            return -1;
        }
        return 1 + (int) Math.round(y * (most - 1));
    }

    /** A field of the wrong type. */
    private static final class Bad extends Exception {
        Bad() {
            super(null, null, false, false);
        }
    }

    /** The object {@code table} describes, or {@code bad_object}; its kind is already one the display lists, or not text. */
    public static Read<Spec> object(Map<?, ?> table) {
        try {
            if (!(table.get("kind") instanceof String kind) || !(kind.equals(TEXT) || kind.equals(GAUGE) || kind.equals(FEED))) {
                return Read.no(ArScene.BAD_SHAPE);
            }
            if (kind.equals(FEED)) {
                // The panel's one picture: no row, slot or y; a camera's id, as the world's feed takes it.
                int camera = ArTables.camera(table.get("camera"));
                if (camera < 1) {
                    return Read.no(ArScene.BAD_SHAPE);
                }
                return Read.of(new Spec(false, 0, 0, "", 0, ProgramPanel.NO_COLOUR, camera));
            }
            boolean gauge = kind.equals(GAUGE);
            Object index = table.get(gauge ? "slot" : "row");
            Object y = table.get("y");
            if (index != null && y != null) {
                return Read.no(ArScene.BAD_SHAPE);
            }
            int at = 0;
            double fraction = 0;
            if (index != null) {
                if (!(index instanceof Number number) || number.doubleValue() != Math.rint(number.doubleValue())) {
                    throw new Bad();
                }
                // A whole number past an int is no row: -1 reads as no_such_line or no_such_gauge.
                at = Math.abs(number.doubleValue()) > Integer.MAX_VALUE ? -1 : number.intValue();
                if (at == 0) {
                    at = -1;
                }
            } else if (y != null) {
                if (!(y instanceof Number number) || !Double.isFinite(number.doubleValue())) {
                    throw new Bad();
                }
                fraction = number.doubleValue();
            }
            String text = text(table.get(gauge ? "label" : "text"));
            float value = 0;
            if (gauge) {
                Object given = table.get("value");
                if (given != null && !(given instanceof Number)) {
                    throw new Bad();
                }
                value = given == null ? 0 : ((Number) given).floatValue();
            }
            return Read.of(new Spec(gauge, at, fraction, text, value, colour(table.get("colour")), ProgramPanel.NO_FEED));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_SHAPE);
        }
    }

    /** A layer's {@code shown} (null: left as it is), or {@code bad_layer} for a field of the wrong type. */
    public static Read<Boolean> shown(@Nullable Map<?, ?> options) {
        if (options == null) {
            return new Read<>(null, null);
        }
        Object frame = options.get("frame");
        if (frame != null && !PANEL.equals(frame)) {
            return Read.no(ArScene.BAD_GROUP);
        }
        Object shown = options.get("shown");
        if (shown != null && !(shown instanceof Boolean)) {
            return Read.no(ArScene.BAD_GROUP);
        }
        return new Read<>((Boolean) shown, null);
    }

    private static String text(@Nullable Object value) throws Bad {
        if (value == null) {
            return "";
        }
        if (value instanceof String text) {
            return text;
        }
        throw new Bad();
    }

    /** The HUD's own colour left out; a number or text as the Holo Projector reads a colour ({@link HoloText#color}). */
    private static int colour(@Nullable Object value) throws Bad {
        if (value == null) {
            return ProgramPanel.NO_COLOUR;
        }
        Integer colour = HoloText.color(value);
        if (colour == null) {
            throw new Bad();
        }
        return colour;
    }
}
