package com.voidreclaimer.monolith;

import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Where Data Monoliths stand: one to a sector, on healed ground, and each calls villagers to its own sector. */
public final class Monoliths {
    private static final String REFUSED = "message.void_reclaimer.monolith.";

    private Monoliths() {}

    public static MonolithList of(ServerLevel level) {
        return level.getData(ModAttachments.MONOLITHS);
    }

    /** The Monolith standing in {@code sector}. */
    public static Optional<MonolithList.Entry> in(ServerLevel level, int sector) {
        return of(level).in(sector);
    }

    public static void note(ServerLevel level, MonolithList.Entry entry) {
        MonolithList list = of(level);
        if (!list.monoliths().contains(entry)) {
            level.setData(ModAttachments.MONOLITHS, list.with(entry));
        }
    }

    public static void forget(ServerLevel level, BlockPos pos) {
        level.setData(ModAttachments.MONOLITHS, of(level).without(pos));
    }

    /**
     * Why a Monolith can't stand at {@code pos}, as a language key, or null if it can. Both sides ask, and only the server knows what stands in
     * a sector, so a client may place one for a moment before the server takes it back.
     */
    @Nullable
    public static String refusal(Level level, BlockPos pos) {
        if (!RuinedEarth.is(level)) {
            return REFUSED + "not_earth";
        }
        int sector = Sectors.at(pos.getX(), pos.getZ());
        if (sector == Sectors.NONE || !SectorMap.of(level).isRestored(sector)) {
            return REFUSED + "not_healed";
        }
        return level instanceof ServerLevel server && in(server, sector).isPresent() ? REFUSED + "taken" : null;
    }
}
