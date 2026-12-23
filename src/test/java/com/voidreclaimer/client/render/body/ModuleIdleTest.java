package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.RenderUtil;

/** A module's idle animation: every one of ours plays, as its file says, in pieces that together are the whole model. */
class ModuleIdleTest {
    private static Path assets() throws Exception {
        return Path.of(ModuleIdleTest.class.getClassLoader().getResource("assets/void_reclaimer/geo").toURI()).getParent();
    }

    private static JsonObject read(Path file) throws Exception {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static BakedGeoModel model(String name) throws Exception {
        Model raw = KeyFramesAdapter.GEO_GSON.fromJson(read(assets().resolve("geo/module/" + name + ".geo.json")), Model.class);
        return BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
    }

    private static BakedAnimations bake(JsonObject animations) {
        return KeyFramesAdapter.GEO_GSON.fromJson(animations, BakedAnimations.class);
    }

    private static BakedAnimations bake(String animations) {
        return bake(JsonParser.parseString(animations).getAsJsonObject());
    }

    /** The files of ours with an idle, by module. */
    private static Map<String, JsonObject> idles() throws Exception {
        Map<String, JsonObject> idles = new TreeMap<>();
        List<Path> files;
        try (Stream<Path> list = Files.list(assets().resolve("animations/module"))) {
            files = list.toList();
        }
        for (Path file : files) {
            JsonObject animations = read(file).getAsJsonObject("animations");
            if (animations.keySet().stream().anyMatch(name -> name.endsWith(".idle"))) {
                idles.put(file.getFileName().toString().replace(".animation.json", ""), animations);
            }
        }
        return idles;
    }

    @Test
    void everyModuleWithAnIdlePlaysItInPiecesThatTogetherAreTheWholeModel() throws Exception {
        Map<String, JsonObject> idles = idles();
        assertTrue(idles.size() >= 32, "only " + idles.keySet());
        for (Map.Entry<String, JsonObject> entry : idles.entrySet()) {
            BakedGeoModel model = model(entry.getKey());
            ModuleIdle idle = ModuleIdle.make(model, bake(entry.getValue()));
            assertNotNull(idle, entry.getKey());
            List<GeoBone> whole = drawn(model.topLevelBones());
            assertTrue(idle.pose(model, 7.3), entry.getKey());
            List<GeoBone> pieces = new ArrayList<>();
            try (ModuleIdle.Hidden ignored = idle.still()) {
                pieces.addAll(drawn(model.topLevelBones()));
            }
            assertFalse(pieces.isEmpty(), entry.getKey() + ": all of it moves");
            assertFalse(idle.pieces().isEmpty(), entry.getKey() + ": nothing of it moves");
            for (ModuleIdle.Piece piece : idle.pieces()) {
                assertTrue(piece.seen(), entry.getKey());
                try (ModuleIdle.Hidden ignored = piece.alone()) {
                    pieces.addAll(drawn(model.topLevelBones()));
                }
            }
            assertEquals(names(whole), names(pieces), entry.getKey() + ": a bone is left out or drawn twice");
            assertEquals(names(whole), names(drawn(model.topLevelBones())), entry.getKey() + ": a bone stayed hidden");
        }
    }

    /** At each time, what a piece's mesh is moved by must bring it from where the bone rests to where the file's keyframes have it. */
    @Test
    void eachPieceStandsWhereItsFileHasItAndTheBonesAreBackAtRest() throws Exception {
        for (Map.Entry<String, JsonObject> entry : idles().entrySet()) {
            BakedGeoModel model = model(entry.getKey());
            Map<String, Matrix4f> rest = stands(model);
            ModuleIdle idle = ModuleIdle.make(model, bake(entry.getValue()));
            JsonObject json = entry.getValue().entrySet().stream().filter(e -> e.getKey().endsWith(".idle")).findFirst().orElseThrow().getValue().getAsJsonObject();
            double length = json.get("animation_length").getAsDouble();
            for (double seconds : new double[] {0.0, 0.31, 0.327, length * 0.4, length * 0.77, length + 0.31, length * 5000 + 0.31}) {
                assertTrue(idle.pose(model, seconds * 20.0));
                assertClose(rest, stands(model), entry.getKey() + ": not back at rest");
                BakedGeoModel posed = model(entry.getKey());
                json.getAsJsonObject("bones").entrySet().forEach(track -> pose(posed.getBone(track.getKey()).orElseThrow(), track.getValue().getAsJsonObject(), seconds % length));
                Map<String, Matrix4f> expected = stands(posed);
                for (ModuleIdle.Piece piece : idle.pieces()) {
                    String bone = piece.name().substring(1);
                    assertTrue(expected.get(bone).equals(new Matrix4f(piece.pose()).mul(rest.get(bone)), 1e-3f), entry.getKey() + "'s " + bone + " at " + seconds + " s");
                }
            }
        }
    }

    @Test
    void aModuleWithNoFileOrNoIdleStandsStill() throws Exception {
        assertNull(ModuleIdle.make(model("core_mk1"), null));
        assertNull(ModuleIdle.make(model("landing_module"), bake(read(assets().resolve("animations/module/landing_module.animation.json")).getAsJsonObject("animations"))));
        assertNull(ModuleIdle.make(model("core_mk1"), bake("{\"idle\":{\"loop\":true,\"animation_length\":1,\"bones\":{\"not_there\":{\"rotation\":[0,90,0]}}}}")));
    }

    /** A pack's own file: named only {@code idle}, its turn a formula of the time; a scale of nothing hides the piece. */
    @Test
    void aPacksFileMayBeNamedIdleUseAFormulaAndScaleAPieceAway() throws Exception {
        BakedGeoModel model = model("core_mk1");
        ModuleIdle turning = ModuleIdle.make(model, bake("{\"idle\":{\"loop\":true,\"animation_length\":4,\"bones\":{\"core_mk1_gear\":{\"rotation\":[0,\"query.anim_time * 90\",0]}}}}"));
        ModuleIdle keyed = ModuleIdle.make(model, bake("{\"idle\":{\"loop\":true,\"animation_length\":4,\"bones\":{\"core_mk1_gear\":{\"rotation\":{\"0.0\":[0,0,0],\"4.0\":[0,360,0]}}}}}"));
        assertTrue(turning.pose(model, 25.0) && keyed.pose(model, 25.0));
        assertTrue(keyed.pieces().getFirst().pose().equals(turning.pieces().getFirst().pose(), 1e-4f), "a formula's turn is not a keyframe's");
        ModuleIdle gone = ModuleIdle.make(model, bake("{\"idle\":{\"loop\":true,\"animation_length\":4,\"bones\":{\"core_mk1_gear\":{\"scale\":[0,0,0]}}}}"));
        assertTrue(gone.pose(model, 5.0));
        assertFalse(gone.pieces().getFirst().seen(), "a piece scaled to nothing is drawn");
    }

    /** A rig that shows one shape of a model hides the others: a piece of a hidden shape stays hidden. */
    @Test
    void aPieceOfAShapeTheRigHidesIsNotDrawn() throws Exception {
        BakedGeoModel model = model("core_mk1");
        ModuleIdle idle = ModuleIdle.make(model, bake(idles().get("core_mk1")));
        assertTrue(idle.pose(model, 5.0));
        assertTrue(idle.pieces().getFirst().seen());
        model.topLevelBones().forEach(top -> top.setHidden(true));
        assertFalse(idle.pieces().getFirst().seen());
        model.topLevelBones().forEach(top -> top.setHidden(false));
        assertTrue(idle.pieces().getFirst().seen());
        BoneIndex.bone(model, "core_mk1_gear").orElseThrow().setHidden(true);
        assertFalse(idle.pieces().getFirst().seen(), "the piece itself is hidden");
    }

    @Test
    void theFilesLoadedAgainAreRead() throws Exception {
        Field field = GeckoLibCache.class.getDeclaredField("ANIMATIONS");
        field.setAccessible(true);
        Object before = field.get(null);
        try {
            BakedGeoModel model = model("core_mk1");
            field.set(null, Map.of());
            assertNull(ModuleIdle.of(model, "core_mk1"));
            field.set(null, Map.of(VoidReclaimer.id("animations/module/core_mk1.animation.json"), bake(idles().get("core_mk1"))));
            ModuleIdle first = ModuleIdle.of(model, "core_mk1");
            assertNotNull(first, "the files loaded again were not read");
            assertSame(first, ModuleIdle.of(model, "core_mk1"), "worked out again for every draw");
            field.set(null, Map.of(VoidReclaimer.id("animations/module/core_mk1.animation.json"), bake(idles().get("core_mk1"))));
            assertNotSame(first, ModuleIdle.of(model, "core_mk1"));
        } finally {
            field.set(null, before);
        }
    }

    @Test
    void theModulesOfAFarBodyStandStillAndABigBodyIsNearFromFurther() {
        assertTrue(ModuleIdle.near(47.0 * 47.0, 0.5f));
        assertFalse(ModuleIdle.near(49.0 * 49.0, 1f));
        assertTrue(ModuleIdle.near(90.0 * 90.0, 2f));
        assertFalse(ModuleIdle.near(97.0 * 97.0, 2f));
    }

    /** Sets a bone as the file's keyframes have it: straight lines between them or eased by the later one, x and y turned the other way, as GeckoLib reads Blockbench's. */
    private static void pose(GeoBone bone, JsonObject track, double seconds) {
        track.entrySet().forEach(channel -> {
            double[] at = at(channel.getValue().getAsJsonObject(), seconds);
            switch (channel.getKey()) {
                case "rotation" -> bone.updateRotation(bone.getRotX() - (float) Math.toRadians(at[0]), bone.getRotY() - (float) Math.toRadians(at[1]), bone.getRotZ() + (float) Math.toRadians(at[2]));
                case "position" -> bone.updatePosition((float) at[0], (float) at[1], (float) at[2]);
                default -> bone.updateScale((float) at[0], (float) at[1], (float) at[2]);
            }
        });
    }

    private static double[] at(JsonObject frames, double seconds) {
        double beforeAt = 0;
        double[] before = null;
        for (Map.Entry<String, JsonElement> frame : frames.entrySet()) {
            double time = Double.parseDouble(frame.getKey());
            var vector = frame.getValue().getAsJsonObject().getAsJsonArray("vector");
            double[] value = {vector.get(0).getAsDouble(), vector.get(1).getAsDouble(), vector.get(2).getAsDouble()};
            if (time >= seconds) {
                double share = before == null ? 1.0 : (seconds - beforeAt) / (time - beforeAt);
                double[] from = before == null ? value : before;
                if (frame.getValue().getAsJsonObject().has("easing")) {
                    assertEquals("easeInOutSine", frame.getValue().getAsJsonObject().get("easing").getAsString(), "teach this test the easing");
                    share = (1.0 - Math.cos(Math.PI * share)) / 2.0;
                }
                return new double[] {from[0] + share * (value[0] - from[0]), from[1] + share * (value[1] - from[1]), from[2] + share * (value[2] - from[2])};
            }
            before = value;
            beforeAt = time;
        }
        return before;
    }

    /** Where each bone stands in the model. */
    private static Map<String, Matrix4f> stands(BakedGeoModel model) {
        Map<String, Matrix4f> stands = new TreeMap<>();
        stands(model.topLevelBones(), new PoseStack(), stands);
        return stands;
    }

    private static void stands(List<GeoBone> bones, PoseStack stack, Map<String, Matrix4f> stands) {
        for (GeoBone bone : bones) {
            stack.pushPose();
            RenderUtil.prepMatrixForBone(stack, bone);
            stands.put(bone.getName(), new Matrix4f(stack.last().pose()));
            stands(bone.getChildBones(), stack, stands);
            stack.popPose();
        }
    }

    private static void assertClose(Map<String, Matrix4f> expected, Map<String, Matrix4f> actual, String message) {
        expected.forEach((bone, matrix) -> assertTrue(matrix.equals(actual.get(bone), 1e-6f), message + " (" + bone + ")"));
    }

    private static List<String> names(List<GeoBone> bones) {
        return bones.stream().map(GeoBone::getName).sorted().toList();
    }

    /** The bones whose own cubes are drawn, as GeckoLib walks them. */
    private static List<GeoBone> drawn(List<GeoBone> bones) {
        List<GeoBone> drawn = new ArrayList<>();
        for (GeoBone bone : bones) {
            if (!bone.isHidden() && !bone.getCubes().isEmpty()) {
                drawn.add(bone);
            }
            if (!bone.isHidingChildren()) {
                drawn.addAll(drawn(bone.getChildBones()));
            }
        }
        return drawn;
    }
}
