package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.api.weather.SpaceWeather;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** What a screen of the weather exhibit says of one kind of weather, in plain words from its file. Pure. */
final class WeatherLines {
    private WeatherLines() {}

    /** The lines for the kind {@code id}, called {@code name}: what it is, how to start it, where and when it comes, and what it does. */
    static List<String> describe(ResourceLocation id, String name, SpaceWeather weather) {
        List<String> lines = new ArrayList<>();
        lines.add(name);
        lines.add(id.toString());
        lines.add(where(weather.dimensions()));
        if (weather.always()) {
            lines.add("Always there: it never stops");
        } else {
            String lasts = "asts " + weather.minSeconds() + "-" + weather.maxSeconds() + " s, after a " + weather.warningSeconds() + " s warning";
            lines.add(weather.weight() <= 0 ? "Only by command. L" + lasts : "L" + lasts);
        }
        lines.add(shelter(weather.exposure()));
        if (!weather.effects().isEmpty()) {
            lines.add("It " + String.join(", ", weather.effects().stream().map(WeatherLines::effect).toList()));
        }
        List<String> link = new ArrayList<>();
        if (weather.scrambles()) {
            link.add("scrambles sensors and the HUD");
        }
        if (weather.signalLoss() > 0f) {
            link.add("takes " + Math.round(weather.signalLoss() * 100f) + "% of a link's signal");
        }
        if (!link.isEmpty()) {
            String joined = String.join("; ", link);
            lines.add(Character.toUpperCase(joined.charAt(0)) + joined.substring(1));
        }
        return lines;
    }

    private static String where(List<ResourceKey<Level>> dimensions) {
        List<String> places = dimensions.stream().map(key -> switch (key.location().getPath()) {
            case "deep_space" -> "deep space";
            case "ruined_earth" -> "on Earth";
            default -> key.location().getPath().replace('_', ' ');
        }).toList();
        return places.isEmpty() ? "Nowhere" : ("In " + String.join(" and ", places)).replace("In on ", "On ");
    }

    private static String shelter(ResourceLocation exposure) {
        return switch (exposure.getPath()) {
            case "everywhere" -> "Nothing shelters you from it";
            case "open_sky" -> "Shelter: anything over your head";
            case "sun_line" -> "Shelter: rock or hull between you and the sun";
            case "toxic_air" -> "Shelter: a roof or hull; healed sectors clear it";
            default -> "Shelter: " + exposure.getPath().replace('_', ' ');
        };
    }

    private static String effect(SpaceWeather.Effect effect) {
        return switch (effect.type().getPath()) {
            case "wear" -> "wears your parts";
            case "damage" -> "hurts your body";
            case "energy" -> "drains energy";
            case "rocks" -> "throws rocks at you";
            default -> effect.type().getPath().replace('_', ' ') + " " + effect.strength();
        };
    }

    /** A kind's name when its file has none, or none this server can read: {@code ion_storm} is Ion storm. */
    static String nameOf(ResourceLocation id) {
        String plain = id.getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
        return plain.isEmpty() ? id.toString() : Character.toUpperCase(plain.charAt(0)) + plain.substring(1);
    }
}
