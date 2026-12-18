package com.voidreclaimer.client.camera;

import com.voidreclaimer.client.render.camera.CameraFeedRules;
import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.shipcam.CameraTurn;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The rules of the Helm's full camera view (ship cameras PR 8, {@code cam-helm-view}; the owner's {@code n1215m-cam-look} and
 * {@code n1216e-cam-helm-view}), pure for the unit test: which camera the key goes to, when the view ends on its own and when Esc ends it.
 * {@link HelmView} applies them.
 */
public final class HelmViewRules {
    private HelmViewRules() {}

    /** A Hull Camera aboard the pilot's vessel: its number, as its tooltip and screens show it, and its place in the vessel's plot. */
    public record Cam(int id, long place) {}

    /** The order the key steps through: by number, and two copies of one camera (a creative copy shares a number) by place. */
    public static List<Cam> order(Collection<Cam> cameras) {
        List<Cam> order = new ArrayList<>(cameras);
        order.sort(Comparator.comparingInt(Cam::id).thenComparingLong(Cam::place));
        return order;
    }

    /**
     * The camera the key goes to from {@code current} (null: the pilot's own view), {@code order} being {@link #order}'s: the first
     * camera from the pilot's view, the next one from a camera, and null past the last, which is back to the pilot's view. With no
     * camera aboard it stays null. A current camera no longer aboard steps to the first after where it stood.
     */
    @Nullable
    public static Cam next(List<Cam> order, @Nullable Cam current) {
        if (current == null) {
            return order.isEmpty() ? null : order.get(0);
        }
        Comparator<Cam> by = Comparator.comparingInt(Cam::id).thenComparingLong(Cam::place);
        for (Cam cam : order) {
            if (by.compare(cam, current) > 0) {
                return cam;
            }
        }
        return null;
    }

    /** Where {@code current} stands in {@code order}, from 1, found by its place; 0 when it is no longer aboard. */
    public static int position(List<Cam> order, Cam current) {
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i).place() == current.place()) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * Whether the view goes on this tick: the pilot still sits at a Helm of the same vessel ({@code sameVessel}) and the camera is
     * still aboard it ({@code position} above 0). Otherwise it ends, back to the pilot's own view.
     */
    public static boolean goesOn(boolean seated, boolean sameVessel, int position) {
        return seated && sameVessel && position > 0;
    }

    /**
     * The yaw and pitch (degrees, Minecraft's) the main view reports while it looks along a camera's whole {@code turn}, for what reads
     * the angles rather than the turn (the sky, particles): those of the turn's look, so a camera turned east reads as one facing east.
     */
    public static float[] angles(Quaternionf turn) {
        Vector3f look = turn.transform(new Vector3f(0f, 0f, -1f));
        return CameraFeedRules.anglesOf(look.x, look.y, look.z);
    }

    /** The full view's height in degrees: the camera's own view narrowed by its {@code zoom}, so it frames what the camera's screens show. */
    public static double fov(double zoom) {
        return CameraTurn.fov(CameraFeeds.FOV, zoom);
    }

    /**
     * Whether a pause menu opening now is Esc ending the view instead: while watching a camera, with no screen open and Esc held down
     * (the pause menu that opens when the window loses focus still opens, and the view stays).
     */
    public static boolean escEnds(boolean watching, boolean screenOpen, boolean escDown) {
        return watching && !screenOpen && escDown;
    }
}
