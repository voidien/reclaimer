package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/** The numbers a refused dock shows ({@link DockNumbers}): one decimal, two where one would hide that the measure is over the most. */
class DockNumbersTest {
    @Test
    void oneDecimalEach() {
        assertArrayEquals(new String[] {"3.5", "2.0"}, DockNumbers.shown(3.5, 2.0));
        assertArrayEquals(new String[] {"10.0", "1.0"}, DockNumbers.shown(10.0, 1.0));
        assertArrayEquals(new String[] {"2.5", "2.0"}, DockNumbers.shown(2.5, 2.0));
    }

    @Test
    void twoDecimalsWhereOneWouldShowItNoHigher() {
        assertArrayEquals(new String[] {"1.04", "1.00"}, DockNumbers.shown(1.04, 1.0));
        assertArrayEquals(new String[] {"1.01", "1.00"}, DockNumbers.shown(1.01, 1.0));
        assertArrayEquals(new String[] {"1.1", "1.0"}, DockNumbers.shown(1.06, 1.0), "1.06 rounds to 1.1, over 1.0 already");
    }
}
