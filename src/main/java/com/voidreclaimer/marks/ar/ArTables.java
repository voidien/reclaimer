package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.display.HoloText;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads the tables a program hands the {@code world} display (docs/CC_PERIPHERALS.md, "The display API"; the {@code ar-api} and
 * {@code display-core} PRs) into the model: an object table into an {@link ArShape}, a layer's options table into {@link ArGroup.Options}.
 * Lua's values as CC hands them over: numbers as {@link Number}, strings, booleans and tables as {@link Map}. A table that names no kind,
 * or gives a field the wrong type (a number as text, a list as a number), reads as {@link ArScene#BAD_SHAPE} or {@link ArScene#BAD_GROUP};
 * a kind or frame given as a word this display does not draw reads as {@link Displays#UNSUPPORTED}; a field left out takes its
 * default, and a key no kind reads is let be. The bounds a shape or layer must keep are {@link ArShape#valid}'s and {@link ArGroup#valid}'s,
 * checked as the scene takes it. Pure.
 */
public final class ArTables {
    /** A place left out: the frame's middle. */
    public static final double PLACE = 0;
    /** A box's sides, a sphere's or cylinder's radius, a cylinder's height, left out: a block. */
    public static final double SIZE = 1;
    /** A line's or arrow's width left out, in blocks: thin, as a line is. */
    public static final double WIDTH = 0.1;
    /** A text's height left out, in blocks: about a name tag's, read from a few blocks off. */
    public static final double TEXT_SIZE = 0.5;
    /** A ghost item's size left out, in blocks: about a held item's. */
    public static final double ITEM_SIZE = 0.5;
    /** A feed's width left out, in blocks: 1.6 by 0.9, a small screen's. */
    public static final double FEED_WIDTH = 1.6;
    /** The frames a layer can be in, by the word a program writes: the world, the player's body or head, a vessel. */
    public static final List<String> FRAMES = List.of("world", "body", "head", "vessel");

    private ArTables() {}

    /** What a table read as: {@code value}, or null and {@code why} not. */
    public record Read<T>(@Nullable T value, @Nullable String why) {
        static <T> Read<T> of(T value) {
            return new Read<>(value, null);
        }

        static <T> Read<T> no(String why) {
            return new Read<>(null, why);
        }
    }

    /** A field of the wrong type: the table describes no shape or options. */
    private static final class Bad extends Exception {
        Bad() {
            super(null, null, false, false);
        }
    }

    /** The shape {@code table} describes, or why it describes none ({@link ArScene#BAD_SHAPE}, {@link Displays#UNSUPPORTED}). */
    public static Read<ArShape> shape(Map<?, ?> table) {
        try {
            if (!(table.get("kind") instanceof String name)) {
                return Read.no(ArScene.BAD_SHAPE);
            }
            ArShape.Kind kind = ArShape.Kind.byId(name);
            if (kind == null) {
                return Read.no(Displays.UNSUPPORTED);
            }
            ArShape.Form form = form(kind, table);
            float alpha = (float) number(table, "alpha", ArShape.defaultAlpha(kind));
            return Read.of(new ArShape(form, colour(table.get("colour")), alpha, flag(table, "through"), flag(table, "interact")));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_SHAPE);
        }
    }

    private static ArShape.Form form(ArShape.Kind kind, Map<?, ?> table) throws Bad {
        double x = number(table, "x", PLACE);
        double y = number(table, "y", PLACE);
        double z = number(table, "z", PLACE);
        return switch (kind) {
            case BOX -> new ArShape.Box(x, y, z, number(table, "w", SIZE), number(table, "h", SIZE), number(table, "d", SIZE));
            case SPHERE -> new ArShape.Sphere(x, y, z, number(table, "r", SIZE));
            case CYLINDER -> new ArShape.Cylinder(x, y, z, number(table, "r", SIZE), number(table, "h", SIZE));
            case LINE, ARROW -> new ArShape.Line(x, y, z, number(table, "x2", PLACE), number(table, "y2", PLACE), number(table, "z2", PLACE),
                    number(table, "width", WIDTH), kind == ArShape.Kind.ARROW);
            case TEXT -> {
                if (!(table.get("text") instanceof String text)) {
                    throw new Bad();
                }
                yield new ArShape.Text(x, y, z, text, number(table, "size", TEXT_SIZE));
            }
            case MESH -> new ArShape.Mesh(corners(table.get("triangles")));
            case BLOCK -> new ArShape.Block(x, y, z, id(table.get("id")), state(table.get("state")));
            case ITEM -> new ArShape.Item(x, y, z, id(table.get("id")), number(table, "size", ITEM_SIZE));
            case FEED -> {
                int camera = camera(table.get("camera"));
                if (camera < 1) {
                    throw new Bad();
                }
                yield new ArShape.Feed(x, y, z, camera, number(table, "w", FEED_WIDTH));
            }
        };
    }

    /**
     * The options {@code table} gives ({@link ArGroup.Options#NONE} for none), or why not: {@link ArScene#BAD_GROUP} for a field of the
     * wrong type, {@link Displays#UNSUPPORTED} for a frame word not in {@link #FRAMES}. {@code frame} is {@code "world"},
     * {@code "body"} or {@code "head"} (the player's frame, following the body or the look) or {@code "vessel"}; {@code shown} a boolean;
     * {@code vessel = false} goes back to the computer's own vessel ({@link ArGroup.Options#OWN_VESSEL}), and a vessel left out keeps the
     * layer's.
     */
    public static Read<ArGroup.Options> options(@Nullable Map<?, ?> table) {
        if (table == null) {
            return Read.of(ArGroup.Options.NONE);
        }
        try {
            ArGroup.Frame frame = null;
            ArGroup.Anchor anchor = null;
            Object frameValue = table.get("frame");
            if (frameValue != null) {
                if (!(frameValue instanceof String word)) {
                    return Read.no(ArScene.BAD_GROUP);
                }
                switch (word) {
                    case "world" -> frame = ArGroup.Frame.WORLD;
                    case "body" -> {
                        frame = ArGroup.Frame.PLAYER;
                        anchor = ArGroup.Anchor.BODY;
                    }
                    case "head" -> {
                        frame = ArGroup.Frame.PLAYER;
                        anchor = ArGroup.Anchor.HEAD;
                    }
                    case "vessel" -> frame = ArGroup.Frame.VESSEL;
                    default -> {
                        return Read.no(Displays.UNSUPPORTED);
                    }
                }
            }
            Object vesselValue = table.get("vessel");
            String vessel;
            if (vesselValue == null) {
                vessel = null;
            } else if (Boolean.FALSE.equals(vesselValue)) {
                vessel = ArGroup.Options.OWN_VESSEL;
            } else if (vesselValue instanceof String id) {
                vessel = id;
            } else {
                return Read.no(ArScene.BAD_GROUP);
            }
            Object shownValue = table.get("shown");
            if (shownValue != null && !(shownValue instanceof Boolean)) {
                return Read.no(ArScene.BAD_GROUP);
            }
            return Read.of(new ArGroup.Options(frame, anchor, vessel, given(table, "x"), given(table, "y"), given(table, "z"), given(table, "yaw"),
                    given(table, "pitch"), given(table, "roll"), given(table, "scale"), (Boolean) shownValue));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_GROUP);
        }
    }

    /**
     * What a frame change keeps ({@link ArRebind.Keep#NONE} for none or no table), or {@link ArScene#BAD_GROUP} for a keep that is not a
     * boolean: {@code keepPlace} the layer's place in the world, {@code keepTurn} its world orientation, {@code keepWorld} both. A keep that
     * is true wins over one that is false ({@code keepWorld = true, keepPlace = false} keeps both).
     */
    public static Read<ArRebind.Keep> keep(@Nullable Map<?, ?> table) {
        if (table == null) {
            return Read.of(ArRebind.Keep.NONE);
        }
        try {
            boolean world = flag(table, "keepWorld");
            return Read.of(new ArRebind.Keep(world || flag(table, "keepPlace"), world || flag(table, "keepTurn")));
        } catch (Bad bad) {
            return Read.no(ArScene.BAD_GROUP);
        }
    }

    private static double number(Map<?, ?> table, String key, double otherwise) throws Bad {
        Double value = given(table, key);
        return value == null ? otherwise : value;
    }

    private static @Nullable Double given(Map<?, ?> table, String key) throws Bad {
        Object value = table.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        throw new Bad();
    }

    private static boolean flag(Map<?, ?> table, String key) throws Bad {
        Object value = table.get(key);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean on) {
            return on;
        }
        throw new Bad();
    }

    /** White left out; a whole number from 0 keeps its low 24 bits (as {@link ArShape} does), text as the Holo Projector reads it. */
    private static int colour(@Nullable Object value) throws Bad {
        if (value == null) {
            return ArShape.WHITE;
        }
        if (value instanceof Number number) {
            double d = number.doubleValue();
            if (d >= 0 && d <= Long.MAX_VALUE && d == Math.rint(d)) {
                return (int) ((long) d & ArShape.WHITE);
            }
            throw new Bad();
        }
        Integer colour = value instanceof String ? HoloText.color(value) : null;
        if (colour == null) {
            throw new Bad();
        }
        return colour;
    }

    /** A Lua list of numbers, from 1 with no gaps, as floats. */
    private static List<Float> corners(@Nullable Object value) throws Bad {
        if (!(value instanceof Map<?, ?> list)) {
            throw new Bad();
        }
        List<Float> corners = new ArrayList<>();
        for (int i = 1; list.containsKey((double) i); i++) {
            if (!(list.get((double) i) instanceof Number number)) {
                throw new Bad();
            }
            corners.add(number.floatValue());
        }
        if (corners.size() != list.size()) {
            throw new Bad();
        }
        return corners;
    }

    /**
     * A feed's {@code camera} as a program gives it: a Hull Camera's id, a whole number from 1; -1 for anything else (left out, text, a
     * fraction, 0 or below, past an int). Shared by the {@code "hud"} display's feed.
     */
    public static int camera(@Nullable Object value) {
        if (!(value instanceof Number number)) {
            return -1;
        }
        double d = number.doubleValue();
        return d >= 1 && d <= Integer.MAX_VALUE && d == Math.rint(d) ? (int) d : -1;
    }

    private static ResourceLocation id(@Nullable Object value) throws Bad {
        ResourceLocation id = value instanceof String text ? ResourceLocation.tryParse(text) : null;
        if (id == null) {
            throw new Bad();
        }
        return id;
    }

    /** A ghost block's state: names to values, a value given as text, a whole number or a boolean, as a block state's are written. */
    private static Map<String, String> state(@Nullable Object value) throws Bad {
        if (value == null) {
            return Map.of();
        }
        if (!(value instanceof Map<?, ?> table)) {
            throw new Bad();
        }
        Map<String, String> state = new TreeMap<>();
        for (Map.Entry<?, ?> entry : table.entrySet()) {
            if (!(entry.getKey() instanceof String name)) {
                throw new Bad();
            }
            state.put(name, switch (entry.getValue()) {
                case String text -> text;
                case Boolean on -> on.toString();
                case Number number when number.doubleValue() == Math.rint(number.doubleValue()) && Math.abs(number.doubleValue()) < 1e15 ->
                        Long.toString((long) number.doubleValue());
                default -> throw new Bad();
            });
        }
        return state;
    }
}
