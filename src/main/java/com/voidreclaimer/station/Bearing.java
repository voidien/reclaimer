package com.voidreclaimer.station;

import java.util.Locale;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where something is from the player, in words (pure): which way it lies most, against where the player faces, and how far. "The nearest
 * is 4 blocks below you" (UI 6.1).
 *
 * @param way the way it lies most
 * @param distance how far it is, in whole blocks, at least 1
 */
public record Bearing(Way way, int distance) {
    /** A way from the player. A fixed set by design: each is a word in a message, not content. */
    public enum Way {
        AHEAD, BEHIND, LEFT, RIGHT, ABOVE, BELOW;

        /** The lang key of its words, such as "ahead of you". */
        public String key() {
            return "message.void_reclaimer.way." + name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * The bearing of {@code offset} (from the player's eyes to the thing) for a player facing {@code yaw} degrees, Minecraft's way: 0 faces
     * +z, 90 faces -x. Up and down are against the world, not the player's pitch. A tie goes up or down first, then ahead or behind.
     */
    public static Bearing of(Vec3 offset, float yaw) {
        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double ahead = -sin * offset.x + cos * offset.z;
        double right = -cos * offset.x - sin * offset.z;
        double up = offset.y;
        Way way;
        if (Math.abs(up) >= Math.abs(ahead) && Math.abs(up) >= Math.abs(right)) {
            way = up >= 0 ? Way.ABOVE : Way.BELOW;
        } else if (Math.abs(ahead) >= Math.abs(right)) {
            way = ahead >= 0 ? Way.AHEAD : Way.BEHIND;
        } else {
            way = right >= 0 ? Way.RIGHT : Way.LEFT;
        }
        return new Bearing(way, Math.max(1, Mth.floor(offset.length() + 0.5)));
    }
}
