package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.display.DisplayPoints;
import com.voidreclaimer.marks.display.DisplayReadout;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.marks.display.RayPick;
import com.voidreclaimer.network.DisplayPointPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * Which interactive object of the {@code world} display the player looks at ({@code display-events-world}): once a client tick the
 * eye ray against every {@code interact} shape the player's computers draw ({@link ArClientScenes}), each placed as the renderer places
 * it ({@link ArSpace#toWorld}), nearest wins; a shape that is not {@code through} only nearer than the block looked at. The server is
 * told when the object looked at changes (at most every {@link #GAP} ticks; the latest waits) and when the use key is pressed on one,
 * which then does nothing else.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ArPicker {
    /** The fewest ticks between two looks, or two clicks, sent: at most 4 a second (the server takes 5). */
    static final int GAP = 5;

    /** An object looked at: its computer, layer and id, and where the look met it in the world. */
    public record Pick(int computer, String layer, String id, Vec3 hit) {}

    private static final Matrix4d LAYER = new Matrix4d();
    private static final Vector3d ORIGIN = new Vector3d();
    private static final Vector3d DIRECTION = new Vector3d();
    private static @Nullable Pick looked;
    private static @Nullable Pick sent;
    private static long lastLook = Long.MIN_VALUE / 2;
    private static long lastClick = Long.MIN_VALUE / 2;

    private ArPicker() {}

    /** What the player looks at now, for {@code /vrclient} and a test; null for nothing. */
    public static @Nullable Pick looked() {
        return looked;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tick();
        FrameCost.end(FrameCost.AR_PICK_TICK, started);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            looked = null;
            sent = null;
            // The next world's game time starts lower: a gap kept from this one would hold every send (review must-fix 1).
            lastLook = Long.MIN_VALUE / 2;
            lastClick = Long.MIN_VALUE / 2;
            return;
        }
        looked = ArClientScenes.mirror().computers().isEmpty() ? null : pick(mc, player);
        long now = mc.level.getGameTime();
        List<Pick> looks = toSend(looked, sent, now, lastLook, player.getEyePosition());
        if (looks == null) {
            return;
        }
        for (Pick look : looks) {
            send(DisplayPoints.Kind.LOOK, look.computer, look.layer, look.id, look.hit);
        }
        sent = looked;
        lastLook = now;
    }

    /**
     * The looks one tick sends, in order: a leave (empty layer and id, at {@code eye}) to the computer turned from, then the look at
     * the object now looked at; null when nothing is sent (the same object, or under {@link #GAP} ticks since the last). Kept apart
     * from the game for a test.
     */
    static @Nullable List<Pick> toSend(@Nullable Pick looked, @Nullable Pick sent, long now, long lastLook, Vec3 eye) {
        if (Objects.equals(key(looked), key(sent)) || now - lastLook < GAP) {
            return null;
        }
        List<Pick> looks = new ArrayList<>(2);
        if (sent != null && (looked == null || looked.computer != sent.computer)) {
            looks.add(new Pick(sent.computer, "", "", eye));
        }
        if (looked != null) {
            looks.add(looked);
        }
        return looks;
    }

    /** The use key on an object looked at: the server hears a click and the key does nothing else. */
    @SubscribeEvent
    static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || looked == null || mc.level == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        long now = mc.level.getGameTime();
        if (now - lastClick >= GAP) {
            send(DisplayPoints.Kind.CLICK, looked.computer, looked.layer, looked.id, looked.hit);
            lastClick = now;
        }
    }

    private static @Nullable String key(@Nullable Pick pick) {
        return pick == null ? null : pick.computer + "\u0000" + pick.layer + "\u0000" + pick.id;
    }

    private static void send(DisplayPoints.Kind kind, int computer, String layer, String id, Vec3 hit) {
        PacketDistributor.sendToServer(new DisplayPointPayload(kind, Displays.WORLD_ID, computer, layer, id, hit));
    }

    private static @Nullable Pick pick(Minecraft mc, LocalPlayer player) {
        Found found = scan(mc, player, false);
        return found == null ? null : found.pick;
    }

    /**
     * For {@code /vrclient ar pick}: the nearest object of the world display on the eye ray, whether or not it is {@code interact} and
     * whether or not a block stands nearer, as the picker would place it; null for none, or no player.
     */
    public static @Nullable DisplayReadout.Probe probe() {
        Minecraft mc = Minecraft.getInstance();
        Found found = mc.player == null || mc.level == null ? null : scan(mc, mc.player, true);
        if (found == null) {
            return null;
        }
        return new DisplayReadout.Probe(found.pick.computer, found.pick.layer, found.pick.id, found.shape.form().kind().id(), found.t,
                found.shape.interact(), found.shape.through(), !found.shape.through() && found.t >= found.blocked);
    }

    /** The look last sent to the server, for {@code /vrclient ar pick}; null for nothing. */
    public static @Nullable Pick sent() {
        return sent;
    }

    private record Found(Pick pick, ArShape shape, double t, double blocked) {}

    /** The nearest shape on the eye ray: with {@code everything} false only one the picker takes, else any within reach. */
    private static @Nullable Found scan(Minecraft mc, LocalPlayer player, boolean everything) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1);
        Vec3 body = player.position();
        ArSpace.View view = new ArSpace.View(new Vector3d(body.x, body.y, body.z), player.yBodyRot, new Vector3d(eye.x, eye.y, eye.z),
                player.getViewYRot(1), player.getViewXRot(1));
        ArSpace.Vessels vessels = (id, origin, turn) -> ArRenderer.vessel(mc, id, 1, origin, turn);
        double reach = Config.CC_AR_DISTANCE.get();
        HitResult block = mc.hitResult;
        if (block == null || block.getType() != HitResult.Type.BLOCK) {
            // mc.hitResult reaches only the player's block reach; past it a wall must still stop the look (review should-fix 4).
            block = mc.level.clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        }
        double blocked = block.getType() == HitResult.Type.BLOCK ? block.getLocation().distanceTo(eye) : reach;
        Found best = null;
        double bestT = reach;
        for (Map.Entry<Integer, Map<String, ArGroup>> computer : ArClientScenes.mirror().computers().entrySet()) {
            for (Map.Entry<String, ArGroup> layer : computer.getValue().entrySet()) {
                ArGroup group = layer.getValue();
                if (!group.shown() || !ArSpace.toWorld(group, view, vessels, LAYER)) {
                    continue;
                }
                LAYER.invert();
                LAYER.transformPosition(ORIGIN.set(eye.x, eye.y, eye.z));
                LAYER.transformDirection(DIRECTION.set(look.x, look.y, look.z));
                for (Map.Entry<String, ArShape> shape : group.shapes().entrySet()) {
                    if (!everything && !shape.getValue().interact()) {
                        continue;
                    }
                    double t = RayPick.hit(shape.getValue().form(), ORIGIN.x, ORIGIN.y, ORIGIN.z, DIRECTION.x, DIRECTION.y, DIRECTION.z);
                    if (t < bestT && (everything || shape.getValue().through() || t < blocked)) {
                        bestT = t;
                        best = new Found(new Pick(computer.getKey(), layer.getKey(), shape.getKey(), eye.add(look.scale(t))), shape.getValue(),
                                t, blocked);
                    }
                }
            }
        }
        return best;
    }
}
