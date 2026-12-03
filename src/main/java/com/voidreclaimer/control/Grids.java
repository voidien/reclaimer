package com.voidreclaimer.control;

import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.ship.Aboard;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Which grid the Control Panel lists for a player: the ship or station it is on or seated at, by the one rule flight's frame uses
 * ({@link Aboard#shipOf}). A player driving a linked shell is at the shell, so the shell's ship is its grid (the owner's answer
 * {@code cp-shell-grid}). A loose rock is no grid ({@code cp-rocks}): a rock the ship holds is listed with the ship's rows instead.
 */
public final class Grids {
    private Grids() {}

    /** A grid: the level it is in and the ship (a station is a ship too) whose blocks it lists. */
    public record GridRef(ServerLevel level, ServerSubLevel ship) {}

    /** The grid {@code player} is on or seated at, or null when it is on none. Loads nothing. */
    @Nullable
    public static GridRef of(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !(Aboard.shipOf(player) instanceof ServerSubLevel ship) || ship.isRemoved()
                || RockJoints.isRock(ship)) {
            return null;
        }
        return new GridRef(level, ship);
    }
}
