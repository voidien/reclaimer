package com.voidreclaimer.compat.jade;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;

/**
 * The Jade line on a worn block (the owner's idea n1117k-wear-jade): its stage of block wear, which the cracks show ({@code
 * WearGhostRenderer}), in words. Kept apart from Jade's classes so a unit test reads it.
 */
final class WearCondition {
    private WearCondition() {}

    /** The line's lang key for a block at {@code stage}; null for a whole block, which says nothing. */
    @Nullable
    static String key(int stage) {
        return switch (stage) {
            case BlockWearStage.WORN -> "jade.void_reclaimer.wear.worn";
            case BlockWearStage.DAMAGED -> "jade.void_reclaimer.wear.damaged";
            case BlockWearStage.FAILING -> "jade.void_reclaimer.wear.failing";
            default -> null;
        };
    }

    /** The colour of the line: yellow worn, gold damaged, red failing. */
    static ChatFormatting colour(int stage) {
        return stage >= BlockWearStage.FAILING ? ChatFormatting.RED : stage == BlockWearStage.DAMAGED ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
    }
}
