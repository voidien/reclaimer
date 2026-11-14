package com.voidreclaimer.api.event;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Fired on the game bus (server side) when a player queues a job at a Fabricator, once every check has passed and before anything is
 * paid. A computer's job asks too, and so does one a standing order queues (auto-crafting), with NeoForge's fake player
 * ({@code FakePlayerFactory}) as the entity, so an addon that refuses a job refuses a computer's and an order's as well. Cancel it and nothing is taken and no job is queued (the player hears that something stopped it). What the job will make may be
 * changed: add, remove or replace stacks, as long as they fit its nine output slots together; an empty list leaves it as it was.
 */
public class FabricatorJobQueuedEvent extends PlayerEvent implements ICancellableEvent {
    private final BlockPos fabricator;
    private final ResourceLocation recipe;
    private final List<ItemStack> results;

    public FabricatorJobQueuedEvent(Player player, BlockPos fabricator, ResourceLocation recipe, List<ItemStack> results) {
        super(player);
        this.fabricator = fabricator;
        this.recipe = recipe;
        this.results = new ArrayList<>(results.stream().map(ItemStack::copy).toList());
    }

    /** Where the Fabricator is (on a ship, in the ship's own plot). */
    public BlockPos getFabricator() {
        return fabricator;
    }

    /** Id of the crafting recipe or Fabricator recipe the job is queued from. */
    public ResourceLocation getRecipe() {
        return recipe;
    }

    /** What the job will make, the item first; mutable. */
    public List<ItemStack> getResults() {
        return results;
    }
}
