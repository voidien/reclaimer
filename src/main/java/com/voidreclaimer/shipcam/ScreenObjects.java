package com.voidreclaimer.shipcam;

import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.display.Displays;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a program draws on a Video Screen through the {@code display} global (ship cameras PR 11, {@code cam-screen-display}; docs/CC_PERIPHERALS.md,
 * "A Video Screen as a display"): the four 2D kinds a monitor draws, {@code text}, {@code rect}, {@code line} and {@code gauge}, read from a
 * program's table, and a layer's options. Places and sizes are in the layer's units: {@code "pixels"} ({@link ScreenSpace#PIXELS} to a
 * block) or {@code "0..1"}, a share of the whole joined screen's width or height, from its top-left corner, y down. Pure.
 */
public final class ScreenObjects {
    /** The one frame a screen's layer is in: the joined screen's face, from its top-left corner. */
    public static final String FRAME = "screen";
    /** Units of {@link ScreenSpace#PIXELS} to a block, the default. */
    public static final String PIXELS = "pixels";
    /** Units of a share of the joined screen's width (x) or height (y). */
    public static final String SHARE = "0..1";
    public static final List<String> KINDS = List.of("text", "rect", "line", "gauge");
    /** The most a place or size reads, either way, in any units (a monitor's). */
    public static final double MOST = 1024;
    /** The longest text or label, in characters (a monitor's). */
    public static final int LONGEST_TEXT = 64;
    /** White, the default colour; lime and grey, a gauge's bar and ground. */
    public static final int WHITE = 0xFFFFFF, LIME = 0x80FF20, GREY = 0x4C4C4C;
    /** No background: a text's left out. */
    public static final int NONE = -1;

    private ScreenObjects() {}

    /** A layer's options: its units, its offset in them, and whether it is shown. */
    public record Options(boolean share, float x, float y, boolean shown) {
        public static final Options NEW = new Options(false, 0, 0, true);
        public static final StreamCodec<ByteBuf, Options> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Options::share,
                ByteBufCodecs.FLOAT, Options::x, ByteBufCodecs.FLOAT, Options::y, ByteBufCodecs.BOOL, Options::shown, Options::new);
    }

    /** What a {@code setLayer} call changes: each field null when left out. */
    public record Change(@Nullable Boolean share, @Nullable Float x, @Nullable Float y, @Nullable Boolean shown) {
        /** {@code old} with the fields given changed. */
        public Options over(Options old) {
            return new Options(share == null ? old.share() : share, x == null ? old.x() : x, y == null ? old.y() : y,
                    shown == null ? old.shown() : shown);
        }
    }

    /** An object: its form, its colour ({@code 0xRRGGBB}) and its alpha, 0 to 1. */
    public record Shape(Form form, int colour, float alpha) {
        public static final StreamCodec<ByteBuf, Shape> STREAM_CODEC = StreamCodec.composite(Form.STREAM_CODEC, Shape::form, ByteBufCodecs.INT,
                Shape::colour, ByteBufCodecs.FLOAT, Shape::alpha, Shape::new);
    }

    /** A kind's own fields, places and sizes in its layer's units. */
    public sealed interface Form permits Text, Rect, Line, Gauge {
        StreamCodec<ByteBuf, Form> STREAM_CODEC = ByteBufCodecs.VAR_INT.<ByteBuf>cast().dispatch(Form::code, code -> switch (code) {
            case 0 -> Text.CODEC;
            case 1 -> Rect.CODEC;
            case 2 -> Line.CODEC;
            case 3 -> Gauge.CODEC;
            default -> throw new io.netty.handler.codec.DecoderException("no screen object kind " + code);
        });

        int code();
    }

    /** {@code text} from its top-left corner {@code x, y}, {@code size} high (0: the font's own line, 9 pixels), on {@code background} or {@link #NONE}. */
    public record Text(String text, float x, float y, float size, int background) implements Form {
        static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(LONGEST_TEXT * 4), Text::text,
                ByteBufCodecs.FLOAT, Text::x, ByteBufCodecs.FLOAT, Text::y, ByteBufCodecs.FLOAT, Text::size, ByteBufCodecs.INT, Text::background,
                Text::new).map(text -> text, form -> (Text) form);

        @Override
        public int code() {
            return 0;
        }
    }

    /** A rectangle from its top-left corner, filled or only its edge. */
    public record Rect(float x, float y, float w, float h, boolean fill) implements Form {
        static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Rect::x, ByteBufCodecs.FLOAT, Rect::y,
                ByteBufCodecs.FLOAT, Rect::w, ByteBufCodecs.FLOAT, Rect::h, ByteBufCodecs.BOOL, Rect::fill, Rect::new).map(rect -> rect, form -> (Rect) form);

        @Override
        public int code() {
            return 1;
        }
    }

    /** A line from {@code x, y} to {@code x2, y2}, {@code width} wide (0: one pixel). */
    public record Line(float x, float y, float x2, float y2, float width) implements Form {
        static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Line::x, ByteBufCodecs.FLOAT, Line::y,
                ByteBufCodecs.FLOAT, Line::x2, ByteBufCodecs.FLOAT, Line::y2, ByteBufCodecs.FLOAT, Line::width, Line::new).map(line -> line, form -> (Line) form);

        @Override
        public int code() {
            return 2;
        }
    }

    /**
     * A bar from its top-left corner, {@code w} long and {@code h} high (0: one text line, 9 pixels), filled to {@code value} (0 to 1) in the
     * shape's colour over {@code background}, with {@code label} over it in {@code textColour}.
     */
    public record Gauge(float x, float y, float w, float h, float value, String label, int background, int textColour) implements Form {
        static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.of((buf, form) -> {
            Gauge gauge = (Gauge) form;
            buf.writeFloat(gauge.x()).writeFloat(gauge.y()).writeFloat(gauge.w()).writeFloat(gauge.h()).writeFloat(gauge.value());
            ByteBufCodecs.stringUtf8(LONGEST_TEXT * 4).encode(buf, gauge.label());
            buf.writeInt(gauge.background()).writeInt(gauge.textColour());
        }, buf -> new Gauge(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                ByteBufCodecs.stringUtf8(LONGEST_TEXT * 4).decode(buf), buf.readInt(), buf.readInt()));

        @Override
        public int code() {
            return 3;
        }
    }

    /** A table read: the value, or why it was refused. */
    public record Read<T>(@Nullable T value, @Nullable String why) {
        static <T> Read<T> of(T value) {
            return new Read<>(value, null);
        }

        static <T> Read<T> no(String why) {
            return new Read<>(null, why);
        }
    }

    /** A field of the wrong type or out of its range. */
    private static final class Bad extends Exception {
        Bad() {
            super(null, null, false, false);
        }
    }

    /**
     * The object {@code table} describes, or why none: {@link Displays#UNSUPPORTED} for a kind not in {@link #KINDS}, else
     * {@link ArScene#BAD_SHAPE} (no kind, a field of the wrong type, a place or size past {@link #MOST}, a size not above 0, an alpha
     * outside 0 to 1, text empty or past {@link #LONGEST_TEXT}). Fields it does not know are left alone.
     */
    public static Read<Shape> shape(Map<?, ?> table) {
        if (!(table.get("kind") instanceof String kind)) {
            return Read.no(ArScene.BAD_SHAPE);
        }
        try {
            Form form = switch (kind) {
                case "text" -> new Text(text(table.get("text"), false), place(table, "x"), place(table, "y"), size(table, "size", 0),
                        colour(table.get("background"), NONE));
                case "rect" -> new Rect(place(table, "x"), place(table, "y"), size(table, "w", 1), size(table, "h", 1), flag(table, "fill", true));
                case "line" -> new Line(place(table, "x"), place(table, "y"), place(table, "x2"), place(table, "y2"), size(table, "width", 0));
                case "gauge" -> new Gauge(place(table, "x"), place(table, "y"), size(table, "w", 1), size(table, "h", 0),
                        (float) Math.clamp(number(table, "value", 0), 0, 1), text(table.get("label"), true), colour(table.get("background"), GREY),
                        colour(table.get("textColour"), WHITE));
                default -> null;
            };
            if (form == null) {
                return Read.no(Displays.UNSUPPORTED);
            }
            double alpha = number(table, "alpha", 1);
            if (alpha < 0 || alpha > 1) {
                throw new Bad();
            }
            return Read.of(new Shape(form, colour(table.get("colour"), form instanceof Gauge ? LIME : WHITE), (float) alpha));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_SHAPE);
        }
    }

    /**
     * What {@code options} changes on a layer, or why none: {@link Displays#UNSUPPORTED} for {@code units} other than {@link #PIXELS} or
     * {@link #SHARE}, {@link ArScene#BAD_GROUP} for a field of the wrong type or a place past {@link #MOST}. {@code frame} and
     * {@code public} are the target's to read; fields it does not know are left alone.
     */
    public static Read<Change> options(@Nullable Map<?, ?> options) {
        if (options == null) {
            return Read.of(new Change(null, null, null, null));
        }
        Object units = options.get("units");
        if (units != null && !(units instanceof String)) {
            return Read.no(ArScene.BAD_GROUP);
        }
        if (units != null && !PIXELS.equals(units) && !SHARE.equals(units)) {
            return Read.no(Displays.UNSUPPORTED);
        }
        Object shown = options.get("shown");
        if (shown != null && !(shown instanceof Boolean)) {
            return Read.no(ArScene.BAD_GROUP);
        }
        try {
            return Read.of(new Change(units == null ? null : SHARE.equals(units), given(options, "x"), given(options, "y"), (Boolean) shown));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_GROUP);
        }
    }

    private static @Nullable Float given(Map<?, ?> table, String key) throws Bad {
        return table.get(key) == null ? null : place(table, key);
    }

    private static double number(Map<?, ?> table, String key, double otherwise) throws Bad {
        Object value = table.get(key);
        if (value == null) {
            return otherwise;
        }
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            return number.doubleValue();
        }
        throw new Bad();
    }

    /** A place, 0 left out, at most {@link #MOST} either way. */
    private static float place(Map<?, ?> table, String key) throws Bad {
        double value = number(table, key, 0);
        if (Math.abs(value) > MOST) {
            throw new Bad();
        }
        return (float) value;
    }

    /** A size, {@code otherwise} left out, above 0 and at most {@link #MOST}. */
    private static float size(Map<?, ?> table, String key, float otherwise) throws Bad {
        if (table.get(key) == null) {
            return otherwise;
        }
        double value = number(table, key, otherwise);
        if (value <= 0 || value > MOST) {
            throw new Bad();
        }
        return (float) value;
    }

    private static boolean flag(Map<?, ?> table, String key, boolean otherwise) throws Bad {
        Object value = table.get(key);
        if (value == null) {
            return otherwise;
        }
        if (value instanceof Boolean on) {
            return on;
        }
        throw new Bad();
    }

    /** Text with its formatting codes taken out: 1 to {@link #LONGEST_TEXT} characters ({@code ""} left out where {@code optional}). */
    private static String text(@Nullable Object value, boolean optional) throws Bad {
        if (value == null && optional) {
            return "";
        }
        if (!(value instanceof String given)) {
            throw new Bad();
        }
        String plain = given.replaceAll("§.?", "");
        if ((plain.isEmpty() && !optional) || plain.length() > LONGEST_TEXT) {
            throw new Bad();
        }
        return plain;
    }

    /** A colour as the Holo Projector reads one ({@link HoloText#color}), {@code otherwise} left out. */
    private static int colour(@Nullable Object value, int otherwise) throws Bad {
        if (value == null) {
            return otherwise;
        }
        Integer colour = HoloText.color(value);
        if (colour == null) {
            throw new Bad();
        }
        return colour;
    }
}
