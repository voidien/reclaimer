package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Where to point to meet the target contact and how long that takes (docs/design/ui.md, "HUD Link Mk II: navigation"), and when to burn to
 * match its speed. All of it pure, for {@code LeadTest}: offsets run from the eyes to the target's middle in blocks, speeds are in blocks a
 * second.
 *
 * @param way     from the eyes to where the target will be when you meet it
 * @param seconds how long until you reach its hull
 */
record Lead(Vec3 way, double seconds) {
    /** No lead for a meeting farther off than this: a target hardly slower than you is met minutes away, and the point swings about. */
    static final double MOST_SECONDS = 300.0;
    /** Slower than this against each other, in blocks a second, the two speeds match. */
    static final double MATCHED = 0.5;
    /** The burn is counted down from this many seconds before it, and amber from {@link #SOON}. */
    static final double COUNTED = 60.0;
    static final double SOON = 5.0;

    /**
     * The lead on a target at {@code offset} going {@code target}, for someone who keeps the speed {@code own} and may turn it any way at
     * once, both against the same thing: the target is met when it is within {@code room} blocks. Null when it can't be met: you stand
     * still, or it gets away; also when you are there already, or the meeting is over {@link #MOST_SECONDS} off.
     */
    @Nullable
    static Lead of(Vec3 offset, Vec3 target, double own, double room) {
        double c = offset.lengthSqr() - room * room;
        if (own < Contact.STILL || c <= 0.0) {
            return null;
        }
        // |offset + target t| = own t + room, as a t^2 + 2 b t + c = 0; the way there is the sooner root over 0.
        double a = target.lengthSqr() - own * own;
        double b = offset.dot(target) - own * room;
        double seconds;
        if (Math.abs(a) < 1e-9) {
            seconds = b < 0.0 ? -c / (2 * b) : Double.POSITIVE_INFINITY;
        } else {
            double under = b * b - a * c;
            // A faster target is met only when it comes this way.
            seconds = under < 0.0 || a > 0.0 && b >= 0.0 ? Double.POSITIVE_INFINITY : (-b - Math.sqrt(under)) / a;
        }
        return seconds > MOST_SECONDS ? null : new Lead(offset.add(target.scale(seconds)), seconds);
    }

    /**
     * Seconds until the burn that matches speed must start: the target's hull {@code gap} blocks off, closing at {@code closing}, the whole
     * speed against each other {@code relative}, and {@code push} blocks a second squared to burn with. 0 when it is now or late; infinite
     * when the target gets no nearer or nothing is known to push with.
     */
    static double burnIn(double gap, double closing, double relative, double push) {
        if (closing < Contact.STILL || push <= 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        // The burn takes relative / push seconds, and the closing speed falls evenly to nothing over it.
        double needs = closing * relative / (2 * push);
        return Math.max(0.0, (gap - needs) / closing);
    }

    /** The cue in words: "speed matched", "match speed now" or "match speed in 8 s"; null when there is nothing to say yet. */
    @Nullable
    static Component cue(double relative, double burnIn) {
        if (relative < MATCHED) {
            return Component.translatable("hud.void_reclaimer.target.matched");
        }
        if (burnIn <= 0.0) {
            return Component.translatable("hud.void_reclaimer.target.match_now");
        }
        return burnIn > COUNTED ? null : Component.translatable("hud.void_reclaimer.target.match_in", String.format(Locale.ROOT, "%.0f", Math.ceil(burnIn)));
    }

    /** The target's colour: its contact's own by the seconds to impact, or a stronger one when the burn is due. */
    static int colour(double impact, double relative, double burnIn) {
        int colour = Contact.colour(impact);
        if (relative < MATCHED || burnIn > SOON || colour == Kit.CRITICAL) {
            return colour;
        }
        return burnIn <= 0.0 ? Kit.CRITICAL : Kit.CAUTION;
    }
}
