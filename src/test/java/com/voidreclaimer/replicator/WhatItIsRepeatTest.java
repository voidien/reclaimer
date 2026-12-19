package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The detail box's description under the line saying what a block is leaves out the opening it repeats of that line (the owner's "Build it" on
 * n1219b-idea-detail-box-repeat; {@link WhatItIs#unrepeated}), and never a word that line doesn't say.
 */
class WhatItIsRepeatTest {
    private static final String WHAT = "replicator.void_reclaimer.what_it_is.";
    private static final String DESCRIPTION = "replicator.void_reclaimer.description.";

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(WhatItIsRepeatTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void aRepeatedOpeningSentenceGoes() {
        assertEquals("Six plates make three.", WhatItIs.unrepeated("A steel door two blocks tall, with a window.",
                "A steel door two blocks tall, with a window. Six plates make three."));
    }

    @Test
    void aRepeatedOpeningClauseGoesAndWhatIsLeftStartsWithACapital() {
        assertEquals("Built in open space or aboard a vessel. Put it on one edge.",
                WhatItIs.unrepeated("The heart of a Repair Bay. Put it on one edge of a box.",
                        "The heart of a Repair Bay, built in open space or aboard a vessel. Put it on one edge."));
    }

    @Test
    void aClauseStaysWhenLeavingItOutWouldStartTheSentenceWithAJoinOrLeaveAScrap() {
        assertEquals("It keeps you from drifting far away, and holding R recalls you to it.",
                WhatItIs.unrepeated("A block you can clip onto: it keeps you from drifting far away.",
                        "A block you can clip onto. It keeps you from drifting far away, and holding R recalls you to it."));
        assertEquals("Everything connected becomes one floating station, named after the core.",
                WhatItIs.unrepeated("The heart of a station: build it in and sneak-use it, and everything connected becomes one floating station.",
                        "Build it in and sneak-use it: everything connected becomes one floating station, named after the core."));
    }

    @Test
    void aDescriptionThatRepeatsNothingIsKeptWordForWordAndOneThatSaysNothingMoreIsEmpty() {
        String description = "Turns sunlight into Forge Energy. Eight to a batch.";
        assertEquals(description, WhatItIs.unrepeated("A dish that catches the swarm's light.", description));
        assertEquals("", WhatItIs.unrepeated("Takes Forge Energy from the swarm, shared among every dish.", "Takes Forge Energy from the swarm."));
    }

    /** Over every block of the generated English file: what is left is the description's own end, so only an opening goes. */
    @Test
    void everyBlockKeepsTheEndOfItsDescriptionAndTheRepairBayLosesItsRepeat() throws Exception {
        JsonObject lang = lang();
        int cut = 0;
        for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
            if (!entry.getKey().startsWith(WHAT) || !lang.has(DESCRIPTION + entry.getKey().substring(WHAT.length()))) {
                continue;
            }
            String description = lang.get(DESCRIPTION + entry.getKey().substring(WHAT.length())).getAsString().strip();
            String left = WhatItIs.unrepeated(entry.getValue().getAsString(), description);
            assertTrue(left.isEmpty() || description.toLowerCase().endsWith(left.toLowerCase()), entry.getKey() + " kept " + left);
            if (!left.equals(description)) {
                cut++;
            }
        }
        assertTrue(cut >= 10, "only " + cut + " descriptions lost a repeat");
        String bay = WhatItIs.unrepeated(lang.get(WHAT + "repair_bay").getAsString(), lang.get(DESCRIPTION + "repair_bay").getAsString());
        assertTrue(bay.startsWith("Built in open space or aboard a vessel."), "the Repair Bay's box reads " + bay);
    }
}
