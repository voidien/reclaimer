package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.api.event.MilestoneReachedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * What a milestone gives ({@link Milestone#reward}, a loot table): handed over as it is reached, once a player ({@link #given}, saved and kept
 * on death), so a milestone taken away and reached again gives nothing more. At log-in a player is given what a milestone reached earlier owes,
 * so a save from before the reward, or a pack that adds one later, catches up. What the inventory has no room for waits in the Replicator's
 * output, as a finished job's items do, and is never dropped.
 *
 * @param given the milestones whose reward this player has had
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record MilestoneRewards(List<ResourceLocation> given) {
    public static final MilestoneRewards NONE = new MilestoneRewards(List.of());
    public static final Codec<MilestoneRewards> CODEC = ModCodecs.eachOnItsOwn(ModCodecs.ID, "rewarded milestone")
            .xmap(MilestoneRewards::new, MilestoneRewards::given);

    public MilestoneRewards {
        given = List.copyOf(given);
    }

    private MilestoneRewards with(ResourceLocation milestone) {
        List<ResourceLocation> list = new ArrayList<>(given);
        list.add(milestone);
        return new MilestoneRewards(list);
    }

    @SubscribeEvent
    static void onMilestone(MilestoneReachedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            give(player, event.getMilestone());
        }
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            catchUp(player);
        }
    }

    /** Gives {@code player} the reward of every milestone reached whose reward was never given. */
    public static void catchUp(ServerPlayer player) {
        for (ResourceKey<Milestone> milestone : Replicator.data(player).unlocked()) {
            give(player, milestone);
        }
    }

    /**
     * Gives {@code player} what {@code key} gives, if it gives anything and has not yet. A loot table no pack has is still owed (the server's
     * start says so in the log, {@code registry/DatapackChecks}); one that is there and gives nothing counts as given.
     */
    private static void give(ServerPlayer player, ResourceKey<Milestone> key) {
        Milestone milestone = player.registryAccess().registryOrThrow(VoidReclaimerRegistries.MILESTONE).get(key);
        MilestoneRewards had = player.getData(ModAttachments.MILESTONE_REWARDS);
        if (milestone == null || milestone.reward().isEmpty() || had.given().contains(key.location())) {
            return;
        }
        LootTable table = player.server.reloadableRegistries().getLootTable(milestone.reward().get());
        if (table == LootTable.EMPTY) {
            return;
        }
        player.setData(ModAttachments.MILESTONE_REWARDS, had.with(key.location()));
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position()).withLuck(player.getLuck()).create(LootContextParamSets.ADVANCEMENT_REWARD);
        List<Component> names = new ArrayList<>();
        boolean waits = false;
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                names.add(stack.getHoverName());
                waits |= !hand(player, stack.copy());
            }
        }
        if (!names.isEmpty()) {
            player.sendSystemMessage(Component.translatable(waits ? "message.void_reclaimer.milestone_reward.waits" : "message.void_reclaimer.milestone_reward",
                    milestone.title(key.location()), ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.AQUA));
        }
    }

    /** Puts {@code stack} in the inventory and the rest in the Replicator's output; whether all of it fitted the inventory. */
    private static boolean hand(ServerPlayer player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        // Asked first: in creative a full inventory's add() takes the stack and loses it.
        if (inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0) {
            inventory.add(stack); // shrinks it to what didn't fit
        }
        if (stack.isEmpty()) {
            return true;
        }
        Replicator.store(player, ReplicatorLogic.toBuffer(Replicator.data(player), stack));
        return false;
    }
}
