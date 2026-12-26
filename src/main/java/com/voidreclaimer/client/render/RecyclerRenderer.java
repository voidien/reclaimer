package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.recycler.RecyclerBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws a {@link com.voidreclaimer.recycler.RecyclerBlock}'s two rollers, turning inwards while it works, and the item that stands between them, going down as it is
 * used up ({@link com.voidreclaimer.recycler.RecyclerMotion}). The rest is in the chunk's mesh. */
public class RecyclerRenderer implements BlockEntityRenderer<RecyclerBlockEntity> {
    private static final int VIEW_DISTANCE = 96;
    private static final PartialModel FRONT = PartialModel.of(VoidReclaimer.id("block/recycler_front_roller"));
    private static final PartialModel BACK = PartialModel.of(VoidReclaimer.id("block/recycler_back_roller"));
    /** The axles' height, and how far each is from the block's middle, as in the model's spec ({@code tools/art/models/specs/block/_recycler.js}). */
    private static final float AXLE = 8.5f / 16f, AXLE_OFF = 2.3f / 16f;
    /** How wide and high a flat thing stands on its edge between the rollers, and where its foot is. */
    private static final float FLAT = 6.5f / 16f, FLAT_FOOT = 9f / 16f;
    /** The same of a block, which lies on top of them. */
    private static final float BLOCK = 4.5f / 16f, BLOCK_FOOT = 10f / 16f;
    /** Less than this of it is not drawn: there is no such thing as an item with no height. */
    private static final float GONE = 0.01f;
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public RecyclerRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
        this.items = context.getItemRenderer();
    }

    /** Touches the models before they bake: Flywheel only bakes the partial models it has heard of by then. */
    public static void init() {}

    @Override
    public void render(RecyclerBlockEntity recycler, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        float turned = recycler.rollersTurned(partialTick);
        roller(recycler, FRONT, 0.5f - AXLE_OFF, turned, pose, buffers, light, overlay);
        roller(recycler, BACK, 0.5f + AXLE_OFF, -turned, pose, buffers, light, overlay);
        ItemStack stack = recycler.inventory().getStackInSlot(0);
        float stands = recycler.itemStands(partialTick);
        if (!stack.isEmpty() && stands > GONE) {
            thing(recycler, stack, stands, pose, buffers, light, overlay);
        }
        FrameCost.end(FrameCost.RECYCLER, started);
    }

    private void roller(RecyclerBlockEntity recycler, PartialModel roller, float z, float degrees, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0f, AXLE, z);
        pose.mulPose(Axis.XP.rotationDegrees(degrees));
        pose.translate(0f, -AXLE, -z);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), recycler.getBlockState(), roller.get(), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, null);
        pose.popPose();
    }

    private void thing(RecyclerBlockEntity recycler, ItemStack stack, float stands, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BakedModel model = items.getModel(stack, recycler.getLevel(), null, 0);
        boolean block = model.isGui3d();
        float size = block ? BLOCK : FLAT;
        pose.pushPose();
        pose.translate(0.5f, (block ? BLOCK_FOOT : FLAT_FOOT) + size * stands / 2f, 0.5f);
        // A block's own display on a frame is half its size.
        float scale = block ? 2f * size : size;
        pose.scale(scale, scale * stands, scale);
        items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
