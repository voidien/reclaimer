package com.voidreclaimer.hull;

import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;

/** One painted face in the world, a sheet's or a plate's side, and how it goes together with those of its kind beside it: lines that meet, and landing circles. */
interface PaintedFace {
    /** The place of the block it is part of. */
    BlockPos place();

    /** How it lies in the world. */
    Lying lies();

    Paint paint();

    /** Shows {@code paint} from now on, lying as it does. */
    void paint(Paint paint);

    /** The painted face of one kind that a block has, on the same side as the ones asked about; null where there is none, or nothing is loaded. */
    @FunctionalInterface
    interface Near {
        @Nullable
        PaintedFace at(BlockPos pos);
    }

    /** How {@code marking} goes on {@code facing} at {@code pos}: joined to its like beside it, else turned as {@code asked}. */
    static Lying lie(BlockPos pos, Direction facing, Marking marking, int asked, Near near) {
        int open = 0;
        for (int i = 0; i < 4; i++) {
            PaintedFace there = near.at(pos.relative(OnFace.world(facing, OnFace.SIDES[i])));
            if (there == null) {
                continue;
            }
            Marking beside = there.paint().marking();
            if (marking == Marking.LANDING_CIRCLE && beside == marking) {
                return there.lies();
            }
            boolean meets = (beside.arms(there.lies().turn(), there.lies().flipped()) & Marking.turned(1, i + 2)) != 0;
            if (!marking.line().isEmpty() && beside.line().equals(marking.line()) && meets) {
                open |= 1 << i;
            }
        }
        return new Lying(facing, marking.join(asked, open), false);
    }

    /** The landing circle's marking {@code across} to the right of {@code face} and {@code down} from it as that lies, if there is one that lies the same way. */
    @Nullable
    private static PaintedFace beside(PaintedFace face, Near near, int across, int down) {
        Lying lies = face.lies();
        PaintedFace there = near.at(face.place().relative(lies.right(), across).relative(lies.side(2), down));
        return there != null && there.lies().equals(lies) && there.paint().marking() == Marking.LANDING_CIRCLE ? there : null;
    }

    /** Makes one circle of {@code face}, a landing circle's marking just put on, and those round it that it fills a square with. */
    static void joinRing(PaintedFace face, Near near) {
        MarkRing place = MarkRing.square((across, down) -> {
            PaintedFace there = beside(face, near, across, down);
            return there == null ? null : there.paint().ring();
        });
        if (place == null) {
            return;
        }
        for (int down = 0; down < place.wide(); down++) {
            for (int across = 0; across < place.wide(); across++) {
                PaintedFace there = beside(face, near, across - place.across(), down - place.down());
                if (there != null) {
                    there.paint(there.paint().in(new MarkRing(place.wide(), across, down)));
                }
            }
        }
    }

    /** Dyes {@code face}, and all of the landing circle it is in. */
    static void dye(PaintedFace face, Near near, DyeColor to) {
        eachOfRing(face, near, each -> {
            if (each.paint().color() != to) {
                each.paint(each.paint().dyed(to));
            }
        });
    }

    private static void eachOfRing(PaintedFace face, Near near, Consumer<PaintedFace> each) {
        MarkRing own = face.paint().ring();
        for (int down = 0; down < own.wide(); down++) {
            for (int across = 0; across < own.wide(); across++) {
                boolean self = across == own.across() && down == own.down();
                PaintedFace there = self ? face : beside(face, near, across - own.across(), down - own.down());
                if (there != null && there.paint().ring().equals(new MarkRing(own.wide(), across, down))) {
                    each.accept(there);
                }
            }
        }
    }
}
