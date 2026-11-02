package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.shield.PylonBlockEntity;
import com.voidreclaimer.shield.Pylons;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** A sector's Shield Pylon, for {@code /void_reclaimer debug pylon}: everything a right-click leaves out, and the live speed where saved data would mislead. */
public final class PylonReadout {
    private static final int MOST_LISTED = 5;

    private PylonReadout() {}

    /** The pylon of the sector {@code pos} is in, if its chunk is there. */
    @Nullable
    public static PylonBlockEntity pylon(ServerLevel level, BlockPos pos) {
        return Pylons.in(level, Sectors.at(pos.getX(), pos.getZ())).map(MonolithList.Entry::pos).filter(level::isLoaded)
                .map(level::getBlockEntity).filter(PylonBlockEntity.class::isInstance).map(PylonBlockEntity.class::cast).orElse(null);
    }

    public static List<String> lines(ServerLevel level, PylonBlockEntity pylon) {
        BlockPos at = pylon.getBlockPos();
        List<String> lines = new ArrayList<>();
        lines.add("Pylon at " + at.toShortString() + ", sector " + pylon.sector() + ": "
                + (pylon.raised() ? "raised" : Monoliths.left(level, at, Pylons.SHAPE).size() + " cells left to fill"));
        if (!pylon.raised()) {
            List<BlockPos> blocked = Monoliths.blocked(level, at, Pylons.SHAPE);
            lines.add(blocked.size() + " cells have something in the way" + (blocked.isEmpty() ? "" : ", such as " + blocked.stream().limit(MOST_LISTED).map(BlockPos::toShortString).toList()));
        }
        lines.add("Cells " + pylon.cells() + " of " + pylon.cellsNeeded() + ", slurry " + pylon.slurry().getFluidAmount() + " of " + pylon.slurry().getCapacity() + " mB, charge "
                + Math.round(pylon.charge() * 100f) + "%");
        lines.add("Shaft along " + pylon.shaftAxis().getName() + " at " + pylon.getSpeed() + " RPM now, needs " + Config.PYLON_MIN_RPM.get() + ", "
                + (pylon.isOverStressed() ? "overstressed" : "not overstressed"));
        return lines;
    }
}
