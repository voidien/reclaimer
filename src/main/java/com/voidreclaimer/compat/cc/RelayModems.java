package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.NotAttachedException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Relay modem (CC track, item 4): the channels each computer has open on each Relay, and the delivery of a message over the relay
 * network. A relay is a modem in CC's sense ({@link RelayPeripheral}), so {@code rednet} works over it.
 *
 * <p>A message from a relay reaches every computer with the channel open on a relay that has power and that a chain of relays with power
 * reaches from the sender ({@link Signal#between}): a storm thins the chain and takes it down if it is weak, an Ion Shield Upgrade on every
 * relay of it holds. A relay without power says and hears nothing. The computer that sent it never hears it; another on the same relay does,
 * at distance 0. Each message costs the sending relay {@link Config#RELAY_MODEM_MESSAGE_FE} from its buffer, whether anyone hears it or not
 * (the owner's answer of 2026-11-16, Running page row {@code n1116m-cost}); a relay that could not then pay for its own next tick sends nothing
 * ({@link com.voidreclaimer.link.RelayPower#canSend}), so a chatty script cannot put out a relay a ship's link depends on.
 *
 * <p>Our peripherals are CC generic sources, which CC never tells of a detach, so a computer that was shut down or cut off is found when a
 * message is queued to it (CC throws {@link NotAttachedException}) and dropped then, and once a minute for one nobody sends to. As with CC's
 * own modem, a computer that starts again opens its channels again: nothing is saved. Emptied when the server stops. Lua functions run on
 * CC's threads and delivery on the server's, so the maps are concurrent ones.
 */
public final class RelayModems {
    private static final int SWEEP_TICKS = 1200;

    private static final Map<UUID, Map<IComputerAccess, ChannelSet>> OPEN = new ConcurrentHashMap<>();

    private RelayModems() {}

    /** Opens {@code channel} for {@code computer} on the relay {@code relay}; {@link IllegalStateException} with 128 open, as CC's own modem throws. */
    public static void open(UUID relay, IComputerAccess computer, int channel) {
        OPEN.computeIfAbsent(relay, id -> new ConcurrentHashMap<>()).computeIfAbsent(computer, access -> new ChannelSet()).open(channel);
    }

    public static boolean isOpen(UUID relay, IComputerAccess computer, int channel) {
        ChannelSet set = channels(relay, computer);
        return set != null && set.isOpen(channel);
    }

    public static void close(UUID relay, IComputerAccess computer, int channel) {
        ChannelSet set = channels(relay, computer);
        if (set != null) {
            set.close(channel);
        }
    }

    public static void closeAll(UUID relay, IComputerAccess computer) {
        ChannelSet set = channels(relay, computer);
        if (set != null) {
            set.closeAll();
        }
    }

    private static ChannelSet channels(UUID relay, IComputerAccess computer) {
        Map<IComputerAccess, ChannelSet> computers = OPEN.get(relay);
        return computers == null ? null : computers.get(computer);
    }

    /** How many computers have at least one channel open on the relay; counts any not yet found gone. For tests. */
    public static int computers(UUID relay) {
        Map<IComputerAccess, ChannelSet> computers = OPEN.get(relay);
        return computers == null ? 0 : (int) computers.values().stream().filter(set -> !set.isEmpty()).count();
    }

    /**
     * Sends {@code payload} from {@code sender}, a computer on {@code relay}, on {@code channel} with {@code replyChannel}, as a
     * {@code modem_message} on every computer that hears it: its attachment name, the channel, the reply channel, the payload and the
     * distance between the two relays in blocks. Returns how many computers it went to. On the server thread.
     */
    public static int transmit(RelayBlockEntity relay, IComputerAccess sender, int channel, int replyChannel, Object payload) {
        if (!(relay.getLevel() instanceof ServerLevel level) || !relay.isLit()) {
            return 0;
        }
        if (!relay.spendOnMessage(Config.RELAY_MODEM_MESSAGE_FE.get())) {
            return 0;
        }
        MinecraftServer server = level.getServer();
        RelayGraph.Place here = Relays.find(server, relay.id()).map(Relays.Seen::place)
                .orElseGet(() -> new RelayGraph.Place(level.dimension(), Vec3.atCenterOf(relay.getBlockPos())));
        int[] heard = {0};
        for (Map.Entry<UUID, Map<IComputerAccess, ChannelSet>> each : OPEN.entrySet()) {
            Map<IComputerAccess, ChannelSet> computers = each.getValue();
            if (computers.values().stream().noneMatch(set -> set.isOpen(channel))) {
                continue;
            }
            double distance = 0.0;
            if (!each.getKey().equals(relay.id())) {
                Optional<Relays.Seen> there = Relays.find(server, each.getKey());
                if (there.isEmpty() || !there.get().entry().lit()
                        || !Signal.between(server, here, relay.shielded(), there.get().place(), there.get().entry().shielded()).reachable()) {
                    continue;
                }
                distance = here.position().distanceTo(there.get().place().position());
            }
            double away = distance;
            computers.entrySet().removeIf(entry -> {
                IComputerAccess computer = entry.getKey();
                if (computer == sender || !entry.getValue().isOpen(channel)) {
                    return false;
                }
                try {
                    computer.queueEvent("modem_message", computer.getAttachmentName(), channel, replyChannel, payload, away);
                    heard[0]++;
                    return false;
                } catch (NotAttachedException gone) {
                    return true;
                }
            });
        }
        return heard[0];
    }

    /** Drops every computer that is no longer attached, and every relay left with none. */
    static void sweep() {
        OPEN.values().forEach(computers -> computers.keySet().removeIf(computer -> {
            try {
                computer.getAttachmentName();
                return false;
            } catch (NotAttachedException gone) {
                return true;
            }
        }));
        OPEN.values().removeIf(Map::isEmpty);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.RELAY_MODEMS, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % SWEEP_TICKS == 0) {
            sweep();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        OPEN.clear();
    }
}
