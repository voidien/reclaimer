package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A Lifter (a section with {@link com.voidreclaimer.api.body.LifterStats}) lifts a block or sets it down, on the game bus and the server
 * side. The block entity goes with its block, whole: read it in the world, before a lift and after a set-down. Aboard a vessel the place is
 * in the vessel's own plot. No {@code BlockEvent} is posted for either, as nothing is broken and nothing is built.
 */
public abstract class LifterEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ItemStack pack;
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;

    protected LifterEvent(ServerPlayer player, ItemStack pack, ServerLevel level, BlockPos pos, BlockState state) {
        super(player);
        this.player = player;
        this.pack = pack.copy();
        this.level = level;
        this.pos = pos.immutable();
        this.state = state;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    /** The pack, a copy, as it is now: with the block after a lift, without it after a set-down. */
    public ItemStack getPack() {
        return pack.copy();
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    public BlockState getState() {
        return state;
    }

    /** The block is about to be lifted and still stands. Canceled, it stays; a listener that cancels says why itself. */
    public static final class Lift extends LifterEvent implements ICancellableEvent {
        public Lift(ServerPlayer player, ItemStack pack, ServerLevel level, BlockPos pos, BlockState state) {
            super(player, pack, level, pos, state);
        }
    }

    /** The block is in the pack, and its place in the world is empty. */
    public static final class Lifted extends LifterEvent {
        public Lifted(ServerPlayer player, ItemStack pack, ServerLevel level, BlockPos pos, BlockState state) {
            super(player, pack, level, pos, state);
        }
    }

    /**
     * The block is about to be set down at a free place. Canceled, the pack keeps it: at a death ({@link #isAtDeath}) it then stays in the pack
     * inside the wreck.
     */
    public static final class SetDown extends LifterEvent implements ICancellableEvent {
        private final boolean atDeath;

        public SetDown(ServerPlayer player, ItemStack pack, ServerLevel level, BlockPos pos, BlockState state, boolean atDeath) {
            super(player, pack, level, pos, state);
            this.atDeath = atDeath;
        }

        /** Whether the body that carried it was lost, and nobody chose this place. */
        public boolean isAtDeath() {
            return atDeath;
        }
    }

    /** The block stands in the world, with all it held. */
    public static final class Placed extends LifterEvent {
        public Placed(ServerPlayer player, ItemStack pack, ServerLevel level, BlockPos pos, BlockState state) {
            super(player, pack, level, pos, state);
        }
    }
}
