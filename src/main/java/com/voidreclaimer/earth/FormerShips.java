package com.voidreclaimer.earth;

import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockHolder;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/**
 * What a ship was before the Atmospheric Portal or a Docking Clamp or Hangar Cradle. A crossing makes a new ship, with a new id and its blocks laid elsewhere
 * ({@link ShipPortalTravel}), and so does a clamp that lets one go ({@link com.voidreclaimer.station.DockedShip}); so the ship carries in its own data each id
 * it had, and how the blocks of that ship lie in it now. By that a link made on it before is found again by whoever was not told: a Helper Drone
 * ({@link com.voidreclaimer.helper.HelperDrone}), and a Runner whose home is aboard ({@link com.voidreclaimer.body.runner.Runners}).
 *
 * <p>A docked ship is no ship: its blocks are the station's. The station carries the same for each ship a clamp of its holds, by the clamp,
 * until that one lets it go, and a link to a block of it says which ship it came with ({@link HelperLinks.Berth}). So the link goes along when
 * the ship leaves, and a link to the station's own block never does.
 *
 * <p>The lists are about one ship only, whose id is written beside them: a removed ship's plot is used again, and read there they would lead to
 * some other block.
 */
public final class FormerShips {
    private static final String TAG = "void_reclaimer_was";
    /** The id of the ship the lists are about. */
    private static final String OF = "void_reclaimer_was_of";
    /** What its Docking Clamps hold: for each, the clamp's place and the list that ship would have. */
    private static final String DOCKED = "void_reclaimer_docked";
    /** Ids a ship keeps: one a crossing or a dock, the newest. */
    static final int MOST = 64;

    private FormerShips() {}

    /**
     * Writes into {@code data}, which came through with the ship, that {@code ship} was {@code was} until now, its blocks laid by {@code laid},
     * as are those of all it was before. A list that was not about {@code was} is dropped: nothing says how its blocks lie. A ship whose clamps
     * hold another does not cross.
     */
    public static void crossed(CompoundTag data, UUID was, UUID ship, Relaid laid) {
        ListTag now = after(list(data, TAG, was), was, laid);
        data.remove(DOCKED);
        data.put(TAG, now);
        data.putUUID(OF, ship);
    }

    /** A Docking Clamp at {@code clamp}, of {@code station}, has taken in the ship {@code vessel}, whose data was {@code its}: its blocks lie in the station's plot by {@code laid}. */
    public static void docked(ServerSubLevel station, BlockPos clamp, UUID vessel, CompoundTag its, Relaid laid) {
        CompoundTag data = station.getUserDataTag() == null ? new CompoundTag() : station.getUserDataTag();
        docked(data, station.getUniqueId(), clamp, vessel, its, laid);
        station.setUserDataTag(data);
    }

    static void docked(CompoundTag data, UUID station, BlockPos clamp, UUID vessel, CompoundTag its, Relaid laid) {
        ListTag was = list(data, TAG, station);
        ListTag holds = new ListTag();
        for (Tag tag : list(data, DOCKED, station)) {
            if (((CompoundTag) tag).getLong("clamp") != clamp.asLong()) {
                holds.add(tag);
            }
        }
        // What the ship's own clamps hold came along with it.
        for (Tag tag : list(its, DOCKED, vessel)) {
            holds.add(held((CompoundTag) tag, laid));
        }
        holds.add(held(clamp, after(list(its, TAG, vessel), vessel, laid)));
        data.put(TAG, was);
        data.put(DOCKED, holds);
        data.putUUID(OF, station);
    }

    /**
     * The data of the ship {@code ship} that the clamp at {@code clamp} of {@code station} has just let go, made of {@code its}, what it had when it
     * docked: with what it was, and what clamps of its own hold, taken off the station. {@code aboard} says which of the station's blocks
     * left with it, and {@code laid} how they lie in it. With no station, or one that says nothing of it, it knows nothing of what it was; what
     * its own clamps hold goes along all the same, as for a ship an older version docked.
     */
    public static CompoundTag undocked(@Nullable ServerSubLevel station, BlockPos clamp, UUID ship, CompoundTag its, Predicate<BlockPos> aboard, Relaid laid) {
        CompoundTag data = station == null || station.getUserDataTag() == null ? new CompoundTag() : station.getUserDataTag();
        CompoundTag own = undocked(data, station == null ? null : station.getUniqueId(), clamp, ship, its, aboard, laid);
        if (station != null && !data.isEmpty()) {
            station.setUserDataTag(data);
        }
        return own;
    }

    static CompoundTag undocked(CompoundTag data, @Nullable UUID station, BlockPos clamp, UUID ship, CompoundTag its, Predicate<BlockPos> aboard, Relaid laid) {
        CompoundTag own = its.copy();
        own.remove(TAG);
        own.remove(OF);
        own.remove(DOCKED);
        ListTag holds = list(data, DOCKED, station);
        ListTag stay = new ListTag();
        ListTag along = new ListTag();
        for (Tag tag : holds) {
            CompoundTag held = (CompoundTag) tag;
            BlockPos by = BlockPos.of(held.getLong("clamp"));
            if (by.equals(clamp)) {
                own.put(TAG, after(held.getList("was", Tag.TAG_COMPOUND), null, laid));
            } else if (aboard.test(by)) {
                along.add(held(held, laid));
            } else {
                stay.add(held);
            }
        }
        if (own.contains(TAG) || !along.isEmpty()) {
            own.put(DOCKED, along);
            own.putUUID(OF, ship);
        }
        if (stay.size() < holds.size()) {
            data.put(DOCKED, stay);
        }
        return own;
    }

    /** The clamp at {@code clamp} of {@code station} holds nothing now, and let nothing go: what it held was mined away, or was never its. */
    public static void lost(ServerSubLevel station, BlockPos clamp) {
        CompoundTag data = station.getUserDataTag();
        if (data != null && lost(data, station.getUniqueId(), clamp)) {
            station.setUserDataTag(data);
        }
    }

    static boolean lost(CompoundTag data, UUID station, BlockPos clamp) {
        ListTag holds = list(data, DOCKED, station);
        return holds.removeIf(tag -> ((CompoundTag) tag).getLong("clamp") == clamp.asLong());
    }

    private static CompoundTag held(BlockPos clamp, ListTag was) {
        CompoundTag held = new CompoundTag();
        held.putLong("clamp", clamp.asLong());
        held.put("was", was);
        return held;
    }

    /** What a clamp holds, {@code held}, once the ship the clamp is built into has its blocks laid by {@code laid}. */
    private static CompoundTag held(CompoundTag held, Relaid laid) {
        return held(laid.block(BlockPos.of(held.getLong("clamp"))), after(held.getList("was", Tag.TAG_COMPOUND), null, laid));
    }

    /** {@code before}, a ship's list, once its blocks are laid by {@code laid}, and {@code was} at its end, the id it had until then (null when it had none of its own). */
    private static ListTag after(ListTag before, @Nullable UUID was, Relaid laid) {
        ListTag now = new ListTag();
        for (int i = was == null ? 0 : Math.max(0, before.size() - MOST + 1); i < before.size(); i++) {
            CompoundTag entry = before.getCompound(i);
            if (entry.hasUUID("id")) {
                now.add(entry(entry.getUUID("id"), laid(entry).then(laid)));
            }
        }
        if (was != null) {
            now.add(entry(was, laid));
        }
        return now;
    }

    /** The list {@code tag} of {@code data} when it is about {@code ship}; else nothing, as at a plot used again. */
    private static ListTag list(@Nullable CompoundTag data, String tag, @Nullable UUID ship) {
        return data != null && ship != null && data.hasUUID(OF) && data.getUUID(OF).equals(ship) ? data.getList(tag, Tag.TAG_COMPOUND) : new ListTag();
    }

    /** How the blocks of the ship that was {@code was} lie in {@code ship}, which has {@code data}; empty when it never was that ship, or was laid down again since. */
    static Optional<Relaid> laid(@Nullable CompoundTag data, UUID ship, UUID was) {
        return in(list(data, TAG, ship), was);
    }

    /** How the blocks of the ship that was {@code was}, now docked, lie in the station {@code ship}, which has {@code data}; empty when no clamp of it holds that one. */
    static Optional<Relaid> berthed(@Nullable CompoundTag data, UUID ship, UUID was) {
        return list(data, DOCKED, ship).stream().flatMap(held -> in(((CompoundTag) held).getList("was", Tag.TAG_COMPOUND), was).stream()).findFirst();
    }

    private static Optional<Relaid> in(ListTag list, UUID was) {
        for (Tag tag : list) {
            CompoundTag entry = (CompoundTag) tag;
            if (entry.hasUUID("id") && entry.getUUID("id").equals(was)) {
                return Optional.of(laid(entry));
            }
        }
        return Optional.empty();
    }

    /** The berth of the block at {@code pos} of {@code ship}: of the ship a clamp there holds it with, by {@code holds} (a clamp's place, a block's); null when the block is {@code ship}'s own. */
    @Nullable
    static HelperLinks.Berth berth(@Nullable CompoundTag data, UUID ship, BlockPos pos, java.util.function.BiPredicate<BlockPos, BlockPos> holds) {
        for (Tag tag : list(data, DOCKED, ship)) {
            CompoundTag held = (CompoundTag) tag;
            ListTag was = held.getList("was", Tag.TAG_COMPOUND);
            if (!was.isEmpty() && holds.test(BlockPos.of(held.getLong("clamp")), pos)) {
                CompoundTag last = was.getCompound(was.size() - 1);
                return new HelperLinks.Berth(last.getUUID("id"), laid(last).back().block(pos));
            }
        }
        return null;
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
     * {@code links}, with each place on a ship that has crossed, docked or been let go since, and is in {@code level} now, put where that ship
     * has it, and the berth of each place aboard a docked ship. Empty when nothing changes: the ships they name are here still, or none that
     * is here was one of them.
     */
    public static Optional<HelperLinks> follow(ServerLevel level, HelperLinks links) {
        if (links.ships().isEmpty()) {
            return Optional.empty();
        }
        var container = SubLevelContainer.getContainer(level);
        Map<BlockPos, BlockPos> to = new HashMap<>();
        Map<BlockPos, UUID> ships = new HashMap<>();
        Map<BlockPos, HelperLinks.Berth> berths = new HashMap<>();
        // The places of one ship go together: by the id that says most, the docked ship's over its station's.
        Map<UUID, Set<BlockPos>> groups = new LinkedHashMap<>();
        links.ships().forEach((pos, ship) -> {
            HelperLinks.Berth berth = links.berths().get(pos);
            groups.computeIfAbsent(berth == null ? ship : berth.vessel(), id -> new LinkedHashSet<>()).add(pos);
        });
        groups.forEach((was, places) -> {
            Map<BlockPos, BlockPos> had = new HashMap<>();
            places.forEach(pos -> had.put(pos, links.berths().containsKey(pos) ? links.berths().get(pos).at() : pos));
            Found found = container.getSubLevel(was) != null ? null : find(level, was, had.values(), links.ships().get(places.iterator().next()));
            for (BlockPos pos : places) {
                UUID ship = links.ships().get(pos);
                HelperLinks.Berth berth = links.berths().get(pos);
                BlockPos at = pos;
                if (found != null) {
                    at = found.laid().block(had.get(pos));
                    ship = found.ship();
                    berth = found.docked() ? new HelperLinks.Berth(was, had.get(pos)) : null;
                } else if (container.getSubLevel(ship) instanceof ServerSubLevel here) {
                    if (berth != null) {
                        // Its ship has left this station, and is not in the level: the link is that ship's, wherever it is.
                        at = berth.at();
                        ship = berth.vessel();
                        berth = null;
                    } else {
                        berth = berth(here.getUserDataTag(), ship, pos, (clamp, block) -> level.isLoaded(clamp)
                                && level.getBlockEntity(clamp) instanceof DockHolder holder && holder.dockedShip().holds(block));
                    }
                }
                to.put(pos, at);
                ships.put(at, ship);
                if (berth != null) {
                    berths.put(at, berth);
                }
            }
        });
        boolean all = links.places().stream().allMatch(pos -> to.containsKey(pos) && !to.get(pos).equals(pos));
        HelperLinks now = links.laid(pos -> to.getOrDefault(pos, pos), ships, berths, all ? level.dimension() : links.dimension().orElse(level.dimension()));
        return now.laid(pos -> pos, now.ships(), now.berths(), level.dimension()).equals(links.laid(pos -> pos, links.ships(), links.berths(), level.dimension()))
                ? Optional.empty() : Optional.of(now);
    }

    /** Where the blocks of a ship lie now: how, in which ship, and whether that is a station it is docked to. */
    private record Found(Relaid laid, UUID ship, boolean docked) {}

    /** The ship in {@code level} that was {@code was}, or that holds it docked, with every one of {@code places} still aboard; {@code first} is looked at first. */
    @Nullable
    private static Found find(ServerLevel level, UUID was, java.util.Collection<BlockPos> places, UUID first) {
        List<ServerSubLevel> ships = new ArrayList<>(SubLevelContainer.getContainer(level).getAllSubLevels());
        ships.sort(java.util.Comparator.comparing(ship -> !ship.getUniqueId().equals(first)));
        for (ServerSubLevel ship : ships) {
            UUID id = ship.getUniqueId();
            CompoundTag data = ship.getUserDataTag();
            Optional<Relaid> own = laid(data, id, was);
            Optional<Relaid> laid = own.isPresent() ? own : berthed(data, id, was);
            // A place whose block has left the ship since, broken off with a part of it, is not aboard any more.
            if (laid.isPresent() && places.stream().allMatch(pos -> Ships.sameShipAt(level, laid.get().block(pos), id))) {
                return new Found(laid.get(), id, own.isEmpty());
            }
        }
        return null;
    }
}
