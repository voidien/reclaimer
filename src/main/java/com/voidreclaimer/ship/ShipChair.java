package com.voidreclaimer.ship;

import net.minecraft.world.entity.player.Player;

/** A block entity with a {@link HelmSeat}: the Helm, or a Crew Station. Whoever sits in it is crew, and goes where the vessel goes. */
public interface ShipChair {
    /** Puts {@code player} in the chair, unless someone is already sitting. True when they are now riding the seat. */
    boolean seat(Player player);
}
