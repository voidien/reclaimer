package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
 * on death), so a milestone taken away and reached again gives nothing more. A milestone reached before it had a reward gives none (the owner's
 * answer n1222z-q-first-ship-old-saves); one whose reward the packs could not give as it was reached still owes it, tried again at each log-in.
 * What the inventory has no room for waits in the Replicator's output, as a finished job's items do, and is never dropped. So does all of it for a dead player, whose inventory the respawn does not
 * bring, and for one whose mind is in another body, which it would leave behind there.
 *
 * @param given the milestones whose reward this player has had
 * @param owed  the milestones reached whose reward no pack could give then
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record MilestoneRewards(List<ResourceLocation> given, List<ResourceLocation> owed) {
    public static final MilestoneRewards NONE = new MilestoneRewards(List.of(), List.of());
    private static final Codec<List<ResourceLocation>> LIST = ModCodecs.eachOnItsOwn(ModCodecs.ID, "rewarded milestone");
    /** A bare list, as it was saved for a few days, is what was given. */
    public static final Codec<MilestoneRewards> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
            LIST.optionalFieldOf("given", List.of()).forGetter(MilestoneRewards::given),
            LIST.optionalFieldOf("owed", List.of()).forGetter(MilestoneRewards::owed)
    ).apply(instance, MilestoneRewards::new)), LIST, given -> new MilestoneRewards(given, List.of()));

    public MilestoneRewards {
        given = List.copyOf(given);
        owed = List.copyOf(owed);
    }

    private MilestoneRewards gave(ResourceLocation milestone) {
        return new MilestoneRewards(with(given, milestone), owed.stream().filter(id -> !id.equals(milestone)).toList());
    }

    private MilestoneRewards owes(ResourceLocation milestone) {
        return owed.contains(milestone) ? this : new MilestoneRewards(given, with(owed, milestone));
    }

    private static List<ResourceLocation> with(List<ResourceLocation> list, ResourceLocation milestone) {
        List<ResourceLocation> more = new ArrayList<>(list);
        more.add(milestone);
        return more;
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

    /** Gives {@code player} what milestones still owe, if the packs can give it by now. One taken away since owes nothing until it is reached again. */
    private static void catchUp(ServerPlayer player) {
        for (ResourceLocation id : player.getData(ModAttachments.MILESTONE_REWARDS).owed()) {
            ResourceKey<Milestone> milestone = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id);
            if (Replicator.data(player).isUnlocked(milestone)) {
                give(player, milestone);
            }
        }
    }

    /**
     * Gives {@code player} what {@code key} gives, if it gives anything and has not yet. A loot table no pack has is still owed (the server's
     * start says so in the log, {@code registry/DatapackChecks}), and so is one that asks for a schematic of a structure no pack has; one that
     * is there and gives nothing counts as given.
     */
    public static void give(ServerPlayer player, ResourceKey<Milestone> key) {
        Milestone milestone = player.registryAccess().registryOrThrow(VoidReclaimerRegistries.MILESTONE).get(key);
        MilestoneRewards had = player.getData(ModAttachments.MILESTONE_REWARDS);
        if (milestone == null || milestone.reward().isEmpty() || had.given().contains(key.location())) {
            return;
        }
        LootTable table = player.server.reloadableRegistries().getLootTable(milestone.reward().get());
        if (table == LootTable.EMPTY) {
            player.setData(ModAttachments.MILESTONE_REWARDS, had.owes(key.location()));
            return;
        }
        List<ResourceLocation> missing = new ArrayList<>();
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position()).withLuck(player.getLuck())
                .withParameter(SetPackSchematic.MISSING, missing).create(LootContextParamSets.ADVANCEMENT_REWARD);
        List<ItemStack> items = table.getRandomItems(params);
        if (!missing.isEmpty()) { // the function said so in the log
            player.setData(ModAttachments.MILESTONE_REWARDS, had.owes(key.location()));
            return;
        }
        player.setData(ModAttachments.MILESTONE_REWARDS, had.gave(key.location()));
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
        MilestoneRewards had = player.getData(ModAttachments.MILESTONE_REWARDS);
        if (had.given().contains(key.location())) {
            return Optional.of(name + "given; what the inventory had no room for went to the Replicator's output");
        }
        if (player.server.reloadableRegistries().getLootTable(milestone.reward().get()) == LootTable.EMPTY) {
            return Optional.of(name + "can't be given, no datapack has this loot table");
        }
        if (!Replicator.data(player).isUnlocked(key)) {
            return Optional.of(name + "given when the milestone is reached");
        }
        return Optional.of(name + (had.owed().contains(key.location())
                ? "owed, tried again at each log-in; if it stays owed, the log names the structure its schematic asks for"
                : "not given, the milestone was reached before it had this reward; milestone grant gives it"));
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
