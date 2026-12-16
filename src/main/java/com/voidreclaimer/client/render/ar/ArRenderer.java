package com.voidreclaimer.client.render.ar;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws what this client's player's computers put on the {@code world} display (docs/design/ui.md, "Display scene API" and "HUD Link Mk II
 * and AR"; the {@code ar-render} PR): {@link ArClientScenes#mirror()}'s shown layers, each in its frame ({@link ArSpace}), at
 * {@code AFTER_TRANSLUCENT_BLOCKS} through NeoForge's render event (no Sodium mixins). Boxes, spheres, cylinders, lines and arrows as their
 * unit meshes ({@link ArMeshes}), each in its colour and alpha, a {@code through} one over blocks; text by the font, facing the viewer. A
 * mesh, ghost block or ghost item draws nothing yet ({@code ar-mesh}, {@code ar-ghosts}). A shape whose place lies farther than
 * {@code cc.arDistance} from the player is not drawn. Hidden with the HUD (F1). Nothing is done while the mirror is empty, and a frame
 * makes nothing new a shape: the buffers and matrices are kept.
 *
 * <p>Each shown layer's shapes stay on the graphics card in the layer's own space ({@link ArLayerCache}; the {@code ar-render-cache} PR),
 * built again only when its shapes change, and are drawn each frame with the layer's matrix of that frame, so a layer on the head or a
 * vessel moves with it. A shape's shade comes from its unit mesh alone, so it keeps. The render types sort nothing, so a kept mesh draws
 * its see-through shapes in the order the buffer source did. A layer the distance cuts through is drawn shape by shape, each checked, as
 * before; text is drawn by the font each frame. Render thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ArRenderer {
    /** The text's line height in the font's own units: a text {@code size} blocks tall is scaled by {@code size / LINE}. */
    private static final float LINE = 9f;

    private static MultiBufferSource.BufferSource buffers;
    private static final Matrix4d LAYER = new Matrix4d();
    private static final Matrix4d SHAPE = new Matrix4d();
    private static final Matrix4f DRAW = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f SHAPE_F = new Matrix4f();
    private static final Vector3d PLACE = new Vector3d();
    private static final Vector3d PLAYER = new Vector3d();
    private static final Vector3d EYE = new Vector3d();
    private static final Vector3f CORNER = new Vector3f();
    private static final Map<String, UUID> VESSEL_IDS = new HashMap<>();
    /** Each shown layer's shapes on the graphics card, built again only when they change. */
    private static final ArLayerCache<LayerMesh> CACHE = new ArLayerCache<>(ArRenderer::build, LayerMesh::free);
    /** The kept meshes this frame draws whole, and the pose each is drawn with: kept from frame to frame. */
    private static final List<LayerMesh> QUEUED = new ArrayList<>();
    private static final List<Matrix4f> POSES = new ArrayList<>();
    private static final ByteBufferBuilder[] BYTES = new ByteBufferBuilder[2];

    static {
        ClientResets.register("ar meshes on the graphics card", CACHE::size, ArRenderer::freeAll);
    }

    private ArRenderer() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (ArClientScenes.mirror().computers().isEmpty()) {
            if (CACHE.size() > 0) {
                CACHE.clear();
            }
            return;
        }
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.AR_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 body = player.getPosition(partial);
        Vec3 eye = player.getEyePosition(partial);
        ArSpace.View view = new ArSpace.View(PLAYER.set(body.x, body.y, body.z), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot),
                EYE.set(eye.x, eye.y, eye.z), player.getViewYRot(partial), player.getViewXRot(partial));
        ArSpace.Vessels vessels = (id, origin, turn) -> vessel(mc, id, partial, origin, turn);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        VIEW.set(event.getPoseStack().last().pose());
        double distance = Config.CC_AR_DISTANCE.get();
        MultiBufferSource.BufferSource out = buffers();
        boolean drew = false;
        int queued = 0;
        for (Map.Entry<Integer, Map<String, ArGroup>> computer : ArClientScenes.mirror().computers().entrySet()) {
            for (Map.Entry<String, ArGroup> named : computer.getValue().entrySet()) {
                ArGroup layer = named.getValue();
                if (!layer.shown() || layer.shapes().isEmpty() || !ArSpace.toWorld(layer, view, vessels, LAYER)) {
                    continue;
                }
                LayerMesh mesh = CACHE.get(computer.getKey(), named.getKey(), layer.shapes());
                int reach = mesh.reach(LAYER, layer.scale(), distance);
                if (reach == ArLayerCache.ALL && mesh.drawn()) {
                    if (queued == POSES.size()) {
                        POSES.add(new Matrix4f());
                        QUEUED.add(null);
                    }
                    // In doubles until the camera is taken off, so a layer far out in the world keeps its place.
                    Matrix4d toCamera = SHAPE.set(LAYER).translateLocal(-cam.x, -cam.y, -cam.z);
                    POSES.get(queued).set(RenderSystem.getModelViewMatrix()).mul(VIEW).mul(SHAPE_F.set(toCamera));
                    QUEUED.set(queued++, mesh);
                }
                if (reach != ArLayerCache.SOME && !mesh.text()) {
                    continue;
                }
                for (ArShape shape : layer.shapes().values()) {
                    boolean text = shape.form() instanceof ArShape.Text;
                    if (shape.alpha() <= 0f || !text && reach != ArLayerCache.SOME
                            || !ArSpace.within(LAYER.transformPosition(ArSpace.place(shape.form(), PLACE)), PLAYER, distance)) {
                        continue;
                    }
                    if (text) {
                        drew |= text(mc.font, camera, cam, (ArShape.Text) shape.form(), shape, layer.scale(), out);
                    } else {
                        drew |= shape(shape, cam, out);
                    }
                }
            }
        }
        CACHE.sweep();
        // The order the buffer source drew in before the cache: every shape behind blocks, then every one over them, then the text.
        drawQueued(queued, false);
        if (drew) {
            out.endBatch(ArRenderTypes.SHAPES);
        }
        drawQueued(queued, true);
        if (drew) {
            out.endBatch(ArRenderTypes.THROUGH);
            out.endBatch();
        }
        for (int i = 0; i < queued; i++) {
            QUEUED.set(i, null);
        }
    }

    /** The kept meshes this frame queued, of shapes over blocks ({@code through}) or behind them, each through its layer's pose. */
    private static void drawQueued(int queued, boolean through) {
        RenderType type = through ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES;
        boolean set = false;
        for (int i = 0; i < queued; i++) {
            VertexBuffer buffer = QUEUED.get(i).buffer(through);
            if (buffer == null) {
                continue;
            }
            if (!set) {
                type.setupRenderState();
                set = true;
            }
            ShaderInstance shader = RenderSystem.getShader();
            if (shader == null) {
                break;
            }
            buffer.bind();
            buffer.drawWithShader(POSES.get(i), RenderSystem.getProjectionMatrix(), shader);
        }
        if (set) {
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    /**
     * A layer's shapes on the graphics card, in the layer's own space: those behind blocks and those over them ({@code through}) apart, each
     * null when the layer has none; the sphere round their places, for the distance cut; and whether the layer has text, drawn by the font
     * each frame; and whether its buffers are {@code DYNAMIC} ones, a changed layer's, filled again on its next change. Freed on the render
     * thread.
     */
    private record LayerMesh(@Nullable VertexBuffer shapes, @Nullable VertexBuffer through, @Nullable double[] bound, boolean text,
            boolean dynamic) {
        private boolean drawn() {
            return shapes != null || through != null;
        }

        @Nullable
        private VertexBuffer buffer(boolean over) {
            return over ? through : shapes;
        }

        /** {@link ArLayerCache#reach} of this layer's shapes, its own space taken to the world's by {@code toWorld}. */
        private int reach(Matrix4d toWorld, double scale, double distance) {
            if (bound == null) {
                return ArLayerCache.NONE;
            }
            double centre = toWorld.transformPosition(PLACE.set(bound[0], bound[1], bound[2])).distance(PLAYER);
            return ArLayerCache.reach(centre, bound[3] * scale, distance);
        }

        private void free() {
            if (shapes != null) {
                shapes.close();
            }
            if (through != null) {
                through.close();
            }
        }
    }

    /**
     * {@code shapes}' meshes, each in its colour and shade, in the layer's own space; text is left to the font. A changed layer's old mesh
     * ({@code previous}) gives its buffers to fill again: the first change makes them {@code DYNAMIC} ones, kept from then on, so a layer
     * changed every tick makes and frees no buffer on the graphics card.
     */
    private static LayerMesh build(Map<String, ArShape> shapes, @Nullable LayerMesh previous) {
        long started = FrameCost.start();
        LayerMesh mesh = fill(shapes, previous);
        FrameCost.end(FrameCost.AR_BUILD, started);
        return mesh;
    }

    private static LayerMesh fill(Map<String, ArShape> shapes, @Nullable LayerMesh previous) {
        RenderSystem.assertOnRenderThread();
        int[] counts = new int[2];
        boolean text = false;
        for (ArShape shape : shapes.values()) {
            if (shape.form() instanceof ArShape.Text) {
                text = true;
                continue;
            }
            float[] mesh = ArMeshes.mesh(shape.kind());
            if (shape.alpha() <= 0f || mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
                continue;
            }
            int over = shape.through() ? 1 : 0;
            DRAW.set(SHAPE);
            counts[over] += write(bytes(over == 1), mesh, shape);
            if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
                DRAW.set(SHAPE);
                counts[over] += write(bytes(over == 1), ArMeshes.CONE, shape);
            }
        }
        MeshData behind = mesh(false, counts[0]);
        MeshData over = mesh(true, counts[1]);
        if (previous == null) {
            return new LayerMesh(upload(behind, null, null), upload(over, null, null), ArLayerCache.bound(shapes), text, false);
        }
        return new LayerMesh(upload(behind, previous, previous.shapes), upload(over, previous, previous.through), ArLayerCache.bound(shapes), text,
                true);
    }

    /** {@code mesh} through {@link #DRAW} into {@code bytes}, straight into memory ({@link ArMeshes#write}): how many vertices it wrote. */
    private static int write(ByteBufferBuilder bytes, float[] mesh, ArShape shape) {
        int vertices = ArMeshes.triangles(mesh) * 3;
        long at = bytes.reserve(vertices * ArMeshes.STRIDE);
        return ArMeshes.write(MemoryUtil.memByteBuffer(at, vertices * ArMeshes.STRIDE), 0, mesh, DRAW, shape.colour(), shape.alpha(), CORNER);
    }

    /** The {@code vertices} written into the bytes of shapes over blocks ({@code over}) or behind them, as one mesh; null for none. */
    @Nullable
    private static MeshData mesh(boolean over, int vertices) {
        if (vertices == 0) {
            return null;
        }
        ByteBufferBuilder.Result written = bytes(over).build();
        return written == null ? null : new MeshData(written, new MeshData.DrawState(DefaultVertexFormat.POSITION_COLOR, vertices,
                VertexFormat.Mode.TRIANGLES.indexCount(vertices), VertexFormat.Mode.TRIANGLES, VertexFormat.IndexType.least(vertices)));
    }

    /** The bytes a layer's mesh is written into before it goes up: kept, one for each render type. */
    private static ByteBufferBuilder bytes(boolean over) {
        if (BYTES[over ? 1 : 0] == null) {
            BYTES[over ? 1 : 0] = new ByteBufferBuilder(ArRenderTypes.SHAPES.bufferSize());
        }
        return BYTES[over ? 1 : 0];
    }

    /**
     * {@code data}'s vertices on the graphics card, or null for none. {@code previous} is the changed layer's old mesh (null for a first
     * build, which makes a {@code STATIC} buffer) and {@code old} its buffer of the same type (null for none), which this takes over: filled
     * again if it is a {@code DYNAMIC} one, else freed for a new {@code DYNAMIC} one.
     */
    @Nullable
    private static VertexBuffer upload(@Nullable MeshData data, @Nullable LayerMesh previous, @Nullable VertexBuffer old) {
        if (data == null) {
            if (old != null) {
                old.close();
            }
            return null;
        }
        VertexBuffer buffer;
        if (old != null && previous.dynamic) {
            buffer = old;
        } else {
            if (old != null) {
                old.close();
            }
            buffer = new VertexBuffer(previous != null ? VertexBuffer.Usage.DYNAMIC : VertexBuffer.Usage.STATIC);
        }
        long started = FrameCost.start();
        buffer.bind();
        buffer.upload(data);
        VertexBuffer.unbind();
        FrameCost.end(FrameCost.AR_UPLOAD, started);
        return buffer;
    }

    /** Frees every kept mesh, on the render thread: as the player leaves the world, or once nothing is drawn. */
    private static void freeAll() {
        if (RenderSystem.isOnRenderThread()) {
            CACHE.clear();
        } else {
            RenderSystem.recordRenderCall(CACHE::clear);
        }
    }

    /** The buffers, made on the first frame that draws: one for each shape type, and one shared for the font's. */
    private static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) {
            LinkedHashMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
            fixed.put(ArRenderTypes.SHAPES, new ByteBufferBuilder(ArRenderTypes.SHAPES.bufferSize()));
            fixed.put(ArRenderTypes.THROUGH, new ByteBufferBuilder(ArRenderTypes.THROUGH.bufferSize()));
            buffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(16_384));
        }
        return buffers;
    }

    /** Draws a shape from its unit mesh (an arrow's shaft and head); false for one drawn as nothing. */
    private static boolean shape(ArShape shape, Vec3 cam, MultiBufferSource out) {
        float[] mesh = ArMeshes.mesh(shape.kind());
        if (mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
            return false;
        }
        VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES);
        emit(consumer, mesh, cam, shape);
        if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
            emit(consumer, ArMeshes.CONE, cam, shape);
        }
        return true;
    }

    /** {@code mesh} through {@link #LAYER} and {@link #SHAPE}, seen from {@code cam}. */
    private static void emit(VertexConsumer consumer, float[] mesh, Vec3 cam, ArShape shape) {
        // In doubles until the camera is taken off, so a shape far out in the world keeps its place.
        Matrix4d toCamera = SHAPE.mulLocal(LAYER).translateLocal(-cam.x, -cam.y, -cam.z);
        DRAW.set(VIEW).mul(SHAPE_F.set(toCamera));
        vertices(consumer, mesh, shape);
    }

    /** {@code mesh} through {@link #DRAW}, each triangle in the shape's colour, shaded. */
    private static void vertices(VertexConsumer consumer, float[] mesh, ArShape shape) {
        float[] shade = ArMeshes.shade(mesh);
        int colour = shape.colour();
        float red = (colour >> 16 & 0xFF) / 255f;
        float green = (colour >> 8 & 0xFF) / 255f;
        float blue = (colour & 0xFF) / 255f;
        for (int t = 0, i = 0; t < shade.length; t++) {
            float light = shade[t];
            for (int corner = 0; corner < 3; corner++, i += 3) {
                DRAW.transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], CORNER);
                consumer.addVertex(CORNER.x, CORNER.y, CORNER.z).setColor(red * light, green * light, blue * light, shape.alpha());
            }
        }
    }

    /** Text facing the viewer, centred on its place; false for text with nothing left to draw. */
    private static boolean text(Font font, Camera camera, Vec3 cam, ArShape.Text text, ArShape shape, double layerScale, MultiBufferSource out) {
        String plain = text.plain();
        if (plain.isEmpty()) {
            return false;
        }
        float scale = (float) (text.size() * layerScale / LINE);
        DRAW.set(VIEW).translate((float) (PLACE.x - cam.x), (float) (PLACE.y - cam.y), (float) (PLACE.z - cam.z)).rotate(camera.rotation())
                .scale(scale, -scale, scale);
        int alpha = Math.max(4, Math.round(shape.alpha() * 255));
        int argb = alpha << 24 | shape.colour();
        font.drawInBatch(plain, -font.width(plain) / 2f, -LINE / 2f, argb, false, DRAW, out,
                shape.through() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        return true;
    }

    /**
     * Draws {@code layer}'s shapes where {@code pose} puts the layer's own space, into a block entity renderer's {@code out}: a Holo
     * Projector's scene ({@code display-holo}), with the same meshes, shades and text as the world's. {@code textScale} is how many blocks one
     * block of the layer is drawn, for text, which turns to face the viewer ({@code camera}) wherever it stands.
     */
    public static void drawLayer(ArGroup layer, Matrix4f pose, double textScale, Quaternionfc camera, Font font, MultiBufferSource out) {
        for (ArShape shape : layer.shapes().values()) {
            if (shape.alpha() <= 0f) {
                continue;
            }
            if (shape.form() instanceof ArShape.Text text) {
                String plain = text.plain();
                if (plain.isEmpty()) {
                    continue;
                }
                pose.transformPosition((float) text.x(), (float) text.y(), (float) text.z(), CORNER);
                float scale = (float) (text.size() * textScale / LINE);
                DRAW.translation(CORNER).rotate(camera).scale(scale, -scale, scale);
                int argb = Math.max(4, Math.round(shape.alpha() * 255)) << 24 | shape.colour();
                font.drawInBatch(plain, -font.width(plain) / 2f, -LINE / 2f, argb, false, DRAW, out,
                        shape.through() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                continue;
            }
            float[] mesh = ArMeshes.mesh(shape.kind());
            if (mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
                continue;
            }
            VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES);
            DRAW.set(pose).mul(SHAPE_F.set(SHAPE));
            vertices(consumer, mesh, shape);
            if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
                DRAW.set(pose).mul(SHAPE_F.set(SHAPE));
                vertices(consumer, ArMeshes.CONE, shape);
            }
        }
    }

    /** A vessel's pose this frame, by its id as the Vessel Sensor gives it; false for one this client does not have. */
    private static boolean vessel(Minecraft mc, String id, float partial, Vector3d origin, Quaterniond turn) {
        if (VESSEL_IDS.size() > 256) {
            VESSEL_IDS.clear();
        }
        UUID uuid = VESSEL_IDS.computeIfAbsent(id, ArRenderer::uuid);
        SubLevelContainer container = uuid == null ? null : SubLevelContainer.getContainer(mc.level);
        if (container == null || !(container.getSubLevel(uuid) instanceof ClientSubLevel ship) || ship.isRemoved()) {
            return false;
        }
        var pose = ship.renderPose(partial);
        pose.transformPosition(origin.set(0, 0, 0));
        turn.set(pose.orientation());
        return true;
    }

    private static UUID uuid(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException notOne) {
            return null;
        }
    }
}
