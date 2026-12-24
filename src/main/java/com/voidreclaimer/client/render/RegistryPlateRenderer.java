package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.identity.PlateLayout;
import com.voidreclaimer.ship.identity.RegistryPlateBlock;
import com.voidreclaimer.ship.identity.RegistryPlateBlockEntity;
import com.voidreclaimer.ship.identity.VesselRegister;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A joined Registry Plate's letters, drawn once, by its top left plate, over all of it, and lit: a hull is read by them in the dark. */
public class RegistryPlateRenderer implements BlockEntityRenderer<RegistryPlateBlockEntity> {
    /** How far off a name is still drawn, in blocks. */
    private static final int VIEW_DISTANCE = 192;
    /** How far the letters stand off the plate's sunk field, so they never fight it. */
    private static final float LIFT = 0.008f;
    /** The field's depth in the model, in blocks. */
    private static final float FIELD = 1 / 16f;
    private static final int NAME_COLOUR = 0xFFFFF2D6, NUMBER_COLOUR = 0xFFE3B565;

    public RegistryPlateRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(RegistryPlateBlockEntity plate, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        String name = plate.shownName();
        int number = plate.shownNumber();
        PlateLayout.Size size = name.isEmpty() && number == 0 ? null : size(plate);
        if (size != null) {
            Font font = Minecraft.getInstance().font;
            pose.pushPose();
            // x to a reader's right, y up, z out of the plate; from the top left plate's middle to the whole one's.
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-plate.getBlockState().getValue(RegistryPlateBlock.FACING).toYRot()));
            pose.translate((size.wide() - 1) / 2f, -(size.high() - 1) / 2f, -0.5f + FIELD + LIFT);
            if (!name.isEmpty()) {
                draw(font, name, PlateLayout.name(size, font.width(name), font.lineHeight - 1, number > 0), NAME_COLOUR, pose, buffers);
            }
            if (number > 0) {
                String registry = VesselRegister.registry(number);
                draw(font, registry, PlateLayout.number(size, font.width(registry), font.lineHeight - 1, !name.isEmpty()), NUMBER_COLOUR, pose, buffers);
            }
            pose.popPose();
        }
        FrameCost.end(FrameCost.REGISTRY_PLATE, started);
    }

    private static void draw(Font font, String text, PlateLayout.Line line, int colour, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(0, line.up(), 0);
        pose.scale(line.scale(), -line.scale(), line.scale());
        font.drawInBatch(text, -(font.width(text) - 1) / 2f, -(font.lineHeight - 1) / 2f, colour, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** The joined plate's size when {@code plate} is its top left one, else null. */
    @Nullable
    private static PlateLayout.Size size(RegistryPlateBlockEntity plate) {
        BlockState state = plate.getBlockState();
        Level level = plate.getLevel();
        // The first look costs nothing: most plates of a long name have one to their left.
        if (level == null || state.getValue(RegistryPlateBlock.LEFT)) {
            return null;
        }
        Direction facing = state.getValue(RegistryPlateBlock.FACING);
        Direction right = RegistryPlateBlock.right(facing);
        BlockPos at = plate.getBlockPos();
        return PlateLayout.size((across, down) -> {
            BlockState other = level.getBlockState(at.relative(right, across).below(down));
            return other.is(state.getBlock()) && other.getValue(RegistryPlateBlock.FACING) == facing;
        });
    }

    @Override
    public AABB getRenderBoundingBox(RegistryPlateBlockEntity plate) {
        PlateLayout.Size size = size(plate);
        AABB own = new AABB(plate.getBlockPos());
        if (size == null) {
            return own;
        }
        BlockPos far = plate.getBlockPos().relative(RegistryPlateBlock.right(plate.getBlockState().getValue(RegistryPlateBlock.FACING)), size.wide() - 1)
                .below(size.high() - 1);
        return own.minmax(new AABB(far));
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** Drawn even when its own chunk section is out of view: the letters reach over others. */
    @Override
    public boolean shouldRenderOffScreen(RegistryPlateBlockEntity plate) {
        return true;
    }
}
