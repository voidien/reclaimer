package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.mixin.CameraBenchAccessor;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/**
 * The ship cameras' benchmark ({@code /vrclient camtest}, the owner's first step on IDEA-006, rows n1215m-cam-*): a debug-only camera,
 * no block, item, save or packet, placed by command, whose picture is made three ways at 160 by 90, five times a second, and shown
 * side by side at the top left: <b>real</b>, a second render of the loaded world from the camera into its own framebuffer (the game's
 * own {@code LevelRenderer.renderLevel}, so Sodium draws its terrain as it does the main view's); <b>sensor</b>, the blocks, things and
 * vessels the client already has, projected as dots shaded by distance; and <b>stylized</b>, a coarser sample of the same drawn as depth
 * bands and edges on scan lines at half size. Each is timed under {@code /vrclient framecost} ({@code render/camera/real} and so on) and
 * by its own stats ({@code /vrclient camtest stats}): CPU time a camera update, mean and worst, and the real picture's GPU time from a
 * timer query. Off until asked; nothing runs and nothing is held while off. Leaving the world turns it off and frees its pictures.
 *
 * <p>The real picture is drawn at the start of a frame ({@code RenderFrameEvent.Pre}), before the main view: everything a second
 * {@code renderLevel} leaves behind (the frustum, the dispatchers' camera, fog, Sodium's visible sections) the main view's own call sets
 * again straight after, and anything it draws into the main framebuffer (Fabulous graphics' passes) the main view clears.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CameraBench {
    public static final ResourceLocation ID = VoidReclaimer.id("camera_bench");
    private static final ResourceLocation REAL_TEXTURE = VoidReclaimer.id("camera_bench/real");
    private static final ResourceLocation SENSOR_TEXTURE = VoidReclaimer.id("camera_bench/sensor");
    private static final ResourceLocation STYLIZED_TEXTURE = VoidReclaimer.id("camera_bench/stylized");
    /** The camera's vertical field of view, degrees. */
    static final double FOV = 70.0;
    /**
     * How far the sensor sees, blocks: every second block out to {@link #SENSOR_NEAR}, every fourth beyond. The stylized view samples
     * every fourth block all the way.
     */
    static final double SENSOR_RANGE = 64.0;
    static final double SENSOR_NEAR = 32.0;
    static final int SENSOR_STRIDE = 2;
    static final int STYLIZED_STRIDE = 4;

    private static final int REAL = 0;
    private static final int SENSOR = 1;
    private static final int STYLIZED = 2;
    private static final String[] NAMES = {"real", "sensor", "stylized"};

    private static boolean on;
    /** Null while following the player's eye. */
    private static CameraBenchMath.View fixed;
    private static final boolean[] SHOWN = {true, true, true};
    private static final CameraBenchMath.Gate GATE = new CameraBenchMath.Gate(CameraBenchMath.RATE);
    private static final Stat[] STATS = {new Stat(), new Stat(), new Stat()};
    private static final Stat REAL_GPU = new Stat();
    private static int points;
    /** How far the real picture sees, blocks, through its fog; 0 (until {@code camtest range} sets one): the whole render distance. */
    private static int range;
    /** True only while the real picture's second render runs, so the fog handler touches no other render. */
    private static boolean renderingReal;

    private static TextureTarget realTarget;
    private static DynamicTexture sensorTexture;
    private static DynamicTexture stylizedTexture;
    private static BenchCamera camera;
    private static int gpuQuery = -1;
    private static boolean gpuQueryWaiting;

    static {
        ClientResets.register("camera bench", () -> on ? 1 : 0, CameraBench::off);
    }

    private CameraBench() {}

    /** One picture's times a camera update, nanoseconds. */
    static final class Stat {
        long count;
        long total;
        long worst;

        void add(long nanos) {
            count++;
            total += nanos;
            worst = Math.max(worst, nanos);
        }

        void clear() {
            count = 0;
            total = 0;
            worst = 0;
        }

        String line() {
            return count == 0 ? "none yet"
                    : String.format(Locale.ROOT, "mean %.2f ms, worst %.2f ms over %d updates", total / 1.0E6 / count, worst / 1.0E6, count);
        }
    }

    /**
     * {@code /vrclient camtest here} (a fixed camera where the eye is, looking where it looks), {@code at X Y Z YAW PITCH}, {@code follow}
     * (the eye, every update), {@code show all|real|sensor|stylized}, {@code rate N}, {@code range N|full}, {@code stats} and {@code off}.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("camtest")
                .then(Commands.literal("here").executes(c -> here(c.getSource())))
                .then(Commands.literal("follow").executes(c -> start(c.getSource(), null, "following your eye")))
                .then(Commands.literal("at").then(Commands.argument("x", FloatArgumentType.floatArg())
                        .then(Commands.argument("y", FloatArgumentType.floatArg()).then(Commands.argument("z", FloatArgumentType.floatArg())
                                .then(Commands.argument("yaw", FloatArgumentType.floatArg()).then(Commands.argument("pitch", FloatArgumentType.floatArg(-90f, 90f))
                                        .executes(c -> start(c.getSource(), view(FloatArgumentType.getFloat(c, "x"), FloatArgumentType.getFloat(c, "y"),
                                                FloatArgumentType.getFloat(c, "z"), FloatArgumentType.getFloat(c, "yaw"), FloatArgumentType.getFloat(c, "pitch")), "placed"))))))))
                .then(Commands.literal("show")
                        .then(Commands.literal("all").executes(c -> show(c.getSource(), -1)))
                        .then(Commands.literal("real").executes(c -> show(c.getSource(), REAL)))
                        .then(Commands.literal("sensor").executes(c -> show(c.getSource(), SENSOR)))
                        .then(Commands.literal("stylized").executes(c -> show(c.getSource(), STYLIZED))))
                .then(Commands.literal("rate").then(Commands.argument("perSecond", IntegerArgumentType.integer(1, CameraBenchMath.MAX_RATE))
                        .executes(c -> rate(c.getSource(), IntegerArgumentType.getInteger(c, "perSecond")))))
                .then(Commands.literal("range")
                        .then(Commands.literal("full").executes(c -> range(c.getSource(), 0)))
                        .then(Commands.argument("blocks", IntegerArgumentType.integer(CameraBenchMath.MIN_RANGE, CameraBenchMath.MAX_RANGE))
                                .executes(c -> range(c.getSource(), IntegerArgumentType.getInteger(c, "blocks")))))
                .then(Commands.literal("stats").executes(c -> stats(c.getSource())))
                .then(Commands.literal("off").executes(c -> {
                    off();
                    c.getSource().sendSuccess(() -> Component.literal("Camera test off; its pictures are freed"), false);
                    return 1;
                }));
    }

    private static CameraBenchMath.View view(double x, double y, double z, float yaw, float pitch) {
        return new CameraBenchMath.View(x, y, z, yaw, pitch, FOV, CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT);
    }

    private static int here(CommandSourceStack source) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0;
        }
        Vec3 eye = mc.player.getEyePosition();
        return start(source, view(eye.x, eye.y, eye.z, mc.player.getYRot(), mc.player.getXRot()), "placed at your eye");
    }

    private static int start(CommandSourceStack source, CameraBenchMath.View view, String how) {
        fixed = view;
        on = true;
        GATE.reset();
        for (Stat stat : STATS) {
            stat.clear();
        }
        REAL_GPU.clear();
        String where = view == null ? "" : String.format(Locale.ROOT, " at %.1f %.1f %.1f, yaw %.0f, pitch %.0f", view.x(), view.y(), view.z(), view.yaw(), view.pitch());
        source.sendSuccess(() -> Component.literal("Camera test on, " + how + where + ": 160x90, " + GATE.rate() + " a second"), false);
        return 1;
    }

    /** {@code /vrclient camtest range N|full}: how far the real picture sees, through its fog; kept until the game closes. */
    private static int range(CommandSourceStack source, int blocks) {
        range = blocks;
        for (Stat stat : STATS) {
            stat.clear();
        }
        REAL_GPU.clear();
        source.sendSuccess(() -> Component.literal("Camera test: the real picture sees " + rangeName()), false);
        return 1;
    }

    private static String rangeName() {
        return range == 0 ? "the whole render distance" : range + " blocks";
    }

    /**
     * The real picture's fog at its range ({@code camtest range}), last of every handler: Sodium searches its section graph only as far as
     * an opaque fog's end, so a camera that sees 64 blocks searches 64 blocks, not the whole render distance. Only the second render's
     * terrain fog; the main view's is never touched.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onFog(ViewportEvent.RenderFog event) {
        long started = FrameCost.start();
        if (renderingReal && range > 0 && event.getMode() == FogRenderer.FogMode.FOG_TERRAIN) {
            float[] fog = CameraBenchMath.fog(range, event.getNearPlaneDistance(), event.getFarPlaneDistance());
            event.setNearPlaneDistance(fog[0]);
            event.setFarPlaneDistance(fog[1]);
            event.setCanceled(true);
        }
        FrameCost.end(FrameCost.CAMERA_BENCH_FOG, started);
    }

    /** {@code /vrclient camtest rate N}: updates a second, for measuring how a cost grows with them; kept until the game closes. */
    private static int rate(CommandSourceStack source, int perSecond) {
        GATE.setRate(perSecond);
        GATE.reset();
        for (Stat stat : STATS) {
            stat.clear();
        }
        REAL_GPU.clear();
        source.sendSuccess(() -> Component.literal("Camera test: " + GATE.rate() + " updates a second"), false);
        return 1;
    }

    private static int show(CommandSourceStack source, int which) {
        for (int i = 0; i < SHOWN.length; i++) {
            SHOWN[i] = which < 0 || which == i;
        }
        for (Stat stat : STATS) {
            stat.clear();
        }
        REAL_GPU.clear();
        source.sendSuccess(() -> Component.literal("Camera test pictures: " + (which < 0 ? "all" : NAMES[which])), false);
        return 1;
    }

    private static int stats(CommandSourceStack source) {
        List<String> lines = statLines();
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        VoidReclaimer.LOGGER.info("[camtest] {}", String.join(" | ", lines));
        return 1;
    }

    static List<String> statLines() {
        List<String> lines = new ArrayList<>();
        lines.add("Camera test " + (on ? "on" : "off") + (on && fixed == null ? ", following the eye" : "") + ", " + GATE.rate() + " updates a second, the real picture to " + rangeName() + ", " + points
                + " sensor points last update");
        for (int i = 0; i < NAMES.length; i++) {
            lines.add(NAMES[i] + " (CPU a camera update): " + (SHOWN[i] ? STATS[i].line() : "not shown"));
        }
        lines.add("real (GPU a camera update): " + REAL_GPU.line());
        lines.add(String.format(Locale.ROOT, "GPU memory: real %d bytes (colour and depth), sensor %d, stylized %d",
                realTarget == null ? 0 : CameraBenchMath.bytes(CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, true),
                sensorTexture == null ? 0 : CameraBenchMath.bytes(CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, false),
                stylizedTexture == null ? 0 : CameraBenchMath.bytes(CameraBenchMath.STYLIZED_WIDTH, CameraBenchMath.STYLIZED_HEIGHT, false)));
        return lines;
    }

    /** Turns it off and frees its pictures. */
    static void off() {
        on = false;
        fixed = null;
        Minecraft mc = Minecraft.getInstance();
        RenderSystem.recordRenderCall(() -> {
            if (realTarget != null) {
                mc.getTextureManager().release(REAL_TEXTURE);
                realTarget.destroyBuffers();
                realTarget = null;
            }
            if (sensorTexture != null) {
                mc.getTextureManager().release(SENSOR_TEXTURE);
                sensorTexture = null;
            }
            if (stylizedTexture != null) {
                mc.getTextureManager().release(STYLIZED_TEXTURE);
                stylizedTexture = null;
            }
            if (gpuQuery >= 0) {
                GL15.glDeleteQueries(gpuQuery);
                gpuQuery = -1;
                gpuQueryWaiting = false;
            }
        });
    }

    @SubscribeEvent
    static void onFrameStart(RenderFrameEvent.Pre event) {
        long started = FrameCost.start();
        if (on) {
            update(event.getPartialTick());
        }
        FrameCost.end(FrameCost.CAMERA_BENCH_FRAME_START, started);
    }

    private static void update(DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        readGpuTime();
        if (!GATE.due(System.nanoTime())) {
            return;
        }
        CameraBenchMath.View view = fixed;
        if (view == null) {
            Vec3 eye = mc.player.getEyePosition(delta.getGameTimeDeltaPartialTick(true));
            Vec3 ahead = eye.add(mc.player.getViewVector(1f).scale(0.6));
            view = view(ahead.x, ahead.y, ahead.z, mc.player.getYRot(), mc.player.getXRot());
        }
        if (SHOWN[REAL]) {
            long cost = FrameCost.start();
            long t = System.nanoTime();
            renderReal(mc, level, view, delta);
            STATS[REAL].add(System.nanoTime() - t);
            FrameCost.end(FrameCost.CAMERA_BENCH_REAL, cost);
        }
        if (SHOWN[SENSOR]) {
            long cost = FrameCost.start();
            long t = System.nanoTime();
            List<CameraBenchMath.Point> found = new ArrayList<>(CameraBenchMath.collect(view, SENSOR_NEAR, SENSOR_STRIDE, solid(level), List.of(), List.of()));
            found.addAll(CameraBenchMath.collect(view, SENSOR_NEAR, SENSOR_RANGE, STYLIZED_STRIDE, solid(level), things(mc, view), vessels(level)));
            points = found.size();
            sensorTexture = upload(mc, sensorTexture, SENSOR_TEXTURE, CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT,
                    CameraBenchMath.drawSensor(found, CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, SENSOR_RANGE));
            STATS[SENSOR].add(System.nanoTime() - t);
            FrameCost.end(FrameCost.CAMERA_BENCH_SENSOR, cost);
        }
        if (SHOWN[STYLIZED]) {
            long cost = FrameCost.start();
            long t = System.nanoTime();
            List<CameraBenchMath.Point> found = CameraBenchMath.collect(view, SENSOR_RANGE, STYLIZED_STRIDE, solid(level), things(mc, view), vessels(level));
            double splat = STYLIZED_STRIDE * CameraBenchMath.STYLIZED_HEIGHT / (2.0 * Math.tan(Math.toRadians(FOV) / 2.0));
            stylizedTexture = upload(mc, stylizedTexture, STYLIZED_TEXTURE, CameraBenchMath.STYLIZED_WIDTH, CameraBenchMath.STYLIZED_HEIGHT,
                    CameraBenchMath.drawStylized(found, CameraBenchMath.STYLIZED_WIDTH, CameraBenchMath.STYLIZED_HEIGHT, SENSOR_RANGE,
                            CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, splat));
            STATS[STYLIZED].add(System.nanoTime() - t);
            FrameCost.end(FrameCost.CAMERA_BENCH_STYLIZED, cost);
        }
    }

    private static CameraBenchMath.Blocks solid(ClientLevel level) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return (x, y, z) -> !level.isOutsideBuildHeight(y) && !level.getBlockState(at.set(x, y, z)).isAir();
    }

    private static List<double[]> things(Minecraft mc, CameraBenchMath.View view) {
        List<double[]> things = new ArrayList<>();
        double rangeSq = SENSOR_RANGE * SENSOR_RANGE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            Vec3 centre = entity.getBoundingBox().getCenter();
            if (centre.distanceToSqr(view.x(), view.y(), view.z()) <= rangeSq) {
                things.add(new double[] {centre.x, centre.y, centre.z});
            }
        }
        return things;
    }

    private static List<double[]> vessels(ClientLevel level) {
        List<double[]> boxes = new ArrayList<>();
        SubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships != null) {
            for (var ship : ships.getAllSubLevels()) {
                BoundingBox3dc box = ship.boundingBox();
                boxes.add(new double[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
            }
        }
        return boxes;
    }

    private static DynamicTexture upload(Minecraft mc, DynamicTexture texture, ResourceLocation id, int width, int height, int[] argb) {
        if (texture == null) {
            texture = new DynamicTexture(width, height, false);
            mc.getTextureManager().register(id, texture);
        }
        NativeImage image = texture.getPixels();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int c = argb[y * width + x];
                // NativeImage keeps ABGR.
                image.setPixelRGBA(x, y, (c & 0xFF00FF00) | (c & 0xFF) << 16 | (c >> 16) & 0xFF);
            }
        }
        texture.upload();
        return texture;
    }

    /** The second render: the loaded world from the camera into {@link #realTarget}, then the main framebuffer and projection put back. */
    private static void renderReal(Minecraft mc, ClientLevel level, CameraBenchMath.View view, DeltaTracker delta) {
        if (realTarget == null) {
            realTarget = new TextureTarget(CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, true, Minecraft.ON_OSX);
            realTarget.setClearColor(0f, 0f, 0f, 1f);
            mc.getTextureManager().register(REAL_TEXTURE, new TargetTexture());
        }
        if (camera == null) {
            camera = new BenchCamera();
        }
        boolean timeGpu = !gpuQueryWaiting && !mc.getDebugOverlay().showDebugScreen();
        if (timeGpu) {
            if (gpuQuery < 0) {
                gpuQuery = GL15.glGenQueries();
            }
            GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, gpuQuery);
        }
        RenderTarget main = mc.getMainRenderTarget();
        Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSorting = RenderSystem.getVertexSorting();
        camera.place(level, mc.player, view);
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(FOV), (float) CameraBenchMath.WIDTH / CameraBenchMath.HEIGHT, 0.05f,
                mc.gameRenderer.getDepthFar());
        Matrix4f modelView = new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf()));
        mc.getProfiler().push("void_reclaimer_camtest");
        mc.getProfiler().push("level");
        try {
            realTarget.clear(Minecraft.ON_OSX);
            realTarget.bindWrite(true);
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            mc.levelRenderer.prepareCullFrustum(camera.getPosition(), modelView, projection);
            renderingReal = true;
            mc.levelRenderer.renderLevel(delta, false, camera, mc.gameRenderer, mc.gameRenderer.lightTexture(), modelView, projection);
        } finally {
            renderingReal = false;
            mc.getProfiler().pop();
            mc.getProfiler().pop();
            RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
            main.bindWrite(true);
            if (timeGpu) {
                GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
                gpuQueryWaiting = true;
            }
        }
    }

    /** The real picture's GPU time, once the card has it (a frame or more after it was asked). */
    private static void readGpuTime() {
        if (gpuQueryWaiting && GL15.glGetQueryObjecti(gpuQuery, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            REAL_GPU.add(GL33.glGetQueryObjecti64(gpuQuery, GL15.GL_QUERY_RESULT));
            gpuQueryWaiting = false;
        }
    }

    /** The overlay: the three pictures side by side at the top left, each named with its last mean CPU time. */
    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.player == null) {
            return;
        }
        int gap = 4;
        int width = Math.min(CameraBenchMath.WIDTH, (graphics.guiWidth() - 4 * gap) / 3);
        int height = width * CameraBenchMath.HEIGHT / CameraBenchMath.WIDTH;
        ResourceLocation[] textures = {realTarget == null ? null : REAL_TEXTURE, sensorTexture == null ? null : SENSOR_TEXTURE,
                stylizedTexture == null ? null : STYLIZED_TEXTURE};
        int[] sizes = {CameraBenchMath.WIDTH, CameraBenchMath.WIDTH, CameraBenchMath.STYLIZED_WIDTH};
        int[] heights = {CameraBenchMath.HEIGHT, CameraBenchMath.HEIGHT, CameraBenchMath.STYLIZED_HEIGHT};
        int y = gap;
        for (int i = 0; i < 3; i++) {
            int x = gap + i * (width + gap);
            graphics.fill(x - 1, y - 1, x + width + 1, y + height + 11, 0xC0000000);
            if (SHOWN[i] && textures[i] != null) {
                if (i == REAL) {
                    // A framebuffer's rows run bottom up: read it from its last row back.
                    graphics.blit(textures[i], x, y, width, height, 0f, heights[i], sizes[i], -heights[i], sizes[i], heights[i]);
                } else {
                    graphics.blit(textures[i], x, y, width, height, 0f, 0f, sizes[i], heights[i], sizes[i], heights[i]);
                }
            }
            Stat stat = STATS[i];
            String label = !SHOWN[i] ? NAMES[i] + " (hidden)"
                    : stat.count == 0 ? NAMES[i] : String.format(Locale.ROOT, "%s %.2f ms", NAMES[i], stat.total / 1.0E6 / stat.count);
            graphics.drawString(mc.font, label, x + 1, y + height + 2, 0xFFE0E0E0);
        }
    }

    /** The real picture's colour texture, as a texture the GUI can draw by name; the framebuffer owns it. */
    private static final class TargetTexture extends AbstractTexture {
        @Override
        public int getId() {
            return realTarget == null ? 0 : realTarget.getColorTextureId();
        }

        @Override
        public void load(ResourceManager manager) {}

        @Override
        public void releaseId() {}
    }

    /** The benchmark's camera: placed by hand, never through {@code Camera.setup} (see {@link CameraBenchAccessor}). */
    private static final class BenchCamera extends Camera {
        void place(ClientLevel level, Entity entity, CameraBenchMath.View view) {
            CameraBenchAccessor access = (CameraBenchAccessor) (Object) this;
            access.void_reclaimer$setInitialized(true);
            access.void_reclaimer$setLevel(level);
            access.void_reclaimer$setEntity(entity);
            // Not detached: the local player is left out of the picture, as the main view leaves it out in first person, so a camera
            // at the eye does not see the inside of its own head.
            access.void_reclaimer$setDetached(false);
            setRotation(view.yaw(), view.pitch(), 0f);
            setPosition(new Vec3(view.x(), view.y(), view.z()));
        }
    }
}
