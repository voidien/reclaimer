package com.voidreclaimer.debug;

import com.voidreclaimer.machine.Sunlight;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug sunlight <pos>}: read-only, the sunlight a block at {@code pos} gets ({@link Sunlight#at}) and, step by
 * step, the look for a ship's hull straight above it ({@link Ships#hullOverhead}): each block it met, world or ship, whether it went
 * past it, and why it stopped. A Solar Panel under a ship that works on, or one that reads dark, then says why in one command (idea
 * n1130v-debug-sunlight-look, built under the standing yes for read-only debug aids, 2026-11-30, after L108's two faults in that look were
 * found only by reading the code).
 */
public final class SunlightReadout {
    private SunlightReadout() {
    }

    /** The readout's lines for the block at {@code pos}: the light first, then the look for a hull, one step a line. */
    public static List<String> lines(ServerLevel level, BlockPos pos) {
        List<String> lines = new ArrayList<>();
        int lit = Sunlight.lit(level, pos);
        int darken = Sunlight.skyDarken(level);
        lines.add(String.format(Locale.ROOT, "Sunlight at %d %d %d: %d of %d (sky light %d, less %d for the time of day)",
                pos.getX(), pos.getY(), pos.getZ(), Sunlight.at(level, pos), Sunlight.OPEN_SKY, lit, darken));
        if (Ships.inPlots(level, pos)) {
            lines.add("Aboard a ship: it reads its plot's own light, with no look for a hull");
            return lines;
        }
        List<String> steps = new ArrayList<>();
        boolean hull = Ships.hullOverhead(level, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), steps::add);
        lines.add(hull ? "A ship's hull overhead: yes, so the block gets no sun" : "A ship's hull overhead: no");
        steps.forEach(step -> lines.add("  " + step));
        return lines;
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
