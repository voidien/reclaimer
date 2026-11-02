package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class RelicDamageTest {
    private static final int LENGTH = 50;
    private static final List<RelicShape.Cell> WHOLE = new ShipHull().build(RandomSource.create(1L), LENGTH);

    private static boolean kept(String part) {
        return RelicShape.LOCKER.equals(part) || RelicShape.CORE.equals(part);
    }

    private static long count(List<RelicShape.Cell> cells, String part) {
        return cells.stream().filter(cell -> cell.part().equals(part)).count();
    }

    @Test
    void noDamageLeavesItWhole() {
        assertEquals(WHOLE, RelicDamage.apply(WHOLE, 0f, LENGTH, RandomSource.create(2L), RelicDamageTest::kept));
    }

    @Test
    void theSameRandomDoesTheSameDamage() {
        assertEquals(RelicDamage.apply(WHOLE, 0.35f, LENGTH, RandomSource.create(2L), RelicDamageTest::kept),
                RelicDamage.apply(WHOLE, 0.35f, LENGTH, RandomSource.create(2L), RelicDamageTest::kept));
    }

    @Test
    void whatIsKeptSurvives() {
        for (long seed = 0; seed < 50; seed++) {
            List<RelicShape.Cell> left = RelicDamage.apply(WHOLE, 1f, LENGTH, RandomSource.create(seed), RelicDamageTest::kept);
            assertEquals(count(WHOLE, RelicShape.LOCKER), count(left, RelicShape.LOCKER));
            assertEquals(1L, count(left, RelicShape.CORE));
        }
    }

    @Test
    void aWreckIsTornButStillAWreck() {
        double left = 0.0;
        int runs = 200;
        for (long seed = 0; seed < runs; seed++) {
            left += RelicDamage.apply(WHOLE, 0.35f, LENGTH, RandomSource.create(seed), RelicDamageTest::kept).size() / (double) WHOLE.size();
        }
        left /= runs;
        assertTrue(left > 0.3 && left < 0.8, "on average " + left + " of it is left");
    }

    @Test
    void moreDamageLeavesLess() {
        long light = RelicDamage.apply(WHOLE, 0.1f, LENGTH, RandomSource.create(3L), RelicDamageTest::kept).size();
        long heavy = RelicDamage.apply(WHOLE, 0.9f, LENGTH, RandomSource.create(3L), RelicDamageTest::kept).size();
        assertTrue(heavy < light, heavy + " left after heavy damage, " + light + " after light");
    }
}
