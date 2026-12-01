package com.voidreclaimer.client.hold;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A freed body that presses thrust against rock for three seconds and does not move is told what frees it (the owner's answer of
 * 2026-11-25, Running page row n1125a-pocket-boxed-in: "Build it: the hint"): "Boxed in: mine the rock overhead" on the action bar. In the
 * replay of 2026-11-25 a Mech let go in a pocket it had dug stood in a shaft it could not leave, with thrusters on and no block holding it;
 * one roof block mined out and Space carried it away. Only the words: nothing about how the body moves changes.
 *
 * <p>It runs on {@link HeldStuck}'s watch ({@link HeldStuck#step}, {@link HeldStuck#says}): the same three seconds, the same repeat.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BoxedIn {
    public static final String KEY = "message.void_reclaimer.boxed_in";
    /** Blocks round the body's box within which a block counts as rock it is pressed against. */
    static final double NEAR = 0.25;

    @Nullable
    private static HeldStuck.Watch watch;

    private BoxedIn() {}

    /** Whether the body is being watched this tick: flying on its thrusters (so not held, not switched off), a thrust key down, rock against its box. Pure. */
    static boolean watching(boolean flying, boolean thrustPressed, boolean rockNear) {
        return flying && thrustPressed && rockNear;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.BOXED_IN_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        LocalPlayer player = mc.player;
        boolean watching = player != null && !player.isPassenger() && !player.isSpectator()
                && watching(ThrusterFlight.isActive(player), thrustPressed(player), rockNear(mc, player));
        watch = HeldStuck.step(watch, watching, watching ? player.position() : null);
        if (watching && HeldStuck.says(watch)) {
            mc.gui.setOverlayMessage(Component.translatable(KEY).withStyle(ChatFormatting.GRAY), false);
        }
    }

    /**
     * Any of the thrust keys: the four directions, up and down. Read from the flight input the controller kept, not from the vanilla input:
     * a body that flies has the vanilla one cleared each tick ({@code ClientFlightController#onMovementInput}), so it always reads as unpressed.
     */
    private static boolean thrustPressed(LocalPlayer player) {
        return player.getData(ModAttachments.FLIGHT_INPUT).isThrusting();
    }

    private static boolean rockNear(Minecraft mc, LocalPlayer player) {
        AABB box = player.getBoundingBox().inflate(NEAR);
        return mc.level.getBlockCollisions(player, box).iterator().hasNext();
    }
}
