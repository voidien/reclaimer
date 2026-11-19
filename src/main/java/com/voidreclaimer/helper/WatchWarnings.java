package com.voidreclaimer.helper;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.WatchDroneWarningEvent;
import com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.weather.DebrisRock;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.StormScanner;
import com.voidreclaimer.weather.WeatherState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A watch drone's second at its pad (the watch drone, PR 2, 2026-11-19, the Watch Drone Calls page as recommended): it looks at its
 * level's weather and at the debris rocks round the place it watches ({@link WatchSight}), and tells each change, once, to whoever hears:
 * its owner where the relay network reaches them (the far-screens rule, {@link Signal#fromBody}), and anyone within its watch. An addon
 * may stop a warning ({@link WatchDroneWarningEvent}); a computer at the pad that listens is told too ({@code vr_watch}), and the pad gives a
 * redstone signal while there is something to tell ({@link WatchSight#signal}). It only warns.
 */
public final class WatchWarnings {
    private static final String KEY = "message.void_reclaimer.helper.watch.";

    private WatchWarnings() {}

    /** One second of watching from {@code pad}, a loaded Charging Pad. */
    static void second(ServerLevel level, HelperDrone drone, BlockPos pad) {
        Vec3 place = Ships.worldCentre(level, pad);
        if (place == null) {
            return;
        }
        double range = Config.HELPER_WATCH_RANGE.get();
        WeatherState state = SpaceWeatherTicker.of(level);
        Optional<Kind> stage = WatchSight.stage(state, StormScanner.LEAD_SECONDS);
        Optional<Kind> news = WatchSight.news(drone.watchSeen(), stage);
        Optional<ResourceLocation> weather = state.weather().or(drone::watchWeather);
        drone.watchSaw(stage, state.weather().isPresent() ? state.weather() : stage.isPresent() ? drone.watchWeather() : Optional.empty());
        news.ifPresent(kind -> warn(level, drone, pad, place, range, kind, kind == Kind.FORMING ? Optional.empty() : weather,
                WatchSight.seconds(state, stage), 0));

        // Entity lookups read only loaded chunks' entities, so this loads nothing (helper/CLAUDE.md).
        int onCourse = level.getEntitiesOfClass(DebrisRock.class, new AABB(place, place).inflate(range * 2),
                rock -> WatchSight.onCourse(rock.position(), rock.getDeltaMovement(), rock.ticksLeft(), place, range)).size();
        WatchSight.Rocks rocks = drone.watchRocks().next(onCourse);
        if (drone.watchRocks().news(rocks)) {
            warn(level, drone, pad, place, range, Kind.ROCKS, Optional.empty(), 0, onCourse);
        }
        drone.watchRocks(rocks);
        // The pad's redstone (PR 3): set here, given to its neighbours by the pad's own tick, so the drone never touches a block beyond it.
        if (level.getBlockEntity(pad) instanceof ChargingPadBlockEntity padEntity) {
            padEntity.watch(level.getGameTime(), WatchSight.signal(stage, rocks.told()));
        }
    }

    private static void warn(ServerLevel level, HelperDrone drone, BlockPos pad, Vec3 place, double range, Kind kind, Optional<ResourceLocation> weather,
                             int seconds, int rocks) {
        if (NeoForge.EVENT_BUS.post(new WatchDroneWarningEvent(level, drone, pad, kind, weather, seconds, rocks)).isCanceled()) {
            return;
        }
        Component line = line(level, pad, kind, weather, seconds, rocks);
        for (ServerPlayer player : hearers(level, drone, place, range)) {
            player.displayClientMessage(line, true);
        }
    }

    /** The line a warning reads, naming the pad so a player with several watch drones knows which. */
    static Component line(ServerLevel level, BlockPos pad, Kind kind, Optional<ResourceLocation> weather, int seconds, int rocks) {
        String at = pad.getX() + " " + pad.getY() + " " + pad.getZ();
        String key = KEY + kind.name().toLowerCase(Locale.ROOT);
        return switch (kind) {
            case FORMING -> Component.translatable(key, at, seconds);
            case ROCKS -> Component.translatable(key, at, rocks);
            case WARNING, ACTIVE -> Component.translatable(key, at, name(level, weather), seconds);
            case OVER -> Component.translatable(key, at, name(level, weather));
        };
    }

    private static Component name(ServerLevel level, Optional<ResourceLocation> weather) {
        return weather.flatMap(SpaceWeatherTicker.registry(level)::getOptional).flatMap(found -> found.name())
                .orElse(Component.translatable("hud.void_reclaimer.weather.unnamed"));
    }

    /** Who hears a watch drone: everyone within {@code range} of the place it watches, and its owner wherever the network reaches them. */
    static List<ServerPlayer> hearers(ServerLevel level, HelperDrone drone, Vec3 place, double range) {
        List<ServerPlayer> hear = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(place) <= range * range) {
                hear.add(player);
            }
        }
        if (drone.owner() != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(drone.owner());
            if (owner != null && !hear.contains(owner) && Signal.fromBody(owner, level.dimension(), place).reachable()) {
                hear.add(owner);
            }
        }
        return hear;
    }
}
