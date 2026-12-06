package com.voidreclaimer.debug;

import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug readout <pos>} (row n1205d-idea-debug-readout-command): which readout kind reads a block and why (its
 * {@code void_reclaimer:readout} data map entry, or {@code device} for an unmapped block), whether the kind is titled, its Display Link
 * lines ({@link BlockReadouts#lines}) and its Control Panel row lines ({@link BlockReadouts#rowLines}). Checks a datapack's or an addon's
 * readout mapping in one command instead of a client look. Reads only.
 */
public final class ReadoutReadout {
    private ReadoutReadout() {}

    public static List<String> lines(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<String> lines = new ArrayList<>();
        String where = BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        ResourceLocation mapped = state.getBlockHolder().getData(ModDataMaps.READOUT);
        HoloReadout<?> kind = BlockReadouts.kind(level, pos);
        if (mapped == null) {
            lines.add(where + ": no readout entry (reads as device when it stores energy or fluid)");
        } else if (kind == null) {
            lines.add(where + ": its entry names " + mapped + ", which is no readout kind (a gone addon's: kept, reads nothing)");
        } else {
            lines.add(where + ": read by " + mapped + ", " + (kind.titled() ? "titled (a Control row leaves out its first line)" : "not titled"));
        }
        List<String> display = BlockReadouts.lines(level, pos);
        lines.add("  Display Link lines: " + (display.isEmpty() ? "none" : display.size()));
        display.forEach(line -> lines.add("    " + line));
        List<String> row = BlockReadouts.rowLines(level, pos);
        lines.add("  Control row lines: " + (row.isEmpty() ? "none" : row.size()));
        row.forEach(line -> lines.add("    " + line));
        return lines;
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
