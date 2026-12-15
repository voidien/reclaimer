package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.display.DisplayChange;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;

/**
 * What a client knows of the shapes its player's computers draw on one 3D display (the {@code ar-api} and {@code display-core} PRs): each
 * computer's layers by name, in the order first made, built from the server's {@link DisplayChange}s to that display applied in the order
 * sent; a change to another display is let be. A layer in the world's frame is drawn in whatever level the player is in (the owner's
 * answer): no change carries a dimension. It checks no limit: the server's {@link ArScene} held them. A change naming a layer or object it
 * does not have does nothing. Pure; on one thread (the client's main thread, where payloads are handled).
 */
public final class ArMirror {
    private final ResourceLocation display;
    private final Map<Integer, Map<String, ArGroup>> computers = new LinkedHashMap<>();

    /** A mirror of the display {@code display} (its {@code display_target} id). */
    public ArMirror(ResourceLocation display) {
        this.display = display;
    }

    /** Applies {@code change} if it is to this mirror's display. */
    public void apply(DisplayChange change) {
        if (!change.display().equals(display)) {
            return;
        }
        switch (change) {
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
            case DisplayChange.Put put -> change(put.computer(), put.layer(), group -> group.with(put.id(), put.object()));
            case DisplayChange.Remove remove -> change(remove.computer(), remove.layer(), group -> group.without(remove.id()));
            case DisplayChange.Clear clear -> computers.remove(clear.computer());
            case DisplayChange.ClearAll all -> computers.clear();
        }
    }

    private void change(int computer, String name, UnaryOperator<ArGroup> change) {
        Map<String, ArGroup> groups = computers.get(computer);
        ArGroup group = groups == null ? null : groups.get(name);
        if (group != null) {
            groups.put(name, change.apply(group));
        }
    }

    /** Computer {@code computer}'s layers by name, in the order first made; empty for one that draws nothing. */
    public Map<String, ArGroup> groups(int computer) {
        Map<String, ArGroup> groups = computers.get(computer);
        return groups == null ? Map.of() : Collections.unmodifiableMap(groups);
    }

    /** Every computer that draws something, with its layers, in the order each first drew: for the renderer. */
    public Map<Integer, Map<String, ArGroup>> computers() {
        return Collections.unmodifiableMap(computers);
    }

    /** Its shapes over every computer: for {@code /vrclient} and a test. */
    public int shapes() {
        return computers.values().stream().flatMap(groups -> groups.values().stream()).mapToInt(group -> group.shapes().size()).sum();
    }

    public void clear() {
        computers.clear();
    }
}
