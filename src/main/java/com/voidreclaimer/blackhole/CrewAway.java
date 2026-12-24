package com.voidreclaimer.blackhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.core.AwayLedger;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.motion.RejoinPlace;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.SavedHold;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The players who logged out aboard a vessel, and whether a black hole took the vessel while they were away (the owner's answer
 * {@code n1129k-wake-lan-guests}, "Build the ledger now", 2026-11-29). A vessel the edge takes takes its crew, but only those who are here
 * ({@link BlackHoleShips#crewOf}): one logged out aboard came back where they left, with no ship (known issue L159). So the game writes
 * down, as a player logs out aboard, which vessel they were on; the edge marks the vessel lost as it takes it, the one moment it knows (in
 * live play, a Relay keeping it loaded, or when the orbit catch-up finds it fell in while unloaded); and at the player's next login one
 * whose vessel was lost is taken, as if aboard: the body is lost and they wake at a Backup Core, with nothing to salvage. It is
 * a section of the overworld's {@link AwayLedger}, saved with it, since a player's own data cannot be written while they are away.
 *
 * <p>A line is written as its player logs out aboard a vessel in deep space, as the server stops for each player still here (a guest
 * online when the host stops may never log out), and as a player here is saved, for a crash ({@link #remember}); a logout aboard none ends the line, unless {@link #keepAtLogout} keeps it. A vessel
 * removed another way (a portal crossing, a disassembly) ends the lines not lost aboard it ({@link #init}). A player back whose vessel is
 * here, stepping, has no line any more: whoever is aboard it is its crew, as the edge counts them. One whose vessel is not loaded yet is
 * <em>armed</em> ({@link #ARMED}): the line stays while they wait where they came back, for as long as a body waits for its ship
 * ({@link SavedHold#WAIT_UNLOADED} ticks, no further than {@link Holds#MOST_MOVE} from there, in the same level), and ends once they are
 * aboard a vessel again or the vessel is loaded and caught up ({@code ShipCatchUp}: its catch-up may take it across the edge), since the wake the vessel has as it loads may be what takes it, when neither a body still
 * waiting for it nor a pilot whose seat went with the unload counts as crew. A body still waiting for its vessel as it logs out (its saved
 * hold names it) is written down as aboard it. An armed player is crew to the edge, which takes them with the vessel, and to the orbit catch-up, which carries them with it wherever they stand ({@link #armedFor}). As
 * it takes a vessel the edge marks every other line aboard it lost ({@link #lost}), before the removal, and a player back with a lost line
 * is taken at the end of the tick they logged in ({@link #onServerTickTake}): after the login's own handlers ({@code BackupCores.onLogin}
 * takes a gone core off the list first), and after their first tick and the wake the login caused. Its line is saved gone before the
 * death, so a crash after it never takes a body twice; a crash before the overworld saves a mark loses it, and the player comes back with
 * no ship, as before the ledger. A vessel whose removal a crash lost while the mark was saved is seen only if it is loaded as the player
 * is taken: one still in the save but not loaded then does not save them.
 *
 * @param aboard each player's line: the vessel they logged out aboard, and what took it, if anything did
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record CrewAway(Map<UUID, Aboard> aboard) {
    public static final CrewAway EMPTY = new CrewAway(Map.of());

    /**
     * Each player back and armed: the server tick they logged in at, and the level and the place they came back at. Not saved: a player
     * online when the server stops is written down again then, and armed again at their next login. The server thread's own.
     */
    private static final Map<UUID, Armed> ARMED = new HashMap<>();

    /** The players logged in and not out again, for {@link #remember}. The server thread's own. */
    private static final Set<UUID> HERE = new HashSet<>();

    /** The vessel the line on the disk of a player here may name, though the ledger has ended it since ({@link #endOnDisk}). The server thread's own. */
    private static final Map<UUID, UUID> ON_DISK = new HashMap<>();

    /** A player's arm: the server tick they logged in at, and where. */
    private record Armed(int since, ResourceKey<Level> level, Vec3 at) {
        /** Whether {@code player} has gone on from where they came back: to another level, or further than a waiting body may move. */
        boolean left(ServerPlayer player) {
            return !player.level().dimension().equals(level) || player.position().distanceToSqr(at) > Holds.MOST_MOVE * Holds.MOST_MOVE;
        }
    }

    /** The line a player taken at login is told, with the vessel's name ({@link #told}). */
    public static final String TOLD = "message.void_reclaimer.crew_away_lost";
    /** The same for a vessel with no name. */
    public static final String TOLD_UNNAMED = TOLD + "_unnamed";

    /**
     * What a player in deep space flying in a ship's frame was to it as their client last reported a move: the frame's vessel (null for
     * none), how far off its box they were and their place on it, where the server had them then, whether that report moved them, and the
     * client's count of moves by then. A client that closes stops reporting some ticks before its logout reaches the server (half a second
     * in rejoin-disarm's look), while the hull flies on: by the logout a hovering guest's last place on the server lay 8.2 blocks off a
     * deck going 15.7 b/s, past {@link #HOVER_MARGIN}, and they were written down aboard nothing. The server thread's own.
     */
    private record Reading(@javax.annotation.Nullable UUID vessel, double offBox, Optional<RejoinPlace.Place> place, Vec3 at, boolean moving, int moves) {}

    private static final Map<UUID, Reading> READINGS = new HashMap<>();

    /** Squared blocks a body must have moved between two reports to count as moving, and the most it may move after one for it to hold. */
    static final double MOVED_SQR = 1.0e-6;

    /** How far off a frame's box a body hovers, and their place on it, and whether that is as their client last reported it. */
    record Hover(double offBox, Optional<RejoinPlace.Place> place, boolean reported) {}

    /** Each player back whose line is lost, to be taken: the server tick they logged in at. The server thread's own. */
    private static final Map<UUID, Integer> BACK = new HashMap<>();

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
     * game time they logged out, what took the vessel, if anything did, and their place in it, if no other rule carries them back
     * (flying in its frame: {@code RejoinPlace}; a line saved before it, or one waiting for its vessel, has none).
     */
    public record Aboard(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut, Optional<Lost> lost,
            Optional<RejoinPlace.Place> place) {
        public static final Codec<Aboard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ModCodecs.key(Registries.DIMENSION).fieldOf("level").forGetter(Aboard::level),
                UUIDUtil.STRING_CODEC.fieldOf("vessel").forGetter(Aboard::vessel),
                Codec.STRING.optionalFieldOf("name").forGetter(Aboard::name),
                Codec.LONG.optionalFieldOf("logged_out", 0L).forGetter(Aboard::loggedOut),
                Lost.CODEC.optionalFieldOf("lost").forGetter(Aboard::lost),
                RejoinPlace.Place.CODEC.optionalFieldOf("hull_place").forGetter(Aboard::place)).apply(instance, Aboard::new));

        /** A line with no place in its vessel. */
        public Aboard(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut, Optional<Lost> lost) {
            this(level, vessel, name, loggedOut, lost, Optional.empty());
        }

        /** A line written at logout: nothing has taken the vessel yet. */
        public static Aboard at(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut) {
            return new Aboard(level, vessel, name, loggedOut, Optional.empty());
        }

        /** The same, with the player's place in the vessel ({@code RejoinPlace}). */
        public static Aboard at(ResourceKey<Level> level, UUID vessel, Optional<String> name, long loggedOut, Optional<RejoinPlace.Place> place) {
            return new Aboard(level, vessel, name, loggedOut, Optional.empty(), place);
        }

        Aboard lostTo(Lost lost) {
            return new Aboard(level, vessel, name, loggedOut, Optional.of(lost), place);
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
        return AwayLedger.crew(server).of(player);
    }

    /** Writes {@code line} down for {@code player}. */
    public static void write(MinecraftServer server, UUID player, Aboard line) {
        set(server, AwayLedger.crew(server).with(player, line));
    }

    /** Hands over {@code player}'s line and takes it out of the ledger. */
    public static Optional<Aboard> take(MinecraftServer server, UUID player) {
        CrewAway was = AwayLedger.crew(server);
        Optional<Aboard> line = was.of(player);
        set(server, was.without(player));
        return line;
    }

    /** Whether {@code player} is back and armed: their line stays until they are aboard a vessel again or the wait passes. */
    public static boolean armed(UUID player) {
        return ARMED.containsKey(player);
    }

    /**
     * Arms {@code player}, back with a line not lost, as a login does when their vessel is not loaded: for a test, whose vessel is always
     * loaded. Nothing if their line is lost or they have none.
     */
    public static void arm(ServerPlayer player) {
        if (of(player.getServer(), player.getUUID()).filter(line -> line.lost().isEmpty()).isPresent()) {
            ARMED.put(player.getUUID(), new Armed(player.getServer().getTickCount(), player.level().dimension(), player.position()));
        }
    }

    /**
     * Where {@code guest} was on {@code vessel} as they logged out, in its own coordinates ({@link RejoinPlace.Place#plot}): their line's
     * place, if the line names that vessel, is not lost and holds one (a hovering body's; none for one seated or held, whom their seat or
     * hold carries). For the catch-up's carry (rejoin-disarm).
     */
    public static Optional<Vec3> placeOn(ServerPlayer guest, UUID vessel) {
        MinecraftServer server = guest.getServer();
        return server == null ? Optional.empty() : AwayLedger.crew(server).of(guest.getUUID())
                .filter(line -> line.vessel().equals(vessel) && line.lost().isEmpty() && line.level().equals(guest.level().dimension()))
                .flatMap(Aboard::place).map(RejoinPlace.Place::plot);
    }

    /**
     * The players back and armed whose line names {@code vessel} in {@code level}: the edge takes them with it, and its orbit catch-up
     * carries them with it wherever they stand, as if aboard.
     */
    public static List<ServerPlayer> armedFor(ServerLevel level, UUID vessel) {
        if (ARMED.isEmpty()) {
            return List.of();
        }
        MinecraftServer server = level.getServer();
        CrewAway ledger = AwayLedger.crew(server);
        List<ServerPlayer> found = new ArrayList<>();
        for (UUID id : ARMED.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && player.level() == level && ledger.of(id)
                    .filter(line -> line.vessel().equals(vessel) && line.level().equals(level.dimension()) && line.lost().isEmpty()).isPresent()) {
                found.add(player);
            }
        }
        return found;
    }

    /**
     * {@code vessel} in {@code level} is being taken by {@code hole}, with {@code crew}: the crew's lines end, as they are taken now, and
     * every other line aboard it is marked lost, to be taken at that player's next login. Called before the vessel is removed.
     */
    static void lost(ServerLevel level, UUID vessel, BlackHoles.Hole hole, Collection<ServerPlayer> crew) {
        MinecraftServer server = level.getServer();
        Set<UUID> taken = new HashSet<>();
        for (ServerPlayer player : crew) {
            taken.add(player.getUUID());
            ARMED.remove(player.getUUID());
        }
        CrewAway ledger = AwayLedger.crew(server);
        // A line kept for a crash (remember) of a player still here says where they were at the last save, not that they are away: only the
        // crew are taken with the vessel, and one who got off since is not marked lost with it. Lines of other vessels stay.
        for (Map.Entry<UUID, Aboard> entry : ledger.aboard().entrySet()) {
            if (entry.getValue().vessel().equals(vessel) && keptForACrash(entry.getValue(), HERE.contains(entry.getKey()), ARMED.containsKey(entry.getKey()))) {
                ledger = ledger.without(entry.getKey());
            }
        }
        CrewAway next = ledger.lost(level.dimension(), vessel, Lost.of(hole, server.overworld().getGameTime()), taken);
        // The crew are taken now, so no older line of theirs (one naming another vessel) is left to take them again later.
        for (UUID id : taken) {
            next = next.without(id);
        }
        set(server, next);
        // A player here whose line it marked (one back and armed but not counted, say, having changed level that tick) is taken at the
        // end of the tick, not at some later login with what they gathered since.
        for (Map.Entry<UUID, Aboard> entry : next.aboard().entrySet()) {
            if (entry.getValue().vessel().equals(vessel) && entry.getValue().lost().isPresent() && server.getPlayerList().getPlayer(entry.getKey()) != null) {
                ARMED.remove(entry.getKey());
                BACK.putIfAbsent(entry.getKey(), server.getTickCount());
            }
        }
    }

    /** Called when the mod is constructed: Sable says which vessels are removed for good, which no logout would. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {}

                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (reason == SubLevelRemovalReason.REMOVED) {
                            removed(server, ship.getUniqueId());
                        }
                    }
                });
            }
        });
    }

    /**
     * {@code vessel} was removed from {@code level} for good: the lines aboard it not lost end ({@link #removedOtherwise}), and their
     * players, if back, are armed no more. A black hole marks the lines aboard what it takes before it removes it, so those stay.
     */
    static void removed(ServerLevel level, UUID vessel) {
        MinecraftServer server = level.getServer();
        if (!server.isSameThread()) {
            server.execute(() -> removed(level, vessel));
            return;
        }
        CrewAway was = AwayLedger.crew(server);
        CrewAway now = was.removedOtherwise(level.dimension(), vessel);
        if (now != was) {
            for (UUID player : was.aboard().keySet()) {
                if (!now.aboard().containsKey(player)) {
                    ARMED.remove(player);
                }
            }
            set(server, now);
        }
    }

    /**
     * Whether {@code line} is one kept for a crash ({@link #remember}), pure: its player is {@code here}, not {@code armed} (an armed one's
     * line is the one they came back with), and it is not lost (one here with a lost line is about to be taken).
     */
    static boolean keptForACrash(Aboard line, boolean here, boolean armed) {
        return here && !armed && line.lost().isEmpty();
    }

    /** A player's file is written: the vessel they are aboard is written down with it, for a crash, which no logout comes before. */
    @SubscribeEvent
    static void onPlayerSaved(PlayerEvent.SaveToFile event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null && HERE.contains(player.getUUID())) {
            remember(player);
        }
    }

    /**
     * Writes down where {@code player}, here and being saved, is aboard, as a logout now would, or that they are aboard nothing
     * (crew-frame-kept). A server that crashes logs nobody out, so a passenger hovering in their ship's frame came back where they were with
     * no frame, and the ship flew off without them. The players are saved before the levels, so the line reaches the disk in the same save,
     * and with every write of the ships ({@code link/ShipWrites}). One armed or about to be taken keeps the line they came back with; one
     * waiting to be put back at their place is aboard there ({@link #putBackOn}).
     */
    static void remember(ServerPlayer player) {
        UUID id = player.getUUID();
        MinecraftServer server = player.getServer();
        CrewAway ledger = AwayLedger.crew(server);
        if (ARMED.containsKey(id) || BACK.containsKey(id) || ledger.of(id).flatMap(Aboard::lost).isPresent()) {
            return;
        }
        SubLevel vessel = ModDimensions.isDeepSpace(player.level()) ? aboardAtLogout(player) : null;
        set(server, vessel == null ? ledger.without(id) : ledger.with(id, Aboard.at(player.level().dimension(), vessel.getUniqueId(),
                Optional.ofNullable(vessel.getName()).filter(text -> !text.isEmpty()), server.overworld().getGameTime(), placeAtLogout(player, vessel))));
        endOnDisk(server, id);
    }

    /**
     * Writes the ledger to the disk now if the line there may name a vessel {@code player} is no longer written down aboard: they left it,
     * or are aboard another. Their file is written on its own next (a logout, {@code Links.saveNow}), minutes before the ledger's own save: a
     * crash between the two left a line that put them back on a ship they had left, or had a black hole take them with it. The other way
     * round, a line not on the disk yet, only leaves them where their file says.
     */
    private static void endOnDisk(MinecraftServer server, UUID player) {
        UUID now = AwayLedger.crew(server).of(player).map(Aboard::vessel).orElse(null);
        UUID before = now == null ? ON_DISK.remove(player) : ON_DISK.put(player, now);
        if (before != null && !before.equals(now)) {
            Links.saveLevelDataNow(server.overworld());
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null) {
            // Their file is written after this: the line the logout writes stands.
            HERE.remove(player.getUUID());
            leaving(player, true);
        }
    }

    /**
     * Each player still here as the server stops is written down as a logout would: a guest's logout may never come (LAN). They stay
     * armed, so a logout that comes after this one, as a dedicated server's stop sends, gives the same answer; the stop clears the arms.
     */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            leaving(player, false);
        }
    }

    /**
     * {@code player} is leaving: aboard a vessel in deep space (where black holes are), their line names it now, as it does for a body
     * there still waiting for its vessel to load (its saved hold names it) whose line is not lost; aboard none, their line ends unless
     * {@link #keepAtLogout} keeps it (lost, or armed with its vessel still not loaded). A logout ({@code disarm}) arms them no more.
     */
    static void leaving(ServerPlayer player, boolean disarm) {
        MinecraftServer server = player.getServer();
        CrewAway ledger = AwayLedger.crew(server);
        UUID id = player.getUUID();
        Optional<Aboard> had = ledger.of(id);
        boolean deep = ModDimensions.isDeepSpace(player.level());
        SubLevel vessel = deep ? aboardAtLogout(player) : null;
        UUID waitingFor = deep && vessel == null && had.flatMap(Aboard::lost).isEmpty() ? waitingFor(player) : null;
        long now = server.overworld().getGameTime();
        // Each way a leaving is written, in the log, so a play test's log alone shows whether a guest was written down (rejoin-disarm).
        if (vessel != null) {
            Optional<String> name = Optional.ofNullable(vessel.getName()).filter(text -> !text.isEmpty());
            set(server, ledger.with(id, Aboard.at(player.level().dimension(), vessel.getUniqueId(), name, now, placeAtLogout(player, vessel))));
            VoidReclaimer.LOGGER.info("[crew away] {} left aboard the vessel {}: {}", player.getGameProfile().getName(), vessel.getUniqueId(),
                    logoutNow(player).get(0));
        } else if (waitingFor != null) {
            Optional<String> name = had.filter(line -> line.vessel().equals(waitingFor)).flatMap(Aboard::name);
            set(server, ledger.with(id, Aboard.at(player.level().dimension(), waitingFor, name, now)));
            VoidReclaimer.LOGGER.info("[crew away] {} left waiting for the vessel {}: written down", player.getGameProfile().getName(), waitingFor);
        } else if (!keepAtLogout(had, ARMED.containsKey(id) && had.filter(line -> !loaded(server, line)).isPresent())) {
            set(server, ledger.without(id));
            if (deep) {
                VoidReclaimer.LOGGER.info("[crew away] {} left aboard no vessel: {}", player.getGameProfile().getName(), logoutNow(player).get(0));
            }
        }
        endOnDisk(server, id);
        if (disarm) {
            ARMED.remove(id);
            BACK.remove(id);
            READINGS.remove(id);
        }
    }

    /**
     * How far off its vessel's box, in blocks, a body flying in that vessel's frame still counts as aboard it at a logout: a guest hovering
     * on a deck with thrusters on, whom its Gravity Generator's field has let go (1.9 blocks off the deck in the LAN look,
     * carry-hovering-guest). Small, so one flying round the vessel is not taken with it.
     */
    static final double HOVER_MARGIN = 3.0;

    /**
     * The vessel {@code player} is aboard as they leave: the one {@link BlackHoleShips#vesselOf} names, or else the ship whose frame they fly
     * in (the ship they were last on, {@code ShipFrame}) if they are within {@link #HOVER_MARGIN} of its box and held to nothing else. A ship
     * merely passing is never a body's frame, so it never counts (carry-hovering-guest).
     */
    @javax.annotation.Nullable
    static SubLevel aboardAtLogout(ServerPlayer player) {
        SubLevel aboard = BlackHoleShips.vesselOf(player);
        if (aboard != null) {
            return aboard;
        }
        SubLevel waited = putBackOn(player);
        if (waited != null) {
            return waited;
        }
        SubLevel frame = frameAtLogout(player);
        return frame != null && hovers(hoverOn(player, frame).offBox(), Holds.of(player) != null) ? frame : null;
    }

    /**
     * The vessel {@code player} waits to be put back on once their client confirms where it is ({@link RejoinPlace#later}: just back, or just
     * through a portal), or null. In no frame yet, one whose connection dropped in that wait was written down aboard nothing.
     */
    @javax.annotation.Nullable
    private static SubLevel putBackOn(ServerPlayer player) {
        return RejoinPlace.waitingFor(player.getUUID()).map(waiting -> Holds.ship(player.level(), waiting.getKey()))
                .filter(SubLevel.class::isInstance).map(SubLevel.class::cast).filter(ship -> !ship.isRemoved()).orElse(null);
    }

    /**
     * The ship whose frame {@code player} flies in as they leave: {@code ShipFrame}'s, or, once the server has dropped that frame, the vessel
     * their client's last report named, when that report counts ({@link #reportedFrame}). A guest whose connection drops or whose client
     * hangs is left behind on the server as their vessel flies on, which drops the frame past {@code flight.shipFrameRange} (48 blocks, about
     * 3 seconds at 15.7 b/s), well before the keepalive ends the connection (rejoin-quiet-frame, known issue rejoin-quiet-past-frame-range).
     */
    @javax.annotation.Nullable
    static SubLevel frameAtLogout(ServerPlayer player) {
        SubLevel frame = com.voidreclaimer.flight.ShipFrame.ship(player);
        if (frame != null) {
            return frame;
        }
        Reading read = READINGS.get(player.getUUID());
        UUID named = read == null ? null : reportedFrame(read.vessel(), read.moving(), read.at(), player.position());
        if (named == null) {
            return null;
        }
        dev.ryanhcode.sable.api.sublevel.SubLevelContainer ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(player.serverLevel());
        return ships != null && ships.getSubLevel(named) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }

    /** The vessel a client's last report named as the body's frame, if that report counts ({@link #byLastReport} against that vessel): pure. */
    @javax.annotation.Nullable
    static UUID reportedFrame(@javax.annotation.Nullable UUID read, boolean moving, Vec3 readAt, Vec3 now) {
        return read != null && byLastReport(read, moving, readAt, read, now) ? read : null;
    }

    /**
     * {@code player}'s place on {@code vessel} for their line: as their client last reported it ({@link #hoverOn}) for a hovering body, and
     * for one aboard it neither seated nor held when that report counts ({@link #placeByReport}); else as the server has them now.
     */
    private static Optional<RejoinPlace.Place> placeAtLogout(ServerPlayer player, SubLevel vessel) {
        Hover hover = hoverOn(player, vessel);
        if (BlackHoleShips.vesselOf(player) != vessel) {
            if (putBackOn(player) == vessel) {
                return RejoinPlace.waitingFor(player.getUUID()).map(java.util.Map.Entry::getValue);
            }
            return hover.place();
        }
        return placeByReport(hover.reported(), player.isPassenger(), Holds.of(player) != null) ? hover.place() : RejoinPlace.at(player, vessel);
    }

    /**
     * Whether a body aboard its vessel at a logout takes its place on it from its client's last report, pure: a guest standing on a deck with
     * no gravity field, whom Sable tracks, is where the client last put them, while the server's copy lags behind the hull for the logout's
     * quiet half second (about 8 blocks at 15.7 b/s; rejoin-standing-report, known issue rejoin-standing-guest-stale-place). A seat or a hold
     * puts the body on the hull itself, so the server's place is right for those.
     */
    static boolean placeByReport(boolean reported, boolean seated, boolean held) {
        return reported && !seated && !held;
    }

    /**
     * How far off {@code frame}'s box {@code player} hovers, and their place on it: as their client last reported it ({@link Reading}),
     * if that report moved them with this frame and the server has not moved them since; else as the server has them now.
     */
    static Hover hoverOn(ServerPlayer player, SubLevel frame) {
        Reading read = READINGS.get(player.getUUID());
        if (read != null && byLastReport(read.vessel(), read.moving(), read.at(), frame.getUniqueId(), player.position())) {
            return new Hover(read.offBox(), read.place(), true);
        }
        return new Hover(com.voidreclaimer.ship.Aboard.distance(frame.boundingBox(), player.position()), RejoinPlace.at(player, frame), false);
    }

    /**
     * Whether a logout judges a hovering body by its client's last report, pure: the report named {@code frame} as the body's frame,
     * moved it ({@code moving}: a client flying with a moving frame reports each tick, so its last report is its last tick; a body at rest
     * reports only every 20 ticks, and is judged where it is), and the server has it where that report put it ({@code readAt} is
     * {@code now}: no teleport, carry or seat since).
     */
    static boolean byLastReport(@javax.annotation.Nullable UUID read, boolean moving, Vec3 readAt, UUID frame, Vec3 now) {
        return moving && frame.equals(read) && readAt.distanceToSqr(now) <= MOVED_SQR;
    }

    /**
     * First each tick, before the moves that came in since the last are acted on by anything else: each player in deep space whose client
     * reported a move since the last look is read against the frame they fly in ({@link Reading}).
     */
    @SubscribeEvent
    static void onServerTickPre(ServerTickEvent.Pre event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            read(player);
        }
    }

    private static void read(ServerPlayer player) {
        UUID id = player.getUUID();
        if (player.connection == null || !ModDimensions.isDeepSpace(player.level())) {
            READINGS.remove(id);
            return;
        }
        int moves = ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection).void_reclaimer$receivedMoves();
        Reading had = READINGS.get(id);
        if (had != null && had.moves() == moves) {
            return;
        }
        Vec3 at = player.position();
        boolean moving = had != null && had.at().distanceToSqr(at) > MOVED_SQR;
        SubLevel frame = com.voidreclaimer.flight.ShipFrame.ship(player);
        READINGS.put(id, frame == null ? new Reading(null, 0.0, Optional.empty(), at, moving, moves)
                : new Reading(frame.getUniqueId(), com.voidreclaimer.ship.Aboard.distance(frame.boundingBox(), at), RejoinPlace.at(player, frame), at, moving, moves));
    }

    /** Whether a body flying {@code offBox} blocks off the box of the ship whose frame it flies in counts as aboard it at a logout: pure. */
    static boolean hovers(double offBox, boolean heldElsewhere) {
        return !heldElsewhere && offBox <= HOVER_MARGIN;
    }

    /**
     * What a logout of {@code player} now would write in this ledger, and why, for {@code debug ledger crew_away why} (the carry builder's
     * and review's idea, debug-away-why): read-only, so a play tester checks the carry before logging out, not after a rejoin. The first
     * line is the verdict ({@link #logoutVerdict}); then the line the ledger holds now and whether they are armed; and, for a hovering
     * body, what a rejoin while the vessel stays loaded does (rejoin-hull-place).
     */
    public static List<String> logoutNow(ServerPlayer player) {
        List<String> lines = new java.util.ArrayList<>();
        MinecraftServer server = player.getServer();
        boolean hovering = false;
        if (!ModDimensions.isDeepSpace(player.level())) {
            lines.add("A logout now writes nothing: not in deep space");
        } else {
            SubLevel aboard = BlackHoleShips.vesselOf(player);
            SubLevel frame = aboard == null ? frameAtLogout(player) : null;
            double off = frame == null ? 0 : hoverOn(player, frame).offBox();
            boolean held = Holds.of(player) != null;
            lines.add(logoutVerdict(aboard != null ? label(aboard) : null, frame != null ? label(frame) : null, off, held));
            hovering = aboard == null && frame != null && hovers(off, held);
            UUID wait = aboard == null && !hovering ? waitingFor(player) : null;
            if (wait != null) {
                lines.add("It keeps a line for the vessel " + wait + ", which their body waits to be held in again (a saved hold)");
            }
        }
        Optional<Aboard> had = server == null ? Optional.empty() : AwayLedger.crew(server).of(player.getUUID());
        lines.add("The ledger now: " + had.map(line -> "aboard " + line.name().orElse(line.vessel().toString())
                + (line.lost().isPresent() ? ", lost to a black hole" : "")).orElse("no line") + "; armed: " + (armed(player.getUUID()) ? "yes" : "no"));
        if (hovering) {
            lines.add("A rejoin while that vessel stays loaded (another player aboard, or a lit Relay) puts a hovering guest back at their"
                    + " place on it as it is then, at its speed there (rejoin-hull-place)");
        }
        return lines;
    }

    /**
     * The verdict of {@link #logoutNow}, pure: aboard {@code aboard} by the edge's rule (seated, standing, tracked or held), else hovering
     * {@code offBox} blocks off the box of {@code frame}, the ship whose frame they fly in, within {@link #HOVER_MARGIN} and held to nothing
     * else, else why not. Null names mean none.
     */
    static String logoutVerdict(String aboard, String frame, double offBox, boolean heldElsewhere) {
        if (aboard != null) {
            return "A logout now writes them down aboard " + aboard + ": seated, standing, tracked or held on it";
        }
        if (frame == null) {
            return "A logout now writes no vessel: not aboard one, and flying in no ship's frame";
        }
        String off = String.format(java.util.Locale.ROOT, "%.1f blocks off its box", offBox);
        if (hovers(offBox, heldElsewhere)) {
            return "A logout now writes them down aboard " + frame + ": hovering in its frame " + off
                    + String.format(java.util.Locale.ROOT, " (the margin is %.0f)", HOVER_MARGIN);
        }
        return "A logout now writes no vessel: flying in " + frame + "'s frame " + off
                + (heldElsewhere ? ", but held to something else" : String.format(java.util.Locale.ROOT, ", past the margin of %.0f", HOVER_MARGIN));
    }

    private static String label(SubLevel vessel) {
        String name = vessel.getName();
        return name == null || name.isEmpty() ? vessel.getUniqueId().toString() : name + " (" + vessel.getUniqueId() + ")";
    }

    /** The vessel {@code player}'s body waits to be held in again ({@code Holds}' wait: a saved hold and no live one), or null. */
    private static UUID waitingFor(ServerPlayer player) {
        if (Holds.of(player) != null) {
            return null;
        }
        SavedHold saved = player.getExistingDataOrNull(ModAttachments.SAVED_HOLD);
        return saved == null ? null : saved.ship();
    }

    /**
     * A player back whose line is not lost: if its vessel is here and caught up, the line ends, as whoever is aboard it is its crew; if not,
     * or if it is here but may still be caught up ({@link #behind}: loaded in the same tick or few as the login), they are armed, so the
     * catch-up carries them as its crew (crew-login-behind). One whose line is lost is taken at the end of the tick
     * ({@link #onServerTickTake}).
     */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) {
            return;
        }
        HERE.add(player.getUUID());
        MinecraftServer server = player.getServer();
        CrewAway ledger = AwayLedger.crew(server);
        Optional<Aboard> line = ledger.of(player.getUUID());
        if (line.isEmpty()) {
            return;
        }
        ON_DISK.put(player.getUUID(), line.get().vessel());
        VoidReclaimer.LOGGER.info("[crew away] {} is back with a line aboard the vessel {}: {}", player.getGameProfile().getName(), line.get().vessel(),
                line.get().lost().isPresent() ? "lost, to be taken" : !loaded(server, line.get()) ? "not loaded, armed"
                        : behind(server, line.get()) ? "loaded and not caught up yet, armed" : "loaded and caught up, the line ends");
        if (line.get().lost().isPresent()) {
            BACK.put(player.getUUID(), server.getTickCount());
        } else if (loaded(server, line.get()) && !behind(server, line.get())) {
            // Loaded and still behind, its catch-up is yet to come and carries its armed crew: armed, as the tick keeps one (crew-login-behind).
            set(server, ledger.without(player.getUUID()));
            // Loaded and caught up, it went on while they were away (the host aboard, a lit Relay): one flying in its frame is put back at
            // their place on it, as it is now (rejoin-hull-place); a held or seated one is carried by their hold or seat.
            if (line.get().place().isPresent() && player.level().dimension().equals(line.get().level())
                    && Holds.ship(player.level(), line.get().vessel()) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
                // Once their client confirms where it is, as the catch-up waits for its armed crew (bh5-kick-resend).
                RejoinPlace.later(player, ship.getUniqueId(), line.get().place().get());
            }
        } else {
            ARMED.put(player.getUUID(), new Armed(server.getTickCount(), player.level().dimension(), player.position()));
        }
    }

    /**
     * Last each tick, after the edge has looked: an armed player aboard a vessel again, whose vessel is loaded (whoever is aboard it now
     * is its crew), who has gone on from where they came back ({@link Armed#left}), or armed for {@link SavedHold#WAIT_UNLOADED} ticks,
     * is armed no more and their line ends; so is one whose line was marked lost meanwhile, and that line is left for the take. Not in the
     * player's own tick, so a player whose tick is late (a test player's never comes unless asked for) ends the same.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.CREW_AWAY_ARM, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (ARMED.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        CrewAway ledger = AwayLedger.crew(server);
        for (Iterator<Map.Entry<UUID, Armed>> it = ARMED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Armed> armed = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(armed.getKey());
            if (player == null) {
                // Gone without a logout seen here: the line is as their leaving left it.
                it.remove();
                continue;
            }
            Optional<Aboard> line = ledger.of(armed.getKey()).filter(found -> found.lost().isEmpty());
            // Loaded but still behind, it may yet be taken by its catch-up's crossing of the edge: armed till then (the edge PR's).
            if (line.isPresent() && BlackHoleShips.vesselOf(player) == null && (!loaded(server, line.get()) || behind(server, line.get()))
                    && !armed.getValue().left(player) && server.getTickCount() - armed.getValue().since() < SavedHold.WAIT_UNLOADED) {
                continue;
            }
            it.remove();
            VoidReclaimer.LOGGER.info("[crew away] {} is armed no more: {}", player.getGameProfile().getName(), line.isEmpty() ? "no line, or a lost one"
                    : BlackHoleShips.vesselOf(player) != null ? "aboard a vessel again" : armed.getValue().left(player) ? "gone on from where they came back"
                    : server.getTickCount() - armed.getValue().since() >= SavedHold.WAIT_UNLOADED ? "the wait passed" : "the vessel is loaded and caught up");
            if (line.isPresent()) {
                // One gone on from where they came back flies by themselves: not put back.
                if (!armed.getValue().left(player) && putsBack(line.get(), loaded(server, line.get()), BlackHoleShips.vesselOf(player) != null,
                        com.voidreclaimer.flight.ShipFrame.carried(player))) {
                    // First back after a restart, before their vessel loaded: put back in its frame now it has (crew-frame-kept).
                    RejoinPlace.later(player, line.get().vessel(), line.get().place().get());
                }
                ledger = ledger.without(armed.getKey());
            }
        }
        set(server, ledger);
    }

    /**
     * Each player back whose vessel a black hole took while they were away is taken now, as if aboard, by that black hole as it was:
     * unless the vessel is here after all (a crash before the save left it, and it is loaded now), or the damage cannot reach them yet (a
     * body still changing dimension, an addon's protection), when they are tried again each tick for as long as they are here, and at their
     * next login if they leave first. Their line is saved gone first. A seated player is put down where they sit, their Helm's seat gone
     * with its Helm, never at the seat's own dismount place, which is in the vessel's plot. A player the live edge took meanwhile is left
     * alone ({@code BlackHoleEdge.leftAlone}), and their line ends too.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onServerTickTake(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTickTake(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.CREW_AWAY_TAKE, started);
    }

    private static void serverTickTake(ServerTickEvent.Post event) {
        if (BACK.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Map.Entry<UUID, Integer> back : List.copyOf(BACK.entrySet())) {
            UUID id = back.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            CrewAway ledger = AwayLedger.crew(server);
            Optional<Aboard> line = ledger.of(id).filter(found -> found.lost().isPresent());
            if (player == null || line.isEmpty()) {
                BACK.remove(id);
                continue;
            }
            if (loaded(server, line.get())) {
                BACK.remove(id);
                set(server, ledger.without(id));
                continue;
            }
            if (player.isInvulnerableTo(player.damageSources().source(ModDamageTypes.BLACK_HOLE))) {
                continue;
            }
            BACK.remove(id);
            set(server, ledger.without(id));
            Links.saveLevelDataNow(server.overworld());
            Lost lost = line.get().lost().get();
            Holds.forgetSavedFor(player, line.get().vessel());
            Entity vehicle = player.getVehicle();
            if (vehicle != null) {
                Vec3 sat = player.position();
                if (vehicle instanceof HelmSeat) {
                    // Its Helm went with the vessel; a seat still here would put the player down at the Helm's place in the plot.
                    vehicle.discard();
                }
                player.stopRiding();
                if (player.position().distanceToSqr(sat) > 4.0) {
                    player.teleportTo(player.serverLevel(), sat.x, sat.y, sat.z, player.getYRot(), player.getXRot());
                }
            }
            boolean taken = BlackHoleEdge.take(player, lost.kind(), lost.centre(), lost.edge(), lost.reach()) && player.isDeadOrDying();
            if (taken) {
                // Told why, as the death comes the moment they are back; a body spared is told nothing.
                player.sendSystemMessage(told(line.get()));
            }
            VoidReclaimer.LOGGER.info("{} logged out aboard the vessel {}, which the {} at {} took while they were away: {}",
                    player.getGameProfile().getName(), line.get().vessel(), lost.kind(), lost.centre(), taken ? "taken at login" : "left alone");
        }
    }

    /**
     * Whether a player armed no more, still where they came back, is put back at their place on their vessel, pure: it is {@code loaded}, the
     * line holds a place on it, they are not {@code aboard} a vessel by themselves, and its catch-up has not carried them with it already
     * ({@code carried}, the vessel whose frame a carry gave them).
     */
    static boolean putsBack(Aboard line, boolean loaded, boolean aboard, @javax.annotation.Nullable UUID carried) {
        return loaded && !aboard && line.place().isPresent() && !line.vessel().equals(carried);
    }

    /** What a player taken at login is told: their vessel fell into a black hole while they were away, by name if it had one. */
    public static Component told(Aboard line) {
        return line.name().filter(name -> !name.isBlank()).<Component>map(name -> Component.translatable(TOLD, name))
                .orElse(Component.translatable(TOLD_UNNAMED));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ARMED.clear();
        HERE.clear();
        ON_DISK.clear();
        BACK.clear();
        READINGS.clear();
    }

    /** Whether {@code line}'s vessel is loaded in its level, and so stepping, here. */
    /** Whether the line's vessel has woken behind and is not caught up yet ({@code ShipCatchUp}): it may still cross the edge. */
    /**
     * Whether the line's vessel, loaded, may still be caught up: woken behind and not caught up yet, or not woken yet at all, its row
     * still to be handed back ({@code ShipResume.waking}). A vessel loads a tick or few before the step that wakes it, and an arm ended
     * then left a guest back from a logout to be passed over by the catch-up that followed (crew-login-behind, seen in a client).
     */
    private static boolean behind(MinecraftServer server, Aboard line) {
        ServerLevel level = server.getLevel(line.level());
        return level != null && (com.voidreclaimer.ship.motion.ShipCatchUp.isBehind(level, line.vessel())
                || com.voidreclaimer.ship.motion.ShipResume.waking(level, line.vessel()));
    }

    private static boolean loaded(MinecraftServer server, Aboard line) {
        ServerLevel level = server.getLevel(line.level());
        return level != null && Holds.ship(level, line.vessel()) != null;
    }

    static void set(MinecraftServer server, CrewAway now) {
        AwayLedger.setCrew(server, now);
    }
}
