package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.link.UplinkLamp;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/** How a Crew pack's lamp and aerial stand for each thing its lamp shows, and that its two models have the bones for it. */
class UplinkPoseTest {
    @Test
    void theLampIsDarkWithNothingInReachLitWithSomethingAndBlinksWhileLinked() {
        int lit = 0;
        for (int tick = 0; tick < 2 * UplinkPose.BLINK_TICKS; tick++) {
            assertTrue(UplinkPose.dark(UplinkLamp.DARK, tick));
            assertFalse(UplinkPose.dark(UplinkLamp.LIT, tick));
            lit += UplinkPose.dark(UplinkLamp.LINKED, tick) ? 0 : 1;
        }
        assertEquals(2 * UplinkPose.BLINK_LIT_TICKS, lit, "the ticks a blinking lamp is lit in two blinks");
    }

    @Test
    void theAerialTurnsOnlyWhileLinkedAndGoesRoundWithoutAJump() {
        assertTrue(UplinkPose.turns(UplinkLamp.LINKED));
        assertFalse(UplinkPose.turns(UplinkLamp.LIT) || UplinkPose.turns(UplinkLamp.DARK));
        assertEquals(UplinkPose.TURN, UplinkPose.angle(1_000_001.0) - UplinkPose.angle(1_000_000.0), 0.001f);
        assertEquals(UplinkPose.angle(7.5), UplinkPose.angle(7.5 + 360.0 / UplinkPose.TURN), 0.001f);
    }

    /** Drawn alone, the aerial brings nothing else along, a second top bone of an addon's model least of all, and every bone is put back. */
    @Test
    void theAerialAloneHidesAllButItselfAndPutsThemBack() {
        GeoBone root = bone(null, "root");
        GeoBone beside = bone(root, "case");
        bone(beside, "hinge");
        GeoBone mast = bone(root, "mast");
        GeoBone ring = bone(mast, UplinkPose.RING);
        GeoBone inRing = bone(ring, "spoke");
        GeoBone second = bone(null, "second");
        BakedGeoModel model = new BakedGeoModel(List.of(root, second), null);
        try (UplinkPose.Moved ignored = UplinkPose.only(model, ring)) {
            assertEquals(Set.of(ring, inRing), drawn(model.topLevelBones()));
        }
        assertEquals(7, drawn(model.topLevelBones()).size(), "a bone stayed hidden");
    }

    private static GeoBone bone(GeoBone parent, String name) {
        GeoBone bone = new GeoBone(parent, name, false, null, false, false);
        if (parent != null) {
            parent.getChildBones().add(bone);
        }
        return bone;
    }

    /** The bones whose own cubes are drawn, as GeckoLib walks them. */
    private static Set<GeoBone> drawn(List<GeoBone> bones) {
        Set<GeoBone> drawn = new HashSet<>();
        for (GeoBone bone : bones) {
            if (!bone.isHidden()) {
                drawn.add(bone);
            }
            if (!bone.isHidingChildren()) {
                drawn.addAll(drawn(bone.getChildBones()));
            }
        }
        return drawn;
    }

    @Test
    void bothModelsHaveTheShutterAndTheAerial() throws Exception {
        for (String model : new String[] {"crew_pack", "crew_pack_mk2"}) {
            Set<String> bones = new HashSet<>();
            JsonObject geo = JsonParser.parseString(Files.readString(root().resolve("src/main/resources/assets/void_reclaimer/geo/section/" + model + ".geo.json"))).getAsJsonObject();
            for (JsonElement bone : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                bones.add(bone.getAsJsonObject().get("name").getAsString());
            }
            assertTrue(bones.contains(UplinkPose.LID) && bones.contains(UplinkPose.RING), model + " has only " + bones);
        }
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
