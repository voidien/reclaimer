package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code /vrclient standins}'s readout ({@link StandInCheck}): which fitted modules it names, and how. */
public class StandInCheckTest {
    private static StandInCheck.Part part(String mount, String item, boolean hasModel, int colour) {
        return new StandInCheck.Part(mount, ResourceLocation.parse(item), hasModel, colour);
    }

    @Test
    void itNamesOnlyTheModulesWithNoModelEachWithItsMountAndBoxColour() {
        List<String> lines = StandInCheck.lines(List.of(part("core/sensor 1", "void_reclaimer:gravimeter", false, 0xFF8C8C8C),
                part("core/thruster 1", "void_reclaimer:ion_thruster", true, 0),
                part("legs/tool 2", "void_reclaimer:mining_laser", false, 0xFF1A2B3C)));
        assertEquals(List.of("Stand-ins: 2 of 3 fitted modules have no model (geo/module/NAME.geo.json) and draw a box:",
                "  core/sensor 1: void_reclaimer:gravimeter, box #8C8C8C",
                "  legs/tool 2: void_reclaimer:mining_laser, box #1A2B3C"), lines);
    }

    @Test
    void withEveryModelOrNoModuleItSaysSo() {
        assertEquals(List.of("Stand-ins: none: every fitted module has its model (1)."),
                StandInCheck.lines(List.of(part("core/thruster 1", "void_reclaimer:ion_thruster", true, 0))));
        assertEquals(List.of("Stand-ins: no modules fitted."), StandInCheck.lines(List.of()));
    }

    @Test
    void aMountIsNamedBySocketKindAndPlaceCountedFromOne() {
        assertEquals("core/sensor 1", StandInCheck.mount(new BodyData.Mount("core", ModuleKind.SENSOR, 0)));
        assertEquals("arm_left/tool 3", StandInCheck.mount(new BodyData.Mount("arm_left", ModuleKind.TOOL, 2)));
    }
}
