package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.SetPackSchematic;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.api.event.MilestoneReachedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
 * output, as a finished job's items do, and is never dropped. So does all of it for a dead player, whose inventory the respawn does not
 * bring, and for one whose mind is in another body, which it would leave behind there.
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
     * start says so in the log, {@code registry/DatapackChecks}), and so is one that asks for a schematic of a structure no pack has; one that
     * is there and gives nothing counts as given.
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
        List<ResourceLocation> missing = new ArrayList<>();
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position()).withLuck(player.getLuck())
                .withParameter(SetPackSchematic.MISSING, missing).create(LootContextParamSets.ADVANCEMENT_REWARD);
        List<ItemStack> items = table.getRandomItems(params);
        if (!missing.isEmpty()) {
            return; // the function said so in the log
        }
        player.setData(ModAttachments.MILESTONE_REWARDS, had.with(key.location()));
        boolean ownBody = player.isAlive() && player.getData(ModAttachments.LINK).link().isEmpty();
        List<Component> names = new ArrayList<>();
        boolean waits = false;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                names.add(stack.getHoverName());
                waits |= !hand(player, stack.copy(), ownBody);
            }
        }
        if (!names.isEmpty()) {
            String line = "message.void_reclaimer.milestone_reward" + (!waits ? "" : ownBody ? ".waits" : ".waits_for_body");
            player.sendSystemMessage(Component.translatable(line,
                    milestone.title(key.location()), ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.AQUA));
        }
    }

    /** What has become of {@code key}'s reward for {@code player}, in words for {@code milestone why}; empty when it gives none. Gives and rolls nothing. */
    public static Optional<String> state(ServerPlayer player, ResourceKey<Milestone> key) {
        Milestone milestone = player.registryAccess().registryOrThrow(VoidReclaimerRegistries.MILESTONE).get(key);
        if (milestone == null || milestone.reward().isEmpty()) {
            return Optional.empty();
        }
        String name = "reward " + milestone.reward().get().location() + ": ";
        if (player.getData(ModAttachments.MILESTONE_REWARDS).given().contains(key.location())) {
            return Optional.of(name + "given; what the inventory had no room for went to the Replicator's output");
        }
        if (player.server.reloadableRegistries().getLootTable(milestone.reward().get()) == LootTable.EMPTY) {
            return Optional.of(name + "can't be given, no datapack has this loot table");
        }
        return Optional.of(name + (Replicator.data(player).isUnlocked(key)
                ? "owed, tried again at each log-in; if it stays owed, the log names the structure its schematic asks for"
                : "given when the milestone is reached"));
    }

    /** Puts {@code stack} in the inventory of the player's {@code ownBody} and the rest in the Replicator's output; whether all of it went in the inventory. */
    private static boolean hand(ServerPlayer player, ItemStack stack, boolean ownBody) {
        if (ownBody) {
            Replicator.putIn(player.getInventory(), stack);
        }
        if (stack.isEmpty()) {
            return true;
        }
        Replicator.store(player, ReplicatorLogic.toBuffer(Replicator.data(player), stack));
        return false;
    }
}
