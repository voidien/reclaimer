package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Asks for one ship's speed limit, on the game bus and the server side: by default config {@code ships.speedLimit} (the owner's 200 blocks
 * a second), and an addon can give a ship its own, a racer's higher or a heavy hauler's lower. Asked when the ship layer first sees the
 * ship and then once a second ({@code ShipSpeedLimit.ASK_TICKS}), not every physics step, so an answer stands until it is asked again.
 * Faster than its limit, a ship is cut back to it after each physics step, its direction and spin kept.
 *
 * <p>With the sweep of fast ships off ({@code ships.sweepFastShips}), no ship goes faster than Sable's physics steps keep safe, whatever
 * the answer. With it on, a limit above the config's is swept like any other, but the sweep's cost grows with how far a ship goes in a step.
 */
public final class ShipSpeedLimitEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    private double limit;

    public ShipSpeedLimitEvent(ServerLevel level, UUID ship, double limit) {
        this.level = level;
        this.ship = ship;
        this.limit = limit;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The ship, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** Its limit, in blocks a second. */
    public double getLimit() {
        return limit;
    }

    /** Gives it {@code limit} blocks a second instead, at least 0: a ship held to 0 doesn't move. */
    public void setLimit(double limit) {
        if (!Double.isNaN(limit)) {
            this.limit = Math.max(0.0, limit);
        }
    }
}
