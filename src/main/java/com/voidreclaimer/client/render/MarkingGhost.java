package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.hull.MarkRing;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingBlockEntity;
import com.voidreclaimer.hull.MarkingItem;
import com.voidreclaimer.hull.NextMarking;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * With a Marking in hand: the picked marking itself, see-through, as a click would paint it where the player aims, turned to meet the lines beside it, and
 * as the whole of the landing circle it would make ({@link NextMarking}). Drawn by {@link PlateShapeGhost}, with its outline.
 */
final class MarkingGhost {
    private static final float ALPHA = 0.65f;
    /** How far it is drawn off what is there, so that it never shares a plane with a marking it would paint over. */
    private static final float OFF = 0.008f;

    /** What the last answer was asked with: worked out once a tick, for a landing circle's looks at 288 places round it. */
    private record Asked(long tick, BlockHitResult hit, Marking picked) {}

    @Nullable
    private static Asked lastAsked;
    @Nullable
    private static NextMarking last;

    private MarkingGhost() {}

    /** Whether a Marking is what a click would use; it is drawn then, if it would go anywhere. */
    static boolean draw(RenderLevelStageEvent event, Minecraft mc, BlockHitResult hit) {
        if (!MarkingItem.held(mc.player)) {
            lastAsked = null;
            return false;
        }
        Asked asked = new Asked(mc.level.getGameTime(), hit, com.voidreclaimer.hull.MarkingChoice.client());
        if (lastAsked == null || asked.tick != lastAsked.tick || asked.picked != lastAsked.picked || !hit.getBlockPos().equals(lastAsked.hit.getBlockPos())
                || hit.getDirection() != lastAsked.hit.getDirection()) {
            lastAsked = asked;
            last = NextMarking.of(mc.player, mc.player.getMainHandItem().isEmpty() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, hit);
        }
        if (last != null) {
            sheet(event, mc, last);
            PlateShapeGhost.outline(event, mc, last.pos(), PlateShapeGhost.strip(last.state().getShape(mc.level, last.pos(), CollisionContext.of(mc.player))));
        }
        return true;
    }

    private static void sheet(RenderLevelStageEvent event, Minecraft mc, NextMarking next) {
        BakedModel model = mc.getBlockRenderer().getBlockModel(next.state());
        Direction facing = next.state().getValue(MarkingBlock.FACING);
        Direction right = MarkingBlock.right(next.state());
        Direction down = MarkingBlock.side(next.state(), 2);
        int dye = next.marking().dyed() ? next.color().getTextureDiffuseColor() : -1;
        float red = (dye >> 16 & 255) / 255f;
        float green = (dye >> 8 & 255) / 255f;
        float blue = (dye & 255) / 255f;
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        PlateShapeGhost.moveTo(poses, event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false), mc, next.pos());
        poses.translate(facing.getStepX() * OFF - 0.5f, facing.getStepY() * OFF - 0.5f, facing.getStepZ() * OFF - 0.5f);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer sheets = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        MarkRing own = next.ring();
        for (int y = 0; y < own.wide(); y++) {
            for (int x = 0; x < own.wide(); x++) {
                BlockPos off = BlockPos.ZERO.relative(right, x - own.across()).relative(down, y - own.down());
                ModelData look = ModelData.builder().with(MarkingBlockEntity.LOOK, new MarkingBlockEntity.Look(next.marking(), new MarkRing(own.wide(), x, y))).build();
                poses.pushPose();
                poses.translate(off.getX(), off.getY(), off.getZ());
                for (BakedQuad quad : model.getQuads(next.state(), null, RandomSource.create(0), look, RenderType.cutout())) {
                    sheets.putBulkData(poses.last(), quad, red, green, blue, ALPHA, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                }
                poses.popPose();
            }
        }
        buffers.endBatch(Sheets.translucentCullBlockSheet());
        poses.popPose();
    }
}
