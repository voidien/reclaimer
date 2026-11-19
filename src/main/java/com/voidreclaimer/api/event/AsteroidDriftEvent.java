package com.voidreclaimer.api.event;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A small asteroid is about to be lifted into a ship of its own and set drifting, because a player came near it (the Drifting Asteroids
 * Calls page, 2026-11-19), on the game bus and the server side. Cancel it and the rock stays where it is; it is asked again on a later
 * approach. Change the push or the tumble to send it another way. The rock's blocks are all in {@code #void_reclaimer:drifting_rock}.
 */
public final class AsteroidDriftEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final Vec3 middle;
    private final double radius;
    private final ResourceLocation kind;
    private final List<BlockPos> blocks;
    private Vec3 velocity;
    private Vec3 spin;

    public AsteroidDriftEvent(ServerLevel level, ServerPlayer player, Vec3 middle, double radius, ResourceLocation kind, List<BlockPos> blocks,
            Vec3 velocity, Vec3 spin) {
        this.level = level;
        this.player = player;
        this.middle = middle;
        this.radius = radius;
        this.kind = kind;
        this.blocks = List.copyOf(blocks);
        this.velocity = velocity;
        this.spin = spin;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The player whose approach set it off. */
    public ServerPlayer getPlayer() {
        return player;
    }

    /** The middle of the rock as generated, in the world. */
    public Vec3 getMiddle() {
        return middle;
    }

    /** Its half-width along its longest axis, 3 to 8 blocks for the generator's small rocks. */
    public double getRadius() {
        return radius;
    }

    /** Its dust kind, as the generator chose it. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** The blocks that would lift, in the world. */
    public List<BlockPos> getBlocks() {
        return blocks;
    }

    /** The push it would be given, in blocks a second along the world's axes. */
    public Vec3 getVelocity() {
        return velocity;
    }

    public void setVelocity(Vec3 velocity) {
        this.velocity = velocity;
    }

    /** The tumble it would be given, in radians a second about the world's axes. */
    public Vec3 getSpin() {
        return spin;
    }

    public void setSpin(Vec3 spin) {
        this.spin = spin;
    }
}
