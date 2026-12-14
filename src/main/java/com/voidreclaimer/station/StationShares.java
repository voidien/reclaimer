package com.voidreclaimer.station;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The players a station's builder shared its HUD marker with (the owner's answers of 2026-12-14 to
 * {@code n1213c-q-station-marks-sharing}: a list for each station, edited by its builder at its heart's screen, or by a computer at it).
 * Being on it gives the marker only: the station's perks, screens and drone charging are the same for every player. A station with no
 * builder has no list, since everyone sees its marker. Kept by each {@link StationHeart}, saved under {@link #TAG}.
 */
public final class StationShares {
    /** Where a heart saves its list: player ids, in the order they were added. */
    public static final String TAG = "shared_with";

    private final List<UUID> players = new ArrayList<>();

    /** The players on the list, in the order they were added. */
    public List<UUID> players() {
        return List.copyOf(players);
    }

    /** Puts {@code player} on the list ({@code on}) or takes them off. Returns whether the list changed. */
    public boolean set(UUID player, boolean on) {
        if (on) {
            if (players.contains(player)) {
                return false;
            }
            return players.add(player);
        }
        return players.remove(player);
    }

    /** Reads the list from a heart's saved data; none saved is an empty list, and an entry that is no player id is skipped alone. */
    public void load(CompoundTag tag) {
        players.clear();
        for (Tag entry : tag.getList(TAG, Tag.TAG_INT_ARRAY)) {
            if (!(entry instanceof net.minecraft.nbt.IntArrayTag ints) || ints.size() != 4) {
                continue;
            }
            UUID player = NbtUtils.loadUUID(entry);
            if (!players.contains(player)) {
                players.add(player);
            }
        }
    }

    /** Writes the list into a heart's saved data, nothing when it is empty. */
    public void save(CompoundTag tag) {
        if (players.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        players.forEach(player -> list.add(NbtUtils.createUUID(player)));
        tag.put(TAG, list);
    }

    /**
     * Whether {@code player} may change the list of a station built by {@code owner}: its builder, or an operator. A station with no
     * builder has no list.
     */
    public static boolean mayEdit(ServerPlayer player, @Nullable UUID owner) {
        return owner != null && !player.isSpectator() && (owner.equals(player.getUUID()) || player.hasPermissions(2));
    }

    /**
     * Whether a computer placed by {@code placer} may change the list of a station built by {@code owner} (the owner's answer
     * {@code n1214e-q-cc-share-who}): one its builder placed, or an operator (permission level 2, by the server's operator list, so online or
     * not). One placed by nobody known never may, and a station with no builder has no list.
     */
    public static boolean mayEditFrom(MinecraftServer server, Optional<UUID> placer, @Nullable UUID owner) {
        if (owner == null || placer.isEmpty()) {
            return false;
        }
        UUID player = placer.get();
        return owner.equals(player) || server.getProfilePermissions(new com.mojang.authlib.GameProfile(player, name(server, player))) >= 2;
    }

    /**
     * A player's name: online, else as the server's profile cache last saw them (read by id, which never asks the network), else their
     * id.
     */
    public static String name(MinecraftServer server, UUID player) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        var cache = server.getProfileCache();
        return Optional.ofNullable(cache).flatMap(profiles -> profiles.get(player)).map(com.mojang.authlib.GameProfile::getName)
                .orElse(player.toString());
    }

    /**
     * The player called {@code name} (case ignored) among those online and those already on {@code listed}, for a computer. Never by
     * the profile cache's name lookup: on a miss that asks Mojang's servers on the server thread, and offline it makes up a player.
     */
    public static Optional<UUID> find(MinecraftServer server, String name, List<UUID> listed) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return Optional.of(online.getUUID());
        }
        return listed.stream().filter(player -> name(server, player).equalsIgnoreCase(name)).findFirst();
    }

    /** Whether {@code player} may be put on a list: only a player online now, so a list holds only real players and stays short. */
    public static boolean mayAdd(MinecraftServer server, UUID player) {
        return server.getPlayerList().getPlayer(player) != null;
    }
}
