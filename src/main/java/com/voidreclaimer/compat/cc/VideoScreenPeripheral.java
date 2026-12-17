package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.LoadedCameras;
import com.voidreclaimer.shipcam.ScreenJoin;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Lua functions of the Video Screen (CC: Tweaked generic peripheral; the plan's {@code cam-cc-api}): the camera its joined screen shows,
 * and the cameras it could show. Any screen of a joined screen answers for the whole of it.
 */
public final class VideoScreenPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("video_screen").toString();
    }

    /** The id of the camera the joined screen shows, or nil when it shows none. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Integer getFeed(VideoScreenBlockEntity screen) {
        return screen.feed() == CameraRules.NO_ID ? null : screen.feed();
    }

    /** Sets the camera the joined screen shows, by its id; nil, 0 or below clears it. The camera need not be loaded, or exist yet. */
    @LuaFunction(mainThread = true)
    public final void setFeed(VideoScreenBlockEntity screen, Optional<Integer> id) {
        ScreenJoin.setFeed(screen, id.orElse(CameraRules.NO_ID));
    }

    /**
     * The Hull Cameras loaded now in the screen's dimension, by id, each a table: {@code id}, {@code label} (nil when it has none) and
     * {@code x}, {@code y}, {@code z}, the block it is in in the world (aboard a vessel, where the vessel holds it now). A camera with no
     * id yet (set by a command) is left out: listing never gives one.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getCameras(VideoScreenBlockEntity screen) {
        List<Map<String, Object>> cameras = new ArrayList<>();
        if (!(screen.getLevel() instanceof ServerLevel level)) {
            return cameras;
        }
        for (HullCameraBlockEntity camera : LoadedCameras.in(level)) {
            Vec3 at = Ships.worldCentre(level, camera.getBlockPos());
            if (at == null) {
                continue;
            }
            Map<String, Object> row = new HashMap<>();
            row.put("id", camera.existingId());
            String label = BlockNames.name(camera);
            if (label != null) {
                row.put("label", label);
            }
            row.put("x", (int) Math.floor(at.x));
            row.put("y", (int) Math.floor(at.y));
            row.put("z", (int) Math.floor(at.z));
            cameras.add(row);
        }
        return cameras;
    }
}
