package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps the per-level {@link StationList} up to date: every loaded Station Core registers itself when its chunk loads,
 * and once a second the list of names and world positions is rebuilt and, when it changed, stored on the level, which
 * syncs it to every player there. A station whose chunk has unloaded stays listed where it was last seen, so its marker
 * stays on the HUD; it goes only once its chunk is loaded again with no heart of its id in it (broken, or its ship gone).
 * Also answers the Replicator's "am I at a station" question from that list.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Stations {
    /** Ticks between refreshes of the station lists. */
    public static final int REFRESH_TICKS = 20;
    private static final Set<StationHeart> CORES = Collections.newSetFromMap(new IdentityHashMap<>());

    private Stations() {}

    /** Server thread only; a removed core is forgotten at the next refresh. */
    static void track(StationHeart core) {
        CORES.add(core);
    }

    /**
     * Whether a loaded heart other than {@code except}, in any level, holds station id {@code id}: two Cores with one id confuse
     * everything that looks a station up by it. Server thread only.
     */
    static boolean held(UUID id, StationHeart except) {
        for (StationHeart heart : CORES) {
            if (heart != except && !heart.isRemoved() && heart.id().equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** The hearts of {@code level} that are loaded now, for a readout. Server thread only. */
    public static List<StationHeart> hearts(ServerLevel level) {
        List<StationHeart> hearts = new ArrayList<>();
        for (StationHeart heart : CORES) {
            if (!heart.isRemoved() && heart.getLevel() == level) {
                hearts.add(heart);
            }
        }
        return hearts;
    }

    /**
     * How many Replicator ticks of progress the player makes this game tick: the fastest station within range sets the
     * speed, and a fraction of one (an Anchor's 1.5) is spread over ticks by the level's game time.
     */
    public static int replicatorSteps(ServerPlayer player) {
        StationList list = player.serverLevel().getData(ModAttachments.STATIONS);
        return StationMath.stepsAt(list.fastest(player.position(), Config.STATION_RANGE.get()), player.serverLevel().getGameTime());
    }

    /**
     * Whether the chunk at {@code position} is loaded in {@code level}, so a station there would have registered: a listed
     * station outside one is only out of sight, kept as it was last seen.
     */
    public static boolean loaded(ServerLevel level, Vec3 position) {
        return level.hasChunk(SectionPos.blockToSectionCoord(position.x), SectionPos.blockToSectionCoord(position.z));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % REFRESH_TICKS != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            refresh(level);
        }
    }

    /** Rebuilds {@code level}'s list from its loaded hearts, keeping the stations listed before whose chunks have unloaded. */
    static void refresh(ServerLevel level) {
        List<StationList.Entry> entries = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (Iterator<StationHeart> it = CORES.iterator(); it.hasNext();) {
            StationHeart core = it.next();
            if (core.isRemoved()) {
                it.remove();
                continue;
            }
            if (core.getLevel() != level) {
                continue;
            }
            entries.add(new StationList.Entry(core.stationName(), core.id(), core.worldSpot(), core.ship() != null, core.replicatorSpeed(),
                    StationList.Shares.of(core), Optional.ofNullable(core.owner()), core.sharedWith()));
            seen.add(core.id());
        }
        StationList before = level.getData(ModAttachments.STATIONS);
        for (StationList.Entry was : before.stations()) {
            if (!seen.contains(was.id()) && !loaded(level, was.position())) {
                entries.add(was);
            }
        }
        StationList fresh = new StationList(entries);
        if (!fresh.equals(before)) {
            level.setData(ModAttachments.STATIONS, fresh);
        }
        StationSplit.sweep(level, hearts(level));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        CORES.clear();
        PreviewArming.SERVER.clear();
    }

    /** A player who leaves takes their station preview with them. */
    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PreviewArming.SERVER.forget(event.getEntity().getUUID());
    }
}
