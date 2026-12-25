package com.voidreclaimer.hull;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.BlockWornEvent;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.api.event.ShipTornByBlackHoleEvent;
import com.voidreclaimer.ship.Ships;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Each vessel's alarm, by Sable's id for the vessel: a panel sounds it, and so does damage (a crash, a black hole, or wear by anything but weather,
 * which wears a hull on Earth all the time). The {@link AlarmLightBlock Alarm Lights} aboard ask it each step, so nothing searches a hull. Not saved: a
 * damage alarm ends with the server, and a panel that was on calls again.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipAlarms {
    private static final Map<UUID, AlarmTimes> ALARMS = new HashMap<>();

    private ShipAlarms() {}

    /** The alarm of the vessel {@code pos} is aboard, or null off any vessel. */
    @Nullable
    static AlarmTimes aboard(ServerLevel level, BlockPos pos) {
        UUID ship = Ships.idAt(level, pos);
        return ship == null ? null : ALARMS.computeIfAbsent(ship, id -> new AlarmTimes());
    }

    /** Whether the alarm sounds aboard the vessel {@code pos} is on. */
    public static boolean sounds(ServerLevel level, BlockPos pos) {
        UUID ship = Ships.idAt(level, pos);
        AlarmTimes alarm = ship == null ? null : ALARMS.get(ship);
        return alarm != null && alarm.sounds(level.getGameTime());
    }

    private static void hit(ServerLevel level, @Nullable UUID ship) {
        int ticks = Config.ALARM_SECONDS.get() * 20;
        if (ship != null && ticks > 0) {
            ALARMS.computeIfAbsent(ship, id -> new AlarmTimes()).hit(level.getGameTime(), ticks);
        }
    }

    /** Heard last, so a block an addon keeps sounds nothing. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCrash(ShipCrashEvent event) {
        // One that wears is told of by onBlockWorn, once it has.
        if (event.getStages() == 0) {
            hit(event.getLevel(), Ships.idAt(event.getLevel(), event.getPos()));
        }
    }

    @SubscribeEvent
    static void onBlockWorn(BlockWornEvent event) {
        if (!BlockWearStage.WEATHER.equals(event.getCause())) {
            hit(event.getLevel(), event.getShip());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipTorn(ShipTornByBlackHoleEvent event) {
        hit(event.getLevel(), event.getShip());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ALARMS.clear();
    }
}
