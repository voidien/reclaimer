package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class PerTickTest {
    private final AtomicInteger made = new AtomicInteger();
    private final Supplier<Integer> counting = made::incrementAndGet;

    @Test
    void theFramesOfOneTickShareOneValue() {
        PerTick<Integer> memo = new PerTick<>();
        Object body = new Object();
        Integer first = memo.get(5, body, 0, counting);
        for (int frame = 0; frame < 10; frame++) {
            assertSame(first, memo.get(5, body, 0, counting), "frame " + frame + " of the same tick");
        }
        assertEquals(1, made.get(), "worked out once");
    }

    @Test
    void theNextTickWorksItOutAgain() {
        PerTick<Integer> memo = new PerTick<>();
        Object body = new Object();
        assertEquals(1, memo.get(5, body, 0, counting));
        assertEquals(2, memo.get(6, body, 0, counting));
        assertEquals(2, memo.get(6, body, 0, counting));
    }

    @Test
    void aNewBodyOrRoomWorksItOutAgainWithinTheTick() {
        PerTick<Integer> memo = new PerTick<>();
        Object body = new Object();
        assertEquals(1, memo.get(5, body, 62, counting));
        assertEquals(2, memo.get(5, new Object(), 62, counting), "a new level gives a new body");
        Object other = new Object();
        assertEquals(3, memo.get(5, other, 62, counting));
        assertEquals(4, memo.get(5, other, 160, counting), "the window was made wider");
        assertEquals(4, memo.get(5, other, 160, counting));
    }

    @Test
    void keysAreComparedByIdentity() {
        PerTick<Integer> memo = new PerTick<>();
        memo.get(5, "body", 0, counting);
        memo.get(5, new String("body"), 0, counting);
        assertEquals(2, made.get(), "an equal key that is not the same body is not the same");
    }

    @Test
    void aNullValueIsKept() {
        PerTick<Object> memo = new PerTick<>();
        AtomicInteger calls = new AtomicInteger();
        Object body = new Object();
        Supplier<Object> none = () -> {
            calls.incrementAndGet();
            return null;
        };
        assertNull(memo.get(5, body, 0, none));
        assertNull(memo.get(5, body, 0, none));
        assertEquals(1, calls.get(), "outside deep space there is no sample, and that is asked once too");
    }
}
