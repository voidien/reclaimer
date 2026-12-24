package com.voidreclaimer.ship.identity;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The register of vessels: each one's number, name and log (the owner's ship identity, 2026-12-24). Pure, no Sable or game state.
 *
 * <p>Sable's id for a vessel does not last: a dock, a portal or a set-down ends the ship and the blocks come back as another. So a vessel's
 * Helm carries its number, and {@link #claim} matches the ship it stands on to that number's entry. A number whose ship is still about is
 * not handed over: the claimer (a piece broken off with a second Helm) gets one of its own.
 */
public final class VesselRegister {
    /** The longest name kept, in characters: a block's own cap ({@code control.BlockNames.MAX_LENGTH}). */
    public static final int NAME_LENGTH = com.voidreclaimer.control.BlockNames.MAX_LENGTH;

    /** One vessel. */
    public static final class Entry {
        private final int number;
        private String name;
        private final long built;
        private double distance;
        private int jumps;
        private int crashes;
        private boolean quiet;
        @Nullable
        private UUID ship;

        Entry(int number, String name, long built) {
            this.number = number;
            this.name = name;
            this.built = built;
        }

        public int number() {
            return number;
        }

        /** Its number as a plate shows it. */
        public String registry() {
            return VesselRegister.registry(number);
        }

        /** Its name, "" for one that has none: a vessel from before the register, or one whose name was cleared. */
        public String name() {
            return name;
        }

        /** The game time at which it was registered. */
        public long built() {
            return built;
        }

        /** The world's day it was registered on, from 1. */
        public long builtDay() {
            return built / net.minecraft.world.level.Level.TICKS_PER_DAY + 1;
        }

        /** How far it has moved, in blocks, less its jumps. */
        public double distance() {
            return distance;
        }

        public int jumps() {
            return jumps;
        }

        /** Crashes that broke or cracked a block of it, each counted once however many blocks. */
        public int crashes() {
            return crashes;
        }

        /** Whether its transponder is off: others' contacts lists leave its name out. */
        public boolean quiet() {
            return quiet;
        }

        /** Sable's id for it as it was last seen, or null once another vessel has it. */
        @Nullable
        public UUID ship() {
            return ship;
        }
    }

    private final Map<Integer, Entry> entries = new TreeMap<>();
    private final Map<UUID, Integer> byShip = new HashMap<>();
    /** Ships from before the register that had no name: they get none until a player gives them one. */
    private final Set<UUID> before = new HashSet<>();
    private int next = 1;
    private boolean changed;
    /** Whether {@link #calls} may differ from what was last sent. */
    private boolean callsChanged;

    /** {@code VR-0412}. */
    public static String registry(int number) {
        return String.format(java.util.Locale.ROOT, "VR-%04d", number);
    }

    /** What the names we give loose rocks and wrecks begin with, by which they are told from vessels: no vessel's name may. */
    private static final String OURS = com.voidreclaimer.VoidReclaimer.MOD_ID + ":";

    /**
     * A name as it is kept: no line breaks, control or formatting characters, none of our own ids' beginnings, trimmed, at most
     * {@link #NAME_LENGTH} long.
     */
    public static String clean(@Nullable String name) {
        if (name == null) {
            return "";
        }
        String kept = name.replace("\u00a7", "").codePoints().filter(c -> !Character.isISOControl(c))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString().strip();
        while (kept.startsWith(OURS)) {
            kept = kept.substring(OURS.length()).strip();
        }
        if (kept.length() > NAME_LENGTH) {
            int end = Character.isHighSurrogate(kept.charAt(NAME_LENGTH - 1)) ? NAME_LENGTH - 1 : NAME_LENGTH;
            kept = kept.substring(0, end).strip();
        }
        return kept;
    }

    /** The entry of {@code ship}, or null for one no Helm has claimed. */
    @Nullable
    public Entry of(UUID ship) {
        Integer number = byShip.get(ship);
        return number == null ? null : entries.get(number);
    }

    @Nullable
    public Entry of(int number) {
        return entries.get(number);
    }

    public Collection<Entry> all() {
        return Collections.unmodifiableCollection(entries.values());
    }

    /** {@code ship} is from before the register, or is one of those come back under a new id: unnamed, it stays so. */
    public void staysUnnamed(UUID ship) {
        changed |= before.add(ship);
    }

    public boolean isFromBefore(UUID ship) {
        return before.contains(ship);
    }

    /**
     * Forgets the ships from before the register that are no longer about: Sable gives no id twice, and an automated dock leaves one behind at
     * each let-go. The entries all stay: a vessel set down as blocks is about nowhere, and its Helm still carries its number.
     */
    public void forgetUnnamed(Predicate<UUID> about) {
        changed |= before.removeIf(ship -> !about.test(ship));
    }

    /**
     * The entry of {@code ship}, on which a block carrying {@code carried} (0 for none) stands. A ship that has one keeps it, whatever its
     * blocks carry. Else the carried number's entry, unless its ship is another that is still {@code about}; else a new one.
     *
     * @param shipName what Sable has the ship named, "" for nothing: the entry takes it, so a vessel renamed just before a dock or a portal keeps that name
     * @param namer the name for a new vessel, from its number
     */
    public Entry claim(UUID ship, int carried, String shipName, Predicate<UUID> about, long now, IntFunction<String> namer) {
        Entry had = of(ship);
        if (had != null) {
            return had;
        }
        Entry entry = carried > 0 ? entries.get(carried) : null;
        if (entry != null && entry.ship != null && !entry.ship.equals(ship) && about.test(entry.ship)) {
            entry = null;
            carried = 0;
        }
        if (entry == null) {
            // A number with no entry was given just before a crash that lost the register's last save: the vessel keeps it.
            int number = carried > 0 ? carried : next;
            next = Math.max(next, number + 1);
            String own = clean(shipName);
            entry = new Entry(number, own, now);
            entries.put(number, entry);
            if (own.isEmpty() && !before.contains(ship)) {
                entry.name = clean(namer.apply(number));
            }
        } else if (!clean(shipName).isEmpty()) {
            entry.name = clean(shipName);
        }
        before.remove(ship);
        if (entry.ship != null) {
            byShip.remove(entry.ship);
        }
        entry.ship = ship;
        byShip.put(ship, entry.number);
        changed = true;
        callsChanged = true;
        return entry;
    }

    /** Whether any vessel is called {@code name}, in any case. */
    public boolean taken(String name) {
        return entries.values().stream().anyMatch(entry -> entry.name.equalsIgnoreCase(name));
    }

    public void rename(Entry entry, String name) {
        String kept = clean(name);
        changed |= !kept.equals(entry.name);
        callsChanged |= !kept.equals(entry.name);
        entry.name = kept;
    }

    public void setQuiet(Entry entry, boolean quiet) {
        changed |= entry.quiet != quiet;
        callsChanged |= entry.quiet != quiet;
        entry.quiet = quiet;
    }

    /** {@code entry}'s vessel moved {@code blocks}; a number that is none, or a step backwards, is not counted. */
    public void moved(Entry entry, double blocks) {
        if (blocks > 0 && Double.isFinite(blocks)) {
            entry.distance += blocks;
            changed = true;
        }
    }

    public void jumped(Entry entry) {
        entry.jumps++;
        changed = true;
    }

    public void crashed(Entry entry) {
        entry.crashes++;
        changed = true;
    }

    /** What each vessel calls itself to others, by its Sable id: those with a name and their transponder on. */
    public Map<UUID, String> calls() {
        Map<UUID, String> calls = new HashMap<>();
        for (Entry entry : entries.values()) {
            if (entry.ship != null && !entry.quiet && !entry.name.isEmpty()) {
                calls.put(entry.ship, entry.name);
            }
        }
        return calls;
    }

    /** Whether {@link #calls} may have changed since this was last asked. */
    public boolean takeCallsChanged() {
        boolean was = callsChanged;
        callsChanged = false;
        return was;
    }

    public boolean changed() {
        return changed;
    }

    public CompoundTag save(CompoundTag tag) {
        ListTag vessels = new ListTag();
        for (Entry entry : entries.values()) {
            CompoundTag row = new CompoundTag();
            row.putInt("number", entry.number);
            row.putString("name", entry.name);
            row.putLong("built", entry.built);
            row.putDouble("distance", entry.distance);
            row.putInt("jumps", entry.jumps);
            row.putInt("crashes", entry.crashes);
            if (entry.quiet) {
                row.putBoolean("quiet", true);
            }
            if (entry.ship != null) {
                row.putUUID("ship", entry.ship);
            }
            vessels.add(row);
        }
        tag.put("vessels", vessels);
        tag.putInt("next", next);
        ListTag old = new ListTag();
        for (UUID ship : before) {
            old.add(net.minecraft.nbt.NbtUtils.createUUID(ship));
        }
        tag.put("unnamed_before", old);
        changed = false;
        return tag;
    }

    public static VesselRegister load(CompoundTag tag) {
        VesselRegister register = new VesselRegister();
        register.next = Math.max(1, tag.getInt("next"));
        for (Tag one : tag.getList("vessels", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) one;
            int number = row.getInt("number");
            if (number <= 0) {
                continue;
            }
            Entry entry = new Entry(number, clean(row.getString("name")), row.getLong("built"));
            double distance = row.getDouble("distance");
            entry.distance = Double.isFinite(distance) ? Math.max(0, distance) : 0;
            entry.jumps = Math.max(0, row.getInt("jumps"));
            entry.crashes = Math.max(0, row.getInt("crashes"));
            entry.quiet = row.getBoolean("quiet");
            entry.ship = row.hasUUID("ship") ? row.getUUID("ship") : null;
            register.entries.put(number, entry);
            if (entry.ship != null) {
                register.byShip.put(entry.ship, number);
            }
            register.next = Math.max(register.next, number + 1);
        }
        for (Tag one : tag.getList("unnamed_before", Tag.TAG_INT_ARRAY)) {
            if (((net.minecraft.nbt.IntArrayTag) one).size() == 4) {
                register.before.add(net.minecraft.nbt.NbtUtils.loadUUID(one));
            }
        }
        return register;
    }
}
