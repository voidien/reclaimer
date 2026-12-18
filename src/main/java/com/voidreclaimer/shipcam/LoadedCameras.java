package com.voidreclaimer.shipcam;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The Hull Cameras loaded now in each level (ship cameras PR 4, {@code cam-screen}): on the server what a Video Screen's computer lists
 * ({@code getCameras}), on a player's game the cameras its screens can show (PR 5, {@code cam-feeds}); the plan's {@code cam-reach} ("any
 * camera in the same dimension that is loaded"). A camera joins as it loads ({@link HullCameraBlockEntity#onLoad}) and leaves as it is
 * broken or unloads; a level's list goes with the level.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class LoadedCameras {
    private static final Map<LevelAccessor, Set<HullCameraBlockEntity>> LOADED = new ConcurrentHashMap<>();

    private LoadedCameras() {}

    /** A camera came into its level, on the server or a player's game: placed, or its chunk loaded. */
    static void add(HullCameraBlockEntity camera) {
        if (camera.getLevel() != null) {
            LOADED.computeIfAbsent(camera.getLevel(), key -> ConcurrentHashMap.newKeySet()).add(camera);
        }
    }

    /** A camera left: broken, or its chunk unloaded. */
    static void remove(HullCameraBlockEntity camera) {
        Set<HullCameraBlockEntity> cameras = camera.getLevel() == null ? null : LOADED.get(camera.getLevel());
        if (cameras != null) {
            cameras.remove(camera);
        }
    }

    /**
     * The cameras loaded in {@code level} that have an id, by id ({@link HullCameraBlockEntity#existingId}: listing never gives one; a
     * camera set by a command gets its id the first time anything else reads it).
     */
    public static List<HullCameraBlockEntity> in(Level level) {
        Set<HullCameraBlockEntity> cameras = LOADED.get(level);
        List<HullCameraBlockEntity> found = new ArrayList<>();
        if (cameras != null) {
            for (HullCameraBlockEntity camera : cameras) {
                if (!camera.isRemoved() && camera.existingId() != CameraRules.NO_ID) {
                    found.add(camera);
                }
            }
        }
        found.sort(Comparator.comparingInt(HullCameraBlockEntity::existingId).thenComparingLong(camera -> camera.getBlockPos().asLong()));
        return found;
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LOADED.remove(event.getLevel());
    }
}
