package com.voidreclaimer.shipcam;

import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;

/**
 * Gives Hull Cameras their ids: one counter for the whole world, kept in the overworld's attachment {@link ModAttachments#CAMERA_IDS}
 * whichever dimension the camera is in, so an id names one camera in the world (the plan's "A camera's id",
 * {@code docs/design/ships-and-stations.md}).
 */
public final class CameraIds {
    private CameraIds() {}

    /** A new id, never given before in this world: the counter goes up by one ({@link CameraRules#nextId}) and is saved with the level. */
    public static int next(ServerLevel any) {
        ServerLevel overworld = any.getServer().overworld();
        int id = CameraRules.nextId(overworld.getData(ModAttachments.CAMERA_IDS));
        overworld.setData(ModAttachments.CAMERA_IDS, id);
        return id;
    }

    /**
     * Raises the counter to at least {@code seen}, an id a camera already holds ({@link CameraRules#raised}): a camera whose chunk was
     * written before a crash lost the counter's last steps, or one a structure brought in, can then never share its id with a new one.
     */
    public static void atLeast(ServerLevel any, int seen) {
        ServerLevel overworld = any.getServer().overworld();
        int last = overworld.getData(ModAttachments.CAMERA_IDS);
        int raised = CameraRules.raised(last, seen);
        if (raised != last) {
            overworld.setData(ModAttachments.CAMERA_IDS, raised);
        }
    }

    /** The last id given in this world, 0 before the first. */
    public static int last(ServerLevel any) {
        return any.getServer().overworld().getData(ModAttachments.CAMERA_IDS);
    }
}
