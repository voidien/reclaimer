package com.voidreclaimer.client.hud;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.client.screen.Contrast;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.weather.StormScanner;
import com.voidreclaimer.weather.WeatherState;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * A line while weather is coming or here, the last piece of the stack at the top centre ({@link TopCentreLayer}). Every level has its own,
 * so the sky over deep space says nothing about Earth.
 */
public final class WeatherLayer {
    private static final int OPAQUE = 0xFF000000;
    private static final int FORMING = 0xBFD8E8;

    private WeatherLayer() {}

    static void piece(Minecraft mc, int room, List<HudPiece> out) {
        WeatherState state = mc.level.getData(ModAttachments.WEATHER);
        // An ion storm blinds a Storm Scanner like any other sensor.
        boolean scanner = mc.player != null && StormScanner.has(mc.player) && WeatherScramble.of(mc.level) == 0f;
        if (state.weather().isEmpty()) {
            if (scanner) {
                StormScanner.forming(state).ifPresent(line -> out.add(HudPiece.centredIn(room, line, OPAQUE | FORMING)));
            }
            return;
        }
        var weather = mc.level.registryAccess().registryOrThrow(VoidReclaimerRegistries.SPACE_WEATHER).getOptional(state.weather().get());
        if (weather.isEmpty()) {
            return;
        }
        Component name = weather.get().name().orElse(Component.translatable("hud.void_reclaimer.weather.unnamed"));
        Component line = state.warning() ? Component.translatable("hud.void_reclaimer.weather.warning", name, state.warningLeft())
                : Component.translatable("hud.void_reclaimer.weather.active", name, state.activeLeft());
        out.add(HudPiece.centredIn(room, scanner ? StormScanner.withStrength(line, state) : line,
                Contrast.readable(OPAQUE | weather.get().color(), Kit.HUD_GROUND)));
    }
}
