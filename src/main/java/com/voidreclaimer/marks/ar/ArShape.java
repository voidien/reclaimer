package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.Waypoint;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One shape a program draws in the world through the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II and AR"; the {@code ar-model}
 * PR): its form, which says its kind and where it lies in its group's frame, and how it is drawn. Lua only describes; the client's renderer
 * draws (the {@code ar-render} PR). Never saved.
 *
 * <p>Any shape can be made; {@link #valid} says whether the {@code world} display takes it ({@link ArScene#BAD_SHAPE} otherwise): every number
 * finite, every place within {@link #FARTHEST} of the frame's middle on each axis, every size above 0 and at most {@link #LARGEST}, text of 1
 * to {@link #LONGEST_TEXT} characters as given, a mesh of whole triangles, ids of at most {@link #LONGEST_ID} characters, block state
 * properties as vanilla writes them, the alpha from 0 to 1: so every shape it takes fits its codec. A block or item id is kept as given,
 * never looked up here: an id no mod has is drawn as nothing (or a missing model), not refused. Pure.
 *
 * @param form     what it is and where
 * @param colour   0xRRGGBB, white by default; anything above the low 24 bits is dropped
 * @param alpha    from 0 (unseen) to 1 (solid); {@link #defaultAlpha} when a program gives none
 * @param through  drawn through blocks; false, the owner's default, hides it behind them
 * @param interact sends {@code ar_look} and {@code ar_click} to its program (the {@code ar-interact} PR)
 */
public record ArShape(Form form, int colour, float alpha, boolean through, boolean interact) {
    public static final int WHITE = 0xFFFFFF;
    /** How far from the frame's middle any place may lie on an axis: the world border's farthest, as a program's waypoint. */
    public static final double FARTHEST = 30_000_000;
    /** The largest size, radius, width or text height, in blocks: as far as {@code cc.arDistance} draws by default. */
    public static final double LARGEST = 512;
    /** The longest text, in characters. */
    public static final int LONGEST_TEXT = 64;
    /** The most state properties a ghost block names: vanilla's most is 7 (a chiseled bookshelf, a tripwire). */
    public static final int MOST_PROPERTIES = 8;
    /** The longest state property name or value, in characters. */
    public static final int LONGEST_PROPERTY = 64;
    /** The longest block or item id, in characters: far past any mod's, and well inside what a packet can carry. */
    public static final int LONGEST_ID = 256;
    /** What a state property's name or value is made of: vanilla's own rule for both. */
    private static final Pattern PROPERTY_WORD = Pattern.compile("[a-z0-9_]+");

    /**
     * The kinds of shape: a fixed set (docs/design/extension-points.md, "Fixed sets"), as each needs its own drawing code and {@link #MESH}
     * takes any other shape a program or addon wants. Each counts as fixed triangles toward {@code cc.arTriangles}, about what it costs
     * to draw; a mesh counts its own.
     */
    public enum Kind {
        BOX(12),
        SPHERE(192),
        CYLINDER(64),
        LINE(12),
        ARROW(24),
        TEXT(2),
        MESH(0),
        BLOCK(12),
        ITEM(2),
        FEED(2);

        private final int triangles;

        Kind(int triangles) {
            this.triangles = triangles;
        }

        /** What one shape of this kind counts toward {@code cc.arTriangles}; for a mesh, 0 here and its own in {@link Mesh#count}. */
        public int triangles() {
            return triangles;
        }

        /** Its name in Lua: {@code "box"}, {@code "sphere"} and so on. */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The kind named {@code id} in Lua, or null for none. */
        public static @Nullable Kind byId(String id) {
            for (Kind kind : values()) {
                if (kind.id().equals(id)) {
                    return kind;
                }
            }
            return null;
        }
    }

    /** What a shape is and where it lies, in its group's frame: one record a kind, its fields as Lua names them. */
    public sealed interface Form permits Box, Sphere, Cylinder, Line, Text, Mesh, Block, Item, Feed {
        Kind kind();

        /** What it counts toward {@code cc.arTriangles}. */
        default int count() {
            return kind().triangles();
        }

        /** Whether the {@code world} display takes it. */
        boolean valid();
    }

    /** A box: its centre and its width (x), height (y) and depth (z). */
    public record Box(double x, double y, double z, double w, double h, double d) implements Form {
        @Override
        public Kind kind() {
            return Kind.BOX;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && sized(w) && sized(h) && sized(d);
        }
    }

    /** A sphere: its centre and radius. */
    public record Sphere(double x, double y, double z, double r) implements Form {
        @Override
        public Kind kind() {
            return Kind.SPHERE;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && sized(r);
        }
    }

    /** An upright cylinder (along its group's y): its centre, radius and height. */
    public record Cylinder(double x, double y, double z, double r, double h) implements Form {
        @Override
        public Kind kind() {
            return Kind.CYLINDER;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && sized(r) && sized(h);
        }
    }

    /** A line, or an arrow with its head at the far end: from {@code x, y, z} to {@code x2, y2, z2}, {@code width} blocks thick. */
    public record Line(double x, double y, double z, double x2, double y2, double z2, double width, boolean arrow) implements Form {
        @Override
        public Kind kind() {
            return arrow ? Kind.ARROW : Kind.LINE;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && place(x2, y2, z2) && sized(width);
        }
    }

    /**
     * Text facing the viewer, centred on its place, {@code size} blocks tall: kept as the program gave it, at most {@link #LONGEST_TEXT}
     * characters before anything is taken out, and drawn {@link #plain}.
     */
    public record Text(double x, double y, double z, String text, double size) implements Form {
        /** What is drawn: the text with its format codes and control characters taken out ({@link Waypoint#clean}). */
        public String plain() {
            return Waypoint.clean(text, LONGEST_TEXT);
        }

        @Override
        public Kind kind() {
            return Kind.TEXT;
        }

        @Override
        public boolean valid() {
            int length = text.codePointCount(0, text.length());
            return place(x, y, z) && sized(size) && length >= 1 && length <= LONGEST_TEXT && !plain().isEmpty();
        }
    }

    /** Any shape: a flat list of nine numbers a triangle, its three corners' x, y and z. */
    public record Mesh(List<Float> triangles) implements Form {
        public Mesh {
            triangles = List.copyOf(triangles);
        }

        @Override
        public Kind kind() {
            return Kind.MESH;
        }

        @Override
        public int count() {
            return triangles.size() / 9;
        }

        @Override
        public boolean valid() {
            if (triangles.isEmpty() || triangles.size() % 9 != 0 || count() > ArLimits.MOST_TRIANGLES) {
                return false;
            }
            for (float corner : triangles) {
                if (!near(corner)) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * A ghost block: its centre, the block's id (at most {@link #LONGEST_ID} characters) and its state's properties by name, kept as given:
     * at most {@link #MOST_PROPERTIES}, each name and value of 1 to {@link #LONGEST_PROPERTY} of vanilla's {@code a-z}, {@code 0-9} and
     * {@code _}.
     */
    public record Block(double x, double y, double z, ResourceLocation id, Map<String, String> state) implements Form {
        public Block {
            state = Collections.unmodifiableMap(new TreeMap<>(state));
        }

        @Override
        public Kind kind() {
            return Kind.BLOCK;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && named(id) && state.size() <= MOST_PROPERTIES
                    && state.entrySet().stream().allMatch(entry -> word(entry.getKey()) && word(entry.getValue()));
        }
    }

    /** A ghost item: its centre, the item's id (at most {@link #LONGEST_ID} characters) and its size in blocks. */
    public record Item(double x, double y, double z, ResourceLocation id, double size) implements Form {
        @Override
        public Kind kind() {
            return Kind.ITEM;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && named(id) && sized(size);
        }
    }

    /**
     * A camera feed ({@code cam-display-feed}, ship cameras PR 9): a Hull Camera's live picture on a flat panel centred on its place,
     * {@code w} blocks wide and {@link #FEED_ASPECT} as high as wide (the picture's own 16 by 9), standing in its layer's x-y plane, the
     * picture facing the layer's -z. The camera is named by its id ({@code camera}, a whole number from 1), never looked up here: a camera
     * this game does not have shows its number, as a Video Screen does.
     */
    public record Feed(double x, double y, double z, int camera, double w) implements Form {
        @Override
        public Kind kind() {
            return Kind.FEED;
        }

        /** Its height, in blocks. */
        public double h() {
            return w * FEED_ASPECT;
        }

        @Override
        public boolean valid() {
            return place(x, y, z) && sized(w) && camera >= 1;
        }
    }

    /** A feed's height to its width: the camera picture's 160 by 90. */
    public static final double FEED_ASPECT = 9.0 / 16.0;

    public ArShape {
        colour &= WHITE;
    }

    /** {@code form} in white at its kind's {@link #defaultAlpha}, hidden behind blocks, sending no events. */
    public static ArShape of(Form form) {
        return new ArShape(form, WHITE, defaultAlpha(form.kind()), false, false);
    }

    /** The alpha a shape of {@code kind} has when a program gives none: half for a ghost block or item, so it reads as a ghost; else 1. */
    public static float defaultAlpha(Kind kind) {
        return kind == Kind.BLOCK || kind == Kind.ITEM ? 0.5f : 1f;
    }

    public Kind kind() {
        return form.kind();
    }

    /** What it counts toward {@code cc.arTriangles}. */
    public int triangles() {
        return form.count();
    }

    /** Whether the {@code world} display takes it; {@link ArScene#BAD_SHAPE} if not. */
    public boolean valid() {
        return form.valid() && alpha >= 0f && alpha <= 1f;
    }

    static boolean near(double value) {
        return Double.isFinite(value) && Math.abs(value) <= FARTHEST;
    }

    private static boolean place(double x, double y, double z) {
        return near(x) && near(y) && near(z);
    }

    static boolean sized(double value) {
        return Double.isFinite(value) && value > 0 && value <= LARGEST;
    }

    private static boolean named(ResourceLocation id) {
        return id.toString().length() <= LONGEST_ID;
    }

    private static boolean word(String value) {
        return !value.isEmpty() && value.length() <= LONGEST_PROPERTY && PROPERTY_WORD.matcher(value).matches();
    }

    /** To the player's client: the kind, then only its own fields. Bounded: a mesh reads at most {@link ArLimits#MOST_TRIANGLES}. */
    public static final StreamCodec<ByteBuf, ArShape> STREAM_CODEC = StreamCodec.of(ArShape::write, ArShape::read);

    private static final StreamCodec<ByteBuf, String> TEXT = ByteBufCodecs.stringUtf8(LONGEST_TEXT * 2);
    private static final StreamCodec<ByteBuf, String> PROPERTY = ByteBufCodecs.stringUtf8(LONGEST_PROPERTY * 2);

    private static void write(ByteBuf buf, ArShape shape) {
        ByteBufCodecs.VAR_INT.encode(buf, shape.kind().ordinal());
        switch (shape.form) {
            case Box box -> doubles(buf, box.x, box.y, box.z, box.w, box.h, box.d);
            case Sphere sphere -> doubles(buf, sphere.x, sphere.y, sphere.z, sphere.r);
            case Cylinder cylinder -> doubles(buf, cylinder.x, cylinder.y, cylinder.z, cylinder.r, cylinder.h);
            case Line line -> doubles(buf, line.x, line.y, line.z, line.x2, line.y2, line.z2, line.width);
            case Text text -> {
                doubles(buf, text.x, text.y, text.z, text.size);
                TEXT.encode(buf, text.text);
            }
            case Mesh mesh -> {
                int floats = Math.min(mesh.triangles.size() / 9, ArLimits.MOST_TRIANGLES) * 9;
                ByteBufCodecs.VAR_INT.encode(buf, floats);
                for (int i = 0; i < floats; i++) {
                    buf.writeFloat(mesh.triangles.get(i));
                }
            }
            case Block block -> {
                doubles(buf, block.x, block.y, block.z);
                ResourceLocation.STREAM_CODEC.encode(buf, block.id);
                int properties = Math.min(block.state.size(), MOST_PROPERTIES);
                ByteBufCodecs.VAR_INT.encode(buf, properties);
                block.state.entrySet().stream().limit(properties).forEach(entry -> {
                    PROPERTY.encode(buf, entry.getKey());
                    PROPERTY.encode(buf, entry.getValue());
                });
            }
            case Item item -> {
                doubles(buf, item.x, item.y, item.z, item.size);
                ResourceLocation.STREAM_CODEC.encode(buf, item.id);
            }
            case Feed feed -> {
                doubles(buf, feed.x, feed.y, feed.z, feed.w);
                ByteBufCodecs.VAR_INT.encode(buf, feed.camera);
            }
        }
        buf.writeInt(shape.colour);
        buf.writeFloat(shape.alpha);
        buf.writeBoolean(shape.through);
        buf.writeBoolean(shape.interact);
    }

    private static ArShape read(ByteBuf buf) {
        int ordinal = ByteBufCodecs.VAR_INT.decode(buf);
        if (ordinal < 0 || ordinal >= Kind.values().length) {
            throw new DecoderException("no AR shape kind " + ordinal);
        }
        Form form = switch (Kind.values()[ordinal]) {
            case BOX -> new Box(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
            case SPHERE -> new Sphere(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
            case CYLINDER -> new Cylinder(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
            case LINE, ARROW -> new Line(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), Kind.values()[ordinal] == Kind.ARROW);
            case TEXT -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                double size = buf.readDouble();
                yield new Text(x, y, z, TEXT.decode(buf), size);
            }
            case MESH -> {
                int floats = ByteBufCodecs.VAR_INT.decode(buf);
                if (floats < 0 || floats > ArLimits.MOST_TRIANGLES * 9) {
                    throw new DecoderException("an AR mesh of " + floats + " numbers");
                }
                List<Float> triangles = new ArrayList<>(floats);
                for (int i = 0; i < floats; i++) {
                    triangles.add(buf.readFloat());
                }
                yield new Mesh(triangles);
            }
            case BLOCK -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buf);
                int properties = ByteBufCodecs.VAR_INT.decode(buf);
                if (properties < 0 || properties > MOST_PROPERTIES) {
                    throw new DecoderException("an AR block with " + properties + " properties");
                }
                Map<String, String> state = new TreeMap<>();
                for (int i = 0; i < properties; i++) {
                    state.put(PROPERTY.decode(buf), PROPERTY.decode(buf));
                }
                yield new Block(x, y, z, id, state);
            }
            case ITEM -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                double size = buf.readDouble();
                yield new Item(x, y, z, ResourceLocation.STREAM_CODEC.decode(buf), size);
            }
            case FEED -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                double w = buf.readDouble();
                yield new Feed(x, y, z, ByteBufCodecs.VAR_INT.decode(buf), w);
            }
        };
        return new ArShape(form, buf.readInt(), buf.readFloat(), buf.readBoolean(), buf.readBoolean());
    }

    private static void doubles(ByteBuf buf, double... values) {
        for (double value : values) {
            buf.writeDouble(value);
        }
    }
}
