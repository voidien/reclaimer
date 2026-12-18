package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.CameraTurn;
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
import javax.annotation.Nullable;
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
 * so its picture moves and turns with the ship. A screen in sight not fed live (over the cap, farther than the watch range, not drawn
 * yet) shows its camera's SENSOR picture ({@code cam-stylized}, PR 6; {@link SensorPicture}), up to {@link CameraFeedRules#SENSOR_MOST}
 * cameras, the nearest screens first, one drawn again a frame at most at the same rate; past those it keeps its "CAMERA n" text.
 *
 * <p>Nothing is held while no screen is watched: a picture leaving the live set is kept for the next one, and freed past the cap.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CameraFeeds {
    /** A camera's field of view, degrees, as the benchmark's. */
    public static final double FOV = CameraBench.FOV;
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
    /** Each SENSOR camera's picture, by the camera's place, and when each was last drawn. */
    private static final Map<Long, SensorPicture> SENSORS = new HashMap<>();
    private static final Map<Long, Long> SENSOR_DRAWN_AT = new HashMap<>();
    /**
     * Each watched camera's turn as this game draws it ({@code cam-turn}): yaw, pitch and zoom, eased each frame toward the target the
     * server sent ({@link CameraTurn}); a camera first seen starts at its target.
     */
    private static final Map<Long, float[]> SHOWN = new HashMap<>();
    /** When the turns were last eased, nanoseconds; 0 before the first frame. */
    private static long easedAt;
    /** Sensor pictures no camera holds now, kept for the next one (at most {@link CameraFeedRules#SENSOR_MOST} in all). */
    private static final Deque<SensorPicture> SPARE_SENSORS = new ArrayDeque<>();
    /** The camera whose SENSOR picture each screen not fed live shows this frame, by the screen's place. */
    private static Map<Long, Long> sensorShows = Map.of();
    /** The feeds programs show on the HUD and in the world ({@code cam-display-feed}), wanted as screens are. */
    private static final FeedViewers VIEWERS = new FeedViewers();
    private static long frame;
    private static int made;
    private static int madeSensors;

    private record Seen(VideoScreenBlockEntity screen, long frame) {}

    static {
        ClientResets.register("camera feeds", () -> PICTURES.size() + SPARE.size() + SEEN.size() + SENSORS.size() + SPARE_SENSORS.size()
                + VIEWERS.size(),
                CameraFeeds::clear);
    }

    private CameraFeeds() {}

    /** A joined screen's renderer drew it in the main view this frame: it is in sight. A picture's own render does not count. */
    public static void seen(VideoScreenBlockEntity screen) {
        if (!RealPicture.drawingAny() && inWorld(screen)) {
            SEEN.put(screen.getBlockPos().asLong(), new Seen(screen, frame));
        }
    }

    /**
     * The live picture {@code screen} shows now, or null (no camera of its id loaded, over the cap, too far, or not drawn yet): then it
     * shows its {@link #sensorPicture}, or its "CAMERA n" text without one. Never the picture being drawn this moment, which a screen inside its own camera's view would sample.
     */
    public static ResourceLocation picture(VideoScreenBlockEntity screen) {
        return inWorld(screen) ? picture(screen.getBlockPos().asLong()) : null;
    }

    /**
     * Whether {@code screen} stands in the player's own world: a screen in another level (Ponder's scene, cam-help) never asks for a feed,
     * and never shows a picture of the world's screen at its block position.
     */
    private static boolean inWorld(VideoScreenBlockEntity screen) {
        return screen.getLevel() == net.minecraft.client.Minecraft.getInstance().level;
    }

    /**
     * A program's feed on the HUD or in the world ({@code cam-display-feed}) is drawn this frame by {@code owner} (a key of its own, kept
     * while it is drawn: a HUD panel, a world object), showing camera {@code camera} at {@code x y z}; {@code box} is where it lies in the
     * world, or null on the HUD, which is watched wherever its camera is. Its key, for {@link #picture(long)} and {@link #sensorPicture(long)};
     * a picture's own render does not count. Wanted at the next frame's start beside the screens, so it counts toward the same cap.
     */
    public static long watched(Object owner, int camera, double x, double y, double z, @Nullable AABB box) {
        if (RealPicture.drawingAny()) {
            // A key no screen or feed has (x past the world's edge): its picture is none, as a screen's inside a camera's view.
            return Long.MAX_VALUE;
        }
        return VIEWERS.watched(owner, camera, x, y, z, box, frame);
    }

    /** The live picture the feed or screen of key {@code key} shows now, or null; as {@link #picture(VideoScreenBlockEntity)}. */
    public static ResourceLocation picture(long key) {
        Long camera = shows.get(key);
        RealPicture picture = camera == null ? null : PICTURES.get(camera);
        return picture == null || !picture.drawn() || RealPicture.isDrawing(picture) ? null : picture.id();
    }

    /**
     * The SENSOR picture {@code screen} shows when it has no {@link #picture}, or null (none of its camera loaded, past the most
     * sensor pictures, or not drawn yet): then it keeps its "CAMERA n" text. Its rows run top down.
     */
    public static ResourceLocation sensorPicture(VideoScreenBlockEntity screen) {
        return inWorld(screen) ? sensorPicture(screen.getBlockPos().asLong()) : null;
    }

    /** The SENSOR picture the feed or screen of key {@code key} shows when it has no live one, or null; rows top down. */
    public static ResourceLocation sensorPicture(long key) {
        Long camera = sensorShows.get(key);
        SensorPicture picture = camera == null ? null : SENSORS.get(camera);
        return picture == null || !picture.drawn() ? null : picture.id();
    }

    @SubscribeEvent
    static void onFrameStart(RenderFrameEvent.Pre event) {
        long started = FrameCost.start();
        frame++;
        if (!SEEN.isEmpty() || !VIEWERS.isEmpty() || !PICTURES.isEmpty() || !SENSORS.isEmpty()
                || com.voidreclaimer.client.camera.HelmView.camera() != null) {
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
        long nanos = System.nanoTime();
        // A long gap (a pause, a world load) eases at most a second's worth.
        double seconds = easedAt == 0 ? 0 : Math.min(1.0, (nanos - easedAt) / 1e9);
        easedAt = nanos;
        int cap = ClientConfig.CAMERA_LIVE_FEEDS.get();
        Vec3 eye = mc.player.getEyePosition(partial);
        List<CameraFeedRules.Want> wants = wants(mc, level, eye, partial);
        List<CameraFeedRules.Camera> cameras = new ArrayList<>();
        Map<Long, HullCameraBlockEntity> byKey = new HashMap<>();
        if (!wants.isEmpty()) {
            for (HullCameraBlockEntity camera : LoadedCameras.in(level)) {
                long key = camera.getBlockPos().asLong();
                ease(key, camera, seconds);
                Vec3 at = eyeOf(level, camera, partial).position;
                cameras.add(new CameraFeedRules.Camera(key, camera.existingId(), at.x, at.y, at.z));
                byKey.put(key, camera);
            }
        }
        // The Helm's full view (cam-helm-view) draws its camera's turn eased as a screen's picture would, with no screen in sight too.
        HullCameraBlockEntity full = com.voidreclaimer.client.camera.HelmView.camera();
        if (full != null && !full.isRemoved() && full.getLevel() == level && !byKey.containsKey(full.getBlockPos().asLong())) {
            ease(full.getBlockPos().asLong(), full, seconds);
            byKey.put(full.getBlockPos().asLong(), full);
        }
        SHOWN.keySet().retainAll(byKey.keySet());
        CameraFeedRules.Choice choice = CameraFeedRules.choose(wants, cameras, cap, CameraFeedRules.SENSOR_MOST);
        CameraFeedRules.Live live = choice.live();
        shows = live.shows();
        sensorShows = choice.sensors().shows();
        keepOnly(live.cameras(), cap);
        keepOnlySensors(choice.sensors().cameras());
        long now = System.nanoTime();
        for (Long key : CameraFeedRules.due(live.cameras(), DRAWN_AT, now, CameraFeedRules.period(ClientConfig.CAMERA_FEED_RATE.get()),
                ClientConfig.CAMERA_FEEDS_PER_FRAME.get())) {
            long cost = FrameCost.start();
            draw(mc, level, byKey.get(key), PICTURES.computeIfAbsent(key, k -> picture()), partial, delta);
            DRAWN_AT.put(key, now);
            FrameCost.end(FrameCost.CAMERA_FEED, cost);
        }
        long period = CameraFeedRules.period(ClientConfig.CAMERA_FEED_RATE.get());
        for (Long key : CameraFeedRules.due(choice.sensors().cameras(), SENSOR_DRAWN_AT, now, period, CameraFeedRules.SENSORS_PER_FRAME)) {
            long cost = FrameCost.start();
            HullCameraBlockEntity camera = byKey.get(key);
            Eye at = eyeOf(level, camera, partial);
            SENSORS.computeIfAbsent(key, k -> sensor()).draw(mc, level, at.position, at.turn, CameraTurn.fov(FOV, at.zoom), camera.range(), partial);
            SENSOR_DRAWN_AT.put(key, now);
            FrameCost.end(FrameCost.CAMERA_SENSOR, cost);
        }
    }

    /**
     * Every picture watched this frame. A Video Screen the main view drew lately, with a feed, on the player's screen: within
     * {@link CameraFeedRules#WATCH_RANGE} it may go live, beyond it it gets the SENSOR picture. The HUD and a Mk II panel (PRs 9 and 10) add their wants here; the Helm's full view (PR 8) moves the main view instead and wants no picture.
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
            if (frustum != null && !frustum.isVisible(box)) {
                continue;
            }
            Vec3 middle = box.getCenter();
            wants.add(new CameraFeedRules.Want(entry.getKey(), screen.feed(), middle.x, middle.y, middle.z, distance));
        }
        wants.addAll(VIEWERS.wants(frame, eye.x, eye.y, eye.z, box -> frustum == null || frustum.isVisible(box)));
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

    /** As {@link #keepOnly} for the SENSOR pictures: those no sensor camera holds are kept for the next, up to the most, the rest freed. */
    private static void keepOnlySensors(List<Long> held) {
        for (Iterator<Map.Entry<Long, SensorPicture>> it = SENSORS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, SensorPicture> entry = it.next();
            if (!held.contains(entry.getKey())) {
                it.remove();
                SENSOR_DRAWN_AT.remove(entry.getKey());
                entry.getValue().forget();
                SPARE_SENSORS.push(entry.getValue());
            }
        }
        while (SENSORS.size() + SPARE_SENSORS.size() > CameraFeedRules.SENSOR_MOST && !SPARE_SENSORS.isEmpty()) {
            SPARE_SENSORS.pop().free();
        }
    }

    private static SensorPicture sensor() {
        SensorPicture spare = SPARE_SENSORS.poll();
        return spare != null ? spare : new SensorPicture(VoidReclaimer.id("camera_sensor/" + madeSensors++));
    }

    private static RealPicture picture() {
        RealPicture spare = SPARE.poll();
        return spare != null ? spare : new RealPicture(VoidReclaimer.id("camera_feed/" + made++), FOV);
    }

    private static void draw(Minecraft mc, ClientLevel level, HullCameraBlockEntity camera, RealPicture picture, float partial, DeltaTracker delta) {
        Eye eye = eyeOf(level, camera, partial);
        mc.getProfiler().push("void_reclaimer_camera_feed");
        try {
            picture.fov(CameraTurn.fov(FOV, eye.zoom));
            // The player shows in a camera's picture, as anyone else would.
            picture.render(mc, level, mc.player, eye.position.x, eye.position.y, eye.position.z, eye.turn, camera.range(), true, delta);
        } finally {
            mc.getProfiler().pop();
        }
    }

    /** Where a camera looks from, its turn and its zoom: from its block's face, turned by its computer and with the vessel it is on. */
    public record Eye(Vec3 position, Quaternionf turn, float zoom) {}

    /** Eases the turn this game draws for {@code camera} toward the target the server sent, by {@code seconds}' worth. */
    private static void ease(long key, HullCameraBlockEntity camera, double seconds) {
        float[] shown = SHOWN.get(key);
        if (shown == null) {
            SHOWN.put(key, new float[] {camera.turnYaw(), camera.turnPitch(), camera.zoom()});
            return;
        }
        shown[0] = CameraTurn.easeAngle(shown[0], camera.turnYaw(), seconds);
        shown[1] = CameraTurn.easeAngle(shown[1], camera.turnPitch(), seconds);
        shown[2] = CameraTurn.easeZoom(shown[2], camera.zoom(), seconds);
    }

    /**
     * Where {@code camera} looks from this frame, with the turn and zoom this game draws (eased at the frame's start), on its vessel's
     * drawn pose: its pictures' eye, and the Helm's full view's ({@code cam-helm-view}).
     */
    public static Eye eyeOf(ClientLevel level, HullCameraBlockEntity camera, float partial) {
        BlockPos pos = camera.getBlockPos();
        Direction facing = camera.facing();
        Vec3 local = Vec3.atCenterOf(pos).add(facing.getStepX() * EYE_OUT, facing.getStepY() * EYE_OUT, facing.getStepZ() * EYE_OUT);
        float[] look = CameraFeedRules.lookOf(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        float[] shown = SHOWN.getOrDefault(pos.asLong(), new float[] {camera.turnYaw(), camera.turnPitch(), camera.zoom()});
        Pose3dc pose = pose(level, pos, partial);
        if (pose == null) {
            return new Eye(local, CameraFeedRules.worldTurn(null, look[0], look[1], shown[0], shown[1]), shown[2]);
        }
        Quaterniondc turn = pose.orientation();
        return new Eye(pose.transformPosition(local), CameraFeedRules.worldTurn(new Quaternionf((float) turn.x(), (float) turn.y(), (float) turn.z(),
                (float) turn.w()), look[0], look[1], shown[0], shown[1]), shown[2]);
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
        VIEWERS.clear();
        SHOWN.clear();
        easedAt = 0;
        shows = Map.of();
        sensorShows = Map.of();
        DRAWN_AT.clear();
        SENSOR_DRAWN_AT.clear();
        List<RealPicture> held = new ArrayList<>(PICTURES.values());
        held.addAll(SPARE);
        List<SensorPicture> sensors = new ArrayList<>(SENSORS.values());
        sensors.addAll(SPARE_SENSORS);
        PICTURES.clear();
        SPARE.clear();
        SENSORS.clear();
        SPARE_SENSORS.clear();
        if (!held.isEmpty() || !sensors.isEmpty()) {
            Runnable free = () -> {
                held.forEach(RealPicture::free);
                sensors.forEach(SensorPicture::free);
            };
            if (RenderSystem.isOnRenderThread()) {
                free.run();
            } else {
                RenderSystem.recordRenderCall(free::run);
            }
        }
    }
}
