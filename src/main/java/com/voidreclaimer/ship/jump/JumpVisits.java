package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.JumpPlacesEvent;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.station.StationList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The jump places that make themselves known (jump drive PR 2c): once a second, a station or a Relay becomes known to a player when a
 * body of theirs (the player, or a shell of theirs) is within {@code jump.knownReach} of it, and every place a player knows takes its
 * name and place from the level's list while the list has it, so a station on a moving vessel is where it was last seen. The player's
 * own Backup Cores are always known and are read from their own list, not kept here.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class JumpVisits {
    /** The kind of a place a station heart makes; its id is the heart's. */
    public static final ResourceLocation STATION = VoidReclaimer.id("station");
    /** The kind of a place a Relay makes; its id is the Relay's own, kept wherever a ship takes it. */
    public static final ResourceLocation RELAY = VoidReclaimer.id("relay");
    private static final int EVERY = 20;

    private JumpVisits() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.JUMP_VISITS, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            look(level);
        }
    }

    /** One look round {@code level}: its stations and Relays against every online player's bodies in it. */
    public static void look(ServerLevel level) {
        List<JumpPlaces.Known> listed = listed(level);
        if (listed.isEmpty()) {
            return;
        }
        Map<UUID, List<Vec3>> bodies = new HashMap<>();
        for (ServerPlayer player : level.players()) {
            bodies.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(player.position());
        }
        for (BodyHost shell : level.getEntities(EntityTypeTest.forClass(BodyHost.class),
                host -> host.role() == HostRole.SHELL && host.owner() != null && host.isAlive())) {
            bodies.computeIfAbsent(shell.owner(), id -> new ArrayList<>()).add(shell.position());
        }
        double reach = Config.JUMP_KNOWN_REACH.get();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            List<Vec3> mine = bodies.getOrDefault(player.getUUID(), List.of());
            List<JumpPlaces.Known> near = listed.stream()
                    .filter(place -> mine.stream().anyMatch(at -> at.distanceToSqr(place.lastSeen()) <= reach * reach)).toList();
            JumpPlaces before = JumpMarks.of(player);
            JumpPlaces after = before.seen(near, listed);
            if (after != before) {
                player.setData(ModAttachments.JUMP_PLACES, after);
            }
        }
    }

    /** {@code level}'s stations and Relays as jump places, where its lists last saw them, and every place an addon adds ({@link JumpPlacesEvent}). */
    static List<JumpPlaces.Known> listed(ServerLevel level) {
        List<JumpPlacesEvent.Place> ours = new ArrayList<>();
        for (StationList.Entry station : level.getData(ModAttachments.STATIONS).stations()) {
            ours.add(new JumpPlacesEvent.Place(STATION, station.id(), station.name(), station.position()));
        }
        for (RelayList.Entry relay : level.getData(ModAttachments.RELAYS).relays()) {
            ours.add(new JumpPlacesEvent.Place(RELAY, relay.id(), "", relay.position()));
        }
        JumpPlacesEvent event = NeoForge.EVENT_BUS.post(new JumpPlacesEvent(level, ours));
        return event.getPlaces().stream().map(place -> new JumpPlaces.Known(place.kind(), place.id(), level.dimension(), place.name(), place.at())).toList();
    }
}
