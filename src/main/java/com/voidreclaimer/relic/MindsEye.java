package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.RelicScanPayload;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * An old part: an earlier AI's eye, which watches all the time. It works as an Ore Prospector at twice the range and keeps a Relic Scanner's marks
 * up to date for nothing, and it drains energy as long as it is fitted, whether you look or not.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MindsEye {
    private static final int EVERY_TICKS = 20;
    private static final int SECONDS_BETWEEN_MARKS = 5;

    private MindsEye() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/minds_eye} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.MINDS_EYE_MODULES));
    }

    /** One second of a fitted eye: the drain, and its marks every few seconds while there is power for them. */
    public static void second(ServerPlayer player, int seconds) {
        Energy.consume(player, Config.RELIC_EYE_ENERGY.get().floatValue());
        if (seconds % SECONDS_BETWEEN_MARKS == 0 && Energy.canPowerSystems(player)) {
            PacketDistributor.sendToPlayer(player, new RelicScanPayload.Result(RelicScanner.scan(player.serverLevel(), player.blockPosition(), Config.RELIC_SCAN_RANGE.get())));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            int seconds = event.getServer().getTickCount() / EVERY_TICKS;
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (has(player)) {
                    second(player, seconds);
                }
            }
        }
    }
}
