package com.voidreclaimer.shipcam;

import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ar.ArScene;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * A joined Video Screen's scene (ship cameras PR 11, {@code cam-screen-display}): what each computer beside one of its screens drew on it
 * through the {@code display} global, its layers of {@link ScreenObjects.Shape}s, each computer's within its own limits. Kept by the joined
 * screen's bottom-left screen, which draws it over the picture; every layer is public (everyone near sees the screen), so a layer is made
 * only with {@code public = true}. Never saved, and let go when the joined screen joins or is cut: the program redraws, as on a monitor that
 * re-forms. Rides the bottom-left screen's block entity update to every client near ({@link #encode}). Pure.
 */
public final class ScreenScene {
    /** The most computers whose scenes it keeps: a new one past them is {@link ArScene#FULL}. */
    public static final int MOST_COMPUTERS = 16;
    /** The most layers or objects the wire reads for one computer: the config's highest. */
    static final int MOST_READ = 512;

    /** A layer: its options, and its objects by id in the order first put. */
    public record Layer(ScreenObjects.Options options, Map<String, ScreenObjects.Shape> objects) {}

    /** What one computer may keep: objects over all its layers, and layers. */
    public record Limits(int objects, int layers) {}

    /** One computer's layers, in the order first made, and the boot it drew them in: they go when the computer stops or reboots. */
    private record Drawn(long boot, Map<String, Layer> layers) {
        Drawn copy() {
            Map<String, Layer> out = new LinkedHashMap<>();
            layers.forEach((name, layer) -> out.put(name, new Layer(layer.options(), new LinkedHashMap<>(layer.objects()))));
            return new Drawn(boot, out);
        }

        int objects() {
            return layers.values().stream().mapToInt(layer -> layer.objects().size()).sum();
        }
    }

    private final Map<Integer, Drawn> computers = new LinkedHashMap<>();
    /** Whether an edit let an older boot's scene go since {@link #takeDropped} last asked: clients must be told, even if the edit failed. */
    private boolean dropped;

    /** Why {@code name} can't name a layer or object: {@link ArScene#UNNAMED}, {@link ArScene#BAD_NAME}; null when it can. */
    static @Nullable String badName(String name) {
        return name.isEmpty() ? ArScene.UNNAMED : name.length() > ArScene.LONGEST_NAME ? ArScene.BAD_NAME : null;
    }

    /**
     * Computer {@code computer}'s layers in boot {@code boot}: fresh ones when it had none or drew them in another boot; null when it had
     * none and {@link #MOST_COMPUTERS} others already drew.
     */
    private @Nullable Drawn drawn(int computer, long boot) {
        Drawn drawn = computers.get(computer);
        if (drawn == null && computers.size() >= MOST_COMPUTERS) {
            return null;
        }
        if (drawn == null || drawn.boot() != boot) {
            dropped |= drawn != null && !drawn.layers().isEmpty();
            drawn = new Drawn(boot, new LinkedHashMap<>());
            computers.put(computer, drawn);
        }
        return drawn;
    }

    /** Whether computer {@code computer}'s layer {@code layer} is there (in boot {@code boot}). */
    public boolean hasLayer(int computer, long boot, String layer) {
        Drawn drawn = computers.get(computer);
        return drawn != null && drawn.boot() == boot && drawn.layers().containsKey(layer);
    }

    /** {@code setLayer}: makes the layer or changes what {@code change} gives; null when done, or why not. */
    public @Nullable String setLayer(int computer, long boot, String layer, ScreenObjects.Change change, Limits limits) {
        String bad = badName(layer);
        if (bad != null) {
            return bad;
        }
        Drawn drawn = drawn(computer, boot);
        if (drawn == null) {
            return ArScene.FULL;
        }
        Layer old = drawn.layers().get(layer);
        if (old == null && drawn.layers().size() >= limits.layers()) {
            tidy(computer);
            return ArScene.TOO_MANY_GROUPS;
        }
        drawn.layers().put(layer, new Layer(change.over(old == null ? ScreenObjects.Options.NEW : old.options()),
                old == null ? new LinkedHashMap<>() : old.objects()));
        return null;
    }

    /** {@code put}: adds {@code object} as {@code id}, or in place of the one of that id (keeping its place in the order); null when done. */
    public @Nullable String put(int computer, long boot, String layer, String id, ScreenObjects.Shape object, Limits limits) {
        Drawn drawn = computers.get(computer);
        if (drawn == null || drawn.boot() != boot) {
            drawn(computer, boot);
            tidy(computer);
            return ArScene.NO_SUCH_GROUP;
        }
        return put(drawn, layer, id, object, limits);
    }

    private static @Nullable String put(Drawn drawn, String layer, String id, ScreenObjects.Shape object, Limits limits) {
        Layer held = drawn.layers().get(layer);
        if (held == null) {
            return ArScene.NO_SUCH_GROUP;
        }
        String bad = badName(id);
        if (bad != null) {
            return bad;
        }
        if (!held.objects().containsKey(id) && drawn.objects() >= limits.objects()) {
            return ArScene.FULL;
        }
        held.objects().put(id, object);
        return null;
    }

    /**
     * {@code putAll}: each of {@code objects} (id to object, or to null and why it was refused when read) as {@link #put} does, whole: at
     * the first refused one the computer's layers are put back as they were and the refusal names its id; null when all are in.
     */
    public @Nullable DisplayTarget.Refusal putAll(int computer, long boot, String layer, List<Entry> objects, Limits limits) {
        Drawn drawn = computers.get(computer);
        if (drawn == null || drawn.boot() != boot || !drawn.layers().containsKey(layer)) {
            drawn(computer, boot);
            tidy(computer);
            return new DisplayTarget.Refusal(ArScene.NO_SUCH_GROUP, objects.isEmpty() ? null : objects.getFirst().id());
        }
        Drawn before = drawn.copy();
        for (Entry entry : objects) {
            String why = entry.object() == null ? entry.why() : put(drawn, layer, entry.id(), entry.object(), limits);
            if (why != null) {
                computers.put(computer, before);
                return new DisplayTarget.Refusal(why, entry.id());
            }
        }
        return null;
    }

    /** One object of a {@code putAll}: read, or refused as read. */
    public record Entry(String id, @Nullable ScreenObjects.Shape object, @Nullable String why) {}

    /** {@code remove}: null when done, or why not. */
    public @Nullable String remove(int computer, long boot, String layer, String id) {
        Drawn drawn = computers.get(computer);
        Layer held = drawn == null || drawn.boot() != boot ? null : drawn.layers().get(layer);
        if (held == null) {
            drawn(computer, boot);
            tidy(computer);
            return ArScene.NO_SUCH_GROUP;
        }
        return held.objects().remove(id) == null ? ArScene.NO_SUCH_SHAPE : null;
    }

    /** {@code removeLayer}: null when done, or why not. */
    public @Nullable String removeLayer(int computer, long boot, String layer) {
        Drawn drawn = computers.get(computer);
        if (drawn == null || drawn.boot() != boot || drawn.layers().remove(layer) == null) {
            drawn(computer, boot);
            tidy(computer);
            return ArScene.NO_SUCH_GROUP;
        }
        tidy(computer);
        return null;
    }

    /** Takes everything computer {@code computer} drew away; whether there was any. */
    public boolean clear(int computer) {
        Drawn drawn = computers.remove(computer);
        return drawn != null && !drawn.layers().isEmpty();
    }

    /** Takes every computer's scene away (the joined screen joined or was cut); whether there was any. */
    public boolean clearAll() {
        boolean any = !computers.isEmpty();
        computers.clear();
        return any;
    }

    /** Whether an edit since the last ask let go of what a computer drew in an earlier boot; asking resets it. */
    public boolean takeDropped() {
        boolean was = dropped;
        dropped = false;
        return was;
    }

    /** Lets a computer with no layers go, so one that drew nothing is not kept. */
    private void tidy(int computer) {
        Drawn drawn = computers.get(computer);
        if (drawn != null && drawn.layers().isEmpty()) {
            computers.remove(computer);
        }
    }

    /** The computers that drew, with the boot each drew in: for the screen's check that each still reaches it. */
    public Map<Integer, Long> boots() {
        Map<Integer, Long> out = new LinkedHashMap<>();
        computers.forEach((id, drawn) -> out.put(id, drawn.boot()));
        return out;
    }

    /** Every computer's layers, in the order each first drew: for the renderer and a test. */
    public Map<Integer, Map<String, Layer>> layers() {
        Map<Integer, Map<String, Layer>> out = new LinkedHashMap<>();
        computers.forEach((id, drawn) -> out.put(id, Collections.unmodifiableMap(drawn.layers())));
        return out;
    }

    public boolean isEmpty() {
        return computers.isEmpty();
    }

    /** Every computer's layers as bytes, for the block entity's update tag (never its save). */
    public byte[] encode() {
        return encode(layers());
    }

    /** {@code layers} as bytes: what {@link #decode} reads back. */
    static byte[] encode(Map<Integer, Map<String, Layer>> layers) {
        ByteBuf buf = Unpooled.buffer();
        try {
            ByteBufCodecs.VAR_INT.encode(buf, layers.size());
            layers.forEach((id, drawn) -> {
                ByteBufCodecs.VAR_INT.encode(buf, id);
                ByteBufCodecs.VAR_INT.encode(buf, drawn.size());
                drawn.forEach((name, layer) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buf, name);
                    ScreenObjects.Options.STREAM_CODEC.encode(buf, layer.options());
                    ByteBufCodecs.VAR_INT.encode(buf, layer.objects().size());
                    layer.objects().forEach((key, object) -> {
                        ByteBufCodecs.STRING_UTF8.encode(buf, key);
                        ScreenObjects.Shape.STREAM_CODEC.encode(buf, object);
                    });
                });
            });
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    /** The layers {@link #encode} wrote, by computer; empty for none or bytes that read as no scene. */
    public static Map<Integer, Map<String, Layer>> decode(byte[] bytes) {
        if (bytes.length == 0) {
            return Map.of();
        }
        ByteBuf buf = Unpooled.wrappedBuffer(bytes);
        try {
            Map<Integer, Map<String, Layer>> out = new LinkedHashMap<>();
            int count = count(buf, MOST_COMPUTERS);
            for (int i = 0; i < count; i++) {
                int id = ByteBufCodecs.VAR_INT.decode(buf);
                Map<String, Layer> drawn = new LinkedHashMap<>();
                int layers = count(buf, MOST_READ);
                for (int j = 0; j < layers; j++) {
                    String name = ByteBufCodecs.STRING_UTF8.decode(buf);
                    ScreenObjects.Options options = ScreenObjects.Options.STREAM_CODEC.decode(buf);
                    Map<String, ScreenObjects.Shape> objects = new LinkedHashMap<>();
                    int shapes = count(buf, MOST_READ);
                    for (int k = 0; k < shapes; k++) {
                        objects.put(ByteBufCodecs.STRING_UTF8.decode(buf), ScreenObjects.Shape.STREAM_CODEC.decode(buf));
                    }
                    drawn.put(name, new Layer(options, Collections.unmodifiableMap(objects)));
                }
                out.put(id, Collections.unmodifiableMap(drawn));
            }
            return out;
        } catch (DecoderException | IndexOutOfBoundsException broken) {
            return Map.of();
        } finally {
            buf.release();
        }
    }

    private static int count(ByteBuf buf, int most) {
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        if (count < 0 || count > most) {
            throw new DecoderException("a count of " + count);
        }
        return count;
    }
}
