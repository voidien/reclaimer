package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.link.Outboxes;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class OutboxesReadoutTest {
    private static final UUID SHELL = UUID.fromString("12345678-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("abcdef01-0000-0000-0000-000000000002");
    private static final Vec3 AT = new Vec3(10.4, 80.0, -3.6);

    @Test
    void noOutboxesSaysSo() {
        assertEquals(List.of("No outboxes: every shell put back has been through two saves, or none was"), OutboxesReadout.lines(List.of()));
    }

    @Test
    void aFreshOutboxWhoseShellIsThere() {
        Outboxes.Row row = new Outboxes.Row(SHELL, 3, false, false, "void_reclaimer:deep_space", AT, true, true, 3);
        assertEquals(List.of("1 outbox",
                "  12345678 epoch 3, not saved yet, looked at, chunk entities loaded, shell there at epoch 3, at 10 80 -4 in void_reclaimer:deep_space"),
                OutboxesReadout.lines(List.of(row)));
    }

    @Test
    void aMissingShellAnOlderCopyAndAWreckEachRead() {
        Outboxes.Row missing = new Outboxes.Row(SHELL, 3, true, false, "void_reclaimer:deep_space", AT, false, false, -1);
        Outboxes.Row older = new Outboxes.Row(OTHER, 5, false, true, "minecraft:overworld", AT, false, true, 4);
        assertEquals(List.of("2 outboxes",
                "  12345678 epoch 3, saved once, not looked at yet, chunk entities not loaded, shell not in the loaded world, at 10 80 -4 in void_reclaimer:deep_space",
                "  abcdef01 epoch 5, a wreck, not saved yet, not looked at yet, chunk entities loaded, an older copy there at epoch 4, at 10 80 -4 in minecraft:overworld"),
                OutboxesReadout.lines(List.of(missing, older)));
    }
}
