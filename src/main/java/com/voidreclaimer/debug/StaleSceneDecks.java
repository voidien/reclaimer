package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Takes away an orbit scene's old deck that loads after the scene was built again ({@code scene orbit}, {@code scene orbit hole},
 * {@code scene orbit launch}). A build takes the old decks away first ({@link OrbitScene#removeAll}), but only those loaded then: Sable
 * brings a ship back later than its chunks, and on a slow machine past the scene's wait, so an old deck still going round came back after
 * the build, on the new deck's circle, and met it (the owner's run on the T14, 2026-12-11: the second {@code scene orbit launch} deck
 * tumbled during its burn and the server's tick rose to 89 ms). Each build names its decks here; a ship that joins the level later with a
 * scene's name and is not one of that scene's latest decks is removed at the end of the server tick, outside any physics step, and the
 * level's players are told. Kept only while the server runs: after a restart nothing is built yet, so nothing is taken.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class StaleSceneDecks {
    /** Each scene's name prefix, and the decks of its latest build. */
    private static final Map<String, Set<UUID>> LATEST = new ConcurrentHashMap<>();
    /** Ships that joined a level since the last server tick, looked at once their names are set. */
    private static final Queue<Joined> JOINED = new ConcurrentLinkedQueue<>();

    private record Joined(ServerLevel level, UUID ship) {}

    private StaleSceneDecks() {}

    /** Called when the mod is constructed, before any level has a ship. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        if (!LATEST.isEmpty()) {
                            JOINED.add(new Joined(server, ship.getUniqueId()));
                        }
                    }
                });
            }
        });
    }

    /** The scene named by {@code prefix} was just built with {@code decks}: any other deck of that name that joins later is an old one. */
    public static void built(String prefix, Collection<UUID> decks) {
        LATEST.put(prefix, Set.copyOf(decks));
    }

    /**
     * The scene prefix that makes a ship named {@code name} with id {@code ship} an old deck: a prefix it starts with whose latest build
     * does not hold it. Null for a ship of no scene, one of a scene not built since the server started, or one of the latest decks.
     */
    @Nullable
    static String staleFor(Map<String, Set<UUID>> latest, @Nullable String name, UUID ship) {
        if (name == null) {
            return null;
        }
        for (Map.Entry<String, Set<UUID>> scene : latest.entrySet()) {
            if (name.startsWith(scene.getKey()) && !scene.getValue().contains(ship)) {
                return scene.getKey();
            }
        }
        return null;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (JOINED.isEmpty()) {
            return;
        }
        List<Joined> joined = new ArrayList<>();
        for (Joined j; (j = JOINED.poll()) != null; ) {
            joined.add(j);
        }
        for (Joined j : joined) {
            SubLevelContainer container = SubLevelContainer.getContainer(j.level());
            if (container == null) {
                continue;
            }
            for (var sub : List.copyOf(container.getAllSubLevels())) {
                if (!(sub instanceof ServerSubLevel ship) || !ship.getUniqueId().equals(j.ship()) || ship.isRemoved()) {
                    continue;
                }
                if (staleFor(LATEST, ship.getName(), ship.getUniqueId()) != null) {
                    String name = ship.getName();
                    OrbitBurn.forget(ship.getUniqueId());
                    container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    VoidReclaimer.LOGGER.info("Took away an old orbit scene deck, {} ({}), that loaded after the scene was built again", name, ship.getUniqueId());
                    Component said = Component.literal("Took away an old deck of the orbit scene, " + name
                            + ", that loaded after the scene was built again: it would have met the new one").withStyle(ChatFormatting.GOLD);
                    j.level().players().forEach(p -> p.sendSystemMessage(said));
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LATEST.clear();
        JOINED.clear();
    }
}
