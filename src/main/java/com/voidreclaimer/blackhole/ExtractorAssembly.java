package com.voidreclaimer.blackhole;

import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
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
        player.displayClientMessage(result == Result.CASING_INCOMPLETE ? casingMessage(extractor)
                : Component.translatable("message.void_reclaimer.matter_extractor." + result.name().toLowerCase(Locale.ROOT)), true);
        return result;
    }

    /**
     * Why the casing does not form, naming the first cell without a casing block, from the bottom layer up and the near row out: in words, as
     * seen with the extractor toward the player, since a cell aboard a vessel has no coordinates a player can use. The cube's hidden middle
     * alone has a line of its own. With more than half of the casing missing, what the casing is.
     */
    public static Component casingMessage(MatterExtractorBlockEntity extractor) {
        String key = "message.void_reclaimer.matter_extractor.casing_";
        BlockPos pos = extractor.getBlockPos();
        Direction facing = extractor.facing();
        List<BlockPos> casing = ExtractorCasing.casing(pos, facing);
        List<BlockPos> missing = extractor.getLevel() instanceof ServerLevel level
                ? casing.stream().filter(cell -> !level.getBlockState(cell).is(ModBlocks.MATTER_EXTRACTOR_FRAME)).toList() : List.of();
        if (missing.isEmpty() || missing.size() * 2 > casing.size()) {
            return Component.translatable(key + "incomplete");
        }
        BlockPos first = missing.get(0);
        if (missing.size() == 1 && first.equals(ExtractorCasing.centre(pos, facing))) {
            return Component.translatable(key + "missing_middle");
        }
        BlockPos from = first.subtract(pos);
        Direction right = facing.getClockWise();
        int across = from.getX() * right.getStepX() + from.getZ() * right.getStepZ();
        int forward = from.getX() * facing.getStepX() + from.getZ() * facing.getStepZ();
        Component layer = Component.translatable(key + (from.getY() < 0 ? "bottom" : from.getY() > 0 ? "top" : "level"));
        Component row = Component.translatable(key + (forward == 0 ? "near" : forward == ExtractorCasing.HALF ? "between" : "far"));
        Component side = Component.translatable(key + (across < 0 ? "left" : across > 0 ? "right" : "centre"));
        return missing.size() == 1
                ? Component.translatable("message.void_reclaimer.matter_extractor.casing_missing_one", layer, row, side)
                : Component.translatable("message.void_reclaimer.matter_extractor.casing_missing", missing.size(), layer, row, side);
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
