package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.display.DisplayChange;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * What a client knows of the shapes its player's computers draw on one 3D display (the {@code ar-api} and {@code display-core} PRs): each
 * computer's layers by name, in the order first made, built from the server's {@link DisplayChange}s to that display applied in the order
 * sent; a change to another display is let be. A layer in the world's frame is drawn in whatever level the player is in (the owner's
 * answer): no change carries a dimension. It checks no limit: the server's {@link ArScene} held them. A change naming a layer or object it
 * does not have does nothing. Pure; on one thread (the client's main thread, where payloads are handled).
 *
 * <p>Objects put in one layer one after another, as a {@code putAll} sends them, are gathered and the layer is built once, when it is next
 * read or another change comes. So take {@link #groups} and {@link #computers} anew for each look: one kept shows no later put.
 */
public final class ArMirror {
    private final ResourceLocation display;
    private final Map<Integer, Map<String, ArGroup>> computers = new LinkedHashMap<>();
    /** The layer objects are being put in, and all its objects with those: null when none is open. */
    private @Nullable Open open;

    private record Open(int computer, String layer, Map<String, ArShape> shapes) {}

    /** A mirror of the display {@code display} (its {@code display_target} id). */
    public ArMirror(ResourceLocation display) {
        this.display = display;
    }

    /** Applies {@code change} if it is to this mirror's display. */
    public void apply(DisplayChange change) {
        if (!change.display().equals(display)) {
            return;
        }
        if (!(change instanceof DisplayChange.Put)) {
            settle();
        }
        switch (change) {
            case DisplayChange.Put put -> put(put);
            case DisplayChange.Layer layer -> {
                Map<String, ArGroup> groups = computers.computeIfAbsent(layer.computer(), id -> new LinkedHashMap<>());
                ArGroup old = groups.get(layer.name());
                ArGroup now = layer.place();
                groups.put(layer.name(), old == null ? now : new ArGroup(now.frame(), now.anchor(), now.vessel(), now.x(), now.y(), now.z(),
                        now.yaw(), now.pitch(), now.roll(), now.scale(), now.shown(), old.shapes()));
            }
            case DisplayChange.RemoveLayer remove -> {
                Map<String, ArGroup> groups = computers.get(remove.computer());
                if (groups != null) {
                    groups.remove(remove.name());
                    if (groups.isEmpty()) {
                        computers.remove(remove.computer());
                    }
                }
            }
            case DisplayChange.Remove remove -> {
                ArGroup group = group(remove.computer(), remove.layer());
                if (group != null) {
                    computers.get(remove.computer()).put(remove.layer(), group.without(remove.id()));
                }
            }
            case DisplayChange.Clear clear -> computers.remove(clear.computer());
            case DisplayChange.ClearAll all -> computers.clear();
        }
    }

    /** Puts one object in the open layer, opening its own first; into a layer it does not have, nothing. */
    private void put(DisplayChange.Put put) {
        if (open == null || open.computer != put.computer() || !open.layer.equals(put.layer())) {
            settle();
            ArGroup group = group(put.computer(), put.layer());
            if (group == null) {
                return;
            }
            open = new Open(put.computer(), put.layer(), new LinkedHashMap<>(group.shapes()));
        }
        open.shapes.put(put.id(), put.object());
    }

    /** Builds the open layer with the objects put in it, and closes it. */
    private void settle() {
        if (open != null) {
            computers.get(open.computer).computeIfPresent(open.layer, (name, group) -> group.withShapes(open.shapes));
            open = null;
        }
    }

    private @Nullable ArGroup group(int computer, String layer) {
        Map<String, ArGroup> groups = computers.get(computer);
        return groups == null ? null : groups.get(layer);
    }

    /** Computer {@code computer}'s layers by name, in the order first made; empty for one that draws nothing. */
    public Map<String, ArGroup> groups(int computer) {
        settle();
        Map<String, ArGroup> groups = computers.get(computer);
        return groups == null ? Map.of() : Collections.unmodifiableMap(groups);
    }

    /** Every computer that draws something, with its layers, in the order each first drew: for the renderer. */
    public Map<Integer, Map<String, ArGroup>> computers() {
        settle();
        return Collections.unmodifiableMap(computers);
    }

    /** Its shapes over every computer: for {@code /vrclient} and a test. */
    public int shapes() {
        settle();
        return computers.values().stream().flatMap(groups -> groups.values().stream()).mapToInt(group -> group.shapes().size()).sum();
    }

    public void clear() {
        open = null;
        computers.clear();
    }
}
