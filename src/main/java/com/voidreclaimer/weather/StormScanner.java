package com.voidreclaimer.weather;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModTags;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** What a Storm Scanner adds to the weather on the HUD: an earlier warning, how strong a storm is, and, in the layer, where its rocks come from. */
public final class StormScanner {
    /** How long before the next storm is picked the Scanner sees it coming, in seconds. */
    public static final int LEAD_SECONDS = 300;

    private StormScanner() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/storm_scanner} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.STORM_SCANNER_MODULES));
    }

    /** A calm level's line for a body with a Scanner, if weather is close enough to see. */
    public static Optional<Component> forming(WeatherState state) {
        return state.weather().isEmpty() && state.nextIn() > 0 && state.nextIn() <= LEAD_SECONDS
                ? Optional.of(Component.translatable("hud.void_reclaimer.weather.forming", state.nextIn())) : Optional.empty();
    }

    /** {@code line} with the strength of {@code state} added. */
    public static Component withStrength(Component line, WeatherState state) {
        return Component.translatable("hud.void_reclaimer.weather.strength", line, Math.round(state.strength() * 100f));
    }
}
