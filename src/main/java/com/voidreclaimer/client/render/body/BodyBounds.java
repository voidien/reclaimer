package com.voidreclaimer.client.render.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** How far a body's model reaches from its origin, so a view can fit any body from the Drone to the biggest, and how long it is. */
public final class BodyBounds {
    /** Room for a section whose model is missing. */
    private static final float SECTION_ROOM = 1f;
    private static final float DEFAULT_RADIUS = 1f;
    /** Exhaust and other effects: they come and go, and aren't the body. */
    private static final String EFFECT = "fx_";
    private static final String CAP = "cap_";
    private static final float PIXELS = 16f;
    /** Read every frame by the camera, so measured once per baked model; a resource reload makes new models. */
    private static final java.util.Map<BakedGeoModel, float[]> BOXES = new java.util.WeakHashMap<>();
    /** A composed body's size depends on what is fitted to it as well. */
    private static final java.util.Map<BakedGeoModel, java.util.Map<BodyData, float[]>> COMPOSED = new java.util.WeakHashMap<>();

    private BodyBounds() {}

    /** Half the diagonal of the box round this body, in blocks at scale 1: how far it reaches from its middle. */
    public static float radius(BodyView view) {
        float[] box = box(view);
        float x = box[3] - box[0];
        float y = box[4] - box[1];
        float z = box[5] - box[2];
        return x < 0f ? DEFAULT_RADIUS : (float) Math.sqrt(x * x + y * y + z * z) / 2f;
    }

    /** The longest side of the box round this body, in blocks at scale 1; 0 when its model is not loaded. */
    public static float length(BodyView view) {
        float[] box = box(view);
        return Math.max(0f, Math.max(box[3] - box[0], Math.max(box[4] - box[1], box[5] - box[2])));
    }

    /** The box round a body as it is drawn: a whole model, or a composed rig with each fitted section's own model at its bone. */
    public static float[] box(BodyView view) {
        BodyRigs.Rig rig = BodyRigs.of(view);
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(rig.model());
        if (model == null) {
            return empty();
        }
        if (rig.spec() != null) {
            Map<String, BodyRigSpec.Mount> places = rig.spec().sectionPlaces();
            return scaled(places.isEmpty() ? box(model) : COMPOSED.computeIfAbsent(model, baked -> new java.util.WeakHashMap<>())
                    .computeIfAbsent(view.data(), body -> withSections(model, places, view)), rig.scale());
        }
        return COMPOSED.computeIfAbsent(model, baked -> new java.util.WeakHashMap<>()).computeIfAbsent(view.data(), body -> composed(model, view));
    }

    /** The box round a whole model, in blocks: min x, y, z, then max x, y, z. */
    public static float[] box(BakedGeoModel model) {
        return BOXES.computeIfAbsent(model, baked -> {
            float[] box = empty();
            for (GeoBone bone : baked.topLevelBones()) {
                reach(bone, new Matrix4f(), box);
            }
            return box;
        });
    }

    /** {@code box} about the model's origin at {@code scale}, as a rig with a {@code scale} is drawn. An empty box stays one. */
    static float[] scaled(float[] box, float scale) {
        if (scale == 1f || box[3] < box[0]) {
            return box;
        }
        float[] out = new float[box.length];
        for (int i = 0; i < box.length; i++) {
            out[i] = box[i] * scale;
        }
        return out;
    }

    private static float[] empty() {
        return new float[] {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
    }

    /** The box round a whole model and the sections plugged into it with models of their own, as {@code BodyPartsLayer} places them. */
    private static float[] withSections(BakedGeoModel rig, Map<String, BodyRigSpec.Mount> places, BodyView view) {
        float[] box = box(rig).clone();
        places.forEach((socket, place) -> {
            ItemStack section = view.data().section(socket);
            if (!section.isEmpty()) {
                BoneIndex.bone(rig, place.bone()).ifPresent(bone -> section(at(bone, place), BodyPartsLayer.sectionModel(BuiltInRegistries.ITEM.getKey(section.getItem()).getPath(), place), box));
            }
        });
        return box;
    }

    /** From a rig's axes to those of a part at {@code place}, in blocks: the pivot, the offset (its x the file's, mirrored), the turn, the size. */
    static Matrix4f at(GeoBone bone, BodyRigSpec.Mount place) {
        return new Matrix4f().translate((bone.getPivotX() - place.x()) / PIXELS, (bone.getPivotY() + place.y()) / PIXELS, (bone.getPivotZ() + place.z()) / PIXELS)
                .rotateY((float) Math.toRadians(place.yaw())).scale(place.scale());
    }

    private static float[] composed(BakedGeoModel rig, BodyView view) {
        float[] box = empty();
        for (GeoBone bone : rig.topLevelBones()) {
            composed(bone, view, box);
        }
        return box;
    }

    /** One bone of a composed rig, as {@code BodyPartsLayer} draws it: a fitted socket's section sits at the bone, and its cap is hidden. */
    private static void composed(GeoBone bone, BodyView view, float[] box) {
        String name = bone.getName();
        boolean capHidden = name.startsWith(CAP) && !view.data().section(name.substring(CAP.length())).isEmpty();
        if (!capHidden) {
            cubes(bone, new Matrix4f(), box);
        }
        ItemStack section = view.data().section(name);
        if (!section.isEmpty() && !name.equals(view.data().coreSocket()) && view.chassis().socket(name) != null) {
            boolean mirrored = view.chassis().socket(name).mirror();
            section(new Matrix4f().translate(bone.getPivotX() / PIXELS, bone.getPivotY() / PIXELS, bone.getPivotZ() / PIXELS)
                    .scale(mirrored ? -1f : 1f, 1f, 1f), BuiltInRegistries.ITEM.getKey(section.getItem()).getPath(), box);
        }
        for (GeoBone child : bone.getChildBones()) {
            composed(child, view, box);
        }
    }

    /** A section's own model, plugged in {@code at} a place on the rig. */
    private static void section(Matrix4f at, String name, float[] box) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(BodyPartsLayer.sectionFile(name));
        if (model == null) {
            Vector3f middle = at.transformPosition(new Vector3f());
            grow(box, new Vector3f(middle).sub(SECTION_ROOM, SECTION_ROOM, SECTION_ROOM));
            grow(box, middle.add(SECTION_ROOM, SECTION_ROOM, SECTION_ROOM));
            return;
        }
        for (GeoBone top : model.topLevelBones()) {
            reach(top, at, box);
        }
    }

    /** Whether a bone is an exhaust or another effect: it comes and goes, and isn't the body. */
    static boolean effect(GeoBone bone) {
        return bone.getName().startsWith(EFFECT);
    }

    /** The bone and all that hangs on it as the model has them at rest, in blocks: the low corner, then the high one. */
    static float[] rest(GeoBone bone) {
        float[] box = empty();
        reach(bone, new Matrix4f(), box);
        return box;
    }

    private static void reach(GeoBone bone, Matrix4f at, float[] box) {
        if (effect(bone)) {
            return;
        }
        cubes(bone, at, box);
        for (GeoBone child : bone.getChildBones()) {
            reach(child, at, box);
        }
    }

    /** Each cube turns about its own pivot, Z then Y then X, as GeckoLib draws it: a vertex alone says where it was before turning. */
    private static void cubes(GeoBone bone, Matrix4f at, float[] box) {
        for (GeoCube cube : bone.getCubes()) {
            float x = (float) cube.pivot().x / PIXELS;
            float y = (float) cube.pivot().y / PIXELS;
            float z = (float) cube.pivot().z / PIXELS;
            Matrix4f turned = new Matrix4f(at).translate(x, y, z).rotateZ((float) cube.rotation().z).rotateY((float) cube.rotation().y)
                    .rotateX((float) cube.rotation().x).translate(-x, -y, -z);
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue; // a face its model leaves out
                }
                for (GeoVertex vertex : quad.vertices()) {
                    grow(box, turned.transformPosition(vertex.position(), new Vector3f()));
                }
            }
        }
    }

    private static void grow(float[] box, Vector3f point) {
        box[0] = Math.min(box[0], point.x);
        box[1] = Math.min(box[1], point.y);
        box[2] = Math.min(box[2], point.z);
        box[3] = Math.max(box[3], point.x);
        box[4] = Math.max(box[4], point.y);
        box[5] = Math.max(box[5], point.z);
    }
}
