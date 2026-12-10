package com.voidreclaimer.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.earth.SkyEra;
import com.voidreclaimer.earth.SkyLook;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The sky of ruined Earth in its three eras ({@link SkyEra}, looks in {@link SkyLook}): a vertical gradient dome and a
 * tinted sun disc. Like {@link DeepSpaceEffects} it goes through the {@code renderSky} extension hook, so chunk
 * rendering stays untouched (Sodium-safe). Fog distance and color follow the era in {@link RuinedEarthFog}. The Dyson swarm and
 * shell hang round the sun as in deep space ({@link DysonSky}), faint through the smog and clearer as the sky heals
 * ({@link SkyLook#spaceAlpha}).
 */
public final class RuinedEarthEffects extends DimensionSpecialEffects {
    /** Must match the {@code effects} field of {@code dimension_type/ruined_earth.json}. */
    public static final ResourceLocation ID = VoidReclaimer.id("ruined_earth");
    private static final ResourceLocation SUN_TEXTURE = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
    private static final float SKY_RADIUS = 100f;
    /** Rings of the dome from straight down to straight up, and segments around. */
    private static final int RINGS = 16;
    private static final int SEGMENTS = 24;
    private static final int SHIMMER_BANDS = 3;
    private static final int SHIMMER_SEGMENTS = 64;
    private static final int SHIMMER = 0x46D8B8;
    private static final float SHIMMER_ALPHA = 120f;
    /** The night band: segments round the sky, half its width in blocks at the sky's radius (about 6 degrees), and its colour, the swarm's. */
    private static final int BAND_SEGMENTS = 96;
    private static final float BAND_HALF_WIDTH = 10f;
    private static final float BAND_RED = 0.55f;
    private static final float BAND_GREEN = 0.85f;
    private static final float BAND_BLUE = 1f;
    /** How lit the camera's place is at night, worked out once a lightmap update (its first pixel). */
    private float lightmapLit;

    public RuinedEarthEffects() {
        super(192f, false, SkyType.NORMAL, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor;
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTicks) {
        return null;
    }

    /** True means "handled": the ruined era has no clouds, the others let vanilla draw them. */
    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY,
                                double camZ, Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        return !SkyLook.in(level).clouds();
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        long started = FrameCost.start();
        boolean result = renderSkyTimed(level, ticks, partialTick, modelViewMatrix, camera, projectionMatrix, isFoggy, setupFog);
        FrameCost.end(FrameCost.RUINED_EARTH_SKY, started);
        return result;
    }

    private boolean renderSkyTimed(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                                   Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        FogType fluid = camera.getFluidInCamera();
        if (fluid == FogType.LAVA || fluid == FogType.POWDER_SNOW || fluid == FogType.WATER) {
            return false;
        }
        SkyLook look = SkyLook.in(level);

        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // Everything up here is seen from inside the sphere.
        RenderSystem.disableCull();
        FogRenderer.setupNoFog();

        float timeOfDay = level.getTimeOfDay(partialTick);
        var dyson = level.getData(com.voidreclaimer.registry.ModAttachments.EARTH_DYSON_SKY);
        float lit = litAt(level, camera.getPosition());
        drawDome(pose.last().pose(), look, EarthNightMath.domeNight(timeOfDay, lit));
        if (com.voidreclaimer.earth.ClimateShield.isUp(level)) {
            drawShimmer(pose.last().pose(), ticks + partialTick);
        }

        Matrix4f view = new Matrix4f(pose.last().pose());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        pose.mulPose(Axis.XP.rotationDegrees(timeOfDay * 360f));
        Matrix4f sun = pose.last().pose();
        float half = look.sunHalfSize();
        float r = ((look.sunColor() >> 16) & 0xFF) / 255f;
        float g = ((look.sunColor() >> 8) & 0xFF) / 255f;
        float b = (look.sunColor() & 0xFF) / 255f;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(r, g, b, look.sunAlpha());
        // The texture is black where it isn't sun, so it adds light rather than covering the sky.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShaderTexture(0, SUN_TEXTURE);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(sun, -half, SKY_RADIUS, -half).setUv(0f, 0f);
        builder.addVertex(sun, half, SKY_RADIUS, -half).setUv(1f, 0f);
        builder.addVertex(sun, half, SKY_RADIUS, half).setUv(1f, 1f);
        builder.addVertex(sun, -half, SKY_RADIUS, half).setUv(0f, 1f);
        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        drawDyson(sun, view, camera, look, ticks + partialTick);
        drawNightBand(sun, EarthNightMath.bandAlpha(timeOfDay, dyson.satellites(), look.spaceAlpha()));
        pose.popPose();

        setupFog.run();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        return true;
    }

    /** The swarm and shell round the sun, drawn after it so a closing shell covers it as it does from deep space; timed on a line of its own. */
    private static void drawDyson(Matrix4f sun, Matrix4f view, Camera camera, SkyLook look, float time) {
        long started = FrameCost.start();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        // Ruined Earth's synced copy of deep space's numbers (dyson/EarthDysonSky): this client has no deep-space level here.
        var level = net.minecraft.client.Minecraft.getInstance().level;
        var dyson = level == null ? com.voidreclaimer.dyson.DysonSphereData.createDefault()
                : level.getData(com.voidreclaimer.registry.ModAttachments.EARTH_DYSON_SKY);
        DysonSky.renderThroughAir(sun, view, camera.getPosition(), dyson, time, look.spaceAlpha());
        // DysonSky turns culling back on; the rest of this sky is seen from inside.
        RenderSystem.disableCull();
        FrameCost.end(FrameCost.DYSON_EARTH_SKY, started);
    }

    /**
     * The swarm's band of reflected light across the night sky: a soft strip along the sun's own path, brightest opposite the sun,
     * added light so it glows on the dark dome; by day {@code alpha} is 0 and nothing is drawn. Timed with the swarm.
     */
    private static void drawNightBand(Matrix4f sun, float alpha) {
        if (alpha <= 0.002f) {
            return;
        }
        long started = FrameCost.start();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int segment = 0; segment < BAND_SEGMENTS; segment++) {
            float a0 = segment * Mth.TWO_PI / BAND_SEGMENTS;
            float a1 = (segment + 1) * Mth.TWO_PI / BAND_SEGMENTS;
            float m0 = alpha * EarthNightMath.bandAlong(a0);
            float m1 = alpha * EarthNightMath.bandAlong(a1);
            bandVertex(builder, sun, -BAND_HALF_WIDTH, a0, 0f);
            bandVertex(builder, sun, -BAND_HALF_WIDTH, a1, 0f);
            bandVertex(builder, sun, 0f, a1, m1);
            bandVertex(builder, sun, 0f, a0, m0);
            bandVertex(builder, sun, 0f, a0, m0);
            bandVertex(builder, sun, 0f, a1, m1);
            bandVertex(builder, sun, BAND_HALF_WIDTH, a1, 0f);
            bandVertex(builder, sun, BAND_HALF_WIDTH, a0, 0f);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        FrameCost.end(FrameCost.DYSON_EARTH_SKY, started);
    }

    /** A point of the band in the sun's frame, where the sun stands at +y: {@code fromSun} round the sun's path, {@code across} off it. */
    private static void bandVertex(BufferBuilder builder, Matrix4f sun, float across, float fromSun, float alpha) {
        builder.addVertex(sun, across, Mth.cos(fromSun) * SKY_RADIUS, Mth.sin(fromSun) * SKY_RADIUS)
                .setColor(BAND_RED, BAND_GREEN, BAND_BLUE, alpha);
    }

    /** Restored sectors under the mirrors keep their sky light after sunset (look only: the server's light is vanilla's). */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker, float skyLight,
                                     int pixelX, int pixelY, org.joml.Vector3f colors) {
        if (pixelX == 0 && pixelY == 0) {
            lightmapLit = litAt(level, net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        }
        if (lightmapLit > 0f) {
            EarthNightMath.lift(colors, skyDarken, EarthNightMath.litSkyDarken(skyDarken, lightmapLit), skyLight);
        }
    }

    /** How lit the place at {@code eye} is at night (0 to 1): restored ground round it under the swarm's light satellites. */
    static float litAt(ClientLevel level, Vec3 eye) {
        return EarthNightMath.lit(EarthNightMath.restoredNear(com.voidreclaimer.earth.SectorMap.of(level), eye.x, eye.z),
                level.getData(com.voidreclaimer.registry.ModAttachments.EARTH_DYSON_SKY).lightSatellites());
    }

    /** The Climate Shield: faint bands of pale green high in the sky, drifting slowly, a lasting mark that it stands. Plain blending: added light is lost on a pale day sky. */
    private static void drawShimmer(Matrix4f frame, float time) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int band = 0; band < SHIMMER_BANDS; band++) {
            float low = Mth.DEG_TO_RAD * (32f + band * 14f);
            float high = low + Mth.DEG_TO_RAD * 7f;
            for (int segment = 0; segment < SHIMMER_SEGMENTS; segment++) {
                float a0 = segment * Mth.TWO_PI / SHIMMER_SEGMENTS;
                float a1 = (segment + 1) * Mth.TWO_PI / SHIMMER_SEGMENTS;
                int alpha0 = shimmerAlpha(a0, band, time);
                int alpha1 = shimmerAlpha(a1, band, time);
                vertex(builder, frame, low, a0, SHIMMER, 0);
                vertex(builder, frame, low, a1, SHIMMER, 0);
                vertex(builder, frame, (low + high) / 2f, a1, SHIMMER, alpha1);
                vertex(builder, frame, (low + high) / 2f, a0, SHIMMER, alpha0);
                vertex(builder, frame, (low + high) / 2f, a0, SHIMMER, alpha0);
                vertex(builder, frame, (low + high) / 2f, a1, SHIMMER, alpha1);
                vertex(builder, frame, high, a1, SHIMMER, 0);
                vertex(builder, frame, high, a0, SHIMMER, 0);
            }
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static int shimmerAlpha(float azimuth, int band, float time) {
        float wave = Mth.sin(azimuth * (3 + band) + time * 0.01f * (band + 1) + band * 2f);
        return (int) (SHIMMER_ALPHA * (0.6f + 0.4f * wave));
    }

    /** A sphere around the camera, horizon color from straight down up to the horizon, then fading to the zenith color. */
    private static void drawDome(Matrix4f frame, SkyLook look, float night) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int ring = 0; ring < RINGS; ring++) {
            float lowAngle = Mth.lerp(ring / (float) RINGS, -Mth.HALF_PI, Mth.HALF_PI);
            float highAngle = Mth.lerp((ring + 1) / (float) RINGS, -Mth.HALF_PI, Mth.HALF_PI);
            int lowColor = colorAt(look, lowAngle, night);
            int highColor = colorAt(look, highAngle, night);
            for (int segment = 0; segment < SEGMENTS; segment++) {
                float a0 = segment * Mth.TWO_PI / SEGMENTS;
                float a1 = (segment + 1) * Mth.TWO_PI / SEGMENTS;
                vertex(builder, frame, lowAngle, a0, lowColor);
                vertex(builder, frame, lowAngle, a1, lowColor);
                vertex(builder, frame, highAngle, a1, highColor);
                vertex(builder, frame, highAngle, a0, highColor);
            }
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    /** Horizon color at and below the horizon; above it, a smooth rise to the zenith color; both toward the night's by {@code night}. */
    private static int colorAt(SkyLook look, float elevation, float night) {
        int horizon = SkyLook.mix(look.horizon(), EarthNightMath.NIGHT_HORIZON, night);
        if (elevation <= 0f) {
            return horizon;
        }
        float t = Mth.sqrt(elevation / Mth.HALF_PI);
        return SkyLook.mix(horizon, SkyLook.mix(look.zenith(), EarthNightMath.NIGHT_ZENITH, night), t);
    }

    private static void vertex(BufferBuilder builder, Matrix4f frame, float elevation, float azimuth, int rgb) {
        vertex(builder, frame, elevation, azimuth, rgb, 255);
    }

    private static void vertex(BufferBuilder builder, Matrix4f frame, float elevation, float azimuth, int rgb, int alpha) {
        float horizontal = Mth.cos(elevation) * SKY_RADIUS;
        builder.addVertex(frame, Mth.sin(azimuth) * horizontal, Mth.sin(elevation) * SKY_RADIUS, Mth.cos(azimuth) * horizontal)
                .setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha);
    }
}
