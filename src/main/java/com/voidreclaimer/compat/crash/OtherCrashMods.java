package com.voidreclaimer.compat.crash;

import com.voidreclaimer.VoidReclaimer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Other mods that also break a Sable ship's blocks in a crash (the owner, 2026-12-18; `docs/design/ships-and-stations.md`, "Crash damage:
 * the feel, the warning and the Repair Bay"). Sable: Destructive reacts to every Sable contact, ours to a ship's change of speed, so with
 * both loaded one crash breaks blocks twice, and the blocks it removes leave no ghost, wear or {@code ShipCrashEvent}. Nothing is turned off
 * here (that would be a gameplay rule): the server logs a warning at start, and each operator is told once in chat per server run.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class OtherCrashMods {
    private OtherCrashMods() {}

    /** Mod id to the name a player knows it by. */
    static final Map<String, String> KNOWN = new LinkedHashMap<>(Map.of("sabledestructive", "Sable: Destructive"));

    /** Whether operators were told this server run. */
    private static volatile boolean told;

    /** The names of the known crash mods that {@code loaded} says are present, in the order of {@link #KNOWN}. */
    static List<String> loaded(Predicate<String> loaded) {
        return KNOWN.entrySet().stream().filter(e -> loaded.test(e.getKey())).map(Map.Entry::getValue).toList();
    }

    /** Whether to tell this player: an operator, a crash mod loaded, and nobody told yet this run. */
    static boolean tells(boolean operator, List<String> found, boolean alreadyTold) {
        return operator && !found.isEmpty() && !alreadyTold;
    }

    private static List<String> found() {
        return loaded(id -> ModList.get().isLoaded(id));
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        told = false;
        for (String name : found()) {
            VoidReclaimer.LOGGER.warn("{} is loaded: it and Void Reclaimer both break a ship's blocks in a crash, so a crash breaks blocks twice, and the blocks {} removes leave no ghost for repair", name, name);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<String> found = found();
        if (!tells(player.hasPermissions(2), found, told)) return;
        told = true;
        for (String name : found) {
            player.sendSystemMessage(Component.translatable("message.void_reclaimer.other_crash_mod", name));
        }
    }
}
