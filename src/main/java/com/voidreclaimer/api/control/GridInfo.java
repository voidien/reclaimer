package com.voidreclaimer.api.control;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Which grid the Control Panel is listing, as {@link com.voidreclaimer.api.event.GridGatherEvent} gives it.
 *
 * @param kind      what the grid is: {@link #SHIP}, {@link #STATION} (a station assembled as a ship) or {@link #WORLD_STATION} (a station
 *                  still standing in the world)
 * @param name      its name, when it has one (a ship's or station's name); empty for none
 * @param dimension the level it is in
 */
public record GridInfo(ResourceLocation kind, Optional<String> name, ResourceKey<Level> dimension) {
    /** A ship's grid: the player is on it or seated at it. */
    public static final ResourceLocation SHIP = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship");
    /** A station's grid, assembled as a ship. */
    public static final ResourceLocation STATION = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "station");
    /** A station still standing in the world, not assembled. */
    public static final ResourceLocation WORLD_STATION = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "world_station");

    public GridInfo {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(dimension, "dimension");
    }
}
