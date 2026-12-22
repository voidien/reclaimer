package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** A pack follows the look of the body it is on: salvaged on a salvaged Diver, clean on a clean one, from the rig's own file and with one item. */
class SectionLookTest {
    private static final String ASSETS = "/assets/void_reclaimer/";

    private static JsonElement json(String path) throws IOException {
        try (InputStream in = SectionLookTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static BodyRigSpec rig(String name) throws IOException {
        return BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, json("body_rigs/" + name + ".json")).getOrThrow();
    }

    private static boolean made(String name) {
        return SectionLookTest.class.getResource(ASSETS + "geo/section/" + name + ".geo.json") != null;
    }

    private static Set<String> bones(String name) throws IOException {
        Set<String> bones = new TreeSet<>();
        json("geo/section/" + name + ".geo.json").getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")
                .forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        bones.remove(name);
        return bones;
    }

    @Test
    void aSectionTakesTheRigsLookOnlyWhenItHasATwinInIt() {
        Set<String> made = Set.of("waker_pack", "waker_pack_clean", "sack");
        assertEquals("waker_pack_clean", BodyLook.sectionModel("waker_pack", Optional.of("_clean"), made::contains));
        assertEquals("sack", BodyLook.sectionModel("sack", Optional.of("_clean"), made::contains), "one with no clean model keeps its own");
        assertEquals("waker_pack", BodyLook.sectionModel("waker_pack", Optional.empty(), made::contains), "a rig that names no look");
    }

    /** The clean rig is the one the Diver has from a Core Mk II on, so the pack turns clean with the body and not before. */
    @Test
    void theRunnerIsSalvagedOnASalvagedDiverAndCleanFromACoreMkII() throws IOException {
        BodyRigSpec salvaged = rig("diver");
        assertEquals("runner_pack", BodyLook.sectionModel("runner_pack", salvaged.sectionPlaces().get("pack").look(), SectionLookTest::made));
        assertEquals(1, salvaged.looks().size(), "the Diver's looks");
        BodyRigSpec.Look clean = salvaged.looks().getFirst();
        assertEquals(2, clean.minCoreTier(), "the core tier the clean look starts at");
        assertEquals("runner_pack_mk2", BodyLook.sectionModel("runner_pack", rig(clean.rig().getPath()).sectionPlaces().get("pack").look(), SectionLookTest::made));
    }

    /** Code turns and hides a pack's bones by name, whichever look it has. */
    @Test
    void theCleanTwinHasTheSameBonesAndItsOwnSkins() throws IOException {
        assertEquals(bones("runner_pack"), bones("runner_pack_mk2"));
        assertTrue(bones("runner_pack").containsAll(Set.of("bot", "crate", "fan_l", "fan_r")), "the bones the bot is drawn from");
        for (String name : Set.of("runner_pack", "runner_pack_mk2")) {
            for (String skin : Set.of(name, name + "_accent")) {
                assertNotNull(SectionLookTest.class.getResource(ASSETS + "textures/entity/body/" + skin + ".png"), skin);
            }
        }
    }
}
