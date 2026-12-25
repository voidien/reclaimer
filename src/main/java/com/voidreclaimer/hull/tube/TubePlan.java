package com.voidreclaimer.hull.tube;

import com.voidreclaimer.ship.PlotRoom;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Where a click with a tube's item would set a part down, and whether it can. A part joins the nearest open end of the tube clicked, or starts a
 * new tube straight out of the face of any other block; which way a bend or a crossing goes is the side of the middle the click was on.
 *
 * @param start   where the part's block 0, 0, 0 goes
 * @param missing the blocks still to be set: those that stand there already are not paid for again
 * @param why     why it can't be, or null
 */
public record TubePlan(TubeBlock block, int turn, BlockPos start, Map<BlockPos, BlockState> missing, @Nullable Refusal why) {
    /** Why a part can't be set down: a fixed set, each with a line for the player. */
    public enum Refusal {
        /** Something stands in the way, a body or a block. */
        BLOCKED("blocked"),
        /** Every end of the tube clicked has a part on it. */
        TAKEN("taken"),
        /** Only a section or a bend goes on a slanting end. */
        SLANTING("slanting");

        private final String key;

        Refusal(String key) {
            this.key = key;
        }

        public String key() {
            return "message.void_reclaimer.tube_" + key;
        }
    }

    /**
     * @param on     the block clicked
     * @param face   its side
     * @param at     where on it
     * @param blocks the block that makes each kind of part, in the width of the item in hand
     */
    public static TubePlan of(Level level, @Nullable Player player, BlockPos on, Direction face, Vec3 at, TubeKind kind, Function<TubeKind, TubeBlock> blocks) {
        BlockState clicked = level.getBlockState(on);
        TubeBlock wanted = blocks.apply(kind);
        if (!(clicked.getBlock() instanceof TubeBlock tube) || tube.part().width() != wanted.part().width()) {
            BlockPos first = clicked.canBeReplaced() ? on : on.relative(face);
            return joined(level, player, new TubePort(first, face, null), aim(at, first, face), kind, blocks);
        }
        if (tube.part().kind() == kind || kind == TubeKind.SECTION && tube.part().kind() == TubeKind.DIAGONAL || kind == TubeKind.BEND && tube.part().kind() == TubeKind.LONG_BEND) {
            TubePlan mended = check(level, player, tube, tube.turn(clicked), tube.start(on, clicked));
            if (!mended.missing.isEmpty() && mended.why == null) {
                return mended;
            }
        }
        Optional<TubePort> end = tube.ports(on, clicked).stream().filter(port -> !isTaken(level, port, wanted.part().width()))
                .min(Comparator.comparingDouble(port -> Vec3.atCenterOf(port.cell()).distanceToSqr(at)));
        if (end.isEmpty()) {
            return new TubePlan(wanted, 0, on, Map.of(), Refusal.TAKEN);
        }
        return joined(level, player, end.get(), aim(at, end.get().pos().relative(end.get().way(), -1), end.get().way()), kind, blocks);
    }

    /** From the middle of the tube to the click, across the way it runs. */
    private static Vec3 aim(Vec3 at, BlockPos middle, Direction way) {
        Vec3 from = at.subtract(Vec3.atCenterOf(middle));
        Vec3 along = Vec3.atLowerCornerOf(way.getNormal());
        return from.subtract(along.scale(from.dot(along)));
    }

    /** Whether a part of the same width joins {@code port} already. */
    static boolean isTaken(Level level, TubePort port, int width) {
        for (Direction side : Direction.values()) {
            if (side.getAxis() == port.way().getAxis()) {
                continue;
            }
            BlockPos wall = port.pos().relative(side, width / 2);
            BlockState state = level.getBlockState(wall);
            if (state.getBlock() instanceof TubeBlock tube && tube.part().width() == width && tube.ports(wall, state).contains(port.mate())) {
                return true;
            }
        }
        return false;
    }

    /** Where a part of {@code kind} goes on {@code port}, turned toward {@code aim}, and whether it can; for building in code. */
    public static TubePlan on(Level level, TubePort port, Vec3 aim, TubeKind kind, Function<TubeKind, TubeBlock> blocks) {
        return joined(level, null, port, aim, kind, blocks);
    }

    /** Sets what is missing, grown out from the hull aboard a ship ({@link PlotRoom}); how many blocks of it stand now, each to be paid for. */
    public int build(Level level) {
        return missing.size() - PlotRoom.fill(missing, (pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL)).size();
    }

    /** The end of this part that is not the one joined to {@code port}; null when it has no other. */
    @Nullable
    public TubePort end(TubePort port) {
        TubePort joined = port.mate();
        List<TubePort> ends = block.part().ports().stream().map(own -> own.turned(block.part().turns().get(turn), start)).filter(end -> !end.equals(joined)).toList();
        // Straight on, of a crossing's three.
        return ends.stream().filter(end -> end.way() == port.way()).findFirst().orElse(ends.isEmpty() ? null : ends.get(0));
    }

    private static TubePlan joined(Level level, @Nullable Player player, TubePort port, Vec3 aim, TubeKind kind, Function<TubeKind, TubeBlock> blocks) {
        Fit fit = fit(port, aim, kind, made -> blocks.apply(made).part());
        return fit == null ? new TubePlan(blocks.apply(kind), 0, port.pos(), Map.of(), Refusal.SLANTING) : check(level, player, blocks.apply(fit.kind()), fit.turn(), fit.start());
    }

    /** What part goes on an end, and how it lies. */
    record Fit(TubeKind kind, int turn, BlockPos start) {}

    /** The part of {@code kind} that goes on {@code port}, turned toward {@code aim}; null if none does. */
    @Nullable
    static Fit fit(TubePort port, Vec3 aim, TubeKind kind, Function<TubeKind, TubePart> parts) {
        TubeKind fits = kind;
        if (port.step() != null) {
            if (kind == TubeKind.SECTION) {
                fits = TubeKind.DIAGONAL;
            } else if (kind == TubeKind.BEND) {
                // The short bend ends a slanting run going on as it is, the long one half a step later going the way of the step.
                fits = aim.dot(Vec3.atLowerCornerOf(port.step().getNormal().subtract(port.way().getNormal()))) >= 0 ? TubeKind.LONG_BEND : TubeKind.BEND;
            } else {
                return null;
            }
        }
        TubePart part = parts.apply(fits);
        TubePort wanted = port.mate();
        Fit best = null;
        double nearest = Double.NEGATIVE_INFINITY;
        for (int turn = 0; turn < part.turns().size(); turn++) {
            TubeTurn way = part.turns().get(turn);
            for (TubePort own : part.ports()) {
                TubePort end = own.turned(way, Vec3i.ZERO);
                if (end.way() != wanted.way() || end.step() != wanted.step()) {
                    continue;
                }
                // A collar's box goes to the side clicked, a bend turns to it.
                Direction side = part.kind() == TubeKind.COLLAR ? way.turn(Direction.DOWN) : way.z();
                double toward = aim.dot(Vec3.atLowerCornerOf(side.getNormal()));
                if (part.kind() == TubeKind.CROSSING) {
                    // Any of its four ends may be the one that joins, so its own z says nothing: the ends beside that one do.
                    toward = part.ports().stream().map(each -> way.turn(each.way())).filter(beside -> beside.getAxis() != wanted.way().getAxis())
                            .mapToDouble(beside -> aim.dot(Vec3.atLowerCornerOf(beside.getNormal()))).max().orElse(0);
                }
                if (toward > nearest + 1e-6) {
                    nearest = toward;
                    best = new Fit(fits, turn, new BlockPos(wanted.cell().subtract(end.cell())));
                }
            }
        }
        return best;
    }

    private static TubePlan check(Level level, @Nullable Player player, TubeBlock block, int turn, BlockPos start) {
        Map<BlockPos, BlockState> missing = new LinkedHashMap<>();
        Refusal why = null;
        CollisionContext body = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        for (int spot = 0; spot < block.part().cells().size(); spot++) {
            BlockPos pos = start.offset(block.part().turns().get(turn).turn(block.part().cells().get(spot)));
            BlockState state = block.state(turn, spot);
            BlockState there = level.getBlockState(pos);
            if (there == state) {
                continue;
            }
            missing.put(pos, state);
            if (!there.canBeReplaced() || !PlotRoom.isOpen(level, pos) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.isUnobstructed(state, pos, body)
                    || player != null && !level.mayInteract(player, pos)) {
                why = Refusal.BLOCKED;
            }
        }
        return new TubePlan(block, turn, start, missing, why);
    }

    /** The edges of the part, from the corner of the block at {@link #start}, turned as it would lie. */
    public float[] edges() {
        return block.part().turns().get(turn).points(block.part().edges());
    }
}
