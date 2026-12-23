package com.voidreclaimer.earth;

import com.voidreclaimer.station.StationMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * How a crossing lays a ship's blocks down again: the block that was at {@code was} is at {@code now}, and the rest lie round it turned by
 * {@code quarterTurns} ({@link StationMath#rotateY}). It gives what goes with the blocks, a drone's links and the spots of what stood
 * aboard, their new places. {@code now} is in the arrived ship's plot, or in the world for the spots by which the blocks were set down.
 */
public record Relaid(BlockPos was, BlockPos now, int quarterTurns) {
    /** Where the block that was at {@code pos} lies. */
    public BlockPos block(BlockPos pos) {
        return now.offset(StationMath.rotateY(pos.subtract(was), quarterTurns));
    }

    /** This laying down and then {@code next}: how the first blocks lie after both. */
    public Relaid then(Relaid next) {
        return new Relaid(was, next.block(now), (quarterTurns + next.quarterTurns) & 3);
    }

    /** The other way: where the block that lies at a place now was before. */
    public Relaid back() {
        return new Relaid(now, was, -quarterTurns & 3);
    }

    /** Where a point by the old blocks, {@code at} in their coordinates, lies by the new ones. */
    public Vec3 point(Vec3 at) {
        return Vec3.atLowerCornerOf(now).add(StationMath.rotatePoint(at.subtract(Vec3.atLowerCornerOf(was)), quarterTurns));
    }

    /** The way {@code way}, a direction in the old blocks' frame, goes in the new ones'. */
    public Vec3 way(Vec3 way) {
        org.joml.Vector3d turned = ShipGate.turn(quarterTurns).transform(new org.joml.Vector3d(way.x, way.y, way.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    /** The face {@code face} of the old blocks is this one now. */
    public Direction face(Direction face) {
        BlockPos turned = StationMath.rotateY(new BlockPos(face.getNormal()), quarterTurns);
        return Direction.fromDelta(turned.getX(), turned.getY(), turned.getZ());
    }
}
