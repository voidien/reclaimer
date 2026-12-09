package com.voidreclaimer.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.voidreclaimer.dyson.DysonSphereData;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Dyson Sphere as seen from deep space, drawn around the sun in the sun's own frame (the sun sits at +Y).
 * Programmer art: coloured quads, no textures.
 *
 * <ul>
 *   <li>Swarm: points orbiting the star on tilted bands, more and brighter with every satellite (tiers 1-2), each shimmering
 *       slowly as it goes round; at a full swarm the bands join into faint continuous ribbons. A flare's shock ripples out
 *       through them ({@link FlareRipple}), and a satellite seen wearing out tumbles out of its band and fades.</li>
 *   <li>Shell: a geodesic-style lattice with welding sparks (tier 3) that fills in to a dark shell with a corona
 *       and glowing equatorial conduits (tier 4).</li>
 * </ul>
 * Power beams reach down to each running Quantum Receiver in sight.
 *
 * <p>Ruined Earth's sky draws the same thing round its own sun ({@link #renderThroughAir}), every alpha scaled by how much the air there
 * lets through ({@code SkyLook.spaceAlpha}). The client only has the swarm's numbers while in deep space (the attachment lives on that
 * level), so it keeps the last ones seen there ({@link #seen}) for Earth's sky.
 */
final class DysonSky {
    private static final float RADIUS = 99f;
    private static final int LATTICE_RINGS = 4;
    private static final int LATTICE_SPOKES = 12;
    private static final int SEGMENTS = 36;
    /** Angular radius (radians) of the shell around the star. */
    private static final float SHELL_RADIUS = 0.24f;
    /** Scratch for a swarm point and a quad's corners: the sky is drawn on the render thread only, so one of each does. */
    private static final float[] POINT = new float[3];
    private static final float[] CORNERS = new float[12];
    private static final int RIBBON_SEGMENTS = 96;
    private static final float[] RIBBON_EDGES = ribbonEdges();
    /** The ribbons' edges while a flare's ripple moves them. */
    private static final float[] RIPPLE_EDGES = new float[RIBBON_EDGES.length];

    /** Payloads on their way to the star: seen from deep space as blue streaks after a Mass Driver fires. */
    private static final int STREAK_TICKS = 120;
    private static final int STREAK_TRAIL = 10;
    private static final java.util.List<Streak> STREAKS = new java.util.ArrayList<>();
    /** Satellites seen wearing out, each tumbling out of its band as it fades (row n1206g-swarm-worn-tumble). Render thread only. */
    private static final int MAX_TUMBLES = 24;
    private static final int[] TUMBLE_POINT = new int[MAX_TUMBLES];
    private static final float[] TUMBLE_BORN = new float[MAX_TUMBLES];
    private static int tumbles;
    private static int nextTumble;
    /** The worn count and points drawn last frame, and the level they were seen in. */
    private static long lastWorn;
    private static int lastPoints;
    private static Object wearLevel;
    /** What every alpha drawn is scaled by: 1 in deep space, the air's see-through on Earth. Render thread only. */
    private static float air = 1f;
    /** The swarm as last seen from deep space, for a sky elsewhere; null before the first deep-space frame of this world. */
    private static DysonSphereData lastSeen;

    private static final class Streak {
        final float azimuth;
        final boolean truss;
        float born = Float.NaN;

        Streak(float azimuth, boolean truss) {
            this.azimuth = azimuth;
            this.truss = truss;
        }
    }

    static {
        com.voidreclaimer.client.ClientResets.register("launch streaks", STREAKS::size, STREAKS::clear);
        com.voidreclaimer.client.ClientResets.register("worn satellites tumbling", () -> tumbles, () -> {
            tumbles = 0;
            nextTumble = 0;
            wearLevel = null;
        });
        com.voidreclaimer.client.ClientResets.register("dyson sky last seen", () -> lastSeen == null ? 0 : 1, () -> lastSeen = null);
    }

    private DysonSky() {}

    /** Starts a streak from the direction the launch point hashes to. Client thread only. */
    static void addStreak(net.minecraft.core.BlockPos from, boolean truss) {
        long h = from.asLong() * 0x9E3779B97F4A7C15L;
        STREAKS.add(new Streak(((h >>> 20) & 0xFFFF) / 65536f * Mth.TWO_PI, truss));
    }

    /** Tint for the star's own disc: amber as the swarm thickens, dimmer as the shell closes. */
    static float[] sunTint(DysonSphereData data) {
        float sunlight = data.sunlight();
        float amber = data.tier() >= 2 ? 0.25f : data.swarmDensity() * 0.25f;
        return new float[]{1f, 1f - amber * 0.35f, 1f - amber, sunlight};
    }

    /** Remembers the swarm drawn in deep space, so a sky elsewhere can show it. */
    static void seen(DysonSphereData data) {
        lastSeen = data;
    }

    /** The swarm as last seen from deep space, or none built when it has not been seen in this world yet. */
    static DysonSphereData lastSeen() {
        return lastSeen == null ? DysonSphereData.createDefault() : lastSeen;
    }

    /** {@link #render} with every alpha scaled by {@code through}, the share of light the air lets through (0 to 1). */
    static void renderThroughAir(Matrix4f frame, Matrix4f view, net.minecraft.world.phys.Vec3 camera, DysonSphereData data, float time,
                                 float through) {
        if (through <= 0f) {
            return;
        }
        air = Math.min(through, 1f);
        try {
            render(frame, view, camera, data, time);
        } finally {
            air = 1f;
        }
    }

    /** Draws everything with alpha blending already on; {@code frame} puts the star at +Y. */
    static void render(Matrix4f frame, Matrix4f view, net.minecraft.world.phys.Vec3 camera, DysonSphereData data, float time) {
        if (data.tier() <= 0 && STREAKS.isEmpty()) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        // The quads are built from tangent vectors, so their winding depends on the view: draw both faces.
        RenderSystem.disableCull();
        drawStreaks(frame, time);
        if (data.tier() <= 0) {
            RenderSystem.enableCull();
            return;
        }
        drawSwarm(frame, data, time);
        if (data.shellProgress() > 0f || data.tier() >= 3) {
            drawShell(frame, data, time);
        }
        drawBeams(frame, view, camera, data, time);
        RenderSystem.enableCull();
    }

    /**
     * Layer C: additive power beams from the star to each running Quantum Receiver the player can see, brighter the more trusses
     * are launched. The beam ends at the sky point in the receiver's direction, so it seems to come down to the block.
     */
    private static void drawBeams(Matrix4f frame, Matrix4f view, net.minecraft.world.phys.Vec3 camera, DysonSphereData data, float time) {
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null || data.trusses() <= 0 || com.voidreclaimer.machine.QuantumReceiverBlockEntity.CLIENT_RECEIVERS.isEmpty()) {
            return;
        }
        float strength = 0.25f + 0.75f * com.voidreclaimer.machine.MassDriverMath.receiverFraction(data.trusses(), data.shellTotal());
        // The frame matrix carries the sun's tilt on top of the view; the star in view-space coordinates is that tilt applied to +Y.
        Matrix4f tilt = new Matrix4f(view).invert().mul(frame);
        Vector3f star = tilt.transformPosition(new Vector3f(0f, RADIUS, 0f));
        Vector3f forward = new Matrix4f(view).invert().transformDirection(new Vector3f(0f, 0f, -1f)).normalize();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        BufferBuilder builder = begin();
        var iterator = com.voidreclaimer.machine.QuantumReceiverBlockEntity.CLIENT_RECEIVERS.iterator();
        while (iterator.hasNext()) {
            net.minecraft.core.BlockPos pos = iterator.next();
            if (!(level.getBlockEntity(pos) instanceof com.voidreclaimer.machine.QuantumReceiverBlockEntity receiver)) {
                if (level.isLoaded(pos)) {
                    iterator.remove();
                }
                continue;
            }
            if (Math.abs(receiver.getSpeed()) < 1f) {
                continue;
            }
            Vector3f target = new Vector3f((float) (pos.getX() + 0.5 - camera.x), (float) (pos.getY() + 0.5 - camera.y),
                    (float) (pos.getZ() + 0.5 - camera.z));
            if (target.lengthSquared() < 1f) {
                continue;
            }
            target.normalize(RADIUS);
            Vector3f axis = new Vector3f(target).sub(star);
            Vector3f side = axis.cross(forward, new Vector3f());
            if (side.lengthSquared() < 1.0E-6f) {
                continue;
            }
            side.normalize();
            int segments = 24;
            for (int i = 0; i < segments; i++) {
                float t0 = i / (float) segments;
                float t1 = (i + 1) / (float) segments;
                // Pulses travel along the beam.
                float pulse = 0.55f + 0.45f * Mth.sin(t0 * 14f - time * 0.35f);
                Vector3f w0 = new Vector3f(side).mul(0.9f + 0.8f * t0);
                Vector3f w1 = new Vector3f(side).mul(0.9f + 0.8f * t1);
                Vector3f a = new Vector3f(star).lerp(target, t0);
                Vector3f b = new Vector3f(star).lerp(target, t1);
                float alpha = strength * pulse * (0.5f + 0.5f * t0);
                beamVertex(builder, view, a.x - w0.x, a.y - w0.y, a.z - w0.z, alpha);
                beamVertex(builder, view, a.x + w0.x, a.y + w0.y, a.z + w0.z, alpha);
                beamVertex(builder, view, b.x + w1.x, b.y + w1.y, b.z + w1.z, alpha);
                beamVertex(builder, view, b.x - w1.x, b.y - w1.y, b.z - w1.z, alpha);
            }
        }
        draw(builder);
        RenderSystem.defaultBlendFunc();
    }

    private static void beamVertex(BufferBuilder builder, Matrix4f view, float x, float y, float z, float alpha) {
        builder.addVertex(view, x, y, z).setColor(0.55f, 0.85f, 1f, alpha * air);
    }

    private static void drawStreaks(Matrix4f frame, float time) {
        if (STREAKS.isEmpty()) {
            return;
        }
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        BufferBuilder builder = begin();
        java.util.Iterator<Streak> it = STREAKS.iterator();
        while (it.hasNext()) {
            Streak streak = it.next();
            if (Float.isNaN(streak.born)) {
                streak.born = time;
            }
            float age = time - streak.born;
            if (age > STREAK_TICKS + STREAK_TRAIL) {
                it.remove();
                continue;
            }
            for (int i = 0; i < STREAK_TRAIL; i++) {
                float p = Mth.clamp((age - i * 0.8f) / STREAK_TICKS, 0f, 1f);
                if (p <= 0f || p >= 1f) {
                    continue;
                }
                // From 1.3 rad out to the star's disc, speeding up as it goes.
                float radius = 1.3f * (1f - p * p);
                float fade = 1f - i / (float) STREAK_TRAIL;
                float size = (streak.truss ? 0.7f : 0.5f) * fade;
                quad(builder, frame, onSphere(radius, streak.azimuth, 0f), size, 0.45f, 0.7f, 1f, 0.9f * fade);
            }
        }
        draw(builder);
        RenderSystem.defaultBlendFunc();
    }

    private static void drawSwarm(Matrix4f frame, DysonSphereData data, float time) {
        float density = Math.max(data.swarmDensity(), data.satellites() > 0 ? 0.04f : 0f);
        // No live satellite, no point: a swarm worn down to nothing is gone from the sky (tier 1 and up stay, by the tier reached).
        int points = data.satellites() > 0 ? Mth.clamp((int) (DysonSkyMath.MAX_SWARM_POINTS * density), 1, DysonSkyMath.MAX_SWARM_POINTS) : 0;
        noteWear(data, points, time);
        // Tier 1 is "faint"; the full swarm is bright. Once the shell closes the swarm is hidden behind it.
        float alpha = (0.25f + 0.65f * density) * (1f - data.shellProgress());
        if (alpha <= 0.01f) {
            return;
        }
        BufferBuilder builder = begin();
        // Pale blue-white, slightly cyan once dense.
        float green = 0.9f + 0.1f * density;
        // A flare's shock, rippling out through the bands: how old it is, or NaN for none.
        float rippleAge = FlareRipple.age(time);
        float ribbon = DysonSkyMath.ribbonAlpha(data.satellites()) * (1f - data.shellProgress());
        if (ribbon > 0f) {
            drawRibbons(builder, frame, 0.7f, green, 1f, ribbon, rippleAge);
        }
        // Every point's orbit is worked out once (DysonSkyMath); only its place on it moves. Each shimmers slowly as it goes round.
        for (int i = 0; i < points; i++) {
            float shock = DysonSkyMath.ripple(DysonSkyMath.RADIUS[i], rippleAge);
            float a = alpha * DysonSkyMath.shimmer(i, time);
            if (shock > 0f) {
                DysonSkyMath.swarmPoint(i, time, shock * DysonSkyMath.RIPPLE_PUSH, RADIUS, POINT);
                // The front lights what it passes.
                a = Math.min(1f, a * (1f + 0.8f * shock));
            } else {
                DysonSkyMath.swarmPoint(i, time, RADIUS, POINT);
            }
            quad(builder, frame, POINT[0], POINT[1], POINT[2], DysonSkyMath.SIZE[i], 0.7f, green, 1f, a);
        }
        // Worn satellites tumbling out of their bands, at least as bright as a tier 1 swarm so a last one is seen to go.
        float tumbleAlpha = Math.max(alpha, 0.5f * (1f - data.shellProgress()));
        for (int t = 0; t < tumbles; t++) {
            float age = time - TUMBLE_BORN[t];
            float fade = DysonSkyMath.tumbleFade(age);
            if (fade <= 0f) {
                continue;
            }
            int i = TUMBLE_POINT[t];
            DysonSkyMath.swarmPoint(i, time, DysonSkyMath.tumbleOut(age), RADIUS, POINT);
            quad(builder, frame, POINT[0], POINT[1], POINT[2], DysonSkyMath.SIZE[i], 0.85f, 0.8f, 0.7f, tumbleAlpha * fade);
        }
        draw(builder);
    }

    /**
     * Starts a tumble for each satellite seen wearing out since the last frame (at most {@link #MAX_TUMBLES} at once, the oldest
     * replaced first): the worn count the client was sent went up. The first frame in a level only notes the count, so arriving
     * starts none, and neither does a count set lower by a command, as that wears nothing.
     */
    private static void noteWear(DysonSphereData data, int points, float time) {
        Object level = net.minecraft.client.Minecraft.getInstance().level;
        long worn = data.worn();
        if (level != wearLevel || worn < lastWorn) {
            wearLevel = level;
        } else if (worn > lastWorn) {
            int count = (int) Math.min(worn - lastWorn, MAX_TUMBLES);
            for (int k = 0; k < count; k++) {
                int slot = nextTumble;
                nextTumble = (nextTumble + 1) % MAX_TUMBLES;
                tumbles = Math.max(tumbles, nextTumble == 0 ? MAX_TUMBLES : nextTumble);
                TUMBLE_POINT[slot] = DysonSkyMath.tumblePoint(k, worn, lastPoints, points);
                TUMBLE_BORN[slot] = time;
            }
        }
        lastWorn = worn;
        lastPoints = points;
    }

    /** At a full swarm: each band's middle orbit as a thin continuous strip, drawn under the points in their colour. */
    private static void drawRibbons(BufferBuilder builder, Matrix4f frame, float r, float g, float b, float alpha, float rippleAge) {
        int red = (int) (r * 255f);
        int green = (int) (g * 255f);
        int blue = (int) (b * 255f);
        int a = (int) (alpha * air * 255f);
        float[] edges = RIBBON_EDGES;
        if (rippleAge >= 0f && rippleAge < DysonSkyMath.RIPPLE_TICKS) {
            // While a ripple passes the edges move with it, so they are worked out again this frame.
            ribbonEdges(RIPPLE_EDGES, rippleAge);
            edges = RIPPLE_EDGES;
        }
        for (int band = 0; band < DysonSkyMath.BANDS; band++) {
            int start = band * (RIBBON_SEGMENTS + 1) * 6;
            for (int s = 0; s < RIBBON_SEGMENTS; s++) {
                int k = start + s * 6;
                builder.addVertex(frame, edges[k], edges[k + 1], edges[k + 2]).setColor(red, green, blue, a);
                builder.addVertex(frame, edges[k + 3], edges[k + 4], edges[k + 5]).setColor(red, green, blue, a);
                builder.addVertex(frame, edges[k + 9], edges[k + 10], edges[k + 11]).setColor(red, green, blue, a);
                builder.addVertex(frame, edges[k + 6], edges[k + 7], edges[k + 8]).setColor(red, green, blue, a);
            }
        }
    }

    /** The ribbons do not move, so their edges are worked out once: per band, per step round, the inner then the outer point. */
    private static float[] ribbonEdges() {
        return ribbonEdges(new float[DysonSkyMath.BANDS * (RIBBON_SEGMENTS + 1) * 6], Float.NaN);
    }

    /** Fills {@code edges} with the ribbons' edges, each pushed out by a ripple {@code rippleAge} ticks old (NaN: none). */
    private static float[] ribbonEdges(float[] edges, float rippleAge) {
        float[] point = new float[3];
        float w = DysonSkyMath.RIBBON_HALF_WIDTH;
        int k = 0;
        for (int band = 0; band < DysonSkyMath.BANDS; band++) {
            float push = DysonSkyMath.RIPPLE_PUSH * DysonSkyMath.ripple(DysonSkyMath.bandRadius(band), rippleAge);
            for (int s = 0; s <= RIBBON_SEGMENTS; s++) {
                float angle = Mth.TWO_PI * s / RIBBON_SEGMENTS;
                for (float offset : new float[]{push - w, push + w}) {
                    DysonSkyMath.bandPoint(band, angle, offset, RADIUS, point);
                    edges[k++] = point[0];
                    edges[k++] = point[1];
                    edges[k++] = point[2];
                }
            }
        }
        return edges;
    }

    private static void drawShell(Matrix4f frame, DysonSphereData data, float time) {
        float progress = data.shellProgress();
        boolean complete = data.tier() >= 4;
        float lattice = complete ? 1f : 0.45f + 0.55f * progress;

        BufferBuilder builder = begin();
        // Dark shell panels grow with progress and cover the star when complete.
        if (progress > 0f) {
            float cover = complete ? 1f : progress * progress;
            disc(builder, frame, SHELL_RADIUS, 0.05f, 0.045f, 0.04f, 0.9f * cover);
        }
        // Brass-and-silicon lattice: rings and spokes of thin bars.
        float bar = complete ? 0.5f : 0.22f;
        for (int ring = 1; ring <= LATTICE_RINGS; ring++) {
            float radius = SHELL_RADIUS * ring / LATTICE_RINGS;
            for (int s = 0; s < SEGMENTS; s++) {
                float a = Mth.TWO_PI * s / SEGMENTS;
                Vector3f center = onSphere(radius, a, 0f);
                quad(builder, frame, center, bar, 0.42f, 0.33f, 0.2f, lattice);
            }
        }
        for (int spoke = 0; spoke < LATTICE_SPOKES; spoke++) {
            float a = Mth.TWO_PI * spoke / LATTICE_SPOKES;
            for (int step = 1; step < LATTICE_RINGS * 3; step++) {
                Vector3f center = onSphere(SHELL_RADIUS * step / (LATTICE_RINGS * 3f), a, 0f);
                quad(builder, frame, center, bar * 0.8f, 0.36f, 0.3f, 0.22f, lattice);
            }
        }
        draw(builder);

        // Everything below is additive: sparks, conduits, corona.
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        builder = begin();
        if (!complete) {
            // Orange welding sparks that flicker along the lattice.
            RandomSource random = RandomSource.create(DysonSkyMath.SWARM_SEED + (long) (time / 6f));
            for (int i = 0; i < 10; i++) {
                float radius = SHELL_RADIUS * (0.2f + 0.8f * random.nextFloat());
                Vector3f center = onSphere(radius, random.nextFloat() * Mth.TWO_PI, 0f);
                quad(builder, frame, center, 0.5f, 1f, 0.55f, 0.15f, 0.9f * random.nextFloat());
            }
        } else {
            // Glowing equatorial conduits, and the corona leaking past the edge.
            for (int band = -1; band <= 1; band++) {
                for (int s = 0; s < SEGMENTS * 2; s++) {
                    float a = Mth.TWO_PI * s / (SEGMENTS * 2);
                    Vector3f center = onSphere(SHELL_RADIUS * (0.55f + 0.18f * band), a, 0f);
                    float pulse = 0.5f + 0.5f * Mth.sin(a * 6f - time * 0.15f);
                    quad(builder, frame, center, 0.3f, 1f, 0.6f, 0.2f, 0.25f + 0.5f * pulse);
                }
            }
            for (int s = 0; s < SEGMENTS * 2; s++) {
                float a = Mth.TWO_PI * s / (SEGMENTS * 2);
                float flicker = 0.6f + 0.4f * Mth.sin(a * 5f + time * 0.08f);
                quad(builder, frame, onSphere(SHELL_RADIUS * 1.04f, a, 0f), 1.1f, 1f, 0.8f, 0.45f, 0.35f * flicker);
            }
        }
        draw(builder);
        RenderSystem.defaultBlendFunc();
    }

    /** A point on the sky sphere at angular distance {@code radius} from the star, going round it by {@code angle}. */
    private static Vector3f onSphere(float radius, float angle, float tilt) {
        float sin = Mth.sin(radius);
        Vector3f p = new Vector3f(sin * Mth.cos(angle), Mth.cos(radius), sin * Mth.sin(angle));
        // Tilt the band about the X axis.
        float c = Mth.cos(tilt);
        float s = Mth.sin(tilt);
        return new Vector3f(p.x, p.y * c - p.z * s, p.y * s + p.z * c).mul(RADIUS);
    }

    private static void disc(BufferBuilder builder, Matrix4f frame, float angularRadius, float r, float g, float b, float alpha) {
        float a = alpha * air;
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            float a0 = Mth.TWO_PI * i / steps;
            float a1 = Mth.TWO_PI * (i + 1) / steps;
            Vector3f p0 = onSphere(angularRadius, a0, 0f);
            Vector3f p1 = onSphere(angularRadius, a1, 0f);
            Vector3f c = new Vector3f(0f, RADIUS, 0f);
            // A fan of quads that degenerate to triangles at the centre.
            builder.addVertex(frame, c.x, c.y, c.z).setColor(r, g, b, a);
            builder.addVertex(frame, p0.x, p0.y, p0.z).setColor(r, g, b, a);
            builder.addVertex(frame, p1.x, p1.y, p1.z).setColor(r, g, b, a);
            builder.addVertex(frame, c.x, c.y, c.z).setColor(r, g, b, a);
        }
    }

    /** A small quad facing the viewer at the middle of the sky sphere. */
    private static void quad(BufferBuilder builder, Matrix4f frame, Vector3f center, float size, float r, float g, float b, float a) {
        quad(builder, frame, center.x, center.y, center.z, size, r, g, b, a);
    }

    private static void quad(BufferBuilder builder, Matrix4f frame, float cx, float cy, float cz, float size,
                             float r, float g, float b, float a) {
        DysonSkyMath.quadCorners(frame, cx, cy, cz, size, CORNERS);
        // The colour as setColor(float...) would round it, once for the four corners.
        int red = (int) (r * 255f);
        int green = (int) (g * 255f);
        int blue = (int) (b * 255f);
        int alpha = (int) (a * air * 255f);
        float[] c = CORNERS;
        builder.addVertex(c[0], c[1], c[2]).setColor(red, green, blue, alpha);
        builder.addVertex(c[3], c[4], c[5]).setColor(red, green, blue, alpha);
        builder.addVertex(c[6], c[7], c[8]).setColor(red, green, blue, alpha);
        builder.addVertex(c[9], c[10], c[11]).setColor(red, green, blue, alpha);
    }

    private static BufferBuilder begin() {
        return com.mojang.blaze3d.vertex.Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private static void draw(BufferBuilder builder) {
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }
}
