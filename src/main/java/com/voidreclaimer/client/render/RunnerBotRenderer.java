package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.runner.RunnerRules;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.client.render.body.BodyPartsLayer;
import com.voidreclaimer.client.render.body.BodyRigSpec;
import com.voidreclaimer.client.render.body.BodyRigs;
import com.voidreclaimer.client.render.body.BodyTextures;
import com.voidreclaimer.debug.FrameCost;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The bot of a Runner on its way: a drawing worked out from the synced trip (left at, arrives at, where from and where to), with no entity
 * behind it, so a first-person body sees its own go too. In its cradle it is a part of the pack's model ({@code BodyPartsLayer}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RunnerBotRenderer {
    /** Bots further from the camera than this are not drawn. */
    private static final double RANGE = 128.0;
    /** The fans' turn, in degrees a tick. */
    private static final float SPIN = 47f;
    /** The bot's bones in a Runner's model. */
    private static final String BOT = "bot";
    private static final String CRATE = "crate";
    private static final String[] FANS = {"fan_l", "fan_r"};

    /** A model's bot in still parts, each about its own pivot; a fan's place is from the bot's pivot, in blocks. */
    private record Parts(StillMesh body, StillMesh crate, StillMesh[] fans, float[] fanX, float[] fanY, float[] fanZ) {}

    private static final Map<BakedGeoModel, Optional<Parts>> PARTS = new WeakHashMap<>();

    private RunnerBotRenderer() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        long started = FrameCost.start();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (Player player : mc.level.players()) {
                BodyData body = Bodies.data(player);
                Runners.Fitted fitted = Runners.fitted(body);
                RunnerTrip trip = fitted == null ? null : Runners.trip(fitted.pack());
                if (trip != null && trip.flying() && trip.dimension().equals(mc.level.dimension())) {
                    draw(mc, event, player, fitted, trip);
                }
            }
        }
        FrameCost.end(FrameCost.RUNNER_BOT_STAGE, started);
    }

    private static void draw(Minecraft mc, RenderLevelStageEvent event, Player player, Runners.Fitted fitted, RunnerTrip trip) {
        Vec3 home = Runners.spot(mc.level, trip.home());
        if (home == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + (double) partial;
        Vec3 cradle = cradle(player, partial);
        boolean out = trip.leg() == RunnerTrip.Leg.OUT;
        Vec3 from = out ? cradle : home;
        Vec3 to = out ? home : cradle;
        Vec3 at = RunnerRules.at(from, to, RunnerRules.along(trip.left(), trip.arrives(), now));
        Vec3 eye = event.getCamera().getPosition();
        if (at.distanceToSqr(eye) > RANGE * RANGE) {
            return;
        }
        BodyRigSpec.Mount place = place(player, fitted.socket());
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(fitted.pack().getItem());
        String name = place == null ? id.getPath() : BodyPartsLayer.sectionModel(id.getPath(), place);
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(VoidReclaimer.id("geo/section/" + name + ".geo.json"));
        Parts parts = model == null ? null : PARTS.computeIfAbsent(model, RunnerBotRenderer::parts).orElse(null);
        if (parts == null) {
            return;
        }
        float scale = (place == null ? 1f : place.scale()) * player.getScale();
        var cosmetics = Bodies.data(player).cosmetics();
        ResourceLocation texture = BodyTextures.INSTANCE.painted(VoidReclaimer.id(name), mc.level.registryAccess(), cosmetics.casing(fitted.socket()));
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
        poses.mulPose(Axis.YP.rotation((float) Mth.atan2(to.x - from.x, to.z - from.z)));
        poses.scale(scale, scale, scale);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float spin = (float) (now * SPIN % 360.0);
        RenderType base = RenderType.entityCutoutNoCull(texture);
        parts(poses, parts, trip.loaded(), spin, buffers, base, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), -1);
        buffers.endBatch(base);
        RenderType glow = RenderType.eyes(BodyTextures.accent(name));
        parts(poses, parts, trip.loaded(), spin, buffers, glow, LightTexture.FULL_BRIGHT, 0xFF000000 | cosmetics.accent(fitted.socket()));
        buffers.endBatch(glow);
        poses.popPose();
    }

    private static void parts(PoseStack poses, Parts parts, boolean loaded, float spin, MultiBufferSource buffers, RenderType type, int light, int colour) {
        var into = buffers.getBuffer(type);
        parts.body.draw(poses.last(), into, light, colour);
        if (loaded) {
            parts.crate.draw(poses.last(), into, light, colour);
        }
        for (int fan = 0; fan < parts.fans.length; fan++) {
            poses.pushPose();
            poses.translate(parts.fanX[fan], parts.fanY[fan], parts.fanZ[fan]);
            poses.mulPose(Axis.YP.rotationDegrees(fan == 0 ? spin : -spin));
            parts.fans[fan].draw(poses.last(), into, light, colour);
            poses.popPose();
        }
    }

    /** The body's back, between its shoulders: where the cradle holds the bot, near enough for one that has just left it. */
    private static Vec3 cradle(Player player, float partial) {
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        double back = 0.55 * player.getBbWidth() + 0.1 * player.getScale();
        return player.getPosition(partial).add(Mth.sin(yaw) * back, player.getBbHeight() * 0.62, -Mth.cos(yaw) * back);
    }

    /** Where the rig {@code player} is drawn with has the pack, or null on a rig that says nothing of it. */
    @Nullable
    private static BodyRigSpec.Mount place(Player player, String socket) {
        BodyRigSpec spec = BodyRigs.of(Bodies.view(player)).spec();
        return spec == null ? null : spec.sectionPlaces().get(socket);
    }

    private static Optional<Parts> parts(BakedGeoModel model) {
        GeoBone bot = model.getBone(BOT).orElse(null);
        GeoBone crate = model.getBone(CRATE).orElse(null);
        if (bot == null || crate == null) {
            return Optional.empty();
        }
        float x = bot.getPivotX() / 16f;
        float y = bot.getPivotY() / 16f;
        float z = bot.getPivotZ() / 16f;
        StillMesh[] fans = new StillMesh[FANS.length];
        float[] fanX = new float[FANS.length];
        float[] fanY = new float[FANS.length];
        float[] fanZ = new float[FANS.length];
        for (int i = 0; i < FANS.length; i++) {
            GeoBone fan = model.getBone(FANS[i]).orElse(null);
            if (fan == null) {
                return Optional.empty();
            }
            fans[i] = StillMesh.of(fan, Set.of(), fan.getPivotX() / 16f, fan.getPivotY() / 16f, fan.getPivotZ() / 16f);
            fanX[i] = fan.getPivotX() / 16f - x;
            fanY[i] = fan.getPivotY() / 16f - y;
            fanZ[i] = fan.getPivotZ() / 16f - z;
        }
        return Optional.of(new Parts(StillMesh.of(bot, Set.of(FANS[0], FANS[1], CRATE), x, y, z), StillMesh.of(crate, Set.of(), x, y, z), fans, fanX, fanY, fanZ));
    }
}
