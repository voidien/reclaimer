package com.voidreclaimer.api.event;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/**
 * Fired on the game bus (server side) when a Fabricator job is done and puts what it made into the output. For reacting only: what it
 * makes was settled when it was queued ({@link FabricatorJobQueuedEvent}), and the output's room was checked for exactly that. Its owner
 * may be offline.
 */
public class FabricatorJobFinishedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos fabricator;
    private final ResourceLocation recipe;
    private final Optional<UUID> owner;
    private final List<ItemStack> delivered;

    public FabricatorJobFinishedEvent(ServerLevel level, BlockPos fabricator, ResourceLocation recipe, Optional<UUID> owner, List<ItemStack> delivered) {
        this.level = level;
        this.fabricator = fabricator;
        this.recipe = recipe;
        this.owner = owner;
        this.delivered = delivered.stream().map(ItemStack::copy).toList();
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getFabricator() {
        return fabricator;
    }

    public ResourceLocation getRecipe() {
        return recipe;
    }

    /** Who queued the job. */
    public Optional<UUID> getOwner() {
        return owner;
    }

    /** What went into the output; a copy. */
    public List<ItemStack> getDelivered() {
        return delivered;
    }
}
