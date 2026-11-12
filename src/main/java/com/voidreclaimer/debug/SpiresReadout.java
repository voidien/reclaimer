package com.voidreclaimer.debug;

import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.terraform.SpireList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug spires} (the owner's yes to idea i166): the assembled Terraforming Spire towers the server sees in a level,
 * nearest first: where each stands, its sector and whether it is at work. The list is the one the Planetary Grid is drawn from
 * ({@link SpireList}), which holds only towers in loaded chunks, so a tower missing here is missing on the grid for the same reason.
 */
public final class SpiresReadout {
    private SpiresReadout() {}

    public static List<String> lines(SpireList list, Vec3 from) {
        if (list.spires().isEmpty()) {
            return List.of("No assembled Spire towers in loaded chunks of this level");
        }
        List<SpireList.Entry> rows = new ArrayList<>(list.spires());
        rows.sort(Comparator.comparingDouble(entry -> distance(entry, from)));
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " tower" : " towers") + " in loaded chunks, nearest first");
        for (SpireList.Entry entry : rows) {
            BlockPos pos = entry.pos();
            lines.add("  " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ": " + (entry.sector() == Sectors.NONE ? "outside the sectors" : "sector " + entry.sector()) + ", "
                    + (entry.working() ? "at work" : "idle") + ", " + Math.round(distance(entry, from)) + " blocks away");
        }
        return lines;
    }

    private static double distance(SpireList.Entry entry, Vec3 from) {
        return Vec3.atCenterOf(entry.pos()).distanceTo(from);
    }
}
