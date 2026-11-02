package com.voidreclaimer.debug;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * How a client's picture of a ship differs from the server's. A client draws a moving ship some ticks behind where the server has it, which is
 * what a pilot aims at and flies by, so a facts panel that gives only the server's ship can mislead by many blocks. The body's own place comes
 * from its client, so it is compared with the client's ship.
 */
public final class ShipGap {
    private ShipGap() {}

    /** One line for a ship near the camera, which may have no name; {@code speed} is the server's, in blocks a second. */
    public static String line(@Nullable String name, Vec3 onClient, Vec3 onServer, Vec3 speed, Vec3 body) {
        double gap = onClient.distanceTo(onServer);
        double perSecond = speed.length();
        String behind = perSecond < 0.1 ? "" : String.format(Locale.ROOT, ", %.1f ticks behind it", gap / perSecond * 20.0);
        Vec3 off = onClient.subtract(body);
        return String.format(Locale.ROOT, "Client sees %s at %.1f %.1f %.1f, %.1f from the server's%s, %.1f %.1f %.1f from the body",
                name == null ? "a ship" : name, onClient.x, onClient.y, onClient.z, gap, behind, off.x, off.y, off.z);
    }
}
