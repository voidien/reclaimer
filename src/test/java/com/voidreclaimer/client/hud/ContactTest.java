package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.screen.Kit;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Mk II's contacts (docs/design/ui.md, "HUD Link Mk II: navigation"): how fast one closes, when it hits, its colour and which are marked. */
class ContactTest {
    private static ContactLayer.Seen seen(double off, double across, boolean rock, double seconds) {
        return new ContactLayer.Seen(new Vec3(off, 0, 0), across, rock, Vec3.ZERO, 0, seconds);
    }

    @Test
    void theSpeedIsMeasuredOverHalfASecondNotOneTick() {
        Contact contact = new Contact();
        assertEquals(Vec3.ZERO, contact.velocity(), "seen never");
        // 4 blocks a second toward the eyes, with a jitter of a tenth of a block on every other tick; the first ticks were at rest.
        for (int i = 0; i < 5; i++) {
            contact.see(new Vec3(100, 0, 0));
        }
        for (int tick = 0; tick <= Contact.WINDOW; tick++) {
            contact.see(new Vec3(100 - 0.2 * tick + (tick % 2 == 1 ? 0.1 : 0), 0, 0));
        }
        assertEquals(-4.0, contact.velocity().x, 1e-9);
    }

    @Test
    void closingIsOverZeroComingNearerAndUnderZeroGoingAway() {
        Vec3 offset = new Vec3(0, 0, 50);
        assertEquals(3, Contact.closing(offset, new Vec3(0, 0, -3)), 1e-9);
        assertEquals(-3, Contact.closing(offset, new Vec3(0, 0, 3)), 1e-9);
        assertEquals(0, Contact.closing(offset, new Vec3(5, 0, 0)), 1e-9, "straight across");
    }

    @Test
    void theTimeToImpactIsToItsHullAndOnlyOnTheWayToHit() {
        Vec3 offset = new Vec3(0, 0, 50);
        assertEquals(9, Contact.seconds(offset, new Vec3(0, 0, -5), 5), 1e-9, "45 blocks to the hull at 5 a second");
        assertEquals(Double.POSITIVE_INFINITY, Contact.seconds(offset, new Vec3(0, 0, 5), 5), "going away");
        assertEquals(Double.POSITIVE_INFINITY, Contact.seconds(offset, new Vec3(2, 0, -5), 5), "passing well clear");
        assertEquals(Double.POSITIVE_INFINITY, Contact.seconds(offset, Vec3.ZERO, 5), "still");
        assertEquals(0, Contact.seconds(new Vec3(0, 0, 4), Vec3.ZERO, 5), "inside already");
    }

    @Test
    void greenThenAmberUnderThirtySecondsAndRedUnderTen() {
        assertEquals(Kit.OK, Contact.colour(Double.POSITIVE_INFINITY));
        assertEquals(Kit.OK, Contact.colour(30));
        assertEquals(Kit.CAUTION, Contact.colour(29.9));
        assertEquals(Kit.CAUTION, Contact.colour(10));
        assertEquals(Kit.CRITICAL, Contact.colour(9.9));
    }

    @Test
    void whatWillHitComesFirstAndSmallRocksOnlyThen() {
        ContactLayer.Seen near = seen(20, 6, false, Double.POSITIVE_INFINITY);
        ContactLayer.Seen far = seen(200, 6, false, 25);
        ContactLayer.Seen pebble = seen(10, 3, true, Double.POSITIVE_INFINITY);
        ContactLayer.Seen pebbleComing = seen(90, 3, true, 8);
        ContactLayer.Seen boulder = seen(30, 8, true, Double.POSITIVE_INFINITY);
        assertEquals(List.of(pebbleComing, far, near, boulder), ContactLayer.nearest(List.of(near, far, pebble, pebbleComing, boulder), Vec3.ZERO, ContactLayer.MOST));
        List<ContactLayer.Seen> many = java.util.stream.IntStream.range(1, 9).mapToObj(i -> seen(10 * i, 6, false, Double.POSITIVE_INFINITY)).toList();
        assertEquals(many.subList(0, ContactLayer.MOST), ContactLayer.nearest(many, Vec3.ZERO, ContactLayer.MOST));
    }
}
