package com.voidreclaimer.client.camera;

/**
 * How far the third-person camera stands back from a pilot seated at a Helm, kept free of game classes so it can be unit-tested.
 * The pilot sits somewhere inside the hull, so the camera goes by the ship rather than the pilot's own body: it stands
 * {@link #SHIP_FIT} of the ship's radii plus the pilot's distance from the ship's middle away, which always puts it outside the
 * ship's bounding sphere, with the whole ship inside about a 60 degree cone. A body bigger than that keeps its own distance.
 */
public final class HelmCameraMath {
    /** The ship's radii (half its bounding box's diagonal) the camera stands beyond the pilot's distance from the ship's middle. */
    public static final double SHIP_FIT = 2.0;

    private HelmCameraMath() {}

    /**
     * The camera's distance in blocks: {@code bodyBlocks} is what the body would have on its own (already scaled), {@code shipRadius}
     * half the ship's bounding box's diagonal and {@code pilotOffset} how far the pilot's eyes are from the box's middle.
     */
    public static float distance(float bodyBlocks, double shipRadius, double pilotOffset) {
        if (!(shipRadius > 0.0)) {
            return bodyBlocks;
        }
        return (float) Math.max(bodyBlocks, SHIP_FIT * shipRadius + Math.max(0.0, pilotOffset));
    }

    /** Half the diagonal of a box {@code dx} by {@code dy} by {@code dz}. */
    public static double radius(double dx, double dy, double dz) {
        return 0.5 * Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * The distance the event is given back, in the body's own units: vanilla multiplies it by the body's {@code scale} afterwards,
     * and the orbit camera's {@code zoom} multiplies it last, so the orbit zooms out from the whole ship.
     */
    public static float eventDistance(float blocks, float scale, float zoom) {
        return blocks / (scale > 0f ? scale : 1f) * zoom;
    }
}
