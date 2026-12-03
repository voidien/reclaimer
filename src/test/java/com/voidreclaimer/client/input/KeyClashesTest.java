package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.junit.jupiter.api.Test;

class KeyClashesTest {
    private static KeyClashes.Bound key(String name, net.neoforged.neoforge.client.settings.IKeyConflictContext context, String modifier,
            String key, boolean onDefault) {
        return new KeyClashes.Bound(name, context, modifier, key, onDefault, true);
    }

    @Test
    void theHelmsAndTheBodysKeysNeverClash() {
        assertFalse(KeyClashes.clash(key("roll_left", SeatKeyContext.HELM, "NONE", "Q", false),
                key("fly_roll_left", SeatKeyContext.BODY, "NONE", "Q", false)), "Q rolls the ship at a Helm and the body away from it");
    }

    @Test
    void aKeyInTheGameClashesWithEitherSeat() {
        assertTrue(KeyClashes.clash(key("dampener", KeyConflictContext.IN_GAME, "NONE", "Z", false),
                key("rcs", SeatKeyContext.HELM, "NONE", "Z", true)));
        assertTrue(KeyClashes.clash(key("rcs", SeatKeyContext.BODY, "NONE", "Z", true),
                key("dampener", KeyConflictContext.IN_GAME, "NONE", "Z", false)), "either way round");
        assertTrue(KeyClashes.clash(key("any", KeyConflictContext.UNIVERSAL, "NONE", "Z", false),
                key("helm", SeatKeyContext.HELM, "NONE", "Z", true)));
    }

    @Test
    void aScreensKeyAndAGameKeyNeverFireTogether() {
        assertFalse(KeyClashes.clash(key("replicate", KeyConflictContext.GUI, "NONE", "ENTER", false),
                key("leave", KeyConflictContext.IN_GAME, "NONE", "ENTER", false)));
    }

    @Test
    void aModifierMakesItAnotherKey() {
        assertFalse(KeyClashes.clash(key("terminal", KeyConflictContext.IN_GAME, "NONE", "K", false),
                key("prospector", KeyConflictContext.IN_GAME, "SHIFT", "K", false)));
    }

    @Test
    void unboundKeysNeverClash() {
        assertFalse(KeyClashes.clash(key("a", KeyConflictContext.IN_GAME, "NONE", null, false),
                key("b", KeyConflictContext.IN_GAME, "NONE", null, false)));
    }

    @Test
    void sharesOfTheShippedDefaultsAreLeftOutButNotAnotherModsOrAChangedOne() {
        KeyClashes.Bound roll = key("fly_roll_right", SeatKeyContext.BODY, "NONE", "E", true);
        KeyClashes.Bound inventory = new KeyClashes.Bound("key.inventory", KeyConflictContext.UNIVERSAL, "NONE", "E", true, true);
        assertFalse(KeyClashes.clash(roll, inventory), "meant, and listed with why in KeyDefaultsTest");
        KeyClashes.Bound otherMod = new KeyClashes.Bound("key.other.thing", KeyConflictContext.UNIVERSAL, "NONE", "E", true, false);
        assertTrue(KeyClashes.clash(roll, otherMod), "another mod's default was never checked against ours");
        KeyClashes.Bound moved = new KeyClashes.Bound("key.inventory", KeyConflictContext.UNIVERSAL, "NONE", "E", false, true);
        assertTrue(KeyClashes.clash(roll, moved), "a key the player bound there");
    }

    @Test
    void eachClashingKeyNamesTheOthers() {
        Map<String, List<String>> clashes = KeyClashes.of(List.of(key("a", KeyConflictContext.IN_GAME, "NONE", "J", false),
                key("b", KeyConflictContext.IN_GAME, "NONE", "J", false), key("c", KeyConflictContext.IN_GAME, "NONE", "J", true),
                key("d", KeyConflictContext.IN_GAME, "NONE", "H", false)));
        assertEquals(List.of("b", "c"), clashes.get("a"));
        assertEquals(List.of("a", "c"), clashes.get("b"));
        assertEquals(List.of("a", "b"), clashes.get("c"));
        assertFalse(clashes.containsKey("d"));
    }

    @Test
    void theTagSaysWhereASeatKeyActs() {
        assertEquals("helm", KeyClashes.where(SeatKeyContext.HELM));
        assertEquals("body", KeyClashes.where(SeatKeyContext.BODY));
        assertEquals("", KeyClashes.where(KeyConflictContext.IN_GAME));
    }
}
