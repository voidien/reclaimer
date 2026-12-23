package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Mk II's collision alarm for a body (docs/design/ui.md, "HUD Link Mk II: navigation"): it goes by whether the body can still brake. */
class BodyClosingTest {
    /** 15 blocks a second, hurt from 5, braking at 10: a second and 10 blocks of braking. */
    private static BodyClosing.Warning at(double gap) {
        return BodyClosing.warning(15, gap, 5, 10);
    }

    @Test
    void amberTwoSecondsBeforeBrakingMustStartAndRedHalfASecondBefore() {
        assertNull(at(10 + 2.01 * 15), "time enough");
        assertNotNull(at(10 + 1.99 * 15));
        assertFalse(at(10 + 0.6 * 15).critical());
        assertTrue(at(10 + 0.49 * 15).critical());
        assertTrue(at(0).critical(), "too late");
        assertEquals(1.0, at(15).seconds(), 1e-9, "the row counts to the hit, not to the braking");
    }

    @Test
    void aSpeedThatHarmsNoBodyNeverWarns() {
        assertNull(BodyClosing.warning(5, 0.1, 5, 10));
        assertNotNull(BodyClosing.warning(5.1, 0.1, 5, 10));
    }

    @Test
    void aBodyThatCannotBrakeIsWarnedAtOnce() {
        assertTrue(BodyClosing.warning(15, 500, 5, 0).critical());
        assertEquals(Double.POSITIVE_INFINITY, BodyClosing.brakeSeconds(15, 5, 0));
        assertEquals(1.0, BodyClosing.brakeSeconds(15, 5, 10), 1e-9);
        assertEquals(0.0, BodyClosing.brakeSeconds(4, 5, 10), 1e-9);
    }

    @Test
    void theGapIsFromTheBodysSkinAlongItsWay() {
        AABB box = new AABB(0, 0, 0, 2, 4, 2);
        assertEquals(1, BodyClosing.halfAlong(box, new Vec3(-1, 0, 0)), 1e-9);
        assertEquals(2, BodyClosing.halfAlong(box, new Vec3(0, 1, 0)), 1e-9);
    }

    @Test
    void theSoonerOfTheTwoLooksWarns() {
        BodyClosing.Warning soon = new BodyClosing.Warning(1, true);
        BodyClosing.Warning late = new BodyClosing.Warning(3, false);
        assertSame(soon, BodyClosing.sooner(late, soon));
        assertSame(soon, BodyClosing.sooner(soon, null));
        assertSame(late, BodyClosing.sooner(null, late));
        assertNull(BodyClosing.sooner(null, null));
    }

    @Test
    void theRowTellsABodyToBrake() {
        var red = ClosingHudLine.forms(4.2, GForceWarning.CRITICAL, true)[0];
        assertTrue(red.getString().startsWith("■ "), red.getString());
        assertEquals("hud.void_reclaimer.closing.body", ((TranslatableContents) red.getSiblings().get(0).getContents()).getKey());
    }
}
