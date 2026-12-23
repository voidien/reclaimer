package com.voidreclaimer.body.waker;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.WakerStats;
import com.voidreclaimer.api.event.WakerChargeEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.part.ModuleItem;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.WreckWordsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.WreckWake;
import com.voidreclaimer.relic.WreckWords;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Waker ({@link WakerStats}) charging the wreck beside its body: while the player holds the use key with an empty hand, it draws energy a
 * tick at a time, and after its seconds {@link WreckWake#wake} wakes the wreck. The client says only that the key is held; everything else is
 * asked again here every tick: the pack, the hand, the energy, the wreck, how near it is and that it still sleeps. What is drawn is spent,
 * however the charge ends. One press gets one answer.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Wakers {
    private static final int HUM_TICKS = 20;

    private Wakers() {}

    /** A body's Waker: the first section that is one. {@code pack} is the body's own stack: read only. */
    public record Fitted(ItemStack pack, WakerStats stats) {}

    /** The Waker fitted on {@code body}, or null. */
    @Nullable
    public static Fitted fitted(BodyData body) {
        for (ItemStack section : body.sections().values()) {
            WakerStats stats = section.get(ModDataComponents.WAKER.get());
            if (stats != null) {
                return new Fitted(section, stats);
            }
        }
        return null;
    }

    /** What waking a wreck costs and from how near, for a section that is a Waker. */
    public static void describe(ItemStack stack, java.util.List<Component> tooltip) {
        WakerStats stats = stack.get(ModDataComponents.WAKER.get());
        if (stats != null) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.waker", ModuleItem.fmt(stats.reach()),
                    ModuleItem.fmt(WakerRules.price(stats) * WakerRules.ticks(stats)), ModuleItem.fmt(stats.seconds())).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The client's word that {@code player} holds the use key for its Waker, or has let it go. */
    public static void hold(ServerPlayer player, boolean held) {
        WakerHold hold = player.getData(ModAttachments.WAKER_HOLD);
        if (held == hold.held()) {
            return;
        }
        if (hold.charging()) {
            stop(player, hold, WakerStop.LET_GO);
        }
        player.setData(ModAttachments.WAKER_HOLD, held ? WakerHold.PRESSED : WakerHold.NONE);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WakerHold hold = player.getData(ModAttachments.WAKER_HOLD);
            if (hold.held() && !hold.spent()) {
                tick(player, hold);
            }
        }
    }

    /** Who leaves in the middle of a charge ends it: every start has its end. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WakerHold hold = player.getData(ModAttachments.WAKER_HOLD);
            if (hold.charging()) {
                close(player);
                post(player, hold, false);
            }
        }
    }

    private static void tick(ServerPlayer player, WakerHold hold) {
        Fitted fitted = player.isAlive() && !player.isSpectator() ? fitted(Bodies.data(player)) : null;
        if (fitted == null) {
            stop(player, hold, WakerStop.LET_GO);
            return;
        }
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            stop(player, hold, WakerStop.HAND_FULL);
            return;
        }
        RelicField.Spot spot = wreckInReach(player, fitted.stats().reach());
        if (spot == null || hold.charging() && !spot.equals(hold.spot())) {
            stop(player, hold, hold.charging() ? WakerStop.TOO_FAR : WakerStop.NO_WRECK);
            return;
        }
        ServerLevel level = player.serverLevel();
        if (WreckWake.awake(level, spot.at())) {
            stop(player, hold, WakerStop.AWAKE);
            return;
        }
        float price = WakerRules.price(fitted.stats());
        if (!Energy.canPowerSystems(player) || !Energy.isExempt(player) && !WakerRules.affords(player.getData(ModAttachments.ENERGY).energy(), price)) {
            stop(player, hold, WakerStop.NO_POWER);
            return;
        }
        WakerHold now = hold.charging() ? hold : begin(player, fitted, spot);
        if (now == null) {
            return;
        }
        Energy.consume(player, price);
        int done = now.done() + 1;
        if (done >= WakerRules.ticks(fitted.stats())) {
            finish(player, now);
            return;
        }
        player.setData(ModAttachments.WAKER_HOLD, WakerHold.charging(done, now.spot(), now.wreck()));
        if (done % HUM_TICKS == 0) {
            sound(player, SoundEvents.BEACON_AMBIENT, 0.8f, 0.8f + 0.8f * done / WakerRules.ticks(fitted.stats()));
        }
    }

    /** The charge begins, unless whoever heard of it says no; null then. */
    @Nullable
    private static WakerHold begin(ServerPlayer player, Fitted fitted, RelicField.Spot spot) {
        ServerLevel level = player.serverLevel();
        Relics.Entry wreck = entryAt(level, spot);
        if (wreck == null || NeoForge.EVENT_BUS.post(new WakerChargeEvent.Start(player, fitted.pack(), spot.at(), wreck.id())).isCanceled()) {
            player.setData(ModAttachments.WAKER_HOLD, WakerHold.SPENT);
            return null;
        }
        player.setData(ModAttachments.WAKER_CHARGE, new WakerCharge(level.getGameTime(), -1L, WakerRules.ticks(fitted.stats())));
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.7f, 0.6f);
        return WakerHold.charging(0, spot, wreck);
    }

    private static void finish(ServerPlayer player, WakerHold hold) {
        ServerLevel level = player.serverLevel();
        close(player);
        boolean first = WreckWake.wake(level, hold.spot().at()).first();
        if (first) {
            sound(player, SoundEvents.BEACON_ACTIVATE, 1.2f, 0.7f);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.waker.woken"), true);
            PacketDistributor.sendToPlayer(player, new WreckWordsPayload(WreckWords.of(level, hold.spot(), hold.wreck())));
        }
        post(player, hold, first);
    }

    /** This press is over: a charge it had ends here, and the player is told why, where it is not the player's own doing. */
    private static void stop(ServerPlayer player, WakerHold hold, WakerStop why) {
        Fitted fitted = fitted(Bodies.data(player));
        if (hold.charging()) {
            close(player);
            sound(player, SoundEvents.BEACON_DEACTIVATE, 0.6f, 1.2f);
        } else {
            player.setData(ModAttachments.WAKER_HOLD, WakerHold.SPENT);
        }
        if (why.told()) {
            player.displayClientMessage(why.text(fitted == null ? 0f : fitted.stats().reach()), true);
        }
        if (hold.charging()) {
            post(player, hold, false);
        }
    }

    private static void close(ServerPlayer player) {
        WakerCharge charge = player.getData(ModAttachments.WAKER_CHARGE);
        player.setData(ModAttachments.WAKER_HOLD, WakerHold.SPENT);
        player.setData(ModAttachments.WAKER_CHARGE, new WakerCharge(charge.from(), player.level().getGameTime(), charge.ticks()));
    }

    private static void post(ServerPlayer player, WakerHold hold, boolean woken) {
        Fitted fitted = fitted(Bodies.data(player));
        NeoForge.EVENT_BUS.post(new WakerChargeEvent.End(player, fitted == null ? ItemStack.EMPTY : fitted.pack(), hold.spot().at(), hold.wreck().id(), woken));
    }

    /** The wreck with a block still standing within {@code reach} of the body's middle, or null. A wreck never leaves its region, so there is one to ask about. */
    @Nullable
    private static RelicField.Spot wreckInReach(ServerPlayer player, float reach) {
        ServerLevel level = player.serverLevel();
        RelicField field = Relics.fieldOf(level);
        BlockPos here = player.blockPosition();
        RelicField.Spot spot = field == null ? null : field.in(field.regionOf(here.getX()), field.regionOf(here.getZ()));
        Relics.Entry wreck = spot == null ? null : entryAt(level, spot);
        if (wreck == null) {
            return null;
        }
        Vec3 middle = player.getBoundingBox().getCenter();
        double most = (double) reach * reach;
        for (Relics.Placed block : Relics.blocks(level.getServer(), spot, wreck)) {
            if (!block.state().isAir() && WakerRules.distanceSqr(middle, block.at()) <= most && level.isLoaded(block.at())
                    && level.getBlockState(block.at()).is(block.state().getBlock())) {
                return spot;
            }
        }
        return null;
    }

    @Nullable
    private static Relics.Entry entryAt(ServerLevel level, RelicField.Spot spot) {
        RelicField field = Relics.fieldOf(level);
        return field == null ? null : Relics.designOf(spot, field.distance(spot.at()), Relics.designs(level));
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
