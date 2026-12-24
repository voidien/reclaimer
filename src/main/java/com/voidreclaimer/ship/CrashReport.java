package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.blockwear.SwarmMend;
import com.voidreclaimer.earth.ShipPortalTravel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The crash report (crash damage PR 3; the owner's answer of 2026-12-18, `docs/design/ships-and-stations.md`, "Crash damage: the feel,
 * the warning and the Repair Bay"): a second after a vessel's first crashed block, its crew reads one chat line with how many of its blocks
 * cracked and broke, and about how much dust the Nanite Swarm needs to mend the cracks. A crash that goes on for several ticks is one report.
 * {@link ShipCrashEvent} is heard last and uncancelled, as {@code CCEventBridge} hears it; a block of the world the vessel broke is on no
 * vessel and is not counted.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CrashReport {
    private CrashReport() {}

    /** Ticks from a vessel's first crashed block to its report: a crash lasting a few ticks is told once, whole. */
    static final int WAIT = 20;

    /** How many sent reports {@link #last} keeps, for the tests. */
    static final int KEPT = 16;

    public static final String KEY = "message.void_reclaimer.crash_report";

    /** One vessel's crash so far: its blocks that broke, those that cracked and stayed, and the dust a mend of those cracks costs. */
    public record Tally(int broken, int cracked, float dust) {
        Tally add(boolean breaks, float mendDust) {
            return breaks ? new Tally(broken + 1, cracked, dust) : new Tally(broken, cracked + 1, dust + mendDust);
        }

        /** The dust as told: rounded up, so "about" never says less than the mend costs. */
        public int dustTold() {
            return (int) Math.ceil(dust - 1e-4f);
        }
    }

    private static final class Open {
        final ServerSubLevel ship;
        final long first;
        Tally tally = new Tally(0, 0, 0);

        Open(ServerSubLevel ship, long first) {
            this.ship = ship;
            this.first = first;
        }
    }

    private static final Map<UUID, Open> OPEN = new HashMap<>();
    private static final Map<UUID, Tally> LAST = Collections.synchronizedMap(new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Tally> eldest) {
            return size() > KEPT;
        }
    });

    /** Whether a crash first heard at {@code first} is told at {@code now}. */
    static boolean due(long first, long now) {
        return now - first >= WAIT;
    }

    /** The dust one crash hit's cracks cost: a stage's mend for each stage it wore, and at least one. */
    static float mendDust(float perStage, int stages) {
        return perStage * Math.max(1, stages);
    }

    /** The last report sent for the vessel {@code ship}, or null. For the tests. */
    public static Tally last(UUID ship) {
        return LAST.get(ship);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCrash(ShipCrashEvent event) {
        CrashTripwire.guard(event.getLevel().getServer(), "CrashReport crash", () -> crash(event));
    }

    private static void crash(ShipCrashEvent event) {
        ServerLevel level = event.getLevel();
        ServerSubLevel ship = Ships.shipAt(level, event.getPos());
        if (ship == null) {
            return;
        }
        float dust = event.isBreak() ? 0 : mendDust(SwarmMend.cost(level, level.getBlockState(event.getPos())).total(), event.getStages());
        Open open = OPEN.computeIfAbsent(ship.getUniqueId(), id -> new Open(ship, level.getServer().getTickCount()));
        open.tally = open.tally.add(event.isBreak(), dust);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        CrashTripwire.guard(event.getServer(), "CrashReport tick", () -> tick(event));
    }

    private static void tick(ServerTickEvent.Post event) {
        if (OPEN.isEmpty()) {
            return;
        }
        long now = event.getServer().getTickCount();
        List<Map.Entry<UUID, Open>> done = new ArrayList<>();
        for (Map.Entry<UUID, Open> entry : OPEN.entrySet()) {
            if (due(entry.getValue().first, now)) {
                done.add(entry);
            }
        }
        for (Map.Entry<UUID, Open> entry : done) {
            OPEN.remove(entry.getKey());
            Open open = entry.getValue();
            LAST.put(entry.getKey(), open.tally);
            com.voidreclaimer.ship.identity.ShipRegistry.crashed(event.getServer(), entry.getKey());
            if (open.ship.isRemoved() || !(open.ship.getLevel() instanceof ServerLevel level)) {
                continue;
            }
            Component line = Component.translatable(KEY, open.tally.cracked(), open.tally.broken(), open.tally.dustTold());
            for (ServerPlayer player : ShipPortalTravel.crewOf(level, open.ship)) {
                player.sendSystemMessage(line);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        OPEN.clear();
        LAST.clear();
    }
}
