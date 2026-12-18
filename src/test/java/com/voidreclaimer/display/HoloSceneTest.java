package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ArTables;
import com.voidreclaimer.marks.display.Displays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The Holo Projector's scene (display-holo): its privacy rule, frame, capabilities, lifetime by boot, and the bytes it rides to clients. */
class HoloSceneTest {
    private static final ArLimits LIMITS = new ArLimits(8, 4096, 2, 20, 64);

    private static ArShape box() {
        return ArTables.shape(Map.of("kind", "box", "w", 2.0)).value();
    }

    private static ArGroup.Options options(Map<?, ?> table) {
        return ArTables.options(HoloScene.withoutOwnKeys(table)).value();
    }

    @Test
    void aLayerIsMadeOnlyPublicAndNeverTurnedPrivate() {
        assertEquals(HoloScene.PRIVATE_LAYER, HoloScene.privacy(false, null));
        assertEquals(HoloScene.PRIVATE_LAYER, HoloScene.privacy(false, Map.of("x", 1.0)));
        assertEquals(HoloScene.PRIVATE_LAYER, HoloScene.privacy(false, Map.of("public", false)));
        assertNull(HoloScene.privacy(false, Map.of("public", true)));
        // A layer already there was made public: a change that leaves it out keeps it so, one that says false is refused.
        assertNull(HoloScene.privacy(true, null));
        assertNull(HoloScene.privacy(true, Map.of("y", 2.0)));
        assertEquals(HoloScene.PRIVATE_LAYER, HoloScene.privacy(true, Map.of("public", false)));
        assertEquals(ArScene.BAD_GROUP, HoloScene.privacy(false, Map.of("public", "yes")));
    }

    @Test
    void theProjectorFrameAndPublicAreItsOwnKeysAndTheRestReadsAsTheWorldsOptions() {
        ArGroup.Options read = options(Map.of("frame", "projector", "public", true, "y", 1.5, "scale", 0.5));
        assertEquals(1.5, read.y());
        assertEquals(0.5, read.scale());
        assertNull(read.frame());
        assertNull(HoloScene.withoutOwnKeys(null));
    }

    @Test
    void itsCapabilitiesAreThreeDimensionsPublicInTheProjectorFrameAndTheDrawnKinds() {
        DisplayCapabilities capabilities = new HoloSceneTarget().capabilities();
        assertEquals(3, capabilities.dimensions());
        assertTrue(capabilities.isPublic());
        assertEquals(List.of("projector"), capabilities.frames());
        assertEquals(List.of("box", "sphere", "cylinder", "line", "arrow", "text", "feed"), capabilities.kinds());
        assertEquals(List.of(), capabilities.events());
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(capabilities, Map.of("frame", "world")));
        assertNull(Displays.unsupportedLayer(capabilities, Map.of("frame", "projector")));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(capabilities, Map.of("kind", "mesh")));
        // A camera feed is drawn, from the projector's own vessel only: the target asks that, not the capabilities (holo-feed-own-vessel).
        assertNull(Displays.unsupportedObject(capabilities, Map.of("kind", "feed", "camera", 1.0)));
        assertNull(Displays.unsupportedObject(capabilities, Map.of("kind", "text")));
    }

    @Test
    void eachComputerKeepsItsOwnLayersUnderTheLimitsAndANewBootStartsAfresh() {
        HoloScene scene = new HoloScene();
        assertNull(scene.setLayer(7, 1, "a", options(Map.of("public", true)), LIMITS));
        assertNull(scene.put(7, 1, "a", "box", box(), LIMITS));
        assertNull(scene.setLayer(8, 1, "a", options(Map.of("public", true)), LIMITS));
        assertNull(scene.setLayer(7, 1, "b", options(Map.of("public", true)), LIMITS));
        assertEquals(ArScene.TOO_MANY_GROUPS, scene.setLayer(7, 1, "c", options(Map.of("public", true)), LIMITS));
        assertEquals(ArScene.NO_SUCH_GROUP, scene.put(8, 1, "z", "box", box(), LIMITS));
        assertEquals(1, scene.layers().get(7).get("a").shapes().size());
        assertTrue(scene.layers().get(8).get("a").shapes().isEmpty());
        assertTrue(scene.hasLayer(7, 1, "a"));
        assertFalse(scene.hasLayer(7, 2, "a"));
        // Computer 7 rebooted: what it drew before is gone as it draws again.
        assertNull(scene.setLayer(7, 2, "fresh", options(Map.of("public", true)), LIMITS));
        assertEquals(List.of("fresh"), List.copyOf(scene.layers().get(7).keySet()));
        assertEquals(Map.of(7, 2L, 8, 1L), scene.boots());
        assertTrue(scene.clear(8));
        assertFalse(scene.layers().containsKey(8));
        assertNull(scene.removeLayer(7, 2, "fresh"));
        assertTrue(scene.isEmpty());
    }

    @Test
    void theScenesRideTheUpdateAsBytesAndReadBackTheSame() {
        HoloScene scene = new HoloScene();
        scene.setLayer(3, 0, "panel", options(Map.of("public", true, "y", 1.0, "yaw", 90.0, "shown", false)), LIMITS);
        scene.put(3, 0, "panel", "box", box(), LIMITS);
        scene.put(3, 0, "panel", "label", ArTables.shape(Map.of("kind", "text", "text", "HELLO")).value(), LIMITS);
        scene.setLayer(4, 0, "other", options(Map.of("public", true)), LIMITS);
        Map<Integer, Map<String, ArGroup>> read = HoloScene.decode(scene.encode());
        assertEquals(scene.layers(), read);
        assertFalse(read.get(3).get("panel").shown());
        assertEquals(Map.of(), HoloScene.decode(new HoloScene().encode()));
        assertEquals(Map.of(), HoloScene.decode(new byte[0]));
        assertEquals(Map.of(), HoloScene.decode(new byte[] {(byte) 99}));
    }

    /** A computer whose boot is {@code boot}, with {@code onTop} on its top side. */
    private static HoloSceneTarget.Computers computer(long boot, Object onTop) {
        return new HoloSceneTarget.Computers() {
            @Override
            public Map<String, Object> sides(net.minecraft.server.MinecraftServer server, int id) {
                return Map.of("top", onTop);
            }

            @Override
            public boolean sameBoot(int id, long taken) {
                return taken == boot;
            }
        };
    }

    @Test
    void aRebootedComputerNeitherReachesNorEditsWhatItsEarlierBootDrew() {
        Object projector = new Object();
        HoloSceneTarget.Computers rebooted = computer(2, projector);
        assertTrue(HoloSceneTarget.reaches(rebooted, null, 7, 2, projector));
        assertFalse(HoloSceneTarget.reaches(rebooted, null, 7, 1, projector), "the earlier boot's scene is kept");
        assertFalse(HoloSceneTarget.reaches(rebooted, null, 7, 2, new Object()), "a projector off its sides is reached");
        com.voidreclaimer.api.display.DisplayComputer old = new com.voidreclaimer.api.display.DisplayComputer(null, 7, null, 1, null,
                net.minecraft.core.BlockPos.ZERO);
        boolean[] changed = {false};
        assertEquals(com.voidreclaimer.marks.ProgramHud.STOPPED, HoloSceneTarget.edit(rebooted, old, "top", false, held -> {
            changed[0] = true;
            return null;
        }).apply());
        assertFalse(changed[0], "an edit of the earlier boot reached the projector");
    }

    @Test
    void aRebootedProgramsFirstCallLetsTheOldLayersGoAndSaysSoEvenWhenRefused() {
        HoloScene scene = new HoloScene();
        scene.setLayer(7, 1, "a", options(Map.of("public", true)), LIMITS);
        assertFalse(scene.takeDropped());
        assertEquals(ArScene.NO_SUCH_GROUP, scene.removeLayer(7, 2, "a"));
        assertTrue(scene.takeDropped(), "the old boot's layers went with no update to clients");
        assertFalse(scene.takeDropped());
        assertFalse(scene.layers().containsKey(7));
    }

    @Test
    void theRateForgetsTheLastSessionsTicksWhenTheServerStops() {
        HoloSceneTarget.stopped();
        assertTrue(HoloSceneTarget.allow(9, 144_000, 1));
        assertFalse(HoloSceneTarget.allow(9, 144_001, 1));
        // A new session counts from tick 0: a stamp from the last one must not hold the computer back.
        HoloSceneTarget.stopped();
        assertTrue(HoloSceneTarget.allow(9, 5, 1), "the last session's stamp blocked a new one");
        HoloSceneTarget.forgetIdle(40);
        assertEquals(0, HoloSceneTarget.remembered(), "an idle computer was kept");
        HoloSceneTarget.stopped();
    }

    @Test
    void aBatchGoesInWholeOrNotAtAllAndNamesTheFirstRefusedObject() {
        HoloScene scene = new HoloScene();
        scene.setLayer(7, 1, "a", options(Map.of("public", true)), LIMITS);
        scene.put(7, 1, "a", "kept", box(), LIMITS);
        var refused = scene.putAll(7, 1, "a", List.of(new com.voidreclaimer.marks.ar.ArEdits.Entry("b1", box(), ArScene.BAD_SHAPE),
                new com.voidreclaimer.marks.ar.ArEdits.Entry("b2", null, ArScene.BAD_SHAPE)), LIMITS);
        assertEquals(new com.voidreclaimer.api.display.DisplayTarget.Refusal(ArScene.BAD_SHAPE, "b2"), refused);
        assertEquals(java.util.Set.of("kept"), scene.layers().get(7).get("a").shapes().keySet(), "a refused batch left part of itself");
        assertNull(scene.putAll(7, 1, "a", List.of(new com.voidreclaimer.marks.ar.ArEdits.Entry("b1", box(), ArScene.BAD_SHAPE)), LIMITS));
        assertEquals(java.util.Set.of("kept", "b1"), scene.layers().get(7).get("a").shapes().keySet());
    }
}
