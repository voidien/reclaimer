package com.voidreclaimer.compat.cc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * What an Ore Prospector tells a computer, as the plain tables Lua gets: no CC class here, so the offsets and the names can be unit tested.
 * The prospector's own marks, one the nearest block of each ore, each as where it is from the one who asks (x east, y up, z south).
 */
final class ProspectorReadings {
    /** One ore the prospector marked: where it is and which block it is (an id, so no registry is needed to read it). */
    record Seen(BlockPos at, ResourceLocation block) {}

    private ProspectorReadings() {}

    /**
     * One table a mark: {@code x}, {@code y}, {@code z} (blocks from {@code origin}), {@code block} (the ore's id) and {@code distance}
     * (blocks from {@code from} to the middle of the ore block). Nearest first, as the prospector gives them.
     */
    static List<Map<String, Object>> marks(List<Seen> marks, BlockPos origin, Vec3 from) {
        List<Map<String, Object>> out = new ArrayList<>(marks.size());
        for (Seen mark : marks) {
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("x", mark.at().getX() - origin.getX());
            table.put("y", mark.at().getY() - origin.getY());
            table.put("z", mark.at().getZ() - origin.getZ());
            table.put("block", mark.block().toString());
            table.put("distance", Math.sqrt(mark.at().distToCenterSqr(from)));
            out.add(table);
        }
        return out;
    }

    /**
     * How near a compass axis a way must lie to be named by it: the share of the way's length that lies along that axis. 0.95 is about 18
     * degrees either side, so a vessel that is only a little off true still names its way, and one turned further names none.
     */
    static final double COMPASS_ALIGNMENT = 0.95;

    /**
     * The compass word for a way in world axes ({@code x} east, {@code y} up, {@code z} south): {@code north}, {@code east}, {@code south} or
     * {@code west}, or null when the way is not along one of them (it points up or down, has no length, or lies between two axes). The
     * words are the ones the {@code mine} program takes, and the axes the prospector's marks are in.
     */
    @javax.annotation.Nullable
    static String compass(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-6) {
            return null;
        }
        if (Math.abs(x) >= Math.abs(z)) {
            return Math.abs(x) / length >= COMPASS_ALIGNMENT ? (x > 0 ? "east" : "west") : null;
        }
        return Math.abs(z) / length >= COMPASS_ALIGNMENT ? (z > 0 ? "south" : "north") : null;
    }
}
