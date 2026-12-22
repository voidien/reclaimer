package com.voidreclaimer.client.render.body;

import com.voidreclaimer.body.BodyData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import org.joml.Vector3f;

/**
 * Where a body's sockets and mounts really are in the frame being drawn, read from the render matrices so that animation and
 * scale are included. While capturing, {@link BodyPartsLayer} adds a point for each one the local player's body draws, and for each
 * of another player's while its thrusters are shown firing ({@link #wantOthers}).
 * {@code at} is what the render matrix gives: camera-relative blocks in the world, GUI pixels in a screen.
 */
public final class BoneProbe {
    public enum Kind { SOCKET, MOUNT }

    /**
     * One attachment point.
     *
     * @param name   the socket id, or the rig's mount name such as {@code head__mount_sensor_1}
     * @param filled whether something is installed there
     * @param socket the socket this point belongs to
     * @param mount  the mount, for a {@link Kind#MOUNT} point
     */
    public record Point(String name, Kind kind, boolean filled, Vector3f at, String socket, @Nullable BodyData.Mount mount) {}

    private static boolean capturing;
    /** The exhaust wants the mounts too, without a debug view keeping what it reads alive. */
    private static boolean wanted;
    private static boolean recording;
    private static List<Point> building = new ArrayList<>();
    private static List<Point> latest = List.of();
    /** Other players whose thrusters are shown firing ({@link RemoteExhaust}), by entity id: their mounts are read as their bodies are drawn. */
    private static Set<Integer> others = Set.of();
    /** Those bodies' points from their last drawn frame, from the place each was drawn at, so they hold from any camera. */
    private static final Map<Integer, List<Point>> OTHERS_LATEST = new HashMap<>();

    private BoneProbe() {}

    /** Turns capturing on or off; off forgets the last frame's points. */
    public static void capture(boolean on) {
        capturing = on;
        if (!on) {
            latest = List.of();
        }
    }

    /** Keeps the points coming for the exhaust while the body thrusts; off forgets them, so the next burst starts from fresh ones. */
    public static void want(boolean on) {
        wanted = on;
        if (!on && !capturing) {
            latest = List.of();
        }
    }

    /** The other players to read, each client tick; one no longer among them is forgotten, so its next burst starts from fresh points. */
    static void wantOthers(Set<Integer> ids) {
        others = Set.copyOf(ids);
        OTHERS_LATEST.keySet().retainAll(others);
    }

    /** Starts reading another player's body if its points are wanted; {@link #endOther} ends it. */
    static boolean beginOther(int id) {
        recording = others.contains(id);
        if (recording) {
            building = new ArrayList<>();
        }
        return recording;
    }

    /** Keeps what was read of another player's body, moved to be from {@code drawnAt}, the place it was drawn at in the same frame's terms. */
    static void endOther(int id, Vector3f drawnAt) {
        if (recording) {
            OTHERS_LATEST.put(id, building.stream().map(point -> new Point(point.name(), point.kind(), point.filled(),
                    new Vector3f(point.at()).sub(drawnAt), point.socket(), point.mount())).toList());
        }
        recording = false;
    }

    /** Another player's points from where it stands; empty while it is not wanted or was not drawn since. */
    static List<Point> latestOf(int id) {
        return OTHERS_LATEST.getOrDefault(id, List.of());
    }

    static void begin() {
        recording = capturing || wanted;
        if (recording) {
            building = new ArrayList<>();
        }
    }

    static void end() {
        if (recording) {
            latest = List.copyOf(building);
        }
        recording = false;
    }

    static boolean recording() {
        return recording;
    }

    static void add(String name, Kind kind, boolean filled, Vector3f at, String socket, @Nullable BodyData.Mount mount) {
        building.add(new Point(name, kind, filled, at, socket, mount));
    }

    /** The points of the last frame the body was drawn in. */
    public static List<Point> latest() {
        return latest;
    }
}
