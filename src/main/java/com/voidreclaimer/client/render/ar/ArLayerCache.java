package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import org.joml.Vector3d;

/**
 * Which layers of the {@code world} display keep a mesh built, and when one is built again or freed (the {@code ar-render-cache} PR):
 * {@link ArRenderer} keeps each shown layer's shapes on the graphics card in the layer's own space and draws them with the layer's matrix
 * of the frame. A layer's mesh is built again only when its shapes change: the same map, or an equal one (the mirror copies a layer's
 * shapes when the layer only moves), keeps it. A mesh no frame asked for since the last {@link #sweep} (its layer or computer gone, the
 * layer hidden or its vessel not here) is freed. Pure: what a mesh is and how it is freed are handed in, so a test counts builds and frees.
 *
 * <p>A layer is built at most once a frame however many changes came in since the last ({@link #get} is asked at draw time with the
 * mirror's shapes of the moment), and a changed layer's build is handed its old mesh ({@link Build#build}) to fill again rather than freed:
 * a layer a program changes every tick keeps the same buffers on the graphics card (the {@code ar-cache-rebuilds} PR).
 *
 * @param <B> a built mesh
 */
public final class ArLayerCache<B> {
    /** Every shape of the layer lies within {@code cc.arDistance}: its mesh is drawn whole. */
    public static final int ALL = 0;
    /** No shape of the layer lies within {@code cc.arDistance}: none of its mesh is drawn. */
    public static final int NONE = 1;
    /** The distance cuts through the layer: its shapes are drawn one by one, each checked, as before the cache. */
    public static final int SOME = 2;

    private record Key(int computer, String layer) {}

    private static final class Entry<B> {
        private Map<String, ArShape> shapes;
        private final B built;
        private boolean asked = true;

        private Entry(Map<String, ArShape> shapes, B built) {
            this.shapes = shapes;
            this.built = built;
        }
    }

    private final Map<Key, Entry<B>> entries = new HashMap<>();
    private final Build<B> build;
    private final Consumer<B> free;
    private int builds;
    private int refills;

    /** How a layer's mesh is made. */
    @FunctionalInterface
    public interface Build<B> {
        /**
         * The mesh of {@code shapes}; {@code previous} is the layer's old mesh when its shapes changed (null for a first build), which this
         * build takes over: it fills it again or frees it, and the cache does not free it.
         */
        B build(Map<String, ArShape> shapes, @Nullable B previous);
    }

    /** A cache that makes a layer's mesh with {@code build} and frees one with {@code free}. */
    public ArLayerCache(Build<B> build, Consumer<B> free) {
        this.build = build;
        this.free = free;
    }

    /** The mesh of computer {@code computer}'s layer {@code layer} with these {@code shapes}: the one kept, or built again if they changed. */
    public B get(int computer, String layer, Map<String, ArShape> shapes) {
        Key key = new Key(computer, layer);
        Entry<B> entry = entries.get(key);
        if (entry != null && (entry.shapes == shapes || entry.shapes.equals(shapes))) {
            entry.shapes = shapes;
            entry.asked = true;
            return entry.built;
        }
        B previous = entry == null ? null : entry.built;
        if (previous != null) {
            refills++;
        }
        builds++;
        Entry<B> made = new Entry<>(shapes, build.build(shapes, previous));
        entries.put(key, made);
        return made.built;
    }

    /** Frees every mesh no {@link #get} asked for since the last sweep: called once a frame, after every shown layer was asked. */
    public void sweep() {
        for (Iterator<Entry<B>> it = entries.values().iterator(); it.hasNext(); ) {
            Entry<B> entry = it.next();
            if (!entry.asked) {
                free.accept(entry.built);
                it.remove();
            } else {
                entry.asked = false;
            }
        }
    }

    /** Frees every mesh: the player left the world, or nothing is drawn any more. */
    public void clear() {
        entries.values().forEach(entry -> free.accept(entry.built));
        entries.clear();
    }

    /** The meshes kept now: for {@code /vrclient} and a test. */
    public int size() {
        return entries.size();
    }

    /** How many meshes were built since this cache was made: for a test. */
    public int builds() {
        return builds;
    }

    /** How many of those builds were handed a changed layer's old mesh: for a test. */
    public int refills() {
        return refills;
    }

    /**
     * The sphere round every non-text shape's place in the layer (the place {@code cc.arDistance} is checked at, {@link ArSpace#place}):
     * its middle {@code x, y, z} and radius, or null for a layer with no such shape.
     */
    @Nullable
    public static double[] bound(Map<String, ArShape> shapes) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        Vector3d place = new Vector3d();
        boolean any = false;
        for (ArShape shape : shapes.values()) {
            if (shape.form() instanceof ArShape.Text) {
                continue;
            }
            ArSpace.place(shape.form(), place);
            minX = Math.min(minX, place.x);
            minY = Math.min(minY, place.y);
            minZ = Math.min(minZ, place.z);
            maxX = Math.max(maxX, place.x);
            maxY = Math.max(maxY, place.y);
            maxZ = Math.max(maxZ, place.z);
            any = true;
        }
        if (!any) {
            return null;
        }
        double x = (minX + maxX) / 2, y = (minY + maxY) / 2, z = (minZ + maxZ) / 2;
        double radius = 0;
        for (ArShape shape : shapes.values()) {
            if (!(shape.form() instanceof ArShape.Text)) {
                radius = Math.max(radius, ArSpace.place(shape.form(), place).distance(x, y, z));
            }
        }
        return new double[] {x, y, z, radius};
    }

    /**
     * {@link #ALL}, {@link #NONE} or {@link #SOME} of a layer's shapes lie within {@code distance} of the player, for its bound's middle
     * {@code centre} blocks from the player and its radius {@code radius} blocks in the world (the layer's scale taken).
     */
    public static int reach(double centre, double radius, double distance) {
        if (centre + radius <= distance) {
            return ALL;
        }
        return centre - radius > distance ? NONE : SOME;
    }
}
