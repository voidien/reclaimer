package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A Waker (a section with {@link com.voidreclaimer.api.body.WakerStats}) charging a sleeping wreck, on the game bus and the server side.
 * What waking it did is {@link WreckWokenEvent}'s to tell, which also comes when something else wakes one.
 */
public abstract class WakerChargeEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ItemStack pack;
    private final BlockPos wreck;
    private final ResourceLocation design;

    protected WakerChargeEvent(ServerPlayer player, ItemStack pack, BlockPos wreck, ResourceLocation design) {
        super(player);
        this.player = player;
        this.pack = pack.copy();
        this.wreck = wreck.immutable();
        this.design = design;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    /** The section that charges, a copy; empty at an end that came because it is off the body. */
    public ItemStack getPack() {
        return pack.copy();
    }

    /** The wreck's middle; its chunk may not be loaded. */
    public BlockPos getWreck() {
        return wreck;
    }

    /** Which design it is, by its id in the {@code void_reclaimer:relic} registry. */
    public ResourceLocation getDesign() {
        return design;
    }

    /** It is about to charge. No energy is paid yet: canceled, nothing happens until the key is pressed again. */
    public static final class Start extends WakerChargeEvent implements ICancellableEvent {
        public Start(ServerPlayer player, ItemStack pack, BlockPos wreck, ResourceLocation design) {
            super(player, pack, wreck, design);
        }
    }

    /** It has stopped: the wreck is awake, or the charge was cut short (the player leaving too) and what it had drawn is spent. */
    public static final class End extends WakerChargeEvent {
        private final boolean woken;

        public End(ServerPlayer player, ItemStack pack, BlockPos wreck, ResourceLocation design, boolean woken) {
            super(player, pack, wreck, design);
            this.woken = woken;
        }

        /** Whether the charge ran its course and woke the wreck. */
        public boolean isWoken() {
            return woken;
        }
    }
}
