package com.voidreclaimer.display;

import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.LoadedCameras;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Which camera feeds a Holo Projector shows (the {@code holo-feed-own-vessel} PR; the owner's answer to {@code n1218d-cam-feed-projector},
 * 2026-12-18: "for its owner's cameras only"): a projector's scene is public, so it shows a {@code feed} only from a Hull Camera on its
 * own vessel, the Sable sub-level (a ship, a station's grid) it is built into. A projector in the plain world shows none. Every loaded
 * camera of the id must be aboard: the feed path picks among copies of one id (a creative copy) by its own measure
 * ({@code CameraFeedRules.nearest}, from each camera's eye on its render pose), so judging one copy here could pass a copy elsewhere
 * that the picture then comes from. Asked when a program puts a feed ({@link HoloSceneTarget}) and again each frame it is drawn
 * ({@code HoloProjectorRenderer}), so a camera that leaves the vessel (broken, unloaded, split off) stops showing at once; on either side.
 */
public final class HoloFeeds {
    /** A feed whose camera is not on the projector's vessel, or is not loaded: a public projector shows only its own vessel's cameras. */
    public static final String NOT_ABOARD = "not_aboard";
    /** A feed on a projector on no vessel: the world display's word for a vessel's frame on no vessel. */
    public static final String NO_VESSEL = ProgramAr.NO_VESSEL;

    /** A loaded camera of the asked id: the vessel it is on (null: none). */
    public record Seen(@Nullable UUID vessel) {}

    private HoloFeeds() {}

    /**
     * Why a projector on vessel {@code own} (null: on none) shows no feed of a camera whose loaded copies of that id are {@code cameras},
     * or null when it shows it: {@link #NO_VESSEL} on no vessel; {@link #NOT_ABOARD} with no camera of that id, or when any copy of it is
     * on another vessel or on none (fail closed: the feed path may show any of them). Pure.
     */
    public static @Nullable String why(@Nullable UUID own, List<Seen> cameras) {
        if (own == null) {
            return NO_VESSEL;
        }
        if (cameras.isEmpty()) {
            return NOT_ABOARD;
        }
        for (Seen camera : cameras) {
            if (!own.equals(camera.vessel())) {
                return NOT_ABOARD;
            }
        }
        return null;
    }

    /** {@link #why} for the projector at {@code projector} in {@code level} and the camera of id {@code camera}, from the loaded cameras. */
    public static @Nullable String refusal(Level level, BlockPos projector, int camera) {
        SubLevel own = Ships.shipAt(level, projector);
        if (own == null) {
            return NO_VESSEL;
        }
        List<Seen> seen = new ArrayList<>();
        for (HullCameraBlockEntity loaded : LoadedCameras.in(level)) {
            if (loaded.existingId() != camera) {
                continue;
            }
            SubLevel its = Ships.shipAt(level, loaded.getBlockPos());
            seen.add(new Seen(its == null ? null : its.getUniqueId()));
        }
        return why(own.getUniqueId(), seen);
    }
}
