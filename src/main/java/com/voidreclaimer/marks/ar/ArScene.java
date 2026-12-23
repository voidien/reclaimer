package com.voidreclaimer.marks.ar;

import com.voidreclaimer.api.display.DisplayTarget;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What one computer draws in the world for one player through the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II and AR"; the
 * {@code ar-model} PR): its groups by name, in the order first made, each with its shapes. Kept within the computer's limits
 * ({@link ArLimits}): {@code cc.arShapes} shapes, {@code cc.arTriangles} triangles and {@code cc.arGroups} groups over the whole scene.
 * A new shape or group past them is refused; a shape replaced counts only what it adds or takes away, so one already there may always
 * change into one no bigger. Every change says null when done, or why not as a program reads it, in the style of {@code marks/ProgramHud}.
 * Pure; kept by the {@code world} display on the server thread ({@link ProgramAr}) and never saved.
 */
public final class ArScene {
    /** Refusals, as a program reads them. */
    public static final String FULL = "full";
    public static final String TOO_MANY_TRIANGLES = "too_many_triangles";
    public static final String TOO_MANY_GROUPS = "too_many_layers";
    public static final String NO_SUCH_GROUP = "no_such_layer";
    public static final String NO_SUCH_SHAPE = "no_such_object";
    public static final String BAD_SHAPE = "bad_object";
    public static final String BAD_GROUP = "bad_layer";
    public static final String UNNAMED = "unnamed";
    public static final String BAD_NAME = "bad_name";
    /** The longest group or shape name, in characters. */
    public static final int LONGEST_NAME = 32;

    private final Map<String, ArGroup> groups = new LinkedHashMap<>();

    public ArScene() {}

    private ArScene(Map<String, ArGroup> groups) {
        this.groups.putAll(groups);
    }

    /**
     * A copy to send: the scene as it is now, which later changes leave alone (its groups and shapes are records that never change). A
     * payload carries a copy, never the scene itself, as the payload is written on the network thread while the server thread draws on.
     */
    public ArScene copy() {
        return new ArScene(groups);
    }

    /** Its groups by name, in the order first made. */
    public Map<String, ArGroup> groups() {
        return Collections.unmodifiableMap(groups);
    }

    public boolean isEmpty() {
        return groups.isEmpty();
    }

    /** Its shapes over every group. */
    public int shapes() {
        return groups.values().stream().mapToInt(group -> group.shapes().size()).sum();
    }

    /** What its shapes count toward {@code cc.arTriangles}. */
    public int triangles() {
        return groups.values().stream().mapToInt(ArGroup::triangles).sum();
    }

    /**
     * Makes the group {@code name} with {@code options} over a new one's ({@link ArGroup#NEW}), or changes the fields {@code options} gives
     * of the one there, keeping its shapes. Null when done, or why not: {@link #UNNAMED} or {@link #BAD_NAME}, {@link #BAD_GROUP} for a
     * place, turn, scale or vessel the group can't have, {@link #TOO_MANY_GROUPS} for a new group past {@code limits.groups()}.
     */
    public @Nullable String setGroup(String name, ArGroup.Options options, ArLimits limits) {
        String badName = badName(name);
        if (badName != null) {
            return badName;
        }
        ArGroup old = groups.get(name);
        ArGroup next = (old == null ? ArGroup.NEW : old).update(options);
        if (!next.valid()) {
            return BAD_GROUP;
        }
        if (old == null && groups.size() >= limits.groups()) {
            return TOO_MANY_GROUPS;
        }
        groups.put(name, next);
        return null;
    }

    /** Takes the group {@code name} away with its shapes: null, or {@link #NO_SUCH_GROUP}. */
    public @Nullable String removeGroup(String name) {
        return groups.remove(name) == null ? NO_SUCH_GROUP : null;
    }

    /** Takes every group away; whether there was any. */
    public boolean clear() {
        boolean any = !groups.isEmpty();
        groups.clear();
        return any;
    }

    /**
     * Adds {@code shape} as {@code name} to the group {@code group}, or replaces the one of that name. Null when done, or why not:
     * {@link #NO_SUCH_GROUP}, {@link #UNNAMED} or {@link #BAD_NAME}, {@link #BAD_SHAPE} ({@link ArShape#valid}), {@link #FULL} for a new
     * shape past {@code limits.shapes()}, {@link #TOO_MANY_TRIANGLES} when the shape counts more than the one it replaces and the scene would
     * count more than {@code limits.triangles()} (so a shape can always shrink, even in a scene over a limit lowered since).
     */
    public @Nullable String add(String group, String name, ArShape shape, ArLimits limits) {
        ArGroup holder = groups.get(group);
        if (holder == null) {
            return NO_SUCH_GROUP;
        }
        String badName = badName(name);
        if (badName != null) {
            return badName;
        }
        String refusal = refusal(holder.shapes().get(name), shape, shapes(), triangles(), limits);
        if (refusal == null) {
            groups.put(group, holder.with(name, shape));
        }
        return refusal;
    }

    /**
     * Adds each of {@code objects} to the group {@code group}, in their order, as {@link #add} adds one, but builds the group once for all of
     * them. Null when all are in; else the first refused with its id, and the scene is as it was (also when one throws): the group is put
     * back only once every object has passed.
     */
    @Nullable DisplayTarget.Refusal addAll(String group, List<ArEdits.Entry> objects, ArLimits limits) {
        ArGroup holder = groups.get(group);
        Map<String, ArShape> next = holder == null ? Map.of() : new LinkedHashMap<>(holder.shapes());
        int shapes = shapes();
        int triangles = triangles();
        for (ArEdits.Entry entry : objects) {
            ArShape shape = entry.shape();
            String badName = badName(entry.id());
            ArShape old = next.get(entry.id());
            String why = holder == null ? NO_SUCH_GROUP : badName != null ? badName : shape == null ? entry.why()
                    : refusal(old, shape, shapes, triangles, limits);
            if (why != null) {
                return new DisplayTarget.Refusal(why, entry.id());
            }
            next.put(entry.id(), shape);
            shapes += old == null ? 1 : 0;
            triangles += shape.triangles() - (old == null ? 0 : old.triangles());
        }
        if (!objects.isEmpty()) {
            groups.put(group, holder.withShapes(next));
        }
        return null;
    }

    /** Why {@code shape} can't go in for {@code old} (null: as a new one) in a scene of {@code shapes} and {@code triangles}, or null. */
    private static @Nullable String refusal(@Nullable ArShape old, ArShape shape, int shapes, int triangles, ArLimits limits) {
        if (!shape.valid()) {
            return BAD_SHAPE;
        }
        if (old == null && shapes >= limits.shapes()) {
            return FULL;
        }
        int before = old == null ? 0 : old.triangles();
        return shape.triangles() > before && triangles - before + shape.triangles() > limits.triangles() ? TOO_MANY_TRIANGLES : null;
    }

    /** Takes the shape {@code name} out of the group {@code group}: null, {@link #NO_SUCH_GROUP} or {@link #NO_SUCH_SHAPE}. */
    public @Nullable String remove(String group, String name) {
        ArGroup holder = groups.get(group);
        if (holder == null) {
            return NO_SUCH_GROUP;
        }
        if (!holder.shapes().containsKey(name)) {
            return NO_SUCH_SHAPE;
        }
        groups.put(group, holder.without(name));
        return null;
    }

    /** Why {@code name} can't name a group or shape, or null when it can: {@link #UNNAMED} when blank, {@link #BAD_NAME} when too long. */
    public static @Nullable String badName(String name) {
        if (name.isBlank()) {
            return UNNAMED;
        }
        return name.codePointCount(0, name.length()) > LONGEST_NAME ? BAD_NAME : null;
    }

    private static final StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(LONGEST_NAME * 2);

    /**
     * To the player's client, a whole scene in one go (the {@code ar-api} PR's payload, which carries a {@link #copy}). Bounded: at most
     * {@link ArLimits#MOST_GROUPS} groups, the first made, each as {@link ArGroup#STREAM_CODEC} bounds it; the costliest scene the limits
     * allow fits one packet ({@link ArLimits}).
     */
    public static final StreamCodec<ByteBuf, ArScene> STREAM_CODEC = StreamCodec.of(ArScene::write, ArScene::read);

    private static void write(ByteBuf buf, ArScene scene) {
        int count = Math.min(scene.groups.size(), ArLimits.MOST_GROUPS);
        ByteBufCodecs.VAR_INT.encode(buf, count);
        scene.groups.entrySet().stream().limit(count).forEach(entry -> {
            NAME.encode(buf, entry.getKey());
            ArGroup.STREAM_CODEC.encode(buf, entry.getValue());
        });
    }

    private static ArScene read(ByteBuf buf) {
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        if (count < 0 || count > ArLimits.MOST_GROUPS) {
            throw new DecoderException("an AR scene of " + count + " groups");
        }
        Map<String, ArGroup> groups = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            groups.put(NAME.decode(buf), ArGroup.STREAM_CODEC.decode(buf));
        }
        return new ArScene(groups);
    }
}
