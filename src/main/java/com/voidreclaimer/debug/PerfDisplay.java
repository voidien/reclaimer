package com.voidreclaimer.debug;

import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.marks.ar.ArEdits;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.network.DisplayScenePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The {@code perf_display} scene's load (perf-scene-display): what a program on a computer draws in the world through the HUD Link Mk II
 * (the {@code world} display), put up with no computer, so the frame sweep times the display API's drawing like any other scene. Made
 * by the server's own edits ({@link ArEdits}) on a scene kept nowhere but here, under the config's limits now, and sent to the player as
 * the changes a program's {@code setLayer} and {@code putAll} send ({@link DisplayScenePayload}); the client draws them as it draws a
 * computer's. The load is the 2026-12-15 perf check's costliest (its {@code stress.lua tris}): {@link #SPHERES} spheres and {@link #BOXES}
 * boxes, 8,184 triangles, just under the default limit of 8,192, still. The stand-in computer is {@link #STAND_IN}, an id CC hands no
 * computer; the server keeps no scene for it, so nothing of it ticks or saves, and every {@code scene} command first clears it from the
 * player's client.
 */
public final class PerfDisplay {
    /** The computer id the load is drawn as: CC numbers computers from 0, and GameTests' stand-ins take -1. */
    public static final int STAND_IN = -1215;
    /** The layer's name. */
    public static final String LAYER = "perf";
    public static final int SPHERES = 42;
    public static final int BOXES = 10;
    /** How far in front of the view the shapes stand, in blocks. */
    public static final double AHEAD = 10.0;

    private PerfDisplay() {}

    /**
     * The changes that put the load up in front of {@code view} (a layer in the world's frame at the view, its shapes south of it, as the
     * scene's view looks), checked against {@code limits}; throws when the limits refuse it, naming why.
     */
    public static List<DisplayChange> load(Vec3 view, ArLimits limits) {
        ArScene scene = new ArScene();
        List<DisplayChange> out = new ArrayList<>();
        String why = ArEdits.setGroup(scene, STAND_IN, LAYER, ArGroup.Options.NONE.withFrame(ArGroup.Frame.WORLD).withPlace(view.x, view.y, view.z),
                ArScene.BAD_GROUP, () -> null, limits, out::add);
        if (why != null) {
            throw new IllegalStateException("the layer was refused: " + why);
        }
        List<ArEdits.Entry> shapes = new ArrayList<>();
        for (int i = 0; i < SPHERES; i++) {
            shapes.add(new ArEdits.Entry(String.format("s%02d", i), new ArShape(new ArShape.Sphere((i % 7) * 1.6 - 5, (i / 7) * 1.3 - 2, AHEAD, 0.55),
                    0x33CCFF, 0.7f, false, false), ArScene.BAD_SHAPE));
        }
        for (int i = 0; i < BOXES; i++) {
            shapes.add(new ArEdits.Entry(String.format("b%02d", i), new ArShape(new ArShape.Box(i - 5, -3, AHEAD - 1, 0.5, 0.5, 0.5), 0xFF8800, 1f,
                    false, false), ArScene.BAD_SHAPE));
        }
        DisplayTarget.Refusal refused = ArEdits.addAll(scene, STAND_IN, LAYER, shapes, limits, out::add);
        if (refused != null) {
            throw new IllegalStateException("the shapes were refused: " + refused.why() + " at " + refused.id());
        }
        return out;
    }

    /** The change that takes the load off a client. */
    public static DisplayChange clear() {
        return new DisplayChange.Clear(Displays.WORLD_ID, STAND_IN);
    }

    /**
     * After the {@code scene} command built {@code scene} for {@code player}: takes an earlier load off the player's client, then puts it up
     * again when the scene is {@code perf_display}. Returns the lines to say: none for another scene, else what was drawn or why not.
     */
    public static List<String> show(ServerPlayer player, Scene scene, TestScenes.View view) {
        PacketDistributor.sendToPlayer(player, new DisplayScenePayload(clear()));
        if (scene != Scene.PERF_DISPLAY) {
            return List.of();
        }
        List<DisplayChange> changes;
        try {
            changes = load(view.at(), ArLimits.current());
        } catch (IllegalStateException refused) {
            return List.of("Drew nothing through the world display: " + refused.getMessage() + " (the config's cc limits are lower than the default)");
        }
        for (DisplayChange change : changes) {
            PacketDistributor.sendToPlayer(player, new DisplayScenePayload(change));
        }
        return List.of(String.format(java.util.Locale.ROOT, "Drew %d spheres and %d boxes (%d triangles) in front of you through the world display, "
                + "as a program on a HUD Link Mk II's computer does (static: each layer's mesh is built once). Any other scene takes them away.",
                SPHERES, BOXES, SPHERES * ArShape.Kind.SPHERE.triangles() + BOXES * ArShape.Kind.BOX.triangles()));
    }
}
