package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Control Panel's reach check ({@link ControlReach#walk}): the gates are asked in order, none after the first that fails, and the
 * network, the costly read, is asked last and once, only when every cheaper gate has passed.
 */
class ControlReachTest {
    /** Answers every gate as told, a gate failing when its index is {@code failing}, and records the gates asked, in order. */
    private static final class Fake implements ControlReach.Asks {
        private final int failing;
        final List<Integer> asked = new ArrayList<>();

        Fake(int failing) {
            this.failing = failing;
        }

        private boolean pass(int gate) {
            asked.add(gate);
            return gate != failing;
        }

        @Override
        public boolean alive() {
            return pass(ControlReach.ALIVE);
        }

        @Override
        public boolean dimensionLoaded() {
            return pass(ControlReach.DIMENSION);
        }

        @Override
        public boolean lingering() {
            return !pass(ControlReach.LINGERING);
        }

        @Override
        public boolean chunkLoaded() {
            return pass(ControlReach.CHUNK);
        }

        @Override
        public boolean same() {
            return pass(ControlReach.SAME);
        }

        @Override
        public boolean listed() {
            return pass(ControlReach.LISTED);
        }

        @Override
        public boolean reaches() {
            return pass(ControlReach.NETWORK);
        }
    }

    private static List<Integer> upTo(int gate) {
        List<Integer> gates = new ArrayList<>();
        for (int i = 0; i <= gate; i++) {
            gates.add(i);
        }
        return gates;
    }

    @Test
    void eachGateStopsTheWalkAndNoLaterGateIsAsked() {
        for (int gate = 0; gate < ControlReach.GATES.size(); gate++) {
            Fake fake = new Fake(gate);
            assertEquals(gate, ControlReach.walk(fake), "a write failing " + ControlReach.GATES.get(gate) + " stopped elsewhere");
            assertEquals(upTo(gate), fake.asked, "the gates asked for a write failing " + ControlReach.GATES.get(gate));
        }
    }

    @Test
    void theNetworkIsReadOnceAndLastWhenEveryOtherGatePasses() {
        assertEquals(ControlReach.GATES.size() - 1, ControlReach.NETWORK, "the network is not the last gate");
        Fake fake = new Fake(-1);
        assertEquals(ControlReach.GATES.size(), ControlReach.walk(fake), "a write passing every gate was not reached");
        assertEquals(upTo(ControlReach.NETWORK), fake.asked, "the gates asked for a write passing them all");
        assertEquals(1, fake.asked.stream().filter(gate -> gate == ControlReach.NETWORK).count(), "the network was not read once");
    }

    @Test
    void everyGateHasARefusalKeyAndTheGatesThatSayTheSameWordsAreTheOnesMeant() {
        assertEquals(ControlReach.GATES.size(), ControlReach.KEYS.size(), "a gate has no refusal key, or a key no gate");
        assertEquals("message.void_reclaimer.control.out_of_reach", ControlReach.key(ControlReach.NETWORK));
        assertEquals("message.void_reclaimer.control.not_loaded", ControlReach.key(ControlReach.CHUNK));
        assertEquals("message.void_reclaimer.control.not_loaded", ControlReach.key(ControlReach.LINGERING));
        assertEquals("message.void_reclaimer.control.gone", ControlReach.key(ControlReach.SAME));
        assertEquals("message.void_reclaimer.control.not_listed", ControlReach.key(ControlReach.LISTED));
    }

    /** The keys are built from {@link ControlReach#KEYS}, which {@code TranslationKeysTest} does not read: each is in the English lang file. */
    @Test
    void everyRefusalKeyIsTranslated() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        JsonObject lang = JsonParser.parseString(Files.readString(root.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        for (int gate = 0; gate < ControlReach.GATES.size(); gate++) {
            assertTrue(lang.has(ControlReach.key(gate)), "no English for " + ControlReach.key(gate) + " (run runData)");
        }
    }
}
