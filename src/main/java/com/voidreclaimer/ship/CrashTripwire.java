package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/**
 * The crash code's trip-wire (the owner's Build it on n1218k-idea-crash-tripwire): an error thrown in a handler of
 * {@link ShipCrash}, {@link CrashFx}, {@link CrashReport} or {@link ClosingWarning} is caught, counted by where it was
 * thrown, logged with its stack the first time at each place, and told once in chat to the operators online; the
 * rest of the tick goes on (one ship's error skips that ship only). {@code /void_reclaimer debug crasherrors} lists
 * them. On the GameTest server the error is still thrown after it is counted, so a test fails on it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CrashTripwire {
    /** Each place that threw: how often, and the first and last error with the tick it came. */
    public record Trip(String where, int count, String first, long firstTick, String last, long lastTick) {
        Trip again(String error, long tick) {
            return new Trip(where, count + 1, first, firstTick, error, tick);
        }
    }

    private static final Map<String, Trip> TRIPS = new LinkedHashMap<>();
    private static boolean told;

    private CrashTripwire() {}

    /** Runs {@code body}; an error it throws is counted under {@code where} and, but on the GameTest server, not thrown on. */
    public static void guard(MinecraftServer server, String where, Runnable body) {
        guard(server, where, body, GameTestHooks.isGametestEnabled());
    }

    static void guard(MinecraftServer server, String where, Runnable body, boolean throwOn) {
        try {
            body.run();
        } catch (RuntimeException e) {
            long tick = server.getTickCount();
            boolean firstHere = trip(where, e, tick);
            if (firstHere) {
                VoidReclaimer.LOGGER.error("Crash code threw in {} at tick {} (caught; /void_reclaimer debug crasherrors lists them)", where, tick, e);
            } else {
                VoidReclaimer.LOGGER.warn("Crash code threw in {} again at tick {}: {}", where, tick, describe(e));
            }
            if (!told) {
                told = true;
                Component line = Component.literal("[Void Reclaimer] Crash code threw in " + where + ": " + describe(e)
                        + ". It was caught; /void_reclaimer debug crasherrors lists every such error.");
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (player.hasPermissions(2)) {
                        player.sendSystemMessage(line);
                    }
                }
            }
            if (throwOn) {
                throw e;
            }
        }
    }

    /** Counts one error at {@code where}; true when it is the first there. */
    static boolean trip(String where, RuntimeException e, long tick) {
        String error = describe(e);
        Trip before = TRIPS.get(where);
        TRIPS.put(where, before == null ? new Trip(where, 1, error, tick, error, tick) : before.again(error, tick));
        return before == null;
    }

    static String describe(Throwable e) {
        String message = e.getMessage();
        return e.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }

    /** Every place that threw since the server started, in the order they first did. */
    public static List<Trip> trips() {
        return List.copyOf(TRIPS.values());
    }

    /** The readout's lines. */
    public static List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (TRIPS.isEmpty()) {
            lines.add("No errors in crash code (ShipCrash, CrashFx, CrashReport, ClosingWarning) since the server started.");
            return lines;
        }
        int total = TRIPS.values().stream().mapToInt(Trip::count).sum();
        lines.add(total + " error" + (total == 1 ? "" : "s") + " in crash code, caught, at " + TRIPS.size() + " place" + (TRIPS.size() == 1 ? "" : "s")
                + " (the stack of each place's first is in the log):");
        for (Trip trip : TRIPS.values()) {
            lines.add(trip.where() + ": " + trip.count() + "x; first at tick " + trip.firstTick() + ": " + trip.first()
                    + (trip.count() > 1 ? "; last at tick " + trip.lastTick() + ": " + trip.last() : ""));
        }
        return lines;
    }

    /** Forgets every error, and tells the operators again at the next. */
    public static void clear() {
        TRIPS.clear();
        told = false;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }
}
