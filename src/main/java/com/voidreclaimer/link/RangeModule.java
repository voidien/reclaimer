package com.voidreclaimer.link;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A Range Module: the sensor module that makes the body wearing it a moving node of the signal network, with its own range
 * ({@code rangeModuleRange}), carrying the signal on (the owner's answer of 2026-11-16, the Antenna page, row {@code ar1116-range-module}).
 * A scout wearing one takes the network past the last Relay, and a shell beyond it can be linked or hopped to through it. While fitted it
 * drains energy each second, and in low power it passes nothing on. A body never relays to itself: a node where the body is reaches the
 * body only by the chain that reaches the node.
 *
 * <p>A shell left wearing one with the power for it stays a node while dormant, where its owner's list says it is
 * ({@link LinkState.KnownShell#relays}, set as it is left and each time the list sees it), so a scout that hops on keeps the link it
 * carried. A dormant shell drains nothing, but it can be charged: one that leaves low power on a Charging Pad passes the signal on again
 * within a second ({@link Links#relayed}). Only while its owner is online: the list is in the player file.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RangeModule {
    private static final int EVERY_TICKS = 20;

    private RangeModule() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/range} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.RANGE_MODULES));
    }

    /** Whether {@code player}'s body passes the signal on now: one is fitted, and it has the power for it. */
    public static boolean carries(ServerPlayer player) {
        return has(player) && Energy.canPowerSystems(player) && player.isAlive() && !player.isSpectator();
    }

    /** Whether a body holding {@code body} passes the signal on: one is fitted, and it is not in low power. */
    public static boolean carries(BodySnapshot body) {
        return body.body().hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.RANGE_MODULES)) && !body.energy().lowPower();
    }

    /** Whether {@code host}, a dormant shell, passes the signal on: a shell, wearing one, and not in low power. */
    public static boolean carries(BodyHost host) {
        return host.role() == HostRole.SHELL && Bodies.data(host).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.RANGE_MODULES))
                && !host.getData(ModAttachments.ENERGY).lowPower();
    }

    /**
     * Whether {@code known}, one of a player's shells, is a node of the network now ({@link #nodes}): left wearing a Range Module with the
     * power for it, not gone, wrecked or missing, and not the shell the player is in ({@code worn}). Read by {@code link shells} too.
     */
    public static boolean relaysNow(LinkState.KnownShell known, Optional<UUID> worn) {
        return known.relays() && !known.gone() && !known.wrecked() && !known.missing() && !worn.equals(Optional.of(known.shell()));
    }

    /** How far a Range Module passes the signal on, in blocks. */
    public static double range() {
        return Config.RANGE_MODULE_RANGE.get();
    }

    /**
     * The network's moving nodes: each online player's body that {@link #carries} the signal on, where it is, and each of their dormant
     * shells left so ({@link LinkState.KnownShell#relays}), where the list last saw it. Not the shell they are in (the body is
     * that), nor one a link looked for and did not find.
     */
    static List<RelayGraph.Node> nodes(MinecraftServer server) {
        List<RelayGraph.Node> nodes = new ArrayList<>();
        double range = range();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (carries(player)) {
                nodes.add(new RelayGraph.Node(new RelayGraph.Place(player.level().dimension(), player.position()), range));
            }
            LinkState state = Links.state(player);
            Optional<UUID> worn = state.link().map(LinkState.Link::shell);
            for (LinkState.KnownShell known : state.shells()) {
                if (relaysNow(known, worn)) {
                    nodes.add(new RelayGraph.Node(new RelayGraph.Place(known.at().dimension(), known.at().position()), range));
                }
            }
        }
        return nodes;
    }

    /** One second of {@code player}'s Range Module: its drain, if one is fitted. */
    public static void second(ServerPlayer player) {
        if (has(player)) {
            Energy.consume(player, Config.RANGE_MODULE_ENERGY.get().floatValue());
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            second(player);
        }
    }
}
