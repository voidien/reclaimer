package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug use <pos> [sneak]} (i174, 2026-11-12): uses a block as the player would with what its main hand holds, sneaking or not,
 * from wherever the player is. In zero-G Shift thrusts, so a sneak-use done with real keys drifts off the block before the click; here
 * the server does the use itself, on the block's face nearest the player's eyes, with no reach check. Only the server's half of a use
 * runs: a menu opens as usual, but anything a block does on the client alone (a client-only screen, a swing) does not happen.
 * A world position over a ship's block (a station's or a vessel's, whose blocks live in their plots and read air in the world) uses
 * that block, found in the ship's plot (the owner's Build it on n1213a-idea-debug-use-plot).
 * <p>Faces (aim-face, 2026-12-20): {@code debug use <pos> <face>} uses the named face and refuses when it is buried; with no face named
 * the use takes the open face nearest the eyes ({@link FaceChoice}), no longer a buried one, which on rough rock missed the place and
 * the use. {@code debug faces <pos>} says which faces are open and which one the use would take.
 */
public final class DebugUse {
    private DebugUse() {}

    /** The faces of the block at {@code pos} whose neighbour is air or can be replaced: the ones a click can reach. */
    public static Set<Direction> open(Level level, BlockPos pos) {
        Set<Direction> open = EnumSet.noneOf(Direction.class);
        for (Direction face : Direction.values()) {
            BlockState beside = level.getBlockState(pos.relative(face));
            if (beside.isAir() || beside.canBeReplaced()) {
                open.add(face);
            }
        }
        return open;
    }

    /** Where a command's block really is (the plot's block for a ship's, else the world's), the eyes in that frame, and what to add to its line. */
    private record Target(BlockPos pos, Vec3 eyes, String where) {}

    private static Target target(ServerPlayer player, BlockPos pos) {
        InPlot plot = inPlot(player.serverLevel(), pos);
        if (plot == null) {
            return new Target(pos, player.getEyePosition(), "");
        }
        // The face and the hit are worked out in the plot, where the block is: the eyes are turned into the ship's frame first.
        Vec3 eyes = plot.ship().logicalPose().transformPositionInverse(player.getEyePosition());
        String ship = plot.ship().getName() == null ? plot.ship().getUniqueId().toString() : plot.ship().getName();
        return new Target(plot.pos(), eyes, String.format(Locale.ROOT, " (the ship %s's block at world %d %d %d)", ship, pos.getX(), pos.getY(), pos.getZ()));
    }

    private static String at(BlockPos pos) {
        return String.format(Locale.ROOT, "%d %d %d", pos.getX(), pos.getY(), pos.getZ());
    }

    private static String names(Set<Direction> faces) {
        return faces.isEmpty() ? "none" : String.join(", ", faces.stream().map(Direction::getName).toList());
    }

    /** A world position's block in a ship's plot: where it is there, and the ship. */
    public record InPlot(BlockPos pos, ServerSubLevel ship) {}

    /**
     * The block of a ship over the world position {@code pos}, read in that ship's plot, or null when the world's own block there is not
     * air or no ship has a block there. Where two ships' blocks meet the point, the first found wins.
     */
    @Nullable
    public static InPlot inPlot(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) {
            return null;
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        for (SubLevel sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            BlockPos local = BlockPos.containing(ship.logicalPose().transformPositionInverse(centre));
            if (!level.getBlockState(local).isAir() && Ships.shipAt(level, local) == ship) {
                return new InPlot(local, ship);
            }
        }
        return null;
    }

    /** Uses the block on the open face nearest the eyes and says what came of it; {@code sneak} holds Shift for the use alone. */
    public static int command(CommandSourceStack source, ServerPlayer player, BlockPos pos, boolean sneak) {
        return command(source, player, pos, null, sneak);
    }

    /**
     * Uses the block on {@code asked}, or with none on the open face nearest the eyes, and says what came of it; a named face that is
     * buried is refused, naming what stands against it and the faces that are open.
     */
    public static int command(CommandSourceStack source, ServerPlayer player, BlockPos pos, @Nullable Direction asked, boolean sneak) {
        ServerLevel level = player.serverLevel();
        Target target = target(player, pos);
        Set<Direction> open = open(level, target.pos());
        Direction face = FaceChoice.forUse(target.eyes(), target.pos(), open, asked);
        if (face == null) {
            BlockPos beside = target.pos().relative(asked);
            source.sendFailure(Component.literal(String.format(Locale.ROOT, "Not used: the %s face of %s at %s%s is buried (%s at %s stands against it); open faces: %s",
                    asked.getName(), level.getBlockState(target.pos()).getBlock().getName().getString(), at(target.pos()), target.where(),
                    level.getBlockState(beside).getBlock().getName().getString(), at(beside), names(open))));
            return 0;
        }
        return use(source, player, level, target.pos(), face, sneak, target.where() + (open.isEmpty() ? " (every face is buried)" : ""));
    }

    /** {@code debug faces <pos>}: each face of the block, nearest the eyes first, open or buried, and the one {@code debug use} takes. */
    public static int faces(CommandSourceStack source, ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        Target target = target(player, pos);
        List<Direction> order = FaceChoice.byNearness(target.eyes(), target.pos());
        Set<Direction> open = open(level, target.pos());
        Map<Direction, String> buried = new LinkedHashMap<>();
        for (Direction face : order) {
            if (!open.contains(face)) {
                buried.put(face, level.getBlockState(target.pos().relative(face)).getBlock().getName().getString());
            }
        }
        String line = String.format(Locale.ROOT, "Faces of %s at %s%s, nearest your eyes first: %s",
                level.getBlockState(target.pos()).getBlock().getName().getString(), at(target.pos()), target.where(), FaceChoice.facesLine(order, buried));
        source.sendSuccess(() -> Component.literal(line), false);
        return open.size();
    }

    /** The world point at the centre of the block's {@code face} for {@code debug look <pos> <face>}, through a ship's frame for a ship's block. */
    public static Vec3 faceCentre(ServerLevel level, BlockPos pos, Direction face) {
        InPlot plot = inPlot(level, pos);
        if (plot == null) {
            return FaceChoice.centre(pos, face);
        }
        return plot.ship().logicalPose().transformPosition(FaceChoice.centre(plot.pos(), face));
    }

    /** Whether the block's {@code face} is open, read where the block is (a ship's plot for a ship's block). */
    public static boolean isOpen(ServerLevel level, BlockPos pos, Direction face) {
        InPlot plot = inPlot(level, pos);
        return open(level, plot == null ? pos : plot.pos()).contains(face);
    }

    private static int use(CommandSourceStack source, ServerPlayer player, ServerLevel level, BlockPos pos, Direction face, boolean sneak,
                           String where) {
        Vec3 point = FaceChoice.centre(pos, face);
        BlockHitResult hit = new BlockHitResult(point, face, pos, false);
        String block = level.getBlockState(pos).getBlock().getName().getString();
        boolean was = player.isShiftKeyDown();
        InteractionResult result;
        player.setShiftKeyDown(sneak);
        try {
            result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        } finally {
            player.setShiftKeyDown(was);
        }
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Used %s at %d %d %d%s on its %s face%s: %s", block,
                pos.getX(), pos.getY(), pos.getZ(), where, face.getName(), sneak ? ", sneaking" : "", result.name().toLowerCase(Locale.ROOT))), false);
        return result.consumesAction() ? 1 : 0;
    }
}
