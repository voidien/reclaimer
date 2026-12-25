package com.voidreclaimer.debug;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * What Create's goggles say about a block, as text, found by its place and not by a look (block-says-command): the readout behind
 * {@code /vrclient goggles}. A block aboard a vessel stands in the vessel's plot, so it is found there by the vessel's pose. It works on
 * either side's level, and reads only what is loaded. The overlay is the client's, so the command asks the client's block entities; the
 * GameTests ask the server's.
 */
public final class GogglesReadout {
    private GogglesReadout() {}

    /** A block entity and how far its middle is, in the world, from where the search began. */
    public record Found(BlockEntity entity, double distance) {}

    /** Every loaded block entity within {@code radius} blocks of {@code from}, in the world and aboard vessels, the nearest first. */
    public static List<Found> near(Level level, Vec3 from, double radius) {
        List<Found> found = new ArrayList<>();
        int chunks = ((int) radius >> 4) + 1;
        ChunkPos middle = new ChunkPos(BlockPos.containing(from));
        for (int x = -chunks; x <= chunks; x++) {
            for (int z = -chunks; z <= chunks; z++) {
                add(found, level.getChunkSource().getChunkNow(middle.x + x, middle.z + z), null, from, radius);
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (SubLevel ship : container.getAllSubLevels()) {
                for (var holder : ship.getPlot().getLoadedChunks()) {
                    add(found, holder.getChunk(), ship, from, radius);
                }
            }
        }
        found.sort(Comparator.comparingDouble(Found::distance));
        return found;
    }

    private static void add(List<Found> found, @Nullable LevelChunk chunk, @Nullable SubLevel ship, Vec3 from, double radius) {
        if (chunk == null) {
            return;
        }
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            Vec3 at = Vec3.atCenterOf(entity.getBlockPos());
            double distance = (ship == null ? at : ship.logicalPose().transformPosition(at)).distanceTo(from);
            if (distance <= radius) {
                found.add(new Found(entity, distance));
            }
        }
    }

    /** The lines for the nearest {@code block} within {@code radius} blocks of {@code from}, or none when no such block is loaded there. */
    public static List<String> nearest(Level level, Vec3 from, Block block, double radius) {
        List<Found> found = near(level, from, radius).stream().filter(one -> one.entity().getBlockState().is(block)).toList();
        return found.isEmpty() ? List.of()
                : lines(level, found.getFirst().entity().getBlockPos(), String.format(Locale.ROOT, ", %.1f blocks away, the nearest of %d", found.getFirst().distance(), found.size()));
    }

    /** The lines for the block at {@code pos}: a place in the world or in a vessel's plot, or a world place where a vessel's block is now. */
    public static List<String> at(Level level, BlockPos pos) {
        return lines(level, blockAt(level, pos), "");
    }

    /** {@code pos} when a block is there, else the place in its plot of the vessel's block that is there now, else {@code pos}. */
    public static BlockPos blockAt(Level level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (level.getBlockState(pos).isAir() && container != null && !Ships.inPlots(level, pos)) {
            for (SubLevel ship : container.getAllSubLevels()) {
                BlockPos aboard = BlockPos.containing(ship.logicalPose().transformPositionInverse(Vec3.atCenterOf(pos)));
                if (Ships.shipAt(level, aboard) == ship && !level.getBlockState(aboard).isAir()) {
                    return aboard;
                }
            }
        }
        return pos;
    }

    private static List<String> lines(Level level, BlockPos pos, String how) {
        var state = level.getBlockState(pos);
        Vec3 world = Ships.shipAt(level, pos) == null ? null : Ships.worldCentre(level, pos);
        List<String> lines = new ArrayList<>();
        lines.add("Goggles on " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + (world == null ? "" : String.format(Locale.ROOT, ", aboard a vessel, in the world %.1f %.1f %.1f", world.x, world.y, world.z)) + how + ":");
        // A part of a bigger machine sends the overlay to the block that speaks for it.
        BlockPos source = state.getBlock() instanceof IProxyHoveringInformation proxy ? proxy.getInformationSource(level, pos, state) : pos;
        BlockEntity entity = level.getBlockEntity(source);
        List<String> plain = says(entity, false);
        List<String> sneaking = says(entity, true);
        if (plain.isEmpty() && sneaking.isEmpty()) {
            lines.add("  nothing");
            return lines;
        }
        plain.forEach(line -> lines.add("  " + line));
        if (sneaking.equals(plain)) {
            lines.add("  (the same sneaking)");
        } else {
            lines.add("  sneaking:");
            sneaking.forEach(line -> lines.add("    " + line));
        }
        return lines;
    }

    /** What the overlay shows for {@code entity} to a player who wears goggles: the goggles' lines, then those a bare look gives too. */
    private static List<String> says(@Nullable BlockEntity entity, boolean sneaking) {
        List<Component> said = new ArrayList<>();
        if (entity instanceof IHaveGoggleInformation goggles) {
            List<Component> tooltip = new ArrayList<>();
            if (goggles.addToGoggleTooltip(tooltip, sneaking)) {
                said.addAll(tooltip);
            }
        }
        if (entity instanceof IHaveHoveringInformation hover) {
            List<Component> tooltip = new ArrayList<>();
            if (hover.addToTooltip(tooltip, sneaking)) {
                said.addAll(tooltip);
            }
        }
        return said.stream().map(line -> line.getString().strip()).filter(line -> !line.isEmpty()).toList();
    }
}
