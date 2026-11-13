package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.SystemKind;
import com.voidreclaimer.body.OnlineSystems;
import com.voidreclaimer.body.OnlineSystems.Entry;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SystemsReadoutTest {
    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    @Test
    void anEmptyLogSaysWhatTheNextLookDoes() {
        assertEquals(List.of("No systems logged: the next look logs the body's frame and sensors"), SystemsReadout.lines(OnlineSystems.EMPTY));
    }

    @Test
    void oneSystemIsCountedInTheSingular() {
        OnlineSystems log = new OnlineSystems(List.of(new Entry(SystemKind.FRAME, id("void_reclaimer", "drone"))));
        assertEquals(List.of("1 system logged, oldest first", "  frame void_reclaimer:drone, time not saved"), SystemsReadout.lines(log));
    }

    @Test
    void eachSystemHasItsLineInTheLogsOrder() {
        OnlineSystems log = new OnlineSystems(List.of(new Entry(SystemKind.FRAME, id("void_reclaimer", "drone")),
                new Entry(SystemKind.SENSOR, id("some_pack", "gone_sensor"), 2400L), new Entry(SystemKind.FRAME, id("void_reclaimer", "mech"), 72000L)));
        assertEquals(List.of("3 systems logged, oldest first", "  frame void_reclaimer:drone, time not saved",
                "  sensor some_pack:gone_sensor, at game time 2400", "  frame void_reclaimer:mech, at game time 72000"), SystemsReadout.lines(log));
    }
}
