package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * What the server last told each player, kept for as long as the player is there (the owner's ideas {@code n1119i-near-sender} and
 * {@code i112}, taken as "a helper and the two senders", 2026-11-21). A sender that sends a player only what changed keeps one of these:
 * {@code GravitySync}, {@code SpinSync}, and the black-hole senders ({@code BlackHoleSight}, {@code BlackHoleWatch}, {@code Gravimeter},
 * {@code BlackHoleEdge}), and the HUD pins' points ({@code PinPlaces}). Every cache made with {@link #create} forgets a player who logs out, so that a player who comes back is told
 * everything again (its game forgot it all as it left), and is emptied when the server stops, so a cache never carries one world's
 * players into the next in a game that opens another.
 *
 * <p>One subscriber here clears every cache, so a sender has no listeners of its own to forget. Server thread only, as the senders'
 * ticks and these events are; a cache made from another thread is still registered safely. The clearing itself names no game object but a UUID,
 * so it is unit tested ({@link #forgetEverywhere}, {@link #clearEverything}).
 *
 * <p>Every cache has a name, so {@code debug playercaches} ({@code debug/PlayerCachesReadout}) can say which sender holds whom
 * ({@link #rows}), the owner's idea {@code t1121a-playercache-readout}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PlayerCache<T> {
    /** Every cache {@link #create made}, for as long as the game runs: a cache is held by its sender's static field. */
    private static final List<PlayerCache<?>> ALL = new CopyOnWriteArrayList<>();

    private final String name;
    private final Map<UUID, T> told = new HashMap<>();

    private PlayerCache(String name) {
        this.name = name;
    }

    /**
     * A new cache called {@code name} (the sender's, as {@code debug playercaches} shows it), forgotten per player at logout and emptied
     * at the server's stop. Keep it in a static final field.
     */
    public static <T> PlayerCache<T> create(String name) {
        PlayerCache<T> cache = new PlayerCache<>(name);
        ALL.add(cache);
        return cache;
    }

    /** What {@code player} was last told, or null when it has been told nothing since it came. */
    @Nullable
    public T get(UUID player) {
        return told.get(player);
    }

    /** Records that {@code player} was told {@code value}, and gives what it was told before, or null. */
    @Nullable
    public T put(UUID player, T value) {
        return told.put(player, value);
    }

    /** Forgets what {@code player} was told, and gives it, or null. */
    @Nullable
    public T remove(UUID player) {
        return told.remove(player);
    }

    /** A copy of the players that have something recorded, safe to walk while the cache changes. */
    public Set<UUID> players() {
        return Set.copyOf(told.keySet());
    }

    /** How many players have something recorded. */
    public int size() {
        return told.size();
    }

    /** One cache as {@code debug playercaches} reads it: its name and the players it holds something for. */
    public record Row(String name, Set<UUID> players) {}

    /** Every cache made so far, in the order they were made, each with a copy of the players it holds something for. */
    public static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (PlayerCache<?> cache : ALL) {
            rows.add(new Row(cache.name, Set.copyOf(cache.told.keySet())));
        }
        return rows;
    }

    /** Forgets {@code player} in every cache: a player who logs out is told everything again when it comes back. */
    static void forgetEverywhere(UUID player) {
        for (PlayerCache<?> cache : ALL) {
            cache.told.remove(player);
        }
    }

    /** Empties every cache. */
    static void clearEverything() {
        for (PlayerCache<?> cache : ALL) {
            cache.told.clear();
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        forgetEverywhere(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        clearEverything();
    }
}
