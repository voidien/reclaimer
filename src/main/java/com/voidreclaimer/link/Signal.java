package com.voidreclaimer.link;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShellLinkEvent;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The live half of signal: reads the world for {@link RelayGraph} and acts on what it says. Only a link from a seat has a signal; a
 * link made any other way is a debug tool's. A seat's place is the link's {@code from}, which a ship keeps current.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Signal {
    private static final int EVERY_TICKS = 20;
    private static final float CLEAN = 1f;
    /** The HUD need not hear of less. */
    private static final float WORTH_SENDING = 0.01f;

    private Signal() {}

    /** How far a seat at {@code seat} reaches now, in blocks. */
    public static double range(MinecraftServer server, LinkState.Place seat) {
        DysonSphereData sphere = DysonSphereData.of(server);
        return SignalMath.fromConfig().seatRange(sphere.tier(), swarmBlocks(sphere), Links.stationShare(server, seat));
    }

    /**
     * What keeps a storm off a link.
     *
     * @param body how much of its loss the body at the far end stops, 0 to 1 ({@link IonShields})
     * @param seat whether the seat has an Ion Shield Upgrade
     */
    public record Shielding(double body, boolean seat) {
        public static final Shielding NONE = new Shielding(0.0, false);
    }

    /** The signal from a seat at {@code seat} at {@code target}. */
    public static RelayGraph.Reading read(MinecraftServer server, LinkState.Place seat, LinkState.Place target) {
        return read(server, seat, target, Shielding.NONE);
    }

    /**
     * The signal at {@code target} of a link from {@code seat} that carries {@code reach} blocks and no further, or a seat's own range over the
     * network when it is empty ({@link LinkState.Link#reach}). A short-range Uplink stands alone: no Relay or Range Module passes its signal
     * on, and no Dyson tier or station adds to it. The rest is any link's: static in the outer {@code link.staticBand} of the reach, nothing
     * past its edge or in another dimension, and a storm at the far end thins it.
     */
    public static RelayGraph.Reading read(MinecraftServer server, LinkState.Place seat, Optional<Double> reach, LinkState.Place target, Shielding shielding) {
        if (reach.isEmpty()) {
            return read(server, seat, target, shielding);
        }
        RelayGraph.Node node = new RelayGraph.Node(new RelayGraph.Place(seat.dimension(), seat.position()), reach.get());
        RelayGraph.Reading reading = ALONE.signal(node, new RelayGraph.Place(target.dimension(), target.position()), SignalMath.fromConfig().staticBand(0.0));
        ServerLevel level = server.getLevel(target.dimension());
        return stormed(reading, level == null ? 0.0 : com.voidreclaimer.weather.SpaceWeatherTicker.signalLoss(level) * (1.0 - shielding.body()));
    }

    /** A network of nothing: what a short-range Uplink has. */
    private static final RelayGraph ALONE = new RelayGraph(List.of(), List.of());

    /** The same, with what {@code shielding} keeps off. */
    public static RelayGraph.Reading read(MinecraftServer server, LinkState.Place seat, LinkState.Place target, Shielding shielding) {
        RelayGraph.Node node = new RelayGraph.Node(new RelayGraph.Place(seat.dimension(), seat.position()), range(server, seat));
        double band = SignalMath.fromConfig().staticBand(Links.stationShare(server, seat));
        return read(server, node, band, new RelayGraph.Place(target.dimension(), target.position()), shielding);
    }

    /**
     * What a message from the relay at {@code from} meets on its way to {@code to}, over the chain of relays with power: the Relay modem's
     * reach (the CC track, item 4). Away from a station the static band is the usual one, so a hop near the edge of a relay's range is the weak
     * one a storm takes down, as it does a link. A storm is kept off only by a chain shielded from end to end: {@code shielded} is whether the
     * sending relay has an Ion Shield Upgrade, {@code toShielded} whether the relay at {@code to} has.
     */
    public static RelayGraph.Reading between(MinecraftServer server, RelayGraph.Place from, boolean shielded, RelayGraph.Place to, boolean toShielded) {
        return read(server, new RelayGraph.Node(from, relayRange(server)), SignalMath.fromConfig().staticBand(0.0), to, new Shielding(0.0, shielded && toShielded));
    }

    /**
     * The signal at {@code at} in {@code dimension} from {@code player}'s body, which passes nothing on itself (far machine screens,
     * {@link FarMenus}): over a chain that starts at any lit relay, Range Module or the seat the player's shell is linked from, whichever
     * reaches the body. The static band is the usual one away from a station, and a storm where the machine is thins it as it does a link.
     */
    public static RelayGraph.Reading fromBody(ServerPlayer player, ResourceKey<Level> dimension, Vec3 at) {
        return fromBody(player).at(dimension, at);
    }

    /** How many times {@link #fromBody(ServerPlayer)} has read the body's network: the GameTests count what one ask costs. Server thread only. */
    public static long bodyReads;

    /** The signal from {@code player}'s body, read at many places: the network as it is now, gathered once (a list of far machines). */
    public static FromBody fromBody(ServerPlayer player) {
        bodyReads++;
        MinecraftServer server = player.server;
        RelayGraph graph = new RelayGraph(bodyNodes(player, null), List.of());
        RelayGraph.Place body = bodyPlace(player);
        double band = SignalMath.fromConfig().staticBand(0.0);
        return (dimension, at) -> stormed(graph.reach(body, new RelayGraph.Place(dimension, at), band), bodyStorm(server, dimension));
    }

    /**
     * The signal from {@code player}'s body at {@code at}, as {@link #fromBody(ServerPlayer, ResourceKey, Vec3)} reads it, with what went
     * into it ({@code debug far N}, the owner's idea n1117a-debug-farscreen).
     *
     * @param clear     the reading before a storm thinned it
     * @param stormLoss the share a storm where the machine is takes, 0 with none
     * @param reading   the reading the far open uses
     * @param first     the node on the chain that reached the body; null when nothing reaches
     * @param fromSeat  whether that node is the seat the player's shell is linked from
     */
    public record BodyChain(RelayGraph.Reading clear, double stormLoss, RelayGraph.Reading reading, @Nullable RelayGraph.Node first, boolean fromSeat) {}

    /** {@link BodyChain}: the signal from {@code player}'s body at {@code at} in {@code dimension}, and what went into it. */
    public static BodyChain chainFromBody(ServerPlayer player, ResourceKey<Level> dimension, Vec3 at) {
        RelayGraph.Node[] seat = new RelayGraph.Node[1];
        RelayGraph graph = new RelayGraph(bodyNodes(player, seat), List.of());
        RelayGraph.Via via = graph.reachVia(bodyPlace(player), new RelayGraph.Place(dimension, at), SignalMath.fromConfig().staticBand(0.0));
        double loss = bodyStorm(player.server, dimension);
        return new BodyChain(via.reading(), loss, stormed(via.reading(), loss), via.first(), via.first() != null && via.first() == seat[0]);
    }

    /**
     * Every lit relay and Range Module, then the seat the player's shell is linked from, if any: that last one is put in {@code seat}. A
     * short-range Uplink is none: it carries its own link and nothing else.
     */
    private static List<RelayGraph.Node> bodyNodes(ServerPlayer player, @Nullable RelayGraph.Node[] seat) {
        MinecraftServer server = player.server;
        List<RelayGraph.Node> nodes = relays(server, false);
        Links.state(player).link().filter(link -> link.seat().isPresent() && link.reach().isEmpty()).ifPresent(link -> {
            RelayGraph.Node node = new RelayGraph.Node(new RelayGraph.Place(link.from().dimension(), link.from().position()), range(server, link.from()));
            nodes.add(node);
            if (seat != null) {
                seat[0] = node;
            }
        });
        return nodes;
    }

    private static RelayGraph.Place bodyPlace(ServerPlayer player) {
        return new RelayGraph.Place(player.level().dimension(), player.position());
    }

    /** The share a storm in {@code dimension} takes of a far machine's signal from the body. */
    private static double bodyStorm(MinecraftServer server, ResourceKey<Level> dimension) {
        ServerLevel level = server.getLevel(dimension);
        return level == null ? 0.0 : com.voidreclaimer.weather.SpaceWeatherTicker.signalLoss(level);
    }

    /** {@code reading} once a storm has taken {@code loss} of it. */
    private static RelayGraph.Reading stormed(RelayGraph.Reading reading, double loss) {
        return !reading.reachable() || loss <= 0.0 ? reading : underStorm(reading, loss);
    }

    /** The signal from one body as it was gathered ({@link #fromBody(ServerPlayer)}), at {@code at} in {@code dimension}. */
    @FunctionalInterface
    public interface FromBody {
        RelayGraph.Reading at(ResourceKey<Level> dimension, Vec3 at);
    }

    /** The signal from {@code node}, a seat or a relay, at {@code far}, with the static of {@code band} and what {@code shielding} keeps off. */
    private static RelayGraph.Reading read(MinecraftServer server, RelayGraph.Node node, double band, RelayGraph.Place far, Shielding shielding) {
        RelayGraph.Reading reading = new RelayGraph(relays(server, false), List.of()).signal(node, far, band);
        ServerLevel level = server.getLevel(far.dimension());
        double loss = level == null ? 0.0 : com.voidreclaimer.weather.SpaceWeatherTicker.signalLoss(level) * (1.0 - shielding.body());
        if (!reading.reachable() || loss <= 0.0) {
            return reading;
        }
        RelayGraph.Reading thinned = underStorm(reading, loss);
        if (!shielding.seat()) {
            return thinned;
        }
        // A chain the storm can't reach: the seat and every relay on it shielded. One relay without goes the way of any other.
        RelayGraph.Reading kept = new RelayGraph(relays(server, true), List.of()).signal(node, far, band);
        return kept.strength() > thinned.strength() ? kept : thinned;
    }

    /** A storm where the far end is thins the signal, and a link it takes down to nothing is lost, with the usual warning first. */
    private static RelayGraph.Reading underStorm(RelayGraph.Reading reading, double loss) {
        double strength = SignalMath.underStorm(reading.strength(), loss);
        return strength > 0.0 ? new RelayGraph.Reading(true, strength, reading.hops()) : RelayGraph.Reading.NONE;
    }

    /** How far a relay reaches now, in blocks. */
    public static double relayRange(MinecraftServer server) {
        DysonSphereData sphere = DysonSphereData.of(server);
        return SignalMath.fromConfig().relayRange(sphere.tier(), swarmBlocks(sphere));
    }

    /** The blocks the swarm past tier 2 adds to every seat and relay: {@code dyson.swarmRangeBonus} at 500 live satellites. */
    public static double swarmBlocks(DysonSphereData sphere) {
        return sphere.swarmBonus() * com.voidreclaimer.Config.DYSON_SWARM_RANGE_BONUS.get();
    }

    /**
     * Every relay with power, or every one with an Ion Shield Upgrade too, in every level. One that is not loaded counts as it was last seen.
     * The bodies carrying a Range Module ({@link RangeModule#nodes}) count among the first, and not the shielded: a body has no Ion
     * Shield Upgrade.
     */
    private static List<RelayGraph.Node> relays(MinecraftServer server, boolean shieldedOnly) {
        double range = relayRange(server);
        List<RelayGraph.Node> nodes = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            if (level.hasData(ModAttachments.RELAYS)) {
                for (RelayList.Entry entry : Relays.of(level).relays()) {
                    if (entry.lit() && (entry.shielded() || !shieldedOnly)) {
                        nodes.add(new RelayGraph.Node(new RelayGraph.Place(level.dimension(), entry.position()), range));
                    }
                }
            }
        }
        if (!shieldedOnly) {
            nodes.addAll(RangeModule.nodes(server));
        }
        return nodes;
    }

    /**
     * What a player at a seat can see of their shells and helper drones: everything on their list that has not gone. Drones and shells are
     * numbered together, in the order they went on the list (the owner's answer {@code n1117g-drone-numbers}).
     */
    public static List<ShellRow> rows(ServerPlayer player) {
        return rows(player, Optional.empty());
    }

    /** The same through an Uplink the body wears that carries {@code reach} blocks, or a seat's range when empty ({@link BodyUplink#shortRange}). */
    public static List<ShellRow> rows(ServerPlayer player, Optional<Double> reach) {
        return rows(player, Links.place(player), Links.place(player), reach, null);
    }

    /**
     * The death screen's rows ({@link Links#deathRows}): each shell's distance from where the player died, as the screen says, but its reach
     * read from {@code wake}, where a shell chosen there starts its link, so one the new body could not reach is shown as out of range.
     */
    public static List<ShellRow> rowsWakingAt(ServerPlayer player, LinkState.Place wake) {
        return rows(player, Links.place(player), wake, Optional.empty(), null);
    }

    /**
     * What a player in a shell or a drone body can hop to ({@link HopPicker}): the rows the seat would show, drones too, measured from the
     * seat the link came from, as a hop's signal is read, and without the body worn. Empty when not linked.
     */
    public static List<ShellRow> hopRows(ServerPlayer player) {
        return Links.state(player).link().map(link -> rows(player, link.from(), link.from(), link.reach(), link.shell())).orElse(List.of());
    }

    /** Rows measured from {@code here}, each shell's reach read from {@code reachFrom}, by an Uplink that carries {@code reach} blocks if given. */
    private static List<ShellRow> rows(ServerPlayer player, LinkState.Place here, LinkState.Place reachFrom, Optional<Double> reach, @javax.annotation.Nullable java.util.UUID worn) {
        List<ShellRow> rows = new ArrayList<>();
        LinkState state = Links.state(player);
        // Numbered as the seat numbers them, so a row keeps its number in every list, even one that leaves drones out (the death screen's).
        List<Integer> numbers = state.numbers();
        for (int i = 0; i < numbers.size(); i++) {
            LinkState.KnownShell known = state.shells().get(i);
            if (!known.gone() && !known.shell().equals(worn)) {
                rows.add(ShellRow.of(known, numbers.get(i), here, read(player.server, reachFrom, reach, known.at(), Shielding.NONE), known.drone() ? battery(player.server, known) : ShellRow.NO_BATTERY));
            }
        }
        return rows;
    }

    /** A drone's battery where the server has it loaded, else {@link ShellRow#NO_BATTERY}: a list never loads a chunk. */
    private static float battery(MinecraftServer server, LinkState.KnownShell known) {
        net.minecraft.server.level.ServerLevel level = server.getLevel(known.at().dimension());
        return level != null && level.getEntity(known.shell()) instanceof com.voidreclaimer.helper.HelperDrone drone && !drone.isRemoved() ? drone.battery()
                : ShellRow.NO_BATTERY;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                check(player);
            }
        }
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.LINK_SIGNAL, started);
    }

    private static void check(ServerPlayer player) {
        Optional<LinkState.Link> link = Links.state(player).link().filter(found -> found.seat().isPresent());
        if (link.isEmpty()) {
            show(player, CLEAN);
            losing(player, 0);
            return;
        }
        RelayGraph.Reading reading = read(player.server, link.get().from(), link.get().reach(), Links.place(player), new Shielding(IonShields.of(player), link.get().shielded()));
        if (reading.reachable()) {
            show(player, (float) reading.strength());
            losing(player, 0);
            return;
        }
        show(player, 0f);
        int left = SignalMath.countdown(player.getData(ModAttachments.LINK_LOSING), Config.LINK_SIGNAL_GRACE.get());
        losing(player, left);
        if (left == 0) {
            Links.requestWake(player, ShellLinkEvent.Reason.SIGNAL_LOST, result -> {
                if (result == Links.Result.WOKEN) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.link.signal_lost"), false);
                }
            });
        }
    }

    private static void losing(ServerPlayer player, int seconds) {
        if (player.getData(ModAttachments.LINK_LOSING) != seconds) {
            player.setData(ModAttachments.LINK_LOSING, seconds);
        }
    }

    private static void show(ServerPlayer player, float strength) {
        if (Math.abs(player.getData(ModAttachments.LINK_SIGNAL) - strength) >= WORTH_SENDING) {
            player.setData(ModAttachments.LINK_SIGNAL, strength);
        }
    }
}
