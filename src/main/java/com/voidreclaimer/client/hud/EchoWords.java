package com.voidreclaimer.client.hud;

import com.voidreclaimer.dust.SensorPulse;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * The words by a pulse's echo: its strength, and the dust of its cloud where the echo names one, "~ strong echo, Ice" (the owner's
 * answer of 2026-11-24, Running page row n1124b-echo-small-choices: the mark's colour alone asked the player to know each dust's colour).
 * An echo that names no kind keeps the strength alone.
 */
public final class EchoWords {
    public static final String NAMED = "hud.void_reclaimer.sensor.echo.named";

    private EchoWords() {}

    /** The key of a strength's own words, "~ strong echo". */
    public static String key(SensorPulse.Strength strength) {
        return "hud.void_reclaimer.sensor.echo." + strength.name().toLowerCase(Locale.ROOT);
    }

    /** The echo's label: the strength's words, then {@code kind}, the dust's name, where the echo names one. */
    public static Component label(SensorPulse.Strength strength, @Nullable Component kind) {
        Component words = Component.translatable(key(strength));
        return kind == null ? words : Component.translatable(NAMED, words, kind);
    }
}
