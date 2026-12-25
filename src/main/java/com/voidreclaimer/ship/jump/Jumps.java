package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipJumpEvent;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.network.AddSpeedPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.MagClamps;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipEvents;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3dc;

/**
 * A vessel's jump (jump drive PR 4; the Jump Drive page, rows {@code n1119l-jump-*}): started for a place, the vessel spools for config
 * {@code jump.spoolTicks} while the far end is loaded round the place, then arrives at the first clear spot found there, turned and moving as
 * it was ({@code n1119l-jump-motion}), its drives paying {@link JumpMath#cost} for the way it went. Sable carries what it holds and what sits
 * in its seats; loose things inside the hull's box (items, mobs, players, drones) are moved with it here. A flash and a sound at both ends.
 *
 * <p>What Simulated's own blocks join to the vessel (a swivel bearing's part, a rope, a spring, a docking connector) jumps with it, the whole
 * chain in one move, landing where there is room for all of it ({@link JoinedHulls}; the owner's yes on {@code n1221j-q-jump-joined-hulls}).
 * The vessel's own drives pay, for the mass of every hull that goes (the owner's answer to {@code n1222z-q-jump-chain-price}).
 *
 * <p>Refused, before it spools and again each look while it does, by {@link JumpRules}: deep space only; a drive aboard; range; a Mag Clamp
 * or a tug holding something; a joint tied to the world; a black hole's pull at either end; the pooled charge. A jump that would take a
 * station, or break a joint tied to the world, asks its pilot first ({@link JumpAsk}). A spool is not saved: a restart ends it, and nothing is
 * paid before the jump itself. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Jumps {
    /** Ticks a far end's chunks stay loaded once the spool stops renewing them. */
    private static final int TICKET_TICKS = 60;
    private static final TicketType<ChunkPos> FAR_END = TicketType.create("void_reclaimer_jump", Comparator.comparingLong(ChunkPos::toLong), TICKET_TICKS);
    /** Ticks between a spool's looks: its rules, its ticket, the far end. */
    private static final int LOOK_TICKS = 10;
    /** The most chunks each way a jump of a long vessel or chain holds round its far end: as many as config {@code jump.farChunks} may be set to. */
    public static final int MOST_FAR_CHUNKS = 8;
    /**
     * Blocks round a hull's box that a jump takes its loose riders from: one, so a body standing on any face of the hull, or an item
     * lying against it, goes too ({@code AABB.intersects} is strict, so the hull's own box misses what only touches it from outside).
     */
    public static final double CARRY_MARGIN = 1.0;
    /** Every vessel spooling now, by its id, in the order they started. */
    private static final Map<UUID, Spool> SPOOLS = new LinkedHashMap<>();
    /** The game tick each vessel whose spool was cancelled may spool again from: a spool's length after the cancel ({@link JumpRefusal#RESTING}). */
    private static final Map<UUID, Long> RESTS = new HashMap<>();
    /** The question each pilot was last put, until it is answered or another takes its place ({@link JumpAsk}). */
    private static final Map<UUID, JumpAsk.Pending> ASKED = new HashMap<>();
    /** The hull boxes of the vessels that arrived this tick, at their arrival: Sable may not have moved their own boxes yet. */
    private static final List<AABB> ARRIVED = new ArrayList<>();

    private Jumps() {}

    /**
     * A vessel spooling for a jump.
     *
     * @param ship      the vessel, by Sable's id
     * @param level     its level
     * @param from      where its middle was as the spool started
     * @param target    where its middle is to arrive, before a clear spot is looked for round it
     * @param place     the place's name, as the pilot chose it
     * @param pilot     who started it, or null for a computer or the server
     * @param jumpsAt   the game tick it jumps on, once the far end is loaded and clear
     * @param givesUpAt the game tick it stops waiting for the far end
     * @param allowed   the stations it may take and the joints it may break
     */
    public record Spool(UUID ship, ResourceKey<Level> level, Vec3 from, Vec3 target, String place, @Nullable UUID pilot, long jumpsAt, long givesUpAt,
                        Allowed allowed) {
        /** Ticks to the jump from {@code now}; 0 once it waits only for the far end. */
        public long ticksLeft(long now) {
            return Math.max(0L, jumpsAt - now);
        }
    }

    /** The stations (by hull id) a jump may take, and the joints (by their block aboard) it may break: those found as it was allowed, no other. */
    public record Allowed(Set<UUID> stations, Set<BlockPos> ties) {
        /** What nobody was asked about: no station, no joint. */
        public static final Allowed NONE = new Allowed(Set.of(), Set.of());

        /** Whether {@code chain} is tied by a joint this does not let a jump break. */
        boolean tied(JoinedHulls chain) {
            return chain.ties().stream().anyMatch(tie -> tie.breaks() == null || !ties.contains(tie.aboard()));
        }

        /** Whether {@code chain} holds a station this does not let a jump take. */
        boolean station(JoinedHulls chain) {
            return !stations.containsAll(chain.stations());
        }
    }

    /**
     * What a start with no pilot to ask may do: a computer's own say.
     *
     * @param station take a station along
     * @param force   break the joints that tie the vessel to the world
     */
    public record Say(boolean station, boolean force) {
        public static final Say NOTHING = new Say(false, false);
    }

    /** The spool of {@code ship}, or null when it is not spooling. */
    @Nullable
    public static Spool spooling(UUID ship) {
        return SPOOLS.get(ship);
    }

    /**
     * Starts {@code pilot}'s jump to the place they know by {@code name} (a mark or a known place), with the vessel whose Helm they sit at:
     * a jump is started by a seated pilot or a computer (the Jump Drive page). The pilot is told what came of it. Null when it spools;
     * {@link JumpRefusal#TIED} or {@link JumpRefusal#STATION} also when they are asked first ({@link JumpAsk}), and choosing it again answers.
     */
    @Nullable
    public static JumpRefusal startFor(ServerPlayer pilot, String name) {
        ServerSubLevel ship = seatedAt(pilot);
        JumpRefusal refusal;
        if (ship == null) {
            refusal = JumpRefusal.NOT_SEATED;
        } else {
            Optional<JumpList.Place> target = JumpList.named(JumpList.placesOf(pilot), name);
            refusal = target.isEmpty() ? JumpRefusal.UNKNOWN_PLACE
                    : start(pilot.serverLevel(), ship, target.get().dimension(), target.get().at(), target.get().name(), pilot);
        }
        if (refusal != null) {
            JumpAsk.Pending asked = ASKED.get(pilot.getUUID());
            boolean puts = asked != null && (refusal == JumpRefusal.TIED || refusal == JumpRefusal.STATION);
            pilot.displayClientMessage(puts ? question(pilot.serverLevel(), asked) : refused(pilot.serverLevel(), ship, refusal), true);
        }
        return refusal;
    }

    /** The question {@code pilot} was put about {@code place} and has time left to answer, or null. */
    @Nullable
    static JumpAsk.Pending asked(ServerPlayer pilot, String place) {
        JumpAsk.Pending asked = ASKED.get(pilot.getUUID());
        return asked != null && asked.subject().place().equals(place) && pilot.serverLevel().getGameTime() <= asked.until() ? asked : null;
    }

    /** {@code asked} as its pilot reads it: what ties the vessel or which station would go, and how long choosing the place again counts. */
    private static Component question(ServerLevel level, JumpAsk.Pending asked) {
        Component what = Component.empty();
        if (asked.question() == JumpAsk.Question.TIED) {
            what = level.getBlockState(asked.subject().ties().iterator().next()).getBlock().getName();
        } else if (SubLevelContainer.getContainer(level).getSubLevel(asked.subject().stations().iterator().next()) instanceof ServerSubLevel station) {
            what = station.getName() == null || station.getName().isBlank() ? Component.translatable("message.void_reclaimer.jump.a_station") : Component.literal(station.getName());
        }
        return Component.translatable("message.void_reclaimer.jump.ask_" + asked.question().key(), what,
                (int) Math.ceil(Math.max(0L, asked.until() - level.getGameTime()) / 20.0));
    }

    /** The vessel {@code pilot} flies, from its Helm or a Crew Station, or null. */
    @Nullable
    static ServerSubLevel seatedAt(ServerPlayer pilot) {
        com.voidreclaimer.ship.HelmBlockEntity helm = com.voidreclaimer.ship.CrewControls.flownBy(pilot);
        ServerSubLevel ship = helm == null ? null : Ships.shipAt(pilot.serverLevel(), helm.getBlockPos());
        return ship == null || ship.isRemoved() ? null : ship;
    }

    /**
     * Starts {@code ship}'s jump to {@code target} in {@code dimension}, named {@code place}: fires {@link ShipJumpEvent.Pre}, checks the
     * rules for the target it leaves, and spools. Null when it spools; the pilot, if any, is told it spools. A jump that would take a station
     * or break a joint spools only once its pilot has answered ({@link JumpAsk}); with no pilot it is refused.
     */
    @Nullable
    public static JumpRefusal start(ServerLevel level, ServerSubLevel ship, ResourceKey<Level> dimension, Vec3 target, String place,
                                    @Nullable ServerPlayer pilot) {
        return start(level, ship, dimension, target, place, pilot, Say.NOTHING);
    }

    /** As {@link #start(ServerLevel, ServerSubLevel, ResourceKey, Vec3, String, ServerPlayer)}, with no pilot doing what {@code say} lets it. */
    @Nullable
    public static JumpRefusal start(ServerLevel level, ServerSubLevel ship, ResourceKey<Level> dimension, Vec3 target, String place,
                                    @Nullable ServerPlayer pilot, Say say) {
        if (ship.isRemoved()) {
            return JumpRefusal.NO_VESSEL;
        }
        UUID id = ship.getUniqueId();
        if (SPOOLS.containsKey(id)) {
            return JumpRefusal.SPOOLING;
        }
        Vec3 from = middle(ship);
        ShipJumpEvent.Pre pre = ShipEvents.ask(new ShipJumpEvent.Pre(level, id, pilot, from, target, place), "the jump is refused");
        if (pre == null || pre.isCanceled()) {
            return JumpRefusal.CANCELLED;
        }
        Vec3 to = pre.getTarget();
        JoinedHulls chain = JoinedHulls.of(level, ship);
        JumpRules.Facts facts = facts(level, chain, dimension, to, false, Allowed.NONE);
        long now = level.getGameTime();
        Allowed allowed = Allowed.NONE;
        if (!asksOnly(facts, chain)) {
            if (pilot != null) {
                ASKED.remove(pilot.getUUID());
            }
            return JumpRules.refusal(facts);
        }
        if (pilot != null) {
            JumpAsk.Subject subject = new JumpAsk.Subject(id, place, chain.hulls().stream().map(ServerSubLevel::getUniqueId).collect(Collectors.toSet()),
                    chain.stations(), chain.tiedBlocks());
            JumpAsk.Pending asks = JumpAsk.choose(ASKED.get(pilot.getUUID()), subject, now, Config.JUMP_CONFIRM_TICKS.get());
            if (asks != null) {
                ASKED.put(pilot.getUUID(), asks);
                return asks.question() == JumpAsk.Question.TIED ? JumpRefusal.TIED : JumpRefusal.STATION;
            }
            ASKED.remove(pilot.getUUID());
            allowed = new Allowed(chain.stations(), chain.tiedBlocks());
        } else {
            allowed = new Allowed(say.station() ? chain.stations() : Set.of(), say.force() ? chain.tiedBlocks() : Set.of());
            JumpRefusal refusal = JumpRules.refusal(facts(level, chain, dimension, to, false, allowed));
            if (refusal != null) {
                return refusal;
            }
        }
        long jumpsAt = now + Config.JUMP_SPOOL_TICKS.get();
        Spool spool = new Spool(id, level.dimension(), from, to, place, pilot == null ? null : pilot.getUUID(), jumpsAt,
                jumpsAt + Config.JUMP_FAR_END_TICKS.get(), allowed);
        SPOOLS.put(id, spool);
        holdFarEnd(level, to, farChunks(chain));
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4.0f, 0.6f);
        long cost = cost(chain, from.distanceTo(to));
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable("message.void_reclaimer.jump.spool_started", place, Math.round(from.distanceTo(to)),
                    cost, (int) Math.ceil(Config.JUMP_SPOOL_TICKS.get() / 20.0)), true);
        }
        ShipEvents.ask(new ShipJumpEvent.Spooling(level, id, pilot, from, to, place, Config.JUMP_SPOOL_TICKS.get(), cost), "the spool goes on");
        return null;
    }

    /**
     * Starts the jump of the vessel carrying {@code drive} to the place the drive's owner knows by {@code name}: a computer's start (jump
     * drive PR 4b), with no pilot, doing what {@code say} lets it. Null when it spools.
     */
    @Nullable
    public static JumpRefusal startByComputer(ServerLevel level, JumpDriveBlockEntity drive, String name, Say say) {
        ServerSubLevel ship = Ships.shipAt(level, drive.getBlockPos());
        if (ship == null || ship.isRemoved()) {
            return JumpRefusal.NO_VESSEL;
        }
        Optional<JumpList.Place> target = JumpList.named(placesOf(level.getServer(), drive), name);
        return target.isEmpty() ? JumpRefusal.UNKNOWN_PLACE
                : start(level, ship, target.get().dimension(), target.get().at(), target.get().name(), null, say);
    }

    /** Whether {@code facts} break no rule but those a pilot is asked about, and each joint that ties {@code chain} can be broken: true too when they break none. */
    private static boolean asksOnly(JumpRules.Facts facts, JoinedHulls chain) {
        return Set.of(JumpRefusal.TIED, JumpRefusal.STATION).containsAll(JumpRules.broken(facts)) && chain.breakable();
    }

    /**
     * A computer's look from the vessel carrying a drive: what a jump would meet, gathered once (the drives, the clamps and tugs aboard, the
     * range, the pull where it is) and asked of many places, each worked out for its own distance, pull and cost. Fires no event.
     */
    public static final class Look {
        private final ServerLevel level;
        @Nullable
        private final ServerSubLevel ship;
        @Nullable
        private final Vec3 middle;
        @Nullable
        private final JoinedHulls chain;
        @Nullable
        private final JumpRules.Facts here;
        /** The mass a jump from here carries: the vessel's and that of every hull joined to it. */
        private final double mass;

        private Look(ServerLevel level, @Nullable ServerSubLevel ship) {
            this.level = level;
            this.ship = ship == null || ship.isRemoved() ? null : ship;
            this.middle = this.ship == null ? null : middle(this.ship);
            this.chain = this.ship == null ? null : JoinedHulls.of(level, this.ship);
            this.here = chain == null ? null : facts(level, chain, level.dimension(), this.middle, false, Allowed.NONE);
            this.mass = chain == null ? 0.0 : chain.mass();
        }

        /** Whether the drive is aboard a vessel. */
        public boolean aboard() {
            return ship != null;
        }

        /** Blocks from the vessel's middle to {@code at}; NaN off a vessel. */
        public double distance(Vec3 at) {
            return middle == null ? Double.NaN : middle.distanceTo(at);
        }

        /** FE a jump to {@code at} costs from here; -1 off a vessel. */
        public long cost(Vec3 at) {
            return ship == null ? -1L : JumpMath.fromConfig().cost(mass, distance(at));
        }

        /** What would refuse a jump to {@code at} in {@code dimension} now; null when it could start. */
        @Nullable
        public JumpRefusal refusal(ResourceKey<Level> dimension, Vec3 at) {
            return refusal(dimension, at, Say.NOTHING);
        }

        /** As {@link #refusal(ResourceKey, Vec3)}, for a computer that says {@code say}. */
        @Nullable
        public JumpRefusal refusal(ResourceKey<Level> dimension, Vec3 at, Say say) {
            JumpRules.Facts facts = factsAt(dimension, at, say);
            return facts == null ? JumpRefusal.NO_VESSEL : JumpRules.refusal(facts);
        }

        /** Whether a pilot who chose {@code at} now would be asked something, and could go once it is answered ({@link JumpAsk}). */
        public boolean asks(ResourceKey<Level> dimension, Vec3 at) {
            JumpRules.Facts facts = factsAt(dimension, at, Say.NOTHING);
            return facts != null && (facts.tied() || facts.station()) && asksOnly(facts, chain);
        }

        @Nullable
        private JumpRules.Facts factsAt(ResourceKey<Level> dimension, Vec3 at, Say say) {
            if (ship == null || here == null) {
                return null;
            }
            return new JumpRules.Facts(here.deepSpace(), dimension.equals(level.dimension()), here.spooling(), here.resting(), here.behind(),
                    here.drives(), distance(at), here.range(), here.holding(), here.tied() && !(say.force() && chain.breakable()), here.tooLong(), here.inPull(), inPull(level, at), here.stored(), cost(at),
                    here.station() && !say.station());
        }
    }

    /** A look from the vessel carrying {@code drive}, for a computer. */
    public static Look lookFrom(ServerLevel level, JumpDriveBlockEntity drive) {
        return new Look(level, Ships.shipAt(level, drive.getBlockPos()));
    }

    /** A look from {@code ship}, or from no vessel when it is null: every place then reads {@code no_vessel}. */
    public static Look lookAt(ServerLevel level, @Nullable ServerSubLevel ship) {
        return new Look(level, ship);
    }

    /** The places the owner of {@code drive} can jump to ({@link JumpList#placesOf}), while they are online; none for a drive with no owner. */
    public static List<JumpList.Place> placesOf(MinecraftServer server, JumpDriveBlockEntity drive) {
        ServerPlayer owner = drive.owner().map(server.getPlayerList()::getPlayer).orElse(null);
        return owner == null ? List.of() : JumpList.placesOf(owner);
    }

    /** The spool of the vessel carrying {@code drive}, or null. */
    @Nullable
    public static Spool spoolOf(ServerLevel level, JumpDriveBlockEntity drive) {
        ServerSubLevel ship = Ships.shipAt(level, drive.getBlockPos());
        return ship == null ? null : SPOOLS.get(ship.getUniqueId());
    }

    /** Whether {@code ship}'s last spool was cancelled less than a spool's length ago; a rest that is over is forgotten. */
    private static boolean resting(ServerLevel level, UUID ship) {
        Long until = RESTS.get(ship);
        if (until == null) {
            return false;
        }
        if (level.getGameTime() < until) {
            return true;
        }
        RESTS.remove(ship);
        return false;
    }

    /** Stops {@code ship}'s spool; nothing was paid. Whether it was spooling. A new spool waits a spool's length ({@link JumpRefusal#RESTING}). */
    public static boolean cancel(MinecraftServer server, UUID ship) {
        Spool spool = SPOOLS.get(ship);
        if (spool == null) {
            return false;
        }
        stop(server, spool, JumpRefusal.CANCELLED);
        ServerLevel level = server.getLevel(spool.level());
        if (level != null) {
            RESTS.put(ship, level.getGameTime() + Config.JUMP_SPOOL_TICKS.get());
        }
        return true;
    }

    /**
     * What a jump of {@code ship} to {@code target} in {@code dimension} would meet now: for {@link JumpRules#refusal}. {@code ownSpool} asks
     * again for a vessel's own spool, so its spooling breaks no rule and what its pilot allowed is allowed; that of another hull joined to it does, as both would jump. What holds a vessel back holds back the whole chain joined to it.
     */
    public static JumpRules.Facts facts(ServerLevel level, ServerSubLevel ship, ResourceKey<Level> dimension, Vec3 target, boolean ownSpool) {
        Spool spool = ownSpool ? SPOOLS.get(ship.getUniqueId()) : null;
        return facts(level, JoinedHulls.of(level, ship), dimension, target, ownSpool, spool == null ? Allowed.NONE : spool.allowed());
    }

    private static JumpRules.Facts facts(ServerLevel level, JoinedHulls chain, ResourceKey<Level> dimension, Vec3 target, boolean ownSpool, Allowed allowed) {
        ServerSubLevel ship = chain.hulls().get(0);
        Vec3 from = middle(ship);
        List<JumpDriveBlockEntity> drives = JumpDrives.aboard(level, ship);
        long stored = 0L;
        for (JumpDriveBlockEntity drive : drives) {
            stored = saturatedAdd(stored, drive.stored());
        }
        double distance = from.distanceTo(target);
        double range = JumpMath.fromConfig().range(SignalMath.fromConfig(), DysonSphereData.of(level.getServer()).tier());
        return new JumpRules.Facts(level.dimension().equals(ModDimensions.DEEP_SPACE), dimension.equals(level.dimension()),
                chain.hulls().stream().anyMatch(hull -> !(ownSpool && hull == ship) && SPOOLS.containsKey(hull.getUniqueId())), !ownSpool && resting(level, ship.getUniqueId()),
                chain.hulls().stream().anyMatch(hull -> com.voidreclaimer.ship.motion.ShipCatchUp.isBehind(level, hull.getUniqueId())), drives.size(), distance, range,
                chain.hulls().stream().anyMatch(hull -> joined(level, hull)), allowed.tied(chain), tooLong(chain),
                chain.hulls().stream().anyMatch(hull -> inPull(level, middle(hull))),
                inPull(level, target), stored, cost(chain, distance), allowed.station(chain));
    }

    /**
     * What a jump of {@code ship} and every hull joined to it costs over {@code distance} blocks, at their mass now, in FE; more than any
     * drive holds while the mass of one is not known.
     */
    public static long cost(ServerLevel level, ServerSubLevel ship, double distance) {
        return cost(JoinedHulls.of(level, ship), distance);
    }

    /** As {@link #cost(ServerLevel, ServerSubLevel, double)}, for a chain looked up already. */
    static long cost(JoinedHulls chain, double distance) {
        return JumpMath.fromConfig().cost(chain.mass(), distance);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.JUMPS, started);
    }

    /** The spools' looks, each every {@link #LOOK_TICKS} from its own start. */
    private static void serverTick(ServerTickEvent.Post event) {
        ARRIVED.clear();
        if (SPOOLS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Spool spool : List.copyOf(SPOOLS.values())) {
            ServerLevel level = server.getLevel(spool.level());
            if (level == null || (level.getGameTime() - spool.jumpsAt()) % LOOK_TICKS != 0) {
                continue;
            }
            JumpRefusal refusal = look(level, spool);
            if (refusal != null) {
                stop(server, spool, refusal);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SPOOLS.clear();
        RESTS.clear();
        ASKED.clear();
        ARRIVED.clear();
    }

    /** A spool's look: its rules again, its far end held, and the jump once it is due and the far end has a clear spot. */
    @Nullable
    private static JumpRefusal look(ServerLevel level, Spool spool) {
        if (!(SubLevelContainer.getContainer(level).getSubLevel(spool.ship()) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            return JumpRefusal.NO_VESSEL;
        }
        JumpRefusal refusal = JumpRules.refusal(facts(level, ship, spool.level(), spool.target(), true));
        if (refusal != null) {
            return refusal;
        }
        JoinedHulls chain = JoinedHulls.of(level, ship);
        holdFarEnd(level, spool.target(), farChunks(chain));
        long now = level.getGameTime();
        if (now < spool.jumpsAt()) {
            return null;
        }
        boolean late = now >= spool.givesUpAt();
        BlockPos target = BlockPos.containing(spool.target());
        if (level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4) == null) {
            return late ? JumpRefusal.FAR_END_NOT_LOADED : null;
        }
        Vec3 from = middle(ship);
        Vec3 spot = clearSpot(level, chain, from, spool.target());
        if (spot == null) {
            return late ? JumpRefusal.NO_CLEAR_SPOT : null;
        }
        long cost = cost(chain, from.distanceTo(spot));
        List<JumpDriveBlockEntity> drives = JumpDrives.aboard(level, ship);
        long stored = 0L;
        for (JumpDriveBlockEntity drive : drives) {
            stored = saturatedAdd(stored, drive.stored());
        }
        if (stored < cost) {
            return JumpRefusal.NOT_CHARGED;
        }
        if (chain.tied()) {
            // Only now, with the spot found and the price there: a spool that is cancelled or refused breaks nothing.
            chain.breakTies(level);
            chain = JoinedHulls.of(level, ship);
            if (chain.tied()) {
                return JumpRefusal.TIED;
            }
        }
        SPOOLS.remove(spool.ship());
        long owed = cost;
        for (JumpDriveBlockEntity drive : drives) {
            owed -= drive.spend(owed);
        }
        AABB arrived = chain.box().move(spot.subtract(from));
        int riders = jump(level, chain, from, spot);
        ARRIVED.add(arrived);
        ServerPlayer pilot = spool.pilot() == null ? null : level.getServer().getPlayerList().getPlayer(spool.pilot());
        ShipEvents.ask(new ShipJumpEvent.Post(level, spool.ship(), pilot, from, spot, spool.place(), cost, riders,
                chain.hulls().stream().map(ServerSubLevel::getUniqueId).toList()), "the jump stands");
        tell(level.getServer(), spool, Component.translatable("message.void_reclaimer.jump.jumped", Math.round(from.distanceTo(spot)), spool.place()));
        return null;
    }

    /**
     * The first clear spot a jump of a vessel and what is joined to it ({@code chain}, the vessel's middle {@code from}) would land at near
     * {@code target}, or null: room for all of it, the vessel within the range, every hull out of a black hole's pull, in the chunks loaded
     * now ({@link JumpClear#find}). A spool's look and {@link #check} ask it the same way, so a dry run lands where a jump would.
     */
    @Nullable
    private static Vec3 clearSpot(ServerLevel level, JoinedHulls chain, Vec3 from, Vec3 target) {
        double range = JumpMath.fromConfig().range(SignalMath.fromConfig(), DysonSphereData.of(level.getServer()).tier());
        List<Vec3> offsets = chain.hulls().stream().map(hull -> middle(hull).subtract(from)).toList();
        return JumpClear.find(level, chain.hulls(), chain.box(), from, target, Config.JUMP_CLEAR_MARGIN.get(), Config.JUMP_CLEAR_REACH.get(),
                at -> from.distanceTo(at) <= range && offsets.stream().noneMatch(offset -> inPull(level, at.add(offset))), ARRIVED);
    }

    /**
     * A dry run of {@code pilot}'s jump to the place they know by {@code name} ({@code debug jumpcheck}, row {@code n1120w-debug-jumpcheck}):
     * the vessel they sit at the Helm of, else the one they are aboard, and what {@link #start} would meet, gathered the same way, with
     * nothing started. It spools nothing, pays nothing, loads and holds no chunk (the far end reads as it is now, so a place never visited
     * reads unloaded where a spool would load it), fires no event and moves nothing. Server thread only.
     */
    public static JumpCheck check(ServerPlayer pilot, String name) {
        ServerLevel level = pilot.serverLevel();
        ServerSubLevel seated = seatedAt(pilot);
        ServerSubLevel ship = seated != null ? seated : BlackHoleShips.vesselOf(pilot) instanceof ServerSubLevel aboard && !aboard.isRemoved() ? aboard : null;
        JumpList.Place place = JumpList.named(JumpList.placesOf(pilot), name).orElse(null);
        JumpCheck.Target target = place == null ? null : new JumpCheck.Target(place.name(), place.kind(), place.dimension(), place.at());
        String who = pilot.getScoreboardName();
        if (ship == null) {
            return new JumpCheck(who, name, null, false, target, null, null, null, List.of(), 0);
        }
        String vessel = "Vessel " + (ship.getName() == null || ship.getName().isBlank() ? ship.getUniqueId().toString().substring(0, 8) : ship.getName());
        JoinedHulls chain = JoinedHulls.of(level, ship);
        List<Entity> loose = looseRound(level, chain);
        List<String> riders = loose.stream().limit(JumpCheck.MOST_RIDERS).map(entity -> entity.getName().getString()).toList();
        if (place == null) {
            return new JumpCheck(who, name, vessel, seated != null, null, null, null, null, riders, loose.size());
        }
        JumpRules.Facts facts = facts(level, ship, place.dimension(), place.at(), false);
        JumpCheck.FarEnd farEnd = null;
        JumpCheck.Landing landing = null;
        if (place.dimension().equals(level.dimension())) {
            ChunkPos chunk = new ChunkPos(BlockPos.containing(place.at()));
            int radius = farChunks(chain);
            int loaded = 0;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    loaded += level.getChunkSource().getChunkNow(chunk.x + dx, chunk.z + dz) == null ? 0 : 1;
                }
            }
            farEnd = new JumpCheck.FarEnd(chunk.x, chunk.z, radius, loaded, (2 * radius + 1) * (2 * radius + 1));
            Vec3 from = middle(ship);
            Vec3 spot = clearSpot(level, chain, from, place.at());
            landing = new JumpCheck.Landing(spot, Config.JUMP_CLEAR_REACH.get(), spot == null ? 0.0 : spot.distanceTo(place.at()),
                    spot == null ? 0L : cost(chain, from.distanceTo(spot)));
        }
        return new JumpCheck(who, name, vessel, seated != null, target, facts, farEnd, landing, riders, loose.size());
    }

    /**
     * Moves a vessel so its middle, now at {@code from}, is at {@code to}, and what is joined to it by the same ({@code chain}), each hull
     * turned and moving as it was, and with them every loose thing inside a hull's box or within {@link #CARRY_MARGIN} of it: what Sable
     * does not carry. Who floats aboard keeps the vessel's frame ({@link JumpedCrew}). A flash and a sound at both ends. How many loose
     * things went.
     */
    private static int jump(ServerLevel level, JoinedHulls chain, Vec3 from, Vec3 to) {
        Vec3 by = to.subtract(from);
        int radius = farChunks(chain);
        List<Entity> riders = looseRound(level, chain);
        Map<Entity, AddSpeedPayload.Frame> frames = JumpedCrew.frames(chain.hulls(), riders, by);
        int carried = carry(riders, rider -> by, rider -> Vec3.ZERO, frames::get, () -> {
            chain.hulls().forEach(hull -> GForceMeter.carried(level, riders(box(hull.boundingBox()))));
            chain.move(level, by);
        });
        JumpedCrew.jumped(level, chain.hulls(), frames);
        flash(level, from);
        flash(level, to);
        holdFarEnd(level, to, radius);
        return carried;
    }

    /**
     * The loose things a jump of {@code chain} takes: those inside or against any of its hulls ({@link #riders}), and a drone
     * as far off as it hovers over the chest it works on ({@link ShipPortalTravel#dronesAboard}), each once.
     */
    private static List<Entity> looseRound(ServerLevel level, JoinedHulls chain) {
        Set<Entity> out = new LinkedHashSet<>();
        for (ServerSubLevel hull : chain.hulls()) {
            out.addAll(looseIn(level, hull, riders(box(hull.boundingBox())), entity -> true));
            out.addAll(ShipPortalTravel.dronesAboard(level, hull, box(hull.boundingBox())));
        }
        return List.copyOf(out);
    }

    /** Where a jump of a vessel whose hull's box is {@code hull} takes its loose riders from: the box and {@link #CARRY_MARGIN} round it. */
    public static AABB riders(AABB hull) {
        return hull.inflate(CARRY_MARGIN);
    }

    /**
     * Runs {@code move}, a deliberate move of {@code ship} by {@code by} (a jump's, or the orbit catch-up's, black holes Phase 5), and
     * moves every loose thing inside its hull's {@code box} by the same, keeping its speed and the way it faces: what Sable does not carry
     * ({@link #loose}). Each is moved from where it was before {@code move}, whether or not Sable took it some way already. How many loose
     * things went with it.
     */
    public static int carryLoose(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 by, Runnable move) {
        return carryLoose(level, ship, box, by, Vec3.ZERO, move);
    }

    /**
     * As {@link #carryLoose(ServerLevel, ServerSubLevel, AABB, Vec3, Runnable)}, and each loose thing carried also gains {@code kick}
     * (blocks a second): the orbit catch-up's, whose hull lands at the orbit's speed there rather than the one it woke with, so what rides it
     * keeps its speed relative to the hull. A player's flight is their client's, and the server holds no speed of theirs to add to (a motion
     * packet would set the client's speed to the server's stale one plus the kick), so a player is sent the kick to add on their client
     * ({@link AddSpeedPayload}; n1129o-catchup-player-kick). One Sable tracks to the vessel is sent it too: a flyer's speed is its speed in
     * the world, a ship's frame added to it ({@code ThrusterFlight.step}, {@code ShipFrame}), so a body at rest on a deck holds the deck's
     * old speed in its own momentum, as Sable does not carry a flyer with a vessel (replay finding 69: a body tracked to a tumbling rock had
     * its thrust bent, not itself swung round). Believed, not yet seen in a LAN client (docs/known-issues/bh5-catchup-on.md).
     */
    public static int carryLoose(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 by, Vec3 kick, Runnable move) {
        return carryLoose(level, ship, box, by, kick, entity -> true, move);
    }

    /**
     * As {@link #carryLoose(ServerLevel, ServerSubLevel, AABB, Vec3, Vec3, Runnable)}, carrying only the loose things {@code takes} lets
     * go (the orbit catch-up's: a player only riding the vessel).
     */
    public static int carryLoose(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 by, Vec3 kick, Predicate<Entity> takes, Runnable move) {
        return carry(looseIn(level, ship, box, takes), by, kick, move);
    }

    /**
     * The loose things in {@code box} that a move of {@code ship} takes ({@link #loose}) and {@code takes} lets go: what
     * {@link #carryLoose(ServerLevel, ServerSubLevel, AABB, Vec3, Vec3, Predicate, Runnable)} carries, for a caller that adds to it.
     */
    public static List<Entity> looseIn(ServerLevel level, ServerSubLevel ship, AABB box, Predicate<Entity> takes) {
        return level.getEntities((Entity) null, box, entity -> loose(entity, ship) && takes.test(entity));
    }

    /**
     * Runs {@code move} and moves each of {@code riders} by {@code by} from where it was before it, keeping its speed
     * and the way it faces, each also gaining {@code kick} (blocks a second; a player as {@link #carryLoose(ServerLevel, ServerSubLevel, AABB,
     * Vec3, Vec3, Runnable)} says, sent after their teleport, so their client adds it to the speed the relative teleport kept). How many went.
     */
    public static int carry(List<? extends Entity> riders, Vec3 by, Vec3 kick, Runnable move) {
        return carry(riders, by, rider -> kick, move);
    }

    /**
     * As {@link #carry(List, Vec3, Vec3, Runnable)}, each rider gaining its own kick, {@code kickOf} read before the move: the orbit
     * catch-up's, whose guest back from a logout has a client holding none of the hull's speed (bh5-rejoin-kick).
     */
    public static int carry(List<? extends Entity> riders, Vec3 by, java.util.function.Function<Entity, Vec3> kickOf, Runnable move) {
        return carry(riders, rider -> by, kickOf, rider -> null, move);
    }

    /**
     * As {@link #carry(List, Vec3, java.util.function.Function, Runnable)}, and a player {@code frameOf} names a vessel for is told it with
     * their kick, and where its middle is (read after the move), so their client keeps its frame for their dampener until they first steer
     * ({@code flight.ShipFrame#carried}): the
     * orbit catch-up's armed guest, whom Sable does not track to the vessel again (the owner's answer n1212b-q-rejoin-dampener-frame). Each
     * rider is moved by its own {@code byOf}, read before the move: that guest keeps their place to the hull as it woke.
     */
    public static int carry(List<? extends Entity> riders, java.util.function.Function<Entity, Vec3> byOf, java.util.function.Function<Entity, Vec3> kickOf,
            java.util.function.Function<Entity, AddSpeedPayload.Frame> frameOf, Runnable move) {
        List<Vec3> before = riders.stream().map(Entity::position).toList();
        List<Vec3> kicks = riders.stream().map(kickOf).toList();
        List<Vec3> bys = riders.stream().map(byOf).toList();
        move.run();
        for (int i = 0; i < riders.size(); i++) {
            Entity rider = riders.get(i);
            Vec3 perTick = kicks.get(i).scale(1 / 20.0);
            move(rider, before.get(i).add(bys.get(i)));
            AddSpeedPayload.Frame frame = rider instanceof ServerPlayer ? frameOf.apply(rider) : null;
            if (perTick.lengthSqr() == 0 && frame == null) {
                continue;
            }
            if (rider instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, AddSpeedPayload.of(perTick, java.util.Optional.ofNullable(frame)));
                com.voidreclaimer.flight.AddedSpeed.sent(player, perTick);
            } else {
                rider.setDeltaMovement(rider.getDeltaMovement().add(perTick));
                rider.hurtMarked = true;
            }
        }
        return riders.size();
    }

    /**
     * The vessel Sable tracks an entity to, or the one what it rides is on (null: none): Sable's own answer, which {@link #aboard} and
     * {@link #loose} ask. A test seam, as {@code flight.ShipFrame.trackedBy}: Sable tracks no test player to a vessel (no client moves
     * one), so a GameTest says what Sable would (the owner's "Build it" on n1130w-jumps-tracking-seam,
     * 2026-11-30). Only a test sets it, and puts back what it found.
     */
    public static volatile java.util.function.Function<Entity, SubLevel> trackedBy = Sable.HELPER::getTrackingOrVehicleSubLevel;

    /** Whether {@code entity} rides {@code ship}: Sable tracks it to that vessel, or what it rides is on it ({@link #trackedBy}). */
    public static boolean aboard(Entity entity, ServerSubLevel ship) {
        return trackedBy.apply(entity) == ship;
    }

    /**
     * Whether {@code entity} is a loose thing a jump of {@code ship} moves itself: {@link #movable} and standing on no other vessel.
     */
    private static boolean loose(Entity entity, ServerSubLevel ship) {
        if (!movable(entity)) {
            return false;
        }
        SubLevel on = trackedBy.apply(entity);
        return on == null || on == ship;
    }

    /**
     * Whether a deliberate move may put {@code entity} somewhere else: alive, no spectator, riding nothing (what it rides takes it along,
     * and moving a rider alone would break the ride), not of a kind a jump leaves ({@code #void_reclaimer:jump_ignores}: what is fixed to
     * world blocks, and the Helm's seat, which goes with its Helm, its pilot in it), and held to no frame (one held to the vessel moved
     * Sable carries with it, and one held to another frame stays with that one, its hold putting it back).
     */
    public static boolean movable(Entity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.isPassenger() && !entity.getType().is(ModTags.JUMP_IGNORES)
                && Holds.of(entity) == null;
    }

    /**
     * Puts {@code entity} at {@code at}, keeping its speed and the way it faces, whether or not Sable took it some way already; what it
     * carries comes too. A player's own client is moved relative, so it keeps its drift.
     */
    private static void move(Entity entity, Vec3 at) {
        Vec3 speed = entity.getDeltaMovement();
        if (entity instanceof ServerPlayer player) {
            player.connection.teleport(at.x, at.y, at.z, player.getYRot(), player.getXRot(), EnumSet.allOf(RelativeMovement.class));
        } else {
            entity.teleportTo(at.x, at.y, at.z);
            entity.setDeltaMovement(speed);
            if (entity.level() instanceof ServerLevel server) {
                server.getChunkSource().broadcast(entity, new ClientboundSetEntityMotionPacket(entity));
            }
        }
    }

    private static void flash(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 6.0f, 0.5f);
    }

    /**
     * Keeps the chunks round {@code at} loaded a little longer: config {@code jump.farChunks} each way. The debug jump holds its far end
     * this way too ({@code debug/ShipJump}).
     */
    public static void holdFarEnd(ServerLevel level, Vec3 at) {
        holdFarEnd(level, at, Config.JUMP_FAR_CHUNKS.get());
    }

    /** As {@link #holdFarEnd(ServerLevel, Vec3)}, {@code radius} chunks each way ({@link #farChunks}). */
    public static void holdFarEnd(ServerLevel level, Vec3 at, int radius) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
        level.getChunkSource().addRegionTicket(FAR_END, chunk, radius, chunk);
    }

    /**
     * How many chunks each way round its far end a jump of {@code chain} keeps loaded: config {@code jump.farChunks}, or more for a chain
     * that reaches past them, up to {@link #MOST_FAR_CHUNKS}. Hulls on a long rope would else never find loaded room for them all.
     */
    public static int farChunks(JoinedHulls chain) {
        return JumpClear.chunksRound(chain.box(), middle(chain.hulls().get(0)), Config.JUMP_CLEAR_MARGIN.get(), Config.JUMP_FAR_CHUNKS.get(), MOST_FAR_CHUNKS);
    }

    /** Whether {@code chain} reaches further from its vessel's middle than {@link #MOST_FAR_CHUNKS} hold: its end would land where nothing ticks. */
    static boolean tooLong(JoinedHulls chain) {
        return JumpClear.chunksNeeded(chain.box(), middle(chain.hulls().get(0)), Config.JUMP_CLEAR_MARGIN.get()) > MOST_FAR_CHUNKS;
    }

    /**
     * Whether {@code ship} is held, or holds something, by a joint a jump would stretch: a Mag Clamp aboard locked to something, a tug
     * aboard holding a rock, a Docking Clamp aboard keeping one or a Repair Bay aboard holding a vessel (bay-on-ship-hold); or a clamp or tug of another vessel (or the world) holding it, a
     * Docking Clamp keeping it, or a Repair Bay holding it still ({@code station/BayHolds}). A jump refuses a vessel so joined, so does the Atmospheric Portal ({@code earth/ShipPortalTravel}: the far
     * end of the joint would stay in the old level), and the orbit catch-up leaves one where it woke (black holes Phase 5). Of this one hull:
     * what Simulated's own blocks join to it is {@link JoinedHulls}, which a jump takes along and asks this of each, and which keeps the
     * catch-up off a vessel too ({@code ship/motion/ShipCatchUp}).
     */
    public static boolean joined(ServerLevel level, ServerSubLevel ship) {
        UUID id = ship.getUniqueId();
        if (MagClamps.isHeld(id) || TowedRocks.isTowed(id) || TowedRocks.isKept(id) || com.voidreclaimer.station.BayHolds.isHeld(level, id)) {
            return true;
        }
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            var entity = level.getBlockEntity(pos);
            if (entity instanceof MagClampBlockEntity clamp && clamp.isLocked() || entity instanceof AsteroidTugBlockEntity tug && tug.isHolding()
                    || entity instanceof DockingClampBlockEntity dock && dock.keptRock() != null
                    || entity instanceof com.voidreclaimer.station.RepairBayBlockEntity bay && bay.held() != null) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code at} lies inside the pull of the black hole nearest it. */
    static boolean inPull(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }

    static Vec3 middle(ServerSubLevel ship) {
        Vector3dc at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    private static AABB box(BoundingBox3dc box) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** Ends {@code spool} without a jump, for {@code why}: the pilot is told, and {@link ShipJumpEvent.Stopped} is posted. */
    private static void stop(MinecraftServer server, Spool spool, JumpRefusal why) {
        SPOOLS.remove(spool.ship());
        ServerLevel level = server.getLevel(spool.level());
        ServerSubLevel ship = level != null && SubLevelContainer.getContainer(level).getSubLevel(spool.ship()) instanceof ServerSubLevel found ? found : null;
        tell(server, spool, refused(level, ship, why));
        if (level != null) {
            ServerPlayer pilot = spool.pilot() == null ? null : server.getPlayerList().getPlayer(spool.pilot());
            ShipEvents.ask(new ShipJumpEvent.Stopped(level, spool.ship(), pilot, spool.from(), spool.target(), spool.place(), why.key()), "the spool stops");
        }
    }

    /**
     * {@code refusal} as a pilot reads it. A joint that ties {@code ship} is named by its block aboard: on a big ship it would be looked for
     * otherwise. One that can't be broken from here is named first, as choosing the place again does not help with it.
     */
    public static Component refused(@Nullable ServerLevel level, @Nullable ServerSubLevel ship, JumpRefusal refusal) {
        BlockPos joint = refusal == JumpRefusal.TIED && level != null && ship != null && !ship.isRemoved() ? JoinedHulls.of(level, ship).tiedAt() : null;
        return joint == null ? Component.translatable("message.void_reclaimer.jump." + refusal.key())
                : Component.translatable("message.void_reclaimer.jump.tied_by", level.getBlockState(joint).getBlock().getName());
    }

    private static void tell(MinecraftServer server, Spool spool, Component message) {
        ServerPlayer pilot = spool.pilot() == null ? null : server.getPlayerList().getPlayer(spool.pilot());
        if (pilot != null) {
            pilot.displayClientMessage(message, true);
        }
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }
}
