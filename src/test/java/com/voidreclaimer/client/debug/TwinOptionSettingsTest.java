package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TwinOptionSettingsTest {
    private static TwinOptionSettings.Settings after(String... lines) {
        TwinOptionSettings.Settings now = TwinOptionSettings.DEFAULT;
        for (String line : lines) {
            now = TwinOptionSettings.parse(now, line).settings();
        }
        return now;
    }

    @Test
    void nothingSetIsTheGameAsItIs() {
        assertEquals(new TwinOptionSettings.Settings(false, TwinOptionSettings.NO_TRADE, null, false), TwinOptionSettings.DEFAULT);
        TwinOptionSettings.Result read = TwinOptionSettings.parse(TwinOptionSettings.DEFAULT, "  ");
        assertTrue(read.ok());
        assertEquals(TwinOptionSettings.DEFAULT, read.settings());
        assertTrue(read.message().contains("no twin option set"));
    }

    @Test
    void eachWordSetsItsOptionAndLeavesTheOthers() {
        assertTrue(after("inventory filled").filled());
        assertFalse(after("inventory filled", "inventory real").filled());
        assertEquals(3, after("trade 3").trade());
        assertEquals(TwinOptionSettings.NO_TRADE, after("trade 3", "trade none").trade());
        assertEquals("Sunblade", after("anvilname Sunblade").anvilName());
        assertNull(after("anvilname Sunblade", "anvilname none").anvilName());
        assertTrue(after("map art").mapArt());
        assertFalse(after("map art", "map bare").mapArt());
        TwinOptionSettings.Settings all = after("inventory filled", "trade 8", "anvilname Two Words", "map art");
        assertEquals(new TwinOptionSettings.Settings(true, 8, "Two Words", true), all);
        assertEquals(TwinOptionSettings.DEFAULT, TwinOptionSettings.parse(all, "reset").settings());
    }

    @Test
    void wordsAreReadAnyCaseAndANameKeepsItsCase() {
        assertTrue(after("INVENTORY Filled").filled());
        assertEquals("Sun Blade", after("AnvilName Sun Blade").anvilName());
        assertNull(after("anvilname NONE").anvilName());
    }

    @Test
    void wordsThatMakeNoSenseChangeNothingAndSayWhatIsMeant() {
        TwinOptionSettings.Settings now = after("trade 2");
        for (String bad : new String[] {"inventory", "inventory full", "recipebook open", "trade 9", "trade -1", "trade x", "anvilname", "map", "map big", "horse ridden",
                "reset now"}) {
            TwinOptionSettings.Result result = TwinOptionSettings.parse(now, bad);
            assertFalse(result.ok(), bad);
            assertEquals(now, result.settings(), bad);
            assertTrue(result.message().contains(TwinOptionSettings.USAGE), bad);
        }
    }

    @Test
    void aTradeIsOneOfTheMerchantsNineAndANameFitsTheAnvilsBox() {
        assertEquals(0, after("trade 0").trade());
        assertEquals(TwinOptionSettings.LAST_TRADE, after("trade 8").trade());
        assertEquals(TwinOptionSettings.NAME_LENGTH, after("anvilname " + "x".repeat(80)).anvilName().length());
    }

    @Test
    void describeNamesEachOptionSet() {
        String text = after("inventory filled", "trade 4", "map art").describe();
        assertTrue(text.contains("inventory filled") && text.contains("trade 4") && text.contains("map art"), text);
        assertFalse(text.contains("anvilname"), text);
    }

    @Test
    void theMerchantsListScrollsSoTheChosenTradeShows() {
        assertEquals(0, TwinOptionSettings.scrollFor(0, 9));
        assertEquals(0, TwinOptionSettings.scrollFor(6, 9), "the seventh row shows without a scroll");
        assertEquals(1, TwinOptionSettings.scrollFor(7, 9));
        assertEquals(2, TwinOptionSettings.scrollFor(8, 9));
        assertEquals(0, TwinOptionSettings.scrollFor(3, 5), "a short list never scrolls");
    }

    @Test
    void theMapsPictureIsAnIslandInWater() {
        byte[] colours = TwinOptionSettings.mapColours();
        assertEquals(TwinOptionSettings.MAP_SIZE * TwinOptionSettings.MAP_SIZE, colours.length);
        Set<Byte> distinct = new HashSet<>();
        for (byte colour : colours) {
            distinct.add(colour);
            assertTrue(colour != 0, "no transparent pixel: the picture covers the map");
        }
        assertEquals(5, distinct.size(), "water, sand, grass, stone and snow");
        assertEquals(colours[0], colours[colours.length - 1], "water in two corners");
        assertTrue(colours[62 + 66 * TwinOptionSettings.MAP_SIZE] != colours[0], "land at the island's middle");
    }
}
