package com.voidreclaimer.client.render.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.voidreclaimer.api.holo.HoloModeRenderer;
import com.voidreclaimer.api.holo.HoloPicture;
import com.voidreclaimer.api.holo.HoloProjector;
import com.voidreclaimer.client.render.body.BodyRenderer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloGlobes;
import com.voidreclaimer.display.HoloMapImage;
import com.voidreclaimer.client.render.ar.ArRenderer;
import com.voidreclaimer.client.render.ar.ScenePass;
import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.client.render.camera.FeedPanel;
import com.voidreclaimer.display.HoloFeeds;
import com.voidreclaimer.display.HoloSceneTarget;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.display.HoloProjectorBlock;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * Draws what a Holo Projector shows, in the air above the block: a faint panel, the text on it and a soft beam down to the
 * block. Everything goes into the frame's shared buffers (no endBatch, no Tesselator), and at full brightness, so a hologram
 * reads the same in the dark of space. Only drawn through the normal block entity pass; {@link HoloTransform} keeps a
 * billboard facing the viewer on a moving ship. Each mode's picture comes from {@link HoloRenderers} by the mode's id; a mode this
 * client has no renderer for shows its lines, or "NO RENDERER".
 */
public final class HoloProjectorRenderer implements BlockEntityRenderer<HoloProjectorBlockEntity> {
    private static final int VIEW_DISTANCE = 48;
    /** Above this size the picture may stick out of the block's render section, so the section must not cull it. */
    private static final float OFFSCREEN_SIZE = 2f;
    /** Half the width of the beam at the picture, in blocks. */
    private static final float BEAM_WIDTH = 0.35f;
    /** Where the beam starts, from the block's top: at the lens of the model, 13 pixels up. */
    private static final float BEAM_FOOT = -3f / 16f;
    /** The most room a picture can need around the block: a full panel at the biggest scale. */
    private static final float MAX_REACH = 12f;
    /** Room between a globe and the lines over it, as a share of the globe's size: it must clear the Earth's atmosphere. */
    private static final float CAPTION_GAP = 0.12f;
    /** Half a dot on a map, and how far it stands in front of it, in map pixels. */
    private static final float DOT = 1.5f;
    private static final float DOT_LIFT = 0.2f;
    /** The brightest point of the glow texture, a beam that fades upward, so a dot is one flat colour. */
    private static final float DOT_U = 0.5f;
    private static final float DOT_V = 0.98f;

    private final Font font;

    public HoloProjectorRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(HoloProjectorBlockEntity projector, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        long started = FrameCost.start();
        renderTimed(projector, partialTick, pose, buffers, packedLight, packedOverlay);
        FrameCost.end(FrameCost.HOLO_PROJECTOR, started);
    }

    private void renderTimed(HoloProjectorBlockEntity projector, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (projector.getLevel() == null) {
            return;
        }
        float time = projector.getLevel().getGameTime() + partialTick;
        Picture picture = new Picture(projector, projector.display(), time, partialTick, HoloStyle.flicker(time, projector.getBlockPos().asLong()), font);
        HoloModeRenderer renderer = HoloRenderers.get(picture.display.mode());
        if (renderer != null) {
            renderer.render(picture, pose, buffers);
        } else if (!picture.display.lines().isEmpty()) {
            // A mode this client has no picture for, an addon's on the server only say: its lines.
            drawText(picture, pose, buffers);
        } else {
            drawText(picture.with(picture.display.withLines(List.of("NO RENDERER", picture.display.modeName()))), pose, buffers);
        }
    }

    /** The built-in modes' pictures; text and a readout draw their lines, and nothing when they have none. */
    static void builtIns(BiConsumer<ResourceLocation, HoloModeRenderer> register) {
        HoloModeRenderer lines = builtIn((picture, pose, buffers) -> {
            if (!picture.lines().isEmpty()) {
                drawText(picture, pose, buffers);
            }
        });
        register.accept(HoloDisplay.Mode.TEXT, lines);
        register.accept(HoloDisplay.Mode.READOUT, lines);
        register.accept(HoloDisplay.Mode.MODEL, builtIn(HoloProjectorRenderer::drawModel));
        register.accept(HoloDisplay.Mode.BODY, builtIn(HoloProjectorRenderer::drawBody));
        register.accept(HoloDisplay.Mode.GLOBE, builtIn(HoloProjectorRenderer::drawGlobe));
        register.accept(HoloDisplay.Mode.SHIP, builtIn(HoloProjectorRenderer::drawShip));
        register.accept(HoloDisplay.Mode.MAP, builtIn(HoloProjectorRenderer::drawMap));
        register.accept(HoloDisplay.Mode.SCENE, builtIn(HoloProjectorRenderer::drawScene));
    }

    /** A built-in picture, drawn from the block entity and the whole display. */
    @FunctionalInterface
    interface Drawer {
        void draw(Picture picture, PoseStack pose, MultiBufferSource buffers);
    }

    /**
     * A built-in renderer: it needs this renderer's own {@link Picture}. Handed another {@link HoloPicture} (an addon's renderer that
     * wraps ours, say), it draws that picture's lines, as a mode with no renderer does, rather than throw.
     */
    static HoloModeRenderer builtIn(Drawer drawer) {
        return (picture, pose, buffers) -> {
            if (picture instanceof Picture own) {
                drawer.draw(own, pose, buffers);
            } else if (!picture.lines().isEmpty()) {
                picture.drawLines(picture.lines(), picture.height(), pose, buffers);
            }
        };
    }

    /** One frame of one projector's picture. {@code display} may differ from the projector's own, for a caption or a message. */
    record Picture(HoloProjectorBlockEntity entity, HoloDisplay display, float time, float partialTick, float flicker, Font font) implements HoloPicture {
        Picture with(HoloDisplay other) {
            return new Picture(entity, other, time, partialTick, flicker, font);
        }

        @Override
        public HoloProjector projector() {
            return entity;
        }

        @Override
        public List<String> lines() {
            return display.texts();
        }

        @Override
        public int color() {
            return display.color();
        }

        @Override
        public float size() {
            return HoloTransform.MODEL_SIZE * display.scale();
        }

        @Override
        public float height() {
            return display.height();
        }

        @Override
        public boolean billboard() {
            return display.billboard();
        }

        @Override
        public float spin() {
            return HoloTransform.spin(time);
        }

        @Override
        public void raise(PoseStack pose, MultiBufferSource buffers) {
            pose.translate(0.5, 1, 0.5);
            beam(pose, buffers, display.height(), flicker);
            pose.translate(0, display.height() + size() / 2, 0);
        }

        @Override
        public void drawLines(List<String> texts, float at, PoseStack pose, MultiBufferSource buffers) {
            drawText(with(display.withLines(texts).withHeight(at)), pose, buffers);
        }
    }

    private static void drawModel(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloDisplay display = picture.display();
        ResourceLocation id = ResourceLocation.tryParse(display.subject());
        BakedGeoModel baked = id == null ? null : HoloModels.baked(id);
        if (baked == null) {
            drawText(picture.with(display.withLines(List.of("NO MODEL", display.subject()))), pose, buffers);
            return;
        }
        pose.pushPose();
        picture.raise(pose, buffers);
        pose.mulPose(Axis.YP.rotationDegrees(picture.spin()));
        HoloModels.draw(pose, buffers, id, baked, picture.size(), HoloStyle.MODEL_ALPHA * picture.flicker(), picture.partialTick());
        pose.popPose();
    }

    private static void drawBody(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null) {
            return;
        }
        pose.pushPose();
        picture.raise(pose, buffers);
        pose.mulPose(Axis.YP.rotationDegrees(picture.spin()));
        BodyRenderer.drawHologram(viewer, picture.size(), HoloStyle.MODEL_ALPHA * picture.flicker(), picture.partialTick(), pose, buffers);
        pose.popPose();
    }

    private static void drawShip(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloProjectorBlockEntity projector = picture.entity();
        SubLevel ship = HoloShips.shipFor(projector.getLevel(), projector.getBlockPos());
        if (ship == null) {
            drawText(picture.with(picture.display().withLines(List.of("NO SHIP"))), pose, buffers);
            return;
        }
        HoloMesh mesh = HoloShips.mesh(ship, projector.getLevel().getGameTime());
        if (mesh == null || mesh.vertices() == 0) {
            return;
        }
        HoloTransform.Fit fit = HoloTransform.fit(mesh.box(), picture.size());
        pose.pushPose();
        picture.raise(pose, buffers);
        pose.mulPose(Axis.YP.rotationDegrees(picture.spin()));
        pose.scale(fit.scale(), fit.scale(), fit.scale());
        pose.translate(-fit.centerX(), -fit.centerY(), -fit.centerZ());
        // Drawn from its copy on the graphics card once the block entities are drawn (HoloGpuDraws), lit by the picture's up.
        HoloGpuDraws.queue(mesh, pose.last().pose(), pose.last().transformNormal(0, 1, 0, new org.joml.Vector3f()),
                HoloStyle.argb(HoloStyle.MODEL_TINT, HoloStyle.MODEL_ALPHA * picture.flicker()));
        pose.popPose();
    }

    private static void drawMap(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloProjectorBlockEntity projector = picture.entity();
        float flicker = picture.flicker();
        ResourceLocation texture = projector.mapImage().length == 0 ? null : HoloMaps.texture(projector, projector.getLevel().getGameTime());
        if (texture == null) {
            return;
        }
        float pixel = picture.size() / HoloMapImage.SIZE;
        pose.pushPose();
        picture.raise(pose, buffers);
        pose.mulPose(turn(projector, picture.display(), pose));
        pose.scale(pixel, -pixel, pixel);
        pose.translate(-HoloMapImage.SIZE / 2f, -HoloMapImage.SIZE / 2f, 0);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer map = buffers.getBuffer(RenderType.text(texture));
        int color = HoloStyle.argb(0xFFFFFF, HoloStyle.MODEL_ALPHA * flicker);
        float side = HoloMapImage.SIZE;
        map.addVertex(matrix, 0, side, 0).setColor(color).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
        map.addVertex(matrix, side, side, 0).setColor(color).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
        map.addVertex(matrix, side, 0, 0).setColor(color).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
        map.addVertex(matrix, 0, 0, 0).setColor(color).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.GLOW, false));
        int radius = projector.mapRadius();
        // A ship's map is its own deck plan, in plot coordinates: what flies about in the world has no place on it. A contact map shows only
        // what its sensor sees, so the client adds nothing of its own there either.
        if (picture.display().takesClientDots()) {
            for (HoloCaches.MapDot dot : HoloCaches.dots(projector, () -> mapDots(projector))) {
                dot(glow, pose, matrix, dot.x(), dot.z(), radius, HoloStyle.argb(dot.rgb(), flicker));
            }
        }
        pose.popPose();
    }

    /** The bodies, drones and ships round a map projector, as dots; none on a ship's own map. */
    private static List<HoloCaches.MapDot> mapDots(HoloProjectorBlockEntity projector) {
        BlockPos center = projector.getBlockPos();
        if (Ships.shipAt(projector.getLevel(), center) != null) {
            return List.of();
        }
        List<HoloCaches.MapDot> dots = new ArrayList<>();
        for (Entity entity : projector.getLevel().getEntities((Entity) null, new AABB(center).inflate(projector.mapRadius()), HoloProjectorRenderer::onMap)) {
            dots.add(new HoloCaches.MapDot(entity.getX() - center.getX(), entity.getZ() - center.getZ(), entity instanceof Player ? 0xFFFFFF : HoloStyle.CYAN));
        }
        SubLevelContainer ships = SubLevelContainer.getContainer(projector.getLevel());
        if (ships != null) {
            for (SubLevel ship : ships.getAllSubLevels()) {
                var at = ship.logicalPose().position();
                dots.add(new HoloCaches.MapDot(at.x() - center.getX(), at.z() - center.getZ(), 0xFFC860));
            }
        }
        return dots;
    }

    /** What a map marks: bodies and helper drones, not dropped items and the like. */
    private static boolean onMap(Entity entity) {
        return entity instanceof LivingEntity || entity instanceof HelperDrone;
    }

    /** A dot on the map at a block offset from its middle; nothing off the map. */
    private static void dot(VertexConsumer glow, PoseStack pose, Matrix4f matrix, double x, double z, int radius, int color) {
        int px = HoloMapImage.pixel(x, radius);
        int py = HoloMapImage.pixel(z, radius);
        if (px < 0 || py < 0) {
            return;
        }
        vertex(glow, pose, matrix, px - DOT, py + DOT, DOT_LIFT, DOT_U, DOT_V, color);
        vertex(glow, pose, matrix, px + DOT, py + DOT, DOT_LIFT, DOT_U, DOT_V, color);
        vertex(glow, pose, matrix, px + DOT, py - DOT, DOT_LIFT, DOT_U, DOT_V, color);
        vertex(glow, pose, matrix, px - DOT, py - DOT, DOT_LIFT, DOT_U, DOT_V, color);
    }

    private static void drawGlobe(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloDisplay display = picture.display();
        float size = picture.size();
        float flicker = picture.flicker();
        Quaternionf camera = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        pose.pushPose();
        picture.raise(pose, buffers);
        pose.mulPose(Axis.YP.rotationDegrees(picture.spin()));
        Quaternionf parent = pose.last().pose().getNormalizedRotation(new Quaternionf());
        if (HoloGlobes.EARTH.equals(display.subject())) {
            HoloGlobeRenderer.earth(pose, buffers, display.progress(), size / 2, flicker, HoloTransform.billboard(parent, camera));
        } else {
            HoloGlobeRenderer.dyson(pose, buffers, display.progress(), size / 2, flicker, picture.time(), HoloTransform.billboard(parent, camera));
        }
        pose.popPose();
        picture.drawLines(HoloGlobes.caption(display.subject(), display.progress()), display.height() + size * (1 + CAPTION_GAP), pose, buffers);
    }

    private static void drawText(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloProjectorBlockEntity projector = picture.entity();
        HoloDisplay display = picture.display();
        float flicker = picture.flicker();
        Font font = picture.font();
        HoloTextLayout layout = display == projector.display()
                ? HoloCaches.layout(projector, entry -> HoloTextLayout.of(entry.display(), font::width))
                : HoloTextLayout.of(display, font::width);
        float pixel = HoloTransform.PIXEL * display.scale();
        float halfHeight = HoloTransform.size(layout.height(), display.scale()) / 2;

        pose.pushPose();
        pose.translate(0.5, 1, 0.5);
        beam(pose, buffers, display.height(), flicker);
        pose.translate(0, display.height() + halfHeight, 0);
        pose.mulPose(turn(projector, display, pose));
        pose.scale(pixel, -pixel, pixel);
        pose.translate(-layout.width() / 2f, -layout.height() / 2f, 0);
        panel(pose, buffers, layout, HoloStyle.scroll(picture.time()), flicker);
        text(font, pose, buffers, layout, flicker);
        pose.popPose();
    }

    private static Quaternionf turn(HoloProjectorBlockEntity projector, HoloDisplay display, PoseStack pose) {
        if (!display.billboard()) {
            return HoloTransform.fixed(projector.getBlockState().getValue(HoloProjectorBlock.FACING));
        }
        Quaternionf parent = pose.last().pose().getNormalizedRotation(new Quaternionf());
        return HoloTransform.billboard(parent, Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
    }

    /**
     * The scene computers drew through the {@code display} global (display-holo): every shown layer, in the projector's frame, which
     * stands on the beam's top, faces the way the block does and grows with the projector's scale; drawn by the world display's renderer.
     */
    private static void drawScene(Picture picture, PoseStack pose, MultiBufferSource buffers) {
        HoloDisplay display = picture.display();
        pose.pushPose();
        pose.translate(0.5, 1, 0.5);
        beam(pose, buffers, display.height(), picture.flicker());
        pose.translate(0, display.height(), 0);
        pose.mulPose(HoloTransform.fixed(picture.entity().getBlockState().getValue(HoloProjectorBlock.FACING)));
        pose.scale(display.scale(), display.scale(), display.scale());
        Quaternionf camera = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        for (int pass = 0; pass < ScenePass.COUNT; pass++) {
            for (Map<String, ArGroup> computer : picture.entity().sceneLayers().values()) {
                for (ArGroup layer : computer.values()) {
                    if (toScene(layer, pose)) {
                        ArRenderer.drawLayer(layer, pass, SCENE_POSE, layer.scale() * display.scale(), camera, picture.font(), buffers);
                    }
                }
            }
        }
        for (Map.Entry<Integer, Map<String, ArGroup>> computer : picture.entity().sceneLayers().entrySet()) {
            for (Map.Entry<String, ArGroup> named : computer.getValue().entrySet()) {
                boolean placed = false;
                for (Map.Entry<String, ArShape> object : named.getValue().shapes().entrySet()) {
                    if (object.getValue().form() instanceof ArShape.Feed feed && object.getValue().alpha() > 0f) {
                        if (!placed && !toScene(named.getValue(), pose)) {
                            break;
                        }
                        placed = true;
                        feed(picture, new FeedOwner(picture.entity().getBlockPos().asLong(), computer.getKey(), named.getKey(), object.getKey(), feed.camera()),
                                feed, object.getValue(), buffers);
                    }
                }
            }
        }
        pose.popPose();
    }

    /** Sets {@link #SCENE_POSE} to {@code layer}'s own space under the scene's {@code pose}; false for a layer with nothing to show. */
    private static boolean toScene(ArGroup layer, PoseStack pose) {
        if (!layer.shown() || layer.shapes().isEmpty()) {
            return false;
        }
        SCENE_LAYER.identity().translate(layer.x(), layer.y(), layer.z()).rotate(ArRebind.turn(layer.yaw(), layer.pitch(), layer.roll()))
                .scale(layer.scale());
        SCENE_POSE.set(pose.last().pose()).mul(SCENE_LAYER_F.set(SCENE_LAYER));
        return true;
    }

    /**
     * Whose a feed on a projector is ({@code CameraFeeds.watched}): the projector's place, the computer, its layer, the object's id and its
     * camera, so an object put again with another camera gets a key of its own and never shows the old camera's picture for a frame.
     */
    private record FeedOwner(long projector, int computer, String layer, String id, int camera) {}

    /**
     * A camera feed in the scene ({@code holo-feed-own-vessel}): a flat panel as the world display draws it ({@link FeedPanel}), in the
     * layer's frame ({@link #SCENE_POSE}), the picture facing the layer's -z. Shown only while every loaded camera of its id is on the
     * projector's own vessel ({@link HoloFeeds}, asked each frame): then watched as a Video Screen is, where the projector is in the world, so it counts toward the
     * player's live feeds; otherwise the dark panel with "CAMERA n", never the picture, and not watched.
     */
    private static void feed(Picture picture, FeedOwner owner, ArShape.Feed feed, ArShape shape, MultiBufferSource buffers) {
        HoloProjectorBlockEntity projector = picture.entity();
        long key = Long.MAX_VALUE;
        if (projector.getLevel() != null && HoloFeeds.refusal(projector.getLevel(), projector.getBlockPos(), feed.camera()) == null) {
            net.minecraft.world.phys.Vec3 at = Ships.worldCentre(projector.getLevel(), projector.getBlockPos());
            if (at != null) {
                double reach = picture.display().height() + HoloSceneTarget.SIZE * picture.display().scale();
                key = CameraFeeds.watched(owner, feed.camera(), at.x, at.y, at.z, new AABB(at, at).inflate(reach));
            }
        }
        FEED_FACE.set(SCENE_POSE).translate((float) feed.x(), (float) feed.y(), (float) feed.z()).rotateY((float) Math.PI);
        FeedPanel.drawWorld(FEED_FACE, key, feed.camera(), (float) feed.w(), (float) feed.h(), shape.colour(), shape.alpha(), shape.through(),
                buffers);
    }

    private static final Matrix4f FEED_FACE = new Matrix4f();

    private static final org.joml.Matrix4d SCENE_LAYER = new org.joml.Matrix4d();
    private static final org.joml.Matrix4f SCENE_LAYER_F = new org.joml.Matrix4f();
    private static final org.joml.Matrix4f SCENE_POSE = new org.joml.Matrix4f();

    private static void beam(PoseStack pose, MultiBufferSource buffers, float height, float flicker) {
        if (height <= 0) {
            return;
        }
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.GLOW, false));
        int color = HoloStyle.argb(HoloStyle.CYAN, HoloStyle.GLOW_ALPHA * flicker);
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(45 + 90 * side));
            Matrix4f matrix = pose.last().pose();
            vertex(glow, pose, matrix, -BEAM_WIDTH, height, 0, 0, 0, color);
            vertex(glow, pose, matrix, BEAM_WIDTH, height, 0, 1, 0, color);
            vertex(glow, pose, matrix, BEAM_WIDTH / 3, BEAM_FOOT, 0, 1, 1, color);
            vertex(glow, pose, matrix, -BEAM_WIDTH / 3, BEAM_FOOT, 0, 0, 1, color);
            pose.popPose();
        }
    }

    private static void panel(PoseStack pose, MultiBufferSource buffers, HoloTextLayout layout, float scroll, float flicker) {
        VertexConsumer panel = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.PANEL, false));
        int color = HoloStyle.argb(HoloStyle.CYAN, HoloStyle.PANEL_ALPHA * flicker);
        Matrix4f matrix = pose.last().pose();
        float w = layout.width();
        float h = layout.height();
        float u = w / HoloStyle.SCANLINE_PIXELS;
        float v = h / HoloStyle.SCANLINE_PIXELS;
        vertex(panel, pose, matrix, 0, h, 0, 0, v + scroll, color);
        vertex(panel, pose, matrix, w, h, 0, u, v + scroll, color);
        vertex(panel, pose, matrix, w, 0, 0, u, scroll, color);
        vertex(panel, pose, matrix, 0, 0, 0, 0, scroll, color);
    }

    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, HoloTextLayout layout, float flicker) {
        Matrix4f matrix = pose.last().pose();
        for (HoloTextLayout.Row row : layout.rows()) {
            font.drawInBatch(row.text(), row.x(), row.y(), HoloStyle.argb(row.color(), flicker), false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            font.drawInBatch(row.text(), row.x(), row.y(), HoloStyle.argb(row.color(), HoloStyle.SEE_THROUGH_ALPHA), false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack pose, Matrix4f matrix, float x, float y, float z, float u, float v, int argb) {
        buffer.addVertex(matrix, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, 1);
    }

    @Override
    public boolean shouldRenderOffScreen(HoloProjectorBlockEntity projector) {
        return projector.display().scale() > OFFSCREEN_SIZE;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(HoloProjectorBlockEntity projector) {
        return new AABB(projector.getBlockPos()).inflate(MAX_REACH);
    }
}
