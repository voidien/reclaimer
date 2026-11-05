package com.voidreclaimer.debug.showcase.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.weather.SpaceWeather;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloText;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A weather screen says, in plain words that fit a Holo Projector, what a kind's file says. */
class WeatherLinesTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("void_reclaimer", path);
    }

    @Test
    void aFlareSaysWhereWhenWhatSheltersAndWhatItDoes() {
        SpaceWeather flare = new SpaceWeather(List.of(ResourceKey.create(Registries.DIMENSION, id("deep_space"))), false, 3, Optional.of(id("expansion")), 45, 20,
                45, id("sun_line"), List.of(new SpaceWeather.Effect(id("damage"), 0.05f), new SpaceWeather.Effect(id("energy"), 0.02f)), 0f, false, 0xFFAA00,
                Optional.empty());
        assertEquals(List.of("Solar flare", "void_reclaimer:solar_flare", "In deep space", "Lasts 20-45 s, after a 45 s warning",
                "Shelter: rock or hull between you and the sun", "It hurts your body, drains energy"),
                WeatherLines.describe(id("solar_flare"), WeatherLines.nameOf(id("solar_flare")), flare));
    }

    @Test
    void anIonStormSaysItTakesTheSignalAndAlwaysFits() {
        SpaceWeather ion = new SpaceWeather(List.of(ResourceKey.create(Registries.DIMENSION, id("deep_space")), ResourceKey.create(Registries.DIMENSION, id("ruined_earth"))),
                false, 0, Optional.empty(), 30, 120, 300, id("everywhere"), List.of(), 0.6f, true, 0, Optional.empty());
        List<String> lines = WeatherLines.describe(id("ion_storm"), "Ion storm", ion);
        assertEquals("In deep space and on Earth", lines.get(2));
        assertEquals("Only by command. Lasts 120-300 s, after a 30 s warning", lines.get(3));
        assertEquals("Scrambles sensors and the HUD; takes 60% of a link's signal", lines.get(lines.size() - 1));
        assertTrue(lines.stream().mapToInt(line -> HoloText.wrap(line).size()).sum() <= HoloDisplay.MAX_LINES, lines.toString());
    }

    @Test
    void airThatNeverStopsSaysSo() {
        SpaceWeather air = new SpaceWeather(List.of(ResourceKey.create(Registries.DIMENSION, id("ruined_earth"))), true, 1, Optional.empty(), 30, 0, 0,
                id("toxic_air"), List.of(new SpaceWeather.Effect(id("wear"), 0.0002f)), 0f, false, 0, Optional.empty());
        assertEquals(List.of("Toxic air", "void_reclaimer:toxic_air", "On Earth", "Always there: it never stops", "Shelter: a roof or hull; healed sectors clear it",
                "It wears your parts"), WeatherLines.describe(id("toxic_air"), WeatherLines.nameOf(id("toxic_air")), air));
    }
}
