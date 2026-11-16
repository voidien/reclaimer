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
