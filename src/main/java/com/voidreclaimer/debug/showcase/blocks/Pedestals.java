package com.voidreclaimer.debug.showcase.blocks;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Tour;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * A gallery's layout: its pieces on pale plates every 3 blocks, in rows of 12 from the front, each row centred, and a Holo Projector behind
 * the middle of every few pieces naming them left to right. The room is as deep as its rows need, so a gallery that gains blocks grows.
 */
final class Pedestals {
    static final int PER_ROW = 12;
    static final int PITCH = 3;
    static final int ROW_PITCH = 6;
    /** From the room's front edge to its first row: the label and chest stand at 2. */
    static final int FRONT = 7;
    static final int HALF_X = 20;
    private static final float TEXT_HEIGHT = 2.5f;

    /** How a piece goes down. */
    enum Kind {
        /** Its blocks, placed with updates so they join. */
        BLOCK,
        /** Held in a glow item frame on a pale block: placing it would change the world. */
        FRAME,
        /** Placed as a player would, clicking the plate under it: a door's two halves. */
        USE
    }

    /** What a piece needs after its block is down, and how to tell it worked: a chest's items, a tank's fluid. */
    interface Fill {
        void fill(ServerLevel level, BlockPos at);

        /** What is wrong with it, or null. */
        @Nullable
        String problem(ServerLevel level, BlockPos at);
    }

    /**
     * One thing on show. {@code spots} are where {@code state} goes from the piece's place on its plate, the first at (0, 0, 0); those at
     * y 0 get a plate of their own.
     */
    record Piece(String name, Kind kind, BlockState state, List<BlockPos> spots, @Nullable Fill fill) {
        static Piece block(String name, BlockState state) {
            return new Piece(name, Kind.BLOCK, state, List.of(BlockPos.ZERO), null);
        }
    }

    private final List<Piece> pieces;
    /** Pieces a projector names. */
    private final int perLabel;

    Pedestals(List<Piece> pieces, int perLabel) {
        this.pieces = List.copyOf(pieces);
        this.perLabel = perLabel;
    }

    List<Piece> pieces() {
        return pieces;
    }

    static int rows(int pieces) {
        return Math.max(1, (pieces + PER_ROW - 1) / PER_ROW);
    }

    /** How far the room reaches to the front and back for {@code rows} rows: the front gap, the rows, a projector and a step behind. */
    static int halfDepth(int rows) {
        return (FRONT + ROW_PITCH * (rows - 1) + 5 + 1) / 2;
    }

    static Footprint footprint(int pieces) {
        int half = halfDepth(rows(pieces));
        return new Footprint(-HALF_X, -2, -half, HALF_X, 6, half);
    }

    /**
     * Where piece {@code i} stands, from the anchor: on its plate, a block above the floor. The visitor stands at the front (north) looking
     * south, so their left is east: a row runs from east to west, the order its projectors name it "left to right".
     */
    BlockPos place(int i) {
        int row = i / PER_ROW;
        int column = i % PER_ROW;
        int inRow = Math.min(PER_ROW, pieces.size() - row * PER_ROW);
        int x = PITCH * (inRow - 1) / 2 - PITCH * column;
        int z = -halfDepth(rows(pieces.size())) + FRONT + ROW_PITCH * row;
        return new BlockPos(x, 1, z);
    }

    /** Where a framed piece's frame hangs: on the front of its pale block, toward the visitor. */
    static BlockPos framePlace(BlockPos place) {
        return place.north();
    }

    void plan(Site site, Plan plan) {
        plan.floor(HALF_X, halfDepth(rows(pieces.size())));
        BlockState plate = plate();
        List<Placed> blocks = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            BlockPos place = place(i);
            for (BlockPos spot : piece.spots()) {
                if (spot.getY() == 0) {
                    blocks.add(new Placed(place.offset(spot).below(), plate));
                }
            }
            switch (piece.kind()) {
                case BLOCK -> piece.spots().forEach(spot -> blocks.add(new Placed(place.offset(spot), piece.state())));
                case FRAME -> blocks.add(new Placed(place, plate));
                case USE -> { }
            }
        }
        plan.blocks(blocks);
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            BlockPos place = place(i);
            if (piece.kind() == Kind.USE) {
                plan.useItem(place, new ItemStack(piece.state().getBlock()), Direction.UP);
            } else if (piece.kind() == Kind.FRAME) {
                ItemStack shown = new ItemStack(piece.state().getBlock());
                plan.spawn("a frame with " + piece.name(), at -> {
                    GlowItemFrame frame = new GlowItemFrame(at.level(), at.at(framePlace(place)), Direction.NORTH);
                    frame.setItem(shown.copy(), false);
                    return frame;
                });
            }
        }
        if (pieces.stream().anyMatch(piece -> piece.fill() != null)) {
            // A tank or chest works out what it is in its first ticks.
            plan.waitTicks(2);
            plan.then("fill the pieces", at -> {
                for (int i = 0; i < pieces.size(); i++) {
                    if (pieces.get(i).fill() != null) {
                        pieces.get(i).fill().fill(at.level(), at.at(place(i)));
                    }
                }
            });
        }
        plan.then("name the pieces", this::label);
    }

    /** A projector behind the middle of each group, naming its pieces left to right. */
    private void label(Site site) {
        for (int first = 0; first < pieces.size(); first += perLabel) {
            int last = Math.min(pieces.size(), first + perLabel) - 1;
            // A group never spans two rows: a row holds a whole number of groups.
            HoloProjectorBlockEntity holo = Labels.projector(site, site.at(projectorPlace(first, last)));
            holo.setLines(lines(first, last));
            holo.setBillboard(true);
            holo.setHeight(TEXT_HEIGHT);
        }
    }

    private BlockPos projectorPlace(int first, int last) {
        return place((first + last) / 2).below().south();
    }

    private List<String> lines(int first, int last) {
        List<String> lines = new ArrayList<>();
        if (last > first) {
            lines.add("Left to right:");
        }
        for (int i = first; i <= last; i++) {
            lines.add(pieces.get(i).name());
        }
        return lines;
    }

    /** Which piece stands at {@code rel} (from the anchor): on one of its blocks or its plate; -1 for none. */
    int pieceAt(BlockPos rel) {
        for (int i = 0; i < pieces.size(); i++) {
            BlockPos place = place(i);
            for (BlockPos spot : pieces.get(i).spots()) {
                BlockPos at = place.offset(spot);
                if (at.equals(rel) || spot.getY() == 0 && at.below().equals(rel)) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * The name of the piece at {@code at}, lit in {@link Tour#WHAT_LIT} on its projector, every other line the projectors show plain again so only
     * the last piece asked about stands out; empty when no piece stands there.
     */
    Optional<String> what(Site site, BlockPos at) {
        int piece = pieceAt(at.subtract(site.anchor()));
        if (piece < 0) {
            return Optional.empty();
        }
        for (int first = 0; first < pieces.size(); first += perLabel) {
            int last = Math.min(pieces.size(), first + perLabel) - 1;
            if (!(site.level().getBlockEntity(site.at(projectorPlace(first, last))) instanceof HoloProjectorBlockEntity holo)) {
                continue;
            }
            List<String> texts = lines(first, last);
            holo.setLines(texts);
            if (piece < first || piece > last) {
                continue;
            }
            // The piece's own text is one of the last, after the heading; a long name wraps onto more than one line.
            int mine = texts.size() - 1 - (last - piece);
            int line = 0;
            for (int t = 0; t < mine; t++) {
                line += HoloText.wrap(texts.get(t)).size();
            }
            for (String part : HoloText.wrap(texts.get(mine))) {
                holo.setLine(line++, part, Tour.WHAT_LIT);
            }
        }
        return Optional.of(pieces.get(piece).name());
    }

    /** What is missing: every piece must be where it was meant to go, and every projector must name its group in plain words. */
    List<String> check(Site site) {
        ServerLevel level = site.level();
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            BlockPos at = site.at(place(i));
            switch (piece.kind()) {
                case BLOCK -> {
                    for (BlockPos spot : piece.spots()) {
                        BlockState found = level.getBlockState(at.offset(spot));
                        boolean axis = !piece.state().hasProperty(BlockStateProperties.AXIS)
                                || found.hasProperty(BlockStateProperties.AXIS) && found.getValue(BlockStateProperties.AXIS) == piece.state().getValue(BlockStateProperties.AXIS);
                        if (!found.is(piece.state().getBlock()) || !axis) {
                            problems.add(piece.name() + " is not at " + at.offset(spot).toShortString() + ": " + found);
                        }
                    }
                }
                case USE -> {
                    BlockState lower = level.getBlockState(at);
                    BlockState upper = level.getBlockState(at.above());
                    boolean whole = lower.is(piece.state().getBlock()) && (!piece.state().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                            || lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER && upper.is(piece.state().getBlock())
                            && upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER);
                    if (!whole) {
                        problems.add(piece.name() + " is not whole at " + at.toShortString() + ": " + lower + " under " + upper);
                    }
                }
                case FRAME -> {
                    BlockPos framed = site.at(framePlace(place(i)));
                    boolean held = !level.getEntitiesOfClass(GlowItemFrame.class, new AABB(framed),
                            frame -> frame.getItem().is(piece.state().getBlock().asItem())).isEmpty();
                    if (!held) {
                        problems.add("no glow item frame with " + piece.name() + " at " + framed.toShortString());
                    }
                }
            }
            if (piece.fill() != null) {
                String problem = piece.fill().problem(level, at);
                if (problem != null) {
                    problems.add(piece.name() + ": " + problem);
                }
            }
        }
        for (int first = 0; first < pieces.size(); first += perLabel) {
            int last = Math.min(pieces.size(), first + perLabel) - 1;
            BlockPos at = site.at(projectorPlace(first, last));
            if (!(level.getBlockEntity(at) instanceof HoloProjectorBlockEntity holo) || holo.display().lines().isEmpty()) {
                problems.add("no projector naming " + pieces.get(first).name() + " at " + at.toShortString());
            } else {
                for (HoloDisplay.Line line : holo.display().lines()) {
                    if (line.text().contains("void_reclaimer.") || line.text().contains("create.")) {
                        problems.add("a projector shows a key, not a name: " + line.text());
                    }
                }
            }
        }
        return problems;
    }

    private static BlockState plate() {
        return ModBlocks.HULL.get(HullGrade.PALE.name()).block().get().defaultBlockState();
    }
}
