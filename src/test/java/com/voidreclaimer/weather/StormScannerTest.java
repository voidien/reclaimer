package com.voidreclaimer.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class StormScannerTest {
    private static WeatherState calm(int nextIn) {
        return new WeatherState(Optional.empty(), 0, 0, 0f, nextIn);
    }

    @Test
    void itSeesWeatherFiveMinutesOut() {
        assertTrue(StormScanner.forming(calm(StormScanner.LEAD_SECONDS)).isPresent());
        assertTrue(StormScanner.forming(calm(1)).isPresent());
        assertFalse(StormScanner.forming(calm(StormScanner.LEAD_SECONDS + 1)).isPresent());
    }

    @Test
    void nothingPlannedIsNothingToSee() {
        assertFalse(StormScanner.forming(calm(-1)).isPresent());
        assertFalse(StormScanner.forming(calm(0)).isPresent());
    }

    @Test
    void aStormAlreadyHereHasItsOwnLine() {
        WeatherState here = new WeatherState(Optional.of(ResourceLocation.fromNamespaceAndPath("test", "storm")), 0, 30, 0.7f, 100);
        assertFalse(StormScanner.forming(here).isPresent());
    }

    @Test
    void theStrengthReadsAsAPercentage() {
        WeatherState here = new WeatherState(Optional.of(ResourceLocation.fromNamespaceAndPath("test", "storm")), 0, 30, 0.73f, -1);
        var line = StormScanner.withStrength(net.minecraft.network.chat.Component.literal("storm"), here);
        var contents = (net.minecraft.network.chat.contents.TranslatableContents) line.getContents();
        assertEquals(73, contents.getArgs()[1]);
    }
}
