package com.voidreclaimer.mixin;

import java.io.File;
import java.util.Map;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Test tools only: a level's saved data and the file each is written to, for {@code gametest.RestartTests.saveLevelData}. */
@Mixin(DimensionDataStorage.class)
public interface DimensionDataStorageAccessor {
    @Accessor("cache")
    Map<String, SavedData> void_reclaimer$cache();

    @Invoker("getDataFile")
    File void_reclaimer$dataFile(String name);
}
