package com.voidreclaimer.client.camera;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/**
 * Takes a size class's walking pace ({@link Bodies#PACE}) back out of the view's widening. Vanilla widens the view by the walking speed
 * over a player's, as for a speed effect, so a Colossus walking half again as fast as a player would see a quarter wider all the time: its
 * pace is its size, not a boost. Sprinting and every other change to the speed still widen the view as they do for a player.
 *
 * <p>The event's value starts already eased by the FOV Effects setting ({@code 1 + scale * (raw - 1)}), so the pace's share is worked out
 * on the raw value and taken off at the setting's weight: at 0% the view was never widened and nothing comes off. First of the listeners
 * ({@link EventPriority#HIGHEST}), and by subtraction, so a later mod that sets the view outright still has the last word.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PaceFov {
    /** What the last look at the view's widening found, for the debug facts ({@link #readoutLine}): before, after, the pace and the setting. */
    private static float lastBefore = 1f;
    private static float lastAfter = 1f;
    private static float lastPace = 1f;
    private static double lastScale = 1.0;

    private PaceFov() {}

    /** The view's widening with and without the pace, as the last frame's tick had it (idea n1120z-debug-walk). */
    public static String readoutLine() {
        return com.voidreclaimer.debug.WalkReadout.viewLine(lastBefore, lastAfter, lastPace, lastScale);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onFov(ComputeFovModifierEvent event) {
        long started = FrameCost.start();
        fov(event);
        FrameCost.end(FrameCost.PACE_FOV, started);
    }

    private static void fov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier pace = speed == null ? null : speed.getModifier(Bodies.PACE);
        if (pace == null || pace.amount() == 0.0) {
            lastPace = 1f;
            return;
        }
        double scale = Minecraft.getInstance().options.fovEffectScale().get();
        float before = event.getNewFovModifier();
        float after = withoutPace(before, event.getFovModifier(), scale, (float) speed.getValue(), player.getAbilities().getWalkingSpeed(),
                (float) (1.0 + pace.amount()));
        event.setNewFovModifier(after);
        lastBefore = before;
        lastAfter = after;
        lastPace = (float) (1.0 + pace.amount());
        lastScale = scale;
    }

    /**
     * The view's modifier {@code current} with the pace's share taken off: the share is what {@link #rawWithoutPace} takes from the raw
     * modifier {@code raw}, weighted by the FOV Effects setting {@code scale} (0 to 1), as the event weighted the raw value. Pure, for the
     * unit test.
     */
    static float withoutPace(float current, float raw, double scale, float speed, float walk, float pace) {
        return (float) (current + scale * (rawWithoutPace(raw, speed, walk, pace) - raw));
    }

    /**
     * Vanilla's raw modifier {@code fov} with a pace of {@code pace} times taken out: vanilla multiplies it by {@code (speed / walk + 1) / 2},
     * and the speed without the pace is {@code speed / pace}. Unchanged when vanilla used no speed (a walking speed of 0) or the numbers are
     * not finite.
     */
    static float rawWithoutPace(float fov, float speed, float walk, float pace) {
        if (walk == 0.0F || pace <= 0.0F) {
            return fov;
        }
        float with = (speed / walk + 1.0F) / 2.0F;
        float without = (speed / pace / walk + 1.0F) / 2.0F;
        float result = fov * without / with;
        return with == 0.0F || !Float.isFinite(result) ? fov : result;
    }
}
