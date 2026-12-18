package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.LoadedCameras;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;

/**
 * The ship cameras' live pictures on this player's game (ship cameras PR 5, {@code cam-feeds}): a Video Screen in sight
 * ({@link #seen}) and within {@link CameraFeedRules#WATCH_RANGE} of the eye wants its camera's picture; the nearest wants go live up to
 * the config's cap ({@code cameraFeeds.liveFeeds}), each showing the nearest loaded camera of its id; and at the start of each frame, before
 * the main view, at most {@code cameraFeeds.feedsPerFrame} live pictures are drawn again ({@link RealPicture}), each about
 * {@code cameraFeeds.feedRate} times a second, the longest waiting first. A camera on a Sable vessel looks from the vessel's drawn pose,
 * so its picture moves and turns with the ship. A screen not fed live keeps its "CAMERA n" text (PR 6 brings the sensor picture).
 *
 * <p>Nothing is held while no screen is watched: a picture leaving the live set is kept for the next one, and freed past the cap.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CameraFeeds {
    /** A camera's field of view, degrees, as the benchmark's. */
    static final double FOV = CameraBench.FOV;
    /** How far out of its block's face a camera's eye sits, so its own model is not in its picture. */
    static final double EYE_OUT = 0.55;
    /** Frames a screen counts as in sight after its renderer last drew it (the main view draws it the frame after the choice). */
    private static final int SEEN_FRAMES = 2;

    /** The screens the main view drew lately, by place, with the frame each was last drawn in. */
    private static final Map<Long, Seen> SEEN = new HashMap<>();
    /** Each live camera's picture, by the camera's place. */
    private static final Map<Long, RealPicture> PICTURES = new HashMap<>();
    /** When each live camera's picture was last drawn, nanoseconds. */
    private static final Map<Long, Long> DRAWN_AT = new HashMap<>();
    /** Pictures no camera holds now, kept for the next one (at most the cap). */
    private static final Deque<RealPicture> SPARE = new ArrayDeque<>();
    /** The camera each fed screen shows this frame, by the screen's place. */
    private static Map<Long, Long> shows = Map.of();
    private static long frame;
    private static int made;

    private record Seen(VideoScreenBlockEntity screen, long frame) {}

    static {
        ClientResets.register("camera feeds", () -> PICTURES.size() + SPARE.size() + SEEN.size(), CameraFeeds::clear);
    }

    private CameraFeeds() {}

    /** A joined screen's renderer drew it in the main view this frame: it is in sight. A picture's own render does not count. */
    public static void seen(VideoScreenBlockEntity screen) {
        if (!RealPicture.drawingAny()) {
            SEEN.put(screen.getBlockPos().asLong(), new Seen(screen, frame));
        }
    }

    /**
     * The live picture {@code screen} shows now, or null (no camera of its id loaded, over the cap, too far, or not drawn yet): then it
     * keeps its "CAMERA n" text. Never the picture being drawn this moment, which a screen inside its own camera's view would sample.
     */
    public static ResourceLocation picture(VideoScreenBlockEntity screen) {
        Long camera = shows.get(screen.getBlockPos().asLong());
        RealPicture picture = camera == null ? null : PICTURES.get(camera);
        return picture == null || !picture.drawn() || RealPicture.isDrawing(picture) ? null : picture.id();
    }

    @SubscribeEvent
    static void onFrameStart(RenderFrameEvent.Pre event) {
        long started = FrameCost.start();
        frame++;
        if (!SEEN.isEmpty() || !PICTURES.isEmpty()) {
            update(event.getPartialTick());
        }
        FrameCost.end(FrameCost.CAMERA_FEEDS_FRAME_START, started);
    }

    private static void update(DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            clear();
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(true);
        int cap = ClientConfig.CAMERA_LIVE_FEEDS.get();
        Vec3 eye = mc.player.getEyePosition(partial);
        List<CameraFeedRules.Want> wants = cap > 0 ? wants(mc, level, eye, partial) : List.of();
        List<CameraFeedRules.Camera> cameras = new ArrayList<>();
        Map<Long, HullCameraBlockEntity> byKey = new HashMap<>();
        if (!wants.isEmpty()) {
            for (HullCameraBlockEntity camera : LoadedCameras.in(level)) {
                Vec3 at = eyeOf(level, camera, partial).position;
                long key = camera.getBlockPos().asLong();
                cameras.add(new CameraFeedRules.Camera(key, camera.existingId(), at.x, at.y, at.z));
                byKey.put(key, camera);
            }
        }
        CameraFeedRules.Live live = CameraFeedRules.live(wants, cameras, cap);
        shows = live.shows();
        keepOnly(live.cameras(), cap);
        long now = System.nanoTime();
        for (Long key : CameraFeedRules.due(live.cameras(), DRAWN_AT, now, CameraFeedRules.period(ClientConfig.CAMERA_FEED_RATE.get()),
                ClientConfig.CAMERA_FEEDS_PER_FRAME.get())) {
            long cost = FrameCost.start();
            draw(mc, level, byKey.get(key), PICTURES.computeIfAbsent(key, k -> picture()), partial, delta);
            DRAWN_AT.put(key, now);
            FrameCost.end(FrameCost.CAMERA_FEED, cost);
        }
    }

    /**
     * Every picture watched this frame. A Video Screen the main view drew lately, with a feed, on the player's screen and within
     * {@link CameraFeedRules#WATCH_RANGE}. The HUD, a Mk II panel and the Helm's full view (PRs 9, 10 and 8) add their wants here.
     */
    private static List<CameraFeedRules.Want> wants(Minecraft mc, ClientLevel level, Vec3 eye, float partial) {
        List<CameraFeedRules.Want> wants = new ArrayList<>();
        var frustum = mc.levelRenderer.getFrustum();
        for (Iterator<Map.Entry<Long, Seen>> it = SEEN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Seen> entry = it.next();
            VideoScreenBlockEntity screen = entry.getValue().screen();
            if (frame - entry.getValue().frame() > SEEN_FRAMES || screen.isRemoved() || screen.getLevel() != level || !screen.drawsPicture()) {
                it.remove();
                continue;
            }
            if (screen.feed() == CameraRules.NO_ID) {
                continue;
            }
            AABB box = worldBox(level, screen.pictureBox(), partial);
            double distance = Math.sqrt(box.distanceToSqr(eye));
            if (distance > CameraFeedRules.WATCH_RANGE || frustum != null && !frustum.isVisible(box)) {
                continue;
            }
            Vec3 middle = box.getCenter();
            wants.add(new CameraFeedRules.Want(entry.getKey(), screen.feed(), middle.x, middle.y, middle.z, distance));
        }
        return wants;
    }

    /** Lets go of every picture but the live cameras', keeping up to {@code cap} spare for the next ones and freeing the rest. */
    private static void keepOnly(List<Long> live, int cap) {
        for (Iterator<Map.Entry<Long, RealPicture>> it = PICTURES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, RealPicture> entry = it.next();
            if (!live.contains(entry.getKey())) {
                it.remove();
                DRAWN_AT.remove(entry.getKey());
                entry.getValue().forget();
                SPARE.push(entry.getValue());
            }
        }
        while (PICTURES.size() + SPARE.size() > cap && !SPARE.isEmpty()) {
            SPARE.pop().free();
        }
    }

    private static RealPicture picture() {
        RealPicture spare = SPARE.poll();
        return spare != null ? spare : new RealPicture(VoidReclaimer.id("camera_feed/" + made++), FOV);
    }

    private static void draw(Minecraft mc, ClientLevel level, HullCameraBlockEntity camera, RealPicture picture, float partial, DeltaTracker delta) {
        Eye eye = eyeOf(level, camera, partial);
        mc.getProfiler().push("void_reclaimer_camera_feed");
        try {
            // The player shows in a camera's picture, as anyone else would.
            picture.render(mc, level, mc.player, eye.position.x, eye.position.y, eye.position.z, eye.turn, camera.range(), true, delta);
        } finally {
            mc.getProfiler().pop();
        }
    }

    /** Where a camera looks from, and its turn: from its block's face, turned with the vessel it is on. */
    private record Eye(Vec3 position, Quaternionf turn) {}

    private static Eye eyeOf(ClientLevel level, HullCameraBlockEntity camera, float partial) {
        BlockPos pos = camera.getBlockPos();
        Direction facing = camera.facing();
        Vec3 local = Vec3.atCenterOf(pos).add(facing.getStepX() * EYE_OUT, facing.getStepY() * EYE_OUT, facing.getStepZ() * EYE_OUT);
        float[] look = CameraFeedRules.lookOf(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Pose3dc pose = pose(level, pos, partial);
        if (pose == null) {
            return new Eye(local, CameraFeedRules.worldTurn(null, look[0], look[1]));
        }
        Quaterniondc turn = pose.orientation();
        return new Eye(pose.transformPosition(local),
                CameraFeedRules.worldTurn(new Quaternionf((float) turn.x(), (float) turn.y(), (float) turn.z(), (float) turn.w()), look[0], look[1]));
    }

    /** The drawn pose of the vessel the block at {@code pos} is on, or null off a vessel. */
    private static Pose3dc pose(ClientLevel level, BlockPos pos, float partial) {
        return Ships.shipAt(level, pos) instanceof ClientSubLevel ship ? ship.renderPose(partial) : null;
    }

    /** {@code box}, a block box in its own frame, as the world box round it: the same off a vessel, its eight corners' bounds on one. */
    private static AABB worldBox(ClientLevel level, AABB box, float partial) {
        Pose3dc pose = pose(level, BlockPos.containing(box.getCenter()), partial);
        if (pose == null) {
            return box;
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = pose.transformPosition(new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY,
                    (i & 4) == 0 ? box.minZ : box.maxZ));
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Lets go of everything at once (leaving the world, or the reset); the pictures' framebuffers are freed on the render thread. */
    private static void clear() {
        SEEN.clear();
        shows = Map.of();
        DRAWN_AT.clear();
        List<RealPicture> held = new ArrayList<>(PICTURES.values());
        held.addAll(SPARE);
        PICTURES.clear();
        SPARE.clear();
        if (!held.isEmpty()) {
            Runnable free = () -> held.forEach(RealPicture::free);
            if (RenderSystem.isOnRenderThread()) {
                free.run();
            } else {
                RenderSystem.recordRenderCall(free::run);
            }
        }
    }
}
