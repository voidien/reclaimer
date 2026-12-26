package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.machine.press.PoweredPressBlock;
import com.voidreclaimer.machine.press.PoweredPressBlockEntity;
import com.voidreclaimer.machine.press.PressMotion;
import com.voidreclaimer.machine.press.PressRules;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws a {@link PoweredPressBlock}'s ram at its place in the stroke ({@link PressMotion}) and what lies on its four pads: what waits there, and what it made on the
 * empty ones. The rest is in the chunk's mesh. */
public class PoweredPressRenderer implements BlockEntityRenderer<PoweredPressBlockEntity> {
    private static final int VIEW_DISTANCE = 96;
    private static final PartialModel RAM = PartialModel.of(VoidReclaimer.id("block/powered_press_ram"));
    private static final PartialModel RAM_OFF = PartialModel.of(VoidReclaimer.id("block/powered_press_off_ram"));
    /** The pads' tops, and how far each is from the block's middle. */
    private static final float PAD_TOP = 5.05f / 16f, PAD_OFF = 3f / 16f;
    /** How wide a flat thing lies, and how high it is then: an item is a sixteenth as thick as it is wide. */
    private static final float FLAT = 3.4f / 16f, THICK = FLAT / 16f;
    /** How high and wide a block stands there. */
    private static final float BLOCK = 2.8f / 16f;
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public PoweredPressRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
        this.items = context.getItemRenderer();
    }

    /** Touches the models before they bake: Flywheel only bakes the partial models it has heard of by then. */
    public static void init() {}

    @Override
    public void render(PoweredPressBlockEntity press, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        BlockState state = press.getBlockState();
        float down = press.ramDown(partialTick);
        pose.pushPose();
        pose.translate(0, -PressMotion.TRAVEL * down, 0);
        PartialModel ram = state.getValue(PoweredPressBlock.LIT) ? RAM : RAM_OFF;
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), state, ram.get(), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, null);
        pose.popPose();
        int[] lying = press.lying();
        for (int pad = 0; pad < PressRules.PADS; pad++) {
            if (lying[pad] >= 0) {
                thing(press, press.inventory().getStackInSlot(lying[pad]), pad, down, pose, buffers, light, overlay);
            }
        }
        FrameCost.end(FrameCost.POWERED_PRESS, started);
    }

    private void thing(PoweredPressBlockEntity press, ItemStack stack, int pad, float down, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BakedModel model = items.getModel(stack, press.getLevel(), null, 0);
        boolean block = model.isGui3d();
        float full = block ? BLOCK : THICK;
        float height = PressMotion.height(full, down);
        pose.pushPose();
        pose.translate(0.5f + (pad % 2 == 0 ? -PAD_OFF : PAD_OFF), PAD_TOP + 0.001f + height / 2, 0.5f + (pad < 2 ? -PAD_OFF : PAD_OFF));
        pose.scale(1f, height / full, 1f);
        if (block) {
            // A block's own display on a frame is half its size.
            pose.scale(2 * BLOCK, 2 * BLOCK, 2 * BLOCK);
        } else {
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(FLAT, FLAT, FLAT);
            // A frame shows an item's back to the one who hung it: turned round, so its face is up.
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
        items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
