package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.network.GForceStatePayload;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ClientGForceStateTest {
    @AfterEach
    void forget() {
        ClientGForceState.reset();
    }

    @Test
    void aSpikeBetweenTwoTicksIsNotLost() {
        ClientGForceState.onState(new GForceStatePayload(62.5f, 0.3f, 10f, 30f));
        ClientGForceState.onState(new GForceStatePayload(0.0f, 0.3f, 10f, 30f));
        assertEquals(62.5f, ClientGForceState.takeHighest(), "two words in one tick: the meter takes the higher reading");
        assertEquals(0.0f, ClientGForceState.takeHighest(), "then, with nothing new, the last word's");
        assertEquals(0.0f, ClientGForceState.get().reading(), "the last word is still the newest");
    }

    @Test
    void aSteadyReadingIsTakenEveryTick() {
        ClientGForceState.onState(new GForceStatePayload(7.4f, 6.2f, 10f, 30f));
        for (int tick = 0; tick < 3; tick++) {
            assertEquals(7.4f, ClientGForceState.takeHighest(), "the server sends nothing while the reading holds");
        }
    }

    @Test
    void nothingToldReadsNothing() {
        assertEquals(0.0f, ClientGForceState.takeHighest());
        assertEquals(GForceStatePayload.NONE, ClientGForceState.get());
    }
}
