package com.voidreclaimer.relic;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.ChunkPos;

/** The regions of a level whose wrecks have gone dark, by region key: their cores are out, or for one with no core, a locker has been opened. */
public record RelicsCleared(List<Long> regions) {
    public static final RelicsCleared NONE = new RelicsCleared(List.of());
    public static final Codec<RelicsCleared> CODEC = Codec.LONG.listOf().xmap(RelicsCleared::new, RelicsCleared::regions);

    public RelicsCleared {
        regions = List.copyOf(regions);
    }

    public static long key(int regionX, int regionZ) {
        return ChunkPos.asLong(regionX, regionZ);
    }

    public boolean has(int regionX, int regionZ) {
        return regions.contains(key(regionX, regionZ));
    }

    public RelicsCleared with(int regionX, int regionZ) {
        if (has(regionX, regionZ)) {
            return this;
        }
        List<Long> more = new ArrayList<>(regions);
        more.add(key(regionX, regionZ));
        return new RelicsCleared(more);
    }
}
