package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The Feed Card's link (ship cameras PR 3, {@code cam-feed-card}): what a use on a camera says, and how the link is saved and sent. */
class FeedCardRulesTest {
    @Test
    void aCardSaysWhetherItWasLinkedRelinkedOrAlreadyOnThatCamera() {
        assertEquals(CameraRules.LINKED, CameraRules.cardLink(CameraRules.NO_ID, 7), "a card with no camera is linked");
        assertEquals(CameraRules.RELINKED, CameraRules.cardLink(3, 7), "a card on camera 3 used on camera 7 is relinked");
        assertEquals(CameraRules.SAME, CameraRules.cardLink(7, 7), "a card used on its own camera again stays");
    }

    @Test
    void aCraftedCardsLabelIsCutAndItsBadIdNamesNoCamera() {
        assertEquals(32, new CameraLink(4, Optional.of("x".repeat(40_000))).label().orElseThrow().length(),
                "a label past 32 characters (a crafted card) is cut as a block's name is, so it never breaks a sync");
        assertEquals(Optional.empty(), new CameraLink(4, Optional.of("   ")).label(), "a blank label is none");
        org.junit.jupiter.api.Assertions.assertFalse(new CameraLink(CameraRules.NO_ID, Optional.empty()).linked(), "a card holding id 0 names no camera");
        org.junit.jupiter.api.Assertions.assertFalse(new CameraLink(-3, Optional.empty()).linked(), "a card holding a negative id names no camera");
        org.junit.jupiter.api.Assertions.assertTrue(new CameraLink(1, Optional.empty()).linked(), "camera 1 is a camera");
        CameraLink kept = CameraLink.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"camera\": 9, \"label\": 5}")).getOrThrow();
        assertEquals(9, kept.camera(), "a malformed label drops only the label, not the card's camera");
    }

    @Test
    void aLinkIsSavedAndSentWithItsIdAndItsLabelIfAny() {
        for (CameraLink link : new CameraLink[] {new CameraLink(12, Optional.of("Bridge")), new CameraLink(5, Optional.empty())}) {
            var json = CameraLink.CODEC.encodeStart(JsonOps.INSTANCE, link).getOrThrow();
            assertEquals(link, CameraLink.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), "saved and read back: " + json);
            ByteBuf buf = Unpooled.buffer();
            CameraLink.STREAM_CODEC.encode(buf, link);
            assertEquals(link, CameraLink.STREAM_CODEC.decode(buf), "sent and read back");
        }
        assertEquals(new CameraLink(9, Optional.empty()),
                CameraLink.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"camera\": 9}")).getOrThrow(),
                "a saved link with no label reads as one with none");
        assertEquals("{\"camera\":5}", CameraLink.CODEC.encodeStart(JsonOps.INSTANCE, new CameraLink(5, Optional.empty())).getOrThrow().toString(),
                "a link to a camera with no name saves its id alone");
    }
}
