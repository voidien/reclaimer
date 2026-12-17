package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * A joined Video Screen's placeholder picture (ship cameras PR 4, {@code cam-screen}), drawn once, by its bottom-left screen, across the
 * whole joined face: "NO FEED", or the camera it shows, in the middle, lit as a screen is. PR 5 ({@code cam-feeds}) draws the video here.
 */
public class VideoScreenRenderer implements BlockEntityRenderer<VideoScreenBlockEntity> {
    /** How far in front of the face the text floats, so it never fights the face's texture. */
    private static final float LIFT = 0.005f;
    /** The text's height as a share of the joined screen's smaller side, and its most width as a share of its width. */
    private static final float TEXT_HIGH = 0.12f, TEXT_WIDE = 0.8f;
    private static final int TEXT_COLOUR = 0xFF7FD8E8;

    public VideoScreenRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(VideoScreenBlockEntity screen, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        if (screen.drawsPicture()) {
            draw(screen, pose, buffers);
        }
        FrameCost.end(FrameCost.VIDEO_SCREEN, started);
    }

    private static void draw(VideoScreenBlockEntity screen, PoseStack pose, MultiBufferSource buffers) {
        Font font = Minecraft.getInstance().font;
        Component text = screen.feed() == CameraRules.NO_ID ? Component.translatable("screen.void_reclaimer.video_screen.no_feed")
                : Component.translatable("screen.void_reclaimer.video_screen.camera", screen.feed());
        int wide = screen.wide(), high = screen.high();
        float scale = Math.min(TEXT_HIGH * Math.min(wide, high) / font.lineHeight, TEXT_WIDE * wide / Math.max(1, font.width(text)));
        pose.pushPose();
        // Into the face's own frame: x to a viewer's right, y toward the picture's up edge, z out of the face (a wall, a floor seen from
        // above or a ceiling seen from below alike); then to the middle of the joined face.
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(frame(screen.getBlockState()));
        pose.translate(-0.5 + wide / 2.0, -0.5 + high / 2.0, 0.5 + LIFT);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2f, -font.lineHeight / 2f, TEXT_COLOUR, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** The turn from the block's own axes to the face's frame: its columns are the face's right, up edge and way out. */
    static Quaternionf frame(BlockState state) {
        Direction right = VideoScreenBlock.right(state), up = VideoScreenBlock.up(state), out = VideoScreenBlock.out(state);
        Matrix3f turn = new Matrix3f(right.getStepX(), right.getStepY(), right.getStepZ(), up.getStepX(), up.getStepY(), up.getStepZ(),
                out.getStepX(), out.getStepY(), out.getStepZ());
        return new Quaternionf().setFromNormalized(turn);
    }

    /**
     * Always drawn from the global list, not only from its own chunk section: the bottom-left screen draws the whole joined face, which
     * stays in view when that screen's section is not (a tall screen seen from near its top). Always true, not {@code drawsPicture()}:
     * the global list is fixed when the section compiles, and a cut does not compile it again. {@link #getRenderBoundingBox} still culls.
     */
    @Override
    public boolean shouldRenderOffScreen(VideoScreenBlockEntity screen) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(VideoScreenBlockEntity screen) {
        return screen.pictureBox();
    }
}
