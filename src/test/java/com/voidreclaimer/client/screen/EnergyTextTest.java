package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class EnergyTextTest {
    private static final String MASS_ENERGY = "goggles.void_reclaimer.energy";

    @Test
    void anArtificialMassAtTheDefaultBufferShowsItsEnergyWhole() {
        Component line = EnergyText.fitted(EnergyTextTest::shown, MASS_ENERGY, 15_000, 20_000, ArtificialMassScreen.TEXT_ROOM);
        assertArrayEquals(new Object[] {"15,000", "20,000"}, args(line));
    }

    @Test
    void aNineDigitBufferIsShownInMillionsAndFitsTheMassFrame() {
        Component whole = Component.translatable(MASS_ENERGY, EnergyText.grouped(98_765_432), EnergyText.grouped(100_000_000));
        assertTrue(shown(whole) > ArtificialMassScreen.TEXT_ROOM, "the case this is for: nine digits whole run past the frame");
        Component line = EnergyText.fitted(EnergyTextTest::shown, MASS_ENERGY, 98_765_432, 100_000_000, ArtificialMassScreen.TEXT_ROOM);
        assertArrayEquals(new Object[] {"98.8M", "100M"}, args(line));
        assertTrue(shown(line) <= ArtificialMassScreen.TEXT_ROOM, text(line) + " is " + shown(line) + " px, the frame has " + ArtificialMassScreen.TEXT_ROOM);
    }

    @Test
    void millionsWithRoomForThemStayWhole() {
        // 164 px whole: on a line with 200 the digits stay, and only a line too narrow for them gets millions.
        Component line = EnergyText.fitted(EnergyTextTest::shown, MASS_ENERGY, 1_500_000, 2_000_000, 200);
        assertArrayEquals(new Object[] {"1,500,000", "2,000,000"}, args(line));
        assertArrayEquals(new Object[] {"1,500,000", "2,000,000"}, args(EnergyText.fitted(EnergyTextTest::shown, MASS_ENERGY, 1_500_000, 2_000_000, 164)),
                "a line exactly as wide as its room fits");
        assertArrayEquals(new Object[] {"1.5M", "2.0M"}, args(EnergyText.fitted(EnergyTextTest::shown, MASS_ENERGY, 1_500_000, 2_000_000, 163)));
    }

    @Test
    void anAmountUnderAMillionStaysWholeWithItsSeparators() {
        assertEquals("0", EnergyText.compact(0));
        assertEquals("100,000", EnergyText.compact(100_000));
        assertEquals("999,999", EnergyText.compact(999_999));
    }

    @Test
    void millionsGetOneDecimalUnderAHundredAndNoneOver() {
        assertEquals("1.0M", EnergyText.compact(1_000_000));
        assertEquals("98.8M", EnergyText.compact(98_765_432));
        assertEquals("99.9M", EnergyText.compact(99_940_000));
        assertEquals("100M", EnergyText.compact(100_000_000));
        assertEquals("2,147M", EnergyText.compact(Integer.MAX_VALUE));
    }

    @Test
    void anAmountJustUnderAHundredMillionRoundsUpToAHundredAndNotToOneHundredPointZero() {
        assertEquals("100M", EnergyText.compact(99_999_999));
        assertEquals("100M", EnergyText.compact(99_960_000));
    }

    @Test
    void theGroupedFormIsTheSameInEveryLocale() {
        assertEquals("98,765,432", EnergyText.grouped(98_765_432));
    }

    private static Object[] args(Component line) {
        return ((TranslatableContents) line.getContents()).getArgs();
    }

    private static String text(Component line) {
        TranslatableContents contents = (TranslatableContents) line.getContents();
        return String.format(LANG.get(contents.getKey()).getAsString(), contents.getArgs());
    }

    /** How wide the line draws, by the English lang file and the font's glyph widths. */
    private static int shown(Component line) {
        return HudShortFormsTest.width(text(line));
    }

    private static final JsonObject LANG = lang();

    private static JsonObject lang() {
        try (Reader in = new InputStreamReader(EnergyTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException failed) {
            throw new IllegalStateException(failed);
        }
    }
}
