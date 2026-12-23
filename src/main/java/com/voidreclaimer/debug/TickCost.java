package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Times our own tick handlers over a number of server ticks, for {@code /void_reclaimer debug tickcost}: each one's mean and worst time a
 * tick, the largest first. Read only: it changes no save, sends nothing and changes no rule.
 *
 * <p>A covered handler calls {@link #start()} first and {@link #end} last. With no measurement running, {@link #start()} reads one
 * field and returns, and {@link #end} returns at once: nothing is timed and nothing is kept. Only the server thread is timed, so a handler
 * that also runs on the client (ZeroGravity) is not counted twice in singleplayer. A measurement starts at the next tick, so every tick it
 * counts is whole, and a tick's times are closed when the next one starts, so a handler at the lowest priority of the tick's end is still
 * in its own tick. The handlers covered are {@link #COVERED}: the ones the 2026-11-30 audit named, not every one the mod has.
 *
 * <p>Beside the held travel's row it counts the bodies held at each tick's end, and of them the parked big ones (row
 * n1201g-tickcost-row-counts), so a slow held tick says whether it is many small bodies or a few big ones. That count is read only while
 * a measurement runs, outside the whole tick's time.
 *
 * <p>Under the handlers come two blocks of rows by type (rows n1201d-tickcost-per-blockentity and n1201f-entity-tick-cost): each of our
 * block entity types' ticks ({@code block entity <type id>}, from {@code LevelBlockEntityTickCostMixin}) and every entity type's tick,
 * vanilla's and other mods' too ({@code entity <type id>}, from {@code ServerLevelEntityTickCostMixin}). A covered handler that runs
 * inside one of those ticks (a Helm's own tick, an entity's field work) is in both its row and the type's, so the blocks are summed apart
 * from the handlers. Their names are kept for a run in identity maps, so a tick allocates nothing for them; with no measurement running
 * the two mixins read one field and call the tick as it was, plus the {@code Operation} MixinExtras builds for each wrapped call, which the
 * JIT normally removes (no cost was seen on {@code ShipCostBench.manyLooseThingsBench}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class TickCost {
    /** Ticks a measurement runs when none are given: five seconds. */
    public static final int DEFAULT_TICKS = 100;
    /** The most ticks one measurement may run: a minute. */
    public static final int MAX_TICKS = 1200;
    /** What {@link #start()} returns when nothing is timed. */
    static final long OFF = Long.MIN_VALUE;

    public static final String ENERGY = "energy/EnergyTicker";
    public static final String ZERO_GRAVITY = "space/ZeroGravity";
    /** {@code space/ItemSleep}'s pass over the level's moving ships, waking the items they may reach. */
    public static final String ITEM_SLEEP_SHIPS = "space/ItemSleep ships";
    public static final String RELAYS = "link/Relays";
    public static final String RELAY_MODEMS = "compat/cc/RelayModems";
    public static final String GHOSTS = "blockwear/Ghosts";
    public static final String GHOST_SYNC = "blockwear/GhostSync";
    public static final String JUMP_VISITS = "ship/jump/JumpVisits";
    public static final String BLACK_HOLE_WATCH = "blackhole/BlackHoleWatch";
    public static final String BLACK_HOLE_ORBITS = "blackhole/BlackHoleOrbits";
    public static final String BLACK_HOLE_ROCK = "blackhole/BlackHoleRock";
    public static final String BLACK_HOLE_SIGHT = "blackhole/BlackHoleSight";
    public static final String BLACK_HOLE_BODY_TIDES = "blackhole/BlackHoleBodyTides";
    public static final String BLACK_HOLE_TIDES = "blackhole/BlackHoleTides";
    public static final String CATCH_UP_TIDES = "blackhole/CatchUpTides";
    public static final String CREW_AWAY_ARM = "blackhole/CrewAway arm";
    public static final String CREW_AWAY_TAKE = "blackhole/CrewAway take";
    public static final String SENSOR_CONTACTS = "station/SensorContacts";
    public static final String GRAVIMETER = "blackhole/Gravimeter";
    public static final String MATTER_EXTRACTORS = "blackhole/MatterExtractors";
    public static final String BLACK_HOLE_SHIPS = "blackhole/BlackHoleShips";
    public static final String SHIP_PORTAL_TRAVEL = "earth/ShipPortalTravel";
    /** The black hole's edge, asked by every entity of deep space but players after its own tick. */
    public static final String BLACK_HOLE_LOOSE = "blackhole/BlackHoleLoose";
    /** The black hole's pull on loose things: a part of {@link #ZERO_GRAVITY}, timed inside it, so its time is in that row too. */
    public static final String PULL_LOOSE = "blackhole/BlackHoleGravity.pullLoose (inside space/ZeroGravity)";
    /** Every Helm's own tick, together: its flight on a hull of thousands of block entities was the 2026-12-01 perf sweep's find. */
    public static final String HELM = "ship/HelmBlockEntity";
    /**
     * A held body's own move in its frame ({@code space.hold.Holds.travel}, run from {@code LivingEntityTravelMixin}): a mob's or a shell's
     * on the server, every tick it is held. A held player's is its client's, so it is not here. The largest cost the 2026-12-01 benches
     * found, which no row showed (row n1201d-tickcost-held-and-jump).
     */
    public static final String HELD_TRAVEL = "space/hold/Holds.travel";
    /** The jump spools' server tick ({@code ship/jump/Jumps}): each spool's look every few ticks, and a near nothing when none spools. */
    public static final String JUMPS = "ship/jump/Jumps";

    /** The link's signal check each second ({@code link/Signal}): each linked player's signal read through the graph of every Relay. */
    public static final String LINK_SIGNAL = "link/Signal";
    /** The Signal Mapper's server tick ({@code link/SignalMapper}): its map of every Relay drawn and sent, and the swarm marks. */
    public static final String SIGNAL_MAPPER = "link/SignalMapper";
    /** The links' queued moves into and out of a body ({@code link/Links}), run on the server tick: near nothing when none is queued. */
    public static final String LINK_MOVES = "link/Links";

    /**
     * The covered handlers that run inside an entity's or a block entity's tick, so inside a row by type: the rest line takes them out of
     * the handlers' sum, as the type rows already hold them. Entity tick events and the held travel run in {@code tickNonPassenger}; the
     * Helm's tick is its block entity's; the energy row is a player's own tick, which the connection runs, not the level's entity loop.
     */
    static final java.util.Set<String> INSIDE_TYPE_ROWS = java.util.Set.of(ZERO_GRAVITY, BLACK_HOLE_LOOSE, PULL_LOOSE, HELM,
            HELD_TRAVEL);

    /** Every handler that is timed, as the report names it. */
    public static final List<String> COVERED = List.of(ENERGY, ZERO_GRAVITY, RELAYS, RELAY_MODEMS, GHOSTS, GHOST_SYNC, JUMP_VISITS,
            BLACK_HOLE_WATCH, BLACK_HOLE_ORBITS, BLACK_HOLE_ROCK, BLACK_HOLE_SIGHT, BLACK_HOLE_BODY_TIDES, BLACK_HOLE_TIDES, CATCH_UP_TIDES,
            CREW_AWAY_ARM, CREW_AWAY_TAKE, SENSOR_CONTACTS, GRAVIMETER, MATTER_EXTRACTORS, BLACK_HOLE_SHIPS, SHIP_PORTAL_TRAVEL, BLACK_HOLE_LOOSE, PULL_LOOSE, HELM,
            HELD_TRAVEL, JUMPS, LINK_SIGNAL, SIGNAL_MAPPER, LINK_MOVES, ITEM_SLEEP_SHIPS);

    /** What a row of one of our block entity types' ticks starts with, before the type's id. */
    public static final String BLOCK_ENTITY_ROW = "block entity ";
    /** What a row of one entity type's ticks starts with, before the type's id. */
    public static final String ENTITY_ROW = "entity ";
    /** The namespace a block entity type's id must have for its ticks to get a row. */
    private static final String OURS = VoidReclaimer.MOD_ID + ":";

    /** One handler's line: milliseconds a tick, the mean over every tick measured and the worst single tick, and its calls a tick. */
    public record Row(String name, double meanMs, double worstMs, double callsPerTick) {}

    /** The sums of one measurement, as pure numbers so the report can be unit tested. */
    public static final class Tally {
        /** For each handler: {total nanos, nanos this tick, worst tick's nanos, calls}. */
        private final Map<String, long[]> handlers = new HashMap<>();
        private int ticks;
        private long wholeTotal;
        private long wholeWorst;
        /** Held bodies summed over the ticks counted: {mobs and shells, of them parked big bodies, players, of them parked big bodies}. */
        private final long[] held = new long[4];

        /**
         * Counts one tick's held bodies ({@link TickCost#countHeld(MinecraftServer, Tally)} reads them): {@code others} held mobs and
         * shells, whose own travel {@link #HELD_TRAVEL} times, {@code othersBig} of them parked big bodies, and {@code players} held
         * players, whose travel is their clients', {@code playersBig} of them parked big bodies.
         */
        public void countHeld(int others, int othersBig, int players, int playersBig) {
            held[0] += others;
            held[1] += othersBig;
            held[2] += players;
            held[3] += playersBig;
        }

        public void add(String handler, long nanos) {
            long[] sums = handlers.computeIfAbsent(handler, name -> new long[4]);
            sums[1] += nanos;
            sums[3]++;
        }

        /** Closes a tick: each handler's time in it joins its total and may be its worst; {@code wholeNanos} is the whole tick's. */
        public void endTick(long wholeNanos) {
            for (long[] sums : handlers.values()) {
                sums[0] += sums[1];
                sums[2] = Math.max(sums[2], sums[1]);
                sums[1] = 0;
            }
            ticks++;
            wholeTotal += wholeNanos;
            wholeWorst = Math.max(wholeWorst, wholeNanos);
        }

        public int ticks() {
            return ticks;
        }

        /** Every handler that ran, the largest mean first, then the worst tick, then by name. */
        public List<Row> rows() {
            List<Row> rows = new ArrayList<>();
            int over = Math.max(1, ticks);
            handlers.forEach((name, sums) -> rows.add(new Row(name, sums[0] / 1.0E6 / over, sums[2] / 1.0E6, sums[3] / (double) over)));
            rows.sort(Comparator.comparingDouble(Row::meanMs).reversed().thenComparing(Comparator.comparingDouble(Row::worstMs).reversed())
                    .thenComparing(Row::name));
            return rows;
        }

        /** The report: the whole tick, each handler that ran, and the covered ones that did not. */
        public List<String> lines(Collection<String> covered) {
            List<Row> rows = new ArrayList<>();
            List<Row> blockEntities = new ArrayList<>();
            List<Row> entities = new ArrayList<>();
            for (Row row : rows()) {
                (row.name().startsWith(BLOCK_ENTITY_ROW) ? blockEntities : row.name().startsWith(ENTITY_ROW) ? entities : rows).add(row);
            }
            int over = Math.max(1, ticks);
            double sum = 0.0;
            for (Row row : rows) {
                sum += row.meanMs();
            }
            List<String> out = new ArrayList<>();
            out.add(String.format(Locale.ROOT, "Tick cost over %d ticks: the whole tick %.3f ms mean, %.3f ms worst; the %d handlers timed %.3f ms mean",
                    ticks, wholeTotal / 1.0E6 / over, wholeWorst / 1.0E6, rows.size(), sum));
            boolean anyHeld = held[0] + held[2] > 0;
            boolean heldSaid = false;
            for (Row row : rows) {
                out.add(String.format(Locale.ROOT, "  %s: %.3f ms mean, %.3f ms worst, %.1f calls a tick", row.name(), row.meanMs(), row.worstMs(), row.callsPerTick()));
                if (anyHeld && row.name().equals(HELD_TRAVEL)) {
                    out.add("    " + heldLine(over));
                    heldSaid = true;
                }
            }
            if (anyHeld && !heldSaid) {
                // No held mob or shell travelled (only players were held): the count stands on its own, after the rows.
                out.add("  " + heldLine(over));
            }
            List<String> idle = new ArrayList<>();
            for (String name : covered) {
                if (!handlers.containsKey(name)) {
                    idle.add(name);
                }
            }
            if (!idle.isEmpty()) {
                out.add("Not run in these ticks: " + String.join(", ", idle));
            }
            typeBlock(out, "Our block entities by type", blockEntities);
            typeBlock(out, "Entities by type, with their passengers", entities);
            return out;
        }

        /**
         * The report with the rest line last: the whole tick less Sable's physics ({@code physicsMs}, its mean a tick over these ticks, from
         * {@link ShipCost}), the handlers outside the rows by type, and the rows by type. What is left is what no row names.
         */
        public List<String> lines(Collection<String> covered, double physicsMs) {
            List<String> out = lines(covered);
            if (ticks > 0) {
                out.add(restLine(physicsMs));
            }
            return out;
        }

        /** The rest line: the whole tick's mean less each part a row or Sable names, with every part shown. */
        String restLine(double physicsMs) {
            int over = Math.max(1, ticks);
            double handlersMs = 0.0;
            double blockEntitiesMs = 0.0;
            double entitiesMs = 0.0;
            int outside = 0;
            for (Row row : rows()) {
                if (row.name().startsWith(BLOCK_ENTITY_ROW)) {
                    blockEntitiesMs += row.meanMs();
                } else if (row.name().startsWith(ENTITY_ROW)) {
                    entitiesMs += row.meanMs();
                } else if (!INSIDE_TYPE_ROWS.contains(row.name())) {
                    handlersMs += row.meanMs();
                    outside++;
                }
            }
            double wholeMs = wholeTotal / 1.0E6 / over;
            double rest = wholeMs - physicsMs - handlersMs - blockEntitiesMs - entitiesMs;
            return String.format(Locale.ROOT, "The rest of the server tick, what no row names (vanilla's own work, other mods', Sable's beyond "
                    + "its physics step, our untimed handlers): %.3f ms mean = the whole %.3f - Sable's physics %.3f - %d handlers outside the "
                    + "rows by type %.3f - our block entities %.3f - entities %.3f", rest, wholeMs, physicsMs, outside, handlersMs, blockEntitiesMs,
                    entitiesMs);
        }

        /**
         * A block of rows by type under {@code heading}, the largest mean first, with its own sum: a covered handler run inside a type's
         * tick is in both, so it is not added to the handlers'. Nothing when no such row ran.
         */
        private static void typeBlock(List<String> out, String heading, List<Row> rows) {
            if (rows.isEmpty()) {
                return;
            }
            double sum = 0.0;
            for (Row row : rows) {
                sum += row.meanMs();
            }
            out.add(String.format(Locale.ROOT, "%s, %d types, %.3f ms mean (a handler above run inside one is in both):", heading, rows.size(), sum));
            for (Row row : rows) {
                out.add(String.format(Locale.ROOT, "  %s: %.3f ms mean, %.3f ms worst, %.1f calls a tick", row.name(), row.meanMs(), row.worstMs(), row.callsPerTick()));
            }
        }

        /** The held bodies a tick, the mean over {@code over} ticks: whether a slow held travel is many small bodies or a few big ones. */
        private String heldLine(int over) {
            return String.format(Locale.ROOT, "held bodies: %.1f mobs and shells a tick, %.1f of them parked big bodies; %.1f players a tick, %.1f of them parked big bodies",
                    held[0] / (double) over, held[1] / (double) over, held[2] / (double) over, held[3] / (double) over);
        }
    }

    /** A measurement: on whose server and thread, for how many ticks, where its report goes. */
    private static final class Run {
        final MinecraftServer server;
        final Thread thread;
        final int ticks;
        final Consumer<List<String>> report;
        final Tally tally = new Tally();
        /** Each ticker's row, or {@link #NO_ROW} when its type is not ours: a ticker's type is read once a run. */
        final Map<TickingBlockEntity, String> blockEntityRows = new IdentityHashMap<>();
        /** Each entity type's row. */
        final Map<EntityType<?>, String> entityRows = new IdentityHashMap<>();
        long tickStart;
        long wholeThisTick;

        Run(MinecraftServer server, int ticks, Consumer<List<String>> report) {
            this.server = server;
            this.thread = server.getRunningThread();
            this.ticks = ticks;
            this.report = report;
        }
    }

    /** What {@link Run#blockEntityRows} keeps for a ticker whose type is not ours (its own instance, never a real row's name). */
    private static final String NO_ROW = new String("no row");

    /** The measurement being taken, or null; read by every covered handler, so it is the only thing they touch when none runs. */
    private static volatile Run current;
    /** One asked for, which starts with the next tick. */
    private static Run pending;
    /** Calls timed since the server started, for the test that none are timed between measurements. Server thread only. */
    private static long timed;

    private TickCost() {}

    /** The time to hand to {@link #end}, or {@link #OFF} when no measurement runs on this thread. */
    public static long start() {
        Run run = current;
        if (run == null || Thread.currentThread() != run.thread) {
            return OFF;
        }
        return System.nanoTime();
    }

    /**
     * The row a block entity ticker's tick is timed under, {@code block entity <type id>}, or null when no measurement runs on this thread
     * or its type is not ours: with none running, one field is read. Its type is read once a run ({@code getType()} builds a string).
     */
    public static String blockEntityRow(TickingBlockEntity ticker) {
        Run run = current;
        if (run == null || Thread.currentThread() != run.thread) {
            return null;
        }
        String row = run.blockEntityRows.get(ticker);
        if (row == null) {
            row = blockEntityRowName(ticker.getType());
            run.blockEntityRows.put(ticker, row == null ? NO_ROW : row);
        }
        return row == NO_ROW ? null : row;
    }

    /** The row an entity's tick is timed under, {@code entity <type id>}, or null when no measurement runs on this thread. */
    public static String entityRow(Entity entity) {
        Run run = current;
        if (run == null || Thread.currentThread() != run.thread) {
            return null;
        }
        EntityType<?> type = entity.getType();
        String row = run.entityRows.get(type);
        if (row == null) {
            row = entityRowName(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            run.entityRows.put(type, row);
        }
        return row;
    }

    /** The row of a block entity type's ticks, by its id ({@code TickingBlockEntity.getType()}), or null when the type is not ours. */
    static String blockEntityRowName(String typeId) {
        return typeId.startsWith(OURS) ? BLOCK_ENTITY_ROW + typeId : null;
    }

    /** The row of an entity type's ticks, by its id. */
    static String entityRowName(String typeId) {
        return ENTITY_ROW + typeId;
    }

    /** Adds the time since {@code started} to {@code handler}'s, if {@link #start()} gave one. */
    public static void end(String handler, long started) {
        if (started == OFF) {
            return;
        }
        Run run = current;
        if (run != null) {
            run.tally.add(handler, System.nanoTime() - started);
            timed++;
        }
    }

    /**
     * Starts a measurement of {@code ticks} ticks (clamped to 1 to {@link #MAX_TICKS}), from the next tick; {@code report} gets its lines
     * when it ends. Returns null, or why it can't start: only one runs at a time.
     */
    public static String begin(MinecraftServer server, int ticks, Consumer<List<String>> report) {
        Run run = current != null ? current : pending;
        if (run != null) {
            return String.format(Locale.ROOT, "A tick cost measurement is already running: %d of %d ticks left", run.ticks - run.tally.ticks(), run.ticks);
        }
        pending = new Run(server, Math.max(1, Math.min(MAX_TICKS, ticks)), report);
        return null;
    }

    /** Whether a measurement is asked for or running. */
    public static boolean running() {
        return current != null || pending != null;
    }

    /** Calls timed since the server started. */
    public static long timed() {
        return timed;
    }

    /** First of every handler: closes the last tick, ends the measurement once it has its ticks, and starts one asked for. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onTickStart(ServerTickEvent.Pre event) {
        Run run = current;
        if (run != null) {
            run.tally.endTick(run.wholeThisTick);
            if (run.tally.ticks() >= run.ticks) {
                current = null;
                List<String> lines = run.tally.lines(COVERED, ShipCost.physicsMeanOfLast(run.tally.ticks()));
                lines.forEach(VoidReclaimer.LOGGER::info);
                run.report.accept(lines);
            }
        }
        if (current == null && pending != null && pending.server == event.getServer()) {
            current = pending;
            pending = null;
        }
        run = current;
        if (run != null) {
            run.tickStart = System.nanoTime();
        }
    }

    /** Last of every handler: the whole tick's time, then (outside it) the bodies held at the tick's end. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTickEnd(ServerTickEvent.Post event) {
        Run run = current;
        if (run != null) {
            run.wholeThisTick = System.nanoTime() - run.tickStart;
            countHeld(run.server, run.tally);
        }
    }

    /**
     * Counts the bodies held in every level of {@code server} now into {@code tally}, each sorted as a player or a mob or shell, and as a
     * parked big body ({@code Hold.big}) or not; held loose items and XP orbs are not bodies and are not counted. Only while a measurement runs: once a tick, after the whole tick's time is taken, so it costs the
     * report nothing and play nothing.
     */
    static void countHeld(MinecraftServer server, Tally tally) {
        int others = 0;
        int othersBig = 0;
        int players = 0;
        int playersBig = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity body : Holds.held(level)) {
                Hold hold = Holds.of(body);
                if (hold == null) {
                    continue;
                }
                if (body instanceof Player) {
                    players++;
                    playersBig += hold.big() ? 1 : 0;
                } else if (body instanceof LivingEntity) {
                    // A mob or a shell, whose own travel the held travel row times. A held loose item or XP orb is no body: it moves in
                    // Holds.tickLoose, not in that row, so it is left out.
                    others++;
                    othersBig += hold.big() ? 1 : 0;
                }
            }
        }
        tally.countHeld(others, othersBig, players, playersBig);
    }

    /** A stopping server takes its measurement with it, unreported. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        current = null;
        pending = null;
        timed = 0;
    }
}
