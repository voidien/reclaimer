package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** The portal flyer scene's chat line runs {@code /vrclient flyroll 30} on a click (n1218h-idea-pflyer-click). */
class PortalFlyerChatTest {
    /** Each piece of the component that has its own click, with its text. */
    private static List<String> clicks(Component said) {
        List<String> found = new ArrayList<>();
        said.visit((style, text) -> {
            ClickEvent click = style.getClickEvent();
            if (click != null) {
                found.add(text + " -> " + click.getAction().getSerializedName() + " " + click.getValue());
            }
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return found;
    }

    @Test
    void theFlyrollInTheLineRunsOnAClickAndTheTextReadsTheSame() {
        String line = "The ship drifts in 3 s. Roll your own view: " + PortalFlyerScene.FLYROLL + ". Who would cross: /void_reclaimer debug portal why.";
        Component said = PortalFlyerScene.chat(line);
        assertEquals(line, said.getString());
        assertEquals(List.of("/vrclient flyroll 30 -> run_command /vrclient flyroll 30"), clicks(said));
    }

    @Test
    void aLineWithNoFlyrollHasNoClick() {
        Component said = PortalFlyerScene.chat("Thrusters on, inertial dampener off (your flight settings).");
        assertEquals(List.of(), clicks(said));
        assertNull(said.getStyle().getClickEvent());
    }
}
