package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link ExperimentTemplate}: a starter file reads back as an experiment with a zero push per vessel and an open expectation per subject. */
class ExperimentTemplateTest {
    @Test
    void aStarterReadsBackWithZeroPushesAndOpenExpectations() {
        Experiment read = Experiment.parse(ExperimentTemplate.json("drift", List.of("probe_a", "probe_b"), List.of("Dev")));
        assertEquals("drift", read.snapshot());
        assertEquals(Experiment.DEFAULT_TICKS, read.ticks());
        assertEquals(List.of(new Experiment.Push("probe_a", Vec3.ZERO, null), new Experiment.Push("probe_b", Vec3.ZERO, null)), read.pushes());
        assertNull(read.pushes().getFirst().spin(), "a starter leaves the spin as saved");
        assertEquals(List.of(new Experiment.Expect("vessel probe_a", "moved", 0, ExperimentTemplate.OPEN_MOST),
                new Experiment.Expect("vessel probe_b", "moved", 0, ExperimentTemplate.OPEN_MOST),
                new Experiment.Expect("player Dev", "moved", 0, ExperimentTemplate.OPEN_MOST)), read.expects());
    }
}
