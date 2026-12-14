package com.voidreclaimer.compat.cc;

import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.StationShares;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * The shared-marker list of a Station Core or Station Anchor for CC ({@link StationShares}): a computer at a station edits it as its
 * builder would at the station's screen (the owner's answer of 2026-12-14), but only one its builder or an operator placed
 * ({@link ComputerPlacers}, {@link StationShares#mayEditFrom}; the owner's answer {@code n1214e-q-cc-share-who}). Any computer may read it.
 * Players are named, not given by id.
 */
final class StationSharing {
    private StationSharing() {}

    /** The names of the players on the list, in the order they were added. */
    static List<String> names(StationHeart heart) {
        MinecraftServer server = heart.getLevel() == null ? null : heart.getLevel().getServer();
        return heart.sharedWith().stream().map(player -> server == null ? player.toString() : StationShares.name(server, player)).toList();
    }

    /** The station builder's name ({@link StationShares#name}), or null when it has none (a machine placed its heart). */
    static String builder(StationHeart heart) {
        UUID owner = heart.owner();
        MinecraftServer server = heart.getLevel() == null ? null : heart.getLevel().getServer();
        return owner == null ? null : server == null ? owner.toString() : StationShares.name(server, owner);
    }

    /**
     * Puts the player called {@code name} on the list ({@code on}) or takes them off, for the computer {@code computer}; returns whether the
     * list changed.
     */
    static boolean set(StationHeart heart, IComputerAccess computer, String name, boolean on) throws LuaException {
        if (heart.owner() == null) {
            throw new LuaException("This station has no builder: every player sees its marker");
        }
        MinecraftServer server = heart.getLevel() == null ? null : heart.getLevel().getServer();
        if (server == null) {
            throw new LuaException("This station is not in a loaded world");
        }
        Optional<UUID> placer = ComputerPlacers.of(server, computer);
        if (!StationShares.mayEditFrom(server, placer, heart.owner())) {
            throw new LuaException("Only a computer the station's builder or an operator placed can change who sees its marker");
        }
        UUID player = StationShares.find(server, name, heart.sharedWith())
                .orElseThrow(() -> new LuaException(on ? "No player called " + name + " is online" : "No player called " + name + " is on the list"));
        return heart.share(player, on);
    }
}
