package com.voidreclaimer.dyson;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.network.SwarmStatusPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Swarm Uplink: the sensor module that reads the Dyson swarm onto the HUD (the Dyson plan's {@code swarm-hud-module}; rows
 * {@code n1206f-swarm-names} and {@code -prices}). While fitted and powered it tells its wearer, once a second when it changes, the live
 * satellites, the tier and the next flare: the seconds until a flare the swarm watches for ({@code #void_reclaimer:swarm_watched}) starts
 * while its warning runs, or the seconds one that has started has left, in the wearer's own level. It drains nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SwarmUplink {
    private static final int EVERY_TICKS = 20;
    /** What each player was last told. Server thread only. */
    private static final PlayerCache<SwarmStatusPayload> TOLD = PlayerCache.create("swarm uplink");

    private SwarmUplink() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/swarm_uplink} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.SWARM_UPLINK_MODULES));
    }

    /** The next flare as an Uplink reads it: seconds until it starts, or seconds it has left. */
    public record Flare(int in, int left) {
        public static final Flare NONE = new Flare(0, 0);
    }

    /** The flare a level's weather {@code state} holds, when the swarm watches for its kind ({@code watched}); none for any other weather. */
    public static Flare flare(WeatherState state, boolean watched) {
        if (!watched) {
            return Flare.NONE;
        }
        if (state.warning()) {
            return new Flare(state.warningLeft(), 0);
        }
        return state.active() ? new Flare(0, state.activeLeft()) : Flare.NONE;
    }

    /** What an Uplink reads from {@code sphere} and a flare: the live count, the tier and the flare. */
    public static SwarmStatusPayload.Status status(DysonSphereData sphere, Flare flare) {
        return new SwarmStatusPayload.Status(sphere.satellites(), sphere.tier(), flare.in(), flare.left());
    }

    /** The flare in {@code level}'s weather, if the swarm watches for it. */
    static Flare flare(ServerLevel level) {
        WeatherState state = SpaceWeatherTicker.of(level);
        boolean watched = state.weather().flatMap(id -> SpaceWeatherTicker.registry(level)
                .getHolder(ResourceKey.create(SpaceWeatherTicker.registry(level).key(), id)))
                .map(holder -> holder.is(ModTags.SWARM_WATCHED)).orElse(false);
        return flare(state, watched);
    }

    /** What {@code player} is told this second: none without a powered Uplink, else the swarm and the flare in its level. */
    public static SwarmStatusPayload reading(ServerPlayer player) {
        if (!has(player) || !Energy.canPowerSystems(player)) {
            return SwarmStatusPayload.NONE;
        }
        return new SwarmStatusPayload(Optional.of(status(DysonSphereData.of(player.serverLevel()), flare(player.serverLevel()))));
    }

    /** One second for every player: each is sent its reading when it changed; one never told anything and still reading none is sent nothing. */
    public static void tell(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SwarmStatusPayload now = reading(player);
            SwarmStatusPayload was = TOLD.get(player.getUUID());
            if (!now.equals(was) && (was != null || !now.equals(SwarmStatusPayload.NONE))) {
                TOLD.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, now);
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            tell(event.getServer());
        }
    }
}
