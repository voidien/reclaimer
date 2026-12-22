package com.voidreclaimer.client.render.body;

import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.body.Docking;
import com.voidreclaimer.body.Parts;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.GeckoLibCache;

/**
 * Which rig a body is drawn with, the one answer every reader takes (the renderer, the bounds the cameras and previews fit by, the way it
 * faces, the Body tab): the rig under the chassis's own id, then the look its own core has reached.
 */
public final class BodyRigs {
    private BodyRigs() {}

    /**
     * A rig as found.
     *
     * @param id   {@code <namespace>:<path>} of its file, or of a composed rig's model
     * @param spec its whole-model spec, or null for a composed rig
     */
    public record Rig(ResourceLocation id, @Nullable BodyRigSpec spec) {
        public ResourceLocation model() {
            return spec != null ? spec.model() : composedModel(id);
        }

        public ResourceLocation animations() {
            return spec != null ? spec.animations() : id.withPath(path -> "animations/body/" + path + ".animation.json");
        }

        /** Whether the body noses up and down with the look; else it only turns. */
        public boolean pitches() {
            return spec != null ? spec.pitches() : BodyLook.pitches(id);
        }

        /** Whether its sections take casings and accents of their own: a composed rig's do, a whole model has one texture and one colour. */
        public boolean casings() {
            return spec == null;
        }

        /** The colour the whole model is multiplied by when the body's is {@code tint}: none with a paint layer, which takes the colour instead. */
        public int wash(int tint) {
            return spec == null || spec.paint().isPresent() ? Cosmetics.NO_TINT : tint;
        }

        /** How big the model is drawn beside the body's own scale. */
        public float scale() {
            return spec != null ? spec.scale() : 1f;
        }

        /** Where the model's origin stands above the feet: a composed rig's at its middle for flyers, at the pelvis for the upright Mech. */
        public double originHeight(double boxHeight, double bodyScale) {
            return spec != null ? spec.originHeight(boxHeight, bodyScale)
                    : BodyLook.upright(id) ? 15.0 / 16.0 * bodyScale : boxHeight / 2.0;
        }
    }

    /** The rig {@code view}'s body is drawn with now. */
    public static Rig of(BodyView view) {
        Predicate<ResourceLocation> there = id -> BodyRigSpec.Loader.get(id) != null || GeckoLibCache.getBakedModels().containsKey(composedModel(id));
        return look(BodyLook.rig(view.chassis(), Parts.section(view.data().core()), there), Docking.ownCoreTier(view.data()), BodyRigSpec.Loader::get);
    }

    /**
     * The rig {@code chassisRig}, or, when its file has {@code looks}, the one of the highest tier a core of {@code coreTier} reaches. A look
     * whose rig is not there is passed over.
     */
    static Rig look(ResourceLocation chassisRig, int coreTier, Function<ResourceLocation, BodyRigSpec> specs) {
        BodyRigSpec spec = specs.apply(chassisRig);
        Rig best = new Rig(chassisRig, spec);
        int reached = Integer.MIN_VALUE;
        for (BodyRigSpec.Look look : spec == null ? List.<BodyRigSpec.Look>of() : spec.looks()) {
            BodyRigSpec other = look.minCoreTier() <= coreTier && look.minCoreTier() > reached ? specs.apply(look.rig()) : null;
            if (other != null) {
                best = new Rig(look.rig(), other);
                reached = look.minCoreTier();
            }
        }
        return best;
    }

    private static ResourceLocation composedModel(ResourceLocation rig) {
        return rig.withPath(path -> "geo/body/" + path + ".geo.json");
    }
}
