package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Gravity at a point, total and by source ({@link GravityAt#sum}): each source alone, and how they add up. */
class GravityAtTest {
    private static final double G = GravityField.NORMAL;

    private static GravityAt.Source source(String kind, double x, double y, double z) {
        return new GravityAt.Source(kind, "", new Vec3(x, y, z));
    }

    private static void near(Vec3 expected, Vec3 actual) {
        assertEquals(0.0, expected.distanceTo(actual), 1.0E-12, "expected " + expected + ", got " + actual);
    }

    @Test
    void nothingPullsNothing() {
        GravityAt.Reading reading = GravityAt.sum(List.of());
        near(Vec3.ZERO, reading.total());
        assertEquals(0.0, reading.share());
    }

    @Test
    void eachSourceAloneIsItsOwnPull() {
        for (String kind : List.of(GravityAt.FIELD, GravityAt.ASTEROID, GravityAt.SPIN, GravityAt.BLACK_HOLE, GravityAt.BOOTS)) {
            GravityAt.Reading reading = GravityAt.sum(List.of(source(kind, 0.0, -0.5 * G, 0.0)));
            near(new Vec3(0.0, -0.5 * G, 0.0), reading.total());
            assertEquals(0.5, reading.share(), 1.0E-12, kind);
            assertEquals(1, reading.sources().size(), kind);
        }
    }

    @Test
    void fieldsAddUpToNoMoreThanNormalGravity() {
        GravityAt.Reading reading = GravityAt.sum(List.of(source(GravityAt.FIELD, 0.0, -0.7 * G, 0.0), source(GravityAt.ASTEROID, 0.0, -0.6 * G, 0.0)));
        near(new Vec3(0.0, -G, 0.0), reading.total());
        GravityAt.Reading under = GravityAt.sum(List.of(source(GravityAt.FIELD, 0.0, -0.3 * G, 0.0), source(GravityAt.FIELD, 0.4 * G, 0.0, 0.0)));
        near(new Vec3(0.4 * G, -0.3 * G, 0.0), under.total());
    }

    @Test
    void aSpinAddsToTheFieldsUnderTheSameCap() {
        // Fields and spin capped together, as GravityFields.pull does: 0.8 g down and 0.6 g across is one g already.
        GravityAt.Reading reading = GravityAt.sum(List.of(source(GravityAt.FIELD, 0.0, -0.8 * G, 0.0), source(GravityAt.SPIN, 0.6 * G, 0.0, 0.0)));
        near(new Vec3(0.6 * G, -0.8 * G, 0.0), reading.total());
        GravityAt.Reading over = GravityAt.sum(List.of(source(GravityAt.FIELD, 0.0, -G, 0.0), source(GravityAt.SPIN, G, 0.0, 0.0)));
        assertEquals(1.0, over.share(), 1.0E-12);
    }

    @Test
    void spinsAreCappedAmongThemselvesBeforeTheFields() {
        // Two spins of 0.8 g each way cap at one g before the field is added: capping them after would give a different sum.
        // One sum in the order given would be 0.3 g, then past one g and capped there.
        GravityAt.Reading reading = GravityAt.sum(List.of(source(GravityAt.FIELD, -0.5 * G, 0.0, 0.0), source(GravityAt.SPIN, 0.8 * G, 0.0, 0.0),
                source(GravityAt.SPIN, 0.8 * G, 0.0, 0.0)));
        near(new Vec3(0.5 * G, 0.0, 0.0), reading.total());
    }

    @Test
    void aBlackHoleAndTheBootsAreAddedPastTheCap() {
        GravityAt.Reading reading = GravityAt.sum(List.of(source(GravityAt.FIELD, 0.0, -G, 0.0), source(GravityAt.BLACK_HOLE, 3.0 * G, 0.0, 0.0),
                source(GravityAt.BOOTS, 0.0, 0.0, -G)));
        near(new Vec3(3.0 * G, -G, -G), reading.total());
    }

    @Test
    void theSourcesAreKeptInTheirOrder() {
        List<GravityAt.Source> sources = List.of(source(GravityAt.SPIN, 0.1, 0.0, 0.0), source(GravityAt.FIELD, 0.0, 0.1, 0.0), source(GravityAt.BOOTS, 0.0, 0.0, 0.1));
        assertEquals(sources, GravityAt.sum(sources).sources());
        assertEquals(0.5, source(GravityAt.FIELD, 0.0, 0.0, 0.5 * G).share(), 1.0E-12);
    }
}
