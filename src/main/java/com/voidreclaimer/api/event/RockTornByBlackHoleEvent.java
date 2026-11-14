package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A black hole's inner band is about to break a block of the world's own rock, on the game bus and the server side, once for each block:
 * one in {@code #void_reclaimer:torn_by_black_holes} (asteroid rock by default) inside the band's outer side (two edge radii by default, a
 * kind's {@code inner_band}), in a loaded chunk, while a body is within the black hole's reach. The band tries places in it at random, so
 * the rock nearest the black hole breaks the soonest. Cancel it and the block stays (an addon's anchored rock, a scripted rescue); it may
 * be asked again the next time the band comes to it. The block breaks to nothing: no drops.
 */
public final class RockTornByBlackHoleEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;
    private final double depth;

    public RockTornByBlackHoleEvent(ServerLevel level, BlockPos pos, BlockState state, ResourceLocation kind, Vec3 centre, double edge, double depth) {
        this.level = level;
        this.pos = pos.immutable();
        this.state = state;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
        this.depth = depth;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block, in world coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** The block as it is before it breaks. */
    public BlockState getState() {
        return state;
    }

    /** The black hole's kind, an id of the {@code void_reclaimer:black_hole_kind} registry. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** The black hole's middle, in world coordinates. */
    public Vec3 getCentre() {
        return centre;
    }

    /** The edge's radius in blocks, which grows and shrinks with the black hole's mass. */
    public double getEdge() {
        return edge;
    }

    /** How deep in the band this block lies: 0 at its outer side, 1 at the edge and inside it. */
    public double getDepth() {
        return depth;
    }
}
