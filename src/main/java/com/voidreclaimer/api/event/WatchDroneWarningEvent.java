package com.voidreclaimer.api.event;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired on the game bus (server side) when a watch drone (a Helper Drone set to watch from a Charging Pad) is about to warn of something:
 * the weather of its level changing, or rocks on course for the place it watches: debris, and drifting rocks coming nearer. Cancel it and nobody is told: no line on anyone's
 * screen and no computer event at the pad. It fires once per change, not every second.
 */
public class WatchDroneWarningEvent extends Event implements ICancellableEvent {
    /** What the watch saw. A fixed set: each is a stage of the level's weather, or rocks. */
    public enum Kind {
        /** Weather is coming within the Storm Scanner's lead: nothing picked yet, so {@link #getWeather} is empty. */
        FORMING,
        /** A storm's warning has begun. */
        WARNING,
        /** A storm is here. */
        ACTIVE,
        /** The storm warned of is over. */
        OVER,
        /** Rocks are on course for the place watched, debris and drifting rocks together: {@link #getRocks} of them. */
        ROCKS
    }

    private final ServerLevel level;
    private final Entity drone;
    private final BlockPos pad;
    private final Kind kind;
    private final Optional<ResourceLocation> weather;
    private final int seconds;
    private final int rocks;

    public WatchDroneWarningEvent(ServerLevel level, Entity drone, BlockPos pad, Kind kind, Optional<ResourceLocation> weather, int seconds, int rocks) {
        this.level = level;
        this.drone = drone;
        this.pad = pad.immutable();
        this.kind = kind;
        this.weather = weather;
        this.seconds = seconds;
        this.rocks = rocks;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The drone that watches. */
    public Entity getDrone() {
        return drone;
    }

    /** The Charging Pad it watches from (in its ship's plot, for a pad aboard a ship). */
    public BlockPos getPad() {
        return pad;
    }

    public Kind getKind() {
        return kind;
    }

    /** The space weather's id (a {@code void_reclaimer:space_weather} entry), when one is named: not for {@link Kind#FORMING} or {@link Kind#ROCKS}. */
    public Optional<ResourceLocation> getWeather() {
        return weather;
    }

    /** Seconds until it comes ({@link Kind#FORMING}, {@link Kind#WARNING}) or until it ends ({@link Kind#ACTIVE}); 0 otherwise. */
    public int getSeconds() {
        return seconds;
    }

    /** How many rocks are on course ({@link Kind#ROCKS}); 0 otherwise. */
    public int getRocks() {
        return rocks;
    }
}
