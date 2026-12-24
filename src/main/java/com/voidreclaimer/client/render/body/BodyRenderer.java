package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.client.render.holo.HoloRenderTypes;
import com.voidreclaimer.client.render.holo.HoloStyle;
import com.voidreclaimer.debug.FrameCost;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws anything that wears a body: the chassis rig, with every installed section and module plugged into its bones
 * ({@link BodyPartsLayer}). Called for players from {@link BodyRenderEvents}, which cancels the vanilla player model, and for
 * empty bodies from {@link BodyHostRenderer}.
 */
public final class BodyRenderer extends GeoReplacedEntityRenderer<LivingEntity, BodyAnimatable> {
    /** A fully spread section stands this share of the way further from its anchor. */
    private static final float EXPLODE_SPREAD = 0.9f;
    private static BodyRenderer instance;
    @Nullable
    private static Frame frame;
    /** Whether a part is being drawn into the body ({@link BodyPartsLayer}) and not the body itself. */
    private boolean reRendering;
    /** How far sections are spread for the next draws, 0 to 1; only the assembly view sets it, round its own draw. */
    private static float explode;
    private static boolean posed;
    private static boolean still;
    /** The moment of an animation every body is held at for a picture, or null. */
    @Nullable
    private static HeldPose heldPose;
    /** While a screen shows the body large enough to see its modules move: only the assembly view sets it, round its own draw. */
    private static boolean modulesMoveOnScreen;
    private static final ModuleClock MODULE_CLOCK = new ModuleClock();
    /** The time the modules of the body now being drawn move by, in ticks, or below 0 while they stand still. */
    private static double moduleTicks = -1.0;
    private static boolean showWear;
    private static boolean mirrored;
    @Nullable
    private static BodyView previewView;
    @Nullable
    private static String ghostSocket;
    @Nullable
    private static BodyData.Mount ghostMount;
    private final Map<String, org.joml.Vector3f> spread = new HashMap<>();
    private static float drawnBodyScale = 1f;
    /** While true every draw is a hologram: see {@link #drawHologram}. */
    private static boolean hologram;
    private static boolean hologramWash;
    private static int hologramColor = -1;
    private static float drawnPartScale = 1f;

    /**
     * What is being drawn this frame.
     *
     * @param view         the body with its layout
     * @param drawn        the art rig, with its whole-model spec when it has one ({@link BodyRigs})
     * @param rigTexture   the rig's texture, with the body casing or the paint layer's colour painted in
     * @param rigMountBones module mounts that have a bone in the rig, by bone name
     * @param inRigMounts  the mounts that are drawn on rig bones (the others sit inside their section's model)
     * @param specMounts   for a whole-model rig: the installed modules to draw, by the bone they follow
     * @param uplinkLamp   what the lamp of a short-range Uplink it wears shows ({@link com.voidreclaimer.link.UplinkLamp})
     */
    public record Frame(BodyView view, BodyRigs.Rig drawn, ResourceLocation rigTexture, Map<String, BodyData.Mount> rigMountBones,
                        Set<BodyData.Mount> inRigMounts, Map<String, List<PlacedMount>> specMounts,
                        java.util.Optional<com.voidreclaimer.api.body.LightPattern> lights, int uplinkLamp) {
        /** The rig's id. */
        public ResourceLocation rig() {
            return drawn.id();
        }

        /** The rig's whole-model spec, or null for a composed rig. */
        @Nullable
        public BodyRigSpec spec() {
            return drawn.spec();
        }

        public ResourceLocation modelResource() {
            return drawn.model();
        }

        public ResourceLocation animationResource() {
            return drawn.animations();
        }

        public Cosmetics cosmetics() {
            return view.data().cosmetics();
        }
    }

    /** A module to draw on a whole-model rig: which mount it is on and where the spec puts it. */
    public record PlacedMount(BodyData.Mount mount, BodyRigSpec.Mount place) {}

    private BodyRenderer(EntityRendererProvider.Context context) {
        super(context, new BodyModel(), BodyAnimatable.INSTANCE);
        addRenderLayer(new BodyPartsLayer(this));
        shadowRadius = 0f;
    }

    /** The shared renderer, built on first use (the renderer context needs the game's loaded resources). */
    public static BodyRenderer get() {
        if (instance == null) {
            Minecraft mc = Minecraft.getInstance();
            instance = new BodyRenderer(new EntityRendererProvider.Context(mc.getEntityRenderDispatcher(), mc.getItemRenderer(),
                    mc.getBlockRenderer(), mc.gameRenderer.itemInHandRenderer, mc.getResourceManager(), mc.getEntityModels(), mc.font));
        }
        return instance;
    }

    @Nullable
    public static Frame frame() {
        return frame;
    }

    /** The player whose body is being drawn, or null for one no one wears. */
    @Nullable
    static net.minecraft.world.entity.player.Player wearer() {
        return instance != null && instance.getCurrentEntity() instanceof net.minecraft.world.entity.player.Player player ? player : null;
    }

    /**
     * Draws the local player as this body until it is set back to null, with the named section or module as a ghost: the assembly
     * view's preview of a part that is not installed. Nothing on the player changes.
     */
    public static void setPreview(@Nullable BodyView view, @Nullable String socket, @Nullable BodyData.Mount mount) {
        previewView = view;
        ghostSocket = socket;
        ghostMount = mount;
    }

    /** Tints worn sections for the draws until this is set back to false: the assembly view's look at what needs repair. */
    /** Set while a mirrored part is drawn: see {@link #createVerticesOfQuad}. */
    static void setMirrored(boolean value) {
        mirrored = value;
    }

    /**
     * The drawn part scale for a part drawn from its mesh on the graphics card ({@link BodyGpuParts}), which no {@code reRender} measures:
     * the scale at the part's root, which is what the re-render's pose comes to once it undoes the body's own scale.
     */
    static void notePartScale(PoseStack poseStack) {
        if (!hologram) {
            drawnPartScale = matrixScale(poseStack);
        }
    }

    /** Whether a mirrored part is being drawn now. */
    static boolean mirrored() {
        return mirrored;
    }

    public static void setShowWear(boolean show) {
        showWear = show;
    }

    static boolean showWear() {
        return showWear;
    }

    static boolean isGhost(String socket) {
        return hologram || previewView != null && ghostMount == null && socket.equals(ghostSocket);
    }

    static boolean isGhost(BodyData.Mount mount) {
        return hologram || previewView != null && mount.equals(ghostMount);
    }

    /**
     * Draws an entity's body as a hologram of about {@code size} blocks, centred on the pose: see-through, upright, whatever
     * way the entity faces. Used by the Holo Projector.
     */
    public static void drawHologram(LivingEntity entity, float size, float alpha, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        float fit = size / (2f * BodyBounds.radius(Bodies.view(entity)) * entity.getScale());
        pose.pushPose();
        pose.scale(fit, fit, fit);
        pose.translate(0f, -entity.getBbHeight() / 2f, 0f);
        hologram = true;
        try {
            // The wash goes first, under the paint: see HoloRenderTypes.WASH.
            hologramColor = HoloStyle.argb(HoloStyle.CYAN, HoloStyle.WASH_ALPHA * alpha);
            hologramWash = true;
            get().render(entity, 0f, partialTick, pose, buffers, LightTexture.FULL_BRIGHT);
            hologramWash = false;
            hologramColor = HoloStyle.argb(HoloStyle.MODEL_TINT, alpha);
            get().render(entity, 0f, partialTick, pose, buffers, LightTexture.FULL_BRIGHT);
        } finally {
            hologram = false;
            hologramWash = false;
            pose.popPose();
        }
    }

    @Override
    public RenderType getRenderType(BodyAnimatable animatable, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return hologram ? hologramType(texture) : super.getRenderType(animatable, texture, buffers, partialTick);
    }

    @Override
    public Color getRenderColor(BodyAnimatable animatable, float partialTick, int packedLight) {
        if (hologram) {
            return new Color(hologramColor);
        }
        Frame current = frame;
        // Only a whole model with no paint layer: a layer has the colour in the texture, a composed body its casing and accent by section.
        int wash = current == null ? Cosmetics.NO_TINT : current.drawn().wash(current.cosmetics().tint());
        if (wash != Cosmetics.NO_TINT) {
            return new Color(0xFF000000 | wash);
        }
        return super.getRenderColor(animatable, partialTick, packedLight);
    }

    /** The see-through look of a part in a preview or a hologram. */
    static RenderType ghostType(ResourceLocation texture) {
        return hologram ? hologramType(texture) : RenderType.entityTranslucent(texture);
    }

    /** How a ghost part is coloured when {@code preview} is what an assembly preview would use. */
    static int ghostColor(int preview) {
        return hologram ? hologramColor : preview;
    }

    private static RenderType hologramType(ResourceLocation texture) {
        return hologramWash ? HoloRenderTypes.WASH : RenderType.entityTranslucentEmissive(texture, false);
    }

    /** Spreads the body's sections apart for the draws until this is set back to 0. */
    /** Whether a screen is posing the body itself, so it is drawn as the screen says and not at its heading in the world. */
    public static void setPosed(boolean on) {
        posed = on;
    }

    /** Whether a screen is posing the body now ({@link #setPosed}). */
    public static boolean posed() {
        return posed;
    }

    /** Whether the bodies drawn on a screen until this is set back have their modules moving. */
    public static void setModulesMoveOnScreen(boolean on) {
        modulesMoveOnScreen = on;
    }

    /** The time the modules of the body now being drawn move by ({@link ModuleIdle}), in ticks, or below 0 while they stand still. */
    static double moduleTicks() {
        return moduleTicks;
    }

    /**
     * The modules stand at rest in a hologram, held for a picture, on a screen that shows the body small and on a body far away; on one without
     * power they stop where they are.
     */
    private static double moduleTicks(LivingEntity entity, float partialTick) {
        if (hologram || still || heldPose != null) {
            return -1.0;
        }
        Minecraft mc = Minecraft.getInstance();
        float partial = partialTick;
        if (BodyGpuParts.inLevel()) {
            if (!ModuleIdle.near(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position()), entity.getScale())) {
                return -1.0;
            }
        } else if (modulesMoveOnScreen) {
            // A screen draws its entities at a whole tick, which would step.
            partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        } else {
            return -1.0;
        }
        return MODULE_CLOCK.at(entity, BodyAnimatable.INSTANCE.tick(entity) + (double) partial, !BodyAnimatable.lowPower(entity));
    }

    public static void setExplode(float amount) {
        explode = amount;
    }

    /** Holds every body on the first frame of its idle animation until it is let go ({@code /vrphoto still}, for a picture that is the same every time). */
    public static void setStill(boolean on) {
        still = on;
    }

    /** Holds every body at one moment of an animation ({@code /vrphoto pose}), or with null lets them go. It wins over {@link #setStill}. */
    public static void setPose(@Nullable HeldPose pose) {
        heldPose = pose;
    }

    @Nullable
    static HeldPose heldPose() {
        return heldPose;
    }

    /** Whether bodies hold still now, on their idle's first frame: for a picture, or spread apart. */
    static boolean holdsStill() {
        return still || explode > 0f;
    }

    /**
     * Finds each socket's bone and how far it moves. A bone sits inside its parent's, so it moves only by the step from the nearest
     * socket bone above it; top-level ones move from the middle of all the sockets.
     */
    private void measureSpread(BakedGeoModel model, BodyView view, @Nullable BodyRigSpec spec) {
        spread.clear();
        Map<String, GeoBone> bones = new HashMap<>();
        if (spec != null) {
            spec.sockets().values().stream().filter(list -> !list.isEmpty()).map(list -> list.get(0))
                    .forEach(name -> BoneIndex.bone(model, name).ifPresent(bone -> bones.put(name, bone)));
        } else {
            view.chassis().sockets().stream().filter(socket -> !socket.id().equals(view.chassis().coreSocket()))
                    .forEach(socket -> BoneIndex.bone(model, BodyLook.socketBone(socket.id())).ifPresent(bone -> bones.put(bone.getName(), bone)));
        }
        if (bones.isEmpty()) {
            return;
        }
        float[] middle = new float[3];
        for (GeoBone bone : bones.values()) {
            middle[0] += bone.getPivotX() / bones.size();
            middle[1] += bone.getPivotY() / bones.size();
            middle[2] += bone.getPivotZ() / bones.size();
        }
        for (GeoBone bone : bones.values()) {
            float[] anchor = middle;
            for (GeoBone up = bone.getParent(); up != null; up = up.getParent()) {
                if (bones.containsKey(up.getName())) {
                    anchor = new float[] {up.getPivotX(), up.getPivotY(), up.getPivotZ()};
                    break;
                }
            }
            float[] step = com.voidreclaimer.body.assembly.AssemblyCamera.spread(
                    new float[] {bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()}, anchor, EXPLODE_SPREAD);
            spread.put(bone.getName(), new org.joml.Vector3f(step[0] / 16f, step[1] / 16f, step[2] / 16f));
        }
    }

    @Override
    public void renderRecursively(PoseStack poseStack, BodyAnimatable animatable, GeoBone bone, net.minecraft.client.renderer.RenderType renderType,
                                  MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int packedLight, int packedOverlay, int colour) {
        org.joml.Vector3f step = !isReRender && explode > 0f ? spread.get(bone.getName()) : null;
        if (step == null) {
            super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(step.x * explode, step.y * explode, step.z * explode);
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        poseStack.popPose();
    }

    /** The scale the last body was really drawn at, from its render matrix: the body's own times its rig's. Photo mode's debug layer shows it. */
    public static float drawnBodyScale() {
        return drawnBodyScale;
    }

    /** The same for the last part drawn into a body. */
    public static float drawnPartScale() {
        return drawnPartScale;
    }

    @Override
    public void render(LivingEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        long started = FrameCost.start();
        renderTimed(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        FrameCost.end(FrameCost.BODY, started);
    }

    private void renderTimed(LivingEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        BodyView view = previewView != null && entity == Minecraft.getInstance().player ? previewView : Bodies.view(entity);
        BodyRigs.Rig drawn = BodyRigs.of(view);
        BodyRigSpec spec = drawn.spec();
        BakedGeoModel rigModel = GeckoLibCache.getBakedModels().get(drawn.model());
        if (rigModel == null) {
            return;
        }
        Cosmetics cosmetics = view.data().cosmetics();
        Map<String, BodyData.Mount> rigMountBones = new HashMap<>();
        Set<BodyData.Mount> inRig = new HashSet<>();
        for (BodyData.Mount mount : spec != null ? List.<BodyData.Mount>of() : view.mounts()) {
            String boneName = BodyLook.rigMountBone(view.data().coreSocket(), mount);
            if (BoneIndex.bone(rigModel, boneName).isPresent()) {
                rigMountBones.put(boneName, mount);
                inRig.add(mount);
            }
        }
        Map<String, List<PlacedMount>> specMounts = new HashMap<>();
        if (spec != null) {
            for (BodyData.Mount mount : view.mounts()) {
                net.minecraft.world.item.ItemStack module = view.data().module(mount);
                boolean trim = mount.kind() == com.voidreclaimer.api.body.ModuleKind.COSMETIC && !module.has(com.voidreclaimer.registry.ModDataComponents.LIGHT_PATTERN.get());
                BodyRigSpec.Mount place = spec.place(BodyLook.rigMountBone(view.data().coreSocket(), mount),
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(module.getItem()), trim);
                if (place != null && !module.isEmpty() && BoneIndex.bone(rigModel, place.bone()).isPresent()) {
                    specMounts.computeIfAbsent(place.bone(), bone -> new java.util.ArrayList<>()).add(new PlacedMount(mount, place));
                }
            }
        }
        ResourceLocation texture = spec != null ? BodyTextures.INSTANCE.coloured(spec, cosmetics.tint())
                : BodyTextures.INSTANCE.painted(drawn.id(), entity.registryAccess(), cosmetics.casing(view.data().coreSocket()));
        frame = new Frame(view, drawn, texture, rigMountBones, inRig, specMounts, com.voidreclaimer.body.BodyLights.of(view.data()),
                entity.getData(com.voidreclaimer.registry.ModAttachments.UPLINK_LAMP));
        if (explode > 0f) {
            measureSpread(rigModel, view, spec);
        }
        moduleTicks = moduleTicks(entity, partialTick);
        try {
            if (spec != null) {
                hideEmptySockets(rigModel, view, spec);
            } else {
                hideFilledCaps(rigModel, view);
            }
            boolean probed = entity == Minecraft.getInstance().player && !hologram;
            boolean probedOther = !probed && !hologram && entity instanceof net.minecraft.world.entity.player.Player && BoneProbe.beginOther(entity.getId());
            org.joml.Vector3f drawnAt = probedOther ? poseStack.last().pose().transformPosition(new org.joml.Vector3f()) : null;
            if (probed) {
                BoneProbe.begin();
            }
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource,
                    BodyLight.atLeast(packedLight, com.voidreclaimer.ClientConfig.BODY_MIN_LIGHT.get()));
            if (probed) {
                BoneProbe.end();
            } else if (probedOther) {
                BoneProbe.endOther(entity.getId(), drawnAt);
            }
        } finally {
            moduleTicks = -1.0;
            frame = null;
        }
    }

    /** GeckoLib labels every living entity with its type: a body lying empty shows no name. */
    @Override
    public boolean shouldShowName(LivingEntity entity) {
        return !(entity instanceof com.voidreclaimer.link.BodyHost) && super.shouldShowName(entity);
    }

    /** A whole-model rig shows a limb only when the section of its socket is installed, and a hatch only when none is; a bone's children go with it. */
    private static void hideEmptySockets(BakedGeoModel rigModel, BodyView view, BodyRigSpec spec) {
        spec.sockets().forEach((socket, bones) -> {
            boolean empty = view.data().section(socket).isEmpty();
            for (String name : bones) {
                BoneIndex.bone(rigModel, name).ifPresent(bone -> {
                    bone.setHidden(empty);
                    bone.setChildrenHidden(empty);
                });
            }
        });
        spec.socketParts().forEach((socket, bones) -> {
            boolean empty = view.data().section(socket).isEmpty();
            for (String name : bones) {
                BoneIndex.bone(rigModel, name).ifPresent(bone -> BodyLook.hideAlone(bone, empty));
            }
        });
        spec.whenEmpty().forEach((socket, bones) -> {
            boolean filled = !view.data().section(socket).isEmpty();
            for (String name : bones) {
                BoneIndex.bone(rigModel, name).ifPresent(bone -> {
                    bone.setHidden(filled);
                    bone.setChildrenHidden(filled);
                });
            }
        });
    }

    /** Cap bones plug sockets that have no section; hide the ones whose socket is filled. */
    private static void hideFilledCaps(BakedGeoModel rigModel, BodyView view) {
        Chassis chassis = view.chassis();
        for (Socket socket : chassis.sockets()) {
            boolean filled = !view.data().section(socket.id()).isEmpty();
            BoneIndex.bone(rigModel, "cap_" + socket.id()).ifPresent(bone -> bone.setHidden(filled));
            BoneIndex.bone(rigModel, BodyLook.socketBone(socket.id())).ifPresent(bone -> {
                for (GeoBone child : bone.getChildBones()) {
                    if (BodyLook.isCap(child.getName())) {
                        child.setHidden(filled);
                    }
                }
            });
        }
    }

    /** Fly facing where the player looks (nose up and down for drones and ships); the upright Mech only turns. */
    @Override
    protected void applyRotations(BodyAnimatable animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        if (reRendering) {
            // GeoReplacedEntityRenderer applies the entity's scale and turn on every pass, re-renders included, but a part drawn at a
            // bone is already in the body's space: undo the scale and skip the turn, or parts come out scale cubed and spinning.
            poseStack.scale(1f / nativeScale, 1f / nativeScale, 1f / nativeScale);
            if (!hologram) {
                drawnPartScale = matrixScale(poseStack);
            }
            return;
        }
        LivingEntity entity = getCurrentEntity();
        if (hologram) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180f + (frame == null || frame.spec() == null ? 0f : frame.spec().yaw())));
            scaleRig(poseStack);
            return;
        }
        Frame current = frame;
        BodyRigSpec spec = current == null ? null : current.spec();
        boolean pitches = current == null || current.drawn().pitches();
        // A heavy body in flight points at its heading, which follows the view as its weight lets it: a flyer, and an upright Colossus
        // too, which turns its yaw only and stays upright (Colossus PR 4).
        com.voidreclaimer.body.BodyHeading heading = !posed && entity instanceof net.minecraft.world.entity.player.Player player ? com.voidreclaimer.body.BodyTurning.at(player, partialTick) : null;
        // A body walking in a ship's frame was turned by the whole frame ({@code HeldClient.push}): it faces its look in that frame.
        com.voidreclaimer.space.hold.FrameLook.Angles held = posed ? null : com.voidreclaimer.client.hold.HeldClient.localLook(entity, partialTick);
        float yaw = held != null ? held.yaw() : BodyLook.facingYaw(pitches, heading != null, heading == null ? 0f : heading.yaw(),
                entity.getViewYRot(partialTick), Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot));
        float pitch = held != null ? (pitches ? held.pitch() : 0f) : !pitches ? 0f : heading != null ? heading.pitch() : entity.getViewXRot(partialTick);
        // The player's own body rolls with its flight roll (Q/E and the free mouse turn), as its camera does, a big one as its heading
        // follows; another's body as the server heard it, its heading's roll while a big one lags its view, else its view's roll (a small
        // body's too, which once never rolled on another's screen). One that stands upright doesn't.
        float roll = !pitches || posed || held != null ? 0f
                : entity instanceof net.minecraft.client.player.LocalPlayer local ? flightRoll(local, partialTick, heading)
                : heading != null ? heading.roll()
                : entity instanceof net.minecraft.world.entity.player.Player other ? com.voidreclaimer.body.BodyTurning.heardRoll(other) : 0f;
        poseStack.mulPose(BodyLook.turn(yaw, pitch, roll, spec == null ? 0f : spec.yaw()));
        BodyRigSpec.Lean lean = spec == null ? BodyRigSpec.Lean.NONE : spec.lean();
        // The lean reads the motion in the world against the world's yaw, so a body walking in a frame doesn't lean, nor one in a moving ship's seat.
        if (!lean.isNone() && held == null && !BodyAnimatable.seated(entity)) {
            applyLean(poseStack, entity, lean, yaw, partialTick, nativeScale);
        }
        scaleRig(poseStack);
        drawnBodyScale = matrixScale(poseStack);
    }

    /** The rig's own scale, last: the lean's pivot is the body's, and all that is drawn on the rig after this goes along. */
    private static void scaleRig(PoseStack poseStack) {
        float scale = frame == null ? 1f : frame.drawn().scale();
        poseStack.scale(scale, scale, scale);
    }

    /**
     * One cube, as GeckoLib draws it, but its turn about its pivot made only on the axes it is turned on (the idea row
     * n1210o-idea-cube-rotation-skip, the owner's Build it): most of a body's cubes are not turned, and a turn by zero is an exact
     * identity, so leaving it out gives every vertex to the bit while sparing three quaternions and six matrix products a cube. The pivot's
     * moves stay, as their rounding is part of where the vertices fall ({@link CubeTurn}).
     */
    @Override
    public void renderCube(PoseStack poseStack, GeoCube cube, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        RenderUtil.translateToPivotPoint(poseStack, cube);
        CubeTurn.turn(poseStack, cube.rotation());
        RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
        org.joml.Matrix3f normals = poseStack.last().normal();
        Matrix4f pose = new Matrix4f(poseStack.last().pose());
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            Vector3f normal = normals.transform(new Vector3f(quad.normal()));
            RenderUtil.fixInvertedFlatCube(cube, normal);
            createVerticesOfQuad(quad, pose, normal, buffer, packedLight, packedOverlay, colour);
        }
    }

    /** A mirror turns every face inside out, and a pass that culls, like the accent's, would drop them all: the corners go the other way round. */
    @Override
    public void createVerticesOfQuad(GeoQuad quad, Matrix4f poseState, Vector3f normal, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (!mirrored) {
            super.createVerticesOfQuad(quad, poseState, normal, buffer, packedLight, packedOverlay, colour);
            return;
        }
        GeoVertex[] vertices = quad.vertices();
        for (int i = vertices.length - 1; i >= 0; i--) {
            GeoVertex vertex = vertices[i];
            Vector3f position = vertex.position();
            Vector4f placed = poseState.transform(new Vector4f(position.x(), position.y(), position.z(), 1f));
            buffer.addVertex(placed.x(), placed.y(), placed.z(), colour, vertex.texU(), vertex.texV(), packedOverlay, packedLight, normal.x(), normal.y(), normal.z());
        }
    }

    private static float matrixScale(PoseStack poseStack) {
        return poseStack.last().pose().getScale(new org.joml.Vector3f()).y();
    }

    private static final BodyLean.State LEAN = new BodyLean.State();

    /** The local player's model roll as last drawn, and when: off thrusters it eases upright from there, as the camera does. */
    private static float drawnRoll;
    private static long drawnRollNanos;

    /**
     * The roll to draw the local player's body with: on thrusters or adrift its big body's heading's roll, else its flight roll
     * ({@code ClientFlightRoll.roll}), and off them the last
     * one drawn eased upright at the camera's rate ({@code RollSettle.ease}), so landing doesn't snap the model. One not drawn for half a
     * second (first person) starts again from its roll now.
     */
    private static float flightRoll(net.minecraft.client.player.LocalPlayer player, float partialTick, com.voidreclaimer.body.BodyHeading heading) {
        long now = System.nanoTime();
        boolean flying = com.voidreclaimer.flight.ThrusterFlight.keepsAttitude(player);
        float target = !flying ? 0f : heading != null ? heading.roll() : com.voidreclaimer.client.input.ClientFlightRoll.roll(player, partialTick);
        double seconds = (now - drawnRollNanos) / 1.0e9;
        float roll = flying || seconds > 0.5 ? target : com.voidreclaimer.client.camera.RollSettle.ease(drawnRoll, seconds);
        drawnRoll = roll;
        drawnRollNanos = now;
        return roll;
    }

    /** Leans the model into its motion about the middle of the body (the rig's front is local +Z after the turn above). */
    private static void applyLean(PoseStack poseStack, LivingEntity entity, BodyRigSpec.Lean lean, float yaw, float partialTick, float scale) {
        double dx = entity.getX() - entity.xo;
        double dz = entity.getZ() - entity.zo;
        LEAN.update(entity.getId(), entity.tickCount, BodyLook.forward(dx, dz, yaw), BodyLook.lateral(dx, dz, yaw), lean);
        BodyLean.Angles angles = LEAN.at(entity.getId(), partialTick);
        float pivot = entity.getBbHeight() * 0.5f / scale;
        poseStack.translate(0.0, pivot, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(angles.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(angles.roll()));
        poseStack.translate(0.0, -pivot, 0.0);
    }

    /**
     * The way a body's model faces, in degrees of yaw: its heading for bodies that pitch with the view; for an upright one its heading
     * while it turns with its weight in flight (a Colossus), else the body's own turn.
     */
    public static float facing(LivingEntity entity) {
        if (BodyRigs.of(Bodies.view(entity)).pitches()) {
            return entity instanceof net.minecraft.world.entity.player.Player player ? com.voidreclaimer.body.BodyTurning.of(player).yaw() : entity.getYRot();
        }
        com.voidreclaimer.body.BodyHeading heading = entity instanceof net.minecraft.world.entity.player.Player player ? com.voidreclaimer.body.BodyTurning.at(player, 1f) : null;
        return BodyLook.facingYaw(false, heading != null, heading == null ? 0f : heading.yaw(), entity.getYRot(), entity.yBodyRot);
    }

    @Override
    public void preRender(PoseStack poseStack, BodyAnimatable animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                          com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight,
                          int packedOverlay, int colour) {
        reRendering = isReRender;
        if (!isReRender && frame != null) {
            // Where the rig's origin stands above the feet, in the world's blocks: the body's scale and the rig's come after.
            double drop = BodyLook.seatDrop(getCurrentEntity() instanceof LivingEntity sitter && BodyAnimatable.inUplinkSeat(sitter),
                    frame.spec() != null && frame.spec().animation(BodyLook.SEATED) != null, getCurrentEntity().getScale());
            poseStack.translate(0.0, frame.drawn().originHeight(getCurrentEntity().getBbHeight(), getCurrentEntity().getScale()) - drop, 0.0);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }

    /**
     * GeckoLib 4.9's replaced renderer draws the entity's name twice, here inside the model's pose and again in {@code renderFinal}
     * outside it, so another player's name stood doubled over their body in multiplayer. The one in {@code renderFinal}, at vanilla's
     * height, is kept: this is all GeckoLib's postRender did.
     */
    @Override
    public void postRender(PoseStack poseStack, BodyAnimatable animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                           com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight,
                           int packedOverlay, int colour) {
    }

    /** Sections currently installed, for tests and layers. */
    static List<String> filledSockets(BodyView view) {
        return view.chassis().sockets().stream().map(Socket::id).filter(id -> !view.data().section(id).isEmpty()).toList();
    }
}
