package com.voidreclaimer.debug;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The counting of {@code /void_reclaimer debug pace} ({@link PaceWatch}), kept free of the game so a unit test drives it: from its start,
 * one player's time, the dust they gathered by kind (read off the gathered-dust record, {@code dust/DustLedger}), the items they picked
 * up and the blocks they broke, by id, and per-minute rates of each at every lap. {@link #json} is the rates file {@code tools/pace.py
 * --rates} reads. Rates are per minute of game time (server ticks over 20), which is real time while the server keeps pace and is not
 * paused; the real time is shown beside it.
 */
public final class PaceTally {
    /** One lap: its label, when it ended and how long it ran (game seconds), and its counts. */
    public record Lap(String label, double atSeconds, double seconds, Map<String, Double> dust, Map<String, Long> items, Map<String, Long> blocks) {}

    /** How many ids of each count a chat line names, the biggest first; the file has them all. */
    static final int SHOWN = 6;

    private final long startTick;
    private final long startMillis;
    private final Map<String, Float> dustAtStart;
    private final Map<String, Long> items = new TreeMap<>();
    private final Map<String, Long> blocks = new TreeMap<>();
    private final List<Lap> laps = new ArrayList<>();
    private long lapTick;
    private Map<String, Double> dustAtLap = new TreeMap<>();
    private Map<String, Long> itemsAtLap = new TreeMap<>();
    private Map<String, Long> blocksAtLap = new TreeMap<>();

    public PaceTally(long tick, long millis, Map<String, Float> collected) {
        this.startTick = tick;
        this.startMillis = millis;
        this.dustAtStart = new TreeMap<>(collected);
        this.lapTick = tick;
    }

    /** {@code count} of {@code id} picked up. */
    public void pickedUp(String id, int count) {
        if (count > 0) {
            items.merge(id, (long) count, Long::sum);
        }
    }

    /** One block of {@code id} broken. */
    public void broke(String id) {
        blocks.merge(id, 1L, Long::sum);
    }

    /**
     * Whether a break the game asked about happened: one nobody cancelled is about to, and one a listener cancelled happened only
     * when the block is gone anyway (our drill grinds rock to dust by cancelling the break and removing the block itself).
     */
    public static boolean broken(boolean cancelled, boolean stillThere) {
        return !cancelled || !stillThere;
    }

    /** Dust gathered since the start, by kind: the record now less the record then (a kind never gathered is left out). */
    public Map<String, Double> dust(Map<String, Float> collectedNow) {
        Map<String, Double> out = new TreeMap<>();
        collectedNow.forEach((kind, now) -> {
            double gained = now - dustAtStart.getOrDefault(kind, 0f);
            if (gained > 1.0E-6) {
                out.put(kind, gained);
            }
        });
        return out;
    }

    public Map<String, Long> items() {
        return new TreeMap<>(items);
    }

    public Map<String, Long> blocks() {
        return new TreeMap<>(blocks);
    }

    public List<Lap> laps() {
        return List.copyOf(laps);
    }

    /** Game seconds from the start to {@code tick}. */
    public double seconds(long tick) {
        return (tick - startTick) / 20.0;
    }

    /** Real seconds from the start to {@code millis}. */
    public double realSeconds(long millis) {
        return (millis - startMillis) / 1000.0;
    }

    /** Ends a lap at {@code tick}: what was counted since the last lap (or the start), and starts the next. */
    public Lap lap(String label, long tick, Map<String, Float> collectedNow) {
        Map<String, Double> dustNow = dust(collectedNow);
        Lap lap = new Lap(label == null || label.isBlank() ? "lap " + (laps.size() + 1) : label, seconds(tick), (tick - lapTick) / 20.0,
                less(dustNow, dustAtLap), lessLong(items, itemsAtLap), lessLong(blocks, blocksAtLap));
        laps.add(lap);
        lapTick = tick;
        dustAtLap = dustNow;
        itemsAtLap = new TreeMap<>(items);
        blocksAtLap = new TreeMap<>(blocks);
        return lap;
    }

    /** Each count over {@code seconds}, a minute's worth, rounded to thousandths; empty when no time has passed. */
    public static Map<String, Double> perMinute(Map<String, ? extends Number> counts, double seconds) {
        Map<String, Double> out = new TreeMap<>();
        if (seconds <= 0) {
            return out;
        }
        counts.forEach((id, n) -> out.put(id, Math.round(n.doubleValue() * 60.0 / seconds * 1000.0) / 1000.0));
        return out;
    }

    /** A lap's chat lines: its time, then a line for each kind of count it has, as rates a minute. */
    public static List<String> lapLines(Lap lap) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "Pace %s: %s of game time (at %s)", lap.label(), clock(lap.seconds()), clock(lap.atSeconds())));
        rateLines(lines, lap.dust(), lap.items(), lap.blocks(), lap.seconds());
        return lines;
    }

    /** The whole run's chat lines at {@code tick} and {@code millis}: both times, then the rates a minute over all of it. */
    public List<String> totalLines(long tick, long millis, Map<String, Float> collectedNow) {
        List<String> lines = new ArrayList<>();
        double seconds = seconds(tick);
        lines.add(String.format(Locale.ROOT, "Pace since start: %s of game time, %s real, %d lap%s", clock(seconds), clock(realSeconds(millis)),
                laps.size(), laps.size() == 1 ? "" : "s"));
        rateLines(lines, dust(collectedNow), items, blocks, seconds);
        return lines;
    }

    private static void rateLines(List<String> lines, Map<String, Double> dust, Map<String, Long> items, Map<String, Long> blocks, double seconds) {
        if (dust.isEmpty() && items.isEmpty() && blocks.isEmpty()) {
            lines.add("  nothing gathered, picked up or broken");
            return;
        }
        rateLine(lines, "dust", dust, seconds);
        rateLine(lines, "items picked up", items, seconds);
        rateLine(lines, "blocks broken", blocks, seconds);
    }

    private static void rateLine(List<String> lines, String what, Map<String, ? extends Number> counts, double seconds) {
        if (counts.isEmpty()) {
            return;
        }
        Map<String, Double> rates = perMinute(counts, seconds);
        List<String> ids = counts.keySet().stream()
                .sorted(Comparator.<String>comparingDouble(id -> -counts.get(id).doubleValue()).thenComparing(Comparator.naturalOrder())).toList();
        String shown = ids.stream().limit(SHOWN).map(id -> String.format(Locale.ROOT, "%s %s (%s/min)", shortId(id), amount(counts.get(id)),
                amount(rates.getOrDefault(id, 0.0)))).collect(Collectors.joining(", "));
        lines.add("  " + what + ": " + shown + (ids.size() > SHOWN ? ", and " + (ids.size() - SHOWN) + " more in the file" : ""));
    }

    /**
     * The rates file at {@code tick}: per-minute rates over the whole run under the keys {@code tools/pace.py --rates} reads
     * ({@code dust_per_minute}, {@code items_per_minute}), the totals, and every lap.
     */
    public JsonObject json(long tick, long millis, Map<String, Float> collectedNow) {
        double seconds = seconds(tick);
        Map<String, Double> dust = dust(collectedNow);
        JsonObject out = new JsonObject();
        out.addProperty("source", "/void_reclaimer debug pace");
        out.addProperty("seconds", seconds);
        out.addProperty("real_seconds", realSeconds(millis));
        out.add("dust_per_minute", object(perMinute(dust, seconds)));
        out.add("items_per_minute", object(perMinute(items, seconds)));
        out.add("blocks_per_minute", object(perMinute(blocks, seconds)));
        out.add("dust", object(rounded(dust)));
        out.add("items", object(items));
        out.add("blocks", object(blocks));
        JsonArray lapsOut = new JsonArray();
        for (Lap lap : laps) {
            JsonObject one = new JsonObject();
            one.addProperty("label", lap.label());
            one.addProperty("at_seconds", lap.atSeconds());
            one.addProperty("seconds", lap.seconds());
            one.add("dust_per_minute", object(perMinute(lap.dust(), lap.seconds())));
            one.add("items_per_minute", object(perMinute(lap.items(), lap.seconds())));
            one.add("blocks_per_minute", object(perMinute(lap.blocks(), lap.seconds())));
            lapsOut.add(one);
        }
        out.add("laps", lapsOut);
        return out;
    }

    private static JsonObject object(Map<String, ? extends Number> values) {
        JsonObject out = new JsonObject();
        values.forEach(out::addProperty);
        return out;
    }

    private static Map<String, Double> rounded(Map<String, Double> values) {
        Map<String, Double> out = new TreeMap<>();
        values.forEach((id, n) -> out.put(id, Math.round(n * 1000.0) / 1000.0));
        return out;
    }

    private static Map<String, Double> less(Map<String, Double> now, Map<String, Double> then) {
        Map<String, Double> out = new TreeMap<>();
        now.forEach((id, n) -> {
            double gained = n - then.getOrDefault(id, 0.0);
            if (gained > 1.0E-6) {
                out.put(id, gained);
            }
        });
        return out;
    }

    private static Map<String, Long> lessLong(Map<String, Long> now, Map<String, Long> then) {
        Map<String, Long> out = new TreeMap<>();
        now.forEach((id, n) -> {
            long gained = n - then.getOrDefault(id, 0L);
            if (gained > 0) {
                out.put(id, gained);
            }
        });
        return out;
    }

    /** An id as a chat line shows it: ours and vanilla's without their namespace. */
    static String shortId(String id) {
        return id.startsWith("void_reclaimer:") || id.startsWith("minecraft:") ? id.substring(id.indexOf(':') + 1) : id;
    }

    static String amount(Number n) {
        double value = n.doubleValue();
        return value == Math.rint(value) ? String.format(Locale.ROOT, "%d", (long) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    /** Seconds as m:ss, or h:mm:ss from an hour. */
    static String clock(double seconds) {
        long whole = Math.max(0L, Math.round(seconds));
        return whole >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", whole / 3600, whole / 60 % 60, whole % 60)
                : String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
    }
}
