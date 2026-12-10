package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** A choice's step: to the next or previous option round the list, and from no option or an unknown one to an end. */
class ControlSettingPayloadTest {
    private static final List<String> OPTIONS = List.copyOf(List.of("point", "line", "box"));

    @Test
    void aStepMovesToTheNextOrPreviousOptionAndWrapsBothWays() {
        assertEquals("line", ControlSettingPayload.nextOption(OPTIONS, "point", 1), "a step forward did not take the next option");
        assertEquals("point", ControlSettingPayload.nextOption(OPTIONS, "line", -1), "a step back did not take the previous option");
        assertEquals("point", ControlSettingPayload.nextOption(OPTIONS, "box", 1), "a step forward from the last did not wrap to the first");
        assertEquals("box", ControlSettingPayload.nextOption(OPTIONS, "point", -1), "a step back from the first did not wrap to the last");
    }

    @Test
    void aStepFromNoOptionOrAnUnknownOneGoesToAnEnd() {
        assertEquals("point", ControlSettingPayload.nextOption(OPTIONS, null, 1), "a step forward from no option did not take the first");
        assertEquals("box", ControlSettingPayload.nextOption(OPTIONS, null, -1), "a step back from no option did not take the last");
        assertEquals("point", ControlSettingPayload.nextOption(OPTIONS, "gone", 1), "a step forward from an unknown option did not take the first");
        assertEquals("box", ControlSettingPayload.nextOption(OPTIONS, "gone", -1), "a step back from an unknown option did not take the last");
    }
}
