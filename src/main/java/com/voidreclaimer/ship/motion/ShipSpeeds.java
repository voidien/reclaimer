package com.voidreclaimer.ship.motion;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Each ship's last speeds and place in one level, so a ship that comes back gets its speeds again (the owner's ask of 2026-11-08): pure,
 * no Sable or game state, so it is unit tested. Sable freezes a ship whose chunks unload and wakes it when they load again, where it was,
 * but with about 90% of its speed (`docs/design/plans.md`, the black hole spikes), so an orbit sank a little each time. {@link ShipResume}
 * tells it each step which ships were there, where and how fast; a ship that was away last step and has speeds here has come back, and
 * gets them only if it comes back where they were taken ({@link #samePlace}): after a crash Sable may wake it at an older place, where
 * those speeds would point it wrong. A ship removed for good is forgotten ({@link #forget}). Kept by when each ship was last seen: past
 * {@link #MOST} ships, the one seen longest ago goes (a level with more ships than that loaded at once keeps only the last seen). A
 * pinned ship's row (a station's, seen as one, or any ship's that has had Sable's force-load ticket, kept pinned for good) is kept apart and
 * never goes for room, so a station or a Relay's ship left unloaded long, in a world of many other ships, still wakes with its own speed
 * (the owner's answers n1129d-bh5-pin-speeds and n1129h-pin-ticketed). Saved with the level, pins and time stamps too
 * (the game tick a row was true at, for the catch-up, n1129d-bh5-catch-up; a row saved without one, or with one of another tag kind, has
 * none and never catches up), so the speeds also outlast a restart: after a load every ship counts as come back.
 */
public final class ShipSpeeds {
    /** How many ships it remembers; a level with more loaded at once still keeps them all, as they are seen every step. */
    static final int MOST = 4096;

    /** How far, in blocks, a ship may come back from where its speeds were taken and still get them. */
    static final double SAME_PLACE = 0.5;

    /** A row's {@link Speeds#tick} when it has no time stamp: saved before stamps were, so it never catches up. In memory only, never saved. */
    public static final long NO_STAMP = Long.MIN_VALUE;

    /**
     * Speeds in the world's axes, linear in blocks a second, then angular in radians a second, where the ship was when they were taken
     * (its pose's position), and the game tick at which they were true ({@code tick}, the level's game time; {@link #NO_STAMP} for a row
     * saved before stamps were). The stamp is for an orbit that was unloaded to catch up when it loads (black holes Phase 5, the owner's
     * answer {@code n1129d-bh5-catch-up}: "a time stamp in the saved rows").
     */
    public record Speeds(double vx, double vy, double vz, double wx, double wy, double wz, double x, double y, double z, long tick) {
        /** A row with no time stamp. */
        public Speeds(double vx, double vy, double vz, double wx, double wy, double wz, double x, double y, double z) {
            this(vx, vy, vz, wx, wy, wz, x, y, z, NO_STAMP);
        }

        /** Whether it has a time stamp. Ask this, or {@link #awayTicks}, before any arithmetic on {@link #tick}: {@link #NO_STAMP} overflows. */
        public boolean stamped() {
            return tick != NO_STAMP;
        }
    }

    /**
     * How many whole ticks {@code row} was away by game tick {@code now}, not counting the tick about to run: -1 for a row with no time
     * stamp (it never catches up), 0 for one seen last tick or later. A pure count, for the catch-up. It counts right only from before
     * the step of tick {@code now} ({@code ShipResume.arrive} at the step's start); a ship that comes back after the step (its body was
     * not ready before it) has had tick {@code now}'s step already, and is one tick less behind.
     */
    public static long awayTicks(Speeds row, long now) {
        if (!row.stamped()) {
            return -1;
        }
        return Math.max(0, now - row.tick() - 1);
    }

    /** What a Vessel Sensor tells of a ship that is put away ({@code station/SensorContacts}): its longest side in blocks, and whether it is a loose rock. */
    public record Look(float across, boolean rock) {
        /** A ship whose row was saved before looks were kept. */
        public static final Look UNKNOWN = new Look(0, false);
    }

    /** A ship that is put away: where it was when last seen, and how it looked. */
    public record Stored(UUID ship, double x, double y, double z, Look look) {}

    /** By when each was last seen, oldest first (access order). */
    private final LinkedHashMap<UUID, Speeds> speeds = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Speeds> eldest) {
            if (size() > MOST) {
                looks.remove(eldest.getKey());
                return true;
            }
            return false;
        }
    };
    /** Pinned ships' rows, never evicted: kept apart from {@link #speeds}, so its cap counts only the others. A ship is in one or the other. */
    private final LinkedHashMap<UUID, Speeds> pinned = new LinkedHashMap<>();
    /**
     * Ships kept pinned for good once they had a chunk ticket (a lit Relay or an Uplink Seat aboard; the owner's answer
     * {@code n1129h-pin-ticketed}): seen unpinned later, after the ticket is gone, their rows stay pinned. Only a ship removed for good
     * leaves.
     */
    private final Set<UUID> kept = new HashSet<>();
    /** How the ships with a row looked when last seen ({@link #looked}); one saved before looks were kept has none until it is seen again. */
    private final Map<UUID, Look> looks = new HashMap<>();
    /** The ships there last step, and any that came back this step. */
    private final Set<UUID> present = new HashSet<>();

    private Speeds row(UUID ship) {
        Speeds one = pinned.get(ship);
        return one != null ? one : speeds.get(ship);
    }

    /**
     * The speeds to give a ship there this step, when it was away last step and has speeds here; empty otherwise. Asked again in the
     * same step, it has already come back, so it gets nothing twice.
     */
    public Optional<Speeds> arrived(UUID ship) {
        if (!present.add(ship)) {
            return Optional.empty();
        }
        return Optional.ofNullable(row(ship));
    }

    /**
     * Whether {@code ship}, there now, has yet to come back: it has a remembered row and was not there last step nor has come back this
     * step ({@link #arrived}), so its wake, and with it any catch-up it is owed, is still to come. A vessel Sable has just loaded is in
     * this state for the tick or few before the step that hands its speeds back (crew-login-behind).
     */
    public boolean waitsToArrive(UUID ship) {
        return !present.contains(ship) && row(ship) != null;
    }

    /** The speeds last remembered for {@code ship}, for a readout; asking counts as seeing it, for which ships are kept. */
    public Optional<Speeds> remembered(UUID ship) {
        return Optional.ofNullable(row(ship));
    }

    /**
     * What {@code debug orbit} says a vessel would come back with (its remembered {@code row}, at game tick {@code now}): the speed, and
     * how long ago its row was taken, in ticks ("taken 3 ticks ago"), or that it has no time stamp, so it would not catch up; "none"
     * with no row. A read-only readout of the catch-up's input (n1129d-bh5-catch-up).
     */
    public static String comesBackWith(Optional<Speeds> row, long now) {
        if (row.isEmpty()) {
            return "none";
        }
        Speeds s = row.get();
        String speed = String.format(java.util.Locale.ROOT, "%.2f b/s", Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz()));
        if (!s.stamped()) {
            return speed + ", no time stamp";
        }
        long ago = now - s.tick();
        return speed + ", taken " + ago + (ago == 1 ? " tick ago" : " ticks ago");
    }

    /**
     * What {@code debug speeds} says of every remembered row (n1129k-debug-speeds, read only), at game tick {@code now}: a line counting
     * them (evictable, pinned as a station's, pinned for good after a chunk ticket, and how many of their ships are loaded), a line naming
     * the rows kept for good whose ship is not loaded, then a line a row, the evictable ones first, the one seen longest ago first (the
     * next to go for room), then the pinned, up to {@code most} rows. {@code name} names a ship by its id. Reading changes nothing: the
     * rows' order, which says which goes first for room, is left as it was.
     */
    public List<String> readout(long now, java.util.function.Function<UUID, String> name, int most) {
        int stations = 0;
        int loaded = 0;
        List<String> orphans = new java.util.ArrayList<>();
        for (UUID ship : pinned.keySet()) {
            if (!kept.contains(ship)) {
                stations++;
            } else if (!present.contains(ship)) {
                orphans.add(name.apply(ship));
            }
            loaded += present.contains(ship) ? 1 : 0;
        }
        for (UUID ship : speeds.keySet()) {
            loaded += present.contains(ship) ? 1 : 0;
        }
        List<String> lines = new java.util.ArrayList<>();
        lines.add(String.format(java.util.Locale.ROOT,
                "Remembered speeds: %d rows; %d evictable (past %d, the one seen longest ago goes), %d pinned: %d a station's, %d for good after a chunk ticket; %d of their ships loaded now",
                size(), speeds.size(), MOST, pinned.size(), stations, pinned.size() - stations, loaded));
        lines.add(orphans.isEmpty() ? "Kept for good with no loaded ship: none"
                : "Kept for good with no loaded ship: " + orphans.size() + ": " + String.join(", ", orphans.subList(0, Math.min(10, orphans.size())))
                        + (orphans.size() > 10 ? ", and " + (orphans.size() - 10) + " more" : ""));
        int shown = 0;
        for (Map<UUID, Speeds> rows : List.<Map<UUID, Speeds>>of(speeds, pinned)) {
            for (Map.Entry<UUID, Speeds> row : rows.entrySet()) {
                if (shown == most) {
                    lines.add("and " + (size() - shown) + " more rows");
                    return lines;
                }
                UUID ship = row.getKey();
                Speeds s = row.getValue();
                String kind = rows == speeds ? "evictable" : kept.contains(ship) ? "pinned for good (it had a chunk ticket)" : "pinned (a station's)";
                lines.add(String.format(java.util.Locale.ROOT, "%s: %s, %s, at %.0f %.0f %.0f, comes back with %s", name.apply(ship), kind,
                        present.contains(ship) ? "loaded" : "not loaded", s.x(), s.y(), s.z(), comesBackWith(Optional.of(s), now)));
                shown++;
            }
        }
        return lines;
    }

    /** Whether a ship that came back at {@code x, y, z} is where {@code speeds} were taken, so they still fit it. */
    public static boolean samePlace(Speeds speeds, double x, double y, double z) {
        double dx = speeds.x() - x, dy = speeds.y() - y, dz = speeds.z() - z;
        return dx * dx + dy * dy + dz * dz <= SAME_PLACE * SAME_PLACE;
    }

    /** How many of the last ships to wake away from their rows are kept for a readout ({@link #recentMisses}). */
    static final int RECENT_MISSES = 5;

    /** A ship that woke {@code distance} blocks from where its speeds were taken. */
    public record Miss(UUID ship, double distance) {}

    /** Wakes away from their rows since this level was loaded: never saved. */
    private int misses;
    /** The last ships to wake away from their rows, the latest first, each once. */
    private final ArrayDeque<Miss> recentMisses = new ArrayDeque<>();

    /**
     * A ship that came back further than {@link #SAME_PLACE} from where its speeds were taken: it keeps the speed Sable woke it with,
     * about 90%, and nothing else said so (black holes Phase 5, known issue {@code ship-resume-wake-away}). Counted while the level is
     * loaded, never saved; the last {@link #RECENT_MISSES} ships are kept, a ship that misses again moving to the front.
     */
    public void missed(UUID ship, double distance) {
        misses++;
        recentMisses.removeIf(miss -> miss.ship().equals(ship));
        recentMisses.addFirst(new Miss(ship, distance));
        while (recentMisses.size() > RECENT_MISSES) {
            recentMisses.removeLast();
        }
    }

    /** How many wakes away from their rows there have been since the level was loaded ({@link #missed}). */
    public int misses() {
        return misses;
    }

    /** The last ships to wake away from their rows, the latest first. */
    public List<Miss> recentMisses() {
        return List.copyOf(recentMisses);
    }

    /** How far {@code x, y, z} is from where {@code speeds} were taken, in blocks. */
    public static double distance(Speeds speeds, double x, double y, double z) {
        double dx = speeds.x() - x, dy = speeds.y() - y, dz = speeds.z() - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Remembers the speeds a ship there this step ended with; not pinned. */
    public void seen(UUID ship, Speeds now) {
        seen(ship, now, false);
    }

    /**
     * Remembers the speeds a ship there this step ended with; {@code pin} keeps its row however many other ships come after (a station's),
     * and a row seen again unpinned is evictable again, unless the ship is {@linkplain #keepPinned kept pinned}.
     */
    public void seen(UUID ship, Speeds now, boolean pin) {
        if (pin || kept.contains(ship)) {
            speeds.remove(ship);
            pinned.put(ship, now);
        } else {
            pinned.remove(ship);
            speeds.put(ship, now);
        }
    }

    /** Keeps {@code ship}'s row pinned from now on, its ticket gone or not: it had a chunk ticket (n1129h-pin-ticketed). */
    public void keepPinned(UUID ship) {
        kept.add(ship);
        Speeds row = speeds.remove(ship);
        if (row != null) {
            pinned.put(ship, row);
        }
    }

    /** Notes how {@code ship} looks, beside its row: a ship with none is not noted. */
    public void looked(UUID ship, Look look) {
        if (row(ship) != null && Float.isFinite(look.across())) {
            looks.put(ship, look);
        }
    }

    public boolean hasLook(UUID ship) {
        return looks.containsKey(ship);
    }

    /** The remembered ships within {@code reach} blocks of a place that are not {@code loaded}, in no set order. Asking counts as seeing none of them. */
    public List<Stored> stored(double x, double y, double z, double reach, java.util.function.Predicate<UUID> loaded) {
        List<Stored> found = new java.util.ArrayList<>();
        for (Map<UUID, Speeds> rows : List.of(speeds, pinned)) {
            // By entry, not by get: the evictable rows are in access order.
            rows.forEach((ship, at) -> {
                if (distance(at, x, y, z) <= reach && !loaded.test(ship)) {
                    found.add(new Stored(ship, at.x(), at.y(), at.z(), looks.getOrDefault(ship, Look.UNKNOWN)));
                }
            });
        }
        return found;
    }

    /** Whether {@code ship} is kept pinned for good, having had a chunk ticket. */
    public boolean isKeptPinned(UUID ship) {
        return kept.contains(ship);
    }

    /** Whether {@code ship}'s row is pinned. */
    public boolean isPinned(UUID ship) {
        return pinned.containsKey(ship);
    }

    /** A ship removed for good: it never comes back, so its speeds go, pinned or not. */
    public void forget(UUID ship) {
        speeds.remove(ship);
        pinned.remove(ship);
        kept.remove(ship);
        looks.remove(ship);
        present.remove(ship);
    }

    /** The step is over: these ships were there. A ship that is not stays remembered, for when it comes back. */
    public void endStep(Set<UUID> here) {
        present.clear();
        present.addAll(here);
    }

    /** Every row, pinned or not. */
    public int size() {
        return speeds.size() + pinned.size();
    }

    /** Every ship with a row, pinned or not. */
    Set<UUID> known() {
        Set<UUID> all = new HashSet<>(speeds.keySet());
        all.addAll(pinned.keySet());
        return all;
    }

    /** The pinned rows. */
    public int pinnedSize() {
        return pinned.size();
    }

    public CompoundTag save() {
        ListTag list = new ListTag();
        // The evictable rows oldest seen first, as they load back; then the pinned, each marked.
        List<Map.Entry<UUID, Speeds>> rows = new java.util.ArrayList<>(speeds.entrySet());
        rows.addAll(pinned.entrySet());
        for (Map.Entry<UUID, Speeds> entry : rows) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("ship", entry.getKey());
            Speeds s = entry.getValue();
            tag.putDouble("vx", s.vx());
            tag.putDouble("vy", s.vy());
            tag.putDouble("vz", s.vz());
            tag.putDouble("wx", s.wx());
            tag.putDouble("wy", s.wy());
            tag.putDouble("wz", s.wz());
            tag.putDouble("x", s.x());
            tag.putDouble("y", s.y());
            tag.putDouble("z", s.z());
            if (s.stamped()) {
                // Only a stamped row: one with none stays unstamped, never saved as tick 0 (which would mean the world's whole age away).
                tag.putLong("tick", s.tick());
            }
            if (pinned.containsKey(entry.getKey())) {
                tag.putBoolean("pinned", true);
            }
            if (kept.contains(entry.getKey())) {
                // Only when true: a row saved before tickets pinned for good, or never ticketed, has none and is not kept.
                tag.putBoolean("kept", true);
            }
            Look look = looks.get(entry.getKey());
            if (look != null) {
                tag.putFloat("across", look.across());
                tag.putBoolean("rock", look.rock());
            }
            list.add(tag);
        }
        CompoundTag root = new CompoundTag();
        root.put("ships", list);
        return root;
    }

    /**
     * Read back, oldest seen first as saved, pins kept (a row saved before pins were is not pinned), and time stamps (a row saved before
     * them, or with any other kind of tag there, has {@link #NO_STAMP}). A row it can't read is skipped; nothing else depends on it.
     */
    public static ShipSpeeds load(CompoundTag root) {
        ShipSpeeds loaded = new ShipSpeeds();
        ListTag list = root.getList("ships", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            if (!tag.hasUUID("ship")) {
                continue;
            }
            if (!tag.contains("x")) {
                continue;
            }
            Speeds s = new Speeds(tag.getDouble("vx"), tag.getDouble("vy"), tag.getDouble("vz"), tag.getDouble("wx"), tag.getDouble("wy"), tag.getDouble("wz"),
                    tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"), tag.contains("tick", Tag.TAG_LONG) ? tag.getLong("tick") : NO_STAMP);
            if (finite(s)) {
                loaded.seen(tag.getUUID("ship"), s, tag.getBoolean("pinned"));
                if (tag.getBoolean("kept")) {
                    loaded.keepPinned(tag.getUUID("ship"));
                }
                if (tag.contains("across", Tag.TAG_ANY_NUMERIC)) {
                    loaded.looked(tag.getUUID("ship"), new Look(tag.getFloat("across"), tag.getBoolean("rock")));
                }
            }
        }
        return loaded;
    }

    static boolean finite(Speeds s) {
        return Double.isFinite(s.vx()) && Double.isFinite(s.vy()) && Double.isFinite(s.vz())
                && Double.isFinite(s.wx()) && Double.isFinite(s.wy()) && Double.isFinite(s.wz())
                && Double.isFinite(s.x()) && Double.isFinite(s.y()) && Double.isFinite(s.z());
    }

    /** The ships whose rows can go for room, oldest seen first; for tests and a debug readout. */
    Iterator<UUID> ships() {
        return speeds.keySet().iterator();
    }
}
