package com.voidreclaimer.client.render.body;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * A model's bones by name. GeckoLib's {@code BakedGeoModel.getBone} walks the whole bone tree on every call, and a body asks
 * for bones by name several times a frame (its mounts, its caps, its section's mount bones): in a scene of parked bodies that
 * walk was about a tenth of the body's drawing time. The map is filled in the same order as GeckoLib's search (depth first,
 * a bone before its children, children in order), keeping the first bone of a name, so a name used twice finds the bone
 * GeckoLib would.
 *
 * <p>Render thread only. Models are told apart by identity: a resource reload bakes new ones, and the old ones' maps are
 * dropped once {@link #MOST} models are held.
 */
final class BoneIndex {
    static final int MOST = 256;
    private static final Map<BakedGeoModel, Map<String, GeoBone>> INDEX = new IdentityHashMap<>();

    private BoneIndex() {}

    /** The bone GeckoLib's {@code model.getBone(name)} finds. */
    static Optional<GeoBone> bone(BakedGeoModel model, String name) {
        return Optional.ofNullable(of(model).get(name));
    }

    /** Every bone of {@code model} by name, made the first time it is asked for. */
    static Map<String, GeoBone> of(BakedGeoModel model) {
        Map<String, GeoBone> bones = INDEX.get(model);
        if (bones == null) {
            if (INDEX.size() >= MOST) {
                INDEX.clear();
            }
            bones = byName(model.topLevelBones());
            INDEX.put(model, bones);
        }
        return bones;
    }

    /** The bones under {@code top} by name, the first of each name in GeckoLib's search order. */
    static Map<String, GeoBone> byName(List<GeoBone> top) {
        Map<String, GeoBone> bones = new HashMap<>();
        for (GeoBone bone : top) {
            add(bone, bones);
        }
        return bones;
    }

    private static void add(GeoBone bone, Map<String, GeoBone> bones) {
        bones.putIfAbsent(bone.getName(), bone);
        for (GeoBone child : bone.getChildBones()) {
            add(child, bones);
        }
    }

    /** How many models are held, for the test. */
    static int held() {
        return INDEX.size();
    }
}
