package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hint.Hints;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The hint cards folded under the pinned objective (docs/design/ui.md, "Hints", sat-card-fold, 2026-12-20). */
class HintFoldsTest {
    private static final ResourceLocation LAUNCH = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "first_launch");
    private static final ResourceLocation FLIGHT = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "flight");
    private static final ResourceLocation SATELLITE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "first_satellite");

    @Test
    void theNewestFoldedShowsAndTheOneBeforeItComesBackWhenItGoes() {
        HintFolds folds = new HintFolds();
        assertNull(folds.newest());
        folds.fold(LAUNCH);
        folds.fold(FLIGHT);
        assertEquals(FLIGHT, folds.newest());
        folds.drop(FLIGHT);
        assertEquals(LAUNCH, folds.newest(), "the one folded before did not come back");
        folds.drop(LAUNCH);
        assertNull(folds.newest(), "a done hint's line stayed");
    }

    @Test
    void foldingAgainMakesItTheNewestOnce() {
        HintFolds folds = new HintFolds();
        folds.fold(LAUNCH);
        folds.fold(FLIGHT);
        folds.fold(LAUNCH);
        assertEquals(LAUNCH, folds.newest());
        assertEquals(2, folds.size(), "a hint folded twice took two places");
        folds.drop(LAUNCH);
        assertEquals(FLIGHT, folds.newest());
    }

    /** Only a hint whose until a mod registers folds: the server can say when that is met, so its line never stays for good. */
    @Test
    void onlyAHintWithARegisteredUntilFolds() {
        assertTrue(Hints.folds(Optional.of(SATELLITE), Set.of(SATELLITE)::contains));
        assertFalse(Hints.folds(Optional.empty(), Set.of(SATELLITE)::contains), "a hint with no until folded");
        assertFalse(Hints.folds(Optional.of(SATELLITE), Set.<ResourceLocation>of()::contains), "a hint whose until no mod registers folded");
    }
}
