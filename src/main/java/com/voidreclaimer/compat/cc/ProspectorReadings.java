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
}
