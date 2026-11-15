package com.voidreclaimer.body.assembly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.api.body.FlightStats;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatDeltaTest {
    private static BodyStats stats(float mass, double thrust, float health) {
        return new BodyStats(BuiltinBodies.DRONE_SIZE, 0.4, 0, mass, 2f, 1, new FlightStats(mass, thrust, 0.04, 0.5), 1f, 100f, 1f, health, 0f, 1f, 1, 0f, 0f, 0f, 0f, 0f);
    }

    @Test
    void aBodyComparedWithItselfHasNoRows() {
        assertTrue(StatDelta.between(stats(1f, 0.03, 12f), stats(1f, 0.03, 12f)).isEmpty());
    }

    @Test
    void moreOfAGoodStatIsBetterAndMoreMassIsNot() {
        List<StatDelta.Row> rows = StatDelta.between(stats(1f, 0.03, 12f), stats(2f, 0.03, 20f));
        StatDelta.Row mass = rows.stream().filter(r -> r.key().equals("mass")).findFirst().orElseThrow();
        assertFalse(mass.better(), "heavier is worse");
        StatDelta.Row health = rows.stream().filter(r -> r.key().equals("health")).findFirst().orElseThrow();
        assertTrue(health.better());
        assertEquals(12.0, health.before(), 1e-6, "health shows in the health bar's points, as on the Body tab");
        assertEquals(20.0, health.after(), 1e-6);
    }

    @Test
    void accelerationFollowsMassAndThrustTogether() {
        List<StatDelta.Row> rows = StatDelta.between(stats(1f, 0.03, 12f), stats(2f, 0.03, 12f));
        assertTrue(rows.stream().anyMatch(r -> r.key().equals("acceleration") && !r.better()), "the same thrust moves more mass slower: " + rows);
    }

    @Test
    void lessOfAGoodStatIsWorse() {
        List<StatDelta.Row> rows = StatDelta.between(stats(1f, 0.03, 20f), stats(1f, 0.03, 12f));
        assertFalse(rows.get(0).better());
    }

    @Test
    void wearTintsFromWhiteThroughAmberToRed() {
        assertEquals(0xFFFFFFFF, com.voidreclaimer.body.Wear.tint(1f), "a new section is drawn as it is");
        int half = com.voidreclaimer.body.Wear.tint(com.voidreclaimer.body.Wear.FULL_EFFECT);
        assertTrue((half >> 8 & 0xFF) > (half & 0xFF), "amber: more green than blue");
        int spent = com.voidreclaimer.body.Wear.tint(0f);
        assertEquals(0xFFFF0000, spent, "spent is pure red");
    }

    /** A Ship's stats with this mass and turn rate: rank 2, where weight starts to slow the turn. */
    private static BodyStats ship(float mass, float turnRate) {
        return new BodyStats(BuiltinBodies.DRONE_SIZE, 2.0, 2, mass, 400f, 1, new FlightStats(mass, 0.03, 0.04, 0.5), 1f, 100f, 1f, 40f, 0f, 1f, 1, 0f, 0f,
                turnRate, 0f, 0f);
    }

    @Test
    void theTurnShowsInDegreesASecondFromTurnRateAndMassTogether() {
        // 2400 x 1.5 / 80 = 45 degrees a second, a basic Ship's.
        assertEquals(45.0, StatDelta.TurnLimits.DEFAULT.degreesPerSecond(ship(80f, 1.5f)), 1e-6);
        StatDelta.Row heavier = turn(StatDelta.between(ship(80f, 1.5f), ship(120f, 1.5f)));
        assertEquals(45.0, heavier.before(), 1e-6);
        assertEquals(30.0, heavier.after(), 1e-6, "the same turn rate swings more mass slower");
        assertFalse(heavier.better());
        assertTrue(turn(StatDelta.between(ship(80f, 1.5f), ship(80f, 2.5f))).better(), "a gyro's turn rate turns it faster");
        StatDelta.Row capped = turn(StatDelta.between(ship(80f, 1.5f), ship(80f, 2.5f), new StatDelta.TurnLimits(2400, 6, 60)));
        assertEquals(60.0, capped.after(), 1e-6, "the config's fastest turn holds");
    }

    @Test
    void aBodyBelowTheShipHasNoTurnRow() {
        assertTrue(StatDelta.between(stats(1f, 0.03, 12f), stats(2f, 0.03, 12f)).stream().noneMatch(r -> r.key().equals("turn")),
                "a Drone faces where it looks");
        // A frame swap from a Mech to a Ship has a turn speed after but none before: no "Infinity > 45" row.
        assertTrue(StatDelta.between(stats(80f, 0.03, 12f), ship(80f, 1.5f)).stream().noneMatch(r -> r.key().equals("turn")),
                "a Mech becoming a Ship");
    }

    private static StatDelta.Row turn(List<StatDelta.Row> rows) {
        return rows.stream().filter(r -> r.key().equals("turn")).findFirst().orElseThrow(() -> new AssertionError("no turn row in " + rows));
    }

    @Test
    void theTextShowsEvenASmallChange() {
        assertEquals("10 > 14", StatDelta.text(new StatDelta.Row("a", 10.0, 14.0, true)));
        assertEquals("5.0 > 5.2", StatDelta.text(new StatDelta.Row("a", 5.0, 5.2, false)));
        assertEquals("5.00 > 5.05", StatDelta.text(new StatDelta.Row("a", 5.0, 5.05, false)));
        assertEquals("0.030 > 0.029", StatDelta.text(new StatDelta.Row("a", 0.03, 0.029, false)));
    }
}
