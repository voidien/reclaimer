package com.voidreclaimer.space.hold;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyBoxes;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;

/**
 * Bodies held in a ship's frame: moved by us among the ship's blocks in the ship's own coordinates (see {@link FrameSweep}), and placed in
 * the world through the ship's pose, so neither vanilla's nor Sable's collision of the world-upright box touches them. A held body is set
 * where it goes with {@code setPos}, never {@code move}, and anything else that moves it comes through {@link #move}.
 *
 * <p>The spike (2026-11-05): nothing holds a body in play yet. Only tests call {@link #hold}, so every hook is one field read. The
 * diagnostics on {@link Hold} are what the spike measures.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Holds {
    /** Vanilla's friction on the ground, slipperiness 0.6 times air's 0.91, across up while a held body stands. */
    public static final double GROUND_FRICTION = 0.6 * 0.91;
    /** Each level's held entities, read on its own thread. */
    private static final Map<LevelAccessor, Set<Entity>> HELD = new ConcurrentHashMap<>();
    /** Nanoseconds a held body's tick took: the last ones, for the spike's cost. */
    private static final int SAMPLES = 4096;
    private static final long[] COST = new long[SAMPLES];
    private static int costNext;
    private static long costCount;
    /**
     * Times a parked big body's boxes were built on the server ({@link #bigBody}; kept ones given back are not counted, {@link KeptBoxes})
     * since {@link #resetCost}: for the bench (known issue L45).
     */
    private static long bigBodyBuilds;
    /** Times a parked big body's sweep was answered at rest on the server ({@link RestSweep}) since {@link #resetCost}: for the bench. */
    private static long restAnswers;

    private Holds() {}

    @Nullable
    public static Hold of(Entity entity) {
        return ((HeldEntity) entity).void_reclaimer$hold();
    }

    public static boolean isHeld(Entity entity) {
        return of(entity) != null;
    }

    /**
     * How many moves a held player took since the last ask, and starts counting again: one a tick from its client ({@link #acceptMove}), or
     * from the server's own walk of a test's player. -1 when it isn't held. The G-force meter reads a held player's speed only across ticks
     * that took one each.
     */
    public static int takeMoves(Entity entity) {
        Hold hold = of(entity);
        if (hold == null) {
            return -1;
        }
        int moves = hold.moves;
        hold.moves = 0;
        return moves;
    }

    /** A held entity's up in the world, a unit vector by its ship's pose this tick; null when it isn't held or its ship isn't here. */
    public static Vec3 worldUp(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        org.joml.Vector3d up = pose.orientation().transform(com.voidreclaimer.ship.Ships.unit(hold.up));
        return new Vec3(up.x, up.y, up.z);
    }

    /**
     * Where a parked big body points in the world, by its ship's pose this tick: the turn its boxes stand by in the frame
     * ({@link BigBoxes#turn}) carried out by the ship's own, as the heading a flying body has. Null for anything not parked, or whose
     * ship isn't here. What draws it and what collides with it ask this, so both see it where it stands on a ship that turns.
     */
    @Nullable
    public static com.voidreclaimer.body.BodyHeading parkedHeading(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null || !hold.big() ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        return com.voidreclaimer.body.BodyHeading.of(new org.joml.Quaterniond(pose.orientation()).mul(BigBoxes.turn(FrameLook.basis(hold.up), hold.yaw)),
                entity.getYRot());
    }

    /** Holds {@code entity} in {@code ship}'s frame with {@code up} as up there, pulled toward the surface by {@code pull}. */
    public static Hold hold(Entity entity, SubLevel ship, Direction up, double pull) {
        return hold(entity, ship, up, pull, HoldRule.axis(up));
    }

    /** Holds {@code entity} as {@link #hold(Entity, SubLevel, Direction, double)} does, with {@code exact} its up exactly ({@link Hold#exactUp}). */
    public static Hold hold(Entity entity, SubLevel ship, Direction up, double pull, Vec3 exact) {
        return hold(entity, ship.getUniqueId(), ship.logicalPose(), up, pull, exact, false);
    }

    /**
     * Holds a big body parked in {@code ship}'s frame (plan step 6.1b): flat on the face {@code up}, pointing the way it points now laid
     * onto that face ({@link Hold#yaw}), moved by its several hit boxes ({@link BigBoxes#stand}) and never walking. A body with no hit
     * boxes of its own is held as {@link #hold(Entity, SubLevel, Direction, double)} holds it.
     */
    public static Hold holdParked(Entity entity, SubLevel ship, Direction up, double pull) {
        return hold(entity, ship.getUniqueId(), ship.logicalPose(), up, pull, HoldRule.axis(up), true);
    }

    /**
     * Holds {@code entity} in the world's own frame ({@link #WORLD}, plan step 3.3) with {@code up} as up, pulled toward the surface by
     * {@code pull}, and {@code exact} its up exactly: among the world's blocks, standing along any of their faces.
     */
    public static Hold holdInWorld(Entity entity, Direction up, double pull, Vec3 exact) {
        return hold(entity, WORLD, WORLD_POSE, up, pull, exact, false);
    }

    private static Hold hold(Entity entity, UUID frame, Pose3dc pose, Direction up, double pull, Vec3 exact, boolean parked) {
        return hold(entity, frame, pose, up, pull, exact, parked, Float.NaN);
    }

    /** {@code yaw}: the yaw in the frame it parks at, or NaN for the way it points now ({@link #parkedYaw}). */
    private static Hold hold(Entity entity, UUID frame, Pose3dc pose, Direction up, double pull, Vec3 exact, boolean parked, float yaw) {
        return hold(entity, frame, pose, up, pull, exact, parked, yaw, null);
    }

    /** {@code velocity}: its speed in the frame, in the frame's coordinates, or null for the one it brings ({@link #relativeSpeed}). */
    private static Hold hold(Entity entity, UUID frame, Pose3dc pose, Direction up, double pull, Vec3 exact, boolean parked, float yaw,
            @Nullable Vec3 velocity) {
        Hold hold = new Hold(frame, up, pull, pose.transformPositionInverse(entity.position()));
        hold.yaw = !parked ? Float.NaN : Float.isNaN(yaw) ? parkedYaw(entity, pose, up) : yaw;
        hold.exactUp = HoldRule.unitOr(exact, up);
        hold.velocity = velocity != null ? velocity : relativeSpeed(entity, frame, pose);
        // A player's speed is its client's to tell, in its first claim (acceptMove). Taken again on the frame it left under two seconds
        // ago, it brings in what that hold brought and what changed since, not the speed its last field gave it, which pulled the deck as
        // hard (BroughtIn).
        hold.earlier = BroughtIn.earlier(entity, frame);
        if (entity instanceof net.minecraft.world.entity.player.Player) {
            hold.brought = null;
            hold.enteredDown = -1.0;
        } else {
            hold.brought = hold.earlier == null ? hold.velocity : hold.earlier.brought(hold.velocity);
            hold.enteredDown = Math.max(0.0, Math.min(-hold.brought.dot(fieldUp(hold)), -hold.velocity.dot(fieldUp(hold))));
        }
        // The speed it has now is the one just taken into the frame, not a knock to add again.
        hold.writtenSpeed = entity.getDeltaMovement();
        ((HeldEntity) entity).void_reclaimer$setHold(hold);
        HELD.computeIfAbsent(entity.level(), key -> ConcurrentHashMap.newKeySet()).add(entity);
        // A body the server moved itself just now (a teleport, a pull-back, a wake's stand, a park) is where the server put it: its client
        // takes this word's feet and speed (ServerPlaced).
        boolean placed = placedByServer(entity);
        started(entity, hold, placed, false);
        sync(entity, hold, true, true, placed);
        return hold;
    }

    /** Notes when {@code hold} began and whether its word went out {@code placed}, for {@code debug held} alone ({@link Hold#started}). */
    private static void started(Entity entity, Hold hold, boolean placed, boolean resumed) {
        hold.started(entity.level().getGameTime(), entity.level().isClientSide() || entity.getServer() == null ? ServerPlaced.NEVER
                : entity.getServer().getTickCount(), placed, resumed);
    }

    /**
     * The yaw a big body parks at on the face {@code up} of a frame: the way it points now, laid onto that face ({@link BigBoxes#yaw});
     * NaN for anything with no hit boxes of its own, which is held as one box.
     */
    private static float parkedYaw(Entity entity, Pose3dc pose, Direction up) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player || entity instanceof com.voidreclaimer.link.BodyHost)) {
            return Float.NaN;
        }
        LivingEntity body = (LivingEntity) entity;
        com.voidreclaimer.body.BodyView view = com.voidreclaimer.body.Bodies.view(body);
        com.voidreclaimer.body.BodyData data = view.data();
        // A walker's boxes are extra: it never parks (Colossus PR 3a, n1119m-colossus-decks).
        if (BodyBoxes.kind(view.chassis()) != BodyBoxes.Kind.BOXES
                || BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), Vec3.ZERO, 0.0f, 0.0f, 1.0).isEmpty()) {
            return Float.NaN;
        }
        // A body is built looking along -Z (BodyHeading.rotation).
        org.joml.Vector3d ahead = com.voidreclaimer.body.BodyTurning.of(body).rotation().transform(new org.joml.Vector3d(0.0, 0.0, -1.0));
        return BigBoxes.yaw(FrameLook.basis(up), pose.transformNormalInverse(new Vec3(ahead.x, ahead.y, ahead.z)));
    }

    /**
     * A parked big body's hit boxes where it stands in its frame ({@link BigBoxes#stand}): flat on its face's axis, whatever the field's
     * exact up (the owner's {@code big-tilt}). Null for a hold of one box. A body whose boxes are gone since it was taken (its sections
     * taken off, another body put on) is parked no longer: the server takes its yaw away and says so in a whole word, so both sides go
     * back to the rules of one box together, walking and all; a client that sees it first moves it as one box until that word comes.
     */
    @Nullable
    private static List<BodyBoxes.Box> bigBody(Entity entity, Hold hold) {
        if (!hold.big() || !(entity instanceof LivingEntity body)) {
            return null;
        }
        com.voidreclaimer.body.BodyView view = com.voidreclaimer.body.Bodies.view(body);
        com.voidreclaimer.body.BodyData data = view.data();
        // Built again only where something they are built from changed: the same boxes otherwise (KeptBoxes). A test's twin builds them
        // every time, as every hold did before.
        java.util.function.Predicate<String> fitted = socket -> !data.section(socket).isEmpty();
        FrameLook.Basis basis = FrameLook.basis(hold.up);
        double scale = view.stats().scale();
        List<BodyBoxes.Box> boxes = hold.neverRests ? BigBoxes.stand(view.chassis(), fitted, basis, hold.feet, hold.yaw, scale)
                : hold.boxes.stand(view.chassis(), fitted, basis, hold.feet, hold.yaw, scale);
        if (!entity.level().isClientSide() && (hold.neverRests || hold.boxes.built())) {
            bigBodyBuilds++;
        }
        // A walker with extra boxes parked from an old save (a datapack walker that was all boxes before) is let go as one whose boxes are gone.
        if (!boxes.isEmpty() && BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.BOXES) {
            return boxes;
        }
        if (!entity.level().isClientSide()) {
            hold.yaw = Float.NaN;
            sync(entity, hold, true);
        }
        return null;
    }

    /** The body's boxes for a push or a probe: a parked big body's own ({@link #bigBody}), or its one box standing along {@code up}. */
    private static List<BodyBoxes.Box> boxes(Entity entity, Hold hold, Vec3 up) {
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        return big != null ? big : List.of(TurnedSweep.bodyBox(up, hold.feet, entity.getBbWidth(), entity.getBbHeight()));
    }

    /** The bounds of all of {@code boxes}, which is not empty. */
    private static AABB bounds(List<BodyBoxes.Box> boxes) {
        AABB all = boxes.get(0).bounds();
        for (int at = 1; at < boxes.size(); at++) {
            all = all.minmax(boxes.get(at).bounds());
        }
        return all;
    }

    /**
     * {@code entity}'s speed relative to the part of {@code ship} where it is, in the ship's coordinates. A body that flew the tick before
     * brings the speed it asked for, before vanilla's collision bent its approach into a shove along what it met
     * ({@link com.voidreclaimer.flight.ThrusterFlight#askedSpeed}): the frame's own sweep and grip take it from there, so a straight landing
     * on a tilted deck stops where it lands, and a sideways one slides as it would on the ground.
     */
    private static Vec3 relativeSpeed(Entity entity, UUID frame, Pose3dc pose) {
        SubLevel ship = WORLD.equals(frame) ? null : ship(entity.level(), frame);
        Vec3 shipSpeed = ship == null ? Vec3.ZERO : com.voidreclaimer.body.ShipMotion.speedAt(entity.level(), ship, entity.position());
        Vec3 asked = com.voidreclaimer.flight.ThrusterFlight.askedSpeed(entity);
        return pose.transformNormalInverse((asked != null ? asked : entity.getDeltaMovement()).subtract(shipSpeed));
    }

    /** Every this many ticks a held body's state goes to the players who see it again, to correct their copy. */
    private static final int SYNC_TICKS = 4;
    /**
     * How far, in blocks per tick squared, the pull in a frame that stays may move from the one a held player's own client was last told
     * before it is told again (a hundredth of a normal pull): a generator's strength set, or a spinning ship's pull along its spoke.
     */
    static final double PULL_TOLD_STEP = com.voidreclaimer.space.GravityField.NORMAL / 100.0;

    /**
     * Tells the players who see {@code entity} where it is in its frame, or that it was let go; and, with {@code self}, a held player its
     * own frame too. A player moves itself in its frame, so it is told only when its hold starts, changes or ends, or when the server takes
     * its move short ({@link #acceptMove}).
     */
    private static void sync(Entity entity, @Nullable Hold hold, boolean self) {
        sync(entity, hold, self, true);
    }

    private static void sync(Entity entity, @Nullable Hold hold, boolean self, boolean lift) {
        sync(entity, hold, self, lift, false);
    }

    /** {@code placed}: the word starts a hold the server placed itself ({@link ServerPlaced}), marked so for the body's own client. */
    private static void sync(Entity entity, @Nullable Hold hold, boolean self, boolean lift, boolean placed) {
        if (entity.level().isClientSide()) {
            return;
        }
        var payload = hold == null ? com.voidreclaimer.network.HeldStatePayload.letGo(entity.getId(), lift)
                : placed ? payload(entity, hold).placedByServer() : payload(entity, hold);
        if (self && hold != null) {
            hold.toldPull = hold.pull;
        }
        if (self) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
        } else {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
        }
    }

    /** How many ticks after the server moved a body itself a hold it starts there is still its placing ({@link ServerPlaced#TICKS}). */
    public static final int SERVER_PLACED_TICKS = ServerPlaced.TICKS;

    /**
     * The server moved {@code entity} itself this tick: a hold it starts on it within {@link ServerPlaced#TICKS} is one it placed
     * ({@link #placedByServer}). Called for every position the server tells a player it is at ({@code mixin/ServerMovedPlayerMixin}: a
     * teleport on purpose, a park in another's place, vanilla pulling a move back, a jump's or a portal's move) and for a wake's stand
     * ({@link #standOn}), which may move the body without one. Only a player's own client reads the mark. Server only; a client's call
     * does nothing.
     */
    public static void serverMoved(Entity entity) {
        if (!entity.level().isClientSide() && entity.getServer() != null) {
            ((HeldEntity) entity).void_reclaimer$setServerMoved(entity.getServer().getTickCount());
        }
    }

    /**
     * Whether a hold the server starts on {@code entity} now is one it placed itself ({@link #serverMoved}); false on a client. Counted in
     * the server's own ticks, not the level's game time, which stands still under {@code /tick freeze} while players go on ticking.
     */
    public static boolean placedByServer(Entity entity) {
        return !entity.level().isClientSide() && entity.getServer() != null
                && ServerPlaced.within(((HeldEntity) entity).void_reclaimer$serverMoved(), entity.getServer().getTickCount());
    }

    /**
     * A respawned player is where the server put it. Its position packet ({@code PlayerList.respawn}) goes out while its connection still
     * names the body that died, so {@code ServerMovedPlayerMixin} marks that one: the new body is marked here, in the same tick.
     */
    @SubscribeEvent
    static void onRespawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
        serverMoved(event.getEntity());
    }

    private static com.voidreclaimer.network.HeldStatePayload payload(Entity entity, Hold hold) {
        return com.voidreclaimer.network.HeldStatePayload.held(entity.getId(), hold.ship, hold.up, hold.pull, hold.feet, hold.velocity, hold.grounded,
                hold.exactUp, hold.boots, hold.spin, hold.yaw);
    }

    /**
     * Tells everyone who sees {@code entity}, and itself, what holds it now ({@link Hold#boots}, {@link Hold#spin}), how hard, and nothing else: a
     * player keeps its own place and speed in its frame, which a whole word would set back to the server's.
     */
    private static void syncMark(Entity entity, Hold hold) {
        if (!entity.level().isClientSide()) {
            hold.toldPull = hold.pull;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload(entity, hold).onlyMark());
        }
    }

    /** A player starts seeing a held body: it is told the body's frame at once. */
    @SubscribeEvent
    static void onStartTracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) {
        Hold hold = of(event.getTarget());
        if (hold != null && event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload(event.getTarget(), hold));
        }
    }

    /** The server's word on the local player's hold that was heard before its ship was here ({@link PendingHold}); the client thread's own. */
    private static final PendingHold PENDING = new PendingHold();

    /** The local player's waiting hold word as a line (photo facts): the client thread's own, read there. */
    public static String pendingLine() {
        return PENDING.line();
    }

    /** Each client tick: takes up the local player's hold again once the ship the server holds it on has arrived. */
    private static void retryPending(Level level) {
        var word = PENDING.tick(ship -> pose(level, ship) != null);
        if (word != null && level.getEntity(word.entity()) instanceof net.minecraft.world.entity.player.Player player && player.isLocalPlayer()) {
            applySync(level, word);
        }
    }

    /**
     * On a client: the server's word on a held body. Its copy of the hold is set or cleared. The client's own player hears only of its
     * frame starting, changing or ending, and of a move the server took short, and moves itself in between. Let go, it is lifted clear of
     * the ship here, as the server lifts others, unless it went over to another frame; taken into a frame, it keeps the speed it has here,
     * relative to the ship, and its place as this client has it.
     */
    public static void applySync(Level level, com.voidreclaimer.network.HeldStatePayload payload) {
        Entity entity = level.getEntity(payload.entity());
        if (entity != null) {
            applySync(level, entity, payload);
        }
    }

    /**
     * {@link #applySync(Level, com.voidreclaimer.network.HeldStatePayload)} for {@code entity}, the body the word names. A seam for
     * {@code gametest.HeldClientSyncGameTests}, which hands it a body that answers {@code isLocalPlayer} and is in no level's list.
     */
    public static void applySync(Level level, Entity entity, com.voidreclaimer.network.HeldStatePayload payload) {
        applySync(level, entity, payload, entity instanceof net.minecraft.world.entity.player.Player player && player.isLocalPlayer());
    }

    /**
     * For a GameTest: {@code payload}, a marks-only word the server sent a test's player (which has no client), heard as that player's own
     * client hears it, by its server copy of the hold, which stands in for the client's ({@code ReheldCrewLookGameTests}). Only a
     * marks-only word: a whole one would touch the client's waiting word ({@link #PENDING}).
     */
    public static void hearAsOwn(net.minecraft.server.level.ServerPlayer player, com.voidreclaimer.network.HeldStatePayload payload) {
        if (!payload.markOnly() || payload.entity() != player.getId()) {
            throw new IllegalArgumentException("only a marks-only word on this player is heard so: " + payload);
        }
        applySync(player.level(), player, payload, true);
    }

    private static void applySync(Level level, Entity entity, com.voidreclaimer.network.HeldStatePayload payload, boolean own) {
        Hold hold = of(entity);
        boolean riding = entity.isPassenger();
        if (own && !payload.markOnly()) {
            // Word of a hold whose ship isn't here yet is kept below; a newer whole word, or the hold's end, replaces it, taking up the
            // kept word's crossing look if it is for the same ship (CrewLook).
            payload = PENDING.replaceWith(payload);
        }
        if (!payload.held()) {
            if (hold != null && own) {
                release(entity, payload.lift());
            } else if (hold != null) {
                ((HeldEntity) entity).void_reclaimer$setHold(null);
                Set<Entity> held = HELD.get(level);
                if (held != null) {
                    held.remove(entity);
                }
            }
            return;
        }
        Pose3dc pose = pose(level, payload.ship());
        boolean sameFrame = hold != null && hold.ship.equals(payload.ship()) && hold.up == payload.up();
        if (own && pose == null && !payload.markOnly()) {
            // Its ship hasn't reached this client (a login): the client's own tick drops the hold for want of a pose, and the server won't say
            // again, so the word waits here for the ship ({@link #retryPending}).
            PENDING.offer(payload);
        }
        if (payload.markOnly()) {
            // What holds it changed, its frame didn't: a word about a frame this client doesn't have it in came late, and the next whole one says.
            if (sameFrame) {
                hold.boots = payload.boots();
                hold.spin = payload.spin();
                hold.pull = payload.pull();
                // Which boxes it moves by is the server's to say, in any word: one side on other boxes has every move sent back.
                hold.yaw = payload.yaw();
                if (own) {
                    CrewLook.hear(hold, payload.lookFrom(), riding);
                }
            }
            if (own && level.isClientSide() && payload.lookFrom() != null) {
                // A crossing's look for a hold whose word waits for its ship (its hold here, if any, is dropped at its next tick for want
                // of the ship's pose): it is taken up with that word.
                PENDING.addLookFrom(payload.ship(), payload.lookFrom());
            }
            return;
        }
        if (!sameFrame) {
            Hold before = hold;
            hold = new Hold(payload.ship(), payload.up(), payload.pull(), payload.feet());
            keepLook(before, hold, entity.tickCount);
            hold.yaw = payload.yaw();
            hold.writtenSpeed = entity.getDeltaMovement();
            ((HeldEntity) entity).void_reclaimer$setHold(hold);
            HELD.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(entity);
            hold.boots = payload.boots();
            hold.spin = payload.spin();
            // A body the server placed here (its word says so: a wake, a park, a teleport; or a scene's teleport heard with it) takes the
            // server's feet and speed in the frame, below: its own place read through this client's copy of the ship, which lags the
            // server's, is ticks of the ship's travel off (off the deck of a fast one: `scene orbit aboard`, 2026-12-01). One that landed
            // by its own flight is where it sees itself.
            if (own && pose != null && ServerPlaced.ownPlace(payload.placed(), com.voidreclaimer.flight.ThrusterFlight.movedByServer(entity))) {
                hold.pull = payload.pull();
                hold.exactUp = HoldRule.unitOr(payload.exactUp(), hold.up);
                hold.feet = pose.transformPositionInverse(entity.position());
                // One who got up from a seat aboard since the last tick is at rest on the deck: vanilla zeroed its speed in the world.
                hold.velocity = entity instanceof net.minecraft.world.entity.player.Player up && com.voidreclaimer.flight.ShipFrame.justUp(up, hold.ship) ? Vec3.ZERO
                        : relativeSpeed(entity, hold.ship, pose);
                hold.grounded = payload.grounded();
                CrewLook.hear(hold, payload.lookFrom(), riding);
                return;
            }
        }
        hold.boots = payload.boots();
        hold.spin = payload.spin();
        hold.pull = payload.pull();
        hold.exactUp = HoldRule.unitOr(payload.exactUp(), hold.up);
        hold.feet = payload.feet();
        hold.velocity = payload.velocity();
        hold.grounded = payload.grounded();
        hold.yaw = payload.yaw();
        if (own) {
            CrewLook.hear(hold, payload.lookFrom(), riding);
        }
    }

    /**
     * Each client tick: every held body the client doesn't move itself goes on along its frame at the speed the server last gave, among
     * the ship's blocks as the client has them, and is placed by the client's copy of the ship's pose. The server corrects it every few
     * ticks.
     */
    public static void placeOnClient(Level level) {
        retryPending(level);
        for (Entity entity : held(level)) {
            Hold hold = of(entity);
            if (hold == null || entity.isRemoved() || entity instanceof net.minecraft.world.entity.player.Player player && player.isLocalPlayer()) {
                continue;
            }
            Pose3dc pose = pose(level, hold.ship);
            if (pose == null) {
                continue;
            }
            // A tick of the frame's pull along its down, as the server adds: a body at rest stays on its deck, a falling one goes on falling.
            Vec3 down = moveUp(hold).scale(-hold.pull);
            boolean world = isWorld(hold.ship);
            if (world) {
                // One on a ship's deck rides the client's copy of it, as the server has it ride the server's (the reviewer's finding: else it
                // stood still between corrections and jumped at each).
                rideDeck(entity, hold, false);
            }
            hold.velocity = sweep(entity, hold, hold.velocity.add(down), 0.0, true);
            if (world) {
                noteDeck(entity, hold, false);
            }
            place(entity, pose, hold, false);
        }
    }

    /**
     * How to turn a held body this frame ({@link HoldRule#drawnTilt}), by the pose the ship is drawn with, which can lag its latest: along
     * the up its box stands along ({@link #boxUp}), so one leaning off its face's axis is drawn leaning.
     */
    @Nullable
    public static org.joml.Quaterniond drawnTurn(Entity entity, dev.ryanhcode.sable.companion.math.Pose3dc drawn, float partial) {
        Hold hold = of(entity);
        return hold == null ? null : HoldRule.drawnTilt(drawn.orientation(), drawnUp(entity, hold, partial));
    }

    /** The most a body is lifted to get its world-upright box clear of the ship when it is let go. */
    public static final double MOST_LIFT = 1.5;
    private static final double LIFT_STEP = 0.02;
    /**
     * How much further a body lifted clear is lifted, where nothing of the ship is in the way: the first step that clears leaves its box up
     * to {@link #LIFT_STEP} from the deck (0.015 blocks for a pig on a deck at 30°), and that near a moving deck Sable's contact pushed it
     * up 0.08 blocks and stood it on the deck in some runs and not in others with the game's state the same to the last digit, only in a
     * tick that took longer ({@code aStandingBodyLetGoIsLiftedClearNotKicked}, 2026-11-27).
     */
    private static final double LIFT_GAP = 0.1;

    /**
     * Lets {@code entity} go, keeping its real speed in the world: the frame's motion and its own. A body standing on a turned deck has its
     * world-upright box in the deck, which vanilla and Sable would kick it out of, so it is first lifted along its up until that box is clear.
     */
    public static void release(Entity entity) {
        release(entity, true);
    }

    private static void release(Entity entity, boolean liftClear) {
        Hold hold = of(entity);
        if (hold == null) {
            // A body waiting for its ship is let go too: it stops waiting.
            forgetSaved(entity);
            return;
        }
        Pose3dc pose = liftClear ? pose(entity.level(), hold.ship) : null;
        if (pose != null) {
            liftClear(entity, hold, pose);
        }
        com.voidreclaimer.body.BodyHeading parked = parkedHeading(entity);
        // What it brought in is kept a moment, for a hold on the same frame that takes it again (BroughtIn).
        BroughtIn.ended(entity, hold);
        ((HeldEntity) entity).void_reclaimer$setHold(null);
        if (parked != null && entity instanceof net.minecraft.world.entity.player.Player player) {
            com.voidreclaimer.body.BodyTurning.resume(player, parked);
        }
        // Its box was turned with the frame: it is world-upright again from here.
        entity.setPos(entity.getX(), entity.getY(), entity.getZ());
        Set<Entity> held = HELD.get(entity.level());
        if (held != null) {
            held.remove(entity);
        }
        entity.setDeltaMovement(hold.worldSpeed);
        // Its client's next move packets were placed by its lagging copy of the pose: a few ticks' grace from "too quick" (ReleaseGrace).
        if (!entity.level().isClientSide() && entity.getServer() != null) {
            // Only what the frame carried its feet by, never the walk its client claimed in it (a deck's carry for the world's own frame).
            Vec3 carry = !isWorld(hold.ship) ? hold.frameCarry : hold.deck != null ? hold.deckCarry : hold.inherited;
            ((HeldEntity) entity).void_reclaimer$setReleased(new ReleaseGrace.Mark(entity.getServer().getTickCount(), carry));
        }
        // A player with its thrusters off drifts on at that speed (its own part capped at a walk) instead of drag stopping it. Not one
        // going over to another frame, parked in another's place or teleported: it isn't leaving a deck.
        if (liftClear) {
            Drift.start(entity, hold.ship, !isWorld(hold.ship) ? null : hold.deck != null ? hold.deckCarry : hold.inherited);
        } else {
            Drift.stop(entity);
        }
        forgetSaved(entity);
        sync(entity, null, true, liftClear);
    }

    /**
     * Whether a move packet from {@code player}, {@code gap} off where vanilla measures it, is spared vanilla's "moved too quickly" check as
     * one its client placed by its lagging pose just before the server let it go, or just before Sable stopped carrying it on a ship
     * ({@link ReleaseGrace}, {@link ShipLeave}); sparing one uses that grace up after this tick. Server only.
     */
    public static boolean inReleaseGrace(net.minecraft.server.level.ServerPlayer player, Vec3 gap) {
        HeldEntity held = (HeldEntity) player;
        ReleaseGrace.Mark mark = held.void_reclaimer$released();
        long now = player.server.getTickCount();
        double slack = com.voidreclaimer.Config.HOLD_LET_GO_SLACK.get();
        boolean spared = ReleaseGrace.allows(mark, now, gap, slack);
        // The same grace just after Sable stopped carrying the player on a ship (ShipLeave), whose pose it was placed by on each side.
        ReleaseGrace.Mark left = ShipLeave.mark(player);
        boolean leftSpared = !spared && ReleaseGrace.allows(left, now, gap, slack);
        // A play-test recording's grace line, one a packet, read before the mark is used up; it changes nothing. It is the grace that
        // spared the packet, else the later of the two marks.
        boolean byLetGo = spared || !leftSpared && (left == null || mark != null && mark.at() >= left.at());
        ReleaseGrace.Mark said = byLetGo ? mark : left;
        if (said != null) {
            com.voidreclaimer.debug.PlaytestRecorder.grace(player, said, now, gap, slack, spared || leftSpared, byLetGo ? "let_go" : "ship_leave");
        }
        if (spared) {
            // Used up: the packets of this tick are spared, a later tick's are checked as before.
            held.void_reclaimer$setReleased(ReleaseGrace.spent(mark, now));
            return true;
        }
        if (leftSpared) {
            ShipLeave.spend(player, now);
        }
        return leftSpared;
    }

    /** Server ticks since the server last let {@code player} go ({@link ReleaseGrace.Mark}), or -1 when it has not since login: a readout's, read only. */
    public static long ticksSinceLetGo(net.minecraft.server.level.ServerPlayer player) {
        ReleaseGrace.Mark mark = ((HeldEntity) player).void_reclaimer$released();
        return mark == null ? -1L : Math.max(0L, player.server.getTickCount() - mark.at());
    }

    /** Sets the world speed, in blocks a tick, the frame carries a held body at until its next placing: a test's carry. */
    public static void carry(Entity entity, Vec3 worldSpeed) {
        Hold hold = of(entity);
        if (hold != null) {
            hold.worldSpeed = worldSpeed;
            hold.frameCarry = worldSpeed;
        }
    }

    /** Walks a held body across up at {@code localWalk} blocks a tick, in the ship's coordinates, until set to zero: a test's walk. */
    public static void walk(Entity entity, Vec3 localWalk) {
        Hold hold = of(entity);
        if (hold != null) {
            hold.walk = localWalk;
        }
    }

    /**
     * Lifts {@code entity} along its frame's up, a little at a time, until the boxes it will have once let go ({@link #letGoBoxes}) meet
     * none of the ship's blocks, then a real gap more where there is room. A small body's world-upright box is in a turned deck, so it is
     * lifted. A parked big body has that box too, which vanilla's move and Sable's collision go by, and its own boxes, let go as they stood
     * resting on the deck within a hair: it is lifted until both are clear and given the gap even when it needs no lift. The lift went by
     * the upright box alone before (known issue L44), which stood a fin's depth above the deck for a body with a fin under it, so a big body was let go
     * touching a deck that could move into it on the next tick. The ship's blocks are gathered once, over the whole of the lift.
     */
    private static void liftClear(Entity entity, Hold hold, Pose3dc pose) {
        Vec3 at = lifted(entity, hold, pose, MOST_LIFT);
        if (at != null) {
            entity.setPos(at.x, at.y, at.z);
        }
    }

    /**
     * Where {@code entity}, held in a ship's frame, would stand once let go ({@link #liftClear}): lifted along its frame's up until the
     * boxes it will have meet none of the ship's blocks, with the gap on top; where it stands now when it needs no lift, cannot be cleared
     * within its body's height and the gap (more than {@link #MOST_LIFT}, so one held on a hull's underside clears it too), is held in no
     * frame or the world's, or its ship is not here. Read only: a portal crossing sets its held crew
     * down by it ({@code earth/ShipPortalTravel}), so one held on a wall or a deck's underside lands with its upright box clear of the
     * arrived hull (known issue held-crew-off-the-deck-crosses-into-the-hull).
     */
    public static Vec3 clearSpot(Entity entity) {
        Hold hold = of(entity);
        if (hold == null || isWorld(hold.ship)) {
            return entity.position();
        }
        Pose3dc pose = pose(entity.level(), hold.ship);
        // Its own bound, not a let-go's: a body held on a hull's underside has its upright box a whole body's height in the hull, more than
        // MOST_LIFT, and a place to set it down by moves nothing (the review of held-crew-clear-spot).
        Vec3 at = pose == null ? null : lifted(entity, hold, pose, Math.max(MOST_LIFT, entity.getBbHeight() + LIFT_GAP));
        return at == null ? entity.position() : at;
    }

    /** The place {@link #liftClear} lifts {@code entity} to, lifting up to {@code most}, or null when it does not move it. */
    @Nullable
    private static Vec3 lifted(Entity entity, Hold hold, Pose3dc pose, double most) {
        Vec3 up = pose.transformNormal(boxUp(hold)).normalize();
        List<com.voidreclaimer.body.BodyBoxes.Box> boxes = letGoBoxes(entity, hold);
        List<com.voidreclaimer.body.BodyBoxes.Box> blocks = liftBlocks(entity.level(), hold, pose, boxes, up.scale(most + LIFT_GAP));
        Lift found = lift(boxes, blocks, up, boxes.size() > 1, most);
        return found.clear() && found.lift() + found.gap() > 0.0 ? entity.position().add(up.scale(found.lift() + found.gap())) : null;
    }

    /** How far a let-go lifts a body along its frame's up ({@link #lift}): to clear the ship's blocks, the gap on top, and whether it cleared them. */
    public record Lift(double lift, double gap, boolean clear) {}

    /**
     * The lift {@link #liftClear} gives {@code boxes} among {@code blocks}, along {@code up}, a step at a time up to {@link #MOST_LIFT}, and
     * the real gap on top where there is room: given after a lift, and to a big body ({@code big}) even with none. Not clear within
     * {@link #MOST_LIFT}: none at all, as before.
     */
    static Lift lift(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, List<com.voidreclaimer.body.BodyBoxes.Box> blocks, Vec3 up, boolean big) {
        return lift(boxes, blocks, up, big, MOST_LIFT);
    }

    /** {@link #lift(List, List, Vec3, boolean)}, a step at a time up to {@code most} rather than {@link #MOST_LIFT}. */
    static Lift lift(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, List<com.voidreclaimer.body.BodyBoxes.Box> blocks, Vec3 up, boolean big, double most) {
        return lift(boxes, blocks, up, big, most, LIFT_STEP);
    }

    /**
     * {@link #lift(List, List, Vec3, boolean, double)}, going {@code coarse} at a time to the first lift that clears, then back over the
     * stretch before it {@link #LIFT_STEP} at a time, so a long sweep (a 61-block body's whole height, {@link #setDownClear}) asks a few dozen lifts
     * rather than hundreds. With {@code coarse} a whole number of fine steps, it finds the lift stepping finely all the way would, but
     * where a gap between blocks narrower than {@code coarse} would clear sooner: that it steps over, to where the boxes are clear past it.
     * {@code coarse} of {@link #LIFT_STEP} or less steps finely all the way, as a let-go does.
     */
    static Lift lift(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, List<com.voidreclaimer.body.BodyBoxes.Box> blocks, Vec3 up, boolean big, double most,
                     double coarse) {
        AABB[] near = blockBounds(blocks);
        double from = 0.0;
        double to = most;
        if (coarse > LIFT_STEP) {
            double clear = Double.NaN;
            for (double lift = 0.0; Double.isNaN(clear) && lift < most + coarse; lift += coarse) {
                // The last coarse lift is the most itself, so a sweep that clears only near its end is not missed.
                double tried = Math.min(lift, most);
                if (!meets(moved(boxes, up.scale(tried)), blocks, near)) {
                    clear = tried;
                }
            }
            if (Double.isNaN(clear)) {
                return new Lift(0.0, 0.0, false);
            }
            from = Math.max(0.0, clear - coarse + LIFT_STEP);
            to = clear;
        }
        for (double lift = from; lift <= to; lift += LIFT_STEP) {
            if (!meets(moved(boxes, up.scale(lift)), blocks, near)) {
                return cleared(boxes, blocks, near, up, big, lift);
            }
        }
        // Coarse: the fine steps fell between the last that met and the coarse lift that cleared, which is clear.
        return coarse > LIFT_STEP ? cleared(boxes, blocks, near, up, big, to) : new Lift(0.0, 0.0, false);
    }

    /** {@code boxes} clear of {@code blocks} lifted {@code lift}, with the gap on top where there is room. */
    private static Lift cleared(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, List<com.voidreclaimer.body.BodyBoxes.Box> blocks, AABB[] near, Vec3 up,
                                boolean big, double lift) {
        // A hair's clearance is not clear: where there is room, a real gap, so the deck's contact cannot reach the boxes.
        double gap = (lift > 0.0 || big) && !meets(moved(boxes, up.scale(lift + LIFT_GAP)), blocks, near) ? LIFT_GAP : 0.0;
        return new Lift(lift, gap, true);
    }

    /** The lift letting {@code entity} go now would give it, by every box it will have ({@link #letGoBoxes}); null when not held. Read only. */
    @Nullable
    public static Lift letGo(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        Vec3 up = pose.transformNormal(boxUp(hold)).normalize();
        List<com.voidreclaimer.body.BodyBoxes.Box> boxes = letGoBoxes(entity, hold);
        return lift(boxes, liftBlocks(entity.level(), hold, pose, boxes, up.scale(MOST_LIFT + LIFT_GAP)), up, boxes.size() > 1);
    }

    /**
     * For {@code debug held letgo}, read only: what letting {@code entity} go now would do. The lift its real box alone would ask for, its
     * own boxes alone (a parked big body's), and both, which is what a let-go goes by, each with the gap it would get; moves nothing.
     */
    public static List<String> letGoLines(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        String name = entity.getName().getString();
        if (pose == null) {
            return List.of(name + ": not held, or its frame is not loaded: a let-go lifts nothing");
        }
        Vec3 up = pose.transformNormal(boxUp(hold)).normalize();
        List<com.voidreclaimer.body.BodyBoxes.Box> all = letGoBoxes(entity, hold);
        List<com.voidreclaimer.body.BodyBoxes.Box> blocks = liftBlocks(entity.level(), hold, pose, all, up.scale(MOST_LIFT + LIFT_GAP));
        boolean big = all.size() > 1;
        List<String> lines = new ArrayList<>();
        lines.add(String.format(java.util.Locale.ROOT, "%s, let go now: up (%.3f, %.3f, %.3f), its real box %.2f by %.2f%s, %d of the ship's blocks near",
                name, up.x, up.y, up.z, entity.getBbWidth(), entity.getBbHeight(), big ? " and " + (all.size() - 1) + " boxes of its own" : "", blocks.size()));
        lines.add(liftLine("its real box", lift(all.subList(all.size() - 1, all.size()), blocks, up, false)));
        if (big) {
            lines.add(liftLine("its own boxes", lift(all.subList(0, all.size() - 1), blocks, up, true)));
            lines.add(liftLine("both, as a let-go goes", lift(all, blocks, up, true)));
        }
        return lines;
    }

    private static String liftLine(String which, Lift lift) {
        return lift.clear()
                ? String.format(java.util.Locale.ROOT, "  %s: lift %.3f, gap %.3f, so %.3f along up", which, lift.lift(), lift.gap(), lift.lift() + lift.gap())
                : String.format(java.util.Locale.ROOT, "  %s: not clear within %.2f, so not lifted", which, MOST_LIFT);
    }

    /**
     * The boxes {@code entity} will have once let go, in the world: its world-upright box at its real size ({@code getBbWidth}), which vanilla's move
     * and Sable's collision go by (its own box is turned with its frame while held, plan step 2.5); and for a parked big body with boxes
     * of its own ({@link com.voidreclaimer.body.BodyBoxes.Kind#BOXES}), those too ({@link com.voidreclaimer.body.BodyBoxes#place}), at the
     * heading {@link #parkedHeading} gives back to it.
     */
    public static List<com.voidreclaimer.body.BodyBoxes.Box> letGoBoxes(Entity entity, Hold hold) {
        List<com.voidreclaimer.body.BodyBoxes.Box> boxes = new ArrayList<>();
        com.voidreclaimer.body.BodyHeading heading = hold.big() ? parkedHeading(entity) : null;
        if (heading != null && entity instanceof LivingEntity body) {
            com.voidreclaimer.body.BodyView view = com.voidreclaimer.body.Bodies.view(body);
            com.voidreclaimer.body.BodyData data = view.data();
            if (com.voidreclaimer.body.BodyBoxes.kind(view.chassis()) == com.voidreclaimer.body.BodyBoxes.Kind.BOXES) {
                boxes.addAll(com.voidreclaimer.body.BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), entity.position(),
                        heading.rotation(), view.stats().scale()));
            }
        }
        // Its real box, the size setPos builds it at: a body keeps a player's box whatever its scale, where getDimensions gives the scaled one.
        boxes.add(com.voidreclaimer.body.BodyBoxes.Box.of(net.minecraft.world.entity.EntityDimensions.fixed(entity.getBbWidth(), entity.getBbHeight())
                .makeBoundingBox(entity.position())));
        return boxes;
    }

    private static List<com.voidreclaimer.body.BodyBoxes.Box> moved(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, Vec3 by) {
        return boxes.stream().map(box -> box.moved(by)).toList();
    }

    /** The ship's blocks, each turned with the ship, that {@code boxes} could meet anywhere on their way along {@code sweep}. */
    /**
     * The blocks a let-go lifts a body held in {@code hold}'s frame clear of ({@link #lift}): its frame's own ({@link #shipBlocks}), and for
     * the world's frame the ships' near it too ({@link #shipParts(Level, AABB)}), as its hold meets them since {@code ship-meets-walker}: a
     * body held to the world's blocks standing on a hull's face is let go with its upright box out of that hull, not in it for Sable to kick
     * out (the owner's answer on {@code n1128o-ship-meets-walker}, a world-held body is met as one that isn't held). {@code sweep} is the
     * most the lift goes, from each of {@code boxes}.
     */
    private static List<com.voidreclaimer.body.BodyBoxes.Box> liftBlocks(Level level, Hold hold, Pose3dc pose, List<com.voidreclaimer.body.BodyBoxes.Box> boxes,
                                                                         Vec3 sweep) {
        List<com.voidreclaimer.body.BodyBoxes.Box> own = shipBlocks(level, pose, boxes, sweep);
        if (!isWorld(hold.ship)) {
            return own;
        }
        AABB reach = null;
        for (com.voidreclaimer.body.BodyBoxes.Box box : boxes) {
            for (Vec3 corner : com.voidreclaimer.body.BodyBoxes.corners(box)) {
                AABB swept = new AABB(corner, corner.add(sweep));
                reach = reach == null ? swept : reach.minmax(swept);
            }
        }
        List<com.voidreclaimer.body.BodyBoxes.Box> ships = reach == null ? List.of() : shipParts(level, reach);
        if (ships.isEmpty()) {
            return own;
        }
        List<com.voidreclaimer.body.BodyBoxes.Box> all = new ArrayList<>(own);
        all.addAll(ships);
        return all;
    }

    private static List<com.voidreclaimer.body.BodyBoxes.Box> shipBlocks(Level level, Pose3dc pose, List<com.voidreclaimer.body.BodyBoxes.Box> boxes, Vec3 sweep) {
        AABB plot = null;
        for (com.voidreclaimer.body.BodyBoxes.Box box : boxes) {
            for (Vec3 corner : com.voidreclaimer.body.BodyBoxes.corners(box)) {
                for (Vec3 at : new Vec3[] {corner, corner.add(sweep)}) {
                    Vec3 local = pose.transformPositionInverse(at);
                    AABB point = new AABB(local, local);
                    plot = plot == null ? point : plot.minmax(point);
                }
            }
        }
        if (plot == null) {
            return List.of();
        }
        return parts(level, plot).stream().map(part -> com.voidreclaimer.body.BoxCollision.onShip(pose, part)).toList();
    }

    /**
     * Whether any of {@code boxes} overlaps any of {@code blocks}, whose bounds in the world are {@code near} (in the same order,
     * {@link #blockBounds}). Touching is not overlapping: each box is taken a hair smaller. A pair whose bounds are clearly apart is passed
     * without the full test of turned boxes: most of a long hull's blocks are nowhere near a given box.
     */
    private static boolean meets(List<com.voidreclaimer.body.BodyBoxes.Box> boxes, List<com.voidreclaimer.body.BodyBoxes.Box> blocks, AABB[] near) {
        for (com.voidreclaimer.body.BodyBoxes.Box box : boxes) {
            com.voidreclaimer.body.BodyBoxes.Box shrunk = new com.voidreclaimer.body.BodyBoxes.Box(box.socket(), box.middle(),
                    new org.joml.Vector3d(box.half()).sub(1.0E-4, 1.0E-4, 1.0E-4).max(new org.joml.Vector3d()), box.turn());
            AABB reach = shrunk.bounds();
            for (int at = 0; at < near.length; at++) {
                if (!apart(reach, near[at]) && com.voidreclaimer.body.BodyBoxes.push(shrunk, blocks.get(at)).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The bounds in the world of each of {@code boxes}, in order: worked out once for all the lifts a sweep asks. */
    private static AABB[] blockBounds(List<com.voidreclaimer.body.BodyBoxes.Box> boxes) {
        AABB[] out = new AABB[boxes.size()];
        for (int at = 0; at < out.length; at++) {
            out[at] = boxes.get(at).bounds();
        }
        return out;
    }

    /** How far apart two bounds must be for {@link #meets} to pass them untested: well past rounding, so no pair that could meet is passed. */
    private static final double APART = 1.0E-3;

    private static boolean apart(AABB a, AABB b) {
        return a.maxX + APART < b.minX || b.maxX + APART < a.minX || a.maxY + APART < b.minY || b.maxY + APART < a.minY
                || a.maxZ + APART < b.minZ || b.maxZ + APART < a.minZ;
    }

    /** Sets a held body's speed relative to its ship, in the ship's coordinates: a test's push. */
    public static void push(Entity entity, Vec3 localVelocity) {
        Hold hold = of(entity);
        if (hold != null) {
            hold.velocity = localVelocity;
        }
    }

    /**
     * Whether the hold rule may take {@code entity}: a living thing other than a linked player's own body (a mirror, which stays where the
     * player left it) or a player who flies ({@link #walksInFrame}), or a loose item or XP orb; not tagged
     * {@code #void_reclaimer:never_held}, alive, not riding, sleeping or in a fluid, and not carried by another mod (a Hypertubes trip,
     * {@link com.voidreclaimer.api.CarriedEntities}).
     */
    static boolean eligible(Entity entity) {
        if (!holdable(entity) || com.voidreclaimer.api.CarriedEntities.isCarried(entity)) {
            return false;
        }
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity || entity instanceof net.minecraft.world.entity.ExperienceOrb) {
            return true;
        }
        if (entity instanceof com.voidreclaimer.link.BodyHost host && host.role() == com.voidreclaimer.link.HostRole.MIRROR) {
            return false;
        }
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            return !player.isSpectator() && !player.getAbilities().flying && !player.isSleeping() && walksInFrame(player);
        }
        return entity instanceof LivingEntity living && !living.isSleeping();
    }

    /** Not tagged {@code #void_reclaimer:never_held}, alive, and not riding or in a fluid: what every held thing must be. */
    private static boolean holdable(Entity entity) {
        return !entity.getType().is(com.voidreclaimer.registry.ModTags.NEVER_HELD) && entity.isAlive() && !entity.isPassenger() && !entity.isInWater()
                && !entity.isInLava();
    }

    /**
     * Whether a field would take this flying body with legs into its frame, its ship's or the world's, if it stopped flying (plan step 2.9): behind
     * config {@code gravity.holdBodies}, in deep space, by the same rule as {@link #decide}. A Mech engaged in such a field is no longer in
     * zero-G for its thrusters, so it drops back to walking when it lands along the field's pull, and is held then. Both sides ask it: the
     * client to know when to disengage, the server's tests to check that.
     */
    public static boolean wouldHoldWalking(net.minecraft.world.entity.player.Player player) {
        Level level = player.level();
        if (!com.voidreclaimer.Config.HOLD_BODIES.get() || !com.voidreclaimer.space.ModDimensions.isDeepSpace(level) || isHeld(player)
                || !com.voidreclaimer.body.Bodies.walks(player) || !holdable(player) || player.isSpectator() || player.getAbilities().flying
                || player.isSleeping()) {
            return false;
        }
        List<com.voidreclaimer.space.GravityFields.Field> fields = com.voidreclaimer.space.GravityFields.at(level, centre(player));
        return !fields.isEmpty() && HoldRule.frameFor(pulls(level, fields, player), null) != null
                || HoldRule.frameFor(spinPulls(level, player), null) != null;
    }

    /**
     * Whether a player's body walks where a ship's field holds it, rather than flies (the owner's answer of 2026-11-05: flyers keep feeling
     * the field): one with legs that hasn't engaged its thrusters, or one with no thrust at all. A Drone flies in a frame as it does
     * anywhere.
     */
    public static boolean walksInFrame(net.minecraft.world.entity.player.Player player) {
        return com.voidreclaimer.flight.Handling.of(player).thrust() <= 0.0 || com.voidreclaimer.flight.ThrusterFlight.switchedOff(player)
                || com.voidreclaimer.body.Bodies.walks(player) && !player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT).engaged();
    }

    /**
     * One tick of a held item or XP orb, which move themselves in their own tick rather than in a living thing's travel: the frame moves
     * it here, first, and its own move this tick is then skipped ({@link #move}), so it moves once.
     */
    public static void tickLoose(Entity entity) {
        Hold hold = of(entity);
        if (hold == null || entity instanceof LivingEntity || entity.level().isClientSide()) {
            return;
        }
        Pose3dc pose = pose(entity.level(), hold.ship);
        if (pose == null) {
            lost(entity);
            return;
        }
        Vec3 outside = entity.getDeltaMovement().subtract(hold.writtenSpeed);
        if (knocked(outside)) {
            Vec3 inFrame = pose.transformNormalInverse(outside);
            hold.velocity = hold.velocity.add(inFrame);
            hold.noteKnock(inFrame, entity.level().getGameTime());
        }
        // Held to the world's blocks on a ship's deck, it rides the deck as a mob does (known issue held-rides-deck: it stayed put, and
        // the client's copy, which rides, jumped back at each correction).
        rideDeck(entity, hold, true);
        Vec3 up = moveUp(hold);
        Vec3 velocity = hold.velocity.add(up.scale(-hold.pull));
        if (hold.grounded) {
            velocity = HeldWalk.groundFriction(velocity, up);
        }
        hold.velocity = sweep(entity, hold, velocity, 0.0, true);
        noteDeck(entity, hold, true);
        place(entity, pose, hold, true);
        hold.movedThisTick = true;
    }

    /**
     * Why {@code entity}, which nothing holds and no saved hold waits for, is not taken: {@link #decide}'s own steps asked in its order and
     * read only, for {@code debug held}. Its first match: the config or the dimension, why no field may take it ({@link #eligible}'s
     * rules, one by one), a field that would park a big body where it does not fit, or what takes it on the next pass (a field, its Mag
     * Boots or a spinning ship's pull) where something would. No event is posted, so an addon that refuses {@code BodyHoldEvent.Enter} is
     * not seen here (known issue L34). The server's own: the rule runs there.
     */
    static String whyNot(Entity entity) {
        Level level = entity.level();
        if (!com.voidreclaimer.Config.HOLD_BODIES.get()) {
            return "config gravity.holdBodies is off, so a field only pulls";
        }
        if (!com.voidreclaimer.space.ModDimensions.isDeepSpace(level)) {
            return "only deep space holds bodies";
        }
        boolean may = eligible(entity);
        boolean big = may && hasBoxes(entity);
        boolean booted = !big && bootsOn(entity);
        if (!may && !booted) {
            return "no field may take it: " + notEligible(entity);
        }
        List<com.voidreclaimer.space.GravityFields.Field> fields = com.voidreclaimer.space.GravityFields.at(level, centre(entity));
        HoldRule.Frame frame = may ? HoldRule.frameFor(big ? flat(pulls(level, fields, entity)) : pulls(level, fields, entity), null) : null;
        if (frame != null && big && Double.isNaN(parkLift(entity, frame, fields))) {
            return "a field would park it on face " + frame.up().getName() + " of " + frameName(level, frame.ship())
                    + ", but it doesn't fit there whole (or its size never parks aboard): it flies with its thrusters off and feels the pull";
        }
        if (frame != null) {
            return String.format(java.util.Locale.ROOT, "a field takes it on the next pass: %s, face %s, pull %.4f b/t²", frameName(level, frame.ship()),
                    frame.up().getName(), frame.pull());
        }
        if (booted && bootsPull(entity, null, Double.NEGATIVE_INFINITY) != null) {
            return "its Mag Boots take it on the next pass";
        }
        if (may && !big && HoldRule.frameFor(spinPulls(level, entity), null) != null) {
            return "a spinning ship's pull takes it on the next pass";
        }
        if (!fields.isEmpty()) {
            return fields.size() + (fields.size() == 1 ? " field reaches it" : " fields reach it") + (big ? " but none along a face, where a big body parks"
                    : " but none pulls it to a ship's or the world's face");
        }
        return may ? "no field reaches it" + (booted ? ", and no magnetic block is under its Mag Boots" : "")
                : "no field may take it (" + notEligible(entity) + "), and no magnetic block is under its Mag Boots";
    }

    /** The first of {@link #eligible}'s rules {@code entity} fails, said for {@link #whyNot}; "none" where it fails none. */
    private static String notEligible(Entity entity) {
        if (entity.getType().is(com.voidreclaimer.registry.ModTags.NEVER_HELD)) {
            return "its kind is tagged #void_reclaimer:never_held";
        }
        if (!entity.isAlive()) {
            return "it isn't alive";
        }
        if (entity.isPassenger()) {
            return "it rides something";
        }
        if (entity.isInWater() || entity.isInLava()) {
            return "it is in a fluid";
        }
        if (com.voidreclaimer.api.CarriedEntities.isCarried(entity)) {
            return "another mod carries it (" + com.voidreclaimer.api.CarriedEntities.carriedBy(entity) + ")";
        }
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity || entity instanceof net.minecraft.world.entity.ExperienceOrb) {
            return "none";
        }
        if (entity instanceof com.voidreclaimer.link.BodyHost host && host.role() == com.voidreclaimer.link.HostRole.MIRROR) {
            return "a body's mirror is never held";
        }
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            return player.isSpectator() ? "a spectator" : player.getAbilities().flying ? "it flies as in creative" : player.isSleeping() ? "it sleeps"
                    : walksInFrame(player) ? "none" : !com.voidreclaimer.body.Bodies.walks(player) ? "it has no legs, so it flies, and a flying body feels a field but isn't held"
                    : "its thrusters are engaged, and a flying body feels a field but isn't held";
        }
        if (!(entity instanceof LivingEntity living)) {
            return "only living things, items and XP orbs are held";
        }
        return living.isSleeping() ? "it sleeps" : "none";
    }

    /** A frame's name for {@link #whyNot}, as {@code debug held} names a hold's: the world's own, or the ship's name or id. */
    private static String frameName(Level level, UUID frame) {
        if (isWorld(frame)) {
            return "the world's own frame";
        }
        SubLevel ship = ship(level, frame);
        return ship != null && ship.getName() != null ? ship.getName() : frame.toString();
    }

    /**
     * Each tick, on the server, before zero-G's own pull: takes {@code entity} into the frame whose fields pull it hardest
     * ({@link HoldRule}): a ship's, or the world's own for fields on world blocks (plan step 3.3). It moves it to another face of that
     * frame or to another frame when one pulls clearly harder, and lets it go when none reaches it. Behind config
     * {@code gravity.holdBodies}. Only holds it took itself are let go here.
     */
    public static void decide(Entity entity) {
        Level level = entity.level();
        if (level.isClientSide()) {
            return;
        }
        Hold hold = of(entity);
        if (hold == null) {
            SavedHold saved = entity.getExistingDataOrNull(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
            if (saved != null) {
                waitForShip(entity, saved);
                return;
            }
        } else if (pose(level, hold.ship) == null) {
            lost(entity);
            return;
        }
        if (hold != null && !hold.byRule) {
            return;
        }
        // The fastest it rose at in the moves heard since the last pass, for the boots' jump check below; counted again from here.
        double risen = hold == null ? Double.NEGATIVE_INFINITY : hold.risen;
        if (hold != null) {
            hold.risen = Double.NEGATIVE_INFINITY;
        }
        boolean on = com.voidreclaimer.Config.HOLD_BODIES.get() && com.voidreclaimer.space.ModDimensions.isDeepSpace(level);
        boolean may = on && eligible(entity);
        // Only what the rule may take reads the fields below: a frame, a seat or a stray arrow is not asked for them, every tick.
        List<com.voidreclaimer.space.GravityFields.Field> fields = may ? com.voidreclaimer.space.GravityFields.at(level, centre(entity)) : List.of();
        // A body with hit boxes of its own is only ever parked (plan step 6.1b): by a plane field, never by boots or a spin.
        boolean big = may && hasBoxes(entity);
        boolean booted = on && !big && bootsOn(entity);
        if (fields.isEmpty() && hold == null && !booted && !may) {
            return;
        }
        HoldRule.Frame current = hold == null ? null : new HoldRule.Frame(hold.ship, hold.up, hold.pull);
        HoldRule.Frame frame = may ? HoldRule.frameFor(big ? flat(pulls(level, fields, entity)) : pulls(level, fields, entity), current) : null;
        double lift = 0.0;
        if (big && frame != null) {
            if (hold != null && !hold.big()) {
                // Held as one box (a save from before big bodies parked): let go, and parked on a later tick if it fits.
                frame = null;
            } else if (hold == null || !hold.ship.equals(frame.ship()) || hold.up != frame.up()) {
                // Taken only where it fits whole; once parked it stays while the field has it.
                lift = parkLift(entity, frame, fields);
                if (Double.isNaN(lift)) {
                    frame = null;
                }
            }
        }
        // Where no field holds it, its Mag Boots may (plan step 4.1): a field's own rule comes first.
        HoldRule.Pull boots = frame == null && booted ? bootsPull(entity, hold, risen) : null;
        boolean wasBoots = hold != null && hold.boots;
        boolean wasSpin = hold != null && hold.spin;
        boolean spun = false;
        if (hold != null) {
            hold.boots = boots != null;
            hold.spin = false;
        }
        if (boots != null) {
            frame = new HoldRule.Frame(boots.ship(), boots.up(), boots.strength());
        }
        if (frame == null && may && !big && (hold == null || hold.fieldGrace <= 0)) {
            // Last of the three: a field's rule, then the boots (they keep a body on a spinning deck), then a spinning ship's own pull
            // (plan Phase 5), to the rim. Asked only here, so a thing the rule can't take, or one a field holds, costs no look for ships;
            // and not while a body taken from the disk still waits for its ship's field.
            frame = HoldRule.frameFor(spinPulls(level, entity), current);
            spun = frame != null;
        }
        if (frame == null) {
            if (hold != null && may && hold.fieldGrace > 0) {
                // Taken again from the disk: its ship's field may not be back yet.
                hold.fieldGrace--;
            } else if (hold != null) {
                letGo(entity, hold);
            }
            return;
        }
        if (hold != null && hold.ship.equals(frame.ship()) && hold.up == frame.up()) {
            // Boots pull gently while they draw a body in and fully once it stands: its own client moves it, so it is told.
            boolean bootsPullChanged = boots != null && hold.pull != frame.pull();
            hold.pull = frame.pull();
            hold.exactUp = frame.exact();
            hold.fieldGrace = 0;
            hold.spin = spun;
            // A held player walks by the pull its own client was last told, and the sync every few ticks leaves it out: a field's pull
            // that moved in a frame that stays (a generator turned down, a spinning ship's pull along its spoke) is told.
            boolean pullMoved = entity instanceof net.minecraft.world.entity.player.Player && Math.abs(hold.pull - hold.toldPull) > PULL_TOLD_STEP;
            if (hold.boots != wasBoots || spun != wasSpin || bootsPullChanged || pullMoved) {
                syncMark(entity, hold);
            }
            bootsCost(entity, boots);
            return;
        }
        Pose3dc pose = pose(level, frame.ship());
        if (pose == null || net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Enter(entity, frame.ship(), frame.up())).isCanceled()) {
            if (hold != null) {
                letGo(entity, hold);
            }
            return;
        }
        if (hold != null) {
            // Another face of the ship, or another ship: the body goes over where it is, with the speed it has.
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, hold.ship, hold.up));
            release(entity, false);
        }
        if (big && lift > 0.0) {
            // Stood flat it would dip into the deck it hovers over: it is taken from just above, and falls onto it.
            Vec3 up = pose.transformNormal(HoldRule.axis(frame.up())).normalize();
            entity.setPos(entity.position().add(up.scale(lift)));
        }
        Hold taken = hold(entity, frame.ship(), pose, frame.up(), frame.pull(), frame.exact(), big);
        keepLook(hold, taken, entity.tickCount);
        taken.byRule = true;
        taken.boots = boots != null;
        taken.spin = spun;
        if (taken.boots || spun) {
            // The hold's own word went out as it was made, before the rule marked it.
            syncMark(entity, taken);
        }
        bootsCost(entity, boots);
    }

    /** Whether {@code entity} is a body with hit boxes of its own, a big body ({@link BodyBoxes#place}). */
    private static boolean hasBoxes(Entity entity) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player || entity instanceof com.voidreclaimer.link.BodyHost)) {
            return false;
        }
        com.voidreclaimer.body.BodyView view = com.voidreclaimer.body.Bodies.view((LivingEntity) entity);
        com.voidreclaimer.body.BodyData data = view.data();
        // A walker's boxes are extra (a Colossus's arms): it walks a deck on its vanilla box and never parks (Colossus PR 3a, n1119m-colossus-decks).
        return BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.BOXES
                && !BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), Vec3.ZERO, 0.0f, 0.0f, 1.0).isEmpty();
    }

    /** The pulls straight along a face, as plane fields' are: a big body parks flat, so a point field's turning up never holds it. */
    private static List<HoldRule.Pull> flat(List<HoldRule.Pull> pulls) {
        return pulls.stream().filter(pull -> TurnedSweep.onAxis(pull.exact(), pull.up())).toList();
    }

    /** How far above where it is a big body may be taken from, tried in turn, so one that hovers low or leans over its deck still parks. */
    private static final double[] PARK_LIFTS = {0.0, 0.125, 0.25, 0.5};

    /**
     * Whether a big body may be parked in {@code frame} where it is (plan step 6.1b, the page's {@code big-fit}): its size class parks
     * aboard ({@code SizeClass.parksAboard}), and stood flat on the frame's face, pointing the way it points, every corner
     * of its boxes is inside one of the frame's plane fields that pull it now and no box is in a block, the ship's or the world's
     * ({@link BigBoxes#fits}). Returns how far along the face's up to lift it first (the least of {@link #PARK_LIFTS} that fits), or NaN
     * where it doesn't fit: it stays a flyer with its thrusters off, and only feels the pull.
     */
    private static double parkLift(Entity entity, HoldRule.Frame frame, List<com.voidreclaimer.space.GravityFields.Field> fields) {
        Level level = entity.level();
        Pose3dc pose = pose(level, frame.ship());
        if (pose == null) {
            return Double.NaN;
        }
        return parkLift(level, pose, frame, fields, com.voidreclaimer.body.Bodies.view((LivingEntity) entity), pose.transformPositionInverse(entity.position()),
                parkedYaw(entity, pose, frame.up()));
    }

    /** {@link #parkLift(Entity, HoldRule.Frame, List)} for {@code view}, stood at {@code feet} in the frame's coordinates and at {@code yaw} there. */
    private static double parkLift(Level level, Pose3dc pose, HoldRule.Frame frame, List<com.voidreclaimer.space.GravityFields.Field> fields,
            com.voidreclaimer.body.BodyView view, Vec3 feet, float yaw) {
        com.voidreclaimer.api.body.SizeClass size = view.sizes().apply(view.stats().size());
        if (size == null || !size.parksAboard()) {
            return Double.NaN;
        }
        com.voidreclaimer.body.BodyData data = view.data();
        Vec3 up = HoldRule.axis(frame.up());
        java.util.function.Predicate<Vec3> inField = corner -> {
            Vec3 world = pose.transformPosition(corner);
            for (com.voidreclaimer.space.GravityFields.Field field : fields) {
                Direction fieldUp = field.strength() < 0.0 ? field.facing().getOpposite() : field.facing();
                if (field.mode() != com.voidreclaimer.space.GravityMode.POINT && frame.ship().equals(field.ship() == null ? WORLD : field.ship())
                        && fieldUp == frame.up() && field.holds(world)) {
                    return true;
                }
            }
            return false;
        };
        for (double lift : PARK_LIFTS) {
            List<BodyBoxes.Box> boxes = BigBoxes.stand(view.chassis(), socket -> !data.section(socket).isEmpty(), FrameLook.basis(frame.up()),
                    feet.add(up.scale(lift)), yaw, view.stats().scale());
            if (boxes.isEmpty()) {
                return Double.NaN;
            }
            AABB around = bounds(boxes).inflate(0.1);
            List<BodyBoxes.Box> blocks = new ArrayList<>(parts(level, around).stream().map(BodyBoxes.Box::of).toList());
            if (!isWorld(frame.ship())) {
                blocks.addAll(worldParts(level, pose, around));
            }
            if (BigBoxes.fits(boxes, blocks, inField)) {
                return lift;
            }
        }
        return Double.NaN;
    }

    /**
     * Where a body built as {@code whole} would stand parked in {@code parked}'s place (a dock and an undock
     * take the parked frame's place, {@code link/Docks}): on the face its hold stands on, at its feet and its yaw in the frame, lifted
     * along that face's up by the least of {@link #PARK_LIFTS} where it fits as {@link #parkLift} has it. Null where it fits nowhere, or
     * where {@code parked} isn't a parked big body whose frame is here.
     */
    @Nullable
    public static Vec3 parkSpotFor(Entity parked, com.voidreclaimer.body.BodyView whole) {
        Hold hold = of(parked);
        Level level = parked.level();
        Pose3dc pose = hold == null || !hold.big() ? null : pose(level, hold.ship);
        if (pose == null) {
            return null;
        }
        HoldRule.Frame frame = new HoldRule.Frame(hold.ship, hold.up, hold.pull);
        // Its feet in the frame, which are exact: its place in the world is put right once a tick, after the ships move, so mid-tick on a
        // moving deck it is a tick behind (L76).
        Vec3 feet = hold.feet;
        double lift = parkLift(level, pose, frame, com.voidreclaimer.space.GravityFields.at(level, centre(parked)), whole, feet, hold.yaw);
        return Double.isNaN(lift) ? null : pose.transformPosition(feet.add(HoldRule.axis(hold.up).scale(lift)));
    }

    /**
     * Parks {@code entity} at {@code spot} ({@link #parkSpotFor}) in {@code parked}'s hold: the same frame and face, pointing the same
     * way in it, and going on over the deck as {@code parked} went, no faster than {@code most} blocks a tick, taken as the rule's own, so
     * that the rule lets it go. Any hold of its own ends first, its leaving told. False, holding nothing, where {@code parked} isn't a
     * parked big body whose frame is here, or an addon refuses the hold; it is moved to {@code spot} all the same. An addon's listener that
     * throws is the caller's to contain.
     */
    public static boolean parkInPlaceOf(Entity entity, Entity parked, Vec3 spot, double most) {
        Hold like = of(parked);
        Hold own = of(entity);
        if (own != null) {
            if (own.byRule) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, own.ship, own.up));
            }
            release(entity, false);
        }
        // A player is told where it now is: a teleport, which marks the hold below as the server's placing (serverMoved).
        entity.teleportTo(spot.x, spot.y, spot.z);
        entity.setDeltaMovement(Vec3.ZERO);
        Pose3dc pose = like == null || !like.big() ? null : pose(entity.level(), like.ship);
        if (pose == null || net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new com.voidreclaimer.api.event.BodyHoldEvent.Enter(entity, like.ship, like.up)).isCanceled()) {
            return false;
        }
        Riding riding = riding(parked);
        // The parked one's speed over the deck, not the one it brings: put here at rest in the world, it would take a moving deck's own
        // speed backwards and slide across it (known issue L76, a frame put back on a moving deck). A player's is its client's claim, up
        // to MOST_MOVE: no faster than the two could have docked at.
        Vec3 speed = like.velocity.length() > most ? like.velocity.normalize().scale(most) : like.velocity;
        // In the world's frame its speed there is the deck's too, which its client is told; the server has it ride the deck as the parked one did.
        Hold taken = hold(entity, like.ship, pose, like.up, like.pull, like.exactUp, true, like.yaw,
                riding == null ? speed : speed.add(com.voidreclaimer.body.ShipMotion.speedAt(entity.level(), riding.deck(), spot)));
        if (riding != null) {
            DeckRide.goOn(taken, riding.deck().getUniqueId(), riding.then(), speed);
            tellWatchersItRides(entity, taken);
        }
        if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
            // It brings in what the parked one brought (Hold.broughtAs). A player's own client tells its own.
            taken.broughtAs(like);
        }
        // The rule's, whoever held the half: the rule lets it go when its thrusters go on or the field ends.
        taken.byRule = true;
        return true;
    }

    /**
     * Stands {@code entity}, put at its feet on {@code ship}'s face {@code up}, on that face as the face is now: a body woken where it was
     * left on a deck that has rolled or pitched since (an Uplink's wake, {@code link/BodyUplink}), whose box standing upright as the world
     * is would be in the hull. Held by the rule as {@link #decide} takes a body that may be held there (a big one parked only where it fits
     * whole, {@link #parkLift}), and the rule is asked at once whether it keeps it: it does where a field, its Mag Boots or the ship's spin
     * holds it, and lets it go when that ends, as any it took. Where nothing does (no field, a body that flies, {@code gravity.holdBodies}
     * off, an addon that refuses the hold), it is not held and is set down clear of the ship's blocks ({@link #setDownClear}). True when it
     * is held. A hold takes the speed the body has, less the ship's there, as its own in the frame: a caller gives it the ship's speed at
     * its spot first, so it stands at rest on a deck that moves. Server only; a body held already is left as it is.
     */
    public static boolean standOn(Entity entity, SubLevel ship, Direction up) {
        return standOn(entity, ship.getUniqueId(), up, ship, up);
    }

    /**
     * The deck a body held in the world's frame rides ({@link #rideDeck}).
     *
     * @param up   its hold's up, in the world
     * @param then the deck's pose when the body stood where it is now, or null for one that only flies over the deck
     */
    public record Riding(SubLevel deck, Direction up, @Nullable Pose3dc then) {}

    /** The deck {@code entity} rides held in the world's frame, or null when it rides none: read before its hold ends. */
    @Nullable
    public static Riding riding(Entity entity) {
        Hold hold = of(entity);
        SubLevel deck = hold == null || !DeckRide.riding(hold, isWorld(hold.ship)) ? null : ship(entity.level(), hold.deck);
        return deck == null ? null : new Riding(deck, hold.up, new dev.ryanhcode.sable.companion.math.Pose3d(hold.deckPose));
    }

    /**
     * Holds {@code entity}, put where a body stood that rode a deck held in the world's frame, in that frame as {@link #standOn(Entity,
     * SubLevel, Direction)} holds one in a ship's, and has it ride on as that body did ({@link DeckRide#goOn}). A caller gives it the
     * deck's speed at its spot first: its client is told that speed, lands on its own copy of the deck and rides that; one over the deck
     * ({@link Riding#then} null) falls onto it going with it. Where nothing holds it there it is set down clear of the deck. True when it is
     * held. Server only; a body held already is left as it is.
     */
    public static boolean rideOn(Entity entity, Riding riding) {
        if (entity.level().isClientSide() || isHeld(entity)) {
            return isHeld(entity);
        }
        // The deck's own face nearest that up: the way out of it, should nothing hold the body.
        Vec3 up = riding.deck().logicalPose().transformNormalInverse(HoldRule.axis(riding.up()));
        if (!standOn(entity, WORLD, riding.up(), riding.deck(), Direction.getNearest(up.x, up.y, up.z))) {
            return false;
        }
        Hold taken = of(entity);
        if (riding.then() != null && isWorld(taken.ship) && taken.up == riding.up()) {
            DeckRide.goOn(taken, riding.deck().getUniqueId(), riding.then(), Vec3.ZERO);
            tellWatchersItRides(entity, taken);
        }
        return true;
    }

    /**
     * The word the hold began with gave the deck's speed as the body's own, which only its own player's client takes off as it lands on its
     * copy of the deck. One that watches has the deck carry the body as well, so it would run ahead at twice the deck's speed until the next
     * sync: it is told the speed over the deck.
     */
    private static void tellWatchersItRides(Entity entity, Hold taken) {
        sync(entity, taken, false);
    }

    /** {@link #standOn(Entity, SubLevel, Direction)} in the frame {@code id}, set down clear of {@code under}'s blocks along its face {@code clear} where nothing holds it. */
    private static boolean standOn(Entity entity, UUID id, Direction up, SubLevel under, Direction clear) {
        Level level = entity.level();
        if (level.isClientSide() || isHeld(entity)) {
            return isHeld(entity);
        }
        Pose3dc pose = pose(level, id);
        if (pose == null) {
            return false;
        }
        // Stood here by the server: the hold below, or the one the rule switches it to, is the server's placing (ServerPlaced).
        serverMoved(entity);
        boolean may = com.voidreclaimer.Config.HOLD_BODIES.get() && com.voidreclaimer.space.ModDimensions.isDeepSpace(level) && eligible(entity);
        boolean big = may && hasBoxes(entity);
        double lift = may ? 0.0 : Double.NaN;
        if (big) {
            // Asked as the rule asks, among the fields that reach its middle as it would stand on that face: centre for a held body.
            Vec3 feet = pose.transformPositionInverse(entity.position());
            Vec3 middle = pose.transformPosition(feet.add(HoldRule.axis(up).scale(entity.getBbHeight() / 2.0)));
            lift = parkLift(entity, new HoldRule.Frame(id, up, com.voidreclaimer.space.GravityField.NORMAL),
                    com.voidreclaimer.space.GravityFields.at(level, middle));
        }
        if (Double.isNaN(lift) || net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new com.voidreclaimer.api.event.BodyHoldEvent.Enter(entity, id, up)).isCanceled()) {
            setDownClear(entity, under.logicalPose(), clear);
            return false;
        }
        if (lift > 0.0) {
            entity.setPos(entity.position().add(pose.transformNormal(HoldRule.axis(up)).normalize().scale(lift)));
        }
        Hold taken = hold(entity, id, pose, up, com.voidreclaimer.space.GravityField.NORMAL, HoldRule.axis(up), big);
        taken.byRule = true;
        // Its real speed in the world, which only a placing sets: the rule's switch to another face or ship, or its let-go, gives the body
        // that, and a fresh hold's is none, so a body woken on a ship that moves would be taken into the next frame at the ship's speed less.
        taken.worldSpeed = entity.getDeltaMovement();
        // The rule's own word, this tick: it keeps the body, takes it into a frame that pulls clearly harder, or lets it go, telling so.
        decide(entity);
        if (isHeld(entity)) {
            // Its box turned with the frame from now, not the upright one in the hull it had (makeBoundingBox, as release rebuilds it).
            entity.setPos(entity.getX(), entity.getY(), entity.getZ());
            return true;
        }
        setDownClear(entity, under.logicalPose(), clear);
        return false;
    }

    /**
     * What {@link #standOn} would make of a body stood where {@code stand} stands, on {@code ship}'s face {@code up}, worked out without holding,
     * moving or telling anything ({@code link status}'s wake line, {@code debug/UplinkRideReadout}, asks it of a body's mirror): the rule's
     * first pass on the hold {@code standOn} makes, as {@link #decide} takes it. {@code may} whether the rule may take that body at all (the
     * config, the dimension and {@link #eligible}'s rules, for the body {@code stand} stands for), {@code booted} whether its Mag Boots are
     * on. Returns what keeps it held, "a field", "its Mag Boots" or "the vessel's spin", or null where nothing does and it is set down. No
     * event is posted, so an addon that refuses {@code BodyHoldEvent.Enter} is not seen here (as {@link #whyNot}). Server only.
     */
    @Nullable
    public static String keptOnStand(Entity stand, SubLevel ship, Direction up, boolean may, boolean booted) {
        Level level = stand.level();
        UUID id = ship.getUniqueId();
        Pose3dc pose = pose(level, id);
        if (pose == null || !may) {
            return null;
        }
        Vec3 feet = pose.transformPositionInverse(stand.position());
        // Its middle as it would stand on that face, which is where a held body's fields are read (centre).
        Vec3 middle = pose.transformPosition(feet.add(HoldRule.axis(up).scale(stand.getBbHeight() / 2.0)));
        List<com.voidreclaimer.space.GravityFields.Field> fields = com.voidreclaimer.space.GravityFields.at(level, middle);
        boolean big = hasBoxes(stand);
        if (big && Double.isNaN(parkLift(stand, new HoldRule.Frame(id, up, com.voidreclaimer.space.GravityField.NORMAL), fields))) {
            return null;
        }
        HoldRule.Frame current = new HoldRule.Frame(id, up, com.voidreclaimer.space.GravityField.NORMAL);
        List<HoldRule.Pull> pulls = pulls(level, fields, middle);
        if (HoldRule.frameFor(big ? flat(pulls) : pulls, current) != null) {
            return "a field";
        }
        // A fresh hold's boots, still drawing it in: as far as they draw, never under how far they keep it.
        if (booted && !big && magneticUnder(level, feet, up, Math.max(BOOTS_KEEP, bootsDraw(stand)), stand.getBbWidth() / 2.0 + BOOTS_MARGIN)) {
            return "its Mag Boots";
        }
        if (!big && HoldRule.frameFor(spinPulls(level, middle, id, up), current) != null) {
            return "the vessel's spin";
        }
        return null;
    }

    /**
     * The frame that would hold {@code body}, left parked right where it is with nobody in it (a climb out of it, {@code link/Climbs}): a
     * field's or a spinning ship's, as {@link #decide} takes a parked body, a big one only where it fits whole. Its own Mag Boots don't
     * count, which only a player wears switched on ({@link #bootsOn}), and nor does whether it flies now, as a parked body doesn't. Null
     * where nothing would hold it. No event is posted, so an addon that refuses the hold is not seen here. Server only.
     */
    @Nullable
    public static HoldRule.Frame frameIfLeft(LivingEntity body) {
        Level level = body.level();
        if (!com.voidreclaimer.Config.HOLD_BODIES.get() || !com.voidreclaimer.space.ModDimensions.isDeepSpace(level)) {
            return null;
        }
        Hold hold = of(body);
        HoldRule.Frame current = hold == null ? null : new HoldRule.Frame(hold.ship, hold.up, hold.pull);
        List<com.voidreclaimer.space.GravityFields.Field> fields = com.voidreclaimer.space.GravityFields.at(level, centre(body));
        boolean big = hasBoxes(body);
        List<HoldRule.Pull> pulls = pulls(level, fields, body);
        HoldRule.Frame frame = HoldRule.frameFor(big ? flat(pulls) : pulls, current);
        if (big) {
            return frame == null || Double.isNaN(parkLift(body, frame, fields)) ? null : frame;
        }
        return frame != null ? frame : HoldRule.frameFor(spinPulls(level, body), current);
    }

    /**
     * Whether any box {@code entity} has standing as it is, not held ({@link #uprightBoxes}), is in a block of {@code ship}: a body woken
     * on a deck that has turned since it was left ({@code link/BodyUplink}). Touching is not in. Read only; false where the ship's pose is
     * not here.
     */
    public static boolean inShip(Entity entity, SubLevel ship) {
        Pose3dc pose = pose(entity.level(), ship.getUniqueId());
        if (pose == null) {
            return false;
        }
        List<BodyBoxes.Box> boxes = uprightBoxes(entity);
        List<BodyBoxes.Box> blocks = shipBlocks(entity.level(), pose, boxes, Vec3.ZERO);
        return meets(boxes, blocks, blockBounds(blocks));
    }

    /**
     * The boxes {@code entity}, held in no frame, has where it is: its own at the heading it points
     * ({@link com.voidreclaimer.body.BoxCollision#footprint}, a big body's hit boxes) and its real box, upright, which vanilla's move and
     * Sable's collision go by.
     */
    private static List<BodyBoxes.Box> uprightBoxes(Entity entity) {
        List<BodyBoxes.Box> boxes = new ArrayList<>(entity instanceof LivingEntity body ? com.voidreclaimer.body.BoxCollision.footprint(body) : List.of());
        boxes.add(BodyBoxes.Box.of(EntityDimensions.fixed(entity.getBbWidth(), entity.getBbHeight()).makeBoundingBox(entity.position())));
        return boxes;
    }

    /**
     * How far at a time {@link #setDownClear} sweeps before it steps back finely ({@link #lift(List, List, Vec3, boolean, double, double)}):
     * a 61-block body's sweep runs its whole height, 18 blocks and more, which the fine step alone took about 900 lifts over.
     */
    private static final double SET_DOWN_STEP = 12 * LIFT_STEP;

    /**
     * Sets {@code entity}, which no frame holds, down clear of the blocks of the ship whose pose is {@code pose}: moved along that ship's
     * face {@code up} until every box it has ({@link #uprightBoxes}) meets none of them, with the gap on top. Left where it is when it
     * needs no move, or can't be cleared within the reach of its boxes along that up. Only this ship's blocks: a world block or another
     * ship there is not looked at. A player is told where it now is: a teleport.
     */
    private static void setDownClear(Entity entity, Pose3dc pose, Direction up) {
        double lift = setDownLift(entity, pose, up);
        if (lift > 0.0) {
            Vec3 at = entity.position().add(pose.transformNormal(HoldRule.axis(up)).normalize().scale(lift));
            entity.teleportTo(at.x, at.y, at.z);
        }
    }

    /**
     * How far, in blocks along the face {@code up} of the ship whose pose is {@code pose}, {@link #setDownClear} would move
     * {@code entity}, the gap on top included: 0 where it needs no move, NaN where it can't be cleared within the reach of its boxes. Read
     * only: {@code link status} asks it of a body's mirror ({@code debug/UplinkRideReadout}).
     */
    public static double setDownLift(Entity entity, Pose3dc pose, Direction up) {
        Vec3 along = pose.transformNormal(HoldRule.axis(up)).normalize();
        List<BodyBoxes.Box> boxes = uprightBoxes(entity);
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (BodyBoxes.Box box : boxes) {
            for (Vec3 corner : BodyBoxes.corners(box)) {
                low = Math.min(low, corner.dot(along));
                high = Math.max(high, corner.dot(along));
            }
        }
        double most = Math.max(MOST_LIFT, high - low + LIFT_GAP);
        Lift found = lift(boxes, shipBlocks(entity.level(), pose, boxes, along.scale(most + LIFT_GAP)), along, false, most, SET_DOWN_STEP);
        if (!found.clear()) {
            return Double.NaN;
        }
        return found.lift() > 0.0 ? found.lift() + found.gap() : 0.0;
    }

    /** What holding boots use this tick: only once the hold stands, so a hold an addon refused costs nothing. */
    private static void bootsCost(Entity entity, @Nullable HoldRule.Pull boots) {
        if (boots != null && entity instanceof net.minecraft.server.level.ServerPlayer player) {
            com.voidreclaimer.energy.Energy.consume(player,
                    (float) (com.voidreclaimer.Config.BOOTS_ENERGY_COST.get() / 20.0) * com.voidreclaimer.flight.BootModules.costFactor(player));
        }
    }

    /** The pull of Mag Boots toward the block they hold to, blocks per tick squared: normal gravity's, so a booted body walks as under it. */
    public static final double BOOTS_PULL = com.voidreclaimer.space.GravityField.NORMAL;
    /**
     * How far under a free body's feet, along the surface's down, a magnetic block is taken hold of. A tilted deck meets its box's
     * corner first, so its middle rests higher: {@link #bootsPull} adds that rise for the tilt.
     */
    public static final double BOOTS_REACH = 0.35;
    /** The share of {@link #BOOTS_PULL} boots draw a body in with while it is off the surface (the owner's answer of 2026-11-10: a gentle pull). */
    public static final double BOOTS_DRAW_SHARE = 0.3;
    /** The scale of the Drone, the body config {@code gravity.bootsDrawReach} is given for; and the furthest any body's boots reach. */
    private static final double DRAW_SCALE = 0.4;
    private static final double DRAW_MOST = 16.0;

    /**
     * How far under {@code entity}'s feet its boots reach a magnetic block to draw it in (the owner's answer of 2026-11-10: about 1.25
     * blocks for the Drone, scaled up for the Mech and bigger): config {@code gravity.bootsDrawReach} by the body's scale over the
     * Drone's, never under {@link #BOOTS_REACH}.
     */
    public static double bootsDraw(Entity entity) {
        double scale = entity instanceof LivingEntity living ? living.getScale() : 1.0;
        return HoldRule.bootsDraw(com.voidreclaimer.Config.BOOTS_DRAW_REACH.get(), scale / DRAW_SCALE, BOOTS_REACH, DRAW_MOST);
    }
    /**
     * How far past a booted body's own box, across the surface, its magnetic block may be and still hold it: it walks over one block
     * that isn't magnetic (a window, a lamp, a shaft in a hull floor) and sneaks out over an edge without being thrown into space.
     */
    public static final double BOOTS_MARGIN = 0.5;
    /** How far under a booted body's feet its magnetic block may be and still hold it: a step down a slab keeps it. */
    public static final double BOOTS_KEEP = 0.75;
    /** Rising off the surface faster than this, blocks per tick, a booted body has jumped: its boots let go. */
    public static final double BOOTS_LET_GO = 0.2;

    /**
     * Whether {@code entity}'s Mag Boots are on (plan steps 4.1 and 4.2): a player's body with legs or a Mag Boots module whose thrusters are switched off (X on foot,
     * {@code ThrusterFlight.switchedOff}), with energy for them, alive, not riding, flying as a spectator or in creative, asleep, tagged
     * {@code #void_reclaimer:never_held} or carried by another mod. Fluids don't matter to them (the owner's answer of 2026-11-10: they
     * stay locked in liquids), unlike a field's hold.
     */
    static boolean bootsOn(Entity entity) {
        return entity instanceof net.minecraft.world.entity.player.Player player && com.voidreclaimer.flight.ThrusterFlight.switchedOff(player)
                && com.voidreclaimer.flight.ThrusterFlight.hasBoots(player) && com.voidreclaimer.energy.Energy.canPowerSystems(player) && player.isAlive() && !player.isPassenger() && !player.isSpectator()
                && !player.getAbilities().flying && !player.isSleeping() && !player.getType().is(com.voidreclaimer.registry.ModTags.NEVER_HELD)
                && !com.voidreclaimer.api.CarriedEntities.isCarried(player);
    }

    /**
     * What {@code entity}'s Mag Boots hold it with where no field does, or null: toward a block tagged {@code #void_reclaimer:magnetic}
     * under its feet. A body already held keeps its frame and face while such a block is within {@link #BOOTS_KEEP} under its feet and
     * it hasn't jumped (rising faster than {@link #BOOTS_LET_GO} off the ground, in its speed now or in any move heard since the last
     * ask, {@code risen}: a jump is one claim's, and the ones bunched after it in the tick would hide it): it then leaves with its real
     * speed, the deck's at that point and its jump. A free body is taken, feet first, by one within {@link #BOOTS_REACH}: the world's
     * own under it, or a ship's, on the ship's face nearest the world's up. Call only where {@link #bootsOn}.
     */
    @Nullable
    static HoldRule.Pull bootsPull(Entity entity, @Nullable Hold hold, double risen) {
        Level level = entity.level();
        double half = entity.getBbWidth() / 2.0;
        if (hold != null) {
            if (!hold.grounded && Math.max(hold.velocity.dot(hold.upVector()), risen) > BOOTS_LET_GO) {
                return null;
            }
            // Off the surface it is still being drawn in, from as far as it was taken, and gently; standing, it is held as under gravity.
            double keep = hold.grounded ? BOOTS_KEEP : Math.max(BOOTS_KEEP, bootsDraw(entity));
            double pull = hold.grounded ? BOOTS_PULL : BOOTS_PULL * BOOTS_DRAW_SHARE;
            return magneticUnder(level, hold.feet, hold.up, keep, half + BOOTS_MARGIN) ? new HoldRule.Pull(hold.ship, hold.up, pull) : null;
        }
        Vec3 feet = entity.position();
        double reach = bootsDraw(entity);
        if (magneticUnder(level, feet, Direction.UP, reach, half)) {
            return new HoldRule.Pull(WORLD, Direction.UP, BOOTS_PULL * BOOTS_DRAW_SHARE);
        }
        for (dev.ryanhcode.sable.companion.SubLevelAccess access : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getAllIntersecting(level,
                new dev.ryanhcode.sable.companion.math.BoundingBox3d(entity.getBoundingBox().inflate(reach)))) {
            if (!(access instanceof SubLevel ship) || ship(level, ship.getUniqueId()) != ship) {
                continue;
            }
            Pose3dc pose = ship.logicalPose();
            Vec3 away = pose.transformNormalInverse(new Vec3(0.0, 1.0, 0.0));
            Direction up = HoldRule.nearestUp(away.x, away.y, away.z);
            // Resting on a tilted deck its upright box touches by a corner: its middle is off the deck by half its width times the tilt's sine.
            double cos = pose.transformNormal(HoldRule.axis(up)).normalize().y;
            double rise = half * Math.sqrt(Math.max(0.0, 1.0 - cos * cos));
            if (magneticUnder(level, pose.transformPositionInverse(feet), up, reach + rise, half)) {
                return new HoldRule.Pull(ship.getUniqueId(), up, BOOTS_PULL * BOOTS_DRAW_SHARE);
            }
        }
        return null;
    }

    /**
     * Whether a block tagged {@code #void_reclaimer:magnetic} is just under a body's feet or within {@code reach} under them along
     * {@code up}'s down (looked for every block of the way), in a frame's coordinates: under its middle, or under the sides and corners
     * of a square {@code half} to each side of it.
     */
    private static boolean magneticUnder(Level level, Vec3 feet, Direction up, double reach, double half) {
        Vec3 axis = HoldRule.axis(up);
        Vec3 one = HoldRule.axis(up.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP);
        Vec3 other = axis.cross(one);
        for (double depth : HoldRule.depths(GROUND_PROBE, reach)) {
            Vec3 under = feet.subtract(axis.scale(depth));
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (level.getBlockState(BlockPos.containing(under.add(one.scale(a * half)).add(other.scale(b * half)))).is(com.voidreclaimer.registry.ModTags.MAGNETIC)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Whether a block of the frame's own, one a body can stand on, is under {@code entity}'s feet: a body held by a ship's field also meets
     * the world's blocks near it, and a landing on rock beside the ship is no landing on its deck.
     */
    private static boolean onDeck(Entity entity, Hold hold) {
        Level level = entity.level();
        Vec3 axis = HoldRule.axis(hold.up);
        Vec3 one = HoldRule.axis(hold.up.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP);
        Vec3 other = axis.cross(one);
        double half = entity.getBbWidth() / 2.0;
        Vec3 under = hold.feet.subtract(axis.scale(0.2));
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                BlockPos pos = BlockPos.containing(under.add(one.scale(a * half)).add(other.scale(b * half)));
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void letGo(Entity entity, Hold hold) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, hold.ship, hold.up));
        release(entity);
    }

    /**
     * Lets {@code entity} go because its ship is removed for good this tick (a black hole's edge took it), before Sable removes it: as
     * {@link #release}, and a hold of the rule's own posts its leaving, as one whose ship is gone does ({@link #lost}).
     */
    public static void shipGone(Entity entity) {
        Hold hold = of(entity);
        if (hold != null && hold.byRule) {
            letGo(entity, hold);
        } else {
            release(entity);
        }
    }

    /**
     * The middle of {@code entity} where it really is: for a held body, the middle of its box standing along its frame's up, not of the
     * world-upright box vanilla keeps, which on a ceiling sits in the ceiling.
     */
    public static Vec3 centre(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return entity.getBoundingBox().getCenter();
        }
        // By its face's axis, not its exact up: a point field's up is worked out from here (pulls), and must not depend on itself. Each
        // side works it out afresh from the feet (refreshUp), so both get the same up whatever up they had before.
        Vec3 local = hold.feet.add(hold.upVector().scale(entity.getBbHeight() / 2.0));
        return pose.transformPosition(local);
    }

    /**
     * Where a held body's eyes are in the world: along its frame's up from its feet, by the ship's pose. Its light is read here, so a
     * body on a wall is lit by the air in front of the wall, not by the wall its world-upright eye height would put it in. Null when not
     * held.
     */
    @Nullable
    public static Vec3 eyes(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        return pose.transformPosition(hold.feet.add(boxUp(hold).scale(entity.getEyeHeight())));
    }

    /**
     * How far a held body's eyes are from where vanilla puts them, its eye height along the world's +Y: along its frame's up instead, by the
     * ship's pose (plan step 2.5). {@code getEyePosition} adds it, so the crosshair, reach and use go from where the body looks. Zero when
     * not held.
     */
    public static Vec3 eyeShift(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return Vec3.ZERO;
        }
        return FrameLook.eyeShift(pose.transformNormal(boxUp(hold)).normalize(), entity.getEyeHeight());
    }

    /**
     * A held body's box in the world: its box stood along its frame's up at where it is, turned with the ship, and the world box round
     * that (plan step 2.5). On a level ship's wall that is the body's own box, lying along the wall's up; on a turned ship it is the
     * smallest square box that holds it. Null when not held.
     */
    @Nullable
    public static AABB worldBox(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        Vec3 feet = pose.transformPositionInverse(entity.position());
        if (!TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            // Off its face's axis the box is turned in the ship's frame too (plan step 3.2d): the world box round its eight corners.
            AABB world = null;
            for (Vec3 corner : BodyBoxes.corners(TurnedSweep.bodyBox(boxUp(hold), feet, entity.getBbWidth(), entity.getBbHeight()))) {
                Vec3 at = pose.transformPosition(corner);
                AABB point = new AABB(at, at);
                world = world == null ? point : world.minmax(point);
            }
            return world;
        }
        AABB local = FrameSweep.bodyBox(hold.up, feet, entity.getBbWidth(), entity.getBbHeight());
        AABB world = null;
        for (double x : new double[] {local.minX, local.maxX}) {
            for (double y : new double[] {local.minY, local.maxY}) {
                for (double z : new double[] {local.minZ, local.maxZ}) {
                    Vec3 corner = pose.transformPosition(new Vec3(x, y, z));
                    AABB point = new AABB(corner, corner);
                    world = world == null ? point : world.minmax(point);
                }
            }
        }
        return world;
    }

    /**
     * Whether a held body's box for {@code dimensions} (a pose's, as vanilla's {@code Player.canPlayerFitWithinBlocksAndEntitiesWhen}
     * asks) fits where it stands: the box along its box's up from its feet, among its frame's blocks and the world's near it, none deeper
     * than {@link BigBoxes#CLEAR}. Vanilla asks at the world-upright box, and a body rising to a ceiling of world blocks found swimming
     * fitted on the way up and then nothing did, so it hung there swimming (seen 2026-11-19). Null when not held, or for a parked big body:
     * vanilla answers. Other entities are not counted.
     */
    @Nullable
    public static Boolean fitsInFrame(Entity entity, EntityDimensions dimensions) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null || hold.big()) {
            return null;
        }
        BodyBoxes.Box box = TurnedSweep.bodyBox(boxUp(hold), hold.feet, dimensions.width(), dimensions.height());
        AABB around = box.bounds().inflate(0.1);
        List<BodyBoxes.Box> blocks = new ArrayList<>(parts(entity.level(), around).stream().map(BodyBoxes.Box::of).toList());
        blocks.addAll(worldNear(entity, hold, around));
        return blocks.isEmpty() || BodyBoxes.deepest(List.of(box), blocks) <= BigBoxes.CLEAR;
    }

    /**
     * Whether a held body's eyes are in a block that suffocates, among its ship's own blocks, as vanilla's {@code isInWall} asks of the
     * world's: a thin square across up, 0.8 of its width, at its eyes in the frame. Null when not held, for vanilla to answer.
     */
    @Nullable
    public static Boolean inWall(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        double across = entity.getBbWidth() * 0.8 / 2.0;
        double along = 0.5E-6;
        if (!TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            return inWallTurned(entity, hold.feet.add(boxUp(hold).scale(entity.getEyeHeight())), boxUp(hold), across, along);
        }
        Vec3 eyes = hold.feet.add(hold.upVector().scale(entity.getEyeHeight()));
        Direction.Axis axis = hold.up.getAxis();
        AABB box = new AABB(eyes.x - (axis == Direction.Axis.X ? along : across), eyes.y - (axis == Direction.Axis.Y ? along : across),
                eyes.z - (axis == Direction.Axis.Z ? along : across), eyes.x + (axis == Direction.Axis.X ? along : across),
                eyes.y + (axis == Direction.Axis.Y ? along : across), eyes.z + (axis == Direction.Axis.Z ? along : across));
        Level level = entity.level();
        for (BlockPos at : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX),
                Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && state.isSuffocating(level, at)) {
                for (AABB part : state.getCollisionShape(level, at).toAabbs()) {
                    if (part.move(at).intersects(box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Whether vanilla's in-a-block screen (the block's texture over the whole view) is wrong for {@code entity}: true when it is held and its
     * eyes in its frame are clear ({@link #eyeBlock}). Vanilla looks for that block at a body's world-upright eyes, which on a ceiling are in
     * the ceiling while the body looks into the room below (seen 2026-11-19). False when it is not held, or its eyes in its frame are in a
     * block: vanilla's screen stands.
     */
    public static boolean hidesBlockScreen(Entity entity) {
        java.util.Optional<BlockPos> block = eyeBlock(entity);
        return block != null && block.isEmpty();
    }

    /**
     * Where vanilla's in-a-block screen finds its block for a held body: looked for at its eyes in its frame as vanilla looks at a body's
     * world-upright eyes ({@code ScreenEffectRenderer.getOverlayBlock}: eight points, 0.8 of its width across its up and a tenth of its
     * scale along it, the first that is drawn and blocks the view), in its frame's coordinates (a ship's plot for a ship's). Empty when
     * those eyes are clear; null when it is not held, for vanilla to answer. The client's {@code ScreenEffectRendererMixin} draws by it,
     * so a held body whose eyes in its frame are in a block sees that block's screen though its world-upright eyes are clear, and one on a
     * ceiling looking into the room below sees none though those are in the ceiling (known issue, held-ceiling-screen, 2026-11-19).
     */
    @Nullable
    public static java.util.Optional<BlockPos> eyeBlock(Entity entity) {
        Hold hold = of(entity);
        Pose3dc pose = hold == null ? null : pose(entity.level(), hold.ship);
        if (pose == null) {
            return null;
        }
        Vec3 up = TurnedSweep.onAxis(hold.exactUp, hold.up) ? hold.upVector() : boxUp(hold);
        Vec3 eyes = hold.feet.add(up.scale(entity.getEyeHeight()));
        Vec3 a = up.cross(Math.abs(up.x) < 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 b = up.cross(a);
        double across = entity.getBbWidth() * 0.8 / 2.0;
        double along = 0.05 * (entity instanceof LivingEntity living ? living.getScale() : 1.0);
        Level level = entity.level();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 8; i++) {
            Vec3 point = eyes.add(a.scale((i & 1) == 0 ? -across : across)).add(up.scale((i & 2) == 0 ? -along : along))
                    .add(b.scale((i & 4) == 0 ? -across : across));
            at.set(point.x, point.y, point.z);
            BlockState state = level.getBlockState(at);
            if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.INVISIBLE && state.isViewBlocking(level, at)) {
                return java.util.Optional.of(at.immutable());
            }
        }
        return java.util.Optional.empty();
    }

    /** {@link #inWall} for a body off its face's axis (plan step 3.2d): the thin square at its eyes is turned to its box's up. */
    private static boolean inWallTurned(Entity entity, Vec3 eyes, Vec3 up, double across, double along) {
        BodyBoxes.Box square = new BodyBoxes.Box("eyes", new org.joml.Vector3d(eyes.x, eyes.y, eyes.z), new org.joml.Vector3d(across, along, across),
                TurnedSweep.turnTo(up));
        AABB around = square.bounds();
        Level level = entity.level();
        for (BlockPos at : BlockPos.betweenClosed(Mth.floor(around.minX), Mth.floor(around.minY), Mth.floor(around.minZ), Mth.floor(around.maxX),
                Mth.floor(around.maxY), Mth.floor(around.maxZ))) {
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && state.isSuffocating(level, at)) {
                for (AABB part : state.getCollisionShape(level, at).toAabbs()) {
                    if (BodyBoxes.push(square, BodyBoxes.Box.of(part.move(at))).isPresent()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * What each field pulls {@code entity} with, in its frame (its ship's, or the world's own for one on world blocks), and which way is up
     * for it there: a plane field's face, a point field's nearest, and a point field's way exactly, away from its centre. {@code fields}
     * need only be those that reach its centre ({@code GravityFields.at}).
     */
    private static List<HoldRule.Pull> pulls(Level level, List<com.voidreclaimer.space.GravityFields.Field> fields, Entity entity) {
        return pulls(level, fields, centre(entity));
    }

    /** {@link #pulls(Level, List, Entity)} for a body whose middle is {@code at}. */
    private static List<HoldRule.Pull> pulls(Level level, List<com.voidreclaimer.space.GravityFields.Field> fields, Vec3 at) {
        List<HoldRule.Pull> out = new ArrayList<>();
        for (com.voidreclaimer.space.GravityFields.Field field : fields) {
            Vec3 pull = field.pull(at);
            if (pull.lengthSqr() == 0.0) {
                continue;
            }
            // A field on the world's own blocks holds in the world's frame (plan step 3.3), whose coordinates are the world's.
            UUID frame = field.ship() == null ? WORLD : field.ship();
            // A field that pushes (a negative strength) holds to the far surface: its down is out of the generator's face.
            Direction up = field.strength() < 0.0 ? field.facing().getOpposite() : field.facing();
            if (field.mode() == com.voidreclaimer.space.GravityMode.POINT) {
                Pose3dc pose = pose(level, frame);
                if (pose == null) {
                    continue;
                }
                Vec3 away = pose.transformNormalInverse(pull.scale(-1.0));
                up = HoldRule.nearestUp(away.x, away.y, away.z);
                out.add(new HoldRule.Pull(frame, up, pull.length(), away));
                continue;
            }
            out.add(new HoldRule.Pull(frame, up, pull.length()));
        }
        return out;
    }

    /**
     * What each spinning ship pulls {@code entity} with in its own frame (plan Phase 5, {@code SpinFields}): outward from its axis, so the
     * body's up there is toward the axis, exactly, and the face of the ship nearest that.
     */
    private static List<HoldRule.Pull> spinPulls(Level level, Entity entity) {
        Hold hold = of(entity);
        return spinPulls(level, centre(entity), hold == null ? null : hold.ship, hold == null ? null : hold.up);
    }

    /** {@link #spinPulls(Level, Entity)} for a body whose middle is {@code at}, held on face {@code heldUp} of frame {@code heldShip} (both null: not held). */
    private static List<HoldRule.Pull> spinPulls(Level level, Vec3 at, @Nullable UUID heldShip, @Nullable Direction heldUp) {
        List<com.voidreclaimer.space.SpinFields.Spun> spun = com.voidreclaimer.space.SpinFields.at(level, at);
        if (spun.isEmpty()) {
            return List.of();
        }
        List<HoldRule.Pull> out = new ArrayList<>();
        double least = com.voidreclaimer.Config.SPIN_HOLD_SHARE.get() * com.voidreclaimer.space.GravityField.NORMAL;
        for (com.voidreclaimer.space.SpinFields.Spun one : spun) {
            Pose3dc pose = pose(level, one.ship());
            boolean heldThere = heldShip != null && heldShip.equals(one.ship());
            // A weak pull only pushes: a ship that is steering, not spinning for gravity, does not take hold of its crew.
            if (pose == null || !HoldRule.spinHolds(one.pull().length(), least, heldThere)) {
                continue;
            }
            Vec3 away = pose.transformNormalInverse(one.pull().scale(-1.0));
            out.add(new HoldRule.Pull(one.ship(), HoldRule.spinUp(away.x, away.y, away.z, heldThere ? heldUp : null), one.pull().length(), away));
        }
        return out;
    }

    /**
     * Sets a held body's up exactly ({@link Hold#exactUp}) from the fields of its own frame, its ship's pulling toward that face, as
     * the rule would ({@link HoldRule#frameFor}); left as it was where none of them reaches it now. The server's rule does this each tick
     * ({@link #decide}); a client does it before each move, so a body walking round a point field turns smoothly between the server's
     * word, its own player most of all (told only when its frame changes). Which frame holds it stays the server's to say.
     */
    public static void refreshUp(Entity entity, Hold hold) {
        List<HoldRule.Pull> own = new ArrayList<>();
        for (HoldRule.Pull pull : pulls(entity.level(), com.voidreclaimer.space.GravityFields.at(entity.level(), centre(entity)), entity)) {
            if (pull.ship().equals(hold.ship) && pull.up() == hold.up) {
                own.add(pull);
            }
        }
        if (own.isEmpty() && hold.spin) {
            // Held by the ship's spin, the server says (Hold.spin): its up is toward the axis. Not for a body a field holds whose field
            // this side misses at its edge, which keeps the up it has.
            for (HoldRule.Pull pull : spinPulls(entity.level(), entity)) {
                if (pull.ship().equals(hold.ship) && pull.up() == hold.up) {
                    own.add(pull);
                }
            }
        }
        HoldRule.Frame frame = HoldRule.frameFor(own, null);
        if (frame != null) {
            hold.exactUp = frame.exact();
        }
    }

    /**
     * The world itself as a frame (plan step 3.3): a body held in it stands along any face of the world's own blocks, or round a point
     * field on them, where no ship is. It is always here, never moves, and its coordinates are the world's.
     */
    public static final UUID WORLD = com.voidreclaimer.api.event.BodyHoldEvent.WORLD;
    private static final Pose3dc WORLD_POSE = new dev.ryanhcode.sable.companion.math.Pose3d();

    /** Whether {@code frame} is the world's own ({@link #WORLD}), not a ship's. */
    public static boolean isWorld(UUID frame) {
        return WORLD.equals(frame);
    }

    /**
     * Where the frame {@code id} is now: its ship's pose this tick, or no turn and no shift for the world's own ({@link #WORLD}). Null
     * when its ship isn't here.
     */
    @Nullable
    public static Pose3dc pose(Level level, UUID id) {
        if (WORLD.equals(id)) {
            return WORLD_POSE;
        }
        SubLevel ship = ship(level, id);
        return ship == null ? null : ship.logicalPose();
    }

    /**
     * The vessel a held body goes with: its frame's ship, or, held in the world's own frame ({@link #WORLD}), the ship whose deck it
     * stands on and rides ({@link #rideDeck}; the owner's answer {@code n1129l-away-world-held-deck}: it rides the vessel, so it goes
     * where the vessel goes). Null when it is held by none, or held to the world off any deck.
     */
    @Nullable
    public static SubLevel vesselOf(Entity entity) {
        Hold hold = of(entity);
        if (hold == null) {
            return null;
        }
        if (isWorld(hold.ship)) {
            return hold.deck == null ? null : ship(entity.level(), hold.deck);
        }
        return ship(entity.level(), hold.ship);
    }

    /** The ship {@code id} where it is loaded and not removed; null for the world's own frame ({@link #WORLD}) too, which is no ship. */
    @Nullable
    public static SubLevel ship(Level level, UUID id) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        SubLevel ship = container == null ? null : container.getSubLevel(id);
        return ship == null || ship.isRemoved() ? null : ship;
    }

    /** One tick of a held living body, in place of vanilla's travel: the pull, grip on the ground, then the sweep. */
    public static void travel(LivingEntity entity) {
        Hold hold = of(entity);
        if (hold == null) {
            return;
        }
        Pose3dc pose = pose(entity.level(), hold.ship);
        if (pose == null) {
            lost(entity);
            return;
        }
        long start = System.nanoTime();
        beginUp(hold, entity.tickCount);
        if (entity.level().isClientSide()) {
            // The rule that keeps it up to date runs on the server; the client's own player hears from it only when its frame changes.
            refreshUp(entity, hold);
        }
        // A knock, a push or an explosion since the last tick changed the body's speed in the world: that change goes into the frame too.
        Vec3 outside = entity.getDeltaMovement().subtract(hold.writtenSpeed);
        if (knocked(outside)) {
            Vec3 inFrame = pose.transformNormalInverse(outside);
            hold.velocity = hold.velocity.add(inFrame);
            hold.noteKnock(inFrame, entity.level().getGameTime());
        }
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            walkPlayer(player, hold, pose);
            if (hold.look != null && of(player) == hold) {
                // Its box may have turned in that move: the look goes with it now, not a tick behind its eyes.
                carryLook(hold);
                face(player, pose, hold, false);
            }
            if (!player.level().isClientSide()) {
                cost(System.nanoTime() - start);
            }
            return;
        }
        rideDeck(entity, hold, true);
        Vec3 up = moveUp(hold);
        Vec3 velocity = hold.velocity.add(up.scale(-hold.pull));
        Vec3 normal = up.scale(velocity.dot(up));
        if (hold.walk.lengthSqr() > 0.0) {
            // Walking sets the speed across up, as a vanilla walk settles at its pace; a walk's own share along up is dropped.
            velocity = normal.add(hold.walk.subtract(up.scale(hold.walk.dot(up))));
        } else if (hold.grounded) {
            velocity = HeldWalk.groundFriction(velocity, up);
        }
        Vec3 feetBefore = hold.feet;
        boolean stoodBefore = hold.grounded;
        // On a ladder in its frame a mob climbs as a walking player does (climbSweep) and as vanilla's mobs do: its speed capped going in,
        // its fall forgotten, and up the ladder after the move when it walks into something (known issue L38: it stood at the ladder's foot).
        Vec3 climbUp = fieldUp(hold);
        boolean climbing = climbing(entity, hold);
        if (climbing) {
            hold.localFall = 0.0;
            velocity = HeldWalk.climb(velocity, climbUp, false);
        }
        hold.sweptDown = Math.max(0.0, -velocity.dot(fieldUp(hold)));
        hold.velocity = sweep(entity, hold, velocity, entity.maxUpStep(), true);
        if (entity.horizontalCollision && climbing(entity, hold)) {
            hold.velocity = HeldWalk.climbUp(hold.velocity, climbUp);
        }
        Vec3 moved = hold.feet.subtract(feetBefore);
        fallAndStep(entity, hold, moved, stoodBefore);
        noteDeck(entity, hold, true);
        place(entity, pose, hold, true);
        if (!entity.level().isClientSide()) {
            turnWithFrame(entity, pose, hold);
        }
        cost(System.nanoTime() - start);
    }

    /**
     * Turns a held mob's or shell's world yaw by its ship's turn about the frame's up since its last tick, so on a deck
     * that spins about its up it turns with the deck, as a player's look does ({@link #face}); before, it kept facing the same way in the
     * world while the deck turned under it (Held bodies 2.6, 2026-11-08). Its own turning (a mob's AI) adds to it. The world's frame never
     * turns. Server only: the client is sent the yaw.
     */
    static void turnWithFrame(LivingEntity entity, Pose3dc pose, Hold hold) {
        Quaterniond now = new Quaterniond(pose.orientation());
        Quaterniond last = hold.lastTurn;
        hold.lastTurn = now;
        if (last == null) {
            return;
        }
        // The turn since the last tick, in the world (now = delta * last), and its twist about the frame's up there.
        Quaterniond delta = new Quaterniond(now).mul(new Quaterniond(last).conjugate());
        if (delta.w < 0.0) {
            delta.set(-delta.x, -delta.y, -delta.z, -delta.w);
        }
        Vec3 up = pose.transformNormal(hold.upVector()).normalize();
        double twist = 2.0 * Math.atan2(delta.x * up.x + delta.y * up.y + delta.z * up.z, delta.w);
        if (Math.abs(twist) < 1.0E-9) {
            return;
        }
        // Vanilla's yaw goes the other way round its up from a right-handed turn.
        float degrees = (float) -Math.toDegrees(twist);
        // The body and head follow the yaw by vanilla's own turning (seen in the test).
        entity.setYRot(entity.getYRot() + degrees);
    }

    /**
     * A player's tick in its frame, on its own client: its keys walk it across up with vanilla's numbers ({@link HeldWalk}), the way it
     * looks laid flat onto the floor, and the move goes to the server in the ship's coordinates. A real player's server never runs this
     * ({@code LivingEntityTravelMixin}): it takes the move ({@link #acceptMove}). A test's player, which has no client, is walked here on
     * the server, which then works out its falls and steps itself.
     */
    private static void walkPlayer(net.minecraft.world.entity.player.Player player, Hold hold, Pose3dc pose) {
        Vec3 up = moveUp(hold);
        if (hold.lookFrom != null) {
            // A crossing's word: the view it has now, measured by the hull's orientation the exact turn started from (CrewLook).
            CrewLook.take(hold, player.getViewVector(1.0f), player.getYRot(), boxUp(hold), walksInFrame(player), player.isPassenger());
        }
        if (hold.look != null) {
            carryLook(hold);
            // The ship turned since the last tick: the look stays where it was in the frame, and the way on is the look's own yaw.
            face(player, pose, hold, false);
            hold.forward = FrameLook.look(lookBasis(hold), hold.look.yaw(), 0.0f);
        } else {
            hold.forward = HeldWalk.forward(pose.transformNormalInverse(player.getViewVector(1.0f)), pose.transformNormalInverse(player.getUpVector(1.0f)), up,
                    hold.forward);
        }
        rideDeck(player, hold, true);
        // A parked big body doesn't walk or climb: it falls to its deck and rides.
        boolean parked = bigBody(player, hold) != null;
        Vec3 wish = parked ? Vec3.ZERO : HeldWalk.wish(hold.forward, up, player.zza, player.xxa);
        double friction = friction(player, hold);
        // Vanilla's speed in the air for a player who isn't flying.
        double airSpeed = player.isSprinting() ? 0.025999999 : 0.02;
        Vec3 feetBefore = hold.feet;
        boolean stoodBefore = hold.grounded;
        hold.velocity = HeldWalk.step(hold.velocity, wish, up, stoodBefore, friction, player.getSpeed(), airSpeed, hold.pull,
                velocity -> parked ? sweep(player, hold, velocity, 0.0, true) : climbSweep(player, hold, velocity, stoodBefore));
        if (!player.level().isClientSide()) {
            fallAndStep(player, hold, hold.feet.subtract(feetBefore), stoodBefore);
            hold.moves++;
        }
        noteDeck(player, hold, true);
        place(player, pose, hold, true);
        if (player.level().isClientSide()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                    new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, hold.feet, hold.velocity, hold.sweptUp));
        }
    }

    /**
     * A walking player's move, on a ladder as vanilla's climbs one along the frame's up (plan step 2.8): its speed capped going in, held
     * still along up while sneaking, and up the ladder after the move when it pushes into something or holds jump. Its fall is forgotten.
     */
    private static Vec3 climbSweep(net.minecraft.world.entity.player.Player player, Hold hold, Vec3 velocity, boolean stood) {
        Vec3 up = fieldUp(hold);
        boolean climbing = climbing(player, hold);
        if (climbing) {
            hold.localFall = 0.0;
            velocity = HeldWalk.climb(velocity, up, player.isShiftKeyDown());
        }
        Vec3 kept = walkSweep(player, hold, velocity, stood);
        boolean pushing = player.horizontalCollision || ((com.voidreclaimer.mixin.LivingEntityJumpingAccessor) player).void_reclaimer$jumping();
        return pushing && climbing(player, hold) ? HeldWalk.climbUp(kept, up) : kept;
    }

    /**
     * Whether a held body is on a ladder in its frame: the block its feet are in, in the ship's coordinates, is one a living thing climbs
     * (NeoForge's {@code isLadder}), standing square to the frame's up. Vanilla's own check looks at the world block where the body is
     * drawn, never a ship's. A parked big body climbs none, a player's or a shell's alike: it falls to its deck and rides (a player's
     * walk never asks for one; a mob's move does, since {@code held-mob-climbs}). A wall climber ({@code #void_reclaimer:held_wall_climbers},
     * spiders by default) also climbs whatever wall its last move ran into across its frame's up, as vanilla's spider climbs from its
     * own last move (known issue L38).
     */
    static boolean climbing(LivingEntity entity, Hold hold) {
        if (entity.isSpectator() || hold.big()) {
            return false;
        }
        if (entity.horizontalCollision && entity.getType().is(com.voidreclaimer.registry.ModTags.HELD_WALL_CLIMBERS)) {
            return true;
        }
        BlockPos at = BlockPos.containing(hold.feet.add(fieldUp(hold).scale(1.0E-3)));
        BlockState state = entity.level().getBlockState(at);
        if (!state.isLadder(entity.level(), at, entity)) {
            return false;
        }
        Direction facing = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) : null;
        return HeldWalk.climbsAlong(facing, hold.up);
    }

    /**
     * A walking player's own move among its frame's blocks and the others near it. A sneaking one stops at an edge as vanilla's does (plan
     * step 2.8, {@link FrameSweep#backOff}), either's blocks being floor under it, and as vanilla's the back-off cuts the move, not the
     * speed: only a block's stop takes the speed.
     */
    private static Vec3 walkSweep(net.minecraft.world.entity.player.Player player, Hold hold, Vec3 velocity, boolean stood) {
        double step = player.maxUpStep();
        // The edge stop is the axis's only: off it a sneaking player walks off edges as anyone else (a known issue, plan step 3.2c).
        if (!player.isShiftKeyDown() || !TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            return sweep(player, hold, velocity, step, true);
        }
        AABB box = FrameSweep.bodyBox(hold.up, hold.feet, player.getBbWidth(), player.getBbHeight());
        List<BodyBoxes.Box> world = worldNear(player, hold, TurnedSweep.reach(box, velocity, step).inflate(BodyBoxes.MOST_PUSH));
        if (!world.isEmpty()) {
            // Their floor can lean, where a cut move still slides: the stop and the sweep go together (EdgeStop).
            return worldSweep(player, hold, hold.upVector(), velocity, step, true, false, true, world);
        }
        Vec3 move = FrameSweep.backOff(box, parts(player.level(), box.expandTowards(velocity).inflate(step + 0.1)), velocity, hold.up, step, stood);
        Vec3 kept = sweep(player, hold, move, step, true);
        return new Vec3(EdgeStop.heldBack(velocity.x, move.x, kept.x), EdgeStop.heldBack(velocity.y, move.y, kept.y),
                EdgeStop.heldBack(velocity.z, move.z, kept.z));
    }

    /**
     * A held player's mouse turn, in degrees (vanilla's {@code Entity.turn} times 0.15): it turns the look about the frame's up, whose
     * pitch stops at the frame's own ±90, and the world yaw and pitch follow (plan step 2.2). False, for vanilla to turn it, unless the
     * player is held in a frame it walks in, rides nothing, and the client has the ship.
     */
    public static boolean turnLook(net.minecraft.world.entity.player.Player player, double yaw, double pitch) {
        Hold hold = of(player);
        // A rider turns its seat with vanilla's turn (onPassengerTurned), so a seated player is left to it.
        if (hold == null || player.isPassenger() || !walksInFrame(player)) {
            return false;
        }
        Pose3dc pose = pose(player.level(), hold.ship);
        if (pose == null) {
            return false;
        }
        carryLook(hold);
        // A crossing's word not yet taken (CrewLook): the view is measured by the hull's orientation its exact turn started from.
        Vec3 view = player.getViewVector(1.0f);
        Vec3 inFrame = hold.look == null && hold.lookFrom != null ? CrewLook.inFrame(hold.lookFrom, view) : pose.transformNormalInverse(view);
        hold.lookFrom = null;
        FrameLook.Angles look = hold.look != null ? hold.look : FrameLook.fromLook(lookBasis(hold), inFrame, player.getYRot());
        hold.look = FrameLook.turn(look, yaw, pitch);
        face(player, pose, hold, true);
        return true;
    }

    /**
     * A crossing's exact turn finds {@code player} held in {@code ship}'s frame (the hold took it back before the turn, out in deep space):
     * its own client is told the ship's orientation the turn starts from, {@code before}'s ({@code HeldStatePayload.lookFrom}, a
     * marks-only word, the only one with it). Its hold there, if it has no look of its own (its mouse has not turned one) and its player
     * walks in its frame and rides nothing, as the mouse's turn asks ({@link #turnLook}), measures the view the player has at its next tick
     * by it and takes that look ({@link CrewLook}), so the hold carries the view through the turn as it carries one the mouse turned
     * ({@link #face}) and it ends looking where it looked in the ship's frame, not off by the hull's turn (idea n1201f-reheld-crew-look,
     * known issue tilted-crew-view). A big body parked by its boxes too, whose look the mouse turns as any; one riding is not told.
     * Nothing is set on the server's copy of the hold: a real player's look is its client's, which the server never hears (the reviewer
     * of reheld-crew-look). True if told. Server only.
     */
    public static boolean lookAlong(net.minecraft.server.level.ServerPlayer player, UUID ship, Pose3dc before) {
        Hold hold = of(player);
        // A rider is left to its seat (a Helm's turns it with the hull, ShipPortalTravel.turnCrew), as the mouse leaves it to vanilla.
        if (hold == null || !hold.ship.equals(ship) || player.isPassenger()) {
            return false;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload(player, hold).onlyMark().withLookFrom(before.orientation()));
        return true;
    }

    /**
     * The basis a held body's look ({@link Hold#look}) is measured in (plan step 3.2d): its face's own on the axis, as before, and off it
     * that basis leaning to the up its box stood along when the look was last carried. The draw and the camera read the look by this.
     */
    public static FrameLook.Basis lookBasis(Hold hold) {
        return FrameLook.basis(hold.up, hold.lookUp == null ? hold.upVector() : hold.lookUp);
    }

    /** The up a held body's box stands along as it is drawn {@code partial} of the way through this tick ({@link FrameLook#between}). */
    public static Vec3 drawnUp(Entity entity, Hold hold, float partial) {
        return drawnUp(hold, entity.tickCount, partial);
    }

    /** {@link #drawnUp(Entity, Hold, float)} for a body at its own tick {@code tick}. */
    static Vec3 drawnUp(Hold hold, int tick, float partial) {
        // Only a body whose own tick ran this tick (travel) has an up to come from: any other is drawn at its up now.
        return FrameLook.between(hold.boxUpTick == tick ? hold.boxUpBefore : null, drawnTo(hold, tick), partial);
    }

    /** The up the frames of a body's tick {@code tick} lean to: its box's, or in the tick it went over an edge in the one it had before. */
    private static Vec3 drawnTo(Hold hold, int tick) {
        return hold.edgeUp != null && hold.edgeUpTick == tick ? hold.edgeUp : boxUp(hold);
    }

    /**
     * A held body's tick {@code tick} begins: its frames are drawn from the up the last tick's were drawn to. In the tick after an edge that
     * is the old face's hold's ({@link Hold#edgeUp}), not the new one's, whose up is still the server's word, a tick or two of the walk old.
     */
    static void beginUp(Hold hold, int tick) {
        hold.boxUpBefore = drawnTo(hold, tick - 1);
        hold.boxUpTick = tick;
    }

    /** {@link #lookBasis} as it is drawn {@code partial} of the way through this tick: leaning to {@link #drawnUp}. */
    public static FrameLook.Basis drawnBasis(Entity entity, Hold hold, float partial) {
        return FrameLook.basis(hold.up, drawnUp(entity, hold, partial));
    }

    /**
     * A held body's look as it is drawn {@code partial} of the way through this tick, measured in {@link #drawnBasis}: the look carried
     * back from the up it is measured about to the drawn one, so the view turns smoothly with the frame between ticks. Null with no look.
     */
    @Nullable
    public static FrameLook.Angles drawnLook(Entity entity, Hold hold, float partial) {
        if (hold.look == null) {
            return null;
        }
        FrameLook.Basis from = lookBasis(hold);
        FrameLook.Basis to = drawnBasis(entity, hold, partial);
        return from.up().equals(to.up()) ? hold.look : FrameLook.carry(from, to, hold.look);
    }

    /**
     * Brings a held body's look to the up its box stands along now ({@link #boxUp}), before it is read or turned (plan step 3.2e): the
     * look is carried by the least turn between the two ups ({@link FrameLook#carry}), so walking round a ball doesn't swing it.
     */
    static void carryLook(Hold hold) {
        Vec3 up = boxUp(hold);
        if (hold.look != null && hold.lookUp != null && !up.equals(hold.lookUp)) {
            hold.look = FrameLook.carry(FrameLook.basis(hold.up, hold.lookUp), FrameLook.basis(hold.up, up), hold.look);
        }
        hold.lookUp = up;
    }

    /**
     * A body that goes over to another face of the frame it is held in keeps its look: {@code to}, the new hold, starts with the look
     * {@code from} had, measured about the new face, so the carry ({@link #carryLook}) goes on across an edge without missing a tick.
     * Another frame's hold starts with none, and takes the world's view at the next mouse turn. {@code tick} is the body's own tick now.
     */
    static void keepLook(@javax.annotation.Nullable Hold from, Hold to, int tick) {
        if (from == null || !from.ship.equals(to.ship)) {
            return;
        }
        // A crossing's word not yet taken (CrewLook) goes over with it: it is the ship's orientation, whatever the face.
        to.lookFrom = from.look == null ? from.lookFrom : null;
        // The up it stood along as this tick began goes over too, so the frames of the tick it crosses an edge in are drawn from there.
        to.boxUpBefore = from.boxUpBefore;
        to.boxUpTick = from.boxUpTick;
        // And the up they lean to: the new hold's own is the server's word, behind a walking client's.
        to.edgeUp = drawnTo(from, tick);
        to.edgeUpTick = tick;
        if (from.look == null) {
            return;
        }
        Vec3 up = from.lookUp == null ? from.upVector() : from.lookUp;
        Vec3 look = FrameLook.look(lookBasis(from), from.look.yaw(), from.look.pitch());
        to.lookUp = up;
        to.look = FrameLook.fromLook(FrameLook.basis(to.up, up), look, from.look.yaw());
    }

    /**
     * Sets a held player's world yaw and pitch to its look in the frame, through {@code pose}, so vanilla's raycasts go where it looks.
     * {@code turned}: a mouse turn moves last frame's angles by as much, as vanilla's does, so the turn isn't smeared across frames.
     */
    static void face(net.minecraft.world.entity.player.Player player, Pose3dc pose, Hold hold, boolean turned) {
        Vec3 world = pose.transformNormal(FrameLook.look(lookBasis(hold), hold.look.yaw(), hold.look.pitch()));
        FrameLook.Angles angles = FrameLook.world(world, player.getYRot());
        float yaw = angles.yaw() - player.getYRot();
        float pitch = angles.pitch() - player.getXRot();
        player.setYRot(angles.yaw());
        player.setXRot(angles.pitch());
        player.setYHeadRot(angles.yaw());
        if (turned) {
            player.yRotO += yaw;
            player.xRotO += pitch;
        }
    }

    /** The friction of the block under the feet in the frame, as vanilla reads the block half a block under them. */
    private static double friction(LivingEntity entity, Hold hold) {
        BlockPos under = BlockPos.containing(hold.feet.subtract(fieldUp(hold).scale(0.500001)));
        BlockState state = entity.level().getBlockState(under);
        return state.isAir() ? 0.6 : state.getFriction(entity.level(), under, entity);
    }

    /**
     * A held body's jump, from {@code jumpFromGround}, which a held body never runs the vanilla way: a player jumps along its frame's up,
     * with vanilla's power read from the block under its feet in the frame (honey damps it), and the jump is posted as vanilla's is; a mob
     * doesn't jump. A real player's server hears of the jump from the client's moves, as vanilla's does: the speed it sets there is the
     * client's next move's to replace.
     */
    public static void jump(LivingEntity entity) {
        Hold hold = of(entity);
        if (hold == null || !(entity instanceof net.minecraft.world.entity.player.Player player) || !hold.grounded || hold.big()) {
            return;
        }
        double power = entity.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) * jumpFactor(entity, hold)
                + entity.getJumpBoostPower();
        if (power > 1.0E-5) {
            hold.velocity = HeldWalk.jump(hold.velocity, moveUp(hold), true, power, hold.forward, player.isSprinting());
            net.neoforged.neoforge.common.CommonHooks.onLivingJump(entity);
        }
    }

    /**
     * A held slime's or magma cube's hop, from their own {@code jumpFromGround}s ({@code HeldSlimeHopMixin}, {@code HeldMagmaHopMixin}),
     * which set the world's up speed to {@code power} and never reach {@link #jump}: the speed along the frame's up is set to it instead,
     * as vanilla's sets the world's, so on a turned deck it hops along the deck's up. Other held mobs don't jump. False when not held, and
     * vanilla's hop goes ahead.
     */
    public static boolean hop(LivingEntity entity, double power) {
        Hold hold = of(entity);
        if (hold == null) {
            return false;
        }
        if (hold.grounded) {
            Vec3 up = moveUp(hold);
            hold.velocity = hold.velocity.subtract(up.scale(hold.velocity.dot(up))).add(up.scale(power));
        }
        return true;
    }

    /** Vanilla's jump factor of the block at the feet, or of the one under them when that one has none of its own, in the frame. */
    private static double jumpFactor(LivingEntity entity, Hold hold) {
        BlockPos at = BlockPos.containing(hold.feet);
        double here = entity.level().getBlockState(at).getBlock().getJumpFactor();
        BlockPos under = BlockPos.containing(hold.feet.subtract(fieldUp(hold).scale(0.500001)));
        return here == 1.0 ? entity.level().getBlockState(under).getBlock().getJumpFactor() : here;
    }

    /** The most a held player's feet may move in a tick: past a long fall at normal pull (vanilla's drag caps it near 3.9). */
    public static final double MOST_MOVE = 5.0;
    /** The most moving a held player may have banked, in blocks: {@link #MOST_MOVE} a tick builds up to this, for moves that come bunched. */
    public static final double MOST_BANKED = 4 * MOST_MOVE;
    /** A move the server takes this far short of the claim is sent back to the player, which goes on from where the server has it. */
    public static final double CORRECT_OVER = 0.01;
    /** How far the server looks under a player's feet, along down, to see whether it stands. */
    private static final double GROUND_PROBE = 0.01;

    /**
     * On the server: a held player's move in its frame ({@link com.voidreclaimer.network.HeldMovePayload}). The body's box is swept from
     * where the server has its feet to where the player says they are, among the ship's blocks, so a claim into a wall stops at it; a claim
     * for another frame, further than {@link #MOST_MOVE}, or with a number that is not finite, is not taken. Falls hurt and steps sound here, on the server. A move taken short
     * is sent back.
     */
    public static void acceptMove(net.minecraft.server.level.ServerPlayer player, com.voidreclaimer.network.HeldMovePayload payload) {
        Hold hold = of(player);
        if (hold == null) {
            // A move from before the server let go: the let-go is on its way to the client.
            return;
        }
        Pose3dc pose = pose(player.level(), hold.ship);
        if (pose == null) {
            lost(player);
            return;
        }
        if (!Double.isFinite(payload.feet().lengthSqr()) || !Double.isFinite(payload.velocity().lengthSqr())) {
            // NaN passes every "longer than" check below, and would leave the bank and the feet NaN, so every later claim would pass too.
            correct(player, hold);
            return;
        }
        if (!hold.ship.equals(payload.ship()) || hold.up != payload.up()) {
            // A move still on its way from the frame the body just left: refused before its up can touch the new hold's box, which
            // starts at the server's own exact up, as the client's new hold does.
            correct(player, hold);
            return;
        }
        // For debug held: how far its client's claimed up is from the server's exact up, taken or not (the reviewer's count).
        hold.noteClaimedUp(payload.sweptUp());
        // Asked once, first: a body that lost its boxes stops being parked here, before any of the move is measured.
        boolean parked = bigBody(player, hold) != null;
        if (!parked && !TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            // The client turned its box before it moved (turnedSweep): the claim is from where that left it. It says which up it turned
            // to: the server's own exact up is from its last tick, a move behind when moves come bunched.
            turnBox(player, hold, HoldRule.claimedUp(payload.sweptUp(), hold.exactUp));
        }
        // So did its push out of the world's blocks (worldSweep): measured from where that left it too.
        pushFromWorld(player, hold, parked ? hold.upVector() : boxUp(hold));
        Vec3 claimed = payload.feet().subtract(hold.feet);
        // Moving builds up at MOST_MOVE a tick to MOST_BANKED, so moves that come bunched after a stall are taken, and no more than that.
        long tick = player.level().getGameTime();
        hold.banked = Math.min(MOST_BANKED, hold.banked + MOST_MOVE * Math.max(0L, tick - hold.bankedTick));
        hold.bankedTick = tick;
        if (claimed.length() > MOST_MOVE || claimed.length() > hold.banked) {
            correct(player, hold);
            return;
        }
        hold.banked -= claimed.length();
        Vec3 feetBefore = hold.feet;
        boolean stoodBefore = hold.grounded;
        sweep(player, hold, claimed, player.maxUpStep(), true, true);
        hold.grounded = stands(player, hold);
        Vec3 speed = payload.velocity();
        hold.velocity = speed.length() > MOST_MOVE ? speed.normalize().scale(MOST_MOVE) : speed;
        hold.risen = Math.max(hold.risen, hold.velocity.dot(hold.upVector()));
        if (hold.enteredDown < 0.0) {
            // Its first claim in this hold: less the tick of pull already in it, no more than its body could fly at, and no more than
            // the claim itself moved it down, so a body that claims a speed it isn't moving at brings nothing.
            double down = Math.min(-hold.velocity.dot(fieldUp(hold)) - hold.pull, Math.max(0.0, -claimed.dot(fieldUp(hold))) + hold.pull);
            // What it brought in, less that tick of pull: its speed, or taken again on the frame it left under two seconds ago, what that
            // hold brought and what changed since (BroughtIn).
            Vec3 brought = (hold.earlier == null ? hold.velocity : hold.earlier.brought(hold.velocity)).add(fieldUp(hold).scale(hold.pull));
            hold.brought = Double.isFinite(brought.lengthSqr()) ? brought : Vec3.ZERO;
            down = Math.min(down, -hold.brought.dot(fieldUp(hold)));
            hold.enteredDown = Double.isFinite(down) ? Math.max(0.0, Math.min(down, com.voidreclaimer.flight.Handling.of(player).maxSpeed() * 1.5)) : 0.0;
        }
        Vec3 moved = hold.feet.subtract(feetBefore);
        if (!hold.grounded && isWorld(hold.ship)) {
            moved = moved.add(fieldUp(hold).scale(deckSink(player, hold, moved)));
        }
        fallAndStep(player, hold, moved, stoodBefore);
        if (isWorld(hold.ship)) {
            // The deck it stands on, noted only (its client rides it): the server never walks a held player (LivingEntityTravelMixin), so
            // without this it never knew one, and a player held to the world's blocks on a deck was aboard no vessel (vesselOf), left
            // behind by the black hole's edge that took the vessel (found by its first test, 2026-11-30).
            noteDeck(player, hold, false);
        }
        place(player, pose, hold, false);
        hold.moves++;
        if (hold.feet.distanceTo(payload.feet()) > CORRECT_OVER) {
            correct(player, hold);
        }
    }

    /**
     * Whether a held body stands on something: a step down along its frame's down is stopped. Off its face's axis the step is along its
     * box's up, and it notes the face it stands on ({@link Hold#ground}); with the world's blocks near it, the step meets them too and the
     * face is noted on the axis as well.
     */
    private static boolean stands(Entity entity, Hold hold) {
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        if (big != null) {
            // Any one of its boxes resting is the body resting, along its face's axis.
            Vec3 along = hold.upVector();
            AABB near = bounds(big).inflate(GROUND_PROBE + 0.1);
            Vec3 down = along.scale(-GROUND_PROBE);
            Pose3dc pose = restPose(entity, hold);
            TurnedSweep.Swept probe;
            if (pose != null && hold.restProbe != null && hold.restProbe.holds(entity.level(), big, down, false, pose)) {
                probe = hold.restProbe.swept;
            } else {
                probe = TurnedSweep.sweep(along, big, parts(entity.level(), near), worldNear(entity, hold, near), down);
                // Kept only while its move rests too (bigSweep): for a body on the move it would be gathered again for nothing.
                hold.restProbe = pose != null && hold.rest != null ? RestSweep.of(entity.level(), big, down, false, pose, near, near, probe) : null;
            }
            hold.ground = probe.ground();
            return probe.grounded();
        }
        boolean onAxis = TurnedSweep.onAxis(hold.exactUp, hold.up);
        Vec3 up = boxUp(hold);
        AABB around = TurnedSweep.bodyBox(up, hold.feet, entity.getBbWidth(), entity.getBbHeight()).bounds().inflate(GROUND_PROBE + 0.1);
        List<BodyBoxes.Box> world = worldNear(entity, hold, around);
        if (!onAxis || !world.isEmpty()) {
            TurnedSweep.Swept probe = TurnedSweep.sweep(up, hold.feet, entity.getBbWidth(), entity.getBbHeight(), parts(entity.level(), around), world,
                    up.scale(-GROUND_PROBE));
            hold.ground = probe.ground();
            return probe.grounded();
        }
        hold.ground = null;
        AABB box = FrameSweep.bodyBox(hold.up, hold.feet, entity.getBbWidth(), entity.getBbHeight());
        Vec3 down = hold.upVector().scale(-GROUND_PROBE);
        return FrameSweep.sweep(box, parts(entity.level(), box.expandTowards(down).inflate(0.1)), down, hold.up, 0.0).grounded();
    }

    /**
     * Pushes a held body, standing along {@code up}, out of the world's blocks its ship's own motion carried into it (in the ship's
     * coordinates the world moves), a tick's push at most ({@link BodyBoxes#pushOut}); unless that would drive it deeper into its ship's own
     * blocks, as a ship rising into a world ceiling would: then the world passes through it, as it did before held bodies met the world.
     * The server pushes a player before it measures its move claim ({@link #acceptMove}), as its client pushed before moving, so the push
     * counts once.
     */
    private static void pushFromWorld(Entity entity, Hold hold, Vec3 up) {
        List<BodyBoxes.Box> body = boxes(entity, hold, up);
        AABB reach = bounds(body).inflate(BodyBoxes.MOST_PUSH + 0.1);
        // A parked big body at rest was pushed nowhere last time, by the same blocks: nowhere again (RestSweep).
        Pose3dc pose = hold.big() ? restPose(entity, hold) : null;
        if (pose != null && hold.restPush != null && hold.restPush.holds(entity.level(), body, Vec3.ZERO, false, pose)) {
            return;
        }
        Vec3 before = hold.feet;
        List<BodyBoxes.Box> world = worldNear(entity, hold, reach);
        if (!world.isEmpty()) {
            pushFromWorld(entity, hold, up, world);
        }
        // A push its ship's blocks refused read them too (BodyBoxes.deepest): they are in what it keeps.
        hold.restPush = pose != null && hold.feet.equals(before) ? RestSweep.of(entity.level(), body, Vec3.ZERO, false, pose, reach, reach, null) : null;
    }

    /**
     * The frame's pose where a held body's sweeps may be answered at rest ({@link RestSweep}): a big body's, held in a ship's frame. Null
     * for the world's own frame, whose other blocks are ships that move on their own, for a test's twin that never rests
     * ({@link Hold#neverRests}), and where the ship isn't here.
     */
    @Nullable
    private static Pose3dc restPose(Entity entity, Hold hold) {
        return hold.neverRests || isWorld(hold.ship) ? null : pose(entity.level(), hold.ship);
    }

    /** Why a parked big body's last sweep made anew left it with no rest ({@link Hold#noRest}), as {@code debug held} says it. */
    static final String NO_REST_YET = "no sweep yet since it was taken";
    static final String NO_REST_PUSHED = "its last sweep pushed it out of the world's blocks";
    static final String NO_REST_MOVED = "its last sweep moved it (moving)";
    static final String NO_REST_UNLOADED = "a chunk its last sweep read is not loaded here";

    /**
     * How many sweeps in a row a parked big body's rest has answered ({@link RestSweep}): 0 where its last sweep was made anew, -1 where it
     * is not held or has no rest. For tests and the bench.
     */
    public static int restAnswers(Entity entity) {
        Hold hold = of(entity);
        return hold == null || hold.rest == null ? -1 : hold.rest.answers();
    }

    /** The answers a parked big body's rest gives before its safety sweep ({@code RestSweep}), or {@code -1} for none: for tests. */
    public static int restLimit(Entity entity) {
        Hold hold = of(entity);
        return hold == null || hold.rest == null ? -1 : hold.rest.limit();
    }

    /** How many of a parked big body's sweeps were answered at rest on the server since {@link #resetCost}: for the bench. Server thread only. */
    public static long restAnswers() {
        return restAnswers;
    }

    private static void pushFromWorld(Entity entity, Hold hold, Vec3 up, List<BodyBoxes.Box> world) {
        // One box for most; a parked big body's several, pushed as one.
        List<BodyBoxes.Box> body = boxes(entity, hold, up);
        Vec3 push = BodyBoxes.pushOut(body, world);
        if (push.lengthSqr() == 0.0) {
            return;
        }
        List<BodyBoxes.Box> ship = parts(entity.level(), bounds(body).inflate(BodyBoxes.MOST_PUSH + 0.1)).stream().map(BodyBoxes.Box::of).toList();
        if (!ship.isEmpty() && BodyBoxes.deepest(TurnedSweep.shifted(body, push), ship) > BodyBoxes.deepest(body, ship) + 1.0E-7) {
            return;
        }
        hold.feet = hold.feet.add(push);
    }

    /**
     * The blocks near a held body that are not its frame's own, in its frame's coordinates: for a ship's frame the world's
     * ({@link #worldParts}; none where its ship isn't loaded), as a body held by a ship's field meets the world as well as its ship (the
     * owner's answer of 2026-11-09); for the world's frame the ships' near it ({@link #shipParts}), so a ship that moves into a body held
     * to the world's blocks pushes it aside, as it pushes one that isn't held, and a held body walks into a hull as into a wall (the
     * owner's answer of 2026-11-28, {@code n1128o-ship-meets-walker}).
     */
    private static List<BodyBoxes.Box> worldNear(Entity entity, Hold hold, AABB reach) {
        if (isWorld(hold.ship)) {
            // The world's own blocks are the frame's (parts): counted here as well, each would be met twice.
            return shipParts(entity.level(), reach);
        }
        Pose3dc pose = pose(entity.level(), hold.ship);
        return pose == null ? List.of() : worldParts(entity.level(), pose, reach);
    }

    /**
     * The blocks of every ship whose box meets {@code reach}, a box in the world's coordinates, as boxes in the world's coordinates: each
     * turned by its ship's turn and placed by its pose, as that side has it ({@link com.voidreclaimer.body.BoxCollision#onShip(Pose3dc,
     * AABB)}, as a body that isn't held meets them). A ship's blocks are in its plot, far from where it flies, so the world's own blocks
     * in {@code reach} are none of them. They are given no speed: a world-held body standing on one rides it by {@link #rideDeck} instead.
     */
    static List<BodyBoxes.Box> shipParts(Level level, AABB reach) {
        List<BodyBoxes.Box> out = List.of();
        for (SubLevel ship : shipsNear(level, reach)) {
            List<BodyBoxes.Box> parts = shipParts(level, ship, reach);
            if (parts.isEmpty()) {
                continue;
            }
            if (out.isEmpty()) {
                out = new ArrayList<>();
            }
            out.addAll(parts);
        }
        return out;
    }

    /**
     * For {@code debug held} (n1128f-debug-held-ships-near): how many blocks of ships a body held in the world's frame meets in
     * {@code reach}, a box in the world's coordinates, as {@link #worldNear} gathers them, and of how many ships: {parts, ships}. Read only.
     */
    static int[] shipsMet(Level level, AABB reach) {
        int parts = 0, ships = 0;
        for (SubLevel ship : shipsNear(level, reach)) {
            int met = shipParts(level, ship, reach).size();
            if (met > 0) {
                parts += met;
                ships++;
            }
        }
        return new int[] {parts, ships};
    }

    /** The ships whose box meets {@code reach}, a box in the world's coordinates, but those Sable has removed. */
    private static List<SubLevel> shipsNear(Level level, AABB reach) {
        List<SubLevel> out = new ArrayList<>();
        for (dev.ryanhcode.sable.companion.SubLevelAccess access : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getAllIntersecting(level,
                new dev.ryanhcode.sable.companion.math.BoundingBox3d(reach))) {
            if (access instanceof SubLevel ship && !ship.isRemoved()) {
                out.add(ship);
            }
        }
        return out;
    }

    /** {@link #shipParts(Level, AABB)} of one {@code ship}: its blocks in {@code reach}, as boxes in the world's coordinates. */
    private static List<BodyBoxes.Box> shipParts(Level level, SubLevel ship, AABB reach) {
        Pose3dc pose = ship.logicalPose();
        AABB around = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = pose.transformPositionInverse(new Vec3((corner & 1) == 0 ? reach.minX : reach.maxX, (corner & 2) == 0 ? reach.minY : reach.maxY,
                    (corner & 4) == 0 ? reach.minZ : reach.maxZ));
            AABB point = new AABB(at, at);
            around = around == null ? point : around.minmax(point);
        }
        List<AABB> parts = parts(level, around);
        if (parts.isEmpty()) {
            return List.of();
        }
        List<BodyBoxes.Box> out = new ArrayList<>(parts.size());
        for (AABB part : parts) {
            out.add(com.voidreclaimer.body.BoxCollision.onShip(pose, part));
        }
        return out;
    }

    /**
     * A body held to the world's blocks that stood on a ship's deck after its last move rides it (the owner's answer of 2026-11-28,
     * {@code n1128f-world-hold-on-deck}): before its own move it is carried as the deck's point under its feet moved since, by the ship's
     * pose then and now, so a deck that slides, turns, rises or sinks takes it along. The carry is swept among the world's own blocks only:
     * a world wall stops it, and the deck it rides never does. A carry of more than {@link #mostCarry} is a ship that jumped, not one that
     * flew, and is not taken. One that came onto the deck in its last tick has this first carry taken off its speed, which from here on is
     * its speed over the deck, as friction on the deck makes it (the reviewer's finding: else it slid on ahead by its old speed). One off
     * the deck in the air is carried by the speed it kept ({@link Hold#inherited}) instead, among the world's blocks and the ships': what a
     * wall stops of it is gone. Called at the start of a held body's tick, on the side that moves it: a player's and a mob it rides is
     * carried by its own client's copy of the deck's pose (known issue {@code held-rides-deck}). {@code own} false is a client's copy of a
     * body the server moves ({@link #placeOnClient}): it rides the deck, and its speed is left as the server last gave it. The rules for the
     * carry and the speeds are {@link DeckRide}'s, pure; this finds the deck and sweeps the boxes.
     */
    private static void rideDeck(Entity entity, Hold hold, boolean own) {
        boolean world = isWorld(hold.ship);
        boolean riding = DeckRide.riding(hold, world);
        Vec3 deckMoved = null;
        if (riding) {
            SubLevel ship = ship(entity.level(), hold.deck);
            if (ship != null && !ship.isRemoved()) {
                deckMoved = DeckRide.deckMoved(hold.deckPose, ship.logicalPose(), hold.feet);
            }
        }
        Vec3 carry = DeckRide.carry(hold, world, deckMoved, own, mostCarry(entity));
        if (carry.lengthSqr() == 0.0) {
            return;
        }
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        Vec3 up = big != null ? hold.upVector() : boxUp(hold);
        List<BodyBoxes.Box> body = boxes(entity, hold, up);
        AABB reach = bounds(body).expandTowards(carry).inflate(0.1);
        TurnedSweep.Swept carried = TurnedSweep.sweep(up, body, parts(entity.level(), reach), riding ? List.of() : shipParts(entity.level(), reach), carry,
                0.0, null, false);
        hold.feet = hold.feet.add(carried.move());
        DeckRide.carried(hold, riding, carried.move());
    }

    /** The longest carry a deck gives {@code entity} ({@link DeckRide#most}): further is a ship that jumped. */
    private static double mostCarry(Entity entity) {
        return DeckRide.most(entity instanceof net.minecraft.world.entity.player.Player, com.voidreclaimer.Config.SHIP_SPEED_LIMIT.get(), MOST_MOVE);
    }

    /**
     * Notes the ship's deck a body held to the world's blocks stands on after its move, and that ship's pose now, for {@link #rideDeck} at
     * its next tick. One that left a deck into the air (a jump, a walk off its edge) keeps the deck's last carry ({@link Hold#inherited}),
     * as a body jumping off a moving deck does. One that came onto a deck, from the air, the world's floor or another deck, has its speed
     * in the world as its own, the deck's next carry to be taken off it. One that landed on the world's floor from the air has the speed it
     * kept as its own, for the floor's friction to stop; one that stepped off a deck straight onto the world's floor keeps none.
     * {@code own} false only notes the deck ({@link #rideDeck}). The rules are {@link DeckRide#note}'s; this finds the deck.
     */
    private static void noteDeck(Entity entity, Hold hold, boolean own) {
        SubLevel under = hold.grounded && isWorld(hold.ship) ? deckUnder(entity, hold) : null;
        DeckRide.note(hold, under == null ? null : under.getUniqueId(), under == null ? null : under.logicalPose(), own);
    }

    /**
     * The ship whose deck is just under a held body's feet, along its frame's down, or null: the first of them, should two meet there. It
     * stands on that deck as {@link #stands} has a body stand, on a face within {@link TurnedSweep#STEEPEST} of its up: a hull's wall
     * leaning back a little is no deck (the reviewer's finding).
     */
    @javax.annotation.Nullable
    private static SubLevel deckUnder(Entity entity, Hold hold) {
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        Vec3 up = big != null ? hold.upVector() : boxUp(hold);
        List<BodyBoxes.Box> body = boxes(entity, hold, up);
        Vec3 down = up.scale(-GROUND_PROBE);
        AABB reach = bounds(body).expandTowards(down).inflate(0.1);
        for (SubLevel ship : shipsNear(entity.level(), reach)) {
            List<BodyBoxes.Box> parts = shipParts(entity.level(), ship, reach);
            if (!parts.isEmpty() && TurnedSweep.sweep(up, body, List.of(), parts, down).grounded()) {
                return ship;
            }
        }
        return null;
    }

    /** How far under a world-held player's feet, at most, a ship's deck is taken as the one its client stands on: its copy lags. */
    private static final double LAG_PROBE = 1.0;

    /**
     * How far a ship's deck within {@link #LAG_PROBE} under a world-held player's feet sank along its frame's down in a tick, no more than
     * the player's move went down ({@code moved}), or 0. Its client rides its own copy of the deck, which lags the server's: on a sinking
     * deck it stands a little above the server's, which then sees it fall all the way down and hurts it on landing (the reviewer's
     * finding). A fall is counted over that deck instead: the deck's sink is no fall.
     */
    private static double deckSink(Entity entity, Hold hold, Vec3 moved) {
        Vec3 fieldUp = fieldUp(hold);
        double went = -moved.dot(fieldUp);
        if (went <= 0.0) {
            return 0.0;
        }
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        Vec3 up = big != null ? hold.upVector() : boxUp(hold);
        List<BodyBoxes.Box> body = boxes(entity, hold, up);
        Vec3 probe = up.scale(-LAG_PROBE);
        AABB reach = bounds(body).expandTowards(probe).inflate(0.1);
        double sink = 0.0;
        for (SubLevel ship : shipsNear(entity.level(), reach)) {
            List<BodyBoxes.Box> parts = shipParts(entity.level(), ship, reach);
            if (!parts.isEmpty() && TurnedSweep.sweep(up, body, List.of(), parts, probe).grounded()) {
                sink = Math.max(sink, -com.voidreclaimer.body.ShipMotion.speedAt(entity.level(), ship, hold.feet).dot(fieldUp));
            }
        }
        return Double.isFinite(sink) ? Math.min(went, sink) : 0.0;
    }

    /**
     * {@link #sweep} where the world's blocks are near: the body's box, standing along {@code up}, moves among its ship's blocks and the
     * world's in one sweep ({@link TurnedSweep}), so neither can slide it into the other, and notes the face it stands on, which it is then
     * pressed onto ({@link #moveUp}): a world floor that leans in the ship's frame holds it still. First it is pushed out of any world block
     * its ship's own motion carried into it (in the ship's coordinates the world moves), a tick's push at most. It climbs a step as
     * {@link TurnedSweep} does. {@code edgeStop} is for a sneaking player's own move, stopped at an edge ({@link EdgeStop}).
     */
    private static Vec3 worldSweep(Entity entity, Hold hold, Vec3 up, Vec3 velocity, double step, boolean ownMove, boolean claim,
            boolean edgeStop, List<BodyBoxes.Box> world) {
        double width = entity.getBbWidth();
        double height = entity.getBbHeight();
        hold.sweptUp = up;
        if (!claim) {
            // A claim's own push was made before it was measured ({@link #acceptMove}), as its client pushed before it moved: a second would
            // put a body deeper than a tick's push a push further out than its client, and every move be sent back.
            pushFromWorld(entity, hold, up, world);
        }
        AABB box = TurnedSweep.bodyBox(up, hold.feet, width, height).bounds();
        List<AABB> parts = parts(entity.level(), TurnedSweep.reach(box, velocity, step));
        TurnedSweep.Swept swept = edgeStop ? EdgeStop.sweep(hold.up, hold.feet, width, height, parts, world, velocity, step, stoodOn(hold, up))
                : TurnedSweep.sweep(up, hold.feet, width, height, parts, world, velocity, step, stoodOn(hold, up), claim);
        hold.feet = hold.feet.add(swept.move());
        if (swept.grounded() || ownMove) {
            hold.grounded = swept.grounded();
            hold.ground = swept.ground();
        }
        entity.horizontalCollision = swept.hitAcross();
        entity.verticalCollision = swept.hitUp();
        entity.verticalCollisionBelow = swept.grounded();
        return swept.speed();
    }

    /**
     * The world's blocks in {@code reach}, a box in a ship's coordinates, as boxes in those coordinates: each turned by the inverse of the
     * ship's turn. A ship's own blocks are in its plot, far from where it flies, so none of them is here.
     */
    static List<BodyBoxes.Box> worldParts(Level level, Pose3dc pose, AABB reach) {
        List<AABB> parts = parts(level, worldAround(pose, reach));
        if (parts.isEmpty()) {
            return List.of();
        }
        org.joml.Quaterniond back = new org.joml.Quaterniond(pose.orientation()).conjugate();
        org.joml.Vector3dc scale = pose.scale();
        List<BodyBoxes.Box> out = new ArrayList<>(parts.size());
        for (AABB part : parts) {
            Vec3 middle = pose.transformPositionInverse(part.getCenter());
            out.add(new BodyBoxes.Box("", new org.joml.Vector3d(middle.x, middle.y, middle.z), new org.joml.Vector3d(part.getXsize() / scale.x() / 2.0,
                    part.getYsize() / scale.y() / 2.0, part.getZsize() / scale.z() / 2.0), back));
        }
        return out;
    }

    /** The box in the world's coordinates around {@code reach}, a box in a ship's coordinates, placed by its {@code pose}: where {@link #worldParts} reads. */
    static AABB worldAround(Pose3dc pose, AABB reach) {
        AABB around = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = pose.transformPosition(new Vec3((corner & 1) == 0 ? reach.minX : reach.maxX, (corner & 2) == 0 ? reach.minY : reach.maxY,
                    (corner & 4) == 0 ? reach.minZ : reach.maxZ));
            AABB point = new AABB(at, at);
            around = around == null ? point : around.minmax(point);
        }
        return around;
    }

    /** Tells a held player where the server has it in its frame; its client goes on from there. */
    private static void correct(net.minecraft.server.level.ServerPlayer player, Hold hold) {
        hold.corrections++;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload(player, hold));
    }

    /**
     * A change of speed smaller than this is vanilla's own rounding, not a knock: it zeroes each axis of a speed under 0.003 a tick
     * ({@code LivingEntity.aiStep}), which on all three axes at once is 0.0052 (it was 0.005, under that, so the zeroing could pass as a
     * push and slide a grounded held body, known issue L35).
     */
    private static final double OUTSIDE = 0.006;

    /** Whether a change of a held body's speed in the world since its last tick, {@code outside}, is a knock to fold into its frame. */
    static boolean knocked(Vec3 outside) {
        return outside.lengthSqr() > OUTSIDE * OUTSIDE;
    }

    /**
     * A fall builds up along the frame's down while the body is off the ground, and on landing hurts as one from the height that reaches
     * the same speed at normal gravity: the distance times the pull's share of it. A body walking on the ground makes its steps' sounds,
     * from the block under its feet in the frame, and one climbing a ladder from the ladder.
     */
    private static void fallAndStep(LivingEntity entity, Hold hold, Vec3 moved, boolean stoodBefore) {
        Vec3 up = fieldUp(hold);
        double along = moved.dot(up);
        long now = entity.level().getGameTime();
        if (!hold.grounded) {
            if (hold.airSince < 0L) {
                hold.airSince = now;
            }
            hold.localFall += Math.max(0.0, -along);
            if (climbing(entity, hold)) {
                // A climber's steps are along its frame's up, and sound from the ladder at its feet, as vanilla's climbers do (L38).
                hold.walked += Math.abs(along);
                step(entity, hold, BlockPos.containing(hold.feet.add(up.scale(1.0E-3))));
            }
        } else {
            if (!stoodBefore && hold.localFall > 0.0) {
                // Before the fall hurts: a landing that ends the body is the hardest there is.
                if (!entity.level().isClientSide() && ship(entity.level(), hold.ship) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel deck
                        && onDeck(entity, hold)) {
                    // The deck takes the landing, a player's body's or a mob's (the owner's answers of 2026-11-11): the fall's speed, from what the server swept itself,
                    // and no faster than the pull could make it in the ticks the body was off the ground, whatever path a client claimed.
                    // That speed wakes the ship. Of it only the speed the body came into the hold with pushes (the owner's answer to the
                    // ledge drive, 2026-11-11): while it fell the field pulled the deck toward it as hard as it pulled the body down, so
                    // the rest cancels, and walking off a ledge is no drive.
                    long air = hold.airSince < 0L ? 0L : now - hold.airSince + 1L;
                    double entered = Math.max(0.0, hold.enteredDown);
                    double speed = Math.min(com.voidreclaimer.ship.ShipPushMath.landingSpeed(hold.localFall, hold.pull, entered), entered + hold.pull * air);
                    if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
                        // The server moved it itself, so its real speed is known: a mob that brakes its fall lands as slowly as it did.
                        speed = Math.min(speed, hold.sweptDown);
                    }
                    com.voidreclaimer.ship.ShipPush.landed(entity, deck, hold.feet, up.scale(-speed), Math.min(speed, entered));
                }
                float distance = (float) (hold.localFall * hold.pull / com.voidreclaimer.space.GravityField.NORMAL);
                // The block landed on takes the fall as it would under gravity (Block.fallOn): hay and a bed soften it, slime takes it all, a
                // dripstone tip makes it worse. Under the feet as the step sound reads it.
                BlockPos landedAt = BlockPos.containing(hold.feet.subtract(up.scale(0.2)));
                BlockState landedOn = entity.level().getBlockState(landedAt);
                if (landedOn.isAir()) {
                    entity.causeFallDamage(distance, 1.0f, entity.damageSources().fall());
                } else {
                    landedOn.getBlock().fallOn(entity.level(), landedOn, landedAt, entity, distance);
                }
            }
            hold.airSince = -1L;
            hold.enteredDown = 0.0;
            hold.brought = Vec3.ZERO;
            hold.localFall = 0.0;
            hold.walked += moved.subtract(up.scale(along)).length();
            step(entity, hold, BlockPos.containing(hold.feet.subtract(up.scale(0.2))));
        }
    }

    /** A step's sound, from the block at {@code at}, once the body has gone a block since the last. */
    private static void step(LivingEntity entity, Hold hold, BlockPos at) {
        if (hold.walked >= hold.nextStep) {
            hold.nextStep = hold.walked + 1.0;
            BlockState state = entity.level().getBlockState(at);
            if (!state.isAir() && !entity.isSilent()) {
                var sound = state.getSoundType(entity.level(), at, entity);
                entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), sound.getStepSound(), entity.getSoundSource(),
                        sound.getVolume() * 0.15f, sound.getPitch());
            }
        }
    }

    /**
     * Anything else that moves a held body: the server re-running a player's move, a piston, a push. The move is turned into the ship's
     * coordinates and swept there like the body's own; its speed is left as it was.
     */
    public static void move(Entity entity, MoverType type, Vec3 delta) {
        Hold hold = of(entity);
        if (hold == null) {
            return;
        }
        if (type == MoverType.SELF && hold.movedThisTick) {
            // A held item's own move: the frame moved it already this tick (tickLoose).
            return;
        }
        if (type == MoverType.PLAYER && entity instanceof net.minecraft.world.entity.player.Player) {
            // The server re-running a held player's world move: its move in the frame came in the ship's coordinates (acceptMove), and its
            // world move carries the ship's motion as the client saw it, which would count it twice.
            return;
        }
        Pose3dc pose = pose(entity.level(), hold.ship);
        if (pose == null) {
            lost(entity);
            return;
        }
        double step = type == MoverType.SELF || type == MoverType.PLAYER ? entity.maxUpStep() : 0.0;
        sweep(entity, hold, pose.transformNormalInverse(delta), step, false);
        place(entity, pose, hold, false);
    }

    /**
     * The way a held body's pull, friction, walk and jump go (plan step 3.2c): its face's axis where its up is that axis, bit for bit as
     * before. Off it, its exact up, or while it stands, the face of what it stands on, so it is pressed onto that and doesn't slide off a
     * deck that leans under it (a default the owner may change: PROGRESS.md, "Decisions pending"). A body standing whose ground no move
     * has found yet (a new or resumed hold, or one that stood on the axis) is pressed onto its face's own plane, as on the axis.
     */
    static Vec3 moveUp(Hold hold) {
        if (TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            // A face is noted on the axis only where the world's blocks are near (worldSweep, which leaves its box on the axis): elsewhere,
            // and on a tick its up has just come back onto the axis from off it, this is the axis, as before.
            return hold.grounded && hold.ground != null && hold.upVector().equals(hold.sweptUp) ? hold.ground : hold.upVector();
        }
        if (hold.grounded) {
            return hold.ground != null ? hold.ground : hold.upVector();
        }
        return hold.exactUp;
    }

    /**
     * The up a held body's box stands along (plan step 3.2d): its face's axis where its up is that axis, bit for bit as before. Off it,
     * the up its box last turned to ({@link #turnBox}), or its exact up before any move. Its eyes, world box and the lift on letting go
     * all go by this, so they stay with the box that moves; {@link #centre} stays on the axis, as the field's up is worked out from it.
     */
    public static Vec3 boxUp(Hold hold) {
        return TurnedSweep.onAxis(hold.exactUp, hold.up) ? hold.upVector() : hold.sweptUp == null ? hold.exactUp : hold.sweptUp;
    }

    /** The field's own up for a held body: its face's axis where its up is that axis, its exact up off it. A fall and the block under it go by this. */
    static Vec3 fieldUp(Hold hold) {
        return TurnedSweep.onAxis(hold.exactUp, hold.up) ? hold.upVector() : hold.exactUp;
    }

    /** Sweeps the body's box by {@code velocity} among the ship's blocks; returns the speed it keeps, losing what it was stopped in. */
    private static Vec3 sweep(Entity entity, Hold hold, Vec3 velocity, double step, boolean ownMove) {
        return sweep(entity, hold, velocity, step, ownMove, false);
    }

    /** {@link #sweep}; {@code claim} for a move a player's client already made, a step's climb in it ({@link TurnedSweep}). */
    private static Vec3 sweep(Entity entity, Hold hold, Vec3 velocity, double step, boolean ownMove, boolean claim) {
        List<BodyBoxes.Box> big = bigBody(entity, hold);
        if (big != null) {
            return bigSweep(entity, hold, big, velocity, ownMove, claim);
        }
        if (!TurnedSweep.onAxis(hold.exactUp, hold.up)) {
            return turnedSweep(entity, hold, velocity, step, ownMove, claim);
        }
        // Its box stands on the axis now: if its up leaves the axis (a generator switched to a point field), the box turns from here.
        hold.sweptUp = hold.upVector();
        AABB box = FrameSweep.bodyBox(hold.up, hold.feet, entity.getBbWidth(), entity.getBbHeight());
        List<BodyBoxes.Box> world = worldNear(entity, hold, TurnedSweep.reach(box, velocity, step).inflate(BodyBoxes.MOST_PUSH));
        if (!world.isEmpty()) {
            return worldSweep(entity, hold, hold.upVector(), velocity, step, ownMove, claim, false, world);
        }
        hold.ground = null;
        List<AABB> parts = parts(entity.level(), box.expandTowards(velocity).inflate(step + 0.1));
        FrameSweep.Swept swept = FrameSweep.sweep(box, parts, velocity, hold.up, step);
        hold.feet = hold.feet.add(swept.move());
        hold.grounded = swept.grounded() || (!ownMove && hold.grounded);
        entity.horizontalCollision = swept.hitAcross();
        entity.verticalCollision = swept.hitUp();
        entity.verticalCollisionBelow = swept.grounded();
        double kept0 = keep(velocity.x, swept.move().x, swept.stepped() && hold.up.getAxis() == Direction.Axis.X);
        double kept1 = keep(velocity.y, swept.move().y, swept.stepped() && hold.up.getAxis() == Direction.Axis.Y);
        double kept2 = keep(velocity.z, swept.move().z, swept.stepped() && hold.up.getAxis() == Direction.Axis.Z);
        return new Vec3(kept0, kept1, kept2);
    }

    /**
     * {@link #sweep} for a parked big body (plan step 6.1b): its hit boxes, {@code body}, flat on its face's axis, move as one among its
     * ship's blocks and the world's ({@link TurnedSweep}), pushed out of the world's first as any held body is. It never steps: the
     * step is none here whatever the caller gave, on a client's own move and on the server's measure of it alike, so the two agree.
     * At rest, a sweep that moved it nowhere is answered again while nothing it read changes ({@link RestSweep}): the same answer, without
     * the blocks gathered.
     */
    private static Vec3 bigSweep(Entity entity, Hold hold, List<BodyBoxes.Box> body, Vec3 velocity, boolean ownMove, boolean claim) {
        Vec3 up = hold.upVector();
        hold.sweptUp = up;
        AABB reach = TurnedSweep.reach(bounds(body), velocity, 0.0);
        AABB worldReach = reach.inflate(BodyBoxes.MOST_PUSH);
        Pose3dc pose = restPose(entity, hold);
        TurnedSweep.Swept swept;
        String missed = pose != null && hold.rest != null ? hold.rest.miss(entity.level(), body, velocity, claim, pose) : null;
        if (pose != null && hold.rest != null && missed == null) {
            swept = hold.rest.swept;
            if (!entity.level().isClientSide()) {
                restAnswers++;
            }
        } else {
            if (missed != null) {
                // Only noted, for debug held (HoldReadout): why the rest ended.
                hold.restEnded = missed;
                hold.restEndedAt = entity.level().getGameTime();
                hold.restWoke = hold.rest.woke();
            }
            Vec3 feetBefore = hold.feet;
            List<BodyBoxes.Box> moving = body;
            List<BodyBoxes.Box> world = worldNear(entity, hold, worldReach);
            if (!world.isEmpty() && !claim) {
                // A claim was pushed before it was measured, as in worldSweep.
                Vec3 before = hold.feet;
                pushFromWorld(entity, hold, up, world);
                moving = TurnedSweep.shifted(body, hold.feet.subtract(before));
            }
            swept = TurnedSweep.sweep(up, moving, partsNear(entity.level(), moving, velocity), world, velocity);
            // Moved nowhere, neither pushed nor swept: it rests, and the same sweep gives this answer until something it read changes. Its
            // ship's blocks as far as the world's: a push the world's blocks gave and its ship's refused read those out to that reach
            // (pushFromWorld), past the sweep's own.
            // A rest begun after its last one's safety sweep runs RECHECK answers; any other ends on a tick of the body's own slot, so bodies
            // that came to rest together (a world loaded, a scene built, one push) are not all swept anew on one tick, and stay apart after.
            int limit = hold.restsInStep || missed != null && hold.rest.spent() ? RestSweep.RECHECK
                    : RestSweep.slottedLimit(entity.getId(), entity.level().getGameTime());
            hold.rest = pose != null && hold.feet.equals(feetBefore) && swept.move().lengthSqr() == 0.0
                    ? RestSweep.of(entity.level(), body, velocity, claim, pose, worldReach, worldReach, swept, limit) : null;
            hold.noRest = hold.rest != null || pose == null ? null : !hold.feet.equals(feetBefore) ? NO_REST_PUSHED
                    : swept.move().lengthSqr() != 0.0 ? NO_REST_MOVED : NO_REST_UNLOADED;
        }
        hold.feet = hold.feet.add(swept.move());
        if (swept.grounded() || ownMove) {
            hold.grounded = swept.grounded();
            hold.ground = swept.ground();
        }
        entity.horizontalCollision = swept.hitAcross();
        entity.verticalCollision = swept.hitUp();
        entity.verticalCollisionBelow = swept.grounded();
        return swept.speed();
    }

    /**
     * {@link #sweep} where the body's up is off its face's axis (plan step 3.2c): its box, turned to that up, moves among the ship's blocks
     * ({@link TurnedSweep}) and keeps the speed it doesn't lose to what it meets. A box that turned since its last move is first pushed
     * clear of what its corners would dip into ({@link TurnedSweep#turnPush}); where it can't turn that far here, it keeps the up it had
     * until it can. It climbs a step along its box's up ({@link TurnedSweep}); no sneak edge stop on this way yet (a known issue).
     */
    private static Vec3 turnedSweep(Entity entity, Hold hold, Vec3 velocity, double step, boolean ownMove, boolean claim) {
        double width = entity.getBbWidth();
        double height = entity.getBbHeight();
        // A claim's box was turned already, as its client turned it (acceptMove): a second turn here would be one the client never made.
        Vec3 up = claim && hold.sweptUp != null ? hold.sweptUp : turnBox(entity, hold, hold.exactUp);
        AABB box = TurnedSweep.bodyBox(up, hold.feet, width, height).bounds();
        List<BodyBoxes.Box> world = worldNear(entity, hold, TurnedSweep.reach(box, velocity, step).inflate(BodyBoxes.MOST_PUSH));
        if (!world.isEmpty()) {
            return worldSweep(entity, hold, up, velocity, step, ownMove, claim, false, world);
        }
        TurnedSweep.Swept swept = TurnedSweep.sweep(up, hold.feet, width, height,
                parts(entity.level(), TurnedSweep.reach(box, velocity, step)), List.of(), velocity, step, stoodOn(hold, up), claim);
        hold.feet = hold.feet.add(swept.move());
        // Another's move (a piston, a push) that met no ground leaves the body standing as it was, as on the axis.
        if (swept.grounded() || ownMove) {
            hold.grounded = swept.grounded();
            hold.ground = swept.ground();
        }
        entity.horizontalCollision = swept.hitAcross();
        entity.verticalCollision = swept.hitUp();
        entity.verticalCollisionBelow = swept.grounded();
        return swept.speed();
    }

    /** The face a held body stands on before a move, for its step ({@link TurnedSweep}): its box's up where none was noted, null in the air. */
    @Nullable
    private static Vec3 stoodOn(Hold hold, Vec3 up) {
        if (!hold.grounded) {
            return null;
        }
        return hold.ground != null ? hold.ground : up;
    }

    /**
     * Turns the box of a body off its face's axis to {@code target}, its exact up (or the up a player's client says it turned to,
     * {@link HoldRule#claimedUp}), before it moves: pushed clear of what its corners would dip into
     * ({@link TurnedSweep#turnPush}). Where the whole turn needs more push than that allows, it turns half or a quarter of the way this
     * tick and the rest on later ones; where none of those fits, its box keeps the up it had until it can. A new hold's box is taken as
     * already at its exact up. Returns the up its box has now. The server runs it before it measures a player's move claim
     * ({@link #acceptMove}), as the client ran it before that move, so the push counts once.
     */
    private static Vec3 turnBox(Entity entity, Hold hold, Vec3 target) {
        Vec3 up = hold.sweptUp == null ? target : hold.sweptUp;
        // A turn smaller than TurnedSweep's own "on the axis" is none: a moving ship's pose changes the up in its last bits every tick.
        if (up.distanceToSqr(target) > TURN_OVER * TURN_OVER) {
            double width = entity.getBbWidth();
            double height = entity.getBbHeight();
            AABB around = TurnedSweep.bodyBox(up, hold.feet, width, height).bounds()
                    .minmax(TurnedSweep.bodyBox(target, hold.feet, width, height).bounds());
            List<AABB> parts = parts(entity.level(), around.inflate(com.voidreclaimer.body.BodyBoxes.MOST_PUSH + 0.1));
            Vec3 to = target;
            for (int tries = 0; tries < 3; tries++) {
                java.util.Optional<Vec3> push = TurnedSweep.turnPush(up, to, hold.feet, width, height, parts);
                if (push.isPresent()) {
                    hold.feet = hold.feet.add(push.get());
                    up = to;
                    break;
                }
                // Half the turn that didn't fit: the two ups are unit vectors well under half a turn apart.
                to = up.add(to).normalize();
            }
        }
        hold.sweptUp = up;
        return up;
    }

    /** The least change of up, in ship coordinates, that turns a held body's box ({@link #turnBox}). */
    private static final double TURN_OVER = 1.0E-9;

    /** An axis stopped short loses its speed; a step's climb is no speed either. */
    private static double keep(double wanted, double got, boolean climbed) {
        if (climbed) {
            return 0.0;
        }
        return Math.abs(wanted - got) > 1.0E-7 ? 0.0 : wanted;
    }

    /** Places the body in the world where the frame has it now. */
    private static void place(Entity entity, Pose3dc pose, Hold hold, boolean setSpeed) {
        Vec3 world = pose.transformPosition(hold.feet);
        // A body can be placed more than once a tick (its move, then the end of the tick): its real speed is from one tick's first place to
        // the next's.
        long tick = entity.level().getGameTime();
        if (tick != hold.placedTick) {
            if (hold.lastWorld != null) {
                hold.worldSpeed = world.subtract(hold.lastWorld).scale(1.0 / Math.max(1L, tick - hold.placedTick));
                hold.frameCarry = ReleaseGrace.frameCarry(pose, hold.lastFeet, hold.lastWorld, tick - hold.placedTick);
            }
            hold.lastWorld = world;
            hold.lastFeet = hold.feet;
            hold.placedTick = tick;
        }
        entity.setPos(world.x, world.y, world.z);
        if (setSpeed) {
            entity.setDeltaMovement(pose.transformNormal(hold.velocity));
            // Only the speed the frame gives is the frame's: what anything else gives before the next travel is a knock, added then.
            hold.writtenSpeed = entity.getDeltaMovement();
        }
        entity.setOnGround(hold.grounded);
        entity.resetFallDistance();
    }

    /**
     * The solid parts of the blocks in {@code reach}: in a ship's plot, its own blocks, square to its coordinates. Each block's in turn, x
     * then y then z, each shape's boxes in its own order, every block read as {@code Level.getBlockState} reads it but from chunks looked
     * up once, and a section that holds only air passed over whole ({@link BlockSections}).
     */
    public static List<AABB> parts(Level level, AABB reach) {
        return parts(level, reach, null);
    }

    /**
     * How far past a box of a parked big body its sweep can meet a block's part ({@link #partsNear}), less the move's own length: the
     * reach's own 0.1 ({@link TurnedSweep#reach}) and the jam probe's try down from where the move ended ({@link TurnedSweep#JAM_PROBE}).
     * A move goes no further than its length, a slide included: each leg of it is the rest of the move turned along a face, never longer.
     */
    public static final double SWEEP_NEAR = 0.1 + TurnedSweep.JAM_PROBE;
    /** How far a block's shape can stand out of its own cell, as a fence's top does, for {@link #partsNear}'s cells. */
    private static final double OUT_OF_CELL = 0.5;

    /**
     * {@link #parts} for a parked big body's sweep of {@code velocity}: in the one reach around all of {@code body}'s boxes as before,
     * but only the blocks of cells within {@link #SWEEP_NEAR}, the move's length and a shape's {@link #OUT_OF_CELL} of one of its boxes
     * ({@link NearCells}), in the same order. What is left out is a part no box can meet in that sweep. A Colossus lying on its deck in
     * perf_parked read 48,000 cells for 2,079 parts, of which 340 lay within reach of a box, and its safety sweep made the client's worst
     * held tick, 1.1 ms (n1210r-idea-held-client-worst, 2026-12-10).
     */
    public static List<AABB> partsNear(Level level, List<BodyBoxes.Box> body, Vec3 velocity) {
        AABB reach = TurnedSweep.reach(bounds(body), velocity, 0.0);
        List<AABB> boxes = new ArrayList<>(body.size());
        for (BodyBoxes.Box box : body) {
            boxes.add(box.bounds());
        }
        return parts(level, reach, NearCells.of(reach, boxes, SWEEP_NEAR + OUT_OF_CELL + velocity.length()));
    }

    private static List<AABB> parts(Level level, AABB reach, @Nullable NearCells near) {
        List<AABB> out = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = Mth.floor(reach.minX), x1 = Mth.floor(reach.maxX);
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(reach.minY)), y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(reach.maxY));
        int z0 = Mth.floor(reach.minZ), z1 = Mth.floor(reach.maxZ);
        if (x0 > x1 || y0 > y1 || z0 > z1) {
            return out;
        }
        BlockSections blocks = BlockSections.of(level, x0, y0, z0, x1, y1, z1);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (blocks.air(x, y, z)) {
                        // On to the next section along z: none of this one's blocks is anything.
                        z |= 15;
                        continue;
                    }
                    if (near != null && !near.has(x, y, z)) {
                        continue;
                    }
                    pos.set(x, y, z);
                    BlockState state = blocks.state(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, pos);
                    double bx = x, by = y, bz = z;
                    // Each box moved to the block as it is made: what toAabbs and move gave, without a list and a box more for each.
                    shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> out.add(new AABB(minX + bx, minY + by, minZ + bz, maxX + bx, maxY + by,
                            maxZ + bz)));
                }
            }
        }
        return out;
    }

    private static synchronized void cost(long nanos) {
        COST[costNext] = nanos;
        costNext = (costNext + 1) % SAMPLES;
        costCount++;
    }

    /** The held ticks' cost so far: mean, 99th percentile and slowest, in microseconds, and how many ticks that was. */
    public static synchronized double[] cost() {
        int n = (int) Math.min(costCount, SAMPLES);
        if (n == 0) {
            return new double[] {0, 0, 0, 0};
        }
        long[] sorted = java.util.Arrays.copyOf(COST, n);
        java.util.Arrays.sort(sorted);
        double mean = java.util.Arrays.stream(sorted).average().orElse(0) / 1000.0;
        return new double[] {mean, sorted[Math.min(n - 1, (int) Math.ceil(n * 0.99) - 1)] / 1000.0, sorted[n - 1] / 1000.0, costCount};
    }

    public static synchronized void resetCost() {
        costNext = 0;
        costCount = 0;
        bigBodyBuilds = 0;
        restAnswers = 0;
    }

    /** How many times a parked big body's boxes were built on the server since {@link #resetCost}. Server thread only. */
    public static long bigBodyBuilds() {
        return bigBodyBuilds;
    }

    private static double drift(Entity entity, Hold hold, Pose3dc pose) {
        return entity.position().distanceTo(pose.transformPosition(hold.feet));
    }

    /** After the body's own tick, and Sable's hooks on it: how far it is from where the frame has it, and whether Sable claims it. */
    @SubscribeEvent
    static void afterEntityTick(EntityTickEvent.Post event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        afterEntityTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.HOLDS_ENTITY_TICK_ON_CLIENT, framed);
    }

    private static void afterEntityTickTimed(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        Hold hold = of(entity);
        if (hold == null || entity.level().isClientSide()) {
            return;
        }
        hold.movedThisTick = false;
        Pose3dc pose = pose(entity.level(), hold.ship);
        if (pose == null) {
            return;
        }
        hold.ticks++;
        hold.driftAfterTick = Math.max(hold.driftAfterTick, drift(entity, hold, pose));
        if (Sable.HELPER.getTrackingSubLevel(entity) != null) {
            hold.trackedTicks++;
        }
        if (entity instanceof LivingEntityMovementExtension moving && moving.sable$getInheritedVelocity().lengthSquared() > 1.0E-12) {
            hold.inheritedTicks++;
        }
    }

    @SubscribeEvent
    static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (Entity entity : held(level)) {
            Hold hold = of(entity);
            Pose3dc pose = hold == null ? null : pose(level, hold.ship);
            if (pose != null) {
                hold.driftAfterLevel = Math.max(hold.driftAfterLevel, drift(entity, hold, pose));
            }
        }
    }

    /** At the end of the server's tick, after every ship has moved: measure, then put each held body back where its frame has it. */
    @SubscribeEvent
    static void afterServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (Entity entity : held(level)) {
                Hold hold = of(entity);
                if (hold == null || entity.isRemoved()) {
                    HELD.getOrDefault(level, Set.of()).remove(entity);
                    continue;
                }
                Pose3dc pose = pose(level, hold.ship);
                if (pose == null) {
                    lost(entity);
                    continue;
                }
                hold.driftAfterServer = Math.max(hold.driftAfterServer, drift(entity, hold, pose));
                place(entity, pose, hold, false);
                if ((level.getGameTime() + entity.getId()) % SYNC_TICKS == 0) {
                    sync(entity, hold, false);
                }
            }
        }
    }

    /**
     * A teleport takes a held body out of its frame, which would otherwise put it back where its feet were: the hold rule takes it again
     * where it lands. Called from every way a body is teleported on purpose ({@code HeldTeleportMixin}, {@code HeldEntityMixin}: a command,
     * an ender pearl, chorus fruit, a tether's recall, linking into a shell), not from vanilla's own pulling back of a player's move.
     */
    public static void teleported(Entity entity) {
        if (!entity.level().isClientSide() && isHeld(entity)) {
            release(entity, false);
        } else if (!entity.level().isClientSide()) {
            forgetSaved(entity);
        }
    }

    /** Each server level's ships removed for good (not just unloaded) this session: a body waiting for one of them stops waiting. */
    private static final Map<LevelAccessor, Set<UUID>> GONE = new ConcurrentHashMap<>();
    /** Each waiting body's wait; the server thread's own. Side: server. */
    private static final Map<Entity, Waiting> WAITING = new java.util.WeakHashMap<>();

    /**
     * How long a body has waited for its ship, and where it began to wait: a body that has moved away from there no longer waits. A player
     * back from a login has its ship's last place held loaded while it waits ({@code loading}, {@link LoginLoad}), null for any other.
     */
    private static final class Waiting {
        int waited;
        final Vec3 parkedAt;
        @Nullable
        net.minecraft.world.level.ChunkPos loading;

        Waiting(Vec3 parkedAt) {
            this.parkedAt = parkedAt;
        }

        /** Takes off its ticket at once, if it holds one. */
        void letGo(Entity entity) {
            if (loading != null && entity.level() instanceof ServerLevel server) {
                LoginLoad.release(server, loading, entity.getUUID());
            }
            loading = null;
        }
    }

    /** Called when the mod is constructed: Sable says which ships are removed, which no block breaking would. */
    public static void init() {
        dev.ryanhcode.sable.platform.SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new dev.ryanhcode.sable.api.sublevel.SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        Set<UUID> gone = GONE.get(server);
                        if (gone != null) {
                            gone.remove(ship.getUniqueId());
                        }
                    }

                    @Override
                    public void onSubLevelRemoved(SubLevel ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason reason) {
                        if (reason == dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED) {
                            GONE.computeIfAbsent(server, key -> ConcurrentHashMap.newKeySet()).add(ship.getUniqueId());
                        }
                    }
                });
            }
        });
    }

    /** Whether {@code ship} was removed for good from {@code level} this session (not just unloaded): it will not come back. */
    public static boolean gone(Level level, UUID ship) {
        Set<UUID> gone = GONE.get(level);
        return gone != null && gone.contains(ship);
    }

    /** A held body is saving: its hold goes with it ({@link SavedHold}), as it is this moment. */
    public static void beforeSave(Entity entity) {
        Hold hold = of(entity);
        if (hold != null && !entity.level().isClientSide()) {
            entity.setData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD, SavedHold.of(hold));
        }
    }

    /**
     * A held body has saved: the saved copy carries its hold, and the body here, still held, drops it, so a live hold never sits beside a
     * saved one. Left on, an autosave while it stood held left it a saved hold it had not lost (seen when an autosave fell inside
     * {@code aBodyHeldInTheWorldIsHeldAgainWhenItLoads}, GitHub run 48383051357).
     */
    public static void afterSave(Entity entity) {
        if (of(entity) != null && !entity.level().isClientSide() && entity.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD)) {
            entity.removeData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
        }
    }

    /**
     * Forgets the hold {@code entity} saved in {@code ship}'s frame, if that is the one it saved, and its wait for it: the ship is gone,
     * taken by a black hole while the body was away ({@code blackhole/CrewAway}), in a session that did not see it go ({@link #GONE}). A hold
     * of the rule's own posts its {@code BodyHoldEvent.Leave}, unless it was posted as the ship went.
     */
    public static void forgetSavedFor(Entity entity, UUID ship) {
        SavedHold saved = entity.getExistingDataOrNull(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
        if (saved != null && ship.equals(saved.ship())) {
            forgetSaved(entity);
            // As forgetWait: a hold of the rule's own posts its leaving once, so Enter and Leave still pair.
            if (saved.byRule() && !saved.leavePosted()) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, saved.ship(), saved.up()));
            }
        }
    }

    private static void forgetSaved(Entity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD)) {
            entity.removeData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
        }
        Waiting waiting = WAITING.remove(entity);
        if (waiting != null) {
            waiting.letGo(entity);
        }
    }

    /**
     * A held body's ship is not here. On the server, unless the ship was removed for good, the body keeps its hold as a saved one and
     * waits, still, where it is ({@link #waitForShip}); otherwise, and on the client, it is let go. A hold of the rule's own posts its
     * leaving either way: the ship and its field are gone from here.
     */
    private static void lost(Entity entity) {
        Hold hold = of(entity);
        if (hold == null) {
            return;
        }
        if (entity.level().isClientSide()) {
            release(entity);
            return;
        }
        if (gone(entity.level(), hold.ship)) {
            if (hold.byRule) {
                letGo(entity, hold);
            } else {
                release(entity);
            }
            return;
        }
        if (hold.byRule) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, hold.ship, hold.up));
        }
        SavedHold saved = SavedHold.of(hold, hold.byRule);
        ((HeldEntity) entity).void_reclaimer$setHold(null);
        entity.setPos(entity.getX(), entity.getY(), entity.getZ());
        Set<Entity> held = HELD.get(entity.level());
        if (held != null) {
            held.remove(entity);
        }
        entity.setDeltaMovement(Vec3.ZERO);
        entity.setData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD, saved);
        WAITING.put(entity, new Waiting(entity.position()));
        sync(entity, null, true, false);
    }

    /**
     * One tick of a body with a saved hold and no live one: loaded from the disk held, or its ship unloaded under it. It holds still while
     * it waits, and is held again at its saved feet as soon as its ship is loaded, wherever the ship has gone meanwhile; one that has moved
     * more than {@link #MOST_MOVE} from where it began to wait floats free instead ({@link SavedHold#step}). A hold of the rule's own is then
     * kept {@link SavedHold#WAIT_FIELD} ticks for the ship's field to reach it ({@link #decide}). The hold event may refuse it, when its
     * leaving was posted; a hold taken again from the disk posts nothing, as it was never left. A player back from a login whose ship isn't
     * loaded has the ship's last place held loaded while it waits ({@link LoginLoad}), so it lands on the deck wherever the ship went.
     */
    private static void waitForShip(Entity entity, SavedHold saved) {
        Level level = entity.level();
        // Begun here, not by lost(): the body came back from the disk with its hold saved (for a player, a login).
        boolean fromSave = !WAITING.containsKey(entity);
        Waiting waiting = WAITING.computeIfAbsent(entity, key -> new Waiting(entity.position()));
        Pose3dc pose = pose(level, saved.ship());
        if (fromSave && level instanceof ServerLevel server) {
            net.minecraft.world.level.ChunkPos last = isWorld(saved.ship()) ? null : LoginLoad.lastPlace(server, saved.ship());
            if (LoginLoad.wants(entity instanceof net.minecraft.server.level.ServerPlayer, fromSave, pose != null, gone(level, saved.ship()), last != null)) {
                waiting.loading = last;
            }
        }
        // Carried off by another mod (a tube) counts as moved: holding it still would stall the trip.
        boolean moved = entity.position().distanceToSqr(waiting.parkedAt) > MOST_MOVE * MOST_MOVE
                || com.voidreclaimer.api.CarriedEntities.isCarried(entity);
        SavedHold.Step step = SavedHold.step(gone(level, saved.ship()), pose != null, moved, waiting.waited++);
        if (step == SavedHold.Step.WAIT) {
            entity.setDeltaMovement(Vec3.ZERO);
            if (waiting.loading != null && level instanceof ServerLevel server) {
                LoginLoad.hold(server, waiting.loading, entity.getUUID());
            }
            return;
        }
        if (step == SavedHold.Step.RESUME) {
            // Left to lapse, not taken off: the player's own chunks take its vessel over in a tick or two, before the ticket goes.
            waiting.loading = null;
        }
        forgetSaved(entity);
        if (step == SavedHold.Step.DROP) {
            if (saved.byRule() && !saved.leavePosted()) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, saved.ship(), saved.up()));
            }
            return;
        }
        if (saved.byRule() && saved.leavePosted() && net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new com.voidreclaimer.api.event.BodyHoldEvent.Enter(entity, saved.ship(), saved.up())).isCanceled()) {
            return;
        }
        Hold hold = new Hold(saved.ship(), saved.up(), saved.pull(), saved.feet());
        hold.velocity = saved.velocity();
        hold.grounded = saved.grounded();
        hold.byRule = saved.byRule();
        hold.localFall = saved.fall();
        hold.exactUp = saved.exactUp();
        hold.yaw = saved.yaw();
        hold.fieldGrace = saved.byRule() ? SavedHold.WAIT_FIELD : 0;
        ((HeldEntity) entity).void_reclaimer$setHold(hold);
        HELD.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(entity);
        liftOutOfShip(entity, hold);
        place(entity, pose, hold, true);
        tellResumedPlace(entity);
        // Placed by the server, from its save and lifted out of what was built since: its client takes these feet (ServerPlaced).
        started(entity, hold, true, true);
        sync(entity, hold, true, true, true);
    }

    /**
     * A player held again from its save is told the place the server just put it at, as a teleport tells it (join-on-moving-deck). Its
     * client was last told where the body waited: at a login, where it stood when it saved; when a lost ship reloads, where it waited for
     * it. A deck that went on meanwhile (another player kept it loaded, or a login's ticket found it far off, {@link LoginLoad}) is far from
     * there. That client can't place the body by the hold until the ship reaches it, so it sent its moves from the old place, which
     * vanilla's "moved too quickly" check refused; and its accepting the login's position put the server's body back there for a tick. This
     * position replaces the one the server waits for it to accept. The look is sent as relative and unchanged, so a resume in the middle of
     * a session does not snap the mouse look. Its chunks follow it at once (hold-login-load): its client sends no move from a place it has
     * no chunk for, so nothing else would move them, and the vessel would unload once the login's ticket lapsed.
     */
    private static void tellResumedPlace(Entity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
            player.serverLevel().getChunkSource().move(player);
            if (player.connection != null) {
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                        java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.Y_ROT, net.minecraft.world.entity.RelativeMovement.X_ROT));
            }
        }
    }

    /**
     * A body held again at its saved feet may find its ship's blocks there that were built while it was away: it is lifted along its face's
     * axis out of them ({@link ResumeLift}), or left where it is if they are thicker than that.
     */
    private static void liftOutOfShip(Entity entity, Hold hold) {
        List<BodyBoxes.Box> body = boxes(entity, hold, boxUp(hold));
        List<BodyBoxes.Box> blocks = parts(entity.level(), bounds(body).inflate(ResumeLift.MOST + 0.1)).stream().map(BodyBoxes.Box::of).toList();
        if (blocks.isEmpty()) {
            return;
        }
        Vec3 axis = hold.upVector();
        ResumeLift.clear(body, blocks, axis).ifPresent(lift -> hold.feet = hold.feet.add(axis.scale(lift)));
    }

    /**
     * The bodies of {@code level} waiting for their ship now ({@link #waitForShip}), each with the ticks it has waited, for
     * {@code debug held waiting}. The server thread's own.
     */
    public static Map<Entity, Integer> waiting(Level level) {
        Map<Entity, Integer> out = new java.util.LinkedHashMap<>();
        WAITING.forEach((entity, waiting) -> {
            if (entity.level() == level && !entity.isRemoved() && entity.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD)) {
                out.put(entity, waiting.waited);
            }
        });
        return out;
    }

    /** The chunk whose ticket loads the last place of the ship {@code entity} waits for since its login ({@link LoginLoad}), or null. */
    @Nullable
    public static net.minecraft.world.level.ChunkPos loading(Entity entity) {
        Waiting waiting = WAITING.get(entity);
        return waiting == null ? null : waiting.loading;
    }

    /**
     * Ends a body's wait for its ship: its saved hold is forgotten and it floats free where it is, as if the wait had run out
     * ({@code debug held forget}). False for a body that wasn't waiting.
     */
    public static boolean forgetWait(Entity entity) {
        if (entity.level().isClientSide() || of(entity) != null) {
            return false;
        }
        SavedHold saved = entity.getExistingDataOrNull(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
        if (saved == null) {
            return false;
        }
        forgetSaved(entity);
        if (saved.byRule() && !saved.leavePosted()) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.BodyHoldEvent.Leave(entity, saved.ship(), saved.up()));
        }
        return true;
    }

    /** The bodies held in {@code level} now, on either side. */
    public static List<Entity> held(Level level) {
        Set<Entity> set = HELD.get(level);
        return set == null ? List.of() : List.copyOf(set);
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        HELD.remove(event.getLevel());
        GONE.remove(event.getLevel());
    }
}
