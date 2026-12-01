package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestAssertException;
import org.junit.jupiter.api.Test;

class StepThrowsTest {
    @Test
    void aStepThatThrowsFailsItsTestAndDoesNotThrowOn() {
        List<Throwable> failed = new ArrayList<>();
        NullPointerException slip = new NullPointerException("Cannot read field \"x\" because \"vec\" is null");
        StepThrows.run(() -> {
            throw slip;
        }, failed::add);
        assertEquals(List.of(slip), failed);
    }

    @Test
    void anAssertionGoesOnAsVanillaTakesIt() {
        List<Throwable> failed = new ArrayList<>();
        GameTestAssertException assertion = new GameTestAssertException("not yet");
        assertSame(assertion, assertThrows(GameTestAssertException.class, () -> StepThrows.run(() -> {
            throw assertion;
        }, failed::add)));
        assertTrue(failed.isEmpty(), "an assertion was taken as a step that threw: " + failed);
    }

    @Test
    void aStepThatRunsFailsNothing() {
        List<Throwable> failed = new ArrayList<>();
        int[] ran = {0};
        StepThrows.run(() -> ran[0]++, failed::add);
        assertEquals(1, ran[0]);
        assertTrue(failed.isEmpty());
    }
}
