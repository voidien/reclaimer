package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JumpCheckTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));
    private static final JumpCheck.Target FAR = new JumpCheck.Target("Far", "mark", SPACE, new Vec3(0.0, 5.0, 900.0));
    private static final JumpRules.Facts READY = new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false);

    private static JumpCheck check(boolean seated, JumpCheck.Target target, JumpRules.Facts facts, JumpCheck.FarEnd farEnd, JumpCheck.Landing landing) {
        return new JumpCheck("Steve", "far", "Vessel Ark", seated, target, facts, farEnd, landing, List.of("Pig", "Diamond"), 2);
    }

    @Test
    void aStartThatWouldSpoolHasNoRefusalAndEveryRuleReadsOk() {
        JumpCheck check = check(true, FAR, READY, new JumpCheck.FarEnd(0, 56, 2, 25, 25), new JumpCheck.Landing(new Vec3(0.0, 5.0, 900.0), 256.0, 0.0, 40_000L));
        assertEquals(List.of(), check.refusals());
        List<String> lines = check.lines();
        assertTrue(lines.contains("a pilot's start now: would spool"), lines.toString());
        for (JumpRefusal rule : JumpRules.RULES) {
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("  " + rule.key() + ": ") && line.endsWith(" -> ok")), "a line for " + rule + " in " + lines);
        }
        assertTrue(lines.contains("  too_far: 900 blocks off, the range is 1000 -> ok"), lines.toString());
        assertTrue(lines.contains("  not_charged: the drives hold 50000 FE, a jump costs 40000 FE -> ok"), lines.toString());
        assertTrue(lines.contains("far end: chunk 0 56, 2 each way: 25 of 25 chunks loaded now"), lines.toString());
        assertTrue(lines.contains("landing: 0.0 5.0 900.0, the place itself, costs 40000 FE"), lines.toString());
        assertTrue(lines.contains("riders: 2 loose things would be moved with it: Pig, Diamond"), lines.toString());
    }

    @Test
    void everyRuleBrokenIsMarkedAndTheFirstIsTheOneAPilotHears() {
        JumpRules.Facts facts = new JumpRules.Facts(true, true, false, false, false, 1, 1_200.0, 1_000.0, true, false, false, false, false, 10L, 40_000L, false);
        JumpCheck check = check(true, FAR, facts, null, null);
        assertEquals(List.of(JumpRefusal.TOO_FAR, JumpRefusal.HOLDING, JumpRefusal.NOT_CHARGED), check.refusals());
        List<String> lines = check.lines();
        assertTrue(lines.contains("  too_far: 1200 blocks off, the range is 1000 -> BROKEN"), lines.toString());
        assertTrue(lines.contains("  holding: holding or held by a clamp or a tug: yes -> BROKEN"), lines.toString());
        assertTrue(lines.contains("  not_charged: the drives hold 10 FE, a jump costs 40000 FE -> BROKEN"), lines.toString());
        assertTrue(lines.contains("  in_pull: the vessel is in a black hole's pull: no -> ok"), lines.toString());
        assertTrue(lines.contains("a pilot's start now: refused too_far (also: holding, not_charged)"), lines.toString());
    }

    @Test
    void notSeatedComesBeforeEveryRuleAndStillShowsTheRules() {
        JumpCheck check = check(false, FAR, READY, null, null);
        assertEquals(List.of(JumpRefusal.NOT_SEATED), check.refusals());
        assertTrue(check.lines().contains("a pilot's start now: refused not_seated"), check.lines().toString());
        assertTrue(check.lines().contains("vessel: Vessel Ark, Steve is aboard but not seated at its Helm"), check.lines().toString());
        assertTrue(check.lines().stream().anyMatch(line -> line.startsWith("rules, in the order")), check.lines().toString());
    }

    @Test
    void aPlaceNoOneKnowsIsSaidWithoutRulesAndAPlayerAboardNothingHasNoVessel() {
        JumpCheck unknown = new JumpCheck("Steve", "nowhere", "Vessel Ark", true, null, null, null, null, List.of(), 0);
        assertEquals(List.of(JumpRefusal.UNKNOWN_PLACE), unknown.refusals());
        assertTrue(unknown.lines().contains("place: Steve knows none named nowhere"), unknown.lines().toString());
        assertTrue(unknown.lines().contains("a pilot's start now: refused unknown_place"), unknown.lines().toString());
        assertTrue(unknown.lines().stream().noneMatch(line -> line.startsWith("rules")), unknown.lines().toString());

        JumpCheck alone = new JumpCheck("Steve", "far", null, false, FAR, null, null, null, List.of(), 0);
        assertEquals(List.of(JumpRefusal.NOT_SEATED), alone.refusals());
        assertTrue(alone.lines().contains("vessel: none, Steve is aboard no vessel"), alone.lines().toString());
        assertTrue(alone.lines().contains("far end: not looked at (no vessel)"), alone.lines().toString());
        assertTrue(alone.lines().stream().noneMatch(line -> line.startsWith("riders")), alone.lines().toString());
    }

    @Test
    void aFarEndStillLoadingAndASpotOffThePlaceAreSaidWithHowFar() {
        JumpCheck loading = check(true, FAR, READY, new JumpCheck.FarEnd(0, 56, 2, 3, 25), new JumpCheck.Landing(null, 256.0, 0.0, 0L));
        assertTrue(loading.lines().contains("far end: chunk 0 56, 2 each way: 3 of 25 chunks loaded now (a spool loads and holds them first)"), loading.lines().toString());
        assertTrue(loading.lines().stream().anyMatch(line -> line.startsWith("landing: no clear spot in the loaded chunks within 256 blocks of the place")
                && line.contains("a spool loads the rest")), loading.lines().toString());

        JumpCheck beside = check(true, FAR, READY, new JumpCheck.FarEnd(0, 56, 2, 25, 25), new JumpCheck.Landing(new Vec3(0.0, 5.0, 908.0), 256.0, 8.0, 41_000L));
        assertTrue(beside.lines().contains("landing: 0.0 5.0 908.0, 8.0 blocks off the place, costs 41000 FE"), beside.lines().toString());
    }

    @Test
    void ridersPastTheMostNamedAreCountedAndOneIsSingular() {
        JumpCheck many = new JumpCheck("Steve", "far", "Vessel Ark", true, FAR, READY, null, null, List.of("A", "B"), 5);
        assertTrue(many.lines().contains("riders: 5 loose things would be moved with it: A, B, and 3 more"), many.lines().toString());
        JumpCheck one = new JumpCheck("Steve", "far", "Vessel Ark", true, FAR, READY, null, null, List.of("A"), 1);
        assertTrue(one.lines().contains("riders: 1 loose thing would be moved with it: A"), one.lines().toString());
        JumpCheck none = new JumpCheck("Steve", "far", "Vessel Ark", true, FAR, READY, null, null, List.of(), 0);
        assertTrue(none.lines().contains("riders: 0 loose things would be moved with it"), none.lines().toString());
        assertFalse(none.lines().stream().anyMatch(line -> line.contains("moved with it:")), none.lines().toString());
    }

    @Test
    void aJumpWhoseMassIsNotKnownYetSaysSoAndEveryRuleHasAFact() {
        JumpRules.Facts unknownMass = new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, Long.MAX_VALUE, false);
        assertTrue(check(true, FAR, unknownMass, null, null).lines().contains("  not_charged: the drives hold 50000 FE, a jump costs more than any drive holds (its mass is not known yet) -> BROKEN"));
        for (JumpRefusal rule : JumpRules.RULES) {
            assertFalse(JumpCheck.fact(rule, READY).isBlank(), rule + " has a fact");
        }
    }
}
