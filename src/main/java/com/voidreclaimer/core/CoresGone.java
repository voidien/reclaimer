package com.voidreclaimer.core;

import com.mojang.serialization.Codec;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;

/**
 * The Backup Cores that went while their owner was offline (the owner's answer to {@code n1118g-core-gone-offline}): the places they stood.
 * A core aboard a vessel that a black hole took, or that crossed a portal, is not in the world to be found when its owner logs in, and a
 * place in a ship's plot with no ship loaded reads as an unloaded ship, whose core must stay listed ({@link BackupCores#refresh}). So the
 * game writes the place down as the core goes, the one moment it knows the ship is gone, and at the owner's next login
 * {@link BackupCores} takes those places off their list. It is the overworld's and saved with it, since the owner's own data cannot be
 * written while they are away.
 *
 * @param gone each owner's places, in the order they were written
 */
public record CoresGone(Map<UUID, List<GlobalPos>> gone) {
    public static final CoresGone EMPTY = new CoresGone(Map.of());

    /**
     * Read one owner and one place at a time: a ledger is an attachment on the overworld, and one that fails to read comes back empty and
     * is written over (empty) at the next save, so one bad entry must cost that entry alone.
     */
    public static final Codec<CoresGone> CODEC = ModCodecs.eachEntryOnItsOwn(
            UUIDUtil.STRING_CODEC, ModCodecs.eachOnItsOwn(GlobalPos.CODEC, "a place a Backup Core went from"), "an owner's gone Backup Cores")
            .xmap(CoresGone::new, CoresGone::gone);

    public CoresGone {
        Map<UUID, List<GlobalPos>> copy = new HashMap<>();
        gone.forEach((owner, places) -> copy.put(owner, List.copyOf(places)));
        gone = Map.copyOf(copy);
    }

    /** This ledger with {@code at} written down for {@code owner}; a place already there is not written twice. */
    public CoresGone plus(UUID owner, GlobalPos at) {
        List<GlobalPos> places = new ArrayList<>(gone.getOrDefault(owner, List.of()));
        if (places.contains(at)) {
            return this;
        }
        places.add(at);
        Map<UUID, List<GlobalPos>> next = new HashMap<>(gone);
        next.put(owner, places);
        return new CoresGone(next);
    }

    /** This ledger without anything for {@code owner}. */
    public CoresGone without(UUID owner) {
        if (!gone.containsKey(owner)) {
            return this;
        }
        Map<UUID, List<GlobalPos>> rest = new HashMap<>(gone);
        rest.remove(owner);
        return new CoresGone(rest);
    }

    /** The places written down for {@code owner}. */
    public List<GlobalPos> of(UUID owner) {
        return gone.getOrDefault(owner, List.of());
    }

    /** What the ledger holds for {@code owner}, for a test. */
    public static List<GlobalPos> of(MinecraftServer server, UUID owner) {
        return server.overworld().getData(ModAttachments.CORES_GONE).of(owner);
    }

    /** Writes {@code at} down for {@code owner}, who is not here to have it taken off their list. */
    public static void write(MinecraftServer server, UUID owner, GlobalPos at) {
        var ledger = server.overworld();
        CoresGone was = ledger.getData(ModAttachments.CORES_GONE);
        CoresGone now = was.plus(owner, at);
        if (now != was) {
            ledger.setData(ModAttachments.CORES_GONE, now);
        }
    }

    /** Hands over everything written down for {@code owner} and takes it out of the ledger. */
    public static List<GlobalPos> take(MinecraftServer server, UUID owner) {
        var ledger = server.overworld();
        CoresGone was = ledger.getData(ModAttachments.CORES_GONE);
        List<GlobalPos> places = was.of(owner);
        if (!places.isEmpty()) {
            ledger.setData(ModAttachments.CORES_GONE, was.without(owner));
        }
        return places;
    }
}
