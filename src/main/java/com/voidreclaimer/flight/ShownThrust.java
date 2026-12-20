package com.voidreclaimer.flight;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What others see of a player's thrusters (the known issue of a player's trail and thruster sound shown only to itself): flight runs on
 * each player's own client, and another client knows neither its keys nor whether its thrusters may fire (energy and the thruster switch
 * are the owner's alone). So the server, which hears the keys ({@link com.voidreclaimer.network.ThrustInputPayload}), sets {@link
 * ModAttachments#SHOWN_THRUST} each tick it changes: the direction keys while the thrusters fire, else none, sent to those who see it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShownThrust {
    private ShownThrust() {}

    /** The direction keys others are shown: the held ones while the thrusters are active and powered, else none. */
    public static FlightInput of(Player player) {
        FlightInput input = player.getData(ModAttachments.FLIGHT_INPUT);
        if (!input.isThrusting() || !ThrusterFlight.isActive(player) || !Energy.canPowerSystems(player)) {
            return FlightInput.NONE;
        }
        return input.keysOnly();
    }

    /** Sent to everyone who sees the player, never to the player: its client sets its own keys and would hear them late. */
    public static boolean sendsTo(IAttachmentHolder holder, ServerPlayer to) {
        return holder != to;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightInput shown = of(player);
            // Setting it sends it, so only a change is set.
            if (!shown.equals(player.getData(ModAttachments.SHOWN_THRUST))) {
                player.setData(ModAttachments.SHOWN_THRUST, shown);
            }
        }
    }
}
