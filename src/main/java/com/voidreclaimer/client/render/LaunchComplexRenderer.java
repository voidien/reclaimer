package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Draws the whole launch complex from its controller while it is assembled: the model's pad is centred on its origin,
 * so after GeoBlockRenderer's turn to the controller's facing the model is moved {@link LaunchPad#HALF} blocks forward
 * onto the pad's centre. The complex is far bigger than its block, so it is rendered as a global block entity up to 192
 * blocks away, and its render box covers the whole model: without one NeoForge culls it by the controller's own block, and
 * the complex vanishes whenever that block is off screen (Sodium skips that check, so a dev run never shows it).
 */
public class LaunchComplexRenderer extends GeoBlockRenderer<LaunchControllerBlockEntity> {
    /** How far the model reaches above the pad, in whole blocks: the barrel's top stands about 13.6 blocks up. */
    private static final int MODEL_HEIGHT = 14;

    public LaunchComplexRenderer(BlockEntityRendererProvider.Context context) {
        super(new LaunchComplexModel());
    }

    @Override
    public void render(LaunchControllerBlockEntity controller, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        long started = FrameCost.start();
        renderTimed(controller, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        FrameCost.end(FrameCost.LAUNCH_COMPLEX, started);
    }

    private void renderTimed(LaunchControllerBlockEntity controller, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                             int packedLight, int packedOverlay) {
        if (!controller.assembled()) {
            return;
        }
        super.render(controller, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
    }

    /** After the facing turn the model's -Z points the controller's way, so this moves it onto the pad. */
    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        super.rotateBlock(facing, poseStack);
        poseStack.translate(0, 0, -LaunchPad.HALF);
    }

    @Override
    public boolean shouldRenderOffScreen(LaunchControllerBlockEntity controller) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    /** The pad's centre cell grown to the whole pad, with a block to spare for the model's overhang, and up to the barrel's top. */
    @Override
    public AABB getRenderBoundingBox(LaunchControllerBlockEntity controller) {
        return new AABB(LaunchPad.centre(controller.getBlockPos(), controller.facing()))
                .inflate(LaunchPad.HALF + 1, 0, LaunchPad.HALF + 1)
                .expandTowards(0, MODEL_HEIGHT, 0);
    }
}
