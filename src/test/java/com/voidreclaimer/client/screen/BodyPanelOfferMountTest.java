package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A section just opened shows chosen its first empty mount the inventory holds a module for (n1123p-mount-says-what-fits): a new Dust
 * Sensor is offered the moment the Sensor Dome is clicked.
 */
class BodyPanelOfferMountTest {
    private static final BodyData.Mount SENSOR_0 = new BodyData.Mount("head", ModuleKind.SENSOR, 0);
    private static final BodyData.Mount SENSOR_1 = new BodyData.Mount("head", ModuleKind.SENSOR, 1);
    private static final BodyData.Mount TOOL_0 = new BodyData.Mount("head", ModuleKind.TOOL, 0);
    private static final List<BodyData.Mount> MOUNTS = List.of(SENSOR_0, TOOL_0, SENSOR_1);

    @Test
    void theFirstEmptyMountAHeldModuleFitsIsOffered() {
        assertEquals(Optional.of(SENSOR_0), BodyPanel.firstToFill(MOUNTS, mount -> true, Set.of(ModuleKind.SENSOR)::contains));
        assertEquals(Optional.of(TOOL_0), BodyPanel.firstToFill(MOUNTS, mount -> true, Set.of(ModuleKind.TOOL)::contains));
    }

    @Test
    void aFullMountIsPassedBy() {
        assertEquals(Optional.of(SENSOR_1), BodyPanel.firstToFill(MOUNTS, mount -> !mount.equals(SENSOR_0), Set.of(ModuleKind.SENSOR)::contains));
    }

    @Test
    void nothingHeldOrNothingEmptyOffersNone() {
        assertEquals(Optional.empty(), BodyPanel.firstToFill(MOUNTS, mount -> true, kind -> false));
        assertEquals(Optional.empty(), BodyPanel.firstToFill(MOUNTS, mount -> false, kind -> true));
        assertEquals(Optional.empty(), BodyPanel.firstToFill(List.of(), mount -> true, kind -> true));
    }
}
