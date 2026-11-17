package com.voidreclaimer.debug;

import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotAxes;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A stand-in for a computer at a Helm (the owner's answer of 2026-11-17, row {@code n1116z-ap-debug-helm-script}: "Build this before any
 * more CC integration"): {@code debug helm script <pos> ...} flies a Helm as a script does, with no player in the chair and no CC, to
 * try script flight and the two script-loss settings in the game without writing Lua. It goes through the same seam a computer's call
 * does ({@link HelmBlockEntity#scriptInput} and the rest), so the steering, the thrusters, the dead man's switch and the loss all
 * work as they do for a computer. Each Helm has one stand-in, which flies until it is cleared, lost or another script takes the Helm;
 * the dead man's switch applies to it too, so a command that is not given again within {@code helmScriptTimeout} is lost.
 *
 * <p>Server thread only, like the Helm.
 */
public final class HelmStandIn implements HelmBlockEntity.Computer {
    private static final Map<HelmBlockEntity, HelmStandIn> HELD = new WeakHashMap<>();

    private boolean attached = true;

    private HelmStandIn() {}

    @Override
    public boolean attached() {
        return attached;
    }

    @Override
    public String describe() {
        return "the debug stand-in (debug helm script)";
    }

    /** The stand-in of this Helm: the one it has, or a new one when it has none or the last was lost. */
    static HelmStandIn of(HelmBlockEntity helm) {
        HelmStandIn found = HELD.get(helm);
        if (found == null || !found.attached) {
            found = new HelmStandIn();
            HELD.put(helm, found);
        }
        return found;
    }

    /** The stand-in as the Helm's script, or null: the one that has the Helm, not one that lost it or one another script pushed out. */
    private static HelmStandIn current(HelmBlockEntity helm) {
        HelmStandIn found = HELD.get(helm);
        return found != null && found.attached && helm.script() != null && helm.script().computer() == found ? found : null;
    }

    /** The stand-in sets the six axes, each -1 to 1 (a value outside is held to it), taking the Helm as a computer's {@code setInput} does. */
    public static void axes(HelmBlockEntity helm, PilotAxes axes) {
        helm.scriptInput(of(helm), axes);
    }

    /** The stand-in sets its dampener, taking the Helm with no axis touched, as {@code setDampener} does. */
    public static void dampener(HelmBlockEntity helm, boolean on) {
        helm.scriptDampener(of(helm), on);
    }

    /** The stand-in sets its RCS lock, taking the Helm with no axis touched, as {@code setRcsLock} does. */
    public static void rcsLock(HelmBlockEntity helm, boolean on) {
        helm.scriptRcsLock(of(helm), on);
    }

    /** What the Helm does when its script is lost: coast with {@code true}, hold with {@code false}, as {@code setOnScriptLoss} sets it. */
    public static void onLoss(HelmBlockEntity helm, boolean coast) {
        helm.setCoastOnScriptLoss(coast);
    }

    /**
     * The stand-in is cut off, as a computer is when it is shut down or broken: the Helm finds it gone on its next check (within a second,
     * {@code HelmBlockEntity.SCRIPT_TICKS}) and drops its input, then holds or coasts as it was set to. False when the stand-in is not the
     * Helm's script, so there is nothing to lose. The next command makes a new stand-in.
     */
    public static boolean lose(HelmBlockEntity helm) {
        HelmStandIn mine = current(helm);
        if (mine == null) {
            return false;
        }
        mine.attached = false;
        return true;
    }

    /**
     * Autopilot: hold the nose along {@code (x, y, z)} in the world, as {@code faceDirection} does; false when the Helm keeps no command (on
     * no ship). A vector of no length is refused with an {@link IllegalArgumentException}, as the call refuses it.
     */
    public static boolean faceDirection(HelmBlockEntity helm, double x, double y, double z) {
        return helm.scriptAutopilot(of(helm), com.voidreclaimer.ship.Autopilot.FaceDirection.of(x, y, z));
    }

    /** Autopilot: keep the nose along the way the vessel goes, as {@code faceVelocity} does. */
    public static boolean faceVelocity(HelmBlockEntity helm) {
        return helm.scriptAutopilot(of(helm), new com.voidreclaimer.ship.Autopilot.FaceVelocity());
    }

    /**
     * Autopilot: keep the Helm at {@code spot} in the world, or where it is now with null, as {@code holdPosition} does; false when it has
     * no spot (the ship is gone) or keeps no command.
     */
    public static boolean holdPosition(HelmBlockEntity helm, @javax.annotation.Nullable net.minecraft.world.phys.Vec3 spot) {
        net.minecraft.world.phys.Vec3 at = spot != null ? spot : helm.worldSpot();
        if (at == null) {
            return false;
        }
        return helm.scriptAutopilot(of(helm), new com.voidreclaimer.ship.Autopilot.HoldPosition(at.x, at.y, at.z));
    }

    /** Autopilot: keep pace with the nearest other vessel in range, as {@code matchVelocity} does; false with none in range. */
    public static boolean matchVelocity(HelmBlockEntity helm) {
        return helm.scriptMatchVelocity(of(helm));
    }

    /** Autopilot: fly in to the nearest free Docking Clamp in range, as {@code approachDock} does; false with none. */
    public static boolean approachDock(HelmBlockEntity helm) {
        return helm.scriptApproachDock(of(helm));
    }

    /** The stand-in ends its autopilot command, as {@code clearAutopilot} does: true if it had one. It keeps the Helm, its axes and its holds. */
    public static boolean clearCommand(HelmBlockEntity helm) {
        return helm.clearAutopilot(of(helm));
    }

    /** The stand-in lets go of the Helm, as {@code clearInput} does: true if it was the Helm's script. The Helm is then empty, or parked. */
    public static boolean clear(HelmBlockEntity helm) {
        HelmStandIn mine = current(helm);
        return mine != null && helm.clearScript(mine);
    }
}
