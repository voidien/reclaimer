package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A player is about to save a ship or station as a blueprint (a Create schematic file). Cancel it and nothing is saved or spent, and the
 * player is told it was refused. {@link #setName} changes what the file is called (a number is added when the name is taken).
 */
public class BlueprintSaveEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final ServerLevel level;
    private final UUID ship;
    private String name;

    public BlueprintSaveEvent(ServerPlayer player, ServerLevel level, UUID ship, String name) {
        this.player = player;
        this.level = level;
        this.ship = ship;
        this.name = name;
    }

    public ServerPlayer player() {
        return player;
    }

    public ServerLevel level() {
        return level;
    }

    /** The ship's Sable id. */
    public UUID ship() {
        return ship;
    }

    /** What the file will be called, before it is made safe for a file name: the ship's name, or "vessel". */
    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null || name.isBlank() ? "vessel" : name;
    }
}
