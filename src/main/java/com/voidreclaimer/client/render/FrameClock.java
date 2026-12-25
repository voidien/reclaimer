package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Counts the frames drawn, for what must know whether a chunk mesh built some frames ago is on screen yet (the Sliding Hatch's hand-off
 * to the mesh, {@link com.voidreclaimer.hull.HatchMesh}). Read from any thread: a mesh build reads it on its worker.
 * Each frame starts with the blocks' shaders at all of the sky light ({@link ShipSkyLight}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class FrameClock {
    private static volatile int frame;

    private FrameClock() {}

    /** The frame being drawn, counted from the game's start; it wraps after two billion, which the hand-off's differences allow. */
    public static int frame() {
        return frame;
    }

    @SubscribeEvent
    static void onFrameStart(RenderFrameEvent.Pre event) {
        long started = FrameCost.start();
        frame++;
        ShipSkyLight.whole();
        FrameCost.end(FrameCost.FRAME_CLOCK_FRAME_START, started);
    }
}
