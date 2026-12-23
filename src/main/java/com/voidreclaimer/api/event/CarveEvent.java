package com.voidreclaimer.api.event;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A Plate Carver is about to cut pieces out of a block, or to fill pieces into one, on the game bus and the server side, once every check of
 * the game's own has passed. Cancel it and nothing changes: the block stays, and the carver neither gets nor pays pieces. 128 pieces make
 * a block. Filled where nothing stands, a new Carved Block goes in at {@link #getPos()}.
 */
public final class CarveEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final ServerPlayer player;
    private final Map<ResourceLocation, Integer> pieces;
    private final boolean filling;

    public CarveEvent(ServerLevel level, BlockPos pos, ServerPlayer player, Map<ResourceLocation, Integer> pieces, boolean filling) {
        this.level = level;
        this.pos = pos;
        this.player = player;
        this.pieces = Map.copyOf(pieces);
        this.filling = filling;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block that changes; on a vessel, in the vessel's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** How many pieces of which blocks come out, or go in, by block id (a block of a mod that is gone keeps its id). */
    public Map<ResourceLocation, Integer> getPieces() {
        return pieces;
    }

    /** Whether the pieces go in; false when they are cut out. */
    public boolean isFilling() {
        return filling;
    }
}
