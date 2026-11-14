package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A black hole's inner band is about to break one of a vessel's blocks, on the game bus and the server side, once for each block: a ship,
 * a station or a rock Sable moves, with a block between the edge and the band's outer side (two edge radii by default, a kind's
 * {@code inner_band}). The nearest the black hole break first, more a second the deeper the vessel lies; a block harder than
 * {@code blackHoles.tearHardness} is asked about only once the band's tears would pay for it, and holds till then. Cancel it and the block stays (an
 * addon's shielded hull, a scripted rescue); it is asked again the next time the band comes to it. The vessel is named by Sable's id for
 * it, so no Sable type is needed.
 */
public final class ShipTornByBlackHoleEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    @Nullable
    private final String name;
    private final BlockPos pos;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;
    private final double depth;

    public ShipTornByBlackHoleEvent(ServerLevel level, UUID ship, @Nullable String name, BlockPos pos, ResourceLocation kind, Vec3 centre, double edge,
            double depth) {
        this.level = level;
        this.ship = ship;
        this.name = name;
        this.pos = pos;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
        this.depth = depth;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The vessel, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The vessel's name, or null for one never named. */
    @Nullable
    public String getName() {
        return name;
    }

    /** The block, in the vessel's own coordinates (its plot), as {@link ShipCrashEvent#getPos()} gives a ship's. */
    public BlockPos getPos() {
        return pos;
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

    /** How deep in the band this block lies: 0 at its outer side, 1 at the edge. */
    public double getDepth() {
        return depth;
    }
}
