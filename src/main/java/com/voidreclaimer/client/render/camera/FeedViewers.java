package com.voidreclaimer.client.render.camera;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The camera feeds a program shows through the {@code display} API ({@code cam-display-feed}, ship cameras PR 9): a {@code feed} on the
 * {@code "hud"} display or the {@code "world"} display tells {@link CameraFeeds#watched} each frame it is drawn, and becomes a
 * {@link CameraFeedRules.Want} beside the Video Screens' at the next frame's start, so it counts toward the same cap and falls back to the
 * same SENSOR picture. Each one drawing a feed (its owner: a HUD panel, a world object) keeps one key while it is drawn, from a key space no
 * block has, so it never meets a screen's key. Kept on the render thread; pure but for {@link AABB}, so a unit test reads it.
 */
final class FeedViewers {
    /**
     * The first key: {@code BlockPos.of} reads it as x = -33,554,432, past the world's edge (30,000,000), and the keys after it stay there
     * for the first 2^38, so no Video Screen's place ({@code BlockPos.asLong}) is ever one.
     */
    static final long FIRST_KEY = Long.MIN_VALUE;
    /** Frames a feed counts as watched after it was last drawn, as a screen ({@link CameraFeeds}). */
    static final int SEEN_FRAMES = 2;

    /** A feed drawn lately: its key, its camera, where it is in the world, its box there (null on the HUD) and the frame it was last drawn. */
    record Viewer(long key, int camera, double x, double y, double z, @Nullable AABB box, long frame) {}

    private final Map<Object, Long> keys = new HashMap<>();
    private final Map<Long, Viewer> seen = new HashMap<>();
    private long next = FIRST_KEY;

    /**
     * {@code owner} drew camera {@code camera}'s feed this frame ({@code frame}) at {@code x y z}, its box {@code box} in the world, or
     * on the HUD for a null box; its key, the same while it keeps being drawn.
     */
    long watched(Object owner, int camera, double x, double y, double z, @Nullable AABB box, long frame) {
        long key = keys.computeIfAbsent(owner, o -> next++);
        seen.put(key, new Viewer(key, camera, x, y, z, box, frame));
        return key;
    }

    /** Whether any feed is drawn lately. */
    boolean isEmpty() {
        return seen.isEmpty();
    }

    /** How many are kept: for the reset's count. */
    int size() {
        return seen.size();
    }

    /**
     * The wants this frame ({@code frame}) for the feeds drawn within the last {@link #SEEN_FRAMES} frames, forgetting the rest: one on
     * the HUD is watched however far its camera is (distance 0, so it goes live first); one in the world only while its box is
     * {@code visible}, at its box's distance from {@code eye}, as a screen is.
     */
    List<CameraFeedRules.Want> wants(long frame, double eyeX, double eyeY, double eyeZ, Predicate<AABB> visible) {
        List<CameraFeedRules.Want> wants = new ArrayList<>();
        for (Iterator<Viewer> it = seen.values().iterator(); it.hasNext(); ) {
            Viewer viewer = it.next();
            if (frame - viewer.frame() > SEEN_FRAMES) {
                it.remove();
                keys.values().remove(viewer.key());
                continue;
            }
            double distance = 0;
            if (viewer.box() != null) {
                if (!visible.test(viewer.box())) {
                    continue;
                }
                distance = Math.sqrt(viewer.box().distanceToSqr(new Vec3(eyeX, eyeY, eyeZ)));
            }
            wants.add(new CameraFeedRules.Want(viewer.key(), viewer.camera(), viewer.x(), viewer.y(), viewer.z(), distance));
        }
        return wants;
    }

    /** Forgets every feed and starts the keys again: leaving the world. */
    void clear() {
        keys.clear();
        seen.clear();
        next = FIRST_KEY;
    }
}
