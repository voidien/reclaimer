package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import org.junit.jupiter.api.Test;

class ExperimentalWarningTest {
    @Test
    void aWorldMadeExperimentalByDatapacksAloneIsCreatedWithoutTheWarning() {
        assertTrue(ExperimentalWarning.skip(Lifecycle.experimental(), false));
        assertTrue(ExperimentalWarning.skip(Lifecycle.stable().add(Lifecycle.experimental()), false));
    }

    @Test
    void aPlayerWhoChoseExperimentalFeaturesIsStillWarned() {
        assertFalse(ExperimentalWarning.skip(Lifecycle.experimental(), true));
    }

    @Test
    void theDeprecatedWarningAndAStableWorldAreLeftToVanilla() {
        assertFalse(ExperimentalWarning.skip(Lifecycle.deprecated(1), false));
        assertFalse(ExperimentalWarning.skip(Lifecycle.stable(), false));
    }
}
