package com.voidreclaimer.marks;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * One computer's scene on the {@code "hud"} display (docs/CC_PERIPHERALS.md, "The display API"; the {@code display-hud2d} PR): its named
 * layers of named objects, each object a panel line ({@code text}) or a gauge ({@code gauge}) at its row or slot, or the panel's one camera
 * picture ({@code feed}). Kept beside the computer's
 * {@link ProgramPanel} in {@link ProgramPanels}, which draws a shown layer's objects into that panel and takes a hidden layer's out of it;
 * the scene keeps them either way. A row or slot belongs to one object of the computer's at a time, hidden layers' included. Pure and
 * mutable; kept on the server thread.
 */
public final class HudScene {
    /** An object: a panel line or a gauge, at its index. */
    public sealed interface Item permits Text, Bar, Feed {
        /** Its row (a line) or slot (a gauge), from 1; a feed's is always 1, the panel's one picture. */
        int index();

        /** Whether it is a gauge, which claims slots, not rows. */
        boolean gauge();

        /** Whether it is a camera feed, which claims the panel's one picture, neither a row nor a slot. */
        default boolean feed() {
            return false;
        }
    }

    /** A {@code feed} object: the Hull Camera {@code camera}'s picture under the panel's gauges ({@code cam-display-feed}). */
    public record Feed(int camera) implements Item {
        @Override
        public int index() {
            return 1;
        }

        @Override
        public boolean gauge() {
            return false;
        }

        @Override
        public boolean feed() {
            return true;
        }
    }

    /** A {@code text} object: a panel line. */
    public record Text(ProgramPanel.Line line) implements Item {
        @Override
        public int index() {
            return line.index();
        }

        @Override
        public boolean gauge() {
            return false;
        }
    }

    /** A {@code gauge} object: a panel gauge. */
    public record Bar(ProgramPanel.Gauge bar) implements Item {
        @Override
        public int index() {
            return bar.index();
        }

        @Override
        public boolean gauge() {
            return true;
        }
    }

    /** A layer: whether it is shown, and its objects by id in the order they were first put. */
    public static final class Layer {
        boolean shown = true;
        final Map<String, Item> objects = new LinkedHashMap<>();

        public boolean shown() {
            return shown;
        }

        public Map<String, Item> objects() {
            return java.util.Collections.unmodifiableMap(objects);
        }
    }

    private final Map<String, Layer> layers = new LinkedHashMap<>();

    /** A copy whose layers are its own: what a batch refused whole is put back to ({@link ProgramPanels#putObjects}). */
    HudScene copy() {
        HudScene out = new HudScene();
        layers.forEach((name, layer) -> out.add(name, layer.shown).objects.putAll(layer.objects));
        return out;
    }

    public boolean isEmpty() {
        return layers.isEmpty();
    }

    /** The layer {@code name}, or null. */
    public @Nullable Layer layer(String name) {
        return layers.get(name);
    }

    public int layerCount() {
        return layers.size();
    }

    /** Makes the layer {@code name}, shown or hidden. */
    Layer add(String name, boolean shown) {
        Layer layer = new Layer();
        layer.shown = shown;
        layers.put(name, layer);
        return layer;
    }

    void removeLayer(String name) {
        layers.remove(name);
    }

    /** Whether an object other than {@code layer, id} holds {@code item}'s row (a line), slot (a gauge) or the picture (a feed). */
    public boolean takenByOther(Item item, String layer, String id) {
        for (Map.Entry<String, Layer> entry : layers.entrySet()) {
            for (Map.Entry<String, Item> object : entry.getValue().objects.entrySet()) {
                Item held = object.getValue();
                if (held.gauge() == item.gauge() && held.feed() == item.feed() && held.index() == item.index()
                        && !(entry.getKey().equals(layer) && object.getKey().equals(id))) {
                    return true;
                }
            }
        }
        return false;
    }
}
