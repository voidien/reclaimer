package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Cosmetics;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Which rig a body gets: by its chassis's own id, whoever's it is, then by the tier of its own core. */
class BodyRigsTest {
    private static final ResourceLocation PLAIN = VoidReclaimer.id("plain");
    private static final ResourceLocation CLEAN = VoidReclaimer.id("clean");
    private static final ResourceLocation LATE = VoidReclaimer.id("late");

    private static final String PAINTED = ",\"paint\":\"a:p.png\"}";

    private static String json(String looks) {
        return "{\"model\":\"a:m\",\"texture\":\"a:t\",\"animations\":\"a:n\",\"scale\":0.5,\"pitches\":true,\"looks\":" + looks + "}";
    }

    private static BodyRigSpec spec(String looks) {
        return BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json(looks))).getOrThrow();
    }

    private static final Map<ResourceLocation, BodyRigSpec> SPECS = Map.of(
            PLAIN, spec("[{\"min_core_tier\":4,\"rig\":\"late\"},{\"min_core_tier\":2,\"rig\":\"clean\"},{\"min_core_tier\":3,\"rig\":\"gone\"}]"),
            CLEAN, spec("[{\"min_core_tier\":1,\"rig\":\"late\"}]"),
            LATE, spec("[]"));

    @AfterEach
    void noSpecsLoaded() {
        load(Map.of());
    }

    @Test
    void theLookGoesByTheHighestTierTheCoreReaches() {
        assertEquals(PLAIN, BodyRigs.look(PLAIN, 0, SPECS::get).id(), "no core");
        assertEquals(PLAIN, BodyRigs.look(PLAIN, 1, SPECS::get).id());
        assertEquals(CLEAN, BodyRigs.look(PLAIN, 2, SPECS::get).id(), "from that tier on, and a look's own looks are not followed");
        assertEquals(CLEAN, BodyRigs.look(PLAIN, 3, SPECS::get).id(), "a look whose rig is not there is passed over");
        assertEquals(LATE, BodyRigs.look(PLAIN, 4, SPECS::get).id());
        assertEquals(LATE, BodyRigs.look(PLAIN, 9, SPECS::get).id());
        assertEquals(SPECS.get(LATE), BodyRigs.look(PLAIN, 9, SPECS::get).spec(), "with its own spec");
    }

    @Test
    void aComposedRigHasNoSpecAndNoLooks() {
        BodyRigs.Rig freighter = BodyRigs.look(VoidReclaimer.id("freighter"), 4, SPECS::get);
        assertNull(freighter.spec());
        assertEquals(VoidReclaimer.id("geo/body/freighter.geo.json"), freighter.model());
        assertEquals(VoidReclaimer.id("animations/body/freighter.animation.json"), freighter.animations());
        assertEquals(1f, freighter.scale());
        assertTrue(freighter.pitches());
        assertEquals(2.7, freighter.originHeight(5.4, 3.0), 1e-6, "its middle");
        BodyRigs.Rig mech = new BodyRigs.Rig(VoidReclaimer.id("mech"), null);
        assertFalse(mech.pitches());
        assertEquals(15.0 / 16.0 * 1.2, mech.originHeight(2.16, 1.2), 1e-6, "its pelvis");
    }

    @Test
    void aWholeModelRigAnswersFromItsSpec() {
        BodyRigs.Rig rig = new BodyRigs.Rig(LATE, SPECS.get(LATE));
        assertEquals("a:m a:n", rig.model() + " " + rig.animations());
        assertEquals(0.5f, rig.scale());
        assertTrue(rig.pitches());
    }

    /** Loads rig files as the game does, from file ids to their text. */
    private static void load(Map<ResourceLocation, String> files) {
        ResourceManager resources = (ResourceManager) Proxy.newProxyInstance(BodyRigsTest.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (proxy, method, args) -> {
            if (method.getName().equals("getResource")) {
                return java.util.Optional.ofNullable(files.get((ResourceLocation) args[0])).map(text -> new Resource(null, () -> new ByteArrayInputStream(new byte[0])));
            }
            assertEquals("listResources", method.getName());
            Map<ResourceLocation, Resource> found = new HashMap<>();
            files.forEach((id, text) -> {
                @SuppressWarnings("unchecked")
                Predicate<ResourceLocation> wanted = (Predicate<ResourceLocation>) args[1];
                if (id.getPath().startsWith(args[0] + "/") && wanted.test(id)) {
                    found.put(id, new Resource(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))));
                }
            });
            return found;
        });
        BodyRigSpec.Loader.INSTANCE.onResourceManagerReload(resources);
    }

    /** A colour goes on one way only: into the paint layer, else over the whole model, else (a composed body) nowhere, its casings standing in. */
    @Test
    void aColourWashesOnlyAWholeModelWithNoPaintLayer() {
        String plain = json("[]");
        BodyRigSpec painted = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(plain.substring(0, plain.length() - 1) + PAINTED)).getOrThrow();
        assertEquals(0xFF6B6B, new BodyRigs.Rig(LATE, SPECS.get(LATE)).wash(0xFF6B6B));
        assertEquals(Cosmetics.NO_TINT, new BodyRigs.Rig(LATE, painted).wash(0xFF6B6B), "the layer takes it");
        assertEquals(Cosmetics.NO_TINT, new BodyRigs.Rig(LATE, null).wash(0xFF6B6B));
        assertTrue(new BodyRigs.Rig(LATE, null).casings());
        assertFalse(new BodyRigs.Rig(LATE, painted).casings());
    }

    @Test
    void aPaintLayerThatIsNotThereIsNoPaintLayer() {
        String plain = json("[]");
        String painted = plain.substring(0, plain.length() - 1) + PAINTED;
        ResourceLocation file = VoidReclaimer.id("body_rigs/late.json");
        ResourceLocation layer = ResourceLocation.parse("a:p.png");
        load(Map.of(file, painted, layer, ""));
        assertEquals(java.util.Optional.of(layer), BodyRigSpec.Loader.get(LATE).paint());
        load(Map.of(file, painted));
        assertEquals(java.util.Optional.empty(), BodyRigSpec.Loader.get(LATE).paint(), "so its colour still shows, over the whole model");
        assertEquals(0.5f, BodyRigSpec.Loader.get(LATE).scale(), "all else as written");
    }

    @Test
    void aRigIsLoadedUnderItsFilesOwnNamespace() {
        ResourceLocation theirs = ResourceLocation.fromNamespaceAndPath("addon", "drone");
        load(Map.of(theirs.withPath("body_rigs/drone.json"), json("[]"),
                VoidReclaimer.id("body_rigs/drone.json"), json("[{\"min_core_tier\":2,\"rig\":\"addon:drone\"}]"),
                VoidReclaimer.id("body_rigs/sub/bad.json"), "{}"));
        assertNotNull(BodyRigSpec.Loader.get(theirs));
        assertTrue(BodyRigSpec.Loader.get(theirs).looks().isEmpty(), "an addon's drone is not ours");
        assertEquals(1, BodyRigSpec.Loader.get(VoidReclaimer.id("drone")).looks().size());
        assertNull(BodyRigSpec.Loader.get(VoidReclaimer.id("sub/bad")), "a file that can't be read is no rig");
    }
}
