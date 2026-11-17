package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.HelmAutopilotEndedEvent;
import com.voidreclaimer.api.event.ShipDockedEvent;
import java.util.ArrayList;
import java.util.List;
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
 * Tells of the end a Helm cannot tell of itself: a Docking Clamp took the vessel, the one its script's {@code approachDock} flew in to
 * or, under any other command, whichever did. The vessel's blocks are the station's from then, the Helm that flew it is gone from its
 * plot and the one on the station knows nothing of a script. So each Helm under a command says so here every tick, and a vessel docked
 * within {@link #FRESH} ticks of saying so, its Helm's script still holding a command, ends that command {@link Autopilot#DOCKED}.
 * The end says where the Helm went ({@code HelmAutopilotEndedEvent.getMovedTo}, from {@code ShipDockedEvent.getLanding}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DockingAutopilots {
    /** How long ago a Helm may last have said it flies, in ticks, for a dock to be its command's end: Helm and clamp tick in either order. */
    static final long FRESH = 2;

    private record Flying(ResourceKey<Level> level, HelmBlockEntity helm, long tick) {}

    /** A Helm on a vessel: a vessel may have more than one, each with its own script and command. */
    private record Place(UUID ship, BlockPos at) {}

    private static final Map<Place, Flying> FLYING = new java.util.LinkedHashMap<>();

    private DockingAutopilots() {}

    /** The Helm {@code helm}, on the vessel {@code ship}, flies under a script's command this tick. */
    static void flying(ServerLevel level, UUID ship, HelmBlockEntity helm) {
        long now = level.getGameTime();
        // Commands that ended some other way leave their line: they go here, so the map holds only vessels flying in now.
        FLYING.values().removeIf(old -> now - old.tick() > FRESH && old.level() == level.dimension());
        FLYING.put(new Place(ship, helm.getBlockPos().immutable()), new Flying(level.dimension(), helm, now));
    }

    @SubscribeEvent
    static void onShipDocked(ShipDockedEvent event) {
        // Taken out before anything is told: a listener may dock or fly.
        List<Map.Entry<Place, Flying>> aboard = new ArrayList<>();
        for (var it = FLYING.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Place, Flying> entry = it.next();
            if (entry.getKey().ship().equals(event.getVessel())) {
                aboard.add(entry);
                it.remove();
            }
        }
        for (Map.Entry<Place, Flying> entry : aboard) {
            Flying flying = entry.getValue();
            // The command must still stand at the Helm that flew: one that ended a tick before the dock was told then, its own way.
            HelmBlockEntity.Script script = flying.helm().script();
            if (script != null && script.autopilot() != null && flying.level() == event.getLevel().dimension()
                    && event.getLevel().getGameTime() - flying.tick() <= FRESH) {
                var end = flying.helm().endByDock(script.autopilot());
                NeoForge.EVENT_BUS.post(new HelmAutopilotEndedEvent(event.getLevel(), entry.getKey().at(), event.getVessel(), script.autopilot().name(), Autopilot.DOCKED,
                        event.getLanding(entry.getKey().at()), end.serial(), end.own()));
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FLYING.clear();
    }
}
