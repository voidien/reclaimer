package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.mixin.CameraBenchAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * One real camera picture (the benchmark's, {@code camera-bench}, and the ship cameras' feeds, {@code cam-feeds}): a second
 * {@code LevelRenderer.renderLevel} from a camera into its own 160 by 90 framebuffer, which the game can draw by {@link #id()}. Drawn at
 * the start of a frame ({@code RenderFrameEvent.Pre}), before the main view, which then sets every piece of shared state again (the
 * frustum, the dispatchers' camera, fog, Sodium's visible sections). The camera is placed by an accessor mixin
 * ({@link CameraBenchAccessor}), not {@code Camera.setup}, so our {@code ComputeCameraAngles} handlers and their smoothing do not run twice.
 * Past its range the picture fades into the fog's colour, and Sodium skips the terrain beyond ({@code camera-moving-cost}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RealPicture {
    /** The picture being drawn now, or null: the fog handler touches only its render, and a screen never shows it inside itself. */
    private static RealPicture drawing;

    private final ResourceLocation id;
    private double fov;
    private TextureTarget target;
    private PictureCamera camera;
    /** How far it sees, blocks, through its fog; 0: the whole render distance. */
    private int range;
    private boolean drawn;

    public RealPicture(ResourceLocation id, double fov) {
        this.id = id;
        this.fov = fov;
    }

    /** Sets the view's height in degrees for the next {@link #render} (a camera's zoom narrows it). */
    public void fov(double degrees) {
        this.fov = degrees;
    }

    /** The texture's name, for drawing it; its rows run bottom up, as a framebuffer's do. */
    public ResourceLocation id() {
        return id;
    }

    /** Whether it holds a picture since it was made or last {@link #forget forgotten}. */
    public boolean drawn() {
        return drawn && target != null;
    }

    /** Its picture no longer counts (given to another camera): {@link #drawn} is false until it is drawn again. */
    public void forget() {
        drawn = false;
    }

    /** Whether {@code picture} is the one being drawn now. */
    public static boolean isDrawing(RealPicture picture) {
        return drawing != null && drawing == picture;
    }

    /** Whether any real picture is being drawn now (a second render, not the main view). */
    public static boolean drawingAny() {
        return drawing != null;
    }

    /**
     * Draws the loaded world from {@code x y z}, turned by {@code turn} (a camera's turn, as {@code Camera.rotation} holds it), seeing {@code range} blocks (0: the whole render distance); then puts the main framebuffer and projection back.
     * {@code showViewer}: the local player is drawn too, as a camera elsewhere sees them; off, a camera at the eye does not see the inside
     * of its own head. Render thread only.
     */
    public void render(Minecraft mc, ClientLevel level, Entity viewer, double x, double y, double z, Quaternionf turn,
            int range, boolean showViewer, DeltaTracker delta) {
        if (target == null) {
            target = new TextureTarget(CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, true, Minecraft.ON_OSX);
            target.setClearColor(0f, 0f, 0f, 1f);
            mc.getTextureManager().register(id, new TargetTexture(this));
        }
        if (camera == null) {
            camera = new PictureCamera();
        }
        this.range = range;
        RenderTarget main = mc.getMainRenderTarget();
        Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSorting = RenderSystem.getVertexSorting();
        camera.place(level, viewer, x, y, z, turn, showViewer);
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(fov), (float) CameraBenchMath.WIDTH / CameraBenchMath.HEIGHT, 0.05f,
                mc.gameRenderer.getDepthFar());
        Matrix4f modelView = new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf()));
        try {
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            mc.levelRenderer.prepareCullFrustum(camera.getPosition(), modelView, projection);
            drawing = this;
            mc.levelRenderer.renderLevel(delta, false, camera, mc.gameRenderer, mc.gameRenderer.lightTexture(), modelView, projection);
            // Every pixel opaque, whatever the world's passes left in alpha, so the picture can be drawn as a plain lit-up quad.
            GlStateManager._colorMask(false, false, false, true);
            GlStateManager._clearColor(0f, 0f, 0f, 1f);
            GlStateManager._clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            GlStateManager._colorMask(true, true, true, true);
            drawn = true;
        } finally {
            drawing = null;
            RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
            main.bindWrite(true);
        }
    }

    /** Frees its framebuffer and texture name. Render thread only. */
    public void free() {
        if (target != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            target.destroyBuffers();
            target = null;
        }
        drawn = false;
    }

    /** Bytes on the card while held (colour and depth). */
    public long bytes() {
        return target == null ? 0 : CameraBenchMath.bytes(CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, true);
    }

    /**
     * The picture's fog at its range, last of every handler: Sodium searches its section graph only as far as an opaque fog's end, so a
     * camera that sees 64 blocks searches 64 blocks, not the whole render distance. Only a second render's terrain fog; the main view's is
     * never touched.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onFog(ViewportEvent.RenderFog event) {
        long started = FrameCost.start();
        if (drawing != null && drawing.range > 0 && event.getMode() == FogRenderer.FogMode.FOG_TERRAIN) {
            float[] fog = CameraBenchMath.fog(drawing.range, event.getNearPlaneDistance(), event.getFarPlaneDistance());
            event.setNearPlaneDistance(fog[0]);
            event.setFarPlaneDistance(fog[1]);
            event.setCanceled(true);
        }
        FrameCost.end(FrameCost.CAMERA_FOG, started);
    }

    /** The picture's colour texture, as a texture the game can draw by name; the framebuffer owns it. */
    private static final class TargetTexture extends AbstractTexture {
        private final RealPicture picture;

        TargetTexture(RealPicture picture) {
            this.picture = picture;
        }

        @Override
        public int getId() {
            return picture.target == null ? 0 : picture.target.getColorTextureId();
        }

        @Override
        public void load(ResourceManager manager) {}

        @Override
        public void releaseId() {}
    }

    /** A picture's camera: placed by hand, never through {@code Camera.setup} (see {@link CameraBenchAccessor}). */
    private static final class PictureCamera extends Camera {
        void place(ClientLevel level, Entity entity, double x, double y, double z, Quaternionf turn, boolean showViewer) {
            CameraBenchAccessor access = (CameraBenchAccessor) (Object) this;
            access.void_reclaimer$setInitialized(true);
            access.void_reclaimer$setLevel(level);
            access.void_reclaimer$setEntity(entity);
            // Detached draws the camera's entity (the local player) as any other thing in sight.
            access.void_reclaimer$setDetached(showViewer);
            // The angles for what reads them (the sky, particles), then the whole turn and its axes, which yaw, pitch and roll cannot
            // give a camera looking straight up or down on a rolled ship.
            Vector3f look = turn.transform(new Vector3f(0f, 0f, -1f));
            float[] angles = CameraFeedRules.anglesOf(look.x, look.y, look.z);
            setRotation(angles[0], angles[1], 0f);
            rotation().set(turn);
            getLookVector().set(0f, 0f, -1f).rotate(turn);
            getUpVector().set(0f, 1f, 0f).rotate(turn);
            getLeftVector().set(-1f, 0f, 0f).rotate(turn);
            setPosition(new Vec3(x, y, z));
        }
    }
}
