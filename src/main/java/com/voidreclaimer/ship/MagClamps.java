package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Which ships loaded Mag Clamps hold, so that a ship removed for good (by a command or an addon, not only unloaded) is let go as lost by its
 * clamp rather than waited for. Server side; a clamp says so as it locks and as it loads holding one.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MagClamps {
    private static final Map<UUID, Set<Long>> HELD = new HashMap<>();
    private static final Set<UUID> GONE = new HashSet<>();

    private MagClamps() {}

    /** The clamp at {@code clamp} holds {@code ship}. */
    /**
     * What the Helm's Mag Clamps key did: how many clamps aboard it switched, whether it switched them on, and how many of them redstone
     * keeps on anyway after it switched them off.
     */
    public record Toggled(int clamps, boolean on, int keptOn) {}

    /**
     * The Helm's Mag Clamps key (Ctrl+P by default): every loaded clamp built into the vessel of the Helm {@code pilot} sits in is switched
     * on, or, when any of them is switched on already, off. The key and a computer share one switch on each clamp ({@code setOn}), the last
     * to set it winning; redstone keeps a clamp on whatever the switch says. Null when {@code pilot} sits at no Helm aboard a vessel.
     */
    @javax.annotation.Nullable
    public static Toggled toggleAtHelm(net.minecraft.server.level.ServerPlayer pilot) {
        if (!(pilot.getVehicle() instanceof HelmSeat seat) || !(pilot.level() instanceof ServerLevel server)
                || !(server.getBlockEntity(seat.helmPos()) instanceof HelmBlockEntity helm)) {
            return null;
        }
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = Ships.shipAt(server, helm.getBlockPos());
        return ship == null ? null : toggle(server, ship.getUniqueId());
    }

    /** Switches every loaded clamp built into {@code ship} on, or off when any of them is switched on already. */
    public static Toggled toggle(ServerLevel level, UUID ship) {
        java.util.List<MagClampBlockEntity> clamps = MagClampPull.aboard(level, ship);
        boolean on = clamps.stream().noneMatch(MagClampBlockEntity::computerOn);
        int keptOn = 0;
        for (MagClampBlockEntity clamp : clamps) {
            clamp.setComputerOn(on);
            if (!on && clamp.isOn()) {
                keptOn++;
            }
        }
        return new Toggled(clamps.size(), on, keptOn);
    }

    static void hold(UUID ship, BlockPos clamp) {
        HELD.computeIfAbsent(ship, id -> new HashSet<>()).add(clamp.asLong());
    }

    /** The clamp at {@code clamp} holds {@code ship} no more: it let go, lost it, was broken or unloaded. */
    static void letGo(UUID ship, BlockPos clamp) {
        Set<Long> clamps = HELD.get(ship);
        if (clamps != null && clamps.remove(clamp.asLong()) && clamps.isEmpty()) {
            HELD.remove(ship);
        }
        if (!HELD.containsKey(ship)) {
            GONE.remove(ship);
        }
    }

    /** Whether a loaded Mag Clamp holds {@code ship}, from aboard another vessel or the world. */
    public static boolean isHeld(UUID ship) {
        return HELD.containsKey(ship);
    }

    /** Whether the held ship {@code ship} was removed for good. */
    static boolean gone(UUID ship) {
        return GONE.contains(ship);
    }

    /** A world left: the next one starts with nothing held. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
        GONE.clear();
    }

    /** Called when the mod is constructed: Sable says which ships are removed for good, and which only unload. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        UUID id = ship.getUniqueId();
                        if (reason == SubLevelRemovalReason.REMOVED && HELD.containsKey(id)) {
                            GONE.add(id);
                        }
                    }
                });
            }
        });
    }
}
