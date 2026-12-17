package com.voidreclaimer.ship.balance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The advanced tooltip's mass number ({@link BlockMass#format}): its places by size, trailing zeros dropped, and no line for nonsense. */
class BlockMassTest {
    @Test
    void placesShrinkAsTheMassGrows() {
        assertEquals(Optional.of("2.25"), BlockMass.format(2.25));
        assertEquals(Optional.of("1.23"), BlockMass.format(1.234));
        assertEquals(Optional.of("12.5"), BlockMass.format(12.46));
        assertEquals(Optional.of("99.9"), BlockMass.format(99.94));
        assertEquals(Optional.of("123"), BlockMass.format(123.4));
        assertEquals(Optional.of("1000"), BlockMass.format(1000.0));
    }

    @Test
    void trailingZerosAndRoundingAreTidy() {
        assertEquals(Optional.of("1"), BlockMass.format(1.0));
        assertEquals(Optional.of("0.5"), BlockMass.format(0.5));
        assertEquals(Optional.of("0.01"), BlockMass.format(0.005));
        assertEquals(Optional.of("0"), BlockMass.format(0.004));
        assertEquals(Optional.of("0"), BlockMass.format(0.0));
        assertEquals(Optional.of("20"), BlockMass.format(19.96));
    }

    @Test
    void noLineForAMassThatIsNotOne() {
        assertEquals(Optional.empty(), BlockMass.format(Double.NaN));
        assertEquals(Optional.empty(), BlockMass.format(Double.POSITIVE_INFINITY));
        assertEquals(Optional.empty(), BlockMass.format(-1.0));
    }
}
