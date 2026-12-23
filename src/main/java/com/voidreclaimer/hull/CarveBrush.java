package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import java.util.BitSet;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/** How much a {@link PlateCarverItem} cuts or fills at one click, round the piece aimed at: the parts a block of {@link Carving#PIECES} pieces falls into. */
public enum CarveBrush implements StringRepresentable {
    /** One piece. */
    PIECE,
    /** A cube a quarter of the block wide: two pieces. */
    QUARTER,
    /** A cube half the block wide: sixteen. */
    HALF,
    /** Every piece in line from left to right on the face looked at. */
    ROW,
    /** Every piece in line up and down on that face. */
    COLUMN,
    /** Every piece as deep in the block as the one aimed at, seen from that face. */
    LAYER,
    /** Cuts nothing: the carved block clicked is remembered ({@link CarvePattern}), and the carver is set to {@link #STAMP}. */
    COPY,
    /** Cuts a plain block to the remembered one's pieces, or puts all of those in an empty place. */
    STAMP;

    public static final Codec<CarveBrush> CODEC = StringRepresentable.fromEnum(CarveBrush::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String nameKey() {
        return "carve_brush.void_reclaimer." + getSerializedName();
    }

    /**
     * The places this takes round {@code piece} in a block whose pieces lie as {@code grid}'s do, clicked on a face across {@code face}, on which
     * left to right is {@code row}. All as the pieces stand facing north; whether a place is empty makes no difference here.
     */
    public BitSet round(Carving grid, int piece, Direction.Axis face, Direction.Axis row) {
        BitSet taken = new BitSet(Carving.PIECES);
        for (int other = 0; other < Carving.PIECES; other++) {
            boolean in = true;
            for (Direction.Axis axis : Direction.Axis.values()) {
                int size = grid.size(axis);
                int here = grid.place(piece, axis);
                int there = grid.place(other, axis);
                in &= switch (this) {
                    case PIECE -> here == there;
                    case QUARTER -> here * 4 / size == there * 4 / size;
                    case HALF -> here * 2 / size == there * 2 / size;
                    case ROW -> axis == row || here == there;
                    case COLUMN -> axis != row && axis != face || here == there;
                    case LAYER -> axis != face || here == there;
                    case COPY, STAMP -> true;
                };
            }
            taken.set(other, in);
        }
        return taken;
    }
}
