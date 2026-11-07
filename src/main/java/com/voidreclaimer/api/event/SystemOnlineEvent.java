package com.voidreclaimer.api.event;

import com.voidreclaimer.body.OnlineSystems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * A system came online in a player's body for the first time ever, on the server, just after it was logged for the Codex's Journal
 * (docs/design/ui.md, "Systems online"; {@code body/SystemsLog}): a frame of a size class ({@link OnlineSystems.Kind#FRAME}, {@link #id}
 * the size class's id) or a sensor ({@link OnlineSystems.Kind#SENSOR}, the item's id). Once for each, in the log's order, the systems a body
 * already had included. For a pack that plays its own line or grants something the first time a frame or a sensor comes online.
 */
public class SystemOnlineEvent extends Event {
    private final ServerPlayer player;
    private final OnlineSystems.Kind kind;
    private final ResourceLocation id;

    public SystemOnlineEvent(ServerPlayer player, OnlineSystems.Kind kind, ResourceLocation id) {
        this.player = player;
        this.kind = kind;
        this.id = id;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public OnlineSystems.Kind kind() {
        return kind;
    }

    public ResourceLocation id() {
        return id;
    }
}
