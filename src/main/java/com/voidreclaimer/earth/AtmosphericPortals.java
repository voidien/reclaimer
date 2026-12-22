package com.voidreclaimer.earth;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The level-aware side of lighting an Atmospheric Portal: finding the frame and filling it. */
public final class AtmosphericPortals {
    private AtmosphericPortals() {}

    /**
     * The closed frame rectangle that has {@code clicked} in its ring, found from any empty block next to it, down to
     * {@link PortalShape#LIT_MIN_SIZE} (a lit ring smaller than the least to light is still found).
     */
    public static Optional<PortalShape.Rect> findFrame(Level level, BlockPos clicked) {
        return PortalShape.findAround(frame(level), empty(level), clicked);
    }

    /** Why the frame {@code clicked} belongs to does not light, when {@link #findFrame} finds none. */
    public static PortalShape.Problem problem(Level level, BlockPos clicked) {
        return PortalShape.problemAround(frame(level), empty(level), clicked);
    }

    /** The lowest block inside the whole ring {@code clicked} belongs to, which keeps it from lighting ({@link PortalShape#blockerAround}). */
    public static Optional<BlockPos> blocker(Level level, BlockPos clicked) {
        return PortalShape.blockerAround(frame(level), empty(level), clicked);
    }

    private static Predicate<BlockPos> frame(Level level) {
        return pos -> level.getBlockState(pos).is(ModBlocks.PORTAL_FRAMES);
    }

    private static Predicate<BlockPos> empty(Level level) {
        return pos -> {
            BlockState state = level.getBlockState(pos);
            return state.isAir() || state.is(ModBlocks.ATMOSPHERIC_PORTAL.get());
        };
    }

    /** The rectangle a lit portal pane belongs to, found from the pane's own axis. */
    public static Optional<PortalShape.Rect> rectAround(Level level, BlockPos pane) {
        BlockState state = level.getBlockState(pane);
        if (!state.is(ModBlocks.ATMOSPHERIC_PORTAL.get())) {
            return Optional.empty();
        }
        return PortalShape.find(frame(level), empty(level), pane, state.getValue(AtmosphericPortalBlock.AXIS));
    }

    /** Lights the frame that {@code clicked} belongs to, if it is big enough to light. True when a portal was made. */
    public static boolean tryLight(Level level, BlockPos clicked) {
        Optional<PortalShape.Rect> rect = findFrame(level, clicked);
        if (rect.isEmpty() || !PortalShape.lightable(rect.get())) {
            return false;
        }
        BlockState pane = ModBlocks.ATMOSPHERIC_PORTAL.get().defaultBlockState().setValue(AtmosphericPortalBlock.AXIS, rect.get().axis());
        rect.get().forEach(pos -> level.setBlock(pos, pane, Block.UPDATE_CLIENTS));
        return true;
    }
}
