package com.voidreclaimer.mixin;

import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The section storage behind a level's entity manager, for {@link ServerLevelEntitiesAccessor}'s one reader, and its storage on the disk, for
 * {@code gametest.RestartTests.unloadOnly}, which waits for its writes.
 */
@Mixin(PersistentEntitySectionManager.class)
public interface EntitySectionManagerAccessor {
    @Accessor("sectionStorage")
    EntitySectionStorage<?> void_reclaimer$sectionStorage();

    @Accessor("permanentStorage")
    EntityPersistentStorage<?> void_reclaimer$permanentStorage();
}
