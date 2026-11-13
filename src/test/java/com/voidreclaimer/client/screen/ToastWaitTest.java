package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToastWaitTest {
    @Test
    void withNoScreenAToastShowsAtOnce() {
        ToastWait<String> wait = new ToastWait<>();
        List<String> shown = new ArrayList<>();
        wait.offer("a", false, shown::add);
        assertEquals(List.of("a"), shown);
        assertEquals(0, wait.held());
    }

    @Test
    void underAScreenToastsWaitAndShowInOrderAsItCloses() {
        ToastWait<String> wait = new ToastWait<>();
        List<String> shown = new ArrayList<>();
        wait.offer("a", true, shown::add);
        wait.offer("b", true, shown::add);
        wait.release(true, shown::add);
        assertEquals(List.of(), shown, "a toast showed over an open screen");
        assertEquals(2, wait.held());
        wait.release(false, shown::add);
        assertEquals(List.of("a", "b"), shown);
        wait.release(false, shown::add);
        assertEquals(List.of("a", "b"), shown, "a toast showed twice");
    }

    @Test
    void aToastAfterTheScreenClosesComesAfterTheHeldOnes() {
        ToastWait<String> wait = new ToastWait<>();
        List<String> shown = new ArrayList<>();
        wait.offer("a", true, shown::add);
        wait.offer("b", false, shown::add);
        assertEquals(List.of("a", "b"), shown);
    }

    @Test
    void leavingTheWorldForgetsThem() {
        ToastWait<String> wait = new ToastWait<>();
        List<String> shown = new ArrayList<>();
        wait.offer("a", true, shown::add);
        wait.clear();
        wait.release(false, shown::add);
        assertEquals(List.of(), shown);
    }
}
