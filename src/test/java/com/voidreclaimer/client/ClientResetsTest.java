package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClientResetsTest {
    @Test
    void leavingEmptiesEverythingAndOneFailureStopsNothing() {
        List<String> first = new ArrayList<>(List.of("a", "b"));
        List<String> last = new ArrayList<>(List.of("c"));
        ClientResets.register("test first", first::size, first::clear);
        ClientResets.register("test broken", () -> 0, () -> {
            throw new IllegalStateException("broken");
        });
        ClientResets.register("test last", last::size, last::clear);
        assertTrue(ClientResets.lines().contains("test first: 2"));
        assertTrue(ClientResets.held() >= 3);

        assertEquals(List.of("test broken"), ClientResets.resetAll());
        assertTrue(first.isEmpty());
        assertTrue(last.isEmpty());
        assertTrue(ClientResets.lines().contains("test first: 0"));
    }

    @Test
    void aNameRegisteredAgainReplacesTheOld() {
        ClientResets.register("test twice", () -> 1, () -> {});
        ClientResets.register("test twice", () -> 7, () -> {});
        assertEquals(1, ClientResets.lines().stream().filter(line -> line.startsWith("test twice")).count());
        assertTrue(ClientResets.lines().contains("test twice: 7"));
    }
}
