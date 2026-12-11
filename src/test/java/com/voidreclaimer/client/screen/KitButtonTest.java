package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class KitButtonTest {
    @Test
    void aButtonDrawsTheKitUnlessToldOtherwise() {
        assertTrue(KitButton.of(Component.literal("Done"), b -> { }, 0, 0, 98, 20).drawsKit());
    }

    @Test
    void aLecternButtonFollowsTheSwitchEveryFrame() {
        // vkit-lectern-buttons-switch: built once in vanilla's place, it asks again each frame, so a switch turned while open counts at once.
        AtomicBoolean kit = new AtomicBoolean(true);
        KitButton done = new KitButton(Button.builder(Component.literal("Done"), b -> { }).bounds(0, 0, 98, 20)).thin()
                .kitWhen(kit::get);
        assertTrue(done.drawsKit());
        kit.set(false);
        assertFalse(done.drawsKit());
        kit.set(true);
        assertTrue(done.drawsKit());
        assertTrue(done.isThin());
    }
}
