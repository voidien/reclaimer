package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.display.HoloNetworkMap;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.network.SignalMapperPayload;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Signal Mapper: a sensor that shows coverage as a small holo map on the HUD. It is the map a Holo Projector draws of the network, centred on
 * the body, with the seat a link runs from added to what the relays reach.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SignalMapper {
    private static final int EVERY_TICKS = 40;
    /** The swarm's marks change only as the body moves far or the swarm changes, so they go out less often (swarm-mapping-marks). */
    private static final int MARKS_EVERY_TICKS = 100;

    /** A map, and how far out it goes from its middle, in blocks. */
    public record Picture(byte[] image, int radius) {}

    private SignalMapper() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/signal_mapper} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.SIGNAL_MAPPER_MODULES));
    }

    /** What {@code player} sees now, in the level they are in. */
    public static Picture of(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<HoloNetworkMap.Node> nodes = new ArrayList<>();
        for (RelayList.Entry relay : Relays.of(level).relays()) {
            nodes.add(new HoloNetworkMap.Node(relay.position().x, relay.position().z, relay.lit()));
        }
        Links.state(player).link().filter(link -> link.seat().isPresent() && link.from().dimension().equals(level.dimension())).ifPresent(link -> {
            Vec3 seat = link.from().position();
            nodes.add(new HoloNetworkMap.Node(seat.x, seat.z, true, link.reach().orElseGet(() -> Signal.range(player.server, link.from()))));
        });
        Vec3 at = player.position();
        // The map widens to the swarm's mapping reach (swarm-mapping-marks), so what it marks lies on it.
        int radius = Math.max(HoloNetworkMap.radius(nodes, at.x, at.z), com.voidreclaimer.dyson.SwarmMapping.reach(player.server));
        return new Picture(HoloNetworkMap.draw(nodes, at.x, at.z, radius, Signal.relayRange(player.server), HoloProjectorBlockEntity.NETWORK_COLOURS), radius);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.SIGNAL_MAPPER, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (has(player)) {
                    Picture picture = of(player);
                    PacketDistributor.sendToPlayer(player, new SignalMapperPayload(picture.image(), picture.radius()));
                }
            }
        }
        if (event.getServer().getTickCount() % MARKS_EVERY_TICKS == 0) {
            int reach = com.voidreclaimer.dyson.SwarmMapping.reach(event.getServer());
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (has(player)) {
                    PacketDistributor.sendToPlayer(player, new com.voidreclaimer.network.SwarmMarksPayload(
                            com.voidreclaimer.dyson.SwarmMapping.marks(player.serverLevel(), player.getX(), player.getZ(), reach)));
                }
            }
        }
    }
}
