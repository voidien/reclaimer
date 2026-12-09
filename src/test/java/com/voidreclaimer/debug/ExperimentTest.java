package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link Experiment} and {@link ExperimentRecord}: an experiment file read, and a known run's numbers and verdicts (plan n1207a-physics-tools). */
class ExperimentTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void aFileIsReadWithItsDefaults() {
        Experiment plain = Experiment.parse(json("{\"snapshot\": \"drift\"}"));
        assertEquals("drift", plain.snapshot());
        assertEquals(Experiment.DEFAULT_TICKS, plain.ticks());
        assertEquals(Experiment.DEFAULT_EVERY, plain.every());
        assertTrue(plain.pushes().isEmpty() && plain.expects().isEmpty());
        Experiment full = Experiment.parse(json("{\"snapshot\": \"drift\", \"ticks\": 40, \"every\": 10,"
                + " \"push\": [{\"vessel\": \"a\", \"speed\": [0, 2, 0], \"spin\": [0, 0, 30]}, {\"vessel\": \"b\"}],"
                + " \"expect\": [{\"vessel\": \"a\", \"moved\": [3.5, 4.5], \"top\": [1.9, 2.1]}, {\"player\": \"Dev\", \"speed\": [0, 0.1]}]}"));
        assertEquals(40, full.ticks());
        assertEquals(new Experiment.Push("a", new Vec3(0, 2, 0), new Vec3(0, 0, 30)), full.pushes().get(0));
        assertEquals(Vec3.ZERO, full.pushes().get(1).speed());
        assertNull(full.pushes().get(1).spin(), "a push with no spin leaves the spin alone");
        assertEquals(List.of(new Experiment.Expect("vessel a", "moved", 3.5, 4.5), new Experiment.Expect("vessel a", "top", 1.9, 2.1),
                new Experiment.Expect("player Dev", "speed", 0, 0.1)), full.expects());
    }

    @Test
    void aWrongFileSaysWhatIsWrong() {
        assertEquals("\"snapshot\" (the snapshot to start from) is missing or not a word",
                assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{}"))).getMessage());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"ticks\": 0}"))).getMessage().contains("from 1 to"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"ticks\": 9999}"))).getMessage().contains("from 1 to"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"ticks\": 2.5}"))).getMessage().contains("whole"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"push\": [{\"vessel\": \"a\", \"speed\": [1, 2]}]}"))).getMessage().contains("3 numbers"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"expect\": [{\"moved\": [1, 2]}]}"))).getMessage().contains("no vessel or player"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"expect\": [{\"vessel\": \"a\"}]}"))).getMessage().contains("none of moved"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Experiment.parse(json("{\"snapshot\": \"s\", \"expect\": [{\"vessel\": \"a\", \"top\": [3, 1]}]}"))).getMessage().contains("smaller first"));
    }

    @Test
    void aKnownRunGivesItsKnownNumbersAndVerdicts() {
        Experiment experiment = Experiment.parse(json("{\"snapshot\": \"drift\", \"ticks\": 40, \"every\": 20, \"expect\": ["
                + "{\"vessel\": \"a\", \"moved\": [3.5, 4.5], \"top\": [1.9, 2.1]}, {\"vessel\": \"a\", \"speed\": [5, 6]}, {\"vessel\": \"a\", \"top\": [0, 1]}, {\"vessel\": \"gone\", \"moved\": [0, 1]}]}"));
        ExperimentRecord record = new ExperimentRecord("climb", experiment);
        for (int tick = 0; tick <= 40; tick++) {
            record.see("vessel a", tick, new Vec3(0, tick * 0.1, 0), 2.0);
        }
        assertEquals(4.0, record.value("vessel a", "moved"), 1e-9);
        assertEquals(2.0, record.value("vessel a", "top"), 1e-9);
        assertEquals(2.0, record.value("vessel a", "speed"), 1e-9);
        assertTrue(Double.isNaN(record.value("vessel gone", "moved")));
        assertEquals(2, record.holding(), "moved and top hold; the end speed under its range, the top over its other range and the vessel never seen do not");
        assertEquals(List.of(
                "Experiment climb: from snapshot drift, 40 ticks watched, 1 thing seen",
                "vessel a: moved 4.00 blocks, from (0.00, 0.00, 0.00) to (0.00, 4.00, 0.00); speed 2.00 b/s at the end, top 2.00",
                "  t0 (0.00, 0.00, 0.00) 2.00; t20 (0.00, 2.00, 0.00) 2.00; t40 (0.00, 4.00, 0.00) 2.00",
                "Expect vessel a moved 3.50 to 4.50, was 4.00: holds",
                "Expect vessel a top 1.90 to 2.10, was 2.00: holds",
                "Expect vessel a speed 5.00 to 6.00, was 2.00: fails",
                "Expect vessel a top 0.00 to 1.00, was 2.00: fails",
                "Expect vessel gone moved 0.00 to 1.00: cannot tell: never seen",
                "2 of 5 expectations hold"), record.lines());
    }
}
