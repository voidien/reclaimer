package com.voidreclaimer.ship;

import net.minecraft.core.Direction;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3fc;

/**
 * The way a ship is going, as the pilot's HUD shows it: the Helm's readout gives the velocity along the Helm's own axes, and this turns
 * it back into the world for the prograde marker and the vertical speed on Earth. Pure, so the signs can be unit-tested.
 */
public final class Prograde {
    /** Blocks a second under which the ship's way is too small to point anywhere, so no marker shows. */
    public static final double SHOWN_FROM = 0.1;
    /** A vertical speed under this, in blocks a second, reads as none rather than "+0.0" or "-0.0". */
    static final double LEVEL = 0.05;

    private Prograde() {}

    /**
     * The ship's velocity in the world, from {@code velocity} along the axes of a Helm whose chair faces {@code facing} (forward, right, up,
     * as the readout has it), on a ship turned by {@code orientation} (ship frame to world).
     */
    public static Vector3d world(Quaterniondc orientation, Direction facing, double[] velocity) {
        Vector3d[] axes = HelmBlockEntity.axes(facing);
        Vector3d along = new Vector3d(axes[0]).mul(velocity[0]).fma(velocity[1], axes[1]).fma(velocity[2], axes[2]);
        return orientation.transform(along);
    }

    /**
     * Whether the ship's way lies ahead of a camera looking along {@code look}: then the marker shows where it goes (prograde), otherwise
     * where it comes from (retrograde), which is then the one ahead.
     */
    public static boolean ahead(Vector3dc velocity, Vector3fc look) {
        return velocity.x() * look.x() + velocity.y() * look.y() + velocity.z() * look.z() >= 0.0;
    }

    /** The vertical speed as the HUD writes it: signed to a tenth ("+1.2", "-0.4"), and "0.0" when level. */
    public static String vertical(double blocksPerSecond) {
        return Math.abs(blocksPerSecond) < LEVEL ? "0.0" : String.format(java.util.Locale.ROOT, "%+.1f", blocksPerSecond);
    }
}
