package com.voidreclaimer.client.render.ar;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.client.render.camera.FeedPanel;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.hud.HudGate;
import com.voidreclaimer.client.render.holo.HoloTransform;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.shipcam.WallPins;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.nio.ByteBuffer;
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
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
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
 * mesh as its own triangles from both sides, each shaded by its normal ({@link ArMeshes#program}; the {@code ar-mesh} PR). A ghost block draws as its block state's model and a ghost item as its item's model as in an
 * inventory, facing the viewer, both on the block atlas in their colour and alpha ({@link ArGhosts}, {@link ArRenderTypes#GHOSTS}; the
 * {@code ar-ghosts} PR); an id this game does not know draws nothing. A shape whose place lies farther than
 * {@code cc.arDistance} from the player is not drawn. Hidden with the HUD (F1). Nothing is done while the mirror is empty, and a frame
 * makes nothing new a shape: the buffers and matrices are kept.
 *
 * <p>Each shown layer's shapes stay on the graphics card in the layer's own space ({@link ArLayerCache}; the {@code ar-render-cache} PR),
 * built again only when its shapes change, and are drawn each frame with the layer's matrix of that frame, so a layer on the head or a
 * vessel moves with it. A kept layer is a list of instances of the unit meshes, a matrix, colour and kind a shape, drawn with one instanced
 * draw a render type ({@link ArInstances}, {@link ArInstanced}; the {@code ar-instancing} PR), so a changed layer sends a few bytes a shape
 * and no vertices. A shape's shade comes from its unit mesh alone, so it keeps. The render types sort nothing, and instances are drawn in
 * the layer's order, so a kept layer draws its see-through shapes in the order the buffer source did. A layer the distance cuts through is drawn shape by shape, each checked, as
 * before; text is drawn by the font each frame, ghost blocks and items by their models each frame, and a mesh, not a unit mesh, from its
 * kept triangles each frame. Render thread only.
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
    private static final Matrix4f NORMAL_F = new Matrix4f();
    private static final Vector3d PLACE = new Vector3d();
    private static final Vector3d PLAYER = new Vector3d();
    private static final Vector3d EYE = new Vector3d();
    private static final Vector3f CORNER = new Vector3f();
    /** A ghost's pose, kept from frame to frame. */
    private static final PoseStack GHOST = new PoseStack();
    private static final RandomSource RANDOM = RandomSource.create();
    /** A model's quads by the side they face, and those facing none. */
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
    private static final Map<String, UUID> VESSEL_IDS = new HashMap<>();
    /** Each shown layer's shapes on the graphics card, built again only when they change. */
    private static final ArLayerCache<LayerMesh> CACHE = new ArLayerCache<>(ArRenderer::build, LayerMesh::free);
    /** The kept meshes this frame draws whole, and the pose each is drawn with: kept from frame to frame. */
    private static final List<LayerMesh> QUEUED = new ArrayList<>();
    private static final List<Matrix4f> POSES = new ArrayList<>();
    /** The instance bytes a rebuild writes before they go up, and its counts: kept, so a rebuild makes nothing new. */
    private static final ByteBuffer[] STAGING = new ByteBuffer[2];
    private static final int[] COUNTS = new int[2];
    private static final int[] VERTICES = new int[2];
    /**
     * The balance view's layer ({@link BalanceView}) is kept as a layer of no computer: a computer's id is never below 0.
     */
    private static final int BALANCE_COMPUTER = -1;
    private static final String BALANCE_LAYER = "balance";
    /** The wall pins' feeds are kept as a layer of no computer, as the balance view's, each by its place in the player's list. */
    private static final int PIN_COMPUTER = -2;
    private static final String PIN_LAYER = "wall_pins";
    private static final Vector3d PIN_ORIGIN = new Vector3d();
    private static final Quaterniond PIN_TURN = new Quaterniond();
    private static final Matrix4d PIN_FRAME = new Matrix4d();
    /** This frame's running state while its layers are walked: whether a shape went to the buffer source, kept meshes queued, instancing. */
    private static boolean drew;
    private static int queued;
    private static boolean instanced;

    static {
        ClientResets.register("ar meshes on the graphics card", CACHE::size, ArRenderer::freeAll);
    }

    private ArRenderer() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (ArClientScenes.mirror().computers().isEmpty() && BalanceView.shown() == null && !pinsShown()) {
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
        drew = false;
        instanced = ArInstanced.ready();
        queued = 0;
        for (Map.Entry<Integer, Map<String, ArGroup>> computer : ArClientScenes.mirror().computers().entrySet()) {
            for (Map.Entry<String, ArGroup> named : computer.getValue().entrySet()) {
                layer(mc, camera, cam, view, vessels, distance, out, computer.getKey(), named.getKey(), named.getValue());
            }
        }
        ArGroup balance = BalanceView.shown();
        if (balance != null) {
            layer(mc, camera, cam, view, vessels, distance, out, BALANCE_COMPUTER, BALANCE_LAYER, balance);
        }
        if (pinsShown()) {
            pins(mc, partial, cam, distance, out);
        }
        CACHE.sweep();
        // The order the buffer source drew in before the cache: every shape behind blocks, then every one over them, then the text.
        drawQueued(queued, false);
        if (drew) {
            out.endBatch(ArRenderTypes.SHAPES);
            out.endBatch(ArRenderTypes.GHOSTS);
        }
        drawQueued(queued, true);
        if (drew) {
            out.endBatch(ArRenderTypes.THROUGH);
            out.endBatch(ArRenderTypes.GHOSTS_THROUGH);
            out.endBatch();
        }
        for (int i = 0; i < queued; i++) {
            QUEUED.set(i, null);
        }
    }

    /** One shown layer this frame: queued whole when it is kept and all within reach, else drawn shape by shape; its text by the font. */
    private static void layer(Minecraft mc, Camera camera, Vec3 cam, ArSpace.View view, ArSpace.Vessels vessels, double distance,
            MultiBufferSource.BufferSource out, int computer, String name, ArGroup layer) {
        if (!layer.shown() || layer.shapes().isEmpty() || !ArSpace.toWorld(layer, view, vessels, LAYER)) {
            return;
        }
        LayerMesh mesh = CACHE.get(computer, name, layer.shapes());
        int reach = mesh.reach(LAYER, layer.scale(), distance);
        if (reach == ArLayerCache.ALL && !instanced) {
            // No instancing here: drawn shape by shape, each checked, as before the cache.
            reach = ArLayerCache.SOME;
        }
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
        if (reach != ArLayerCache.SOME && !mesh.perFrame()) {
            return;
        }
        for (Map.Entry<String, ArShape> object : layer.shapes().entrySet()) {
            ArShape shape = object.getValue();
            boolean perFrame = ArGhosts.perFrame(shape.form());
            if (shape.alpha() <= 0f || !perFrame && reach != ArLayerCache.SOME
                    || !ArSpace.within(LAYER.transformPosition(ArSpace.place(shape.form(), PLACE)), PLAYER, distance)) {
                continue;
            }
            drew |= switch (shape.form()) {
                case ArShape.Text text -> text(mc.font, camera, cam, text, shape, layer.scale(), out);
                case ArShape.Block block -> block(mc, block, shape, cam, out);
                case ArShape.Item item -> item(mc, camera, item, shape, layer.scale(), cam, out);
                case ArShape.Feed feed -> feed(new FeedOwner(computer, name, object.getKey()), feed, shape, cam, out);
                default -> shape(shape, cam, out);
            };
        }
    }

    /** The kept meshes this frame queued, of shapes over blocks ({@code through}) or behind them, each through its layer's pose. */
    private static void drawQueued(int queued, boolean through) {
        RenderType type = through ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES;
        boolean set = false;
        for (int i = 0; i < queued; i++) {
            LayerMesh mesh = QUEUED.get(i);
            int count = through ? mesh.over : mesh.behind;
            if (count == 0) {
                continue;
            }
            if (!set) {
                type.setupRenderState();
                ArInstanced.begin();
                set = true;
            }
            ArInstanced.draw(mesh.buffer, through ? mesh.behind : 0, count, through ? mesh.overVertices : mesh.behindVertices, POSES.get(i));
        }
        if (set) {
            ArInstanced.end();
            type.clearRenderState();
        }
    }

    /**
     * A layer's shapes on the graphics card, in the layer's own space, as instances of the unit meshes ({@link ArInstances}): one buffer
     * (-1 for none) with the instances behind blocks first and those over them ({@code through}) after, how many of each and the vertices
     * each one's draw needs; the sphere round their places, for the distance cut; whether the layer has shapes drawn each frame and never
     * kept: text, by the font, ghost blocks and items, by their models, and meshes, by their own triangles. Freed on the render thread.
     */
    private record LayerMesh(int buffer, int behind, int over, int behindVertices, int overVertices, @Nullable double[] bound,
            boolean perFrame) {
        private boolean drawn() {
            return behind + over > 0;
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
            ArInstanced.free(buffer);
        }
    }

    /**
     * {@code shapes}' instances, each its unit mesh's matrix to the layer's space, colour and kind; text is left to the font. A changed
     * layer's old mesh ({@code previous}) gives its buffer to fill again ({@code DYNAMIC} from then on), so a layer changed every tick makes
     * and frees no buffer on the graphics card and sends it {@link ArInstances#STRIDE} bytes a shape.
     */
    private static LayerMesh build(Map<String, ArShape> shapes, @Nullable LayerMesh previous) {
        long started = FrameCost.start();
        LayerMesh mesh = fill(shapes, previous);
        FrameCost.end(FrameCost.AR_BUILD, started);
        return mesh;
    }

    private static LayerMesh fill(Map<String, ArShape> shapes, @Nullable LayerMesh previous) {
        RenderSystem.assertOnRenderThread();
        boolean perFrame = false;
        for (ArShape shape : shapes.values()) {
            if (ArGhosts.perFrame(shape.form())) {
                perFrame = true;
                break;
            }
        }
        int room = ArInstances.most(shapes) * ArInstances.STRIDE;
        ByteBuffer behind = staging(0, room);
        ByteBuffer over = staging(1, room);
        ArInstances.fill(shapes, behind, over, COUNTS, VERTICES);
        int old = previous == null ? -1 : previous.buffer;
        int buffer = -1;
        if (COUNTS[0] + COUNTS[1] == 0) {
            ArInstanced.free(old);
        } else {
            MemoryUtil.memCopy(MemoryUtil.memAddress(over), MemoryUtil.memAddress(behind) + (long) COUNTS[0] * ArInstances.STRIDE,
                    (long) COUNTS[1] * ArInstances.STRIDE);
            long started = FrameCost.start();
            buffer = ArInstanced.upload(old, behind.limit((COUNTS[0] + COUNTS[1]) * ArInstances.STRIDE).position(0), previous != null);
            FrameCost.end(FrameCost.AR_UPLOAD, started);
        }
        return new LayerMesh(buffer, COUNTS[0], COUNTS[1], VERTICES[0], VERTICES[1], ArLayerCache.bound(shapes), perFrame);
    }

    /**
     * The bytes a layer's instances behind blocks ({@code over} 0) or over them (1) are written into before they go up, with at least
     * {@code room} bytes: kept, grown as a bigger layer needs; {@code behind}'s has room for both.
     */
    private static ByteBuffer staging(int over, int room) {
        int need = over == 0 ? room * 2 : room;
        if (STAGING[over] == null || STAGING[over].capacity() < need) {
            if (STAGING[over] != null) {
                MemoryUtil.memFree(STAGING[over]);
            }
            STAGING[over] = MemoryUtil.memAlloc(Math.max(need, 4096));
        }
        return STAGING[over].clear();
    }

    /** Frees every kept mesh, on the render thread: as the player leaves the world, or once nothing is drawn. */
    private static void freeAll() {
        if (RenderSystem.isOnRenderThread()) {
            CACHE.clear();
            ArGhosts.clear();
            ArMeshes.forget();
        } else {
            RenderSystem.recordRenderCall(() -> {
                CACHE.clear();
                ArGhosts.clear();
                ArMeshes.forget();
            });
        }
    }

    /** The buffers, made on the first frame that draws: one for each shape type, and one shared for the font's. */
    private static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) {
            LinkedHashMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
            fixed.put(ArRenderTypes.SHAPES, new ByteBufferBuilder(ArRenderTypes.SHAPES.bufferSize()));
            fixed.put(ArRenderTypes.THROUGH, new ByteBufferBuilder(ArRenderTypes.THROUGH.bufferSize()));
            fixed.put(ArRenderTypes.GHOSTS, new ByteBufferBuilder(ArRenderTypes.GHOSTS.bufferSize()));
            fixed.put(ArRenderTypes.GHOSTS_THROUGH, new ByteBufferBuilder(ArRenderTypes.GHOSTS_THROUGH.bufferSize()));
            buffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(16_384));
        }
        return buffers;
    }

    /** Draws a shape from its unit mesh (an arrow's shaft and head), or a program's mesh as its own triangles; false for one drawn as nothing. */
    private static boolean shape(ArShape shape, Vec3 cam, MultiBufferSource out) {
        if (shape.form() instanceof ArShape.Mesh program) {
            ArMeshes.Program drawn = ArMeshes.program(program);
            emit(out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES), drawn.triangles(), drawn.shade(), cam, shape,
                    SHAPE.identity());
            return true;
        }
        float[] mesh = ArMeshes.mesh(shape.kind());
        if (mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
            return false;
        }
        VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES);
        emit(consumer, mesh, ArMeshes.shade(mesh), cam, shape, SHAPE);
        if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
            emit(consumer, ArMeshes.CONE, ArMeshes.shade(ArMeshes.CONE), cam, shape, SHAPE);
        }
        return true;
    }

    /** {@code mesh} through {@link #LAYER} and {@code toLayer} ({@link #SHAPE}), seen from {@code cam}. */
    private static void emit(VertexConsumer consumer, float[] mesh, float[] shade, Vec3 cam, ArShape shape, Matrix4d toLayer) {
        // In doubles until the camera is taken off, so a shape far out in the world keeps its place.
        Matrix4d toCamera = toLayer.mulLocal(LAYER).translateLocal(-cam.x, -cam.y, -cam.z);
        DRAW.set(VIEW).mul(SHAPE_F.set(toCamera));
        vertices(consumer, mesh, shade, shape);
    }

    /** {@code mesh} through {@link #DRAW}, each triangle in the shape's colour, shaded by {@code shade}. */
    private static void vertices(VertexConsumer consumer, float[] mesh, float[] shade, ArShape shape) {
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

    /** A ghost block: its state's model, a block wide and centred on its place, in the layer's turn; false for one that draws nothing. */
    private static boolean block(Minecraft mc, ArShape.Block block, ArShape shape, Vec3 cam, MultiBufferSource out) {
        BlockState state = ArGhosts.state(block);
        if (state == null) {
            return false;
        }
        // In doubles until the camera is taken off, so a ghost far out in the world keeps its place.
        Matrix4d toCamera = SHAPE.set(LAYER).translate(block.x() - 0.5, block.y() - 0.5, block.z() - 0.5).translateLocal(-cam.x, -cam.y, -cam.z);
        GHOST.setIdentity();
        PoseStack.Pose pose = GHOST.last();
        SHAPE_F.set(toCamera);
        pose.pose().set(VIEW).mul(SHAPE_F);
        // The turn alone: a layer's scale is the same along every axis, so the normals need only turning.
        pose.normal().set(NORMAL_F.set(SHAPE_F).normalize3x3());
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.GHOSTS_THROUGH : ArRenderTypes.GHOSTS);
        int colour = shape.colour();
        boolean any = false;
        for (Direction side : SIDES) {
            RANDOM.setSeed(42L);
            for (BakedQuad quad : model.getQuads(state, side, RANDOM, ModelData.EMPTY, null)) {
                int tint = quad.isTinted() ? mc.getBlockColors().getColor(state, null, null, quad.getTintIndex()) : -1;
                put(consumer, pose, quad, colour, tint, shape.alpha());
                any = true;
            }
        }
        return any;
    }

    /**
     * A ghost item: its model as in an inventory, {@code size} blocks across (the layer's scale taken), centred on its place and facing the
     * viewer as text does; false for one that draws nothing, or an item drawn by its own renderer (a chest, a shield), which has no model.
     */
    private static boolean item(Minecraft mc, Camera camera, ArShape.Item item, ArShape shape, double layerScale, Vec3 cam,
            MultiBufferSource out) {
        ItemStack stack = ArGhosts.stack(item);
        if (stack == null) {
            return false;
        }
        BakedModel model = mc.getItemRenderer().getModel(stack, mc.level, null, 0);
        if (model.isCustomRenderer()) {
            return false;
        }
        float scale = (float) (item.size() * layerScale);
        GHOST.setIdentity();
        GHOST.last().pose().set(VIEW);
        GHOST.translate((float) (PLACE.x - cam.x), (float) (PLACE.y - cam.y), (float) (PLACE.z - cam.z));
        GHOST.mulPose(camera.rotation());
        GHOST.scale(scale, scale, scale);
        model = ClientHooks.handleCameraTransforms(GHOST, model, ItemDisplayContext.GUI, false);
        GHOST.translate(-0.5f, -0.5f, -0.5f);
        PoseStack.Pose pose = GHOST.last();
        VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.GHOSTS_THROUGH : ArRenderTypes.GHOSTS);
        int colour = shape.colour();
        boolean any = false;
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            for (Direction side : SIDES) {
                RANDOM.setSeed(42L);
                for (BakedQuad quad : pass.getQuads(null, side, RANDOM, ModelData.EMPTY, null)) {
                    int tint = quad.isTinted() ? mc.getItemColors().getColor(stack, quad.getTintIndex()) : -1;
                    put(consumer, pose, quad, colour, tint, shape.alpha());
                    any = true;
                }
            }
        }
        return any;
    }

    /** One of a ghost's quads, in the shape's colour times the model's own tint ({@code tint}, -1 for none), at the shape's alpha, lit full. */
    private static void put(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, int colour, int tint, float alpha) {
        float red = (colour >> 16 & 0xFF) / 255f * (tint >> 16 & 0xFF) / 255f;
        float green = (colour >> 8 & 0xFF) / 255f * (tint >> 8 & 0xFF) / 255f;
        float blue = (colour & 0xFF) / 255f * (tint & 0xFF) / 255f;
        consumer.putBulkData(pose, quad, red, green, blue, alpha, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    /**
     * Whether this client's player has camera panels pinned on walls to draw ({@code cam-card-wall}, ship cameras PR 10): some, and a body
     * that draws AR now ({@link HudGate#drawsAr}); a player who lost the Mk II keeps the pins and sees none.
     */
    private static boolean pinsShown() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && !player.getData(ModAttachments.WALL_PINS).pins().isEmpty() && HudGate.drawsAr();
    }

    /**
     * The player's pinned camera panels in this dimension ({@link WallPins}), each a feed {@link WallPins#WIDE} wide on its face, in its
     * vessel's drawn pose (not drawn while the client has no such vessel) or the world's, within {@code cc.arDistance}; drawn as a
     * {@code world} display's feed is ({@link #feed}), so it counts toward the feed cap the same way.
     */
    private static void pins(Minecraft mc, float partial, Vec3 cam, double distance, MultiBufferSource out) {
        List<WallPins.Pin> pins = mc.player.getData(ModAttachments.WALL_PINS).pins();
        for (int i = 0; i < pins.size(); i++) {
            WallPins.Pin pin = pins.get(i);
            if (!pin.place().dimension().equals(mc.level.dimension())) {
                continue;
            }
            if (pin.vessel().isPresent()) {
                if (!vessel(mc, pin.vessel().get(), partial, PIN_ORIGIN, PIN_TURN)) {
                    continue;
                }
                LAYER.translation(PIN_ORIGIN).rotate(PIN_TURN);
            } else {
                LAYER.identity();
            }
            LAYER.mul(pin.toFrame(PIN_FRAME));
            if (!ArSpace.within(LAYER.transformPosition(PLACE.set(0, 0, 0)), PLAYER, distance)) {
                continue;
            }
            ArShape shape = ArShape.of(new ArShape.Feed(0, 0, 0, pin.camera(), WallPins.WIDE));
            drew |= feed(new FeedOwner(PIN_COMPUTER, PIN_LAYER, Integer.toString(i)), (ArShape.Feed) shape.form(), shape, cam, out);
        }
    }

    /** Whose a feed in the world is ({@link CameraFeeds#watched}): the computer, its layer and the object's id. */
    private record FeedOwner(int computer, String layer, String id) {}

    /**
     * A camera feed ({@code cam-display-feed}): a flat panel {@code w} wide in its layer's x-y plane, centred on its place, the picture
     * facing the layer's -z, so a viewer looking along the layer's +z (a head layer's look) sees it the right way round; told to
     * {@link CameraFeeds} as watched where it lies in the world, so it counts toward the cap as a Video Screen does.
     */
    private static boolean feed(FeedOwner owner, ArShape.Feed feed, ArShape shape, Vec3 cam, MultiBufferSource out) {
        double halfW = feed.w() / 2, halfH = feed.h() / 2;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            LAYER.transformPosition(PLACE.set(feed.x() + ((i & 1) == 0 ? -halfW : halfW), feed.y() + ((i & 2) == 0 ? -halfH : halfH), feed.z()));
            minX = Math.min(minX, PLACE.x);
            minY = Math.min(minY, PLACE.y);
            minZ = Math.min(minZ, PLACE.z);
            maxX = Math.max(maxX, PLACE.x);
            maxY = Math.max(maxY, PLACE.y);
            maxZ = Math.max(maxZ, PLACE.z);
        }
        LAYER.transformPosition(PLACE.set(feed.x(), feed.y(), feed.z()));
        long key = CameraFeeds.watched(owner, feed.camera(), PLACE.x, PLACE.y, PLACE.z, new AABB(minX, minY, minZ, maxX, maxY, maxZ));
        // In doubles until the camera is taken off; then turned half round, so x is a viewer's right and z comes out toward them.
        Matrix4d toCamera = SHAPE.set(LAYER).translate(feed.x(), feed.y(), feed.z()).rotateY(Math.PI).translateLocal(-cam.x, -cam.y, -cam.z);
        Matrix4f face = new Matrix4f(VIEW).mul(SHAPE_F.set(toCamera));
        FeedPanel.drawWorld(face, key, feed.camera(), (float) feed.w(), (float) feed.h(), shape.colour(), shape.alpha(), shape.through(), out);
        return true;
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
     * block of the layer is drawn, for text, which turns to face the viewer ({@code camera}) wherever it stands. Only the shapes of
     * {@code pass} are drawn: a scene draws each pass over all its layers before the next ({@link ScenePass}).
     */
    public static void drawLayer(ArGroup layer, int pass, Matrix4f pose, double textScale, Quaternionfc camera, Font font, MultiBufferSource out) {
        for (ArShape shape : layer.shapes().values()) {
            if (shape.alpha() <= 0f || ScenePass.of(shape) != pass) {
                continue;
            }
            if (shape.form() instanceof ArShape.Text text) {
                String plain = text.plain();
                if (plain.isEmpty()) {
                    continue;
                }
                HoloTransform.facingText(DRAW, pose, (float) text.x(), (float) text.y(), (float) text.z(), camera,
                        (float) (text.size() * textScale / LINE));
                int argb = Math.max(4, Math.round(shape.alpha() * 255)) << 24 | shape.colour();
                font.drawInBatch(plain, -font.width(plain) / 2f, -LINE / 2f, argb, false, DRAW, out,
                        shape.through() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                continue;
            }
            if (shape.form() instanceof ArShape.Mesh program) {
                ArMeshes.Program drawn = ArMeshes.program(program);
                DRAW.set(pose);
                vertices(out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES), drawn.triangles(), drawn.shade(), shape);
                continue;
            }
            float[] mesh = ArMeshes.mesh(shape.kind());
            if (mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
                continue;
            }
            VertexConsumer consumer = out.getBuffer(shape.through() ? ArRenderTypes.THROUGH : ArRenderTypes.SHAPES);
            DRAW.set(pose).mul(SHAPE_F.set(SHAPE));
            vertices(consumer, mesh, ArMeshes.shade(mesh), shape);
            if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
                DRAW.set(pose).mul(SHAPE_F.set(SHAPE));
                vertices(consumer, ArMeshes.CONE, ArMeshes.shade(ArMeshes.CONE), shape);
            }
        }
    }

    /** A vessel's pose this frame, by its id as the Vessel Sensor gives it; false for one this client does not have. */
    static boolean vessel(Minecraft mc, String id, float partial, Vector3d origin, Quaterniond turn) {
        if (VESSEL_IDS.size() > 256) {
            VESSEL_IDS.clear();
        }
        return vessel(mc, VESSEL_IDS.computeIfAbsent(id, ArRenderer::uuid), partial, origin, turn);
    }

    /** {@link #vessel} by the vessel's id itself; false for null. */
    static boolean vessel(Minecraft mc, @Nullable UUID uuid, float partial, Vector3d origin, Quaterniond turn) {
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
