package com.voidreclaimer.marks.display;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.marks.ar.WorldDisplay;
import com.voidreclaimer.network.PlayerCache;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A player's look and clicks on a world display's interactive objects, as the client reports them ({@code DisplayPointPayload}),
 * checked again here and handed to the computer as {@code display_look} and {@code display_click} ({@code display-events-world}). The
 * client's hit is never trusted: the player must be the computer's placer with a Mk II, the layer shown, the object there and
 * {@code interact}, and the point on it, near the server's own look and within {@code cc.arDistance}.
 */
public final class DisplayPoints {
    /** What the player did: a fixed set (docs/design/extension-points.md, "Fixed sets"), sent by its order. */
    public enum Kind {
        /** The look landed on an object, moved to another, or (no layer and id) left every object of a computer. */
        LOOK,
        /** The use key while looking at an object. */
        CLICK;

        /** The event a computer hears. */
        public String event() {
            return this == LOOK ? "display_look" : "display_click";
        }
    }

    /** Where a computer's events go: set by the CC compat, which knows the computers; nothing without CC. */
    public interface Sink {
        void queue(int computer, String event, Object... arguments);
    }

    /** How far from the server's own look a reported hit may be, in degrees: the client's look runs a tick or so ahead. */
    public static final double LOOK_SLACK_DEGREES = 10;
    /** How far from the reported point the object may first be met, in blocks: the object or the player may have moved a little. */
    public static final double HIT_SLACK = 0.5;
    /** At most this many of each kind a player, over the last {@link #RATE_TICKS} server ticks; the client sends at most 4 (a leave, which goes with the next look, is not counted). */
    public static final int RATE = 5;
    public static final int RATE_TICKS = 20;

    public static final String WRONG_DISPLAY = "wrong_display";
    public static final String NOT_THERE = "not_there";
    public static final String NOT_INTERACTIVE = "not_interactive";
    public static final String TOO_FAR = "too_far";
    public static final String OFF_THE_LOOK = "off_the_look";
    public static final String OFF_THE_OBJECT = "off_the_object";

    public static volatile Sink sink = (computer, event, arguments) -> {};

    /** Each player's recent payload ticks, by kind; and the computer and object its last look named, for a leave. */
    private static final PlayerCache<Map<Kind, Deque<Integer>>> SENT = PlayerCache.create("display point rate");
    private static final PlayerCache<Map<Integer, String>> LOOKED = PlayerCache.create("display looks");

    private DisplayPoints() {}

    /**
     * The point the client reported, checked: null with the point in the layer's frame in {@code layerPoint} when it stands, else why
     * not. Pure: {@code frame} is the layer's frame's pose now (null for a vessel not found), {@code eye} and {@code look} the server's own.
     */
    public static @Nullable String check(ArScene scene, String layer, String id, @Nullable ArRebind.Pose frame, Vector3dc eye, Vector3dc look,
            Vector3dc hit, double distance, Vector3d layerPoint) {
        ArGroup group = scene.groups().get(layer);
        ArShape shape = group == null || !group.shown() ? null : group.shapes().get(id);
        if (shape == null || frame == null) {
            return NOT_THERE;
        }
        if (!shape.interact()) {
            return NOT_INTERACTIVE;
        }
        // A NaN or infinite point slips past every comparison below (review must-fix 2): refuse it first.
        if (!Double.isFinite(hit.x()) || !Double.isFinite(hit.y()) || !Double.isFinite(hit.z())) {
            return OFF_THE_OBJECT;
        }
        Vector3d toHit = new Vector3d(hit).sub(eye);
        double length = toHit.length();
        if (length > distance) {
            return TOO_FAR;
        }
        if (length > 1e-6 && Math.toDegrees(toHit.angle(look)) > LOOK_SLACK_DEGREES) {
            return OFF_THE_LOOK;
        }
        Matrix4d toLayer = layerToWorld(group, frame).invert();
        Vector3d origin = toLayer.transformPosition(new Vector3d(eye));
        Vector3d direction = toLayer.transformDirection(new Vector3d(toHit));
        double t = RayPick.hit(shape.form(), origin.x, origin.y, origin.z, direction.x, direction.y, direction.z);
        // The object must be met first within HIT_SLACK of the reported point, before it or after it.
        if (t == RayPick.MISS || Math.abs(t - 1) * length > HIT_SLACK) {
            return OFF_THE_OBJECT;
        }
        toLayer.transformPosition(layerPoint.set(hit));
        return null;
    }

    /** The layer's own space to the world, as the renderer draws it ({@code ArSpace.toWorld}). */
    public static Matrix4d layerToWorld(ArGroup group, ArRebind.Pose frame) {
        return new Matrix4d().translation(frame.origin()).rotate(frame.turn()).translate(group.x(), group.y(), group.z())
                .rotate(ArRebind.turn(group.yaw(), group.pitch(), group.roll())).scale(group.scale());
    }

    /** Whether one more of {@code kind} from {@code player} at server tick {@code now} is within the rate; counts it if so. */
    static boolean allow(UUID player, Kind kind, int now) {
        Map<Kind, Deque<Integer>> kinds = SENT.get(player);
        if (kinds == null) {
            kinds = new HashMap<>();
            SENT.put(player, kinds);
        }
        Deque<Integer> ticks = kinds.computeIfAbsent(kind, key -> new ArrayDeque<>());
        while (!ticks.isEmpty() && now - ticks.peekFirst() >= RATE_TICKS) {
            ticks.pollFirst();
        }
        if (ticks.size() >= RATE) {
            return false;
        }
        ticks.addLast(now);
        return true;
    }

    /** A payload from {@code player}, on the server thread: checked, then queued on the computer, or dropped with a debug line. */
    public static void receive(ServerPlayer player, Kind kind, ResourceLocation display, int computer, String layer, String id, Vec3 hit) {
        MinecraftServer server = player.getServer();
        // A leave is not counted: it queues only after a counted look to the same computer, so it cannot flood, and a leave and a
        // look sent together as the player turns from one computer's object to another's must not drop the look (review should-fix 3).
        boolean leave = kind == Kind.LOOK && layer.isEmpty() && id.isEmpty();
        if (server == null || !leave && !allow(player.getUUID(), kind, server.getTickCount())) {
            return;
        }
        String why = receive(server, player, kind, display, computer, layer, id, hit);
        if (why != null) {
            VoidReclaimer.LOGGER.debug("Dropped a display {} from {} for computer {} ({}/{}): {}", kind, player.getGameProfile().getName(),
                    computer, layer, id, why);
        }
    }

    private static @Nullable String receive(MinecraftServer server, ServerPlayer player, Kind kind, ResourceLocation display, int computer,
            String layer, String id, Vec3 hit) {
        if (!Displays.WORLD_ID.equals(display)) {
            return WRONG_DISPLAY;
        }
        if (ProgramAr.reach(server, computer).value() != player) {
            return NOT_THERE;
        }
        String name = player.getGameProfile().getName();
        Map<Integer, String> looked = LOOKED.get(player.getUUID());
        if (looked == null) {
            looked = new HashMap<>();
            LOOKED.put(player.getUUID(), looked);
        }
        if (kind == Kind.LOOK && layer.isEmpty() && id.isEmpty()) {
            if (looked.remove(computer) == null) {
                return NOT_THERE;
            }
            sink.queue(computer, kind.event(), WorldDisplay.NAME, null, null, name);
            return null;
        }
        ArScene scene = ProgramAr.sceneView(player.getUUID(), computer);
        if (scene == null) {
            return NOT_THERE;
        }
        ArGroup group = scene.groups().get(layer);
        ArRebind.Pose frame = group == null ? null : ProgramAr.frames(player).of(group);
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vector3d point = new Vector3d();
        String why = check(scene, layer, id, frame, new Vector3d(eyes.x, eyes.y, eyes.z), new Vector3d(look.x, look.y, look.z),
                new Vector3d(hit.x, hit.y, hit.z), ArLimits.current().distance(), point);
        if (why != null) {
            return why;
        }
        if (kind == Kind.LOOK) {
            String key = layer + "\u0000" + id;
            if (key.equals(looked.put(computer, key))) {
                return null;
            }
        }
        sink.queue(computer, kind.event(), WorldDisplay.NAME, layer, id, name, point.x, point.y, point.z);
        return null;
    }

    /**
     * A computer booted: no player looks at any of its objects yet, so the first look at one of the new program's objects is heard
     * even when a leave was dropped before the reboot (review should-fix 6). On the server thread.
     */
    public static void booted(int computer) {
        for (UUID player : LOOKED.players()) {
            Map<Integer, String> looked = LOOKED.get(player);
            if (looked != null) {
                looked.remove(computer);
            }
        }
    }

    /** What {@code player} is known to look at on {@code computer} ({@code layer + "\u0000" + id}), or null: for a test. */
    static @Nullable String looking(UUID player, int computer) {
        Map<Integer, String> looked = LOOKED.get(player);
        return looked == null ? null : looked.get(computer);
    }

    /** Records {@code player} as looking at {@code layer}/{@code id} on {@code computer}, as an accepted look does: for a test. */
    static void lookedAt(UUID player, int computer, String layer, String id) {
        Map<Integer, String> looked = LOOKED.get(player);
        if (looked == null) {
            looked = new HashMap<>();
            LOOKED.put(player, looked);
        }
        looked.put(computer, layer + "\u0000" + id);
    }

    /** Forgets {@code player}'s rate and looks: a test's tidy-up ({@link PlayerCache} forgets them as the player leaves and the server stops). */
    static void forget(UUID player) {
        SENT.remove(player);
        LOOKED.remove(player);
    }
}
