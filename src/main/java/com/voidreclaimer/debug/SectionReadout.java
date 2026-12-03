package com.voidreclaimer.debug;

import com.voidreclaimer.mixin.LevelChunkSectionAccessor;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.SectionChanges;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * {@code /void_reclaimer debug section [pos]} (row n1201d-debug-section-count, the reviewer's idea on parked-sweep-rest): read only, the
 * 16-block chunk section holding the block under the crosshair, or at {@code pos}: its section coordinates and block bounds, whether it
 * lies in the world or in a ship's plot (and which ship), its count of block changes ({@link SectionChanges}, the count a parked big body's
 * rest compares, {@code space/hold/RestSweep}), whether it holds only air (what lets a rest go on while its deck moves through empty space)
 * and how many of its blocks are not air, counted anew from its blocks beside the count the section keeps. The section is read as it is
 * loaded: an unloaded chunk is never loaded for it.
 */
public final class SectionReadout {
    private SectionReadout() {}

    /**
     * What was read of one section. {@code where} is "in the world", "in the plot of ship ..." or the plots with no ship; {@code kept} is the
     * section's own count of blocks that are not air (what {@code hasOnlyAir} reads), {@code counted} the same counted anew from its states;
     * {@code object} is the section object's identity hash, which changes when the section is loaded or made anew.
     */
    public record Read(int x, int y, int z, String where, int changes, boolean onlyAir, int kept, int counted, int object) {}

    /** The lines for a section read. */
    public static List<String> lines(Read read) {
        List<String> lines = new ArrayList<>();
        lines.add(head(read.x(), read.y(), read.z()) + ", " + read.where());
        lines.add("  changes: " + read.changes() + " (blocks set to another state since this section was made, loaded or read from the server)");
        lines.add("  only air: " + (read.onlyAir() ? "yes" : "no") + ", " + read.kept() + (read.kept() == 1 ? " block" : " blocks") + " not air"
                + (read.counted() == read.kept() ? "" : " (counted anew from its blocks: " + read.counted() + ")"));
        lines.add("  object " + String.format(Locale.ROOT, "%08x", read.object()) + " (a section loaded or made anew is another object, counted from 0)");
        return lines;
    }

    /** "Section 12 3 -5 (blocks 192 48 -80 to 207 63 -65)". */
    static String head(int x, int y, int z) {
        return "Section " + x + " " + y + " " + z + " (blocks " + (x << 4) + " " + (y << 4) + " " + (z << 4) + " to "
                + ((x << 4) + 15) + " " + ((y << 4) + 15) + " " + ((z << 4) + 15) + ")";
    }

    /** The section holding {@code pos} as loaded, or why it can't be read: its lines either way. */
    public static List<String> lines(ServerLevel level, BlockPos pos) {
        SectionPos at = SectionPos.of(pos);
        if (level.isOutsideBuildHeight(pos)) {
            return List.of(head(at.x(), at.y(), at.z()) + ": outside the level's height (sections " + level.getMinSection() + " to "
                    + (level.getMaxSection() - 1) + ")");
        }
        Read read = read(level, pos);
        return read == null ? List.of(head(at.x(), at.y(), at.z()) + ", " + where(level, pos) + ": its chunk is not loaded, nothing to read")
                : lines(read);
    }

    /** Reads the section holding {@code pos}, or null when its chunk is not loaded or it lies outside the level's height. */
    @Nullable
    public static Read read(ServerLevel level, BlockPos pos) {
        LevelChunkSection section = section(level, pos);
        if (section == null) {
            return null;
        }
        SectionPos at = SectionPos.of(pos);
        int[] counted = {0};
        section.getStates().count((state, count) -> {
            if (!state.isAir()) {
                counted[0] += count;
            }
        });
        return new Read(at.x(), at.y(), at.z(), where(level, pos), ((SectionChanges) section).void_reclaimer$changes(), section.hasOnlyAir(),
                ((LevelChunkSectionAccessor) section).void_reclaimer$nonEmptyBlockCount(), counted[0], System.identityHashCode(section));
    }

    /** The loaded section object holding {@code pos}, or null when its chunk is not loaded or it lies outside the level's height. */
    @Nullable
    public static LevelChunkSection section(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) {
            return null;
        }
        SectionPos at = SectionPos.of(pos);
        LevelChunk chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
        return chunk == null ? null : chunk.getSection(chunk.getSectionIndexFromSectionY(at.y()));
    }

    /** Whether {@code pos} lies in the world, in a ship's plot (naming the ship), or in Sable's plots where no ship is. */
    static String where(ServerLevel level, BlockPos pos) {
        if (!Ships.inPlots(level, pos)) {
            return "in the world";
        }
        var ship = Ships.shipAt(level, pos);
        if (ship == null) {
            return "in Sable's plots, but no ship is there (a removed ship's plot lingers a while)";
        }
        String name = ship.getName() == null || ship.getName().isEmpty() ? "with no name" : "\"" + ship.getName() + "\"";
        return "in the plot of ship " + name + " (" + ship.getUniqueId().toString().substring(0, 8) + ")";
    }

    /** {@code debug section <pos>}. */
    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug section}: the section of the block under the crosshair ({@link DebugReadout#target}, which finds a ship's block in its plot). */
    public static int looked(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = lookedPos(source);
        return pos == null ? 0 : command(source, pos);
    }

    /**
     * The block under the crosshair ({@link DebugReadout#target}), said to the source; null, with the failure said, when no block is looked
     * at. Shared with {@code debug section watch} ({@link SectionWatch}).
     */
    @Nullable
    static BlockPos lookedPos(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var target = DebugReadout.target(source.getLevel(), player.getEyePosition(), player.getLookAngle());
        if (target.pos() == null) {
            source.sendFailure(Component.literal("Look at a block (within " + (int) DebugReadout.REACH + " blocks), or give a position: you look at "
                    + (target.entity() != null ? target.entity().getName().getString() : "nothing")));
            return null;
        }
        BlockPos pos = target.pos();
        source.sendSuccess(() -> Component.literal("Looking at " + BuiltInRegistries.BLOCK.getKey(source.getLevel().getBlockState(pos).getBlock())
                + " at " + pos.toShortString()), false);
        return pos;
    }
}
