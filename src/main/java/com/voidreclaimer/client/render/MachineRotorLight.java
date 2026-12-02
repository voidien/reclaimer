package com.voidreclaimer.client.render;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;

/**
 * The light a machine's rotor is drawn with, by its renderer and by its Flywheel visual alike. The rotor shows outside the block, and inside a
 * solid block there is no light, so it would draw black: it takes the light outside its brighter end instead.
 */
public final class MachineRotorLight {
    private MachineRotorLight() {}

    /** The packed light outside the machine's brighter end. */
    public static int of(KineticBlockEntity machine) {
        Direction.Axis axis = machine.getBlockState().getValue(RotatedPillarKineticBlock.AXIS);
        BlockPos pos = machine.getBlockPos();
        return brighter(LevelRenderer.getLightColor(machine.getLevel(), end(pos, axis, Direction.AxisDirection.POSITIVE)),
                LevelRenderer.getLightColor(machine.getLevel(), end(pos, axis, Direction.AxisDirection.NEGATIVE)));
    }

    /** Two packed lights made one: the more block light of the two and the more sky light, each on its own, as vanilla packs them. */
    public static int brighter(int one, int other) {
        int block = Math.max(one >> 4 & 15, other >> 4 & 15);
        int sky = Math.max(one >> 20 & 15, other >> 20 & 15);
        return block << 4 | sky << 20;
    }

    /** The sections whose light the rotor reads: the machine's own and those of the two blocks off its ends, once each. */
    public static LongSet sections(BlockPos pos, Direction.Axis axis) {
        LongSet sections = new LongOpenHashSet(3);
        sections.add(SectionPos.asLong(pos));
        sections.add(SectionPos.asLong(end(pos, axis, Direction.AxisDirection.POSITIVE)));
        sections.add(SectionPos.asLong(end(pos, axis, Direction.AxisDirection.NEGATIVE)));
        return sections;
    }

    private static BlockPos end(BlockPos pos, Direction.Axis axis, Direction.AxisDirection side) {
        return pos.relative(Direction.fromAxisAndDirection(axis, side));
    }
}
