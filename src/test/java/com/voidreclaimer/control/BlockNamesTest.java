package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The one cleaning every rename takes ({@code BlockNames.clean}): vanilla's filter, stripped, at most 32 characters. */
class BlockNamesTest {
    @Test
    void aLongNameIsCutAt32() {
        String name = "A".repeat(40);
        assertEquals("A".repeat(32), BlockNames.clean(name));
        assertEquals(32, BlockNames.clean("B".repeat(32)).length(), "a name of exactly 32 is kept whole");
    }

    @Test
    void aNameIsStrippedBeforeAndAfterTheCut() {
        assertEquals("Ore Hold", BlockNames.clean("   Ore Hold  "));
        assertEquals("A".repeat(31), BlockNames.clean("A".repeat(31) + " tail"), "a cut that ends on a space leaves no space");
    }

    @Test
    void controlCharactersAreFilteredOut() {
        assertEquals("OreHold", BlockNames.clean("Ore\u0007Hold\n"));
    }

    @Test
    void anEmptyOrBlankNameCleansToEmptyWhichClearsTheName() {
        assertEquals("", BlockNames.clean(""));
        assertEquals("", BlockNames.clean("   \t "));
    }
}
