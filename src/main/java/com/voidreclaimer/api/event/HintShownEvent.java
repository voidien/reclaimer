package com.voidreclaimer.api.event;

import com.voidreclaimer.api.hint.Hint;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A hint from {@code void_reclaimer:hint} is about to be shown to a player for the first time, on the server. Cancel it and it isn't
 * shown and counts as seen, so it never comes again: for a pack that teaches the same thing its own way.
 */
public class HintShownEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final ResourceLocation id;
    private final Hint hint;

    public HintShownEvent(ServerPlayer player, ResourceLocation id, Hint hint) {
        this.player = player;
        this.id = id;
        this.hint = hint;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public ResourceLocation id() {
        return id;
    }

    public Hint hint() {
        return hint;
    }
}
