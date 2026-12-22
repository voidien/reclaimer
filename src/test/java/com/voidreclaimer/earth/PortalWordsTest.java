package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.body.BuiltinBodies;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What the portal's words promise (portal-words): who stays in orbit, what goes down instead, and how big a frame to build. */
class PortalWordsTest {
    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    /** The words the owner asked for, and the rule behind them: every built-in body smaller than the Colossus does go down. */
    @Test
    void aBodyThatStaysInOrbitIsToldWhatGoesDown() throws IOException {
        assertEquals("This body is too big for the portal. Go down in a smaller one, or in a ship.",
                lang().get("message.void_reclaimer.portal.stays_in_orbit").getAsString());
        int colossus = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE).rank();
        assertTrue(BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE).staysInOrbit());
        BuiltinBodies.SIZE_CLASSES.forEach((key, size) -> assertTrue(size.rank() >= colossus || !size.staysInOrbit(), key.location() + " is smaller and stays too"));
    }

    /** A vessel does not carry a body too big for the portal down, so the line it gets as the vessel goes must not offer a way down aboard one. */
    @Test
    void aBodyItsVesselLeftIsNotSentDownAboardOne() throws IOException {
        String text = lang().get("message.void_reclaimer.ship_portal.left_behind").getAsString();
        assertTrue(text.contains("without you") && text.contains("too big"), text);
        assertFalse(text.contains("Go down") || text.contains(" in a "), text);
    }

    @Test
    void theFramesTextGivesTheLeastRingAndNamesNoBody() throws IOException {
        for (String key : List.of("replicator.void_reclaimer.description.portal_frame", "block.void_reclaimer.portal_frame.tooltip")) {
            String text = lang().get(key).getAsString();
            assertTrue(text.contains("at least " + PortalShape.MIN_WIDTH + " wide and " + PortalShape.MIN_HEIGHT + " high"), text);
            assertTrue(text.contains("bigger for a vessel"), text);
            assertFalse(text.contains("Frigate"), text);
        }
    }
}
