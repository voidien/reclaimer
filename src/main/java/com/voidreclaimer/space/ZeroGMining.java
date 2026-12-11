package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Vanilla divides a player's mining speed by 5 when they are not standing on something. In zero-G nobody ever is, so
 * every block took five times as long: a Scaffold about six seconds and a Tether Anchor eleven by hand. Where there is
 * no gravity the penalty is undone, so mining is as fast as on the ground. A body its own thrusters hold up where there is
 * gravity (hovering over ruined Earth, or in a Gravity Generator's field) is not standing on anything either, and digs as fast
 * (the owner's answer of 2026-11-23, row n1123n-hover-dig-speed: a hovering Mech took 9 to 10 seconds for a block of Ashen
 * Slag that takes 2 standing). A body that only falls, a Mech whose thrusters are not engaged or any body out of power, keeps
 * vanilla's penalty.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ZeroGMining {
    /** Vanilla's divisor for a player who is not on the ground. */
    public static final float AIRBORNE_PENALTY = 5f;

    private ZeroGMining() {}

    /** High priority, so the tool modules and the asteroid rules (which set or zero the speed) see the corrected value. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onBreakSpeedTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ZERO_G_MINING_BREAK_SPEED_ON_CLIENT, framed);
    }

    private static void onBreakSpeedTimed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (!player.onGround() && (event.getPosition().filter(pos -> ZeroGravity.isZeroG(player.level(), pos)).isPresent() || heldUp(player))) {
            event.setNewSpeed(event.getNewSpeed() * AIRBORNE_PENALTY);
        }
    }

    /** Whether the body's own thrusters carry it right now: it moves by them ({@link ThrusterFlight#isActive}) and has the power to. */
    static boolean heldUp(Player player) {
        return ThrusterFlight.isActive(player) && Energy.canPowerSystems(player);
    }
}
