package com.voidreclaimer.replicator;

import net.minecraft.resources.ResourceLocation;

/**
 * The line that says what one placed block is, as against what a craft makes ("Eight plates"): the lang key it is read from. The Replicator's
 * detail box shows it first for a recipe whose first result is a block item and the language has the key (the owner's answer of 2026-11-23, row
 * {@code t1123a-what-it-is-choices}). Lang only: no recipe field carries it, and a resource pack may add the key for a block of its own. Pure, so
 * a unit test can name the key without a game.
 */
public final class WhatItIs {
    private WhatItIs() {}

    /** {@code replicator.<namespace>.what_it_is.<name>}, where the block item is {@code <namespace>:<name>}. */
    public static String key(ResourceLocation blockItemId) {
        return "replicator." + blockItemId.getNamespace() + ".what_it_is." + blockItemId.getPath();
    }
}
