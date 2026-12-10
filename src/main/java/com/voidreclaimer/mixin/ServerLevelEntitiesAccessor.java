package com.voidreclaimer.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * A level's entity sections, for {@code blackhole.BlackHoleShips} and {@code debug.PlotEntitiesReadout}: the entities in a vessel's plot chunks, which a box search does not
 * reach (their sections are not counted as accessible), read chunk by chunk rather than through every entity in the level.
 */
@Mixin(ServerLevel.class)
public interface ServerLevelEntitiesAccessor {
    @Accessor("entityManager")
    PersistentEntitySectionManager<Entity> void_reclaimer$entityManager();
}
