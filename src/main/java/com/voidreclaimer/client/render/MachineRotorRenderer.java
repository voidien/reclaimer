package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A machine's shaft, the one part of it that turns: it stands a little proud of both end faces, so the block itself can stay a plain cube. Its
 * model runs north to south, which is what {@code partialFacing} expects. Under Flywheel {@link MachineRotorVisual} draws it instead and Flywheel
 * never calls this; this draws it where Flywheel does not (its backend off, a Ponder scene).
 */
public class MachineRotorRenderer<T extends KineticBlockEntity> extends KineticBlockEntityRenderer<T> {
    public static final PartialModel ROTOR = PartialModel.of(VoidReclaimer.id("block/machine_rotor"));

    public MachineRotorRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    /** Touches {@link #ROTOR} before models bake: Flywheel only bakes the partial models it has heard of by then. */
    public static void init() {}

    @Override
    protected void renderSafe(T machine, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(machine, partialTicks, poseStack, buffers, light, overlay);
        FrameCost.end(FrameCost.MACHINE_ROTOR, started);
    }

    private void renderTimed(T machine, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        // Not super, which draws nothing wherever Flywheel could: Flywheel only skips this where its visual draws the rotor instead.
        renderRotatingBuffer(machine, getRotatedModel(machine, machine.getBlockState()), poseStack, buffers.getBuffer(RenderType.cutout()), MachineRotorLight.of(machine));
    }

    @Override
    protected SuperByteBuffer getRotatedModel(T machine, BlockState state) {
        return CachedBuffers.partialFacing(ROTOR, state, Direction.fromAxisAndDirection(state.getValue(RotatedPillarKineticBlock.AXIS), Direction.AxisDirection.POSITIVE));
    }
}
