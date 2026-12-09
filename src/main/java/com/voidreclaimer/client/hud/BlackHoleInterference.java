package com.voidreclaimer.client.hud;

import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Instrument interference near a black hole (IDEA-007, the owner's answer n1207a-black-hole-sound: "HUD static and crackle"): the
 * static of a weak link or a storm across the view ({@link StaticLayer}), and a crackle ({@code client/sound/AmbienceSounds}), both
 * growing with the hole's pull on the body. Nothing outside its reach; full at its edge. From what the server told of the black hole
 * near ({@link ClientBlackHole}).
 */
public final class BlackHoleInterference {
    private BlackHoleInterference() {}

    /**
     * How strong the interference is, 0 to 1, for a body {@code distance} blocks from a black hole's middle with its edge {@code edge}
     * blocks round and its pull reaching {@code reach} blocks: the pull (GM over the distance squared) as a share of the way from its
     * strength at the reach (0) to its strength at the edge (1). 0 with no hole near (an edge of 0) or out of reach; 1 at or inside the
     * edge. So it stays faint through most of the reach and climbs steeply near the edge, as the pull does.
     */
    public static double strength(double distance, double edge, double reach) {
        if (edge <= 0.0 || reach <= edge || distance >= reach) {
            return 0.0;
        }
        if (distance <= edge) {
            return 1.0;
        }
        double atReach = (edge / reach) * (edge / reach);
        double here = (edge / distance) * (edge / distance);
        return (here - atReach) / (1.0 - atReach);
    }

    /** The interference the local camera's body feels now: 0 out of deep space or with no hole near. */
    public static double now() {
        Minecraft mc = Minecraft.getInstance();
        Entity body = mc.getCameraEntity();
        if (body == null || !ModDimensions.isDeepSpace(body.level())) {
            return 0.0;
        }
        BlackHoleNearPayload hole = ClientBlackHole.get();
        // From the middle of the body's box, as the black hole row measures it (BlackHoleHudLine).
        double distance = body.getBoundingBox().getCenter().distanceTo(new Vec3(hole.x(), hole.y(), hole.z()));
        return strength(distance, hole.edge(), hole.reach());
    }
}
