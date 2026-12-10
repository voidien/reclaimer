package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

class BoneIndexTest {
    private static GeoBone bone(String name, GeoBone... children) {
        GeoBone bone = new GeoBone(null, name, false, null, false, false);
        bone.getChildBones().addAll(List.of(children));
        return bone;
    }

    /**
     * root, with "mount" twice under it: deep under its first child, and as its second child; then a second top bone with a
     * third "mount" and a "cap".
     */
    private static BakedGeoModel model() {
        GeoBone deepMount = bone("mount");
        GeoBone root = bone("root", bone("torso", bone("arm", deepMount)), bone("mount"), bone("leg"));
        GeoBone other = bone("other", bone("mount"), bone("cap"));
        return new BakedGeoModel(List.of(root, other), null);
    }

    @Test
    void everyNameFindsTheBoneGeckoLibsSearchFinds() {
        BakedGeoModel model = model();
        for (String name : List.of("root", "torso", "arm", "mount", "leg", "other", "cap")) {
            assertSame(model.getBone(name).orElseThrow(), BoneIndex.bone(model, name).orElseThrow(), name);
        }
        assertSame(model.getBone("arm").orElseThrow().getChildBones().get(0), BoneIndex.bone(model, "mount").orElseThrow(),
                "the deep mount, first in the search, wins over its later namesakes");
    }

    @Test
    void aNameNoBoneHasFindsNothing() {
        assertTrue(BoneIndex.bone(model(), "tail").isEmpty());
    }

    @Test
    void aModelIsIndexedOnceAndTheHeldModelsStayFew() {
        BakedGeoModel model = model();
        Map<String, GeoBone> first = BoneIndex.of(model);
        assertSame(first, BoneIndex.of(model), "the same map for the same model");
        for (int i = 0; i < BoneIndex.MOST * 2; i++) {
            BoneIndex.of(model());
        }
        assertTrue(BoneIndex.held() <= BoneIndex.MOST, "held " + BoneIndex.held());
    }
}
