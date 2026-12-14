package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

/** The free HUD Link for a world from before it (docs/design/ui.md, "HUD Link", "Old worlds and a switch"): the rule at a login and its save. */
class HudLinkGiftTest {
    @Test
    void aPlayerPastFirstDustWithNoLinkIsOwedOne() {
        assertEquals(HudLinkGift.OWED, HudLinkGift.NOT_LOOKED.atLogin(true, false, true, false));
    }

    @Test
    void aPlayerWhoOwnsOneOrIsBeforeFirstDustIsOwedNoneAndLookedAt() {
        assertEquals(HudLinkGift.DONE, HudLinkGift.NOT_LOOKED.atLogin(true, false, true, true));
        assertEquals(HudLinkGift.DONE, HudLinkGift.NOT_LOOKED.atLogin(true, false, false, false));
    }

    @Test
    void aPlayerLookedAtIsNeverOwedAgain() {
        assertEquals(HudLinkGift.DONE, HudLinkGift.DONE.atLogin(true, false, true, false));
        assertEquals(HudLinkGift.OWED, HudLinkGift.OWED.atLogin(true, false, true, true));
    }

    @Test
    void theGateOffOrAMindAwayLeavesThePlayerForALaterLogin() {
        assertEquals(HudLinkGift.NOT_LOOKED, HudLinkGift.NOT_LOOKED.atLogin(false, false, true, false));
        assertEquals(HudLinkGift.NOT_LOOKED, HudLinkGift.NOT_LOOKED.atLogin(true, true, true, false));
    }

    @Test
    void givingTheOwedLinkEndsIt() {
        assertEquals(HudLinkGift.DONE, HudLinkGift.OWED.given());
        assertEquals(HudLinkGift.NOT_LOOKED, HudLinkGift.NOT_LOOKED.given());
    }

    @Test
    void itSavesAndAMissingFieldReadsAsNotLooked() {
        for (HudLinkGift gift : new HudLinkGift[] {HudLinkGift.NOT_LOOKED, HudLinkGift.DONE, HudLinkGift.OWED}) {
            var saved = HudLinkGift.CODEC.encodeStart(JsonOps.INSTANCE, gift).getOrThrow();
            assertEquals(gift, HudLinkGift.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        }
        assertEquals(HudLinkGift.NOT_LOOKED, HudLinkGift.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertEquals(HudLinkGift.DONE, HudLinkGift.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"looked\":true}")).getOrThrow());
    }
}
