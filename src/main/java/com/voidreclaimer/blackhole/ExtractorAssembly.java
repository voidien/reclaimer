package com.voidreclaimer.blackhole;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Forms and sets down a Matter Extractor's casing (black holes Phase 6 PR 5), as a Spire's tower is assembled: forming needs every
 * {@link ExtractorCasing#casing} cell to hold a block tagged {@code void_reclaimer:matter_extractor_frame}. A formed extractor looks at its
 * casing every {@value MatterExtractorBlockEntity#CHECK_TICKS} ticks, and a broken one sets it down.
 */
public final class ExtractorAssembly {
    public enum Result { FORMED, SET_DOWN, CASING_INCOMPLETE, FAILED }

    private ExtractorAssembly() {}

    /** Sneak-use: form, or set down when formed, and tell the player what happened. */
    public static Result toggle(MatterExtractorBlockEntity extractor, Player player) {
        Result result = extractor.formed() ? setDown(extractor) : form(extractor);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.matter_extractor." + result.name().toLowerCase(Locale.ROOT)), true);
        return result;
    }

    public static Result form(MatterExtractorBlockEntity extractor) {
        if (!(extractor.getLevel() instanceof ServerLevel level)) {
            return Result.FAILED;
        }
        if (extractor.formed()) {
            return Result.FORMED;
        }
        if (missingCasing(level, extractor.getBlockPos(), extractor.facing()) != null) {
            return Result.CASING_INCOMPLETE;
        }
        extractor.setFormed(true);
        return Result.FORMED;
    }

    public static Result setDown(MatterExtractorBlockEntity extractor) {
        if (!(extractor.getLevel() instanceof ServerLevel)) {
            return Result.FAILED;
        }
        extractor.setFormed(false);
        return Result.SET_DOWN;
    }

    /** The first casing cell without a casing block, or null when the casing is whole. */
    @Nullable
    public static BlockPos missingCasing(ServerLevel level, BlockPos extractor, Direction facing) {
        for (BlockPos cell : ExtractorCasing.casing(extractor, facing)) {
            if (!level.getBlockState(cell).is(ModBlocks.MATTER_EXTRACTOR_FRAME)) {
                return cell;
            }
        }
        return null;
    }

    /** A formed extractor whose casing is broken is set down. */
    static void check(MatterExtractorBlockEntity extractor) {
        if (extractor.getLevel() instanceof ServerLevel level && extractor.formed()
                && missingCasing(level, extractor.getBlockPos(), extractor.facing()) != null) {
            setDown(extractor);
        }
    }
}
