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
    void aListTheServerSendsIsMarkedSaysWhenNoneCameAndIsNoLeak() {
        List<String> sent = new ArrayList<>();
        String[] waiting = {"no list yet"};
        ClientResets.registerSent("test sent", sent::size, () -> waiting[0], sent::clear);
        int before = ClientResets.held();
        assertTrue(ClientResets.lines().contains("test sent: no list yet (sent by the server)"), ClientResets.lines().toString());

        waiting[0] = null;
        assertTrue(ClientResets.lines().contains("test sent: 0 (sent by the server)"), "an empty list that came reads 0, not \"no list yet\"");
        sent.addAll(List.of("a field", "a spin"));
        assertTrue(ClientResets.lines().contains("test sent: 2 (sent by the server)"));
        assertEquals(before, ClientResets.held(), "a list the server sends on joining is no leak");
        assertTrue(ClientResets.sentHeld() >= 2);
        assertTrue(ClientResets.heading(3).endsWith(" held, and " + ClientResets.sentHeld() + " in the lists the server sends"), ClientResets.heading(3));

        ClientResets.resetAll();
        assertTrue(sent.isEmpty());
        ClientResets.register("test sent", () -> 0, () -> {});
        assertTrue(ClientResets.lines().contains("test sent: 0"), "registered again as its own state, it is not marked");
    }

    @Test
    void aNameRegisteredAgainReplacesTheOld() {
        ClientResets.register("test twice", () -> 1, () -> {});
        ClientResets.register("test twice", () -> 7, () -> {});
        assertEquals(1, ClientResets.lines().stream().filter(line -> line.startsWith("test twice")).count());
        assertTrue(ClientResets.lines().contains("test twice: 7"));
    }
}
