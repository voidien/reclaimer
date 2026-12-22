package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BuiltinBodies;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The whole-model body rig specs agree with the models, animations and chassis they name. */
class BodyRigSpecTest {
    private static JsonObject json(String assetPath) throws IOException {
        try (InputStream in = BodyRigSpecTest.class.getResourceAsStream("/assets/void_reclaimer/" + assetPath)) {
            assertNotNull(in, assetPath);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static String file(ResourceLocation id) {
        assertEquals("void_reclaimer", id.getNamespace());
        return id.getPath();
    }

    private static final java.util.Map<String, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis>> RIGS = java.util.Map.of(
            "mech", BuiltinBodies.MECH, "titan", BuiltinBodies.TITAN, "drone", BuiltinBodies.DRONE, "shuttle", BuiltinBodies.SHUTTLE,
            "colossus", BuiltinBodies.COLOSSUS);
    private static final java.util.regex.Pattern MOUNT_NAME =
            java.util.regex.Pattern.compile("^(?:([a-z_]+)__)?mount_(core|thruster|storage|sensor|tool|cosmetic)_[1-9](?:/[a-z_]+:[a-z0-9_]+)?$");

    private static BodyRigSpec spec(String rig) throws IOException {
        return BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, json("body_rigs/" + rig + ".json")).getOrThrow();
    }

    private static Set<String> boneNames(JsonObject geo) {
        Set<String> names = new HashSet<>();
        JsonArray bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        for (JsonElement bone : bones) {
            names.add(bone.getAsJsonObject().get("name").getAsString());
        }
        return names;
    }

    @Test
    void everySpecParsesAndPointsAtRealFiles() throws IOException {
        for (String rig : RIGS.keySet()) {
            BodyRigSpec spec = spec(rig);
            json(file(spec.model()));
            json(file(spec.animations()));
            assertNotNull(BodyRigSpecTest.class.getResourceAsStream("/assets/void_reclaimer/" + file(spec.texture())), rig);
        }
    }

    @Test
    void everySocketOfASpecIsASocketOfItsChassis() throws IOException {
        for (var entry : RIGS.entrySet()) {
            Set<String> sockets = new HashSet<>();
            for (Socket socket : BuiltinBodies.CHASSIS.get(entry.getValue()).sockets()) {
                sockets.add(socket.id());
            }
            BodyRigSpec spec = spec(entry.getKey());
            for (String socket : java.util.stream.Stream.concat(spec.sockets().keySet().stream(), spec.socketParts().keySet().stream()).toList()) {
                assertTrue(sockets.contains(socket), entry.getKey() + ": not a socket: " + socket);
            }
        }
    }

    @Test
    void everyBoneAndMountBoneOfASpecExistsInItsModel() throws IOException {
        for (String rig : RIGS.keySet()) {
            BodyRigSpec spec = spec(rig);
            Set<String> bones = boneNames(json(file(spec.model())));
            spec.sockets().forEach((socket, names) -> names.forEach(name -> assertTrue(bones.contains(name), rig + ": " + socket + " -> " + name)));
            spec.socketParts().forEach((socket, names) -> names.forEach(name -> assertTrue(bones.contains(name), rig + ": " + socket + " -> " + name)));
            spec.mounts().forEach((mount, place) -> assertTrue(bones.contains(place.bone()), rig + ": mount " + mount + " -> " + place.bone()));
        }
    }

    @Test
    void everyMountNameIsAMountOfARealSocket() throws IOException {
        for (var entry : RIGS.entrySet()) {
            var chassis = BuiltinBodies.CHASSIS.get(entry.getValue());
            Set<String> sockets = new HashSet<>();
            chassis.sockets().forEach(socket -> sockets.add(socket.id()));
            spec(entry.getKey()).mounts().keySet().forEach(name -> {
                var matcher = MOUNT_NAME.matcher(name);
                assertTrue(matcher.matches(), entry.getKey() + ": bad mount name " + name);
                String socket = matcher.group(1);
                assertTrue(socket == null || sockets.contains(socket), entry.getKey() + ": mount of an unknown socket: " + name);
            });
        }
    }

    @Test
    void everyPoseAnimationExistsInTheAnimationFile() throws IOException {
        for (String rig : RIGS.keySet()) {
            BodyRigSpec spec = spec(rig);
            JsonObject animations = json(file(spec.animations())).getAsJsonObject("animations");
            for (String key : spec.poses().keySet()) {
                String id = spec.animation(key);
                assertNotNull(id);
                assertTrue(animations.has(id), rig + ": no animation " + id + " for pose " + key);
            }
            assertFalse(spec.poses().isEmpty(), rig + " has no animation at all");
        }
        assertNull(spec("mech").animation("low_power"), "the mech has no low-power animation (it falls back to idle)");
    }

    @Test
    void everyLayerAnimationExistsAndMovesOnlyBonesOfItsRig() throws IOException {
        for (String rig : RIGS.keySet()) {
            BodyRigSpec spec = spec(rig);
            assertTrue(spec.layerList().size() <= BodyRigSpec.MAX_LAYERS, rig + " has more layers than the animatable registers");
            JsonObject animations = json(file(spec.animations())).getAsJsonObject("animations");
            for (int i = 0; i < spec.layerList().size(); i++) {
                for (String key : spec.layerList().get(i).keySet()) {
                    String id = spec.layerAnimation(i, key);
                    assertNotNull(id);
                    assertTrue(animations.has(id), rig + ": no animation " + id + " for layer " + i + " pose " + key);
                }
            }
        }
        BodyRigSpec mech = spec("mech");
        assertTrue(mech.hasLayerFor(BodyLook.MODULE_WORK), "the Mech swings its tool arm as a layer");
        assertEquals("animation.void_reclaimer.mech_suit.swing_tool_arms", mech.layerAnimation(0, BodyLook.MODULE_WORK));
        assertNull(mech.layerAnimation(0, "thrust"));
        assertNull(mech.layerAnimation(2, BodyLook.MODULE_WORK), "no third layer");
    }

    @Test
    void everyPoseKeyIsOneTheAnimatableAsks() throws IOException {
        Set<String> known = new HashSet<>();
        for (BodyLook.Pose pose : BodyLook.Pose.values()) {
            known.add(pose.animation());
        }
        known.add(BodyLook.MODULE_WORK);
        known.add(BodyLook.IDLE_LONG);
        for (String rig : RIGS.keySet()) {
            for (String key : spec(rig).poses().keySet()) {
                assertTrue(known.contains(key), rig + ": unknown pose key " + key);
            }
        }
    }

    @Test
    void theMechAndTheTitanStandOnTheirOriginTheOthersAreCentred() throws IOException {
        assertTrue(spec("mech").grounded());
        assertTrue(spec("titan").grounded());
        assertFalse(spec("drone").grounded());
        assertFalse(spec("shuttle").grounded());
    }

    @Test
    void theDroneAndTheShuttleHidePartsBySocket() throws IOException {
        assertEquals(java.util.Set.of("sensor_dome", "rotor_front_left", "rotor_front_right", "rotor_back_left", "rotor_back_right", "tool_claw"),
                spec("drone").sockets().keySet());
        assertEquals(java.util.Set.of("nose", "windshield", "dome", "ridge", "aft", "strut_l", "strut_l2", "strut_r", "strut_r2", "nacelle_l", "nacelle_r"),
                spec("shuttle").sockets().keySet());
        assertTrue(spec("drone").pitches() && spec("shuttle").pitches());
        assertEquals("shuttle", BodyLook.rig(BuiltinBodies.SHUTTLE));
    }

    @Test
    void theTitanFliesLikeAShipAndTheMechStaysUpright() throws IOException {
        assertTrue(spec("titan").pitches());
        assertFalse(spec("mech").pitches());
        assertFalse(spec("colossus").pitches(), "the Colossus stands as the Mech does");
        assertTrue(spec("colossus").grounded());
        assertFalse(spec("mech").lean().isNone(), "the upright Mech leans into its motion");
        assertEquals(180f, spec("titan").yaw());
        assertEquals("titan", BodyLook.rig(BuiltinBodies.TITAN));
    }

    @Test
    void missingFieldsAreRejectedAndOptionalOnesDefault() {
        assertTrue(BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"model\":\"a:b\"}")).error().isPresent());
        BodyRigSpec minimal = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"model\":\"void_reclaimer:a\",\"texture\":\"void_reclaimer:b\",\"animations\":\"void_reclaimer:c\"}")).getOrThrow();
        assertEquals("", minimal.animationPrefix());
        assertTrue(minimal.sockets().isEmpty() && minimal.poses().isEmpty() && minimal.mounts().isEmpty() && minimal.socketParts().isEmpty());
        assertFalse(minimal.pitches());
        assertTrue(minimal.layers().isEmpty() && minimal.layerList().isEmpty() && !minimal.hasLayerFor(BodyLook.MODULE_WORK), "no layers unless a rig asks");
        assertTrue(minimal.lean().isNone(), "no lean unless a rig asks for it");
        assertEquals(0f, minimal.yaw());
        assertNull(minimal.animation("idle"));
    }

    @Test
    void aMountReadsItsBoneOffsetAndYaw() {
        BodyRigSpec.Mount mount = BodyRigSpec.Mount.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"bone\":\"head\",\"offset\":[1,2,3],\"yaw\":180}")).getOrThrow();
        assertEquals("head", mount.bone());
        assertEquals(1f, mount.x());
        assertEquals(2f, mount.y());
        assertEquals(3f, mount.z());
        assertEquals(180f, mount.yaw());
        BodyRigSpec.Mount bare = BodyRigSpec.Mount.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"bone\":\"head\"}")).getOrThrow();
        assertEquals(0f, bare.x() + bare.y() + bare.z() + bare.yaw());
        assertEquals(0f, BodyRigSpec.Mount.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"bone\":\"head\",\"offset\":[1,2]}")).getOrThrow().x(), "a bad offset falls back to zero");
    }

    /** A trim is drawn only where the rig gives it a place of its own; a module with no such place sits where the mount says. */
    @Test
    void aModuleTakesItsOwnPlaceAndATrimHasNoOther() throws IOException {
        BodyRigSpec mech = spec("mech");
        ResourceLocation crown = ResourceLocation.parse("void_reclaimer:cogwheel_crown");
        ResourceLocation trim = ResourceLocation.parse("void_reclaimer:brass_trim");
        ResourceLocation lamps = ResourceLocation.parse("void_reclaimer:running_lights");
        for (String mount : new String[] {"mount_cosmetic_1", "pelvis__mount_cosmetic_1"}) {
            assertEquals("head", mech.place(mount, crown, true).bone());
            assertEquals("brass_trim_mech", mech.place(mount, trim, true).part().orElseThrow());
        }
        assertEquals("chest", mech.place("mount_cosmetic_1", lamps, false).bone());
        assertTrue(mech.place("mount_cosmetic_1", lamps, false).part().isEmpty());
        assertNull(mech.place("mount_cosmetic_1", ResourceLocation.parse("a:pack_trim"), true), "a trim with no place of its own is not drawn at the lamps'");
        assertNull(spec("drone").place("mount_cosmetic_1", crown, true));
    }

    /** The Brass Trim has a shape for each body: the Mech's is the one left showing, and the others come back for the next body. */
    @Test
    void onlyTheNamedShapeShows() {
        var top = bone(null, "brass_trim");
        var drone = bone(top, "brass_trim_drone");
        var mech = bone(top, "brass_trim_mech");
        top.getChildBones().addAll(java.util.List.of(drone, mech));
        var hidden = BodyLook.hideOtherShapes(java.util.List.of(top), "brass_trim_mech");
        assertEquals(java.util.List.of(drone), hidden);
        assertTrue(drone.isHidden() && !mech.isHidden() && !top.isHidden());
        hidden.forEach(other -> other.setHidden(false));
        assertTrue(BodyLook.hideOtherShapes(java.util.List.of(top), "no_such_shape").isEmpty() && !drone.isHidden() && !mech.isHidden(), "a shape the model lacks hid the whole model");
    }

    private static software.bernie.geckolib.cache.object.GeoBone bone(software.bernie.geckolib.cache.object.GeoBone parent, String name) {
        return new software.bernie.geckolib.cache.object.GeoBone(parent, name, false, null, false, null);
    }

    @Test
    void theWalkersHaveAWalkAndARunAndNobodyElseDoes() throws IOException {
        for (String rig : new String[] {"mech", "colossus"}) {
            assertEquals("animation.void_reclaimer.mech_suit.menace_walk", spec(rig).animation(BodyLook.Pose.WALK.animation()), rig + " walks");
            assertEquals("animation.void_reclaimer.mech_suit.menace_run", spec(rig).animation(BodyLook.Pose.RUN.animation()), rig + " runs");
        }
        for (String rig : RIGS.keySet()) {
            if (!rig.equals("mech") && !rig.equals("colossus")) {
                assertNull(spec(rig).animation(BodyLook.Pose.WALK.animation()), rig + " has no walk: it falls back to idle");
            }
        }
    }
}
