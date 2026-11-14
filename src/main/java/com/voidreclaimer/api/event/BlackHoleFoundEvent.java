package com.voidreclaimer.api.event;

import com.voidreclaimer.VoidReclaimer;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A black hole has been found for the first time in its level, and stays known for good (black holes Phase 3, the owner's answers of
 * 2026-11-14): it shows as a HUD mark from then on. On the game bus and the server side, once for each black hole; told only, nothing to
 * change. {@link #getHow()} says how it was found: {@link #REACHED} by a body coming within its pull, {@link #SENSED} by a Gravimeter's
 * full mark, {@link #SURVEYED} by a Survey Probe landing near it, {@link #DECODED} by a log decoded at a Data Monolith, {@link #COMMAND}
 * by the debug command; an addon's own way may use its own id.
 */
public final class BlackHoleFoundEvent extends Event {
    /** A body came within its pull. */
    public static final ResourceLocation REACHED = VoidReclaimer.id("reached");
    /** A Gravimeter came within its full mark's range ({@code blackhole/Gravimeter}). */
    public static final ResourceLocation SENSED = VoidReclaimer.id("sensed");
    /** A Survey Probe landed within its range ({@code blackhole/SurveyProbes}). */
    public static final ResourceLocation SURVEYED = VoidReclaimer.id("surveyed");
    /** {@code /void_reclaimer debug blackhole find}. */
    public static final ResourceLocation COMMAND = VoidReclaimer.id("command");
    /** A log tagged {@code #void_reclaimer:finds_black_hole} was decoded ({@code blackhole/BlackHoleLogs}); no finder. */
    public static final ResourceLocation DECODED = VoidReclaimer.id("decoded");

    private final ServerLevel level;
    private final Vec3 centre;
    private final ResourceLocation kind;
    private final double edge;
    private final ResourceLocation how;
    @Nullable
    private final Entity finder;

    public BlackHoleFoundEvent(ServerLevel level, Vec3 centre, ResourceLocation kind, double edge, ResourceLocation how, @Nullable Entity finder) {
        this.level = level;
        this.centre = centre;
        this.kind = kind;
        this.edge = edge;
        this.how = how;
        this.finder = finder;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Its middle. */
    public Vec3 getCentre() {
        return centre;
    }

    /** Its kind's id, in the {@code void_reclaimer:black_hole_kind} registry. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** Its edge's radius in blocks, as it is now. */
    public double getEdge() {
        return edge;
    }

    /** How it was found: {@link #REACHED}, {@link #SENSED}, {@link #SURVEYED}, {@link #DECODED}, {@link #COMMAND} or another way's id. */
    public ResourceLocation getHow() {
        return how;
    }

    /** Who found it, when someone did: the body that came within its pull, the Gravimeter's player, or the command's player; null otherwise. */
    @Nullable
    public Entity getFinder() {
        return finder;
    }
}
