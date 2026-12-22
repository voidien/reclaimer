package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A Runner's trip (a section with {@link com.voidreclaimer.api.body.RunnerStats}) from a player's body to its home storage and back, on the
 * game bus and the server side. Every stack given here is a copy: changing it changes nothing.
 */
public abstract class RunnerTripEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ItemStack pack;
    private final BlockPos home;

    protected RunnerTripEvent(ServerPlayer player, ItemStack pack, BlockPos home) {
        super(player);
        this.player = player;
        this.pack = pack.copy();
        this.home = home.immutable();
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    /** The section whose bot flies, a copy, as the body has it now: at the end, without what was handed over. */
    public ItemStack getPack() {
        return pack.copy();
    }

    /** The Fabricator whose linked storage it flies to; on a ship, in the ship's own plot. */
    public BlockPos getHome() {
        return home;
    }

    /** The bot is about to leave. Nothing has moved yet and no energy is paid: canceled, it stays in its cradle and looks again later. */
    public static final class Start extends RunnerTripEvent implements ICancellableEvent {
        private final ItemStack carried;

        public Start(ServerPlayer player, ItemStack pack, BlockPos home, ItemStack carried) {
            super(player, pack, home);
            this.carried = carried.copy();
        }

        /** What it will take from the inventory to the storage; empty when it leaves only to fetch something. */
        public ItemStack getCarried() {
            return carried.copy();
        }
    }

    /** The bot is back in its cradle, what it brought already in the inventory. */
    public static final class End extends RunnerTripEvent {
        private final ItemStack brought;
        private final ItemStack held;
        private final boolean cutShort;

        public End(ServerPlayer player, ItemStack pack, BlockPos home, ItemStack brought, ItemStack held, boolean cutShort) {
            super(player, pack, home);
            this.brought = brought.copy();
            this.held = held.copy();
            this.cutShort = cutShort;
        }

        /** What went into the inventory: what it fetched, or what the storage would not take. */
        public ItemStack getBrought() {
            return brought.copy();
        }

        /** What the inventory had no room for: the bot keeps it, and puts it in as soon as there is room. */
        public ItemStack getHeld() {
            return held.copy();
        }

        /** Whether the trip did not run its course: the body changed dimension, died, was left, or the pack came off. */
        public boolean isCutShort() {
            return cutShort;
        }
    }
}
