package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The field of view the world was last drawn with, for the HUD's marks to stand where their targets are drawn. The FOV setting alone is
 * wrong whenever something widens or narrows the view: sprinting, a speed effect, creative flight, a spyglass or photo mode, so a mark at
 * the side of the screen sat off its target while the view changed. Read last, after every other mod's change ({@link EventPriority#LOWEST}),
 * and only for the world's view, not the hand's.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HudFov {
    private static double drawn = Double.NaN;

    private HudFov() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onFov(ViewportEvent.ComputeFov event) {
        long started = FrameCost.start();
        fov(event);
        FrameCost.end(FrameCost.HUD_FOV, started);
    }

    private static void fov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) {
            drawn = event.getFOV();
        }
    }

    /** The vertical field of view in degrees that the last frame was drawn with, or the setting before the first frame. */
    public static double current() {
        return chosen(drawn, Minecraft.getInstance().options.fov().get());
    }

    /** {@code drawn} once a frame has given one, else the setting. Pure, for the unit test. */
    static double chosen(double drawn, double setting) {
        return Double.isNaN(drawn) || drawn <= 0.0 ? setting : drawn;
    }
}
