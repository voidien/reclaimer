package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.weather.WeatherState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;

/**
 * When a flare's shock leaves the sun, for {@link DysonSky}'s ripple through the swarm (row n1206g-swarm-flare-ripple). The level's
 * weather is synced ({@link ModAttachments#WEATHER}); a flare is any weather whose cover is a line to the sun ({@code sun_line}, the
 * built-in solar flare's), so a pack's own sun weather ripples too. The ripple starts on the frame its warning ends and it begins, seen
 * from the level it starts in: arriving while one already blows starts none. Render thread only.
 */
final class FlareRipple {
    private static final ResourceLocation SUN_LINE = VoidReclaimer.id("sun_line");
    private static ClientLevel lastLevel;
    private static boolean wasFlare;
    private static float startedAt = Float.NaN;

    static {
        com.voidreclaimer.client.ClientResets.register("flare ripple", () -> lastLevel == null ? 0 : 1, FlareRipple::reset);
    }

    private FlareRipple() {}

    /** How many ticks since the ripple started at sky time {@code time}, or NaN when none has. */
    static float age(float time) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return Float.NaN;
        }
        boolean flare = isFlare(level, level.getData(ModAttachments.WEATHER));
        if (level != lastLevel) {
            lastLevel = level;
            startedAt = Float.NaN;
        } else if (flare && !wasFlare) {
            startedAt = time;
        }
        wasFlare = flare;
        return startedAt == startedAt ? time - startedAt : Float.NaN;
    }

    private static boolean isFlare(ClientLevel level, WeatherState state) {
        if (!state.active()) {
            return false;
        }
        return level.registryAccess().registryOrThrow(VoidReclaimerRegistries.SPACE_WEATHER).getOptional(state.weather().get())
                .map(weather -> weather.exposure().equals(SUN_LINE)).orElse(false);
    }

    private static void reset() {
        lastLevel = null;
        wasFlare = false;
        startedAt = Float.NaN;
    }
}
