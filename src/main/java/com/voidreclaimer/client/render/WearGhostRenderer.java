package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.GhostsPayload;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws block wear's ghosts (PR 6b): each place aboard a vessel where a block broke, as a faint box turned with the vessel, while the
 * Nanite Swarm is the tool in hand, so the holes it can put back show where to aim and a wreck is not covered in boxes the rest of the
 * time. The server sends a vessel's ghosts as they change ({@code blockwear/GhostSync}); a place the client sees filled is skipped at once.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class WearGhostRenderer {
    private static final float RED = 0.55f;
    private static final float GREEN = 0.85f;
    private static final float BLUE = 1.0f;
    private static final float ALPHA = 0.22f;
    private static final float INSET = 0.04f;
    private static final Map<UUID, List<BlockPos>> SHOWN = new ConcurrentHashMap<>();
    /** The same places as longs, for a quick look along the Swarm's aim ({@code client/input/GhostAim}). */
    private static final Map<UUID, java.util.Set<Long>> PLACES = new ConcurrentHashMap<>();

    private WearGhostRenderer() {}

    /** Installed as {@link GhostsPayload#clientHandler}: keeps a vessel's ghosts, or forgets them when the list is empty. */
    public static void onGhosts(GhostsPayload payload) {
        if (payload.places().isEmpty()) {
            SHOWN.remove(payload.vessel());
            PLACES.remove(payload.vessel());
        } else {
            SHOWN.put(payload.vessel(), payload.places());
            PLACES.put(payload.vessel(), java.util.Set.copyOf(payload.places().stream().map(BlockPos::asLong).toList()));
        }
    }

    /** What the client keeps now, by vessel (the client checks). */
    public static Map<UUID, List<BlockPos>> shown() {
        return Map.copyOf(SHOWN);
    }

    /** Each vessel's ghost places as longs, as the client keeps them now (read only). */
    public static Map<UUID, java.util.Set<Long>> places() {
        return java.util.Collections.unmodifiableMap(PLACES);
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SHOWN.clear();
        PLACES.clear();
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.WEAR_GHOST_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || SHOWN.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || Modules.activeType(mc.player) != ToolModules.NANITE_SWARM.get()) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer boxes = buffers.getBuffer(RenderType.debugFilledBox());
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean drew = false;
        for (List<BlockPos> places : SHOWN.values()) {
            // The vessel is found by one of its places; one not loaded here, or gone, draws nothing.
            if (places.isEmpty() || !(com.voidreclaimer.ship.Ships.shipAt(mc.level, places.get(0)) instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel ship)) {
                continue;
            }
            var pose = ship.renderPose(partial);
            var turn = new org.joml.Quaternionf().set(pose.orientation());
            for (BlockPos place : places) {
                if (!mc.level.getBlockState(place).isAir()) {
                    continue;
                }
                Vec3 middle = pose.transformPosition(Vec3.atCenterOf(place));
                poseStack.pushPose();
                poseStack.translate(middle.x - cam.x, middle.y - cam.y, middle.z - cam.z);
                poseStack.mulPose(turn);
                float half = 0.5f - INSET;
                LevelRenderer.addChainedFilledBoxVertices(poseStack, boxes, -half, -half, -half, half, half, half, RED, GREEN, BLUE, ALPHA);
                poseStack.popPose();
                drew = true;
            }
        }
        if (drew) {
            buffers.endBatch(RenderType.debugFilledBox());
        }
    }
}
