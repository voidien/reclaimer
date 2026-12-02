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
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A machine's shaft, the one part of it that turns: it stands a little proud of both end faces, so the block itself can stay a plain cube. Its
 * model runs north to south, which is what {@code partialFacing} expects.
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
        // Not super: that leaves the drawing to Flywheel when it can, and a plain renderer draws these few quads as cheaply.
        renderRotatingBuffer(machine, getRotatedModel(machine, machine.getBlockState()), poseStack, buffers.getBuffer(RenderType.cutout()), outsideLight(machine));
    }

    /** The light outside its brighter end: the rotor shows outside the block, and inside a solid block there is none, so it would draw black. */
    static int outsideLight(KineticBlockEntity machine) {
        Direction.Axis axis = machine.getBlockState().getValue(RotatedPillarKineticBlock.AXIS);
        BlockPos pos = machine.getBlockPos();
        int one = LevelRenderer.getLightColor(machine.getLevel(), pos.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)));
        int other = LevelRenderer.getLightColor(machine.getLevel(), pos.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE)));
        return LightTexture.pack(Math.max(LightTexture.block(one), LightTexture.block(other)), Math.max(LightTexture.sky(one), LightTexture.sky(other)));
    }

    @Override
    protected SuperByteBuffer getRotatedModel(T machine, BlockState state) {
        return CachedBuffers.partialFacing(ROTOR, state, Direction.fromAxisAndDirection(state.getValue(RotatedPillarKineticBlock.AXIS), Direction.AxisDirection.POSITIVE));
    }
}
