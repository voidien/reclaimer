package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The dust meter in the body's cluster (the UI redo, ui-cluster-meter): its bars narrow to the room left of the hotbar. */
class DustMeterLayerTest {
    /** An amount of up to four digits, "9999", in the game's font. */
    private static final int AMOUNT = 24;

    @Test
    void theBarsKeepTheirWidthWhereThereIsRoom() {
        int room = HudSlots.leftOfHotbarRoom(960);
        assertEquals(DustMeterLayer.BAR_WIDTH, DustMeterLayer.barWidth(room, AMOUNT));
        assertTrue(DustMeterLayer.width(DustMeterLayer.BAR_WIDTH, AMOUNT) <= room, "the whole meter fits a 1080p screen at GUI 2");
    }

    @Test
    void theBarsNarrowToFitEverySmallerScreen() {
        for (int guiWidth = 320; guiWidth <= 960; guiWidth++) {
            int room = HudSlots.leftOfHotbarRoom(guiWidth);
            int bar = DustMeterLayer.barWidth(room, AMOUNT);
            assertTrue(bar >= DustMeterLayer.MIN_BAR && bar <= DustMeterLayer.BAR_WIDTH, "bar " + bar + " at " + guiWidth + " wide");
            assertTrue(DustMeterLayer.width(bar, AMOUNT) <= room, "the meter runs past the room left of the hotbar at " + guiWidth + " wide: "
                    + DustMeterLayer.width(bar, AMOUNT) + " in " + room);
            if (bar > DustMeterLayer.MIN_BAR && bar < DustMeterLayer.BAR_WIDTH) {
                assertEquals(room, DustMeterLayer.width(bar, AMOUNT), "a narrowed meter fills its room exactly at " + guiWidth + " wide");
            }
        }
        assertTrue(DustMeterLayer.barWidth(HudSlots.leftOfHotbarRoom(320), AMOUNT) < DustMeterLayer.BAR_WIDTH, "the smallest GUI narrows them");
    }

    @Test
    void theBarsNeverVanishWhereThereIsNoRoomAtAll() {
        assertEquals(DustMeterLayer.MIN_BAR, DustMeterLayer.barWidth(0, AMOUNT));
    }

    @Test
    void aRowIsTheIconsHeightAndTwoPixels() {
        assertEquals(DustIcons.SIZE + 2, DustMeterLayer.ROW);
        assertEquals(4 * DustMeterLayer.ROW, DustMeterLayer.height(4));
    }
}
