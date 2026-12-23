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
            "mech", BuiltinBodies.MECH, "drone", BuiltinBodies.DRONE, "drone_gyroscope_mk2", BuiltinBodies.DRONE,
            "diver", BuiltinBodies.DIVER, "diver_mk2", BuiltinBodies.DIVER, "colossus", BuiltinBodies.COLOSSUS, "knight_mk2", BuiltinBodies.MECH);
    private static final java.util.List<String> DIVERS = java.util.List.of("diver", "diver_mk2");

    /** Every rig the game has a file for. */
    private static java.util.List<String> everyRig() {
        return java.util.List.copyOf(RIGS.keySet());
    }

    private static final java.util.regex.Pattern MOUNT_NAME =
            java.util.regex.Pattern.compile("^(?:([a-z_]+)__)?mount_(core|thruster|storage|sensor|tool|cosmetic|utility)_[1-9](?:/[a-z_]+:[a-z0-9_]+)?$");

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
        for (String rig : everyRig()) {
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
            everySocketIsOneOf(entry.getKey(), sockets);
        }
    }

    private static void everySocketIsOneOf(String rig, Set<String> sockets) throws IOException {
        BodyRigSpec spec = spec(rig);
        for (String socket : java.util.stream.Stream.of(spec.sockets(), spec.socketParts(), spec.whenEmpty(), spec.sectionPlaces()).flatMap(map -> map.keySet().stream()).toList()) {
            assertTrue(sockets.contains(socket), rig + ": not a socket: " + socket);
        }
    }

    @Test
    void everyBoneAndMountBoneOfASpecExistsInItsModel() throws IOException {
        for (String rig : everyRig()) {
            BodyRigSpec spec = spec(rig);
            Set<String> bones = boneNames(json(file(spec.model())));
            spec.sockets().forEach((socket, names) -> names.forEach(name -> assertTrue(bones.contains(name), rig + ": " + socket + " -> " + name)));
            spec.socketParts().forEach((socket, names) -> names.forEach(name -> assertTrue(bones.contains(name), rig + ": " + socket + " -> " + name)));
            spec.whenEmpty().forEach((socket, names) -> names.forEach(name -> assertTrue(bones.contains(name), rig + ": empty " + socket + " -> " + name)));
            spec.sectionPlaces().forEach((socket, place) -> assertTrue(bones.contains(place.bone()), rig + ": section in " + socket + " -> " + place.bone()));
            spec.mounts().forEach((mount, place) -> assertTrue(bones.contains(place.bone()), rig + ": mount " + mount + " -> " + place.bone()));
        }
    }

    @Test
    void everyMountNameIsAMountOfARealSocket() throws IOException {
        for (var entry : RIGS.entrySet()) {
            var chassis = BuiltinBodies.CHASSIS.get(entry.getValue());
            Set<String> sockets = new HashSet<>();
            chassis.sockets().forEach(socket -> sockets.add(socket.id()));
            everyMountIsOnOneOf(entry.getKey(), sockets);
        }
    }

    private static void everyMountIsOnOneOf(String rig, Set<String> sockets) throws IOException {
        spec(rig).mounts().keySet().forEach(name -> {
            var matcher = MOUNT_NAME.matcher(name);
            assertTrue(matcher.matches(), rig + ": bad mount name " + name);
            String socket = matcher.group(1);
            assertTrue(socket == null || sockets.contains(socket), rig + ": mount of an unknown socket: " + name);
        });
    }

    /** What a Diver can wear: two tools, a tank a side with room for storage and a thruster, and the three on its suit and helmet. */
    @Test
    void theDiverHasTheMountsItsSocketsOffer() throws IOException {
        for (String rig : DIVERS) {
            assertEquals(Set.of("mount_core_1", "mount_cosmetic_1", "helmet__mount_sensor_1", "left_arm__mount_tool_1", "right_arm__mount_tool_1",
                    "left_tank__mount_storage_1", "left_tank__mount_thruster_1", "right_tank__mount_storage_1", "right_tank__mount_thruster_1"),
                    spec(rig).mounts().keySet().stream().filter(name -> !name.contains("/")).collect(java.util.stream.Collectors.toSet()), rig);
            assertTrue(spec(rig).hasLayerFor(BodyLook.MODULE_WORK), rig + " works with its mitts as a layer");
        }
    }

    @Test
    void everyPoseAnimationExistsInTheAnimationFile() throws IOException {
        for (String rig : everyRig()) {
            BodyRigSpec spec = spec(rig);
            JsonObject animations = json(file(spec.animations())).getAsJsonObject("animations");
            for (String key : spec.poses().keySet()) {
                String id = spec.animation(key);
                assertNotNull(id);
                assertTrue(animations.has(id), rig + ": no animation " + id + " for pose " + key);
            }
            assertFalse(spec.poses().isEmpty(), rig + " has no animation at all");
        }
        for (String rig : new String[] {"mech", "knight_mk2"}) {
            assertNotNull(spec(rig).animation(BodyLook.SEATED), rig + " would stand through its chair");
        }
        assertNull(spec("mech").animation("low_power"), "the mech has no low-power animation (it falls back to idle)");
    }

    @Test
    void everyLayerAnimationExistsAndMovesOnlyBonesOfItsRig() throws IOException {
        for (String rig : everyRig()) {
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
        assertEquals("animation.void_reclaimer.knight_mk1.swing", mech.layerAnimation(0, BodyLook.MODULE_WORK));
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
        known.add(BodyLook.SEATED);
        for (String rig : everyRig()) {
            for (String key : spec(rig).poses().keySet()) {
                assertTrue(known.contains(key), rig + ": unknown pose key " + key);
            }
        }
    }

    @Test
    void theWalkersStandOnTheirOriginTheOthersAreCentred() throws IOException {
        assertTrue(spec("mech").grounded());
        assertTrue(spec("knight_mk2").grounded());
        assertTrue(spec("diver").grounded() && spec("diver_mk2").grounded());
        assertFalse(spec("drone").grounded());
    }

    /** The Diver is patched up on the core a First Structure player has, and clean from the next one on (the owner, 2026-12-22). */
    @Test
    void theDiverIsSalvagedOnAMarkOneCoreAndCleanFromAMarkTwoOn() throws IOException {
        assertEquals("void_reclaimer:geo/entity/diver_mk1.geo.json", spec("diver").model().toString());
        assertEquals("void_reclaimer:geo/entity/diver_mk2.geo.json", spec("diver_mk2").model().toString());
        assertEquals(java.util.List.of(new BodyRigSpec.Look(2, com.voidreclaimer.VoidReclaimer.id("diver_mk2"))), spec("diver").looks());
        assertTrue(spec("diver_mk2").looks().isEmpty(), "the clean look names another");
    }

    @Test
    void theDroneHidesPartsBySocketAndPitches() throws IOException {
        assertEquals(java.util.Set.of("sensor_dome", "rotor_front_left", "rotor_front_right", "rotor_back_left", "rotor_back_right", "tool_claw"),
                spec("drone").sockets().keySet());
        assertTrue(spec("drone").pitches());
    }

    @Test
    void theWalkersStayUpright() throws IOException {
        assertFalse(spec("mech").pitches());
        assertFalse(spec("diver").pitches() || spec("diver_mk2").pitches(), "the Diver tips forward in its own flight moves");
        assertFalse(spec("colossus").pitches(), "the Colossus stands as the Mech does");
        assertTrue(spec("colossus").grounded());
        assertFalse(spec("mech").lean().isNone(), "the upright Mech leans into its motion");
    }

    @Test
    void missingFieldsAreRejectedAndOptionalOnesDefault() {
        assertTrue(BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"model\":\"a:b\"}")).error().isPresent());
        BodyRigSpec minimal = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"model\":\"void_reclaimer:a\",\"texture\":\"void_reclaimer:b\",\"animations\":\"void_reclaimer:c\"}")).getOrThrow();
        assertEquals("", minimal.animationPrefix());
        assertTrue(minimal.sockets().isEmpty() && minimal.poses().isEmpty() && minimal.mounts().isEmpty() && minimal.socketParts().isEmpty()
                && minimal.whenEmpty().isEmpty() && minimal.sectionPlaces().isEmpty());
        assertFalse(minimal.pitches());
        assertTrue(minimal.layers().isEmpty() && minimal.layerList().isEmpty() && !minimal.hasLayerFor(BodyLook.MODULE_WORK), "no layers unless a rig asks");
        assertTrue(minimal.lean().isNone(), "no lean unless a rig asks for it");
        assertEquals(0f, minimal.yaw());
        assertNull(minimal.animation("idle"));
        assertEquals(1f, minimal.scale(), "drawn at the body's scale");
        assertTrue(minimal.looks().isEmpty(), "one look unless a rig says otherwise");
        assertTrue(minimal.paint().isEmpty(), "no paint layer unless a rig names one");
    }

    @Test
    void everyFieldComesBackAsItWasWritten() throws IOException {
        for (String rig : RIGS.keySet()) {
            BodyRigSpec spec = spec(rig);
            assertEquals(spec, BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, BodyRigSpec.CODEC.encodeStart(JsonOps.INSTANCE, spec).getOrThrow()).getOrThrow(), rig);
        }
        BodyRigSpec full = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"model":"a:m","texture":"a:t","animations":"a:n","animation_prefix":"p.","grounded":true,"offset_y":2,"yaw":180,"pitches":true,
                 "lean":{"pitch":1,"roll":2,"reference_speed":3},"scale":0.5,"paint":"a:p.png","looks":[{"min_core_tier":2,"rig":"clean"},{"min_core_tier":4,"rig":"a:late"}],
                 "sockets":{"s":["b"]},"socket_parts":{"q":["c"]},"when_empty":{"s":["d"]},"section_places":{"s":{"bone":"e","yaw":90}},"mounts":{"mount_core_1":{"bone":"b"}},"poses":{"idle":"i"},"layers":{"l":{"idle":"i"}}}""")).getOrThrow();
        assertEquals("a:m a:t a:n p.", full.model() + " " + full.texture() + " " + full.animations() + " " + full.animationPrefix());
        assertTrue(full.grounded() && full.pitches() && full.yaw() == 180f && full.offsetY() == 2f && full.scale() == 0.5f && full.lean().roll() == 2f);
        assertEquals(java.util.Optional.of(ResourceLocation.parse("a:p.png")), full.paint());
        assertEquals(java.util.List.of("b"), full.sockets().get("s"));
        assertEquals(java.util.List.of("c"), full.socketParts().get("q"));
        assertEquals(java.util.List.of("d"), full.whenEmpty().get("s"));
        assertEquals("e 90.0 1.0", full.sectionPlaces().get("s").bone() + " " + full.sectionPlaces().get("s").yaw() + " " + full.sectionPlaces().get("s").scale());
        assertEquals(java.util.List.of(new BodyRigSpec.Look(2, com.voidreclaimer.VoidReclaimer.id("clean")),
                new BodyRigSpec.Look(4, ResourceLocation.fromNamespaceAndPath("a", "late"))), full.looks(), "a bare name is ours");
        assertTrue(BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"model\":\"a:b\",\"texture\":\"a:b\",\"animations\":\"a:b\",\"scale\":0}")).error().isPresent(), "a rig of no size");
    }

    @Test
    void theOriginGoesUpByTheOffsetAtTheBodysScaleAndTheRigs() throws IOException {
        BodyRigSpec centred = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"model\":\"a:b\",\"texture\":\"a:b\",\"animations\":\"a:b\",\"offset_y\":-16,\"scale\":0.5}")).getOrThrow();
        assertEquals(0.36 - 0.5 * 0.4, centred.originHeight(0.72, 0.4), 1e-6, "a model with its middle 16 px up has it at the box's middle at any scale");
        BodyRigSpec standing = BodyRigSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"model\":\"a:b\",\"texture\":\"a:b\",\"animations\":\"a:b\",\"grounded\":true,\"offset_y\":8}")).getOrThrow();
        assertEquals(0.6, standing.originHeight(2.16, 1.2), 1e-6, "from the feet");
        assertEquals(0.36 - 19.4 * 0.75 / 16 * 0.4, spec("drone").originHeight(0.72, 0.4), 1e-6, "the Drone's middle at its box's, at three quarters");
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
        for (String rig : new String[] {"mech", "knight_mk2"}) {
            aModuleTakesItsOwnPlaceAndATrimHasNoOther(spec(rig));
        }
    }

    private static void aModuleTakesItsOwnPlaceAndATrimHasNoOther(BodyRigSpec mech) throws IOException {
        ResourceLocation crown = ResourceLocation.parse("void_reclaimer:cogwheel_crown");
        ResourceLocation trim = ResourceLocation.parse("void_reclaimer:brass_trim");
        ResourceLocation lamps = ResourceLocation.parse("void_reclaimer:running_lights");
        for (String mount : new String[] {"mount_cosmetic_1", "pelvis__mount_cosmetic_1"}) {
            assertEquals("mount_crown", mech.place(mount, crown, true).bone());
            assertEquals("mount_trim", mech.place(mount, trim, true).bone());
            assertEquals("brass_trim_mech", mech.place(mount, trim, true).part().orElseThrow());
        }
        assertEquals("mount_brow", mech.place("mount_cosmetic_1", lamps, false).bone());
        assertTrue(mech.place("mount_cosmetic_1", lamps, false).part().isEmpty());
        assertNull(mech.place("mount_cosmetic_1", ResourceLocation.parse("a:pack_trim"), true), "a trim with no place of its own is not drawn at the lamps'");
        assertNull(spec("drone").place("mount_cosmetic_1", crown, true));
        for (String diver : DIVERS) {
            assertEquals("mount_crown", spec(diver).place("mount_cosmetic_1", crown, true).bone(), diver);
            assertEquals("brass_trim_diver", spec(diver).place("mount_cosmetic_1", trim, true).part().orElseThrow(), diver);
            assertEquals("mount_buckle", spec(diver).place("mount_cosmetic_1", lamps, false).bone(), diver);
        }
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
        assertEquals("animation.void_reclaimer.mech_suit.menace_walk", spec("colossus").animation(BodyLook.Pose.WALK.animation()), "the Colossus walks");
        assertEquals("animation.void_reclaimer.mech_suit.menace_run", spec("colossus").animation(BodyLook.Pose.RUN.animation()), "the Colossus runs");
        for (String rig : everyRig()) {
            String model = rig.equals("mech") ? "knight_mk1" : rig.equals("diver") ? "diver_mk1" : rig;
            if (DIVERS.contains(rig) || model.startsWith("knight_")) {
                assertEquals("animation.void_reclaimer." + model + ".walk", spec(rig).animation(BodyLook.Pose.WALK.animation()), rig + " walks");
                assertEquals("animation.void_reclaimer." + model + ".run", spec(rig).animation(BodyLook.Pose.RUN.animation()), rig + " runs");
            } else if (!rig.equals("colossus")) {
                assertNull(spec(rig).animation(BodyLook.Pose.WALK.animation()), rig + " has no walk: it falls back to idle");
            }
        }
    }

    /** The first-person arms are bones of the model that go with a section, about as long as the vanilla arm, so none ends short of the picture's edge. */
    @Test
    void everyRigHasItsOwnArmsInFirstPerson() throws IOException {
        for (String rig : everyRig()) {
            BodyRigSpec spec = spec(rig);
            BodyRigSpec.FirstPerson arms = spec.firstPerson().orElse(null);
            assertNotNull(arms, rig + " shows the vanilla arm in first person");
            for (String arm : java.util.List.of(arms.right(), arms.left())) {
                assertTrue(spec.sockets().values().stream().anyMatch(bones -> bones.contains(arm)), rig + ": " + arm + " goes with no section");
                double[] reach = reach(json(file(spec.model())), arm);
                double length = (reach[1] - reach[0]) * arms.scale();
                assertTrue(length >= 8 && length <= 14, rig + ": " + arm + " is " + length + " pixels long in first person");
            }
        }
    }

    /** The lowest and the highest of the cubes on a bone and on all under it, as the file has them. */
    private static double[] reach(JsonObject geo, String name) {
        double[] reach = {Double.MAX_VALUE, -Double.MAX_VALUE};
        Set<String> under = new HashSet<>(Set.of(name));
        for (JsonElement element : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            String own = bone.get("name").getAsString();
            if (!own.equals(name) && !(bone.has("parent") && under.contains(bone.get("parent").getAsString()))) {
                continue;
            }
            under.add(own);
            for (JsonElement each : bone.has("cubes") ? bone.getAsJsonArray("cubes") : new JsonArray()) {
                double low = each.getAsJsonObject().getAsJsonArray("origin").get(1).getAsDouble();
                reach[0] = Math.min(reach[0], low);
                reach[1] = Math.max(reach[1], low + each.getAsJsonObject().getAsJsonArray("size").get(1).getAsDouble());
            }
        }
        return reach;
    }
}
