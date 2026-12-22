package com.voidreclaimer.marks.ar;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A group of AR shapes (docs/design/ui.md, "HUD Link Mk II and AR"; the {@code ar-model} PR): one frame, place, turn and scale for every
 * shape in it, so one {@code setLayer} call moves them all. The shapes lie in the group's own frame: turned by yaw, then pitch, then
 * roll, scaled, then moved to its place. Pure; never saved.
 *
 * @param frame  what its place is in
 * @param anchor in the player's frame, what it follows; kept, and unused, in the others
 * @param vessel in a vessel's frame, the vessel's id as the Vessel Sensor gives it, or null for the computer's own (looked up by the
 *               {@code world} display, {@code no_vessel} when there is none)
 * @param x      its place: world coordinates, an offset from the player, or in the vessel's blocks
 * @param yaw    degrees about its frame's up
 * @param pitch  degrees, nose up
 * @param roll   degrees
 * @param scale  how big its shapes are drawn, above 0 and at most {@link ArShape#LARGEST}; 1 by default
 * @param shown  whether it is drawn: a hidden group keeps its place and shapes, and a program shows it again with one call; true by
 *               default (the {@code display-core} PR)
 * @param shapes its shapes by name, in the order first added: a replaced shape keeps its place
 */
public record ArGroup(Frame frame, Anchor anchor, @Nullable String vessel, double x, double y, double z, double yaw, double pitch,
        double roll, double scale, boolean shown, Map<String, ArShape> shapes) {
    /** A new group's: in the world, at its middle, unturned, at scale 1, with no shapes. */
    public static final ArGroup NEW = new ArGroup(Frame.WORLD, Anchor.BODY, null, 0, 0, 0, 0, 0, 0, 1, true, Map.of());
    /** The longest vessel id, in characters: a vessel's id is a UUID, 36. */
    public static final int LONGEST_VESSEL = 64;

    /** What a group's place is in: a fixed set (docs/design/extension-points.md, "Fixed sets"), each followed by its own drawing code. */
    public enum Frame {
        /** World coordinates. */
        WORLD,
        /** Moves with the player, by its {@link Anchor}. */
        PLAYER,
        /** Moves and turns with a vessel (a Sable sub-level), drawn at its render pose. */
        VESSEL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Frame byId(String id) {
            for (Frame frame : values()) {
                if (frame.id().equals(id)) {
                    return frame;
                }
            }
            return null;
        }
    }

    /** What a group in the player's frame follows: a fixed set, as {@link Frame}. */
    public enum Anchor {
        /** The body: its place, turning with the body's yaw but not the look. */
        BODY,
        /** The head: its place and the look. */
        HEAD;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Anchor byId(String id) {
            for (Anchor anchor : values()) {
                if (anchor.id().equals(id)) {
                    return anchor;
                }
            }
            return null;
        }
    }

    /**
     * What an {@code setLayer} call changes: each field null where the program left it out, which keeps the group's own. Built from
     * {@link #NONE} with the {@code with} methods.
     *
     * @param vessel the vessel's id, or {@link #OWN_VESSEL} to go back to the computer's own; null keeps the group's
     */
    public record Options(@Nullable Frame frame, @Nullable Anchor anchor, @Nullable String vessel, @Nullable Double x, @Nullable Double y,
            @Nullable Double z, @Nullable Double yaw, @Nullable Double pitch, @Nullable Double roll, @Nullable Double scale,
            @Nullable Boolean shown) {
        public static final Options NONE = new Options(null, null, null, null, null, null, null, null, null, null, null);
        /** The vessel option that means the computer's own vessel. */
        public static final String OWN_VESSEL = "";

        public Options withFrame(Frame value) {
            return new Options(value, anchor, vessel, x, y, z, yaw, pitch, roll, scale, shown);
        }

        public Options withAnchor(Anchor value) {
            return new Options(frame, value, vessel, x, y, z, yaw, pitch, roll, scale, shown);
        }

        public Options withVessel(String value) {
            return new Options(frame, anchor, value, x, y, z, yaw, pitch, roll, scale, shown);
        }

        public Options withPlace(double newX, double newY, double newZ) {
            return new Options(frame, anchor, vessel, newX, newY, newZ, yaw, pitch, roll, scale, shown);
        }

        public Options withX(double value) {
            return new Options(frame, anchor, vessel, value, y, z, yaw, pitch, roll, scale, shown);
        }

        public Options withY(double value) {
            return new Options(frame, anchor, vessel, x, value, z, yaw, pitch, roll, scale, shown);
        }

        public Options withZ(double value) {
            return new Options(frame, anchor, vessel, x, y, value, yaw, pitch, roll, scale, shown);
        }

        public Options withYaw(double value) {
            return new Options(frame, anchor, vessel, x, y, z, value, pitch, roll, scale, shown);
        }

        public Options withPitch(double value) {
            return new Options(frame, anchor, vessel, x, y, z, yaw, value, roll, scale, shown);
        }

        public Options withRoll(double value) {
            return new Options(frame, anchor, vessel, x, y, z, yaw, pitch, value, scale, shown);
        }

        public Options withScale(double value) {
            return new Options(frame, anchor, vessel, x, y, z, yaw, pitch, roll, value, shown);
        }

        public Options withShown(boolean value) {
            return new Options(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, value);
        }
    }

    public ArGroup {
        shapes = Collections.unmodifiableMap(new LinkedHashMap<>(shapes));
    }

    /** This group with the fields {@code options} gives changed and every other kept, its shapes too. */
    public ArGroup update(Options options) {
        String nextVessel = options.vessel() == null ? vessel : options.vessel().equals(Options.OWN_VESSEL) ? null : options.vessel();
        return new ArGroup(or(options.frame(), frame), or(options.anchor(), anchor), nextVessel, or(options.x(), x), or(options.y(), y),
                or(options.z(), z), or(options.yaw(), yaw), or(options.pitch(), pitch), or(options.roll(), roll), or(options.scale(), scale),
                or(options.shown(), shown), shapes);
    }

    /** Whether the {@code world} display takes it ({@link ArScene#BAD_GROUP} if not): its place near, its turns finite, its scale a size. */
    public boolean valid() {
        return ArShape.near(x) && ArShape.near(y) && ArShape.near(z) && Double.isFinite(yaw) && Double.isFinite(pitch) && Double.isFinite(roll)
                && ArShape.sized(scale) && (vessel == null || (!vessel.isEmpty() && vessel.length() <= LONGEST_VESSEL));
    }

    /** With {@code shape} as {@code name}, in place of the one of that name or after the others. */
    public ArGroup with(String name, ArShape shape) {
        Map<String, ArShape> next = new LinkedHashMap<>(shapes);
        next.put(name, shape);
        return new ArGroup(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, shown, next);
    }

    /** With {@code next} for its shapes, copied once: for many shapes changed together. */
    ArGroup withShapes(Map<String, ArShape> next) {
        return new ArGroup(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, shown, next);
    }

    /** Without the shape {@code name}. */
    public ArGroup without(String name) {
        Map<String, ArShape> next = new LinkedHashMap<>(shapes);
        next.remove(name);
        return new ArGroup(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, shown, next);
    }

    /** What its shapes count toward {@code cc.arTriangles}. */
    public int triangles() {
        return shapes.values().stream().mapToInt(ArShape::triangles).sum();
    }

    private static <T> T or(@Nullable T given, T kept) {
        return given == null ? kept : given;
    }

    private static final StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(ArScene.LONGEST_NAME * 2);
    private static final StreamCodec<ByteBuf, String> VESSEL = ByteBufCodecs.stringUtf8(LONGEST_VESSEL * 2);

    /** To the player's client. Bounded: at most {@link ArLimits#MOST_SHAPES} shapes, the first added. */
    public static final StreamCodec<ByteBuf, ArGroup> STREAM_CODEC = StreamCodec.of(ArGroup::write, ArGroup::read);

    private static void write(ByteBuf buf, ArGroup group) {
        ByteBufCodecs.VAR_INT.encode(buf, group.frame.ordinal());
        ByteBufCodecs.VAR_INT.encode(buf, group.anchor.ordinal());
        buf.writeBoolean(group.vessel != null);
        if (group.vessel != null) {
            VESSEL.encode(buf, group.vessel);
        }
        for (double value : new double[] {group.x, group.y, group.z, group.yaw, group.pitch, group.roll, group.scale}) {
            buf.writeDouble(value);
        }
        buf.writeBoolean(group.shown);
        int count = Math.min(group.shapes.size(), ArLimits.MOST_SHAPES);
        ByteBufCodecs.VAR_INT.encode(buf, count);
        group.shapes.entrySet().stream().limit(count).forEach(entry -> {
            NAME.encode(buf, entry.getKey());
            ArShape.STREAM_CODEC.encode(buf, entry.getValue());
        });
    }

    private static ArGroup read(ByteBuf buf) {
        Frame frame = Frame.values()[ordinal(buf, Frame.values().length)];
        Anchor anchor = Anchor.values()[ordinal(buf, Anchor.values().length)];
        String vessel = buf.readBoolean() ? VESSEL.decode(buf) : null;
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        double yaw = buf.readDouble();
        double pitch = buf.readDouble();
        double roll = buf.readDouble();
        double scale = buf.readDouble();
        boolean shown = buf.readBoolean();
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        if (count < 0 || count > ArLimits.MOST_SHAPES) {
            throw new DecoderException("an AR group of " + count + " shapes");
        }
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            shapes.put(NAME.decode(buf), ArShape.STREAM_CODEC.decode(buf));
        }
        return new ArGroup(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, shown, shapes);
    }

    private static int ordinal(ByteBuf buf, int count) {
        int ordinal = ByteBufCodecs.VAR_INT.decode(buf);
        if (ordinal < 0 || ordinal >= count) {
            throw new DecoderException("no AR group setting " + ordinal);
        }
        return ordinal;
    }
}
