package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.ClosingWarningPayload;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.ship.ClosingMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The collision warning on the client (crash damage PR 4): the last {@link ClosingWarningPayload}, kept while the server keeps sending it,
 * and the alarm under {@link ClosingMath#ALARM_SECONDS} for everyone aboard, HUD Link or not, with the HUD hidden too. A warning not
 * renewed within {@link #STALE_TICKS} ends by itself, should its end be lost with the vessel. A body flying by itself with a HUD Link Mk II
 * has a warning of its own, worked out here ({@link BodyClosing}), with the same alarm.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientClosing {
    private ClientClosing() {}

    /** Ticks a warning holds without a new word: three of the server's looks. */
    static final int STALE_TICKS = 15;

    private static ClosingWarningPayload last = ClosingWarningPayload.CLEAR;
    private static int age;
    private static int beeps;
    /** A made-up warning ({@code /vrphoto closing}) that holds until the server tells one or it is cleared. */
    private static boolean held;

    static {
        ClientResets.register("closing warning", () -> last.warns() ? 1 : 0, () -> {
            last = ClosingWarningPayload.CLEAR;
            age = 0;
            beeps = 0;
            held = false;
        });
    }

    public static void onWarning(ClosingWarningPayload payload) {
        last = payload;
        age = 0;
        held = false;
    }

    /** A made-up warning for a look at the HUD's row ({@code /vrphoto closing}): it holds until the server tells one; CLEAR ends it. */
    public static void hold(ClosingWarningPayload payload) {
        onWarning(payload);
        held = payload.warns();
    }

    /** The warning in force, or {@link ClosingWarningPayload#CLEAR}. */
    public static ClosingWarningPayload current() {
        return age <= STALE_TICKS ? last : ClosingWarningPayload.CLEAR;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = com.voidreclaimer.debug.FrameCost.start();
        clientTick();
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.CLOSING_ALARM_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        if (!held) {
            age++;
        }
        BodyClosing.tick(mc.player);
        ClosingWarningPayload now = current();
        // The vessel's word first: a body aboard one has none of its own.
        boolean alarms = now.warns() ? ClosingMath.alarms(now.seconds()) : BodyClosing.current() != null && BodyClosing.current().critical();
        if (!alarms) {
            beeps = 0;
            return;
        }
        if (ClosingMath.beeps(beeps)) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.CLOSING_ALARM.get(), 1.0f, 0.8f));
        }
        beeps++;
    }
}
