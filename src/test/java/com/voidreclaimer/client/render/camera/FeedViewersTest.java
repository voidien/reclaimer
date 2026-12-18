package com.voidreclaimer.client.render.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/**
 * The feeds programs show on the HUD and in the world ({@code cam-display-feed}; {@link FeedViewers}): their keys never meet a Video
 * Screen's, one owner keeps one key, a HUD feed is watched at no distance and so goes live before the screens, a world feed only in sight
 * and at its distance, and a feed not drawn for a few frames is forgotten.
 */
class FeedViewersTest {
    private static final AABB AHEAD = new AABB(9, 0, 0, 10, 1, 0.1);

    @Test
    void aFeedsKeyIsNoBlocksPlace() {
        FeedViewers viewers = new FeedViewers();
        long first = viewers.watched("hud", 3, 0, 0, 0, null, 1);
        assertEquals(FeedViewers.FIRST_KEY, first);
        assertTrue(BlockPos.of(first).getX() < -30_000_000, "a feed's key is a place in the world");
        long many = FeedViewers.FIRST_KEY + (1L << 30);
        assertTrue(BlockPos.of(many).getX() < -30_000_000, "a later key is a place in the world");
        assertEquals(first, viewers.watched("hud", 4, 0, 0, 0, null, 2), "one owner got a new key for another camera");
        assertNotEquals(first, viewers.watched("world", 3, 0, 0, 0, AHEAD, 2), "two owners share a key");
    }

    @Test
    void theHudIsWatchedFirstAndTheWorldOnlyInSight() {
        FeedViewers viewers = new FeedViewers();
        long hud = viewers.watched("hud", 3, 0, 0, 0, null, 5);
        long world = viewers.watched("world", 4, 9.5, 0.5, 0, AHEAD, 5);
        List<CameraFeedRules.Want> wants = viewers.wants(5, 0, 0.5, 0, box -> true);
        assertEquals(List.of(new CameraFeedRules.Want(hud, 3, 0, 0, 0, 0), new CameraFeedRules.Want(world, 4, 9.5, 0.5, 0, 9)),
                wants.stream().sorted(java.util.Comparator.comparingDouble(CameraFeedRules.Want::distance)).toList());
        assertEquals(List.of(hud), viewers.wants(5, 0, 0.5, 0, box -> false).stream().map(CameraFeedRules.Want::key).toList(),
                "a world feed out of sight was wanted, or the HUD's was checked for sight");
        // Cap 1: the HUD's feed goes live before a Video Screen two blocks off.
        CameraFeedRules.Want screen = new CameraFeedRules.Want(BlockPos.asLong(2, 0, 0), 5, 2, 0, 0, 2);
        List<CameraFeedRules.Camera> cameras = List.of(new CameraFeedRules.Camera(BlockPos.asLong(50, 0, 0), 3, 50, 0, 0),
                new CameraFeedRules.Camera(BlockPos.asLong(60, 0, 0), 5, 60, 0, 0));
        CameraFeedRules.Choice choice = CameraFeedRules.choose(List.of(screen, wants.getFirst().key() == hud ? wants.getFirst() : wants.getLast()),
                cameras, 1, CameraFeedRules.SENSOR_MOST);
        assertEquals(Map.of(hud, BlockPos.asLong(50, 0, 0)), choice.live().shows(), "the HUD's feed did not go live first");
        assertEquals(Map.of(screen.key(), BlockPos.asLong(60, 0, 0)), choice.sensors().shows(), "the screen over the cap got no SENSOR picture");
    }

    @Test
    void aFeedNotDrawnForAFewFramesIsForgotten() {
        FeedViewers viewers = new FeedViewers();
        long key = viewers.watched("hud", 3, 0, 0, 0, null, 10);
        assertEquals(1, viewers.wants(10 + FeedViewers.SEEN_FRAMES, 0, 0, 0, box -> true).size(), "a feed drawn lately was forgotten");
        assertEquals(0, viewers.wants(11 + FeedViewers.SEEN_FRAMES, 0, 0, 0, box -> true).size(), "a feed no longer drawn was kept");
        assertTrue(viewers.isEmpty());
        assertNotEquals(key, viewers.watched("hud", 3, 0, 0, 0, null, 20), "a forgotten owner kept its key");
        viewers.clear();
        assertEquals(FeedViewers.FIRST_KEY, viewers.watched("other", 1, 0, 0, 0, null, 30), "the keys did not start again");
    }
}
