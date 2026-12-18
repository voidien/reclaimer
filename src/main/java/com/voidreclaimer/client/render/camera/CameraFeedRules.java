package com.voidreclaimer.client.render.camera;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;

/**
 * The ship cameras' feed rules on a player's game (ship cameras PR 5, {@code cam-feeds}), pure so they are tested alone: which camera a
 * watched picture shows, which feeds are live under the cap ({@code cam-feedcap}), which live feed is drawn this frame, and the way a
 * camera on a vessel looks.
 */
public final class CameraFeedRules {
    /** A Video Screen counts as watched within this many blocks of the eye (and on the player's screen), the plan's {@code cam-feedcap}. */
    public static final double WATCH_RANGE = 32.0;

    private CameraFeedRules() {}

    /** A loaded camera: its own key (where its block is), its id and where it is in the world now. */
    public record Camera(long key, int id, double x, double y, double z) {}

    /**
     * A picture someone watches this frame: its own key, the camera id it shows, where it is in the world (for the nearest camera of that
     * id) and how far it is from the eye (nearer ones go live first). A Video Screen in sight is one; the HUD, a Mk II panel and the
     * Helm's full view (PRs 9, 10 and 8) add theirs the same way.
     */
    public record Want(long key, int feed, double x, double y, double z, double distance) {}

    /**
     * At most this many SENSOR pictures ({@code cam-stylized}) are kept on a player's game, one a camera, the nearest screens' first; a
     * screen past them keeps its "CAMERA n" text.
     */
    public static final int SENSOR_MOST = 8;
    /** At most this many SENSOR pictures are drawn again a frame, each about as often as a live feed. */
    public static final int SENSORS_PER_FRAME = 1;

    /** The frame's choice: for each want that is live, the camera it shows; and the live cameras, nearest want first. */
    public record Live(Map<Long, Long> shows, List<Long> cameras) {}

    /**
     * The camera a picture of {@code id} at {@code x y z} shows: the one of that id nearest the picture, so two cameras that share an id (a
     * creative copy) each feed the screens near them; on a tie the lower key, so the choice holds still. Null when none of that id is loaded.
     */
    public static Camera nearest(List<Camera> cameras, int id, double x, double y, double z) {
        Camera best = null;
        double bestSq = Double.MAX_VALUE;
        for (Camera camera : cameras) {
            if (camera.id() != id) {
                continue;
            }
            double dx = camera.x() - x, dy = camera.y() - y, dz = camera.z() - z;
            double sq = dx * dx + dy * dy + dz * dz;
            if (best == null || sq < bestSq || sq == bestSq && camera.key() < best.key()) {
                best = camera;
                bestSq = sq;
            }
        }
        return best;
    }

    /**
     * Which wants are fed live: the wants nearest the eye first (a tie by key), each taking the nearest camera of its id; a camera already
     * live serves every later want that shows it at no cost, and a new one goes live only while fewer than {@code cap} are. The rest stay
     * unfed here ({@link #choose} gives them the SENSOR picture).
     */
    public static Live live(List<Want> wants, List<Camera> cameras, int cap) {
        List<Want> ordered = new ArrayList<>(wants);
        ordered.sort(Comparator.comparingDouble(Want::distance).thenComparingLong(Want::key));
        Map<Long, Long> shows = new LinkedHashMap<>();
        List<Long> live = new ArrayList<>();
        for (Want want : ordered) {
            Camera camera = nearest(cameras, want.feed(), want.x(), want.y(), want.z());
            if (camera == null) {
                continue;
            }
            if (!live.contains(camera.key())) {
                if (live.size() >= Math.max(0, cap)) {
                    continue;
                }
                live.add(camera.key());
            }
            shows.put(want.key(), camera.key());
        }
        return new Live(shows, live);
    }

    /** The frame's whole choice: the live real feeds, and the SENSOR pictures for the wants left over. */
    public record Choice(Live live, Live sensors) {}

    /**
     * Which wants are fed live ({@link #live}, among those within {@link #WATCH_RANGE} only) and which get a SENSOR picture instead
     * ({@code cam-overcap}): every other want whose camera is loaded (over the cap, too far), the nearest first, up to {@code sensorMost}
     * cameras, each camera's sensor picture shared by every screen that shows it.
     */
    public static Choice choose(List<Want> wants, List<Camera> cameras, int cap, int sensorMost) {
        List<Want> near = new ArrayList<>();
        for (Want want : wants) {
            if (want.distance() <= WATCH_RANGE) {
                near.add(want);
            }
        }
        Live live = live(near, cameras, cap);
        List<Want> rest = new ArrayList<>();
        for (Want want : wants) {
            if (!live.shows().containsKey(want.key())) {
                rest.add(want);
            }
        }
        return new Choice(live, live(rest, cameras, sensorMost));
    }

    /**
     * The live feeds to draw this frame, at most {@code perFrame}: those whose last picture is at least {@code period} nanoseconds old,
     * a feed never drawn first, then the longest waiting, so the feeds take turns, one a frame, and no frame carries them all.
     */
    public static List<Long> due(List<Long> live, Map<Long, Long> lastDrawn, long now, long period, int perFrame) {
        List<Long> waiting = new ArrayList<>();
        Map<Long, Long> since = new HashMap<>();
        for (Long key : live) {
            Long last = lastDrawn.get(key);
            if (last == null || now - last >= period) {
                waiting.add(key);
                since.put(key, last == null ? Long.MIN_VALUE : last);
            }
        }
        waiting.sort(Comparator.comparingLong((Long key) -> since.get(key)).thenComparingLong(key -> key));
        return waiting.subList(0, Math.min(waiting.size(), Math.max(0, perFrame)));
    }

    /** Nanoseconds between a feed's pictures at {@code perSecond} updates a second (at least one a second). */
    public static long period(int perSecond) {
        return 1_000_000_000L / Math.max(1, perSecond);
    }

    /** A camera's look in its own block frame: the yaw and pitch (degrees, Minecraft's) of a facing given as a step (x, y, z). */
    public static float[] lookOf(int stepX, int stepY, int stepZ) {
        if (stepY != 0) {
            // Straight up or down, its picture's top edge toward the north.
            return new float[] {180f, stepY > 0 ? -90f : 90f};
        }
        return new float[] {(float) Math.toDegrees(Math.atan2(-stepX, stepZ)), 0f};
    }

    /**
     * The turn of a camera looking at {@code yaw} and {@code pitch} in the frame of a vessel turned by {@code vessel} (none off a vessel),
     * so its picture turns and rolls with the ship. A whole turn, not yaw, pitch and roll: those lose the roll of a camera looking
     * straight up or down.
     */
    public static Quaternionf worldTurn(Quaternionf vessel, float yaw, float pitch) {
        return worldTurn(vessel, yaw, pitch, 0f, 0f);
    }

    /**
     * As {@link #worldTurn(Quaternionf, float, float)}, the camera turned from its facing by a computer ({@code cam-turn}): first
     * {@code turnYaw} degrees toward its picture's right, then {@code turnPitch} toward its top, about its own axes, so a camera on a
     * floor or a ceiling turns the same way in its picture.
     */
    public static Quaternionf worldTurn(Quaternionf vessel, float yaw, float pitch, float turnYaw, float turnPitch) {
        // The camera looks along its own -z with +x its right: a turn right is about its -y, a turn up about its +x.
        Quaternionf local = rotation(yaw, pitch, 0f).rotateY(-(float) Math.toRadians(turnYaw)).rotateX((float) Math.toRadians(turnPitch));
        return vessel == null ? local : new Quaternionf(vessel).mul(local);
    }

    /** The yaw and pitch (degrees, Minecraft's) of a look along {@code x y z}: what a camera turned that way reports as its angles. */
    public static float[] anglesOf(double x, double y, double z) {
        double flat = Math.sqrt(x * x + z * z);
        return new float[] {(float) Math.toDegrees(Math.atan2(-x, z)), (float) -Math.toDegrees(Math.atan2(y, flat))};
    }

    /** The rotation {@code Camera.setRotation(yaw, pitch, roll)} gives (vanilla's, written out). */
    public static Quaternionf rotation(float yaw, float pitch, float roll) {
        return new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw), -(float) Math.toRadians(pitch), -(float) Math.toRadians(roll));
    }
}
