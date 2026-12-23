package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.debug.FrameCost;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Plugs the installed sections and modules into the rig. A section sits at the rig bone named after its socket; a module at
 * the rig's {@code mount_*} bone, or, when the rig has none for it, at the matching mount bone inside its section's model.
 * Every part is drawn twice: the base texture with the casing painted in, and the accent mask tinted with the accent colour
 * at full brightness (the lights, trim and pipes glow). GeckoLib poses the part once, for the base pass; the accent pass
 * replays those vertices ({@link PartVertices}).
 */
public final class BodyPartsLayer extends GeoRenderLayer<BodyAnimatable> {
    /** A part previewed but not installed: see-through and cool. */
    private static final int GHOST = 0xA8A0E0FF;

    public BodyPartsLayer(GeoRenderer<BodyAnimatable> renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack poseStack, BodyAnimatable animatable, GeoBone bone, RenderType renderType,
                              MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        long started = FrameCost.start();
        renderForBoneTimed(poseStack, animatable, bone, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
        FrameCost.end(FrameCost.BODY_PARTS_LAYER, started);
    }

    private void renderForBoneTimed(PoseStack poseStack, BodyAnimatable animatable, GeoBone bone, RenderType renderType,
                                    MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        BodyRenderer.Frame frame = BodyRenderer.frame();
        if (frame == null) {
            return;
        }
        if (BoneProbe.recording()) {
            probe(poseStack, bone, frame);
        }
        if (frame.spec() != null) {
            renderSpecSections(poseStack, animatable, bone, frame, bufferSource, partialTick, packedLight, packedOverlay);
            renderSpecMounts(poseStack, animatable, bone, frame, bufferSource, partialTick, packedLight, packedOverlay);
            return;
        }
        BodyView view = frame.view();
        String name = bone.getName();
        ItemStack section = view.data().section(name);
        if (!section.isEmpty() && !name.equals(view.data().coreSocket()) && view.chassis().socket(name) != null) {
            poseStack.pushPose();
            moveToPivot(poseStack, bone);
            boolean mirrored = view.chassis().socket(name).mirror();
            if (mirrored) {
                poseStack.scale(-1f, 1f, 1f);
            }
            BodyRenderer.setMirrored(mirrored);
            BakedGeoModel own = section.has(com.voidreclaimer.registry.ModDataComponents.UPLINK.get()) ? model("section", section) : null;
            if (own != null) {
                drawUplink(own, section, name, frame, poseStack, bufferSource, animatable, partialTick, packedLight, packedOverlay);
            } else {
                WakerPose waker = wakerPose(section, partialTick);
                try {
                    drawPart("section", section, name, BodyRenderer.isGhost(name), frame, poseStack, bufferSource, animatable, partialTick, packedLight, packedOverlay);
                    drawInnerModules(name, section, frame, poseStack, bufferSource, animatable, partialTick, packedLight, packedOverlay);
                } finally {
                    atRest(waker);
                }
            }
            BodyRenderer.setMirrored(false);
            poseStack.popPose();
        }
        BodyData.Mount mount = frame.rigMountBones().get(name);
        if (mount != null) {
            ItemStack module = view.data().module(mount);
            if (!module.isEmpty()) {
                poseStack.pushPose();
                moveToPivot(poseStack, bone);
                drawModule(module, mount.socket(), BodyRenderer.isGhost(mount), frame, poseStack, bufferSource, animatable, partialTick, packedLight, packedOverlay);
                poseStack.popPose();
            }
        }
    }

    /** The one shape of the model now being drawn, when its other shapes are hidden, else empty: a part of its own to {@link BodyGpuParts}. */
    private static String shape = "";

    /** Modules on a whole-model rig: at the bone the spec names for their mount, moved by its offset and turned by its yaw. */
    private void renderSpecMounts(PoseStack poseStack, BodyAnimatable animatable, GeoBone bone, BodyRenderer.Frame frame,
                                  MultiBufferSource bufferSource, float partialTick, int light, int overlay) {
        java.util.List<BodyRenderer.PlacedMount> placed = frame.specMounts().get(bone.getName());
        if (placed == null) {
            return;
        }
        for (BodyRenderer.PlacedMount entry : placed) {
            ItemStack module = frame.view().data().module(entry.mount());
            if (module.isEmpty()) {
                continue;
            }
            BodyRigSpec.Mount place = entry.place();
            poseStack.pushPose();
            moveToPlace(poseStack, bone, place);
            BakedGeoModel shapes = place.part().isPresent() ? model("module", module) : null;
            java.util.List<GeoBone> hidden = shapes == null ? java.util.List.of() : BodyLook.hideOtherShapes(shapes.topLevelBones(), place.part().get());
            shape = hidden.isEmpty() ? "" : place.part().get();
            try {
                drawModule(module, entry.mount().socket(), BodyRenderer.isGhost(entry.mount()), frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            } finally {
                shape = "";
                hidden.forEach(other -> other.setHidden(false));
            }
            poseStack.popPose();
        }
    }

    /** Sections with a model of their own on a whole-model rig (the Diver's packs): at the bone the spec places their socket's section on. */
    private void renderSpecSections(PoseStack poseStack, BodyAnimatable animatable, GeoBone bone, BodyRenderer.Frame frame,
                                    MultiBufferSource bufferSource, float partialTick, int light, int overlay) {
        for (Map.Entry<String, BodyRigSpec.Mount> entry : frame.spec().sectionPlaces().entrySet()) {
            String socket = entry.getKey();
            ItemStack section = frame.view().data().section(socket);
            if (section.isEmpty() || !entry.getValue().bone().equals(bone.getName())) {
                continue;
            }
            poseStack.pushPose();
            moveToPlace(poseStack, bone, entry.getValue());
            sectionModel = sectionModel(path(section), entry.getValue());
            BakedGeoModel model = model("section", section);
            if (model != null && section.has(com.voidreclaimer.registry.ModDataComponents.UPLINK.get())) {
                try {
                    drawUplink(model, section, socket, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
                } finally {
                    sectionModel = "";
                }
                poseStack.popPose();
                continue;
            }
            java.util.List<GeoBone> away = model == null ? java.util.List.of() : away(model, section);
            away.forEach(gone -> gone.setHidden(true));
            boolean rests = model != null && LifterLook.rests(section);
            Runnable raise = rests ? LifterLook.rest(model) : () -> {};
            shape = rests ? "resting" : away.isEmpty() ? "" : "without_" + away.getFirst().getName();
            WakerPose waker = wakerPose(section, partialTick);
            try {
                drawPart("section", section, socket, BodyRenderer.isGhost(socket), frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
                shape = "";
                if (model != null) {
                    LifterLook.drawLoad(model, section, poseStack, bufferSource, light, overlay);
                }
                drawInnerModules(socket, section, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            } finally {
                shape = "";
                sectionModel = "";
                raise.run();
                atRest(waker);
                away.forEach(gone -> gone.setHidden(false));
            }
            poseStack.popPose();
        }
    }

    /**
     * A section that is a short-range Uplink, where it is drawn with a model of its own ({@link UplinkPose}): its lamp's shutter in or out, and its aerial turning while a link runs. The aerial is
     * then a part of its own, turned by its pose, so each part's mesh stays one mesh for {@link BodyGpuParts}.
     */
    private void drawUplink(BakedGeoModel model, ItemStack section, String socket, BodyRenderer.Frame frame, PoseStack poseStack, MultiBufferSource bufferSource,
                            BodyAnimatable animatable, float partialTick, int light, int overlay) {
        double ticks = net.minecraft.client.Minecraft.getInstance().level.getGameTime() + (double) partialTick;
        boolean dark = UplinkPose.dark(frame.uplinkLamp(), ticks);
        GeoBone ring = BoneIndex.bone(model, UplinkPose.RING).orElse(null);
        boolean turns = ring != null && UplinkPose.turns(frame.uplinkLamp());
        boolean ghost = BodyRenderer.isGhost(socket);
        try (UplinkPose.Moved ignored = UplinkPose.still(model, dark, turns)) {
            shape = (dark ? "dark" : "lit") + (turns ? "_still" : "");
            drawPart("section", section, socket, ghost, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
        } finally {
            shape = "";
        }
        drawInnerModules(socket, section, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
        if (turns) {
            poseStack.pushPose();
            poseStack.mulPose(UplinkPose.turn(ring, UplinkPose.angle(ticks)));
            try (UplinkPose.Moved ignored = UplinkPose.only(model, ring)) {
                shape = UplinkPose.RING;
                drawPart("section", section, socket, ghost, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            } finally {
                shape = "";
            }
            poseStack.popPose();
        }
    }

    /** Whether the bones of the section now being drawn are on the move: the graphics card keeps no mesh of that. */
    private static boolean moving;

    /** A Waker's bones set as the wearer now being drawn has them; at rest for a body no one wears. */
    @Nullable
    private WakerPose wakerPose(ItemStack section, float partialTick) {
        BakedGeoModel model = section.has(com.voidreclaimer.registry.ModDataComponents.WAKER.get()) ? model("section", section) : null;
        if (model == null) {
            return null;
        }
        net.minecraft.world.entity.Entity wearer = BodyRenderer.wearer();
        WakerPose pose = wearer == null ? new WakerPose(model, com.voidreclaimer.body.waker.WakerCharge.NONE, 0.0)
                : new WakerPose(model, wearer.getData(com.voidreclaimer.registry.ModAttachments.WAKER_CHARGE), wearer.level().getGameTime() + (double) partialTick);
        moving = pose.moving();
        return pose;
    }

    private static void atRest(@Nullable WakerPose waker) {
        moving = false;
        if (waker != null) {
            waker.close();
        }
    }

    /** The name of the model and texture of the section now being drawn where a rig places it ({@link BodyLook#sectionModel}), else empty: its own. */
    private static String sectionModel = "";

    /** The name of the model and texture the section {@code name} has at {@code place} on a rig. */
    public static String sectionModel(String name, BodyRigSpec.Mount place) {
        return BodyLook.sectionModel(name, place.look(), made -> GeckoLibCache.getBakedModels().containsKey(sectionFile(made)));
    }

    static ResourceLocation sectionFile(String name) {
        return VoidReclaimer.id("geo/section/" + name + ".geo.json");
    }

    /** The name of a part's model and texture: its item's, but for a section drawn with a look of its own. */
    private static String drawnAs(String folder, ItemStack stack) {
        return folder.equals("section") && !sectionModel.isEmpty() ? sectionModel : path(stack);
    }

    /** What a Runner's pack is drawn without: its bot while that is on its way, else the crate, unless the bot still holds a stack. */
    private static java.util.List<GeoBone> away(BakedGeoModel model, ItemStack section) {
        if (!section.has(com.voidreclaimer.registry.ModDataComponents.RUNNER.get())) {
            return java.util.List.of();
        }
        com.voidreclaimer.body.runner.RunnerTrip trip = com.voidreclaimer.body.runner.Runners.trip(section);
        String gone = trip != null && trip.flying() ? "bot" : trip != null && trip.loaded() ? "" : "crate";
        return BoneIndex.bone(model, gone).stream().toList();
    }

    /** Modules whose mount is a bone of the section's own model (the rig has no bone for them). */
    private void drawInnerModules(String socket, ItemStack section, BodyRenderer.Frame frame, PoseStack poseStack, MultiBufferSource bufferSource,
                                  BodyAnimatable animatable, float partialTick, int light, int overlay) {
        BakedGeoModel sectionModel = model("section", section);
        if (sectionModel == null) {
            return;
        }
        for (BodyData.Mount mount : frame.view().mounts(socket)) {
            if (frame.inRigMounts().contains(mount)) {
                continue;
            }
            ItemStack module = frame.view().data().module(mount);
            Optional<GeoBone> mountBone = BoneIndex.bone(sectionModel, BodyLook.sectionMountBone(mount));
            if (BoneProbe.recording() && mountBone.isPresent()) {
                GeoBone inner = mountBone.get();
                addPoint(poseStack, BodyLook.rigMountBone(frame.view().data().coreSocket(), mount), BoneProbe.Kind.MOUNT, !module.isEmpty(),
                        inner.getPivotX() / 16f, inner.getPivotY() / 16f, inner.getPivotZ() / 16f, mount.socket(), mount);
            }
            if (module.isEmpty() || mountBone.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            moveToPivot(poseStack, mountBone.get());
            drawModule(module, socket, BodyRenderer.isGhost(mount), frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            poseStack.popPose();
        }
    }

    /** Adds this bone's sockets and mounts to the {@link BoneProbe}; at the same spots the parts are drawn. */
    private static void probe(PoseStack poseStack, GeoBone bone, BodyRenderer.Frame frame) {
        BodyView view = frame.view();
        String name = bone.getName();
        float x = bone.getPivotX() / 16f;
        float y = bone.getPivotY() / 16f;
        float z = bone.getPivotZ() / 16f;
        if (frame.spec() == null) {
            if (view.chassis().socket(name) != null) {
                addPoint(poseStack, name, BoneProbe.Kind.SOCKET, !view.data().section(name).isEmpty(), x, y, z, name, null);
            }
            BodyData.Mount mount = frame.rigMountBones().get(name);
            if (mount != null) {
                addPoint(poseStack, name, BoneProbe.Kind.MOUNT, !view.data().module(mount).isEmpty(), x, y, z, mount.socket(), mount);
            }
            return;
        }
        frame.spec().sockets().forEach((socket, bones) -> {
            if (!bones.isEmpty() && bones.get(0).equals(name)) {
                addPoint(poseStack, socket, BoneProbe.Kind.SOCKET, !view.data().section(socket).isEmpty(), x, y, z, socket, null);
            }
        });
        for (BodyData.Mount mount : view.mounts()) {
            String mountName = BodyLook.rigMountBone(view.data().coreSocket(), mount);
            BodyRigSpec.Mount place = frame.spec().mounts().get(mountName);
            if (place != null && place.bone().equals(name)) {
                addPoint(poseStack, mountName, BoneProbe.Kind.MOUNT, !view.data().module(mount).isEmpty(),
                        x - place.x() / 16f, y + place.y() / 16f, z + place.z() / 16f, mount.socket(), mount);
            }
        }
    }

    private static void addPoint(PoseStack poseStack, String name, BoneProbe.Kind kind, boolean filled, float x, float y, float z,
                                 String socket, @javax.annotation.Nullable BodyData.Mount mount) {
        BoneProbe.add(name, kind, filled, poseStack.last().pose().transformPosition(x, y, z, new org.joml.Vector3f()), socket, mount);
    }

    private static void moveToPivot(PoseStack poseStack, GeoBone bone) {
        poseStack.translate(bone.getPivotX() / 16f, bone.getPivotY() / 16f, bone.getPivotZ() / 16f);
    }

    /** To the bone's pivot, then by the place's offset, turn and scale. Offsets use the axes of the pivots in the .geo.json file, where x is mirrored against the rendered model. */
    private static void moveToPlace(PoseStack poseStack, GeoBone bone, BodyRigSpec.Mount place) {
        moveToPivot(poseStack, bone);
        poseStack.translate(-place.x() / 16f, place.y() / 16f, place.z() / 16f);
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(place.yaw()));
        poseStack.scale(place.scale(), place.scale(), place.scale());
    }

    private static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    /** Whether a fitted module draws the stand-in box, the art having no model for it yet ({@link ModuleStandIn}; {@code /vrclient standins}). */
    public static boolean drawsStandIn(ItemStack module) {
        return ModuleStandIn.wanted("module", model("module", module) != null);
    }

    private static BakedGeoModel model(String folder, ItemStack stack) {
        return GeckoLibCache.getBakedModels().get(VoidReclaimer.id("geo/" + folder + "/" + drawnAs(folder, stack) + ".geo.json"));
    }

    /**
     * Draws one module: as {@link #drawPart} does while it stands still, and while the modules of this body move ({@link BodyRenderer#moduleTicks})
     * its still part and then each piece its idle animation moves, at its place now ({@link ModuleIdle}).
     */
    private void drawModule(ItemStack module, String paintSocket, boolean ghost, BodyRenderer.Frame frame, PoseStack poseStack, MultiBufferSource bufferSource,
                            BodyAnimatable animatable, float partialTick, int light, int overlay) {
        double ticks = BodyRenderer.moduleTicks();
        BakedGeoModel model = ticks < 0.0 ? null : model("module", module);
        ModuleIdle idle = model == null ? null : ModuleIdle.of(model, path(module));
        if (idle == null || !idle.pose(model, ticks)) {
            drawPart("module", module, paintSocket, ghost, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            return;
        }
        String outer = shape;
        try {
            shape = outer + ModuleIdle.STILL;
            try (ModuleIdle.Hidden ignored = idle.still()) {
                drawPart("module", module, paintSocket, ghost, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
            }
            for (ModuleIdle.Piece piece : idle.pieces()) {
                if (!piece.seen()) {
                    continue;
                }
                shape = outer + piece.name();
                poseStack.pushPose();
                poseStack.mulPose(piece.pose());
                try (ModuleIdle.Hidden ignored = piece.alone()) {
                    drawPart("module", module, paintSocket, ghost, frame, poseStack, bufferSource, animatable, partialTick, light, overlay);
                }
                poseStack.popPose();
            }
        } finally {
            shape = outer;
        }
    }

    /**
     * Draws one part's model with the paint of the section in {@code paintSocket}. A module the art has no model for yet draws
     * a plain box in its icon's colour ({@link ModuleStandIn}); a section without a model draws nothing.
     */
    private void drawPart(String folder, ItemStack stack, String paintSocket, boolean ghost, BodyRenderer.Frame frame, PoseStack poseStack,
                          MultiBufferSource bufferSource, BodyAnimatable animatable, float partialTick, int light, int overlay) {
        BakedGeoModel model = model(folder, stack);
        if (ModuleStandIn.wanted(folder, model != null)) {
            drawStandIn(stack, ghost, poseStack, bufferSource, light, overlay);
            return;
        }
        if (model == null) {
            return;
        }
        String part = drawnAs(folder, stack);
        Cosmetics cosmetics = frame.cosmetics();
        var access = net.minecraft.client.Minecraft.getInstance().level.registryAccess();
        ResourceLocation texture = BodyTextures.INSTANCE.painted(VoidReclaimer.id(part), access, cosmetics.casing(paintSocket));
        if (ghost) {
            RenderType glass = BodyRenderer.ghostType(texture);
            renderer.reRender(model, poseStack, bufferSource, animatable, glass, bufferSource.getBuffer(glass), partialTick, LightTexture.FULL_BRIGHT, overlay, BodyRenderer.ghostColor(GHOST));
            return;
        }
        com.voidreclaimer.client.camera.PhotoDebug.Paint paint = com.voidreclaimer.client.camera.PhotoDebug.paint();
        boolean drawBase = paint != com.voidreclaimer.client.camera.PhotoDebug.Paint.ACCENT;
        // A mask black all over adds nothing to the additive pass (AccentMasks): that part writes its vertices once.
        boolean drawAccent = paint != com.voidreclaimer.client.camera.PhotoDebug.Paint.BASE && !AccentMasks.INSTANCE.dark(BodyTextures.accent(part));
        if (paint == com.voidreclaimer.client.camera.PhotoDebug.Paint.ALL && BodyGpuParts.active() && !moving
                && !(bufferSource instanceof net.minecraft.client.renderer.OutlineBufferSource)) {
            queueOnGpu(model, part, texture, folder, stack, drawAccent, frame, cosmetics.accent(paintSocket), poseStack, bufferSource, animatable, partialTick, light, overlay);
            return;
        }
        // With both passes, the base pass is kept as GeckoLib writes it and the accent pass replays it: the same vertices, posed once.
        boolean recorded = drawBase && drawAccent;
        if (drawBase) {
            RenderType base = RenderType.entityCutoutNoCull(texture);
            int tint = BodyRenderer.showWear() && (folder.equals("section") || folder.equals("module")) ? com.voidreclaimer.body.Wear.tint(com.voidreclaimer.body.Wear.condition(stack)) : 0xFFFFFFFF;
            VertexConsumer baseBuffer = bufferSource.getBuffer(base);
            renderer.reRender(model, poseStack, bufferSource, animatable, base, recorded ? RECORDED.begin(baseBuffer) : baseBuffer, partialTick, light, overlay, tint);
            RECORDED.end();
        }
        if (drawAccent) {
            // Additive: the masks are opaque black with white accents, so a normal layer would paint the part black.
            RenderType accent = RenderType.eyes(BodyTextures.accent(part));
            // The wear tint and the part's light are the base pass's own: the glow takes the accent colour at full brightness.
            int colour = 0xFF000000 | accent(frame, cosmetics.accent(paintSocket), partialTick);
            if (recorded && RECORDED.whole()) {
                RECORDED.replay(bufferSource.getBuffer(accent), colour, LightTexture.FULL_BRIGHT);
            } else {
                renderer.reRender(model, poseStack, bufferSource, animatable, accent, bufferSource.getBuffer(accent), partialTick,
                        LightTexture.FULL_BRIGHT, overlay, colour);
            }
        }
    }

    /**
     * The dev switch's way ({@link BodyGpuParts}): both passes queued to be drawn from the part's mesh on the graphics card, written white
     * by the same {@code reRender} the first time, the wear tint and the accent colour given as the draw's colour.
     */
    private void queueOnGpu(BakedGeoModel model, String part, ResourceLocation texture, String folder, ItemStack stack, boolean drawAccent,
                            BodyRenderer.Frame frame, int accentColour, PoseStack poseStack, MultiBufferSource bufferSource,
                            BodyAnimatable animatable, float partialTick, int light, int overlay) {
        boolean mirrored = BodyRenderer.mirrored();
        BodyRenderer.notePartScale(poseStack);
        RenderType base = RenderType.entityCutoutNoCull(texture);
        int tint = BodyRenderer.showWear() && (folder.equals("section") || folder.equals("module")) ? com.voidreclaimer.body.Wear.tint(com.voidreclaimer.body.Wear.condition(stack)) : 0xFFFFFFFF;
        BodyGpuParts.queue(model, shape, mirrored, light, overlay, base, false, poseStack.last(), tint,
                consumer -> renderer.reRender(model, new PoseStack(), bufferSource, animatable, base, consumer, partialTick, light, overlay, 0xFFFFFFFF));
        if (drawAccent) {
            RenderType accent = RenderType.eyes(BodyTextures.accent(part));
            int colour = 0xFF000000 | accent(frame, accentColour, partialTick);
            BodyGpuParts.queue(model, shape, mirrored, LightTexture.FULL_BRIGHT, overlay, accent, true, poseStack.last(), colour,
                    consumer -> renderer.reRender(model, new PoseStack(), bufferSource, animatable, accent, consumer, partialTick, LightTexture.FULL_BRIGHT, overlay, 0xFFFFFFFF));
        }
    }

    /** The base pass of the part being drawn, replayed for its accent pass: one for every part, as parts are drawn one at a time. */
    private static final PartVertices RECORDED = new PartVertices();

    /** The stand-in box of a module with no model: see-through when previewed, wear-tinted when the wear view is on. */
    private static void drawStandIn(ItemStack stack, boolean ghost, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        int colour = ModuleStandIn.INSTANCE.colour(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (ghost) {
            RenderType glass = BodyRenderer.ghostType(ModuleStandIn.TEXTURE);
            ModuleStandIn.draw(poseStack, bufferSource.getBuffer(glass), ModuleStandIn.multiply(colour, BodyRenderer.ghostColor(GHOST)),
                    LightTexture.FULL_BRIGHT, overlay);
            return;
        }
        if (com.voidreclaimer.client.camera.PhotoDebug.paint() == com.voidreclaimer.client.camera.PhotoDebug.Paint.ACCENT) {
            return;
        }
        if (BodyRenderer.showWear()) {
            colour = ModuleStandIn.multiply(colour, com.voidreclaimer.body.Wear.tint(com.voidreclaimer.body.Wear.condition(stack)));
        }
        ModuleStandIn.draw(poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(ModuleStandIn.TEXTURE)), colour, light, overlay);
    }

    /** {@code colour} as it is now: blinking, if the body has Running Lights; a fast pattern held at its brightest when the player asked for less flashing. */
    private static int accent(BodyRenderer.Frame frame, int colour, float partialTick) {
        return frame.lights().map(pattern -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            double seconds = (level.getGameTime() + partialTick) / com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND;
            return com.voidreclaimer.api.body.LightPattern.dim(colour, com.voidreclaimer.client.hud.Flashing.light(com.voidreclaimer.client.hud.Flashing.reduced(), pattern, seconds));
        }).orElse(colour);
    }
}
