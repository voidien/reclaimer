package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The swarm's power and the dishes that share it, once a server tick. A Swarm Dish that sees the sun says so in its own tick
 * ({@link #seeing}); at the tick's end their count is what the swarm's power ({@link SwarmDishRules#swarmPower}) is shared among in the
 * next tick. Only loaded dishes count: one whose chunk does not tick is not counted and takes nothing. Every dimension shares the one
 * swarm. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SwarmDishes {
    /** The dishes that saw the sun this tick, held weakly. */
    private static final Set<SwarmDishBlockEntity> SEEING = Collections.newSetFromMap(new WeakHashMap<>());
    /** How many saw the sun last tick: what this tick's power is shared among. */
    private static int sharing;
    /** The swarm's power this tick, in Forge Energy a tick for every dish together. */
    private static long power;

    private SwarmDishes() {}

    /** A dish that sees the sun takes part this tick. */
    static void seeing(SwarmDishBlockEntity dish) {
        SEEING.add(dish);
    }

    /** One dish's share this tick: the swarm's power over the dishes that saw the sun last tick (itself among them, at the least). */
    public static int share() {
        return SwarmDishRules.share(power, Math.max(1, sharing));
    }

    /** How many dishes share the swarm's power now. */
    public static int sharing() {
        return sharing;
    }

    /** The swarm's whole power now, in Forge Energy a tick: every light satellite at the tier's rate. */
    public static long power() {
        return power;
    }

    /** The light satellites: the live ones (a mapping share comes with the split). */
    public static long lightSatellites(DysonSphereData sphere) {
        return sphere.satellites();
    }

    /** The swarm's power from {@code sphere} with the config's rate. */
    public static long power(DysonSphereData sphere) {
        return SwarmDishRules.swarmPower(lightSatellites(sphere), sphere.tier(), Config.DYSON_DISH_FE_PER_SATELLITE.get());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        MinecraftServer server = event.getServer();
        power = power(DysonSphereData.of(server));
    }

    @SubscribeEvent
    static void onServerTickEnd(ServerTickEvent.Post event) {
        sharing = SEEING.size();
        SEEING.clear();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SEEING.clear();
        sharing = 0;
        power = 0;
    }
}
