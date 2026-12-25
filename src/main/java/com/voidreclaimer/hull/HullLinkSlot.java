package com.voidreclaimer.hull;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where the two items of a Hull Redstone Link's frequency lie on its plate: the first at its head, the second under it. */
public class HullLinkSlot extends ValueBoxTransform.Dual {
    /** How far each is from the middle of the plate, in blocks. */
    static final double APART = 3 / 16.0;

    public HullLinkSlot(boolean first) {
        super(first);
    }

    /** Where the slot is in the block (0 to 1). */
    static Vec3 at(Direction facing, boolean across, boolean first) {
        double off = first ? APART : -APART;
        return OnFace.turned(facing, new Vec3(across ? 0.5 + off : 0.5, HullLinkBlock.HEIGHT / 16.0 + 0.001, across ? 0.5 : 0.5 + off));
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        return at(state.getValue(FacePieceBlock.FACING), state.getValue(FacePieceBlock.ACROSS), isFirst());
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack pose) {
        Direction facing = state.getValue(FacePieceBlock.FACING);
        boolean flat = facing.getAxis().isVertical();
        TransformStack.of(pose).rotateYDegrees(flat ? 0 : AngleHelper.horizontalAngle(facing) + 180).rotateXDegrees(facing == Direction.UP ? 90 : facing == Direction.DOWN ? 270 : 0);
    }

    @Override
    public float getScale() {
        return 0.4975f;
    }
}
