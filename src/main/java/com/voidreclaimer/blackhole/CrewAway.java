package com.voidreclaimer.blackhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The players who logged out aboard a vessel, and whether a black hole took the vessel while they were away (the owner's answer
 * {@code n1129k-wake-lan-guests}, "Build the ledger now", 2026-11-29). A vessel the edge takes takes its crew, but only those who are here
 * ({@link BlackHoleShips#crewOf}): one logged out aboard came back where they left, with no ship (known issue L159). So the game writes
 * down, as a player logs out aboard, which vessel they were on; the edge marks the vessel lost as it takes it, the one moment it knows (in
 * live play, a Relay keeping it loaded, or when the orbit catch-up finds it fell in while unloaded); and at the player's next login one
 * whose vessel was lost is taken, as if aboard: the body is lost and they wake at a Backup Core, with nothing to salvage. It is the
 * overworld's and saved with it, since a player's own data cannot be written while they are away. This is the saved data and its pure
 * steps; the writing at logout and the taking at login come in the next PRs.
 *
 * @param aboard each player's line: the vessel they logged out aboard, and what took it, if anything did
 */
public record CrewAway(Map<UUID, Aboard> aboard) {
    public static final CrewAway EMPTY = new CrewAway(Map.of());

    /**
     * The black hole that took a vessel, as the edge saw it: its middle, its kind, its edge's radius, its reach (the death marker clears
     * in it, n1114d) and the overworld's game time it took the vessel. Kept whole, so the player is taken by what took the vessel even if
     * the black hole, or its kind, is not the same at login.
     */
    public record Lost(Vec3 centre, ResourceLocation kind, double edge, double reach, long at) {
        public static final Codec<Lost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("centre").forGetter(Lost::centre),
                ModCodecs.ID.fieldOf("kind").forGetter(Lost::kind),
                Codec.DOUBLE.fieldOf("edge").forGetter(Lost::edge),
                Codec.DOUBLE.fieldOf("reach").forGetter(Lost::reach),
                Codec.LONG.optionalFieldOf("at", 0L).forGetter(Lost::at)).apply(instance, Lost::new));

        /** What {@code hole} is now, taking a vessel at {@code at}. */
        public static Lost of(BlackHoles.Hole hole, long at) {
            return new Lost(hole.centre(), hole.kindId(), hole.edge(), hole.reach(), at);
        }
    }

    /**
     * A player's line: the level and the vessel (Sable's id for it) they logged out aboard, its name then if it had one, the overworld's
     * game time they logged out, and what took the vessel, if anything did.
     */
    public record Aboard(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut, Optional<Lost> lost) {
        public static final Codec<Aboard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ModCodecs.key(Registries.DIMENSION).fieldOf("level").forGetter(Aboard::level),
                UUIDUtil.STRING_CODEC.fieldOf("vessel").forGetter(Aboard::vessel),
                Codec.STRING.optionalFieldOf("name").forGetter(Aboard::name),
                Codec.LONG.optionalFieldOf("logged_out", 0L).forGetter(Aboard::loggedOut),
                Lost.CODEC.optionalFieldOf("lost").forGetter(Aboard::lost)).apply(instance, Aboard::new));

        /** A line written at logout: nothing has taken the vessel yet. */
        public static Aboard at(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut) {
            return new Aboard(level, vessel, name, loggedOut, Optional.empty());
        }

        Aboard lostTo(Lost lost) {
            return new Aboard(level, vessel, name, loggedOut, Optional.of(lost));
        }
    }

    /**
     * Read one player at a time: a ledger is an attachment on the overworld, and one that fails to read comes back empty and is written
     * over (empty) at the next save, so one bad line must cost that line alone.
     */
    public static final Codec<CrewAway> CODEC = ModCodecs.eachEntryOnItsOwn(UUIDUtil.STRING_CODEC, Aboard.CODEC, "a player's vessel while away")
            .xmap(CrewAway::new, CrewAway::aboard);

    public CrewAway {
        aboard = Map.copyOf(aboard);
    }

    /** This ledger with {@code line} for {@code player}, in place of any line they had. */
    public CrewAway with(UUID player, Aboard line) {
        if (line.equals(aboard.get(player))) {
            return this;
        }
        Map<UUID, Aboard> next = new HashMap<>(aboard);
        next.put(player, line);
        return new CrewAway(next);
    }

    /** This ledger without {@code player}'s line. */
    public CrewAway without(UUID player) {
        if (!aboard.containsKey(player)) {
            return this;
        }
        Map<UUID, Aboard> rest = new HashMap<>(aboard);
        rest.remove(player);
        return new CrewAway(rest);
    }

    /**
     * This ledger once {@code vessel} in {@code level} was lost to {@code lost}: the lines of its {@code crew} taken with it now (a player
     * back and aboard it again) are gone, and every other line aboard it is marked lost, to be taken at that player's next login. A line
     * lost already keeps what took it first: a vessel is taken once.
     */
    public CrewAway lost(ResourceKey<Level> level, UUID vessel, Lost lost, Set<UUID> crew) {
        Map<UUID, Aboard> next = null;
        for (Map.Entry<UUID, Aboard> entry : aboard.entrySet()) {
            Aboard line = entry.getValue();
            if (!line.vessel().equals(vessel) || !line.level().equals(level)) {
                continue;
            }
            boolean taken = crew.contains(entry.getKey());
            if (taken || line.lost().isEmpty()) {
                if (next == null) {
                    next = new HashMap<>(aboard);
                }
                if (taken) {
                    next.remove(entry.getKey());
                } else {
                    next.put(entry.getKey(), line.lostTo(lost));
                }
            }
        }
        return next == null ? this : new CrewAway(next);
    }

    /**
     * This ledger once {@code vessel} in {@code level} was removed for another reason (a portal crossing, a disassembly, a debug scene):
     * its lines not lost go, and their players come back as before, with no ship. A line lost already stays, to be taken.
     */
    public CrewAway removedOtherwise(ResourceKey<Level> level, UUID vessel) {
        Map<UUID, Aboard> next = null;
        for (Map.Entry<UUID, Aboard> entry : aboard.entrySet()) {
            Aboard line = entry.getValue();
            if (line.vessel().equals(vessel) && line.level().equals(level) && line.lost().isEmpty()) {
                if (next == null) {
                    next = new HashMap<>(aboard);
                }
                next.remove(entry.getKey());
            }
        }
        return next == null ? this : new CrewAway(next);
    }

    /**
     * Whether a player logging out aboard no vessel keeps the {@code line} they had: one whose vessel was lost does, to be taken at their
     * next login; so does one still waiting for their vessel to load since they logged in ({@code waiting}), who may log out again before it
     * does. Any other is over. Pure.
     */
    public static boolean keepAtLogout(Optional<Aboard> line, boolean waiting) {
        return line.isPresent() && (line.get().lost().isPresent() || waiting);
    }

    /** {@code player}'s line, if they logged out aboard a vessel and have not been back since. */
    public Optional<Aboard> of(UUID player) {
        return Optional.ofNullable(aboard.get(player));
    }

    /** What the ledger holds for {@code player}, for a test or a readout. */
    public static Optional<Aboard> of(MinecraftServer server, UUID player) {
        return server.overworld().getData(ModAttachments.CREW_AWAY).of(player);
    }

    /** Writes {@code line} down for {@code player}. */
    public static void write(MinecraftServer server, UUID player, Aboard line) {
        set(server, server.overworld().getData(ModAttachments.CREW_AWAY).with(player, line));
    }

    /** Hands over {@code player}'s line and takes it out of the ledger. */
    public static Optional<Aboard> take(MinecraftServer server, UUID player) {
        CrewAway was = server.overworld().getData(ModAttachments.CREW_AWAY);
        Optional<Aboard> line = was.of(player);
        set(server, was.without(player));
        return line;
    }

    static void set(MinecraftServer server, CrewAway now) {
        var ledger = server.overworld();
        if (now != ledger.getData(ModAttachments.CREW_AWAY)) {
            ledger.setData(ModAttachments.CREW_AWAY, now);
        }
    }
}
