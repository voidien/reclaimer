package com.voidreclaimer.flight;

import com.simibubi.create.AllItems;
import com.simibubi.create.AllTags.AllBlockTags;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.hull.CoverFrame;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A flying body's sneaking wrench (the owner's answers n1222k-idea-wrench-sneak-in-flight, "Build it", and of 2026-12-23, "Only when nearly
 * still"). Shift is the down thruster in flight and the game's own sneak is off, so a wrench never picked a block up there. With the thrust-down
 * key held it now does what a sneaking one does, on every block that one picks up, but only for a body that hovers: sinking past a machine with a
 * wrench in hand must not take it along.
 *
 * <p>Still is measured against what the block is part of, a vessel where it is or the world, so a body beside a moving ship can work on it. And the
 * key itself moves the body: a Mk I thruster gives a starter Drone about 0.6 blocks a second more each tick, so by the time a hand has clicked, any
 * body goes faster than anything worth calling still. So one that hovered as the key went down still counts for {@link #GRACE_TICKS}
 * ({@link #still}).
 *
 * <p>The whole click is a sneaking one, from before the first listener to after the last, so a claim, Create's own listeners and ours answer it as
 * they answer a sneaking player's, and the wrench's use comes only once none of them has refused it. The server decides; a client judges its own body
 * by the same rule, so that it does not show the block turned first.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class WrenchInFlight {
    /** How many ticks the thrust-down key may have been held by a body that was nearly still when it went down: half a second, for the hand that then clicks. */
    static final int GRACE_TICKS = 10;

    private WrenchInFlight() {}

    /**
     * Whether a body that moved so is nearly still against something that went {@code against} over the same second: all in blocks a tick, in the world.
     * It is {@link ServerFlightHandler}'s rule for a body holding still by a ship: {@code HOLDING_BY_A_SHIP}, 1 block a second, and on top of it
     * {@code HOLDING_SHARE} of the ship's speed, but only along the ship's way, where a move that came late shows. Across it, as a body that sinks
     * past does, there is no more leave than in the world. Against the world, or a vessel no faster than that itself, the last few ticks say it, so a body
     * that has braked need not wait.
     */
    static boolean still(FlightTracker.Moved moved, Vec3 against) {
        double speed = against.length();
        if (speed <= ServerFlightHandler.HOLDING_BY_A_SHIP) {
            return moved.lately().distanceTo(against) <= ServerFlightHandler.HOLDING_BY_A_SHIP;
        }
        Vec3 way = against.scale(1.0 / speed);
        Vec3 off = moved.second().subtract(against);
        double along = off.dot(way);
        double past = Math.max(0.0, Math.abs(along) - speed * ServerFlightHandler.HOLDING_SHARE);
        return off.subtract(way.scale(along)).lengthSqr() + past * past <= ServerFlightHandler.HOLDING_BY_A_SHIP * ServerFlightHandler.HOLDING_BY_A_SHIP;
    }

    /** Whether a body is nearly still {@code now}, or was {@code atDown}, as the thrust-down key went down {@code held} ticks ago, no more than {@link #GRACE_TICKS}. */
    static boolean still(FlightTracker.Moved now, FlightTracker.Moved atDown, int held, Vec3 against) {
        return still(now, against) || held > 0 && held <= GRACE_TICKS && still(atDown, against);
    }

    /** Whether {@code player} is nearly still against the block at {@code pos}, and so its vessel if it is part of one. */
    static boolean still(Player player, BlockPos pos) {
        SubLevel ship = Ships.shipAt(player.level(), pos);
        Vec3 against = ship == null ? Vec3.ZERO : ShipMotion.secondAt(player.level(), ship, player.position());
        FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
        return still(tracker.moved(player.position()), tracker.atDown(), tracker.downTicks(), against);
    }

    /**
     * Whether {@code stack}, used by a sneaking player, picks up {@code state} by Create's rules: its own wrench takes its wrenchable blocks and
     * those in its {@code wrench_pickup} tag, another mod's ({@code #c:tools/wrench}) the wrenchable ones.
     */
    private static boolean picksUp(ItemStack stack, BlockState state) {
        boolean wrenchable = state.getBlock() instanceof IWrenchable;
        return AllItems.WRENCH.isIn(stack) ? wrenchable || AllBlockTags.WRENCH_PICKUP.matches(state) : wrenchable && stack.is(Tags.Items.TOOLS_WRENCH);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (player.isShiftKeyDown() || !player.getData(ModAttachments.FLIGHT_INPUT).down() || !picksUp(event.getItemStack(), state) || !MayBuild.at(player, event.getLevel(), event.getPos())) {
            return;
        }
        if (still(player, event.getPos())) {
            if (event.getLevel().isClientSide) {
                // The hand swings and the server does the rest, as with any sneaking wrench: the game's own player here would not show the sneak
                // to Create's listeners, and one of them would open a machine's settings.
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            player.getData(ModAttachments.FLIGHT_TRACKER).wrenchSneaks = true;
            player.setShiftKeyDown(true);
        } else if (!event.getLevel().isClientSide && !CoverFrame.answersInFlight(state)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wrench_in_flight"), true);
        }
    }

    /** Last of all, and told of a refused click too, so that the sneak always ends with it. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onClicked(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
        if (event.getLevel().isClientSide || !tracker.wrenchSneaks) {
            return;
        }
        tracker.wrenchSneaks = false;
        player.setShiftKeyDown(false);
        if (!event.isCanceled() && event.getUseItem() != TriState.FALSE) {
            event.setCanceled(true);
            event.setCancellationResult(FlightSneakUse.useSneaking(player, event.getItemStack(), new UseOnContext(player, event.getHand(), event.getHitVec())));
        }
    }

    /** No sneak outlives its tick: a listener that throws ends a click before {@link #onClicked}. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
        if (tracker.wrenchSneaks) {
            tracker.wrenchSneaks = false;
            player.setShiftKeyDown(false);
        }
    }

    /** A client notes its own body's moves, once a tick, as the server does ({@link ServerFlightHandler}), so that both judge a click alike. */
    public static void noteOnClient(Player player) {
        FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
        tracker.thrustDown(player.getData(ModAttachments.FLIGHT_INPUT).down(), player.position());
        tracker.saw(player.position());
    }
}
