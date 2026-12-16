package com.voidreclaimer.display;

import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ar.ArEdits;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * A Holo Projector's scene (docs/design/ui.md, "Display scene API"; the {@code display-holo} PR): what each computer beside it drew on it
 * through the {@code display} global, its layers ({@link ArGroup}) of objects ({@link ArShape}), each computer's under the world display's
 * limits ({@link ArLimits}). Drawn only while the projector's mode is {@code scene}; a layer put in another mode is kept and drawn once it
 * is. Every layer on a projector is public (everyone near sees it), so a layer is made only with {@code public = true}: a private layer
 * never reaches a public display. Never saved: the program redraws, as it does in the world. Rides the projector's block entity update to
 * every client near ({@link #encode}). Pure.
 */
public final class HoloScene {
    /** A layer made, or changed, without {@code public = true}: a projector is seen by everyone near. */
    public static final String PRIVATE_LAYER = "private";
    /** The one frame a projector's layer is in: its own place and facing, scaled with it. */
    public static final String FRAME = "projector";
    /** The most computers whose scenes the wire reads: a computer reaches a projector on one of its six sides. */
    public static final int MOST_COMPUTERS = 16;

    /** One computer's scene, and the boot it was drawn in: it goes when the computer stops or reboots. */
    private record Drawn(long boot, ArScene scene) {}

    private final Map<Integer, Drawn> computers = new LinkedHashMap<>();
    /** Whether an edit let an older boot's scene go since {@link #takeDropped} last asked: clients must be told, even if the edit failed. */
    private boolean dropped;

    /**
     * Why {@code options} can't make or change a layer on a projector, or null: {@link #PRIVATE_LAYER} for a new layer without
     * {@code public = true}, or any layer given {@code public = false}; {@link ArScene#BAD_GROUP} for a {@code public} that is no boolean.
     */
    public static @Nullable String privacy(boolean exists, @Nullable Map<?, ?> options) {
        Object given = options == null ? null : options.get("public");
        if (given == null) {
            return exists ? null : PRIVATE_LAYER;
        }
        if (!(given instanceof Boolean shown)) {
            return ArScene.BAD_GROUP;
        }
        return shown ? null : PRIVATE_LAYER;
    }

    /** {@code options} as the world display's table reader takes them: the frame (always {@link #FRAME}) and {@code public} left out. */
    public static @Nullable Map<?, ?> withoutOwnKeys(@Nullable Map<?, ?> options) {
        if (options == null) {
            return null;
        }
        Map<Object, Object> out = new HashMap<>(options);
        out.remove("frame");
        out.remove("public");
        out.remove("vessel");
        return out;
    }

    /** Computer {@code computer}'s scene in boot {@code boot}: a fresh one when it had none, or drew it in another boot. */
    private ArScene scene(int computer, long boot) {
        Drawn drawn = computers.get(computer);
        if (drawn == null || drawn.boot() != boot) {
            dropped |= drawn != null && !drawn.scene().isEmpty();
            drawn = new Drawn(boot, new ArScene());
            computers.put(computer, drawn);
        }
        return drawn.scene();
    }

    /** Whether computer {@code computer}'s layer {@code layer} is there (in boot {@code boot}). */
    public boolean hasLayer(int computer, long boot, String layer) {
        Drawn drawn = computers.get(computer);
        return drawn != null && drawn.boot() == boot && drawn.scene().groups().containsKey(layer);
    }

    /** {@code setLayer}: null when done, or why not ({@link ArScene#setGroup}). */
    public @Nullable String setLayer(int computer, long boot, String layer, ArGroup.Options options, ArLimits limits) {
        ArScene scene = scene(computer, boot);
        String why = scene.setGroup(layer, options.withFrame(ArGroup.Frame.WORLD), limits);
        tidy(computer);
        return why;
    }

    /** {@code put}: null when done, or why not ({@link ArScene#add}). */
    public @Nullable String put(int computer, long boot, String layer, String id, ArShape object, ArLimits limits) {
        String why = scene(computer, boot).add(layer, id, object, limits);
        tidy(computer);
        return why;
    }

    /**
     * {@code putAll}: puts each of {@code objects} in their order as {@link #put} does, whole: at the first refused one the computer's
     * scene is put back as it was and the refusal names that object's id; null when all are in.
     */
    public @Nullable DisplayTarget.Refusal putAll(int computer, long boot, String layer, List<ArEdits.Entry> objects, ArLimits limits) {
        ArScene scene = scene(computer, boot);
        ArScene before = scene.copy();
        for (ArEdits.Entry entry : objects) {
            String why = entry.shape() == null ? (!scene.groups().containsKey(layer) ? ArScene.NO_SUCH_GROUP : entry.why())
                    : scene.add(layer, entry.id(), entry.shape(), limits);
            if (why != null) {
                computers.put(computer, new Drawn(boot, before));
                tidy(computer);
                return new DisplayTarget.Refusal(why, entry.id());
            }
        }
        tidy(computer);
        return null;
    }

    /** {@code remove}: null when done, or why not ({@link ArScene#remove}). */
    public @Nullable String remove(int computer, long boot, String layer, String id) {
        String why = scene(computer, boot).remove(layer, id);
        tidy(computer);
        return why;
    }

    /** {@code removeLayer}: null when done, or why not ({@link ArScene#removeGroup}). */
    public @Nullable String removeLayer(int computer, long boot, String layer) {
        String why = scene(computer, boot).removeGroup(layer);
        tidy(computer);
        return why;
    }

    /** Takes everything computer {@code computer} drew away; whether there was any. */
    public boolean clear(int computer) {
        Drawn drawn = computers.remove(computer);
        return drawn != null && !drawn.scene().isEmpty();
    }

    /**
     * Whether an edit since the last ask let go of what a computer drew in an earlier boot (a rebooted program's first call), and so
     * changed what clients draw even when the edit itself was refused; asking resets it.
     */
    public boolean takeDropped() {
        boolean was = dropped;
        dropped = false;
        return was;
    }

    /** Lets an empty scene go, so a computer that drew nothing is not kept. */
    private void tidy(int computer) {
        Drawn drawn = computers.get(computer);
        if (drawn != null && drawn.scene().isEmpty()) {
            computers.remove(computer);
        }
    }

    /** The computers that drew, with the boot each drew in: for the projector's check that each still reaches it. */
    public Map<Integer, Long> boots() {
        Map<Integer, Long> out = new LinkedHashMap<>();
        computers.forEach((id, drawn) -> out.put(id, drawn.boot()));
        return out;
    }

    /** Every computer's layers, in the order each first drew: for the renderer and a test. */
    public Map<Integer, Map<String, ArGroup>> layers() {
        Map<Integer, Map<String, ArGroup>> out = new LinkedHashMap<>();
        computers.forEach((id, drawn) -> out.put(id, Collections.unmodifiableMap(drawn.scene().groups())));
        return out;
    }

    public boolean isEmpty() {
        return computers.isEmpty();
    }

    /** Every computer's scene as bytes, for the block entity's update tag (never its save). */
    public byte[] encode() {
        ByteBuf buf = Unpooled.buffer();
        try {
            int count = Math.min(computers.size(), MOST_COMPUTERS);
            ByteBufCodecs.VAR_INT.encode(buf, count);
            computers.entrySet().stream().limit(count).forEach(entry -> {
                ByteBufCodecs.VAR_INT.encode(buf, entry.getKey());
                ArScene.STREAM_CODEC.encode(buf, entry.getValue().scene());
            });
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    /** The layers {@link #encode} wrote, by computer; empty for none or bytes that read as no scene. */
    public static Map<Integer, Map<String, ArGroup>> decode(byte[] bytes) {
        Map<Integer, Map<String, ArGroup>> out = new LinkedHashMap<>();
        if (bytes.length == 0) {
            return out;
        }
        ByteBuf buf = Unpooled.wrappedBuffer(bytes);
        try {
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            if (count < 0 || count > MOST_COMPUTERS) {
                return Map.of();
            }
            for (int i = 0; i < count; i++) {
                int id = ByteBufCodecs.VAR_INT.decode(buf);
                out.put(id, Collections.unmodifiableMap(new LinkedHashMap<>(ArScene.STREAM_CODEC.decode(buf).groups())));
            }
            return out;
        } catch (DecoderException | IndexOutOfBoundsException broken) {
            return Map.of();
        } finally {
            buf.release();
        }
    }
}
