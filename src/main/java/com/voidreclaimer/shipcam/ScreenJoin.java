package com.voidreclaimer.shipcam;

import com.voidreclaimer.control.LoadedNow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Video Screens joining and coming apart in a level ({@link ScreenRules} has the rules): a screen placed by a player joins the screens
 * beside it ({@link #placed}); a screen broken leaves the rest of its joined screen cut into rectangles ({@link #removed}); and a screen
 * whose neighbour changed looks a tick later whether every screen of its joined screen still stands, and cuts it to what does if not
 * ({@link #check}: a Create contraption or a Sable split that took part of it). Loading never joins or cuts, so a screen aboard a ship
 * comes back as it was saved. Server side.
 */
public final class ScreenJoin {
    /** The most joins one placed screen makes: each join makes it bigger, up to the cap's 48 screens, so this is never reached. */
    private static final int MOST_JOINS = 64;
    /** The four ways along the plane, in the order a placed screen tries them: left, right, down, up. */
    private static final int[][] WAYS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private ScreenJoin() {}

    /** The plane column of {@code pos} for a screen in {@code state}: counting to the viewer's right ({@link ScreenPlane#column}). */
    static int column(BlockState state, BlockPos pos) {
        return ScreenPlane.column(state.getValue(VideoScreenBlock.FACE), state.getValue(VideoScreenBlock.FACING), pos.getX(), pos.getY(), pos.getZ());
    }

    /** The plane row of {@code pos} for a screen in {@code state}: counting toward the picture's up edge ({@link ScreenPlane#row}). */
    static int row(BlockState state, BlockPos pos) {
        return ScreenPlane.row(state.getValue(VideoScreenBlock.FACE), state.getValue(VideoScreenBlock.FACING), pos.getX(), pos.getY(), pos.getZ());
    }

    /** The joined screen {@code screen} says it is part of, in plane cells. */
    static ScreenRules.Rect rectOf(VideoScreenBlockEntity screen) {
        BlockPos pos = screen.getBlockPos();
        BlockState state = screen.getBlockState();
        return new ScreenRules.Rect(column(state, pos) - screen.column(), row(state, pos) - screen.row(), screen.wide(), screen.high());
    }

    /** The place of plane cell ({@code column}, {@code row}) in the plane of the screen at {@code from}. */
    static BlockPos at(BlockState state, BlockPos from, int column, int row) {
        return from.relative(VideoScreenBlock.right(state), column - column(state, from)).relative(VideoScreenBlock.up(state), row - row(state, from));
    }

    /** The screen at {@code pos}, hanging and facing the same way as {@code state}, if its chunk is loaded now; else null. */
    @Nullable
    static VideoScreenBlockEntity screenAt(Level level, BlockPos pos, BlockState state) {
        if (LoadedNow.blockEntity(level, pos) instanceof VideoScreenBlockEntity screen
                && screen.getBlockState().getBlock() == state.getBlock()
                && ScreenPlane.samePicture(screen.getBlockState().getValue(VideoScreenBlock.FACE), screen.getBlockState().getValue(VideoScreenBlock.FACING),
                        state.getValue(VideoScreenBlock.FACE), state.getValue(VideoScreenBlock.FACING))) {
            return screen;
        }
        return null;
    }

    /** Writes {@code rect} and {@code feed} into every screen of it that stands, each with its own place in it. */
    static void write(Level level, BlockState state, BlockPos from, ScreenRules.Rect rect, int feed) {
        for (int[] cell : rect.cells()) {
            VideoScreenBlockEntity screen = screenAt(level, at(state, from, cell[0], cell[1]), state);
            if (screen != null) {
                screen.set(rect.wide(), rect.high(), cell[0] - rect.column(), cell[1] - rect.row(), feed);
            }
        }
    }

    /**
     * A player placed the screen {@code screen}: it starts as a screen on its own (an item that carried another's saved place has it
     * forgotten; a feed it carried stays), then joins the joined screen beside it, left, right, below or above, while the two make one
     * rectangle within the cap. Two with different feeds keep the bigger one's, the one already there on a tie.
     */
    public static void placed(VideoScreenBlockEntity screen) {
        Level level = screen.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = screen.getBlockState();
        BlockPos pos = screen.getBlockPos();
        screen.set(1, 1, 0, 0, screen.feed());
        for (int joins = 0; joins < MOST_JOINS; joins++) {
            ScreenRules.Rect mine = rectOf(screen);
            boolean joined = false;
            for (int[] way : WAYS) {
                int column = way[0] < 0 ? mine.column() - 1 : way[0] > 0 ? mine.column() + mine.wide() : mine.column();
                int row = way[1] < 0 ? mine.row() - 1 : way[1] > 0 ? mine.row() + mine.high() : mine.row();
                VideoScreenBlockEntity beside = screenAt(level, at(state, pos, column, row), state);
                if (beside == null) {
                    continue;
                }
                ScreenRules.Rect theirs = rectOf(beside);
                ScreenRules.Rect both = ScreenRules.merge(mine, theirs);
                if (both != null) {
                    write(level, state, pos, both, ScreenRules.joinedFeed(beside.feed(), theirs.area(), screen.feed(), mine.area()));
                    joined = true;
                    break;
                }
            }
            if (!joined) {
                return;
            }
        }
    }

    /** The screen {@code gone} at {@code pos} was broken: the rest of its joined screen is cut into rectangles, each keeping the feed. */
    public static void removed(Level level, BlockPos pos, VideoScreenBlockEntity gone) {
        ScreenRules.Rect rect = rectOf(gone);
        if (rect.area() == 1) {
            return;
        }
        recut(level, gone.getBlockState(), pos, rect, gone.feed(), Set.of(ScreenRules.key(column(gone.getBlockState(), pos), row(gone.getBlockState(), pos))));
    }

    /**
     * A neighbour of the screen at {@code pos} changed, a tick ago: if every screen its joined screen counts stands and still counts the
     * same joined screen, nothing; if one is missing, the joined screen is cut to those standing. A joined screen not all loaded now is
     * left as it is (the rest may be on its way: a chunk at the edge of sight, a ship's plot loading).
     */
    public static void check(Level level, BlockPos pos) {
        if (!(LoadedNow.blockEntity(level, pos) instanceof VideoScreenBlockEntity screen) || (screen.wide() == 1 && screen.high() == 1)) {
            return;
        }
        BlockState state = screen.getBlockState();
        ScreenRules.Rect rect = rectOf(screen);
        for (int[] cell : rect.cells()) {
            if (!LoadedNow.loaded(level, at(state, pos, cell[0], cell[1]))) {
                return;
            }
        }
        if (standing(level, state, pos, rect).size() < rect.area()) {
            recut(level, state, pos, rect, screen.feed(), Set.of());
        }
    }

    /** The cells of {@code rect} whose screen stands and counts {@code rect} as its joined screen. */
    private static Set<Long> standing(Level level, BlockState state, BlockPos from, ScreenRules.Rect rect) {
        Set<Long> standing = new HashSet<>();
        for (int[] cell : rect.cells()) {
            VideoScreenBlockEntity screen = screenAt(level, at(state, from, cell[0], cell[1]), state);
            if (screen != null && rectOf(screen).equals(rect)) {
                standing.add(ScreenRules.key(cell[0], cell[1]));
            }
        }
        return standing;
    }

    private static void recut(Level level, BlockState state, BlockPos from, ScreenRules.Rect rect, int feed, Set<Long> leaving) {
        Set<Long> standing = standing(level, state, from, rect);
        standing.removeAll(leaving);
        for (ScreenRules.Rect piece : ScreenRules.pieces(rect, standing)) {
            write(level, state, from, piece, feed);
        }
    }

    /** Every screen of the joined screen {@code screen} is part of that stands, it among them. */
    public static List<VideoScreenBlockEntity> screensOf(VideoScreenBlockEntity screen) {
        List<VideoScreenBlockEntity> screens = new ArrayList<>();
        Level level = screen.getLevel();
        if (level == null) {
            return screens;
        }
        ScreenRules.Rect rect = rectOf(screen);
        for (int[] cell : rect.cells()) {
            VideoScreenBlockEntity one = screenAt(level, at(screen.getBlockState(), screen.getBlockPos(), cell[0], cell[1]), screen.getBlockState());
            if (one != null && rectOf(one).equals(rect)) {
                screens.add(one);
            }
        }
        return screens;
    }

    /**
     * The bottom-left screen of the joined screen {@code screen} is part of, the one that keeps and draws its scene, if it stands, is
     * loaded and counts the same joined screen; else null.
     */
    @Nullable
    public static VideoScreenBlockEntity origin(VideoScreenBlockEntity screen) {
        if (screen.drawsPicture()) {
            return screen;
        }
        Level level = screen.getLevel();
        if (level == null) {
            return null;
        }
        ScreenRules.Rect rect = rectOf(screen);
        VideoScreenBlockEntity first = screenAt(level, at(screen.getBlockState(), screen.getBlockPos(), rect.column(), rect.row()), screen.getBlockState());
        return first != null && rectOf(first).equals(rect) ? first : null;
    }

    /** Sets the joined screen's feed ({@link ScreenRules#feed}: 0 or below clears it), in every screen of it. Server side. */
    public static void setFeed(VideoScreenBlockEntity screen, int asked) {
        int feed = ScreenRules.feed(asked);
        for (VideoScreenBlockEntity one : screensOf(screen)) {
            one.set(one.wide(), one.high(), one.column(), one.row(), feed);
        }
    }
}
