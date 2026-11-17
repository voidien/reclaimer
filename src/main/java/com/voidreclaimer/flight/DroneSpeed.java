package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A flown drone's top speed: the drone's own, {@code helper.speed} (drone takeover PR 3), which {@link Handling#of} caps a drone body at. The
 * server reads its config; the client reads the number the server syncs ({@link ModAttachments#DRONE_SPEED}), sent on the first tick and again
 * whenever the config changes, since the common config of a server need not match its client's.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DroneSpeed {
    private DroneSpeed() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    /** Syncs the server's drone speed to {@code player}'s client, when it differs from the number last sent. */
    public static void send(ServerPlayer player) {
        float speed = Config.HELPER_SPEED.get().floatValue();
        if (player.getData(ModAttachments.DRONE_SPEED) != speed) {
            player.setData(ModAttachments.DRONE_SPEED, speed);
        }
    }

    /** The drone speed in blocks a tick as {@code player}'s side knows it: the config on the server, the synced number on the client. */
    public static double of(Player player) {
        return player.level().isClientSide() ? player.getData(ModAttachments.DRONE_SPEED) : Config.HELPER_SPEED.get();
    }
}
