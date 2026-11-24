package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.dust.SensorPulse;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class EchoWordsTest {
    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(EchoWordsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    /** An echo that names its cloud's dust says so after its strength, "~ strong echo, Ice" (n1124b-echo-small-choices). */
    @Test
    void anEchoThatNamesADustSaysIt() throws Exception {
        JsonObject lang = lang();
        Component ice = Component.literal("Ice");
        TranslatableContents named = (TranslatableContents) EchoWords.label(SensorPulse.Strength.STRONG, ice).getContents();
        assertEquals(EchoWords.NAMED, named.getKey());
        assertEquals("hud.void_reclaimer.sensor.echo.strong", ((TranslatableContents) ((Component) named.getArgs()[0]).getContents()).getKey());
        assertArrayEquals(new Object[] {ice}, new Object[] {named.getArgs()[1]});
        assertEquals("%s, %s", lang.get(EchoWords.NAMED).getAsString());
    }

    /** One that names none keeps the strength's words alone, and every strength with an echo has its words. */
    @Test
    void anEchoWithNoKindKeepsItsStrengthAlone() throws Exception {
        JsonObject lang = lang();
        for (SensorPulse.Strength strength : SensorPulse.Strength.values()) {
            TranslatableContents words = (TranslatableContents) EchoWords.label(strength, null).getContents();
            assertEquals(EchoWords.key(strength), words.getKey());
            assertTrue(lang.has(words.getKey()), "no words for " + strength);
        }
    }
}
