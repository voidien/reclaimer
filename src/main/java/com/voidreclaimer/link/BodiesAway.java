package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.AwayLedger;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Where the parked bodies of the players who are away have got to. A put-back body's crash-safe copy ({@link LinkState.Outbox}) and its row
 * on its owner's list both name the place it stands at, and both are in the owner's player file, so they follow it only while the owner is
 * in the game ({@link Links#moved}). A guest's shell aboard a ship someone else then flies on was left behind by its own records: at the
 * guest's next session the outbox's one look found nobody at the old place and made the body again there, so it was in the world twice, and
 * a link looked for it where it no longer was (known issue guest-outbox-two-copies).
 *
 * <p>So the game writes down where such a body is while its owner is away: when it is first seen, whenever it leaves the chunk its line
 * names (its own once-a-second look), and its very place as its chunk unloads and as the server stops. At the owner's next login their outboxes and rows
 * are moved to those places, before any look ({@link #back}), and their lines go. It is a section of the overworld's {@link AwayLedger}.
 *
 * <p>A Helper Drone works on while its owner is away, so it is written down the same way ({@link DroneRows#moved}). Its place in
 * {@link com.voidreclaimer.helper.DroneIndex} is no use here: the index is kept while the owner is in the game too, and reaches the disk only
 * with the overworld's data, so after a crash it can be older than the player's file at the same link number. A line is always newer than that
 * file: it is written only while the owner is away, and leaves the disk at their login, before the file is written again.
 *
 * <p>An older copy than the one a line or a row speaks of (a lower link number) neither writes a line nor moves anything.
 *
 * <p>A body or a drone destroyed for good with its owner away (a black hole's edge, a drone knocked down by someone else) is written down
 * as gone, and the login takes its crash-safe copy away and closes its row, as its end does with its owner here
 * ({@link Links#destroyed}, {@link DroneRows#forget}): otherwise the outbox would make it again.
 *
 * <p>A player who never comes back keeps a line for each of their parked bodies that was loaded since: two ids, a link number and a place.
 *
 * @param away each absent owner's bodies, by the body's id
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record BodiesAway(Map<UUID, Map<UUID, Spot>> away) {
    public static final BodiesAway EMPTY = new BodiesAway(Map.of());

    /** Where a body with link number {@code epoch} was last seen, and whether it was destroyed there for good. */
    public record Spot(long epoch, LinkState.Place at, boolean gone) {
        public static final Codec<Spot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("epoch").forGetter(Spot::epoch),
                LinkState.Place.CODEC.fieldOf("at").forGetter(Spot::at),
                Codec.BOOL.optionalFieldOf("gone", false).forGetter(Spot::gone)).apply(instance, Spot::new));

        public Spot(long epoch, LinkState.Place at) {
            this(epoch, at, false);
        }

        /** Whether {@code now} is worth writing over this: a newer copy, or the same one out of the chunk or the level this names. */
        boolean behind(Spot now) {
            return now.epoch > epoch || now.epoch == epoch && (now.at.dimension() != at.dimension() || !chunk(now.at).equals(chunk(at)));
        }

        private static ChunkPos chunk(LinkState.Place place) {
            return new ChunkPos(BlockPos.containing(place.position()));
        }
    }

    /** Read one owner and one body at a time, as {@link SeatsAway#CODEC} is: one bad line costs that line alone. */
    public static final Codec<BodiesAway> CODEC = ModCodecs.eachEntryOnItsOwn(UUIDUtil.STRING_CODEC,
                    ModCodecs.eachEntryOnItsOwn(UUIDUtil.STRING_CODEC, Spot.CODEC, "a parked body's place while its owner is away"),
                    "the parked bodies of a player who is away")
            .xmap(BodiesAway::new, BodiesAway::away);

    public BodiesAway {
        Map<UUID, Map<UUID, Spot>> copy = new HashMap<>();
        away.forEach((owner, bodies) -> copy.put(owner, Map.copyOf(bodies)));
        away = Map.copyOf(copy);
    }

    /** The places of {@code owner}'s bodies, by the body's id. */
    public Map<UUID, Spot> of(UUID owner) {
        return away.getOrDefault(owner, Map.of());
    }

    /** This ledger with {@code spot} for {@code owner}'s {@code body}; an older copy than the one it has, or one it says is gone, changes nothing. */
    public BodiesAway with(UUID owner, UUID body, Spot spot) {
        Spot had = of(owner).get(body);
        if (had != null && (had.epoch() > spot.epoch() || had.epoch() == spot.epoch() && had.gone() || had.equals(spot))) {
            return this;
        }
        Map<UUID, Spot> bodies = new HashMap<>(of(owner));
        bodies.put(body, spot);
        Map<UUID, Map<UUID, Spot>> next = new HashMap<>(away);
        next.put(owner, bodies);
        return new BodiesAway(next);
    }

    /** This ledger without {@code owner}'s lines. */
    public BodiesAway without(UUID owner) {
        if (!away.containsKey(owner)) {
            return this;
        }
        Map<UUID, Map<UUID, Spot>> rest = new HashMap<>(away);
        rest.remove(owner);
        return new BodiesAway(rest);
    }

    /**
     * {@code state} with what it says of {@code body}'s place brought up to {@code spot}: its outbox (within its level only, as
     * {@link Links#moved} moves one) and its row; for one gone, its outbox ended and its row closed (a drone's is taken off). Nothing newer
     * than {@code spot}'s copy changes, nor a row that is gone. {@code state} itself when nothing changed. Pure.
     */
    static LinkState placed(LinkState state, UUID body, Spot spot) {
        LinkState after = state;
        if (spot.gone()) {
            if (state.outbox(body).filter(held -> held.epoch() <= spot.epoch()).isPresent()) {
                after = after.withoutOutbox(body);
            }
            Optional<LinkState.KnownShell> open = state.known(body).filter(known -> !known.gone() && known.epoch() <= spot.epoch());
            if (open.isPresent()) {
                after = open.get().drone() ? after.withoutKnown(body) : after.withKnown(open.get().destroyed());
            }
            return after;
        }
        Optional<LinkState.Outbox> outbox = state.outbox(body).filter(held -> held.epoch() <= spot.epoch()
                && held.at().dimension() == spot.at().dimension() && !held.at().position().equals(spot.at().position()));
        if (outbox.isPresent()) {
            after = after.withOutbox(outbox.get().movedTo(spot.at().position()));
        }
        Optional<LinkState.KnownShell> row = state.known(body).filter(known -> !known.gone() && known.epoch() <= spot.epoch()
                && !(known.at().dimension() == spot.at().dimension() && known.at().position().equals(spot.at().position())));
        if (row.isPresent()) {
            after = after.withKnown(row.get().seenAt(spot.at()));
        }
        return after;
    }

    /** What the ledger holds for {@code owner}, for a test or a readout. */
    public static Map<UUID, Spot> of(MinecraftServer server, UUID owner) {
        return AwayLedger.bodies(server).of(owner);
    }

    /** {@code body}'s once-a-second look, its owner away ({@link Links#moved}): its line follows it from chunk to chunk. */
    static void note(BodyHost body) {
        note(body, false);
    }

    private static void note(BodyHost body, boolean exact) {
        if (body.role() != HostRole.MIRROR) {
            note(body, body.owner(), body.epoch(), exact);
        }
    }

    /** {@code drone}'s, its owner away ({@link DroneRows#moved}): {@code exact} for an unload's write, its very place. */
    static void note(HelperDrone drone, boolean exact) {
        note(drone, drone.owner(), drone.linkEpoch(), exact);
    }

    private static void note(Entity body, @javax.annotation.Nullable UUID owner, long epoch, boolean exact) {
        MinecraftServer server = body.level().getServer();
        if (server == null || owner == null || server.getPlayerList().getPlayer(owner) != null) {
            return;
        }
        BodiesAway was = AwayLedger.bodies(server);
        Spot now = new Spot(epoch, Links.place(body));
        Spot had = was.of(owner).get(body.getUUID());
        if (had == null || exact || had.behind(now)) {
            AwayLedger.setBodies(server, was.with(owner, body.getUUID(), now));
        }
    }

    /**
     * {@code body} ended for good with its owner away ({@link Links#destroyed}). On the disk at once, as its end with its owner here is
     * ({@link BodyHost#die}): its chunk may be written without it before the next autosave, and a crash between would have the outbox make it again.
     */
    static void gone(BodyHost body) {
        gone(body, body.owner(), body.epoch());
        if (body.level().getServer() != null) {
            Links.saveLevelDataNow(body.level().getServer().overworld());
        }
    }

    /** {@code drone} ended for good with its owner away ({@link DroneRows#forget}). */
    static void gone(HelperDrone drone) {
        gone(drone, drone.owner(), drone.linkEpoch());
    }

    private static void gone(Entity body, @javax.annotation.Nullable UUID owner, long epoch) {
        MinecraftServer server = body.level().getServer();
        if (server != null && owner != null) {
            AwayLedger.setBodies(server, AwayLedger.bodies(server).with(owner, body.getUUID(), new Spot(epoch, Links.place(body), true)));
        }
    }

    /** A body's chunk unloads (no removal reason yet when it really does, as {@link DroneRows} says): the last place it has until it loads again. */
    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof BodyHost body) {
            Entity.RemovalReason reason = body.getRemovalReason();
            if (reason == null || reason == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                note(body, true);
            }
        }
    }

    /** The world closes with its chunks still loaded, so no body leaves: each one with a line and still in the world is written where it is. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        refresh(event.getServer());
    }

    /** Writes every line whose body is loaded at its body's very place. */
    public static void refresh(MinecraftServer server) {
        AwayLedger.bodies(server).away().values().forEach(bodies -> bodies.forEach((body, spot) -> {
            ServerLevel level = server.getLevel(spot.at().dimension());
            Entity there = level == null ? null : level.getEntity(body);
            if (there instanceof BodyHost host) {
                note(host, true);
            } else if (there instanceof HelperDrone drone) {
                note(drone, true);
            }
        }));
    }

    /**
     * A player back: their outboxes and rows go to where their bodies are now. Ahead of every other login listener, and of the outbox's look
     * ({@link Outboxes}, on the server's tick), so nothing reads the old places. Their player file goes to the disk before the lines leave
     * the ledger, so a crash between never loses a place (a line read twice changes nothing), and the ledger goes to the disk without them right
     * after: left there, a line would be older than the file as soon as the body moves on under the same link number, and after a crash it
     * would take the records back to where the body no longer is.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null) {
            back(player);
        }
    }

    private static void back(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        LinkState state = Links.state(player);
        LinkState after = state;
        BodiesAway was = AwayLedger.bodies(server);
        Map<UUID, Spot> lines = was.of(player.getUUID());
        if (lines.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Spot> line : lines.entrySet()) {
            after = placed(after, line.getKey(), line.getValue());
        }
        if (after != state) {
            player.setData(ModAttachments.LINK, after);
            Links.saveNow(player);
        }
        AwayLedger.setBodies(server, was.without(player.getUUID()));
        Links.saveLevelDataNow(server.overworld());
    }

    /** The lines in plain words, for {@code debug ledger}. */
    public static String describe(Map<UUID, Spot> lines) {
        return lines.isEmpty() ? "none" : String.join("; ", lines.entrySet().stream()
                .map(line -> String.format(java.util.Locale.ROOT, "%s (link number %d) %s %.1f %.1f %.1f in %s", line.getKey(), line.getValue().epoch(),
                        line.getValue().gone() ? "destroyed at" : "at",
                        line.getValue().at().position().x, line.getValue().at().position().y, line.getValue().at().position().z,
                        line.getValue().at().dimension().location())).sorted().toList());
    }
}
