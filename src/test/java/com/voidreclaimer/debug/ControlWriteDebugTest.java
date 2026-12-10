package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.network.ControlSettingPayload;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.Test;

class ControlWriteDebugTest {
    private static final ControlSetting<BlockEntity> TOGGLE = new ControlSetting.Toggle<>(BlockEntity.class, 0, b -> true, (b, v) -> v,
            b -> Component.empty());
    private static final ControlSetting<BlockEntity> SLIDER = new ControlSetting.Slider<>(BlockEntity.class, 0, b -> 0, b -> 10, 1, 5,
            b -> 0, (b, v) -> v, b -> Component.empty());
    private static final ControlSetting<BlockEntity> CHOICE = new ControlSetting.Choice<>(BlockEntity.class, 0, List.of("a", "b"),
            b -> "a", (b, v) -> v, b -> Component.empty());

    @Test
    void aValueIsReadByTheSettingsKind() {
        assertEquals(Boolean.TRUE, ControlWriteDebug.value(TOGGLE, "On"));
        assertEquals(Boolean.FALSE, ControlWriteDebug.value(TOGGLE, "0"));
        assertNull(ControlWriteDebug.value(TOGGLE, "maybe"));
        assertEquals(2.5, ControlWriteDebug.value(SLIDER, "2.5"));
        assertNull(ControlWriteDebug.value(SLIDER, "lots"));
        assertEquals("b", ControlWriteDebug.value(CHOICE, "b"));
        assertEquals("anything", ControlWriteDebug.value(null, "anything"));
    }

    @Test
    void aValueGoesOnTheWireAsItsKind() {
        assertEquals(new ControlSettingPayload.Value.On(true), ControlWriteDebug.wire(true));
        assertEquals(new ControlSettingPayload.Value.Number(2.5), ControlWriteDebug.wire(2.5));
        assertEquals(new ControlSettingPayload.Value.Option("b"), ControlWriteDebug.wire("b"));
    }

    @Test
    void theGateThatStoppedAWriteIsNamedByItsPlaceInTheList() {
        int gates = ControlReach.GATES.size();
        assertEquals("stopped at gate 4 of " + gates + ": " + ControlReach.GATES.get(3),
                ControlWriteDebug.gateLine(3, ControlReach.GATES.get(3)));
        assertEquals("every gate of " + gates + " passed", ControlWriteDebug.gateLine(gates, "reached"));
    }
}
