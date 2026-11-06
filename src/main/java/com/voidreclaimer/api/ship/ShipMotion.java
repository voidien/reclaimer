package com.voidreclaimer.api.ship;

import com.voidreclaimer.ship.motion.ShipHistory;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Each ship's exact recent motion on the server, for addons: its place, turn, centre of mass and speeds after each of the last
 * {@link #KEPT} ticks' physics, as the ship layer keeps them. This stands in for a "moved" event every tick for every ship (the owner's
 * answer of 2026-11-05): read it when you need it. Far from the world's origin Sable keeps a ship's place only in coarse steps, so work
 * speeds out from these, not from places. Ships by Sable's id; read on the server thread.
 */
public final class ShipMotion {
    /** How many ticks back each ship is kept. */
    public static final int KEPT = ShipHistory.KEPT;

    private ShipMotion() {}

    /** {@code ship}'s latest tick, or empty if it isn't in {@code level} or hasn't been sampled yet. */
    public static Optional<ShipSample> latest(ServerLevel level, UUID ship) {
        return ago(level, ship, 0);
    }

    /** {@code ship}'s tick {@code ticksAgo} before its latest, or empty if its history doesn't reach that far. */
    public static Optional<ShipSample> ago(ServerLevel level, UUID ship, int ticksAgo) {
        return Optional.ofNullable(ShipHistory.ago(level, ship, ticksAgo));
    }

    /** All of {@code ship}'s kept ticks, oldest first; empty if it has none. */
    public static List<ShipSample> history(ServerLevel level, UUID ship) {
        return ShipHistory.all(level, ship);
    }

    /** How fast {@code point}, a place in the world on {@code ship}, goes now, in blocks a second; zero before its first tick. */
    public static Vec3 pointVelocity(ServerLevel level, UUID ship, Vec3 point) {
        return ShipHistory.pointVelocity(level, ship, point);
    }

    /** How fast {@code ship}'s speed changed over its last tick, in blocks a second squared; zero without two ticks. */
    public static Vec3 acceleration(ServerLevel level, UUID ship) {
        return ShipHistory.acceleration(level, ship);
    }
}
