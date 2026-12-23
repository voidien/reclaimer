package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** What an artifact does outside its stats: the slow drain of a leaky part, and breaking one you don't want down for dust. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ArtifactUse {
    private static final int TICKS_PER_SECOND = 20;
    /** Void Alloy back from breaking down an artifact, by tier: the higher ones only. */
    private static final int[] ALLOY = {0, 0, 0, 1, 3};

    private ArtifactUse() {}

    /** One second of whatever {@code player}'s fitted parts drain. */
    public static void second(ServerPlayer player) {
        float drain = 0f;
        for (ItemStack module : Bodies.data(player).fittedModules()) {
            drain += Artifact.multiplier(module, ArtifactStat.DRAIN) - 1f;
        }
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        // As the idle drain: below the reserve a leak would beat the emergency trickle, and a body in the dark could never wake.
        if (drain > 0f && energy.energy() > energy.capacity() * Config.ENERGY_RESERVE_FRACTION.get().floatValue()) {
            Energy.consume(player, drain);
        }
    }

    /** Breaks down the artifact on {@code player}'s cursor in {@code menu} for dust, and Void Alloy from the higher tiers, or does nothing to anything else. */
    public static boolean breakDownCarried(ServerPlayer player, AbstractContainerMenu menu) {
        ItemStack stack = menu.getCarried();
        Artifact artifact = Artifact.of(stack);
        if (artifact == null) {
            return false;
        }
        if (com.voidreclaimer.body.lifter.Lifters.load(stack) != null) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.body.carrying"), true);
            return false;
        }
        menu.setCarried(ItemStack.EMPTY);
        // A core broken down hands back the HUD Link it carried: only the core is broken down.
        ItemStack link = com.voidreclaimer.body.HudLinks.takeOff(stack);
        if (!link.isEmpty()) {
            ItemHandlerHelper.giveItemToPlayer(player, link);
        }
        // And a Runner what its bot carried, and its filters.
        com.voidreclaimer.body.runner.RunnerPacks.empty(stack).forEach(held -> ItemHandlerHelper.giveItemToPlayer(player, held));
        ServerLevel level = player.serverLevel();
        DustCost refund = Salvage.refundFor(level.getRecipeManager(), stack.getItem(), Config.SALVAGE_REFUND.get().floatValue());
        if (!refund.isFree()) {
            player.setData(ModAttachments.DUST, refund.giveTo(player.getData(ModAttachments.DUST), DustData.capacity(player)));
        }
        int alloy = ALLOY[artifact.tier() - 1];
        if (alloy > 0) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(ModMaterials.VOID_ALLOY.get(), alloy));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6f, 0.9f);
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % TICKS_PER_SECOND == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                second(player);
            }
        }
    }
}
