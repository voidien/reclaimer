package com.voidreclaimer.debug;

import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperLinks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug drones} (the owner's answer {@code n1209n-idea-debug-drones}): the saved drone index ({@link DroneIndex},
 * Control Panel plan PR 58), one line a drone: its id, its owner, whether it is loaded now, its last place and dimension, its links and its
 * link number, then a count of the rows that could not be read. A grid that lists a drone as not loaded, or lists none, reads from this
 * index; this shows what it holds without opening the save. Read-only: it writes nothing and loads no chunk.
 */
public final class DronesReadout {
    /** The most drones listed, so a big world's index does not flood the chat. */
    static final int MOST = 24;

    private DronesReadout() {}

    public static int show(CommandSourceStack source, Optional<ServerPlayer> owner) {
        MinecraftServer server = source.getServer();
        DroneIndex index = DroneIndex.of(server);
        List<DroneIndex.Row> rows = owner.map(player -> index.ownedBy(player.getUUID())).orElseGet(index::rows);
        List<String> lines = lines(rows, index.unread().size(), id -> name(server, id), id -> loaded(server, id));
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return rows.size();
    }

    /**
     * The readout of {@code rows}: a heading, one line a drone (at most {@link #MOST}, then how many more), and the count of {@code unread}
     * rows when there are any. {@code names} names an owner; {@code loaded} says whether a drone's entity is in a level now.
     */
    static List<String> lines(List<DroneIndex.Row> rows, int unread, Function<UUID, String> names, Predicate<UUID> loaded) {
        List<String> lines = new ArrayList<>();
        lines.add("Drone index: " + rows.size() + (rows.size() == 1 ? " drone" : " drones"));
        for (int i = 0; i < Math.min(rows.size(), MOST); i++) {
            lines.add(line(rows.get(i), names, loaded));
        }
        if (rows.size() > MOST) lines.add("  and " + (rows.size() - MOST) + " more");
        if (unread > 0) lines.add("  " + unread + (unread == 1 ? " row" : " rows") + " that can't be read, kept as saved");
        return lines;
    }

    /** One drone's line. */
    static String line(DroneIndex.Row row, Function<UUID, String> names, Predicate<UUID> loaded) {
        Vec3 at = row.place();
        return String.format(Locale.ROOT, "  %s owner %s, %s, at %.1f %.1f %.1f in %s, links %s, link number %d",
                row.drone().toString().substring(0, 8),
                row.owner().map(names).orElse("none"),
                loaded.test(row.drone()) ? "loaded" : "not loaded",
                at.x, at.y, at.z, row.dimension().location(), links(row.links()), row.epoch());
    }

    /** The links set in {@code links}, by name, or "none". */
    static String links(HelperLinks links) {
        List<String> set = new ArrayList<>();
        add(set, "source", links.source());
        add(set, "destination", links.destination());
        add(set, "mine", links.mine());
        add(set, "collect", links.collect());
        add(set, "repair", links.repair());
        add(set, "watch", links.watch());
        return set.isEmpty() ? "none" : String.join(" ", set);
    }

    private static void add(List<String> set, String name, Optional<BlockPos> pos) {
        pos.ifPresent(p -> set.add(name + " " + p.getX() + "," + p.getY() + "," + p.getZ()));
    }

    /** An owner's name: online, then the profile cache, then the id's first eight characters. */
    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getGameProfile().getName();
        var cache = server.getProfileCache();
        if (cache != null) {
            var profile = cache.get(id);
            if (profile.isPresent()) return profile.get().getName();
        }
        return id.toString().substring(0, 8);
    }

    /** Whether drone {@code id}'s entity is in any level now. */
    private static boolean loaded(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) != null) return true;
        }
        return false;
    }
}
