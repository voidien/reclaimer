package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.body.OnlineSystems;
import com.voidreclaimer.body.OnlineSystems.Entry;
import com.voidreclaimer.body.OnlineSystems.Kind;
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
        OnlineSystems log = new OnlineSystems(List.of(new Entry(Kind.FRAME, id("void_reclaimer", "drone"))));
        assertEquals(List.of("1 system logged, oldest first", "  frame void_reclaimer:drone"), SystemsReadout.lines(log));
    }

    @Test
    void eachSystemHasItsLineInTheLogsOrder() {
        OnlineSystems log = new OnlineSystems(List.of(new Entry(Kind.FRAME, id("void_reclaimer", "drone")),
                new Entry(Kind.SENSOR, id("some_pack", "gone_sensor")), new Entry(Kind.FRAME, id("void_reclaimer", "mech"))));
        assertEquals(List.of("3 systems logged, oldest first", "  frame void_reclaimer:drone", "  sensor some_pack:gone_sensor",
                "  frame void_reclaimer:mech"), SystemsReadout.lines(log));
    }
}
