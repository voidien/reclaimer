package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.client.screen.Kit;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The lead marker's and the match-speed cue's sums (docs/design/ui.md, "HUD Link Mk II: navigation"). */
class LeadTest {
    private static final Vec3 AHEAD = new Vec3(0, 0, 100);

    private static String key(Component text) {
        return text == null ? null : ((TranslatableContents) text.getContents()).getKey();
    }

    @Test
    void aTargetAtRestIsMetWhereItStands() {
        Lead lead = Lead.of(AHEAD, Vec3.ZERO, 10, 5);
        assertEquals(AHEAD, lead.way());
        assertEquals(9.5, lead.seconds(), 1e-9, "95 blocks to its hull at 10 a second");
    }

    @Test
    void flyingAtTheLeadMeetsAMovingTarget() {
        // Across, away, toward and faster than you but coming in.
        for (Vec3 target : new Vec3[] {new Vec3(6, 0, 0), new Vec3(3, -2, 5), new Vec3(1, 0, -4), new Vec3(4, 0, -12), new Vec3(0, 0, -10)}) {
            Lead lead = Lead.of(AHEAD, target, 10, 5);
            assertNotNull(lead, target.toString());
            Vec3 you = lead.way().normalize().scale(10 * lead.seconds());
            Vec3 it = AHEAD.add(target.scale(lead.seconds()));
            assertEquals(5, you.distanceTo(it), 1e-6, "off its middle when met, target going " + target);
        }
    }

    @Test
    void ofTwoMeetingsTheSoonerIsShown() {
        // Faster than you and passing: met first on its way in, again on its way out.
        Vec3 target = new Vec3(4, 0, -12);
        Lead lead = Lead.of(AHEAD, target, 10, 0);
        assertEquals(true, lead.seconds() < 100 / 12.0, "met before it has passed: " + lead);
    }

    @Test
    void noLeadStandingStillOrOnWhatGetsAwayOrThereAlready() {
        assertNull(Lead.of(AHEAD, new Vec3(0, 0, -5), 0, 5), "standing still, though it comes");
        assertNull(Lead.of(AHEAD, new Vec3(0, 0, 12), 10, 5), "faster, going away");
        assertNull(Lead.of(AHEAD, new Vec3(0, 0, 10), 10, 5), "as fast, going away");
        assertNull(Lead.of(AHEAD, new Vec3(30, 0, -5), 10, 5), "faster, passing out of reach");
        assertNull(Lead.of(new Vec3(0, 0, 4), Vec3.ZERO, 10, 5), "there already");
        assertNull(Lead.of(AHEAD, new Vec3(0, 0, 9.9), 10, 5), "minutes away");
    }

    @Test
    void theBurnStartsWhileThereIsRoomToStop() {
        // 10 a second with 2 a second squared: 5 seconds and 25 blocks to match.
        assertEquals(7.5, Lead.burnIn(100, 10, 10, 2), 1e-9);
        assertEquals(0, Lead.burnIn(25, 10, 10, 2), 1e-9, "now");
        assertEquals(0, Lead.burnIn(10, 10, 10, 2), 1e-9, "late");
        assertEquals(5, Lead.burnIn(100, 10, 20, 2), 1e-9, "going across as well takes longer to match");
    }

    @Test
    void noBurnToCountDownToWhenItGetsNoNearerOrThePushIsNotKnown() {
        assertEquals(Double.POSITIVE_INFINITY, Lead.burnIn(100, 0, 0, 2), "at rest");
        assertEquals(Double.POSITIVE_INFINITY, Lead.burnIn(100, -3, 3, 2), "opening");
        assertEquals(Double.POSITIVE_INFINITY, Lead.burnIn(100, 10, 10, 0), "no push known");
    }

    @Test
    void theCueCountsDownThenSaysNowThenMatched() {
        assertNull(Lead.cue(10, Double.POSITIVE_INFINITY));
        assertNull(Lead.cue(10, 61), "too far off to say");
        assertEquals("hud.void_reclaimer.target.match_in", key(Lead.cue(10, 7.2)));
        assertEquals("8", ((TranslatableContents) Lead.cue(10, 7.2).getContents()).getArgs()[0]);
        assertEquals("hud.void_reclaimer.target.match_now", key(Lead.cue(10, 0)));
        assertEquals("hud.void_reclaimer.target.matched", key(Lead.cue(0.4, 0)), "matched, however near");
    }

    @Test
    void theTargetTurnsAmberThenRedAsTheBurnComes() {
        double far = Double.POSITIVE_INFINITY;
        assertEquals(Kit.OK, Lead.colour(far, 10, 6));
        assertEquals(Kit.CAUTION, Lead.colour(far, 10, 5));
        assertEquals(Kit.CRITICAL, Lead.colour(far, 10, 0));
        assertEquals(Kit.CRITICAL, Lead.colour(9, 10, 5), "a coming impact stays red");
        assertEquals(Kit.OK, Lead.colour(far, 0.3, 0), "matched");
    }
}
