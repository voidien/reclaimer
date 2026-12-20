package com.voidreclaimer.discovery.comet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

/**
 * A comet's tail (exploration plan item 7): a cone of Comet Dust behind its head, pointing away from the sun, as a real comet's does
 * whichever way it flies. Like a cloud it is invisible (core design 3): a body in it feels its drag and gathers its dust, densest at the head
 * and along its axis, thinning to nothing at its end and its rim. Config-free and pure, so the client's drag and the server's gathering read
 * the same tail ({@code CometTailTest}).
 *
 * @param length     how far the tail reaches from the head, in blocks
 * @param headRadius its radius at the head
 * @param endRadius  its radius at its far end, never under {@code headRadius}
 */
public record CometTail(double length, double headRadius, double endRadius) {
    /** The built-in tail: 160 blocks, widening from 6 at the head to 30. */
    public static final CometTail DEFAULT = new CometTail(160.0, 6.0, 30.0);

    /** A comet entry's {@code tail}: each field may be left out for the built-in tail's; an end narrower than the head is read as the head's. */
    public static final Codec<CometTail> CODEC = RecordCodecBuilder.<CometTail>create(instance -> instance.group(
            Codec.doubleRange(1.0, 4096.0).optionalFieldOf("length", DEFAULT.length).forGetter(CometTail::length),
            Codec.doubleRange(0.5, 512.0).optionalFieldOf("head_radius", DEFAULT.headRadius).forGetter(CometTail::headRadius),
            Codec.doubleRange(0.5, 512.0).optionalFieldOf("end_radius", DEFAULT.endRadius).forGetter(CometTail::endRadius)
    ).apply(instance, CometTail::new));

    public CometTail {
        if (!(length > 0.0) || !(headRadius > 0.0)) {
            throw new IllegalArgumentException("a tail needs a length and a radius at its head: " + length + ", " + headRadius);
        }
        endRadius = Math.max(endRadius, headRadius);
    }

    /**
     * The tail's density at {@code point}, 0 to 1, for a head at {@code head} and the sun the way {@code toSun} (a unit vector): 1 on the
     * axis at the head, falling with the square root of the way along and the square of the way out, 0 outside the cone and behind the head.
     */
    public double density(Vec3 head, Vec3 toSun, Vec3 point) {
        Vec3 offset = point.subtract(head);
        double along = -offset.dot(toSun);
        if (along < 0.0 || along > length) {
            return 0.0;
        }
        double t = along / length;
        double radius = headRadius + (endRadius - headRadius) * t;
        double out = offset.add(toSun.scale(along)).length();
        if (out >= radius) {
            return 0.0;
        }
        double rim = out / radius;
        return Math.sqrt(1.0 - t) * (1.0 - rim * rim);
    }

    /** The farthest any point of the tail is from its head: the corner of its far end. */
    public double reach() {
        return Math.sqrt(length * length + endRadius * endRadius);
    }
}
