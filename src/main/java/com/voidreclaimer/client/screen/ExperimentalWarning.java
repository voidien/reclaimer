package com.voidreclaimer.client.screen;

import com.mojang.serialization.Lifecycle;

/**
 * Whether creating a world skips vanilla's "Experimental Settings" warning (the owner, 2026-11-28, row
 * {@code n1128o-experimental-warning}: hide it with a client mixin, for every new world). Every datapack registry entry from a pack other
 * than vanilla's marks a world experimental, so with this mod (our dimensions, Create's worldgen) every new world raised it, and it said
 * nothing about the world the player chose. It is skipped when the world is experimental only for that reason: a player who turned on
 * vanilla's experimental features ("Experiments") still sees it, and the "deprecated" warning is left as it was. The mixin is
 * {@code WorldCreationWarningMixin}; NeoForge already marks a new experimental world as confirmed, so opening it later asks nothing.
 */
public final class ExperimentalWarning {
    private ExperimentalWarning() {}

    /**
     * True when the world goes on without the warning: its lifecycle is experimental, and the player did not choose experimental
     * features. {@code experimentsChosen} is {@code FeatureFlags.isExperimental} of the world's enabled features.
     */
    public static boolean skip(Lifecycle lifecycle, boolean experimentsChosen) {
        return lifecycle == Lifecycle.experimental() && !experimentsChosen;
    }
}
