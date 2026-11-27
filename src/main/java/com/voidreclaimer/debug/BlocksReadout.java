package com.voidreclaimer.debug;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code debug blocks <from> <to>} (the owner's yes of 2026-11-27 at a stretch's briefing): every block in a box that is not air, one a
 * line, with its place, its id, its state and, for a block entity that saves a {@code Speed} (every Create kinetic block does), that speed,
 * or that it is overstressed.
 * A rig built by hand in a replay could be read only one cell and one command at a time: 330 cells took four and a half minutes, and a
 * plain rock (no block entity) did not show at all, so a Mixer was once set on a rock nobody knew was there. Reads only.
 */
public final class BlocksReadout {
    private BlocksReadout() {}

    /** A box of more cells than this is refused: the answer would not fit a chat, and a slip of a digit would walk a region. */
    public static final int MOST_CELLS = 32_768;
    /** At most this many blocks are listed one a line; past it only the counts by block are given. */
    public static final int MOST_LINES = 150;

    /**
     * One block of the box. {@code speed} is the block entity's saved {@code Speed}, or null when there is none; {@code over} is its
     * network's stress and capacity while that network is overstressed, and null otherwise.
     */
    public record Found(BlockPos pos, String id, String state, @Nullable Float speed, @Nullable Stress over) {
        public Found(BlockPos pos, String id, String state, @Nullable Float speed) {
            this(pos, id, state, speed, null);
        }
    }

    /** An overstressed network's stress against its capacity, in SU. */
    public record Stress(float stress, float capacity) {}

    /**
     * The line for one block: "1728 -279 -3746 create:belt [slope=horizontal,part=middle] speed -16.0". A kinetic block stopped by
     * overstress keeps the speed it would turn at in its save, so its line says "overstressed, 352 of 230.4 SU" in that speed's place (row
     * {@code n1127f-blocks-says-overstressed}: a stopped Mixer read "speed 32.0").
     */
    public static String line(Found found) {
        return found.pos().getX() + " " + found.pos().getY() + " " + found.pos().getZ() + " " + found.id() + (found.state().isEmpty() ? "" : " [" + found.state() + "]")
                + (found.over() != null ? " overstressed, " + su(found.over().stress()) + " of " + su(found.over().capacity()) + " SU"
                        : found.speed() == null ? "" : String.format(Locale.ROOT, " speed %.1f", found.speed()));
    }

    /** A stress number as Create shows it: whole where it is whole, else to a tenth. */
    private static String su(float value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    /**
     * The whole answer: a head line with the count, then every block in the order given, or past {@link #MOST_LINES} the count of each
     * block id (most first, then by id) with the box of cells it was found in left to a smaller box.
     */
    public static List<String> lines(BlockPos from, BlockPos to, int cells, List<Found> found) {
        List<String> lines = new ArrayList<>();
        String box = from.getX() + " " + from.getY() + " " + from.getZ() + " to " + to.getX() + " " + to.getY() + " " + to.getZ();
        if (found.isEmpty()) {
            lines.add("No block but air in " + box + " (" + cells + " cells)");
            return lines;
        }
        lines.add(found.size() + (found.size() == 1 ? " block" : " blocks") + " in " + box + " (" + cells + " cells)" + (found.size() > MOST_LINES ? ", too many to list one a line: by block" : ":"));
        if (found.size() <= MOST_LINES) {
            found.forEach(one -> lines.add(line(one)));
            return lines;
        }
        Map<String, Integer> counts = new TreeMap<>();
        found.forEach(one -> counts.merge(one.id(), 1, Integer::sum));
        counts.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(entry -> lines.add(entry.getValue() + " " + entry.getKey()));
        return lines;
    }

    /** Reads the box from the level, in x, then y, then z order. */
    public static List<Found> read(ServerLevel level, BlockPos from, BlockPos to) {
        List<Found> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            String values = state.getValues().entrySet().stream().map(entry -> entry.getKey().getName() + "=" + net.minecraft.Util.getPropertyName(entry.getKey(), entry.getValue()))
                    .sorted().collect(Collectors.joining(","));
            Float speed = null;
            Stress over = null;
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity != null) {
                CompoundTag saved = entity.saveWithoutMetadata(level.registryAccess());
                if (saved.contains("Speed", Tag.TAG_ANY_NUMERIC)) {
                    speed = saved.getFloat("Speed");
                }
                if (entity instanceof KineticBlockEntity kinetic && kinetic.isOverStressed()) {
                    CompoundTag network = saved.getCompound("Network");
                    over = new Stress(network.getFloat("Stress"), network.getFloat("Capacity"));
                }
            }
            found.add(new Found(pos.immutable(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), values, speed, over));
        }
        found.sort(java.util.Comparator.<Found>comparingInt(one -> one.pos().getX()).thenComparingInt(one -> one.pos().getY()).thenComparingInt(one -> one.pos().getZ()));
        return found;
    }

    /** {@code debug blocks <from> <to>}. */
    public static int command(CommandSourceStack source, BlockPos a, BlockPos b) {
        BlockPos from = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos to = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        long cells = (long) (to.getX() - from.getX() + 1) * (to.getY() - from.getY() + 1) * (to.getZ() - from.getZ() + 1);
        if (cells > MOST_CELLS) {
            source.sendFailure(Component.literal("That box is " + cells + " cells; debug blocks reads at most " + MOST_CELLS + " (32 x 32 x 32)"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        if (!level.hasChunksAt(from, to)) {
            source.sendFailure(Component.literal("Part of that box is not loaded"));
            return 0;
        }
        List<Found> found = read(level, from, to);
        lines(from, to, (int) cells, found).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return found.size();
    }
}
