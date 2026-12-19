package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBays;
import java.util.Collection;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * A formed Repair Bay shows that it is formed (crash plan PR 11, bay-look): a line just outside its frame's box, with a fainter second
 * line round it as a glow, in the colour of what it does: cyan formed, green holding a vessel, amber crowded, dim let go or with part of
 * its frame not loaded. Drawn from the box the client's copy of each loaded bay was sent ({@link RepairBayBlockEntity#getUpdateTag}), as
 * plain lines after entities: no block changes, so chunk rendering is untouched, and a bay not formed draws nothing. Only bays in view and
 * within {@link #RANGE} blocks are drawn.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RepairBayOutline {
    /** Bays whose box is further than this from the camera draw nothing. */
    static final double RANGE = 192.0;
    /** How far outside the frame's blocks the line runs, so the blocks never hide it. */
    static final double LIFT = 0.03;
    /** The glow's line, further out and fainter. */
    static final double GLOW_LIFT = 0.12;
    static final float GLOW_ALPHA = 0.35f;

    private RepairBayOutline() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.REPAIR_BAY_OUTLINE_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null) {
            return;
        }
        Collection<RepairBayBlockEntity> bays = RepairBays.view(mc.level);
        if (bays.isEmpty()) {
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = null;
        VertexConsumer lines = null;
        for (RepairBayBlockEntity bay : bays) {
            BayShape.Box box = bay.box();
            int colour = colour(bay.status());
            if (box == null || bay.isRemoved() || colour == 0) {
                continue;
            }
            AABB outline = outline(box, LIFT);
            if (distanceSq(outline, eye) > RANGE * RANGE || !event.getFrustum().isVisible(outline)) {
                continue;
            }
            if (lines == null) {
                buffers = mc.renderBuffers().bufferSource();
                lines = buffers.getBuffer(RenderType.lines());
                poses.pushPose();
                poses.translate(-eye.x, -eye.y, -eye.z);
            }
            float r = (colour >> 16 & 0xFF) / 255f;
            float g = (colour >> 8 & 0xFF) / 255f;
            float b = (colour & 0xFF) / 255f;
            LevelRenderer.renderLineBox(poses, lines, outline, r, g, b, 1f);
            LevelRenderer.renderLineBox(poses, lines, outline(box, GLOW_LIFT), r, g, b, GLOW_ALPHA);
        }
        if (lines != null) {
            buffers.endBatch(RenderType.lines());
            poses.popPose();
        }
    }

    /** The box round the frame's blocks, {@code lift} outside them each way. */
    static AABB outline(BayShape.Box box, double lift) {
        return new AABB(box.min().getX() - lift, box.min().getY() - lift, box.min().getZ() - lift, box.max().getX() + 1 + lift,
                box.max().getY() + 1 + lift, box.max().getZ() + 1 + lift);
    }

    /** The outline's colour for what the bay does, or 0 for none: a bay not formed draws nothing. */
    static int colour(@Nullable RepairBayBlockEntity.Status status) {
        if (status == null) {
            return 0;
        }
        return switch (status) {
            case FORMED -> Kit.CYAN;
            case HOLDING, WORKING -> Kit.OK;
            case CROWDED, SHORT -> Kit.CAUTION;
            case LET_GO, DONE, UNLOADED -> Kit.CYAN_DIM;
            case OPEN, TOO_SMALL, TOO_BIG, ON_SHIP -> 0;
        };
    }

    /** The squared distance from {@code eye} to the nearest point of {@code box}: 0 inside it. */
    static double distanceSq(AABB box, Vec3 eye) {
        double dx = Math.max(0, Math.max(box.minX - eye.x, eye.x - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - eye.y, eye.y - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }
}
