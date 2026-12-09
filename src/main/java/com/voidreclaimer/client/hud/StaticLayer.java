package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

/**
 * Static across the view as a link nears the edge of its signal, in an ion storm, or near a black hole ({@link BlackHoleInterference}):
 * more dashes the stronger it is, changing every tick, or still with less
 * flashing ({@link Flashing}). A lost signal also counts down, and before that a weak one says so, steadily, with its strength and a soft tone once ({@link WeakSignalTone})
 * (i023, 2026-11-12: time to put a stack down before the forced swap).
 */
public final class StaticLayer {
    private static final int MOST_DASHES = 400;
    /** A storm at full strength gives this much static, enough to read through. */
    private static final float STORM_STATIC = 0.4f;
    /** A black hole's interference at its edge gives this much (blackhole-interference): a little more than a storm's, still read through. */
    private static final double BLACK_HOLE_STATIC = 0.5;
    private static final int LONGEST_DASH = 24;
    private static final int SEED_STEP = 31;
    private static final int HALF_SECOND = 10;
    private static final int WARNING = Kit.CRITICAL;
    private static final int WEAK = Kit.CAUTION;
    /** The weak-signal tone: the prospector's ping, lower and quieter, until it has a sound of its own. */
    private static final float TONE_PITCH = 0.6f;
    private static final float TONE_VOLUME = 0.3f;
    private static final WeakSignalTone TONE = new WeakSignalTone();

    static {
        com.voidreclaimer.client.ClientResets.register("weak signal tone", () -> TONE.sounded() ? 1 : 0, TONE::reset);
    }

    private StaticLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        // Only with a link: the main body's dust storage is what says the mind is away (SignalBarsLayer).
        double signal = minecraft.player.getData(ModAttachments.LINK_SIGNAL);
        boolean linked = minecraft.player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f;
        double below = ClientConfig.SIGNAL_WARN_BELOW.get();
        boolean weak = linked && minecraft.player.getData(ModAttachments.LINK_LOSING) <= 0 && SignalMath.weak(signal, below);
        // Before the early return, so a clean signal arms the tone again; and with the HUD hidden, when it is all there is.
        if (TONE.note(linked, weak, signal, below)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PROSPECTOR_PING.get(), TONE_PITCH, TONE_VOLUME));
        }
        double level = Math.max(Math.max(SignalMath.staticLevel(signal),
                minecraft.level == null ? 0f : WeatherScramble.of(minecraft.level) * STORM_STATIC),
                BlackHoleInterference.now() * BLACK_HOLE_STATIC);
        if (level <= 0) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int left = minecraft.player.getData(ModAttachments.LINK_LOSING);
        boolean steady = Flashing.reduced();
        RandomSource random = RandomSource.create(Flashing.staticSeed(steady, minecraft.player.tickCount, SEED_STEP));
        int alpha = (int) (0x20 + 0x60 * level);
        for (int i = 0; i < (int) (MOST_DASHES * level); i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            int grey = 0x80 + random.nextInt(0x80);
            graphics.fill(x, y, x + 1 + random.nextInt(LONGEST_DASH), y + 1, alpha << 24 | grey << 16 | grey << 8 | grey);
        }
        // Flashes, on and off each half second, so it reads over the static; steady with less flashing.
        if (left > 0 && Flashing.shown(steady, minecraft.player.tickCount, HALF_SECOND)) {
            Component text = Component.translatable("hud.void_reclaimer.link.losing", left);
            graphics.drawCenteredString(minecraft.font, text, width / 2, height / 3, WARNING);
        }
        if (weak && !minecraft.options.hideGui) {
            Component text = Component.translatable("hud.void_reclaimer.link.weak", Math.max(1, (int) Math.round(signal * 100)));
            graphics.drawCenteredString(minecraft.font, text, width / 2, height / 3, WEAK);
        }
    }
}
