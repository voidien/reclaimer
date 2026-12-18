package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The read behind {@code body fit <player> unmodelled}: which modules have no {@code geo/module} model on the mod's classpath. */
class UnmodelledFitTest {
    private static ResourceLocation ours(String path) {
        return ResourceLocation.fromNamespaceAndPath("void_reclaimer", path);
    }

    @Test
    void aMadeUpIdHasNoModelAndOneWithAModelIsNotListed() {
        ResourceLocation madeUp = ours("made_up_module_with_no_art");
        ResourceLocation modelled = ours("dust_sensor");
        assertTrue(UnmodelledFit.hasModel(modelled), "dust_sensor's model was not found on the classpath");
        assertFalse(UnmodelledFit.hasModel(madeUp));
        assertEquals(List.of(madeUp), UnmodelledFit.unmodelled(List.of(modelled, madeUp), UnmodelledFit::hasModel));
    }

    @Test
    void otherModsModulesAreLeftOutAndTheOrderIsKept() {
        ResourceLocation a = ours("b_first");
        ResourceLocation b = ours("a_second");
        ResourceLocation theirs = ResourceLocation.fromNamespaceAndPath("other_mod", "made_up");
        assertEquals(List.of(a, b), UnmodelledFit.unmodelled(List.of(a, theirs, b), id -> false));
    }
}
