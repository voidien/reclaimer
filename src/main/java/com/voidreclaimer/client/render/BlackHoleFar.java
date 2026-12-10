package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.BlackHoleSightPayload;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A black hole seen from afar (black holes Phase 3 PR 2, the owner's answers of 2026-11-14): a simple black disc in a glowing ring, in
 * its true direction, past the render distance, as the server tells of each one within its kind's sight ({@link BlackHoleSightPayload}).
 * Drawn at its true size on screen but never under a few pixels ({@link FarSize}), so a far small one is a faint speck; fading in over the
 * last tenth of its sight. Where it is: each point past two render distances is pulled in along its own line toward the far plane
 * ({@link FarSize#depth}, black holes Phase 4), so it keeps its pixel and the world in front of it hides it. Plain quads after the
 * particles, so chunk rendering is untouched (Sodium) and no shader is needed (Iris is unsupported); nothing of it writes depth. The one
 * renderer of real black holes: the few biggest on screen cross-fade into the full look ({@link BlackHoleLook}) as their shadow grows
 * from 4 to 10 pixels round (black holes Phase 4 PR 8), each on its own disk plane ({@code BlackHoleDisk}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BlackHoleFar {
    /** The ring, in edge radii: a thin bright line at the edge, then a glow fading out to {@link #GLOW_OUTER}. */
    private static final float RING_OUTER = 1.08f;
    static final float GLOW_OUTER = 3.0f;
    /** The whole picture, glow and all, is never under this many pixels round. */
    static final double MIN_PIXELS = 3.0;
    /** A mark held at the floor is dimmed with how far under it the true one is, to no less than this. */
    static final double DIMMEST = 0.35;
    /** A black hole new to the list fades in over this many ticks (the page's default, {@code n1128q-bh4-appear}). */
    static final double APPEARS_OVER = 10;
    /**
     * When each black hole in the list came into it, in the level's game ticks, or {@link Long#MIN_VALUE} for one that came at its
     * sight's edge and so needs no fade of its own; and the frame's time on that clock. Main thread.
     */
    private static java.util.Map<Vec3, Long> appearing = java.util.Map.of();
    private static double frameTicks;
    /** It fades in over the last tenth of its sight. */
    static final double FADES_OVER = 0.1;

    private static volatile List<BlackHoleSightPayload.Seen> seen = List.of();
    /** Whether a list has come from the server since joining, for {@code /vrclient statics}. */
    private static volatile boolean came;
    /** The last frame drawn in deep space, for {@code /vrclient blackholes}: the camera, the far plane, one pixel. */
    private static volatile Vec3 drawnFrom;
    private static volatile double drawnFar;
    private static volatile double drawnPixelShare;
    /** The far plane of the frame being drawn, for {@link FarSize#squeeze}. Render thread only. */
    private static float frameFar = Float.MAX_VALUE;
    /** Preview black holes on this client only ({@code /vrphoto blackhole many}), drawn and listed with the server's: nothing sent or saved. */
    private static volatile List<BlackHoleSightPayload.Seen> previews = List.of();
    /** The last frame's cost, for {@code /vrclient blackholes}: drawn and culled, quads, draw calls and microseconds. Render thread. */
    private static final java.util.Set<BlackHoleSightPayload.Seen> culled = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static int frameDrawn, frameQuads, frameCalls;
    /** The last frame's share of the full look for each black hole showing some (black holes Phase 4 PR 8). Render thread. */
    private static final java.util.Map<BlackHoleSightPayload.Seen, Double> weights = new java.util.IdentityHashMap<>();
    private static long frameMicros;

    static {
        // The server sends this list on joining deep space, so a count straight after joining is no leak (ClientResets.registerSent).
        com.voidreclaimer.client.ClientResets.registerSent("black holes in sight", () -> seen.size(), () -> came ? null : "no list yet",
                () -> {
                    seen = List.of();
                    appearing = java.util.Map.of();
                    came = false;
                    drawnFrom = null;
                    drawnFar = 0;
                    drawnPixelShare = 0;
                });
        com.voidreclaimer.client.ClientResets.register("preview black holes", () -> previews.size(), () -> previews = List.of());
    }

    /**
     * Puts {@code count} preview black holes on this client only, on a cube lattice {@code spacing} blocks apart round {@code middle},
     * leaving out the lattice point at the middle (a stress source for the look's cost, black holes Phase 4 PR 7); 0 clears them. Each
     * is a small one, 8 blocks round, seen from any distance.
     */
    public static int stress(Vec3 middle, int count, double spacing) {
        List<BlackHoleSightPayload.Seen> lattice = new java.util.ArrayList<>();
        int side = (int) Math.ceil(Math.cbrt(count + 1));
        double half = (side - 1) / 2.0;
        for (int i = 0; i < side && lattice.size() < count; i++) {
            for (int j = 0; j < side && lattice.size() < count; j++) {
                for (int k = 0; k < side && lattice.size() < count; k++) {
                    Vec3 at = middle.add((i - half) * spacing, (j - half) * spacing, (k - half) * spacing);
                    if (at.distanceToSqr(middle) > 1) {
                        lattice.add(new BlackHoleSightPayload.Seen(at, 8, 1.0e7));
                    }
                }
            }
        }
        previews = List.copyOf(lattice);
        return lattice.size();
    }

    /** One pixel's height on screen as a share of the distance: the projection's y scale is 1 / tan(half the vertical field of view). */
    static double pixelShare(RenderLevelStageEvent event) {
        return 2.0 / (event.getProjectionMatrix().m11() * Math.max(1, Minecraft.getInstance().getWindow().getHeight()));
    }

    /**
     * Whether something reaching {@code reach} round its middle, {@code toward} from the camera at {@code from}, shows in the frame's
     * view: its box where it is drawn, pulled in as {@link FarSize#squeeze} pulls it (which never moves two points further apart, so
     * the box round the drawn middle holds it all).
     */
    static boolean visible(net.minecraft.client.renderer.culling.Frustum frustum, Vec3 from, Vec3 toward, double reach, float far) {
        Vec3 drawn = from.add(toward.scale(FarSize.squeeze(toward.length(), far)));
        return frustum.isVisible(new net.minecraft.world.phys.AABB(drawn.x - reach, drawn.y - reach, drawn.z - reach,
                drawn.x + reach, drawn.y + reach, drawn.z + reach));
    }

    /** The far disc's glow's radius on screen, in pixels, as drawn: the true size or the floor's. */
    private static double outerPixels(BlackHoleSightPayload.Seen hole, double distance, double pixelShare) {
        return pixelShare > 0 ? FarSize.share(hole.edge() * GLOW_OUTER, distance, pixelShare, MIN_PIXELS) / pixelShare : 0;
    }

    private BlackHoleFar() {}

    /** Installed as {@link BlackHoleSightPayload#clientHandler}. */
    public static void onSight(BlackHoleSightPayload payload) {
        // A black hole new to the list fades in from now, unless it came at its sight's edge (FarSize.appear). On the main thread.
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.player != null ? mc.player.getEyePosition() : null;
        long now = mc.level != null ? mc.level.getGameTime() : 0;
        java.util.Map<Vec3, Long> kept = new java.util.HashMap<>();
        for (BlackHoleSightPayload.Seen hole : payload.holes()) {
            Long since = appearing.get(hole.centre());
            if (since == null) {
                boolean edge = eye == null || FarSize.fade(hole.centre().distanceTo(eye), hole.sight(), FADES_OVER) < 1;
                since = edge ? Long.MIN_VALUE : now;
            }
            kept.put(hole.centre(), since);
        }
        appearing = kept;
        seen = payload.holes();
        came = true;
    }

    /**
     * How far a black hole has faded in, at its sight's edge ({@link FarSize#fade}) and since it came to the list
     * ({@link FarSize#appear}): what its shadow's and its light's alpha are scaled by.
     */
    private static float shown(BlackHoleSightPayload.Seen hole, double distance) {
        return (float) (FarSize.fade(distance, hole.sight(), FADES_OVER) * came(hole));
    }

    /** How far a black hole has faded in since it came to the list, as of the last frame: 1 for one that needs no fade of its own. */
    private static double came(BlackHoleSightPayload.Seen hole) {
        Long since = appearing.get(hole.centre());
        return since == null || since == Long.MIN_VALUE ? 1 : FarSize.appear(frameTicks - since, APPEARS_OVER, 1);
    }

    /** The black holes the server last told of, for {@code /vrclient} and tests. */
    public static List<BlackHoleSightPayload.Seen> seen() {
        return seen;
    }

    /**
     * The lines of {@code /vrclient blackholes}: the heading, then one for each black hole in the last list, nearest first, as the last
     * frame drew it ({@link BlackHoleReadout}).
     */
    /** The server's black holes and this client's previews, together. */
    private static List<BlackHoleSightPayload.Seen> all() {
        List<BlackHoleSightPayload.Seen> server = seen, mine = previews;
        if (mine.isEmpty()) {
            return server;
        }
        List<BlackHoleSightPayload.Seen> both = new java.util.ArrayList<>(server);
        both.addAll(mine);
        return both;
    }

    public static List<String> readout() {
        Minecraft mc = Minecraft.getInstance();
        boolean deepSpace = mc.level != null && mc.level.dimension().equals(ModDimensions.DEEP_SPACE);
        List<BlackHoleSightPayload.Seen> holes = all();
        java.util.Set<BlackHoleSightPayload.Seen> mock = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        mock.addAll(previews);
        Vec3 from = drawnFrom != null ? drawnFrom : mc.player != null ? mc.player.getEyePosition() : Vec3.ZERO;
        double far = deepSpace ? drawnFar : 0;
        double pixelShare = deepSpace ? drawnPixelShare : 0;
        List<String> lines = new java.util.ArrayList<>();
        lines.add(BlackHoleReadout.heading(holes.size(), deepSpace));
        if (deepSpace && pixelShare > 0) {
            lines.add(BlackHoleReadout.frame(frameDrawn, culled.size(), frameCalls, frameQuads, frameMicros));
        }
        List<BlackHoleSightPayload.Seen> nearest = new java.util.ArrayList<>(holes);
        nearest.sort(java.util.Comparator.comparingDouble(hole -> hole.centre().distanceToSqr(from)));
        for (int i = 0; i < nearest.size(); i++) {
            BlackHoleSightPayload.Seen hole = nearest.get(i);
            Vec3 c = hole.centre();
            double distance = c.distanceTo(from);
            lines.add(BlackHoleReadout.line(i + 1, c.x, c.y, c.z, hole.edge(), hole.sight(), distance, far, pixelShare)
                    + (pixelShare > 0 ? BlackHoleReadout.drawnAs(culled.contains(hole), FarSize.segments(outerPixels(hole, distance, pixelShare))) : "")
                    + BlackHoleReadout.weight(weights.getOrDefault(hole, 0.0)) + BlackHoleReadout.coming(came(hole))
                    + BlackHoleReadout.disk(BlackHoleDisk.of(c.x, c.y, c.z)) + (mock.contains(hole) ? ", a preview" : ""));
        }
        String look = DebugBlackHole.readout();
        if (look != null) {
            lines.add(look);
        }
        return lines;
    }

    /** Last of all, so everything else in the stage is drawn for the depth test to see. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.BLACK_HOLE_FAR_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null
                || !mc.level.dimension().equals(ModDimensions.DEEP_SPACE)) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 from = camera.getPosition();
        float far = mc.gameRenderer.getDepthFar();
        // One pixel's height as a share of the distance: the projection's y scale is 1 / tan(half the vertical field of view).
        double pixelShare = pixelShare(event);
        long start = System.nanoTime();
        frameTicks = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        List<BlackHoleSightPayload.Seen> holes = all();
        culled.clear();
        weights.clear();
        frameDrawn = 0;
        frameQuads = 0;
        frameCalls = 0;
        drawnFrom = from;
        drawnFar = far;
        frameFar = far;
        drawnPixelShare = pixelShare;
        // Only those in view and in sight, far to near.
        List<BlackHoleSightPayload.Seen> order = new java.util.ArrayList<>(holes.size());
        for (BlackHoleSightPayload.Seen hole : holes) {
            Vec3 toward = hole.centre().subtract(from);
            double distance = toward.length();
            if (distance < 1e-3 || FarSize.fade(distance, hole.sight(), FADES_OVER) <= 0) {
                continue;
            }
            double reach = outerPixels(hole, distance, pixelShare) * pixelShare * distance;
            if (pixelShare > 0 && hole.edge() / distance / pixelShare > BlackHoleShape.LOOK_FROM_PIXELS) {
                // Big enough for the full look, whose disk reaches further than the far disc's glow.
                reach = Math.max(reach, hole.edge() * BlackHoleLook.REACH);
            }
            if (!visible(event.getFrustum(), from, toward, reach, far)) {
                culled.add(hole);
                continue;
            }
            order.add(hole);
        }
        if (order.isEmpty()) {
            frameMicros = (System.nanoTime() - start) / 1000;
            return;
        }
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f up = new Vector3f(camera.getUpVector());
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        // Far to near, every shadow, then every glow: two draw calls in all, however many are in sight. Nothing writes depth, so the
        // order paints them; a farther speck's glow over a nearer one's shadow is a few pixels at most.
        order.sort(java.util.Comparator.comparingDouble(hole -> -hole.centre().distanceToSqr(from)));
        // The biggest few on screen cross-fade into the full look by their shadow's size (black holes Phase 4 PR 8).
        int count = order.size();
        double[] pixels = new double[count], x = new double[count], y = new double[count], z = new double[count];
        for (int i = 0; i < count; i++) {
            Vec3 c = order.get(i).centre();
            pixels[i] = order.get(i).edge() / c.distanceTo(from) / pixelShare;
            x[i] = c.x;
            y[i] = c.y;
            z[i] = c.z;
        }
        // The client options: none with the full look off, fewer at a lower quality (n1128q-bh4-config).
        boolean[] picked = BlackHoleShape.pickFull(pixels, x, y, z,
                BlackHoleQuality.current().fullLooks(com.voidreclaimer.ClientConfig.BLACK_HOLE_FULL_LOOK.get()));
        float[] weight = new float[count];
        for (int i = 0; i < count; i++) {
            weight[i] = picked[i] ? (float) BlackHoleShape.lookWeight(pixels[i]) : 0f;
            if (weight[i] > 0) {
                weights.put(order.get(i), (double) weight[i]);
            }
        }
        VertexConsumer dark = buffers.getBuffer(BlackHoleRenderTypes.SHADOW);
        for (int i = 0; i < count; i++) {
            // A full look draws its own shadow, between its far half and its near one: the same size and alpha, so never two.
            if (weight[i] <= 0) {
                draw(dark, true, order.get(i), from, pixelShare, pose, left, up, 1f);
            }
        }
        buffers.endBatch(BlackHoleRenderTypes.SHADOW);
        VertexConsumer glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        for (int i = 0; i < count; i++) {
            if (weight[i] < 1) {
                draw(glow, false, order.get(i), from, pixelShare, pose, left, up, 1f - weight[i]);
            }
        }
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
        frameCalls = 2;
        double time = BlackHoleShape.seconds(mc.level.getGameTime(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        for (int i = 0; i < count; i++) {
            if (weight[i] > 0) {
                BlackHoleSightPayload.Seen hole = order.get(i);
                Vec3 toward = hole.centre().subtract(from);
                float fade = shown(hole, toward.length());
                Vector3f c = new Vector3f((float) toward.x, (float) toward.y, (float) toward.z);
                frameQuads += BlackHoleLook.draw(buffers, pose, c, (float) hole.edge(), BlackHoleDisk.of(hole.centre().x, hole.centre().y,
                        hole.centre().z), left, up, time, far, pixelShare, weight[i] * fade, fade);
                frameCalls += BlackHoleLook.calls();
            }
        }
        frameDrawn = count;
        frameMicros = (System.nanoTime() - start) / 1000;
    }

    /** One black hole's black disc ({@code shadow}) or its ring and glow, where and how big it is drawn; nothing past its sight. */
    private static void draw(VertexConsumer out, boolean shadow, BlackHoleSightPayload.Seen hole, Vec3 from, double pixelShare,
                             Matrix4f pose, Vector3f left, Vector3f up, float share) {
        Vec3 toward = hole.centre().subtract(from);
        double distance = toward.length();
        float fade = shown(hole, distance);
        if (distance < 1e-3 || fade <= 0f) {
            return;
        }
        Vector3f c = new Vector3f((float) toward.x, (float) toward.y, (float) toward.z);
        double outer = hole.edge() * GLOW_OUTER;
        // In edge radii as drawn: the true edge, or the floor's share of it.
        float unit = (float) (FarSize.share(outer, distance, pixelShare, MIN_PIXELS) * distance / GLOW_OUTER);
        int n = FarSize.segments(outerPixels(hole, distance, pixelShare));
        if (shadow) {
            ring(out, n, pose, c, left, up, 0f, unit, 0f, 0f, 0f, fade, 0f, 0f, 0f, fade);
            frameQuads += n;
            return;
        }
        float bright = share * fade * (float) FarSize.dimming(outer, distance, pixelShare, MIN_PIXELS, DIMMEST);
        ring(out, n, pose, c, left, up, unit, unit * RING_OUTER, 1.0f, 0.86f, 0.62f, 0.95f * bright, 1.0f, 0.78f, 0.5f, 0.8f * bright);
        ring(out, n, pose, c, left, up, unit * RING_OUTER, unit * GLOW_OUTER, 1.0f, 0.62f, 0.3f, 0.55f * bright, 0.55f, 0.16f, 0.04f, 0f);
        frameQuads += 2 * n;
    }

    /** A flat ring facing the camera (a disc, from 0) in {@code n} pieces, its colour going from the inner one to the outer. */
    private static void ring(VertexConsumer out, int n, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float inner, float outer,
                             float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1) {
        for (int i = 0; i < n; i++) {
            float from = Mth.TWO_PI * i / n;
            float to = Mth.TWO_PI * (i + 1) / n;
            vertex(out, pose, c, left, up, from, inner, r0, g0, b0, a0);
            vertex(out, pose, c, left, up, from, outer, r1, g1, b1, a1);
            vertex(out, pose, c, left, up, to, outer, r1, g1, b1, a1);
            vertex(out, pose, c, left, up, to, inner, r0, g0, b0, a0);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float angle, float distance,
                               float red, float green, float blue, float alpha) {
        float cos = Mth.cos(angle) * distance;
        float sin = Mth.sin(angle) * distance;
        float x = c.x + left.x * cos + up.x * sin, y = c.y + left.y * cos + up.y * sin, z = c.z + left.z * cos + up.z * sin;
        float k = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), frameFar);
        out.addVertex(pose, x * k, y * k, z * k).setColor(red, green, blue, Mth.clamp(alpha, 0f, 1f));
    }
}
