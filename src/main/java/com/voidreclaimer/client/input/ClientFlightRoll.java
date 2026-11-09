package com.voidreclaimer.client.input;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Rolling in flight, Space Engineers style (held bodies, plan step 2.10). While thrusters are on, the Roll Left and Roll Right keys (Q and E)
 * roll the body about its view at the config's roll rate ({@link ThrusterFlight#rollPerTick}); the roll is the player's
 * {@link ModAttachments#FLIGHT_ROLL}, which thrust follows ({@link ThrusterFlight#attitude}; a big body's thrust and boxes follow it at its turn rate), the camera draws
 * ({@code client/camera/FlightCamera}) and the mouse turns by ({@link #turn}). Vanilla's drop and inventory keys step aside in flight where
 * they share a key with a roll key, as at the Helm, and the Inventory key opens the inventory. Off thrusters the roll is let go at once,
 * and the camera eases from it ({@code client/camera/CameraSettle}). Taking off from a vessel's field, the body keeps the frame's up as its
 * own, rolled to match it ({@link FlightAttitude#rollToward}, plan step 2.11), so neither the view nor the thrust jumps.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientFlightRoll {
    /** The roll as the tick began, so the camera can draw between ticks. */
    private static float lastRoll;
    /** Whether the player was on thrusters last tick. */
    private static boolean wasFlying;
    /** The frame's up in the world last tick, while held; null when not held. */
    private static Vec3 heldUp;

    private ClientFlightRoll() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            lastRoll = 0f;
            wasFlying = false;
            heldUp = null;
            return;
        }
        float roll = player.getData(ModAttachments.FLIGHT_ROLL);
        boolean flying = ThrusterFlight.isActive(player);
        if (flying && !wasFlying && heldUp != null && ClientConfig.SHIP_VIEW_ROLL.get()) {
            // Taken off from a frame whose floor the view was level with: keep it level, and thrust along it.
            roll = FlightAttitude.rollToward(player.getYRot(), player.getXRot(), heldUp, 0f);
            player.setData(ModAttachments.FLIGHT_ROLL, roll);
        }
        wasFlying = flying;
        heldUp = Holds.worldUp(player);
        lastRoll = roll;
        if (!flying) {
            if (roll != 0f) {
                player.setData(ModAttachments.FLIGHT_ROLL, 0f);
            }
            lastRoll = 0f;
            return;
        }
        if (mc.screen != null) {
            return;
        }
        for (KeyMapping vanilla : List.of(mc.options.keyDrop, mc.options.keyInventory)) {
            if (vanilla.same(ModKeyMappings.FLY_ROLL_LEFT) || vanilla.same(ModKeyMappings.FLY_ROLL_RIGHT)) {
                while (vanilla.consumeClick()) {
                    // drained: this press was a roll
                }
            }
        }
        int axis = (ModKeyMappings.FLY_ROLL_RIGHT.isDown() ? 1 : 0) - (ModKeyMappings.FLY_ROLL_LEFT.isDown() ? 1 : 0);
        if (axis != 0) {
            float next = new FlightAttitude(0f, 0f, roll).roll(axis * ThrusterFlight.rollPerTick(player)).roll();
            player.setData(ModAttachments.FLIGHT_ROLL, next);
        }
    }

    /** The local player's roll as drawn {@code partial} of the way through this tick, in degrees. */
    public static float roll(LocalPlayer player, float partial) {
        float now = player.getData(ModAttachments.FLIGHT_ROLL);
        return lastRoll + Mth.wrapDegrees(now - lastRoll) * partial;
    }

    /**
     * Turns a flyer's view by the mouse's movement, in degrees, the way its rolled screen shows ({@link FlightAttitude#mouseTurn}: about
     * the body's own axes, or with {@code camera.freeFlightTurn} off about the world's up), as vanilla's {@code Entity.turn} would have:
     * the last tick's angles and roll move with it, so nothing jumps between ticks, even where a loop over the top turns the yaw and
     * roll half round. False, with nothing done, when the player isn't on thrusters, or isn't rolled with the level turn: vanilla's turn
     * is then the same.
     */
    public static boolean turn(LocalPlayer player, double yaw, double pitch) {
        if (!ThrusterFlight.isActive(player)) {
            return false;
        }
        float roll = player.getData(ModAttachments.FLIGHT_ROLL);
        boolean free = ClientConfig.FREE_FLIGHT_TURN.get();
        if (roll == 0f && !free) {
            return false;
        }
        FlightAttitude next = new FlightAttitude(player.getYRot(), player.getXRot(), roll).mouseTurn(free, yaw, pitch);
        float turnYaw = next.yaw() - player.getYRot();
        float turnPitch = next.pitch() - player.getXRot();
        player.setYRot(next.yaw());
        player.setXRot(next.pitch());
        player.yRotO += turnYaw;
        player.xRotO = Mth.clamp(player.xRotO + turnPitch, -90f, 90f);
        if (next.roll() != roll) {
            // The free turn rolls the view while yawing at a pitch: the camera draws from the last tick's roll moved the same way.
            lastRoll += Mth.wrapDegrees(next.roll() - roll);
            player.setData(ModAttachments.FLIGHT_ROLL, next.roll());
        }
        return true;
    }
}
