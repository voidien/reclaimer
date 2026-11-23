package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.body.ModuleKind;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The mark in an empty mount on the Body tab ({@code BodyPanel.kindMark}): every kind has one, short enough for the slot, and no two alike. */
class MountMarksTest {
    @Test
    void everyKindHasAShortMarkOfItsOwn() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(MountMarksTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        Map<String, ModuleKind> seen = new LinkedHashMap<>();
        for (ModuleKind kind : ModuleKind.values()) {
            String key = "body.void_reclaimer.kind." + kind.getSerializedName() + ".mark";
            assertNotNull(lang.get(key), "no lang line " + key);
            String mark = lang.get(key).getAsString();
            assertTrue(!mark.isBlank() && mark.length() <= 2, kind + "'s mark \"" + mark + "\" is not one or two letters: the slot is 16 px wide");
            ModuleKind other = seen.put(mark, kind);
            assertEquals(null, other, kind + " and " + other + " share the mark \"" + mark + "\"");
        }
    }
}
