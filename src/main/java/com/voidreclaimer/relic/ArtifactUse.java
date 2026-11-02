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
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** What an artifact does outside its stats: the slow drain of a leaky part, and breaking one you don't want down for dust. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ArtifactUse {
    private static final int TICKS_PER_SECOND = 20;
    /** A second use within this long breaks it down, so one stray click can't. */
    private static final int CONFIRM_TICKS = 60;
    /** Uses this close are one press: a held button repeats every 4 ticks, and that must never confirm. */
    private static final int SAME_PRESS_TICKS = 8;
    /** Who was last asked about what. Nothing here needs to outlive the player object, so a respawn or a restart just asks again. */
    private static final Map<ServerPlayer, Ask> ASKED = new WeakHashMap<>();
    /** Void Alloy back from breaking down an artifact, by tier: the higher ones only. */
    private static final int[] ALLOY = {0, 0, 0, 1, 3};

    private ArtifactUse() {}

    /** What a player was asked about, and when they last used it. */
    private record Ask(ItemStack stack, long last) {}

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

    /** Used in the hand: the first use asks, and a second soon after breaks it down for dust, and Void Alloy from the higher tiers. */
    public static InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Artifact artifact = Artifact.of(stack);
        if (artifact == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer server) {
            long now = level.getGameTime();
            Ask ask = ASKED.get(server);
            if (ask == null || now - ask.last() > CONFIRM_TICKS || !ItemStack.isSameItemSameComponents(ask.stack(), stack)) {
                ASKED.put(server, new Ask(stack.copy(), now));
                server.displayClientMessage(Component.translatable("message.void_reclaimer.artifact.confirm", stack.getHoverName()).withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.consume(stack);
            }
            if (now - ask.last() <= SAME_PRESS_TICKS) {
                ASKED.put(server, new Ask(ask.stack(), now));
                return InteractionResultHolder.consume(stack);
            }
            ASKED.remove(server);
            breakDown(server, stack, artifact);
            // Not the emptied stack: the alloy can land in this very slot, and vanilla would clear the hand after it.
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), false);
        }
        return InteractionResultHolder.sidedSuccess(stack, true);
    }

    private static void breakDown(ServerPlayer player, ItemStack stack, Artifact artifact) {
        ServerLevel level = player.serverLevel();
        DustCost refund = Salvage.refundFor(level.getRecipeManager(), stack.getItem(), Config.SALVAGE_REFUND.get().floatValue());
        stack.shrink(1);
        if (!refund.isFree()) {
            player.setData(ModAttachments.DUST, refund.giveTo(player.getData(ModAttachments.DUST), DustData.capacity(player)));
            player.syncData(ModAttachments.DUST);
        }
        int alloy = ALLOY[artifact.tier() - 1];
        if (alloy > 0) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(ModMaterials.VOID_ALLOY.get(), alloy));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6f, 0.9f);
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
