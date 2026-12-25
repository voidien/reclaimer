package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import com.voidreclaimer.shipcam.WallPicture;
import com.voidreclaimer.shipcam.WallScreenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * A joined Video Screen's picture, drawn once, by its bottom-left screen, across the whole joined face, lit as a screen is: its camera's
 * live picture ({@code cam-feeds}, PR 5; {@link CameraFeeds}) over the whole face; with none (over the cap, too far, not drawn yet) its
 * camera's SENSOR picture ({@code cam-stylized}, PR 6), tagged "SENSOR" in its top-left corner; with neither (no feed, the camera not
 * loaded) PR 4's text in the middle: "NO FEED", or the camera it shows. Over any of them, what programs drew on it through the
 * {@code display} global ({@code cam-screen-display}, {@link ScreenSceneRenderer}).
 */
public class VideoScreenRenderer implements BlockEntityRenderer<VideoScreenBlockEntity> {
    /** How far in front of the face the text floats, so it never fights the face's texture. */
    private static final float LIFT = 0.005f;
    /** The text's height as a share of the joined screen's smaller side, and its most width as a share of its width. */
    private static final float TEXT_HIGH = 0.12f, TEXT_WIDE = 0.8f;
    private static final int TEXT_COLOUR = 0xFF7FD8E8;
    /** The SENSOR tag: its height as a share of the joined screen's smaller side, its gap from the corner, its colours. */
    private static final float TAG_HIGH = 0.08f, TAG_MARGIN = 0.04f;
    private static final int TAG_COLOUR = 0xFFFFD070, TAG_BACKGROUND = 0xA0000000;

    public VideoScreenRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(VideoScreenBlockEntity screen, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        if (screen.drawsPicture()) {
            CameraFeeds.seen(screen);
            ResourceLocation picture = CameraFeeds.picture(screen);
            ResourceLocation sensor = picture == null ? CameraFeeds.sensorPicture(screen) : null;
            if (picture != null) {
                drawPicture(screen, picture, true, pose, buffers);
            } else if (sensor != null) {
                drawPicture(screen, sensor, false, pose, buffers);
                drawSensorTag(screen, pose, buffers);
            } else if (screen instanceof WallScreenBlockEntity wall && screen.feed() == CameraRules.NO_ID) {
                if (wall.picture() != WallPicture.OFF) {
                    float[] seen = WallPicture.seen(screen.wide(), screen.high());
                    float u = (1 - seen[0]) / 2, v = (1 - seen[1]) / 2;
                    drawPicture(screen, wall.picture().texture(), u, 1 - v, 1 - u, v, pose, buffers);
                }
            } else {
                draw(screen, pose, buffers);
            }
            ScreenSceneRenderer.draw(screen, pose, buffers);
        }
        FrameCost.end(FrameCost.VIDEO_SCREEN, started);
    }

    /**
     * A picture stretched over the whole joined face, full bright; a framebuffer's rows run bottom up ({@code bottomUp}, the live
     * picture), so its v does too, and a plain texture's (the SENSOR picture) top down.
     */
    private static void drawPicture(VideoScreenBlockEntity screen, ResourceLocation picture, boolean bottomUp, PoseStack pose,
            MultiBufferSource buffers) {
        drawPicture(screen, picture, 0f, bottomUp ? 0f : 1f, 1f, bottomUp ? 1f : 0f, pose, buffers);
    }

    /** The part of {@code picture} from {@code uLeft, vBottom} to {@code uRight, vTop} over the whole joined face, full bright. */
    private static void drawPicture(VideoScreenBlockEntity screen, ResourceLocation picture, float uLeft, float vBottom, float uRight, float vTop, PoseStack pose,
            MultiBufferSource buffers) {
        int wide = screen.wide(), high = screen.high();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(frame(screen.getBlockState()));
        Matrix4f at = pose.last().pose();
        float left = -0.5f, bottom = -0.5f, right = left + wide, top = bottom + high, out = VideoScreenBlock.depth(screen.getBlockState()) + LIFT;
        VertexConsumer quad = buffers.getBuffer(RenderType.text(picture));
        quad.addVertex(at, left, bottom, out).setColor(-1).setUv(uLeft, vBottom).setLight(LightTexture.FULL_BRIGHT);
        quad.addVertex(at, right, bottom, out).setColor(-1).setUv(uRight, vBottom).setLight(LightTexture.FULL_BRIGHT);
        quad.addVertex(at, right, top, out).setColor(-1).setUv(uRight, vTop).setLight(LightTexture.FULL_BRIGHT);
        quad.addVertex(at, left, top, out).setColor(-1).setUv(uLeft, vTop).setLight(LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** "SENSOR" in the joined face's top-left corner, over the SENSOR picture, so a viewer knows it is not the camera's real view. */
    private static void drawSensorTag(VideoScreenBlockEntity screen, PoseStack pose, MultiBufferSource buffers) {
        Font font = Minecraft.getInstance().font;
        Component text = Component.translatable("screen.void_reclaimer.video_screen.sensor");
        int wide = screen.wide(), high = screen.high();
        float scale = Math.min(TAG_HIGH * Math.min(wide, high) / font.lineHeight, TEXT_WIDE * wide / Math.max(1, font.width(text)));
        float margin = TAG_MARGIN * Math.min(wide, high);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(frame(screen.getBlockState()));
        pose.translate(-0.5 + margin, -0.5 + high - margin, VideoScreenBlock.depth(screen.getBlockState()) + 2 * LIFT);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, 0f, 0f, TAG_COLOUR, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, TAG_BACKGROUND,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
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
        pose.translate(-0.5 + wide / 2.0, -0.5 + high / 2.0, VideoScreenBlock.depth(screen.getBlockState()) + LIFT);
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
