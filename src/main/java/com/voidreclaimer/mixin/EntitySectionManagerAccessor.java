package com.voidreclaimer.mixin;

import java.util.function.Consumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * The section storage behind a level's entity manager, for {@link ServerLevelEntitiesAccessor}'s one reader, and its storage on the disk, for
 * {@code gametest.RestartTests.unloadOnly} and {@code link.WorldWrites}, which wait for its writes.
 */
@Mixin(PersistentEntitySectionManager.class)
public interface EntitySectionManagerAccessor {
    @Accessor("sectionStorage")
    EntitySectionStorage<?> void_reclaimer$sectionStorage();

    @Accessor("permanentStorage")
    EntityPersistentStorage<?> void_reclaimer$permanentStorage();

    /** Hands a chunk's entities to the storage, as an autosave does. Those of a chunk whose saved ones are not read yet wait: it asks for them instead. */
    @Invoker("storeChunkSections")
    boolean void_reclaimer$store(long chunk, Consumer<EntityAccess> each);
}
