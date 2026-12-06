package com.voidreclaimer.api.event;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A block is about to be renamed, on the game bus and the server side: by CC's {@code setLabel}, by a station's CC {@code setName}, by the
 * Backup Core's screen, by the Control Panel's rename from afar ({@code network.RenameBlockPayload}), or by an addon calling the same path
 * ({@code control.BlockNames.rename}). The player, when there is one, need not be at the block: a rename from afar comes from wherever the
 * network reaches it, perhaps another dimension, and from anyone it is listed for; read the block through {@link #getLevel()} and the place. Fired for any block entity, other mods' included. Cancel it and the block keeps the
 * name it has. The name is the one asked for, already cleaned (filtered, stripped and cut at 32 characters); empty means the name is
 * cleared back to the block's default.
 */
public final class BlockRenameEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockEntity blockEntity;
    private final String name;
    @Nullable
    private final ServerPlayer player;

    public BlockRenameEvent(ServerLevel level, BlockPos pos, BlockEntity blockEntity, String name, @Nullable ServerPlayer player) {
        this.level = level;
        this.pos = pos;
        this.blockEntity = blockEntity;
        this.name = name;
        this.player = player;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block; on a vessel, in the vessel's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** The block entity being renamed. */
    public BlockEntity getBlockEntity() {
        return blockEntity;
    }

    /** The name asked for, cleaned; empty clears it. */
    public String getName() {
        return name;
    }

    /** The player renaming it, or null when no player does (a CC computer, an addon). */
    @Nullable
    public ServerPlayer getPlayer() {
        return player;
    }
}
