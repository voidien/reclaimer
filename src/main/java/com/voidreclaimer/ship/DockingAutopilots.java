package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.HelmAutopilotEndedEvent;
import com.voidreclaimer.api.event.ShipDockedEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Tells of the end a Helm cannot tell of itself: the Docking Clamp its script's {@code approachDock} flew in to took the vessel. The
 * vessel's blocks are the station's from then, the Helm that flew it is gone from its plot and the one on the station knows nothing of
 * a script. So each Helm under that command says so here every tick, and a vessel docked within {@link #FRESH} ticks of saying so, its
 * Helm's script still holding the command, ends the command {@link Autopilot#DOCKED}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DockingAutopilots {
    /** How long ago a Helm may last have said it flies in, in ticks, for a dock to be its command's: Helm and clamp tick in either order. */
    static final long FRESH = 2;

    private record Flying(ResourceKey<Level> level, HelmBlockEntity helm, BlockPos at, long tick) {}

    private static final Map<UUID, Flying> FLYING = new HashMap<>();

    private DockingAutopilots() {}

    /** The Helm at {@code helm}, on the vessel {@code ship}, flies in to a clamp under a script's command this tick. */
    static void flying(ServerLevel level, UUID ship, HelmBlockEntity helm) {
        long now = level.getGameTime();
        // Commands that ended some other way leave their line: they go here, so the map holds only vessels flying in now.
        FLYING.values().removeIf(old -> now - old.tick() > FRESH && old.level() == level.dimension());
        FLYING.put(ship, new Flying(level.dimension(), helm, helm.getBlockPos().immutable(), now));
    }

    @SubscribeEvent
    static void onShipDocked(ShipDockedEvent event) {
        Flying flying = FLYING.remove(event.getVessel());
        // The command must still stand at the Helm that flew: one the script ended, or that ended itself, a tick before the dock is not told.
        HelmBlockEntity.Script script = flying == null ? null : flying.helm().script();
        if (script != null && script.autopilot() instanceof Autopilot.ApproachDock && flying.level() == event.getLevel().dimension()
                && event.getLevel().getGameTime() - flying.tick() <= FRESH) {
            NeoForge.EVENT_BUS.post(new HelmAutopilotEndedEvent(event.getLevel(), flying.at(), event.getVessel(), new Autopilot.ApproachDock().name(), Autopilot.DOCKED));
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FLYING.clear();
    }
}
