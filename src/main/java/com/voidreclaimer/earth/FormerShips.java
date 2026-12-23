package com.voidreclaimer.earth;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/**
 * What a ship was before the Atmospheric Portal. A crossing makes a new ship, with a new id and its blocks laid elsewhere
 * ({@link ShipPortalTravel}), so the ship carries in its own data each id it had, and how the blocks of that ship lie in it now. By that a
 * link made on it before is found again by whoever did not go through aboard: a Helper Drone away at work
 * ({@link com.voidreclaimer.helper.HelperDrone}), and a Runner whose home is aboard ({@link com.voidreclaimer.body.runner.Runners}).
 *
 * <p>The list is about one ship only, whose id is written beside it. A Docking Clamp hands a ship's own data to the new ship it lets go, whose
 * blocks lie elsewhere, and a removed ship's plot is used again: read there, the list would lead to some other block.
 */
public final class FormerShips {
    private static final String TAG = "void_reclaimer_was";
    /** The id of the ship the list is about. */
    private static final String OF = "void_reclaimer_was_of";
    /** Ids a ship keeps: one a crossing, the newest. */
    static final int MOST = 64;

    private FormerShips() {}

    /**
     * Writes into {@code data}, which came through with the ship, that {@code ship} was {@code was} until now, its blocks laid by {@code laid},
     * as are those of all it was before. A list that was not about {@code was} is dropped: nothing says how its blocks lie.
     */
    public static void crossed(CompoundTag data, UUID was, UUID ship, Relaid laid) {
        ListTag before = list(data, was);
        ListTag now = new ListTag();
        for (int i = Math.max(0, before.size() - MOST + 1); i < before.size(); i++) {
            CompoundTag entry = before.getCompound(i);
            if (entry.hasUUID("id")) {
                now.add(entry(entry.getUUID("id"), laid(entry).then(laid)));
            }
        }
        now.add(entry(was, laid));
        data.put(TAG, now);
        data.putUUID(OF, ship);
    }

    /** What {@code data} says {@code ship} was: nothing when its list is about another ship, as after a dock. */
    private static ListTag list(@Nullable CompoundTag data, UUID ship) {
        return data != null && data.hasUUID(OF) && data.getUUID(OF).equals(ship) ? data.getList(TAG, Tag.TAG_COMPOUND) : new ListTag();
    }

    /** How the blocks of the ship that was {@code was} lie in {@code ship}, which has {@code data}; empty when it never was that ship, or was laid down again since. */
    static Optional<Relaid> laid(@Nullable CompoundTag data, UUID ship, UUID was) {
        for (Tag tag : list(data, ship)) {
            CompoundTag entry = (CompoundTag) tag;
            if (entry.hasUUID("id") && entry.getUUID("id").equals(was)) {
                return Optional.of(laid(entry));
            }
        }
        return Optional.empty();
    }

    private static CompoundTag entry(UUID id, Relaid laid) {
        CompoundTag entry = new CompoundTag();
        entry.putUUID("id", id);
        entry.putLong("from", laid.was().asLong());
        entry.putLong("to", laid.now().asLong());
        entry.putInt("turns", laid.quarterTurns());
        return entry;
    }

    private static Relaid laid(CompoundTag entry) {
        return new Relaid(BlockPos.of(entry.getLong("from")), BlockPos.of(entry.getLong("to")), entry.getInt("turns"));
    }

    /**
     * {@code links}, with each place on a ship that has crossed and is in {@code level} now put where that ship has it. Empty when nothing
     * changes: the ships they name are here still, or none that is here was one of them.
     */
    public static Optional<HelperLinks> follow(ServerLevel level, HelperLinks links) {
        if (links.ships().isEmpty()) {
            return Optional.empty();
        }
        var container = SubLevelContainer.getContainer(level);
        HelperLinks now = links;
        for (UUID was : new HashSet<>(links.ships().values())) {
            if (container.getSubLevel(was) != null) {
                continue;
            }
            for (ServerSubLevel ship : container.getAllSubLevels()) {
                Optional<Relaid> laid = laid(ship.getUserDataTag(), ship.getUniqueId(), was);
                Map<BlockPos, UUID> on = now.ships();
                // A place whose block has left the ship since, broken off with a part of it, is not aboard any more.
                if (laid.isPresent() && on.entrySet().stream().filter(link -> link.getValue().equals(was))
                        .allMatch(link -> Ships.sameShipAt(level, laid.get().block(link.getKey()), ship.getUniqueId()))) {
                    now = now.crossed(pos -> was.equals(on.get(pos)), laid.get()::block, Optional.of(ship.getUniqueId()), level.dimension(), level.dimension());
                    break;
                }
            }
        }
        return now == links ? Optional.empty() : Optional.of(now);
    }
}
