package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.api.body.UplinkStats;
import com.voidreclaimer.api.event.ShellLinkEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.ship.motion.ShipKinematics;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.SavedHold;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A seat a body carries, from any module in {@code void_reclaimer:uplink_modules}, or a short-range one from a section with the
 * {@code uplink} component ({@link UplinkStats}, the Crew pack: {@link #shortRange}). It is a seat in all but the block: the player's own id
 * stands for the seat, so a link from it has a signal and a charge like any other, and reaches a seat's range from where the body was left.
 * The body stays there as a mirror, as it does at a seat. Nothing in the world holds it, so the mirror is rebuilt when its chunk is loaded,
 * and never saved. Left on a parked ship, the body rides it ({@link LinkState.Aboard}): when the ship moves later, the link's place and the
 * mirror move with it, as a seat aboard carries its body.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BodyUplink {
    private static final int CHECK_TICKS = 20;
    /** How far the body's spot on a ship must move, in blocks, before the link and the mirror are carried after it. */
    private static final double CARRIED = 1.0e-3;
    /**
     * How far, in blocks, a woken body may be from where its link was and from its spot on the ship (past a tick's travel of that spot) and
     * still have woken there: the ride keeps the link's place within {@link #CARRIED} of the spot, a tick behind it at most on a ship that
     * moves, and a body woken anywhere else (a Backup Core, the spawn, its last spot outside a black hole's pull while the ship went on) is
     * far from it.
     */
    private static final double ON_SPOT = 0.05;
    /**
     * Under this speed where the body stands, in blocks a second, its ship is parked and a link from it is allowed: Sable's own rest
     * line ({@link ShipKinematics#HELD_SPEED}), under which a held ship comes to rest and sleeps.
     */
    public static final double PARKED_SPEED = ShipKinematics.HELD_SPEED;
    /** By player. Lives on the server thread. */
    private static final Map<UUID, BodyHost> MIRRORS = new HashMap<>();
    /**
     * The bodies woken where they were left on a ship that was not loaded yet, until it is ({@link #standOnceLoaded}): the link each woke
     * from and the server's tick then. Never saved: a player who logs out meanwhile stays as they woke.
     */
    private static final PlayerCache<Woken> WOKEN = PlayerCache.create("woken on an unloaded ship");

    private record Woken(LinkState.Link link, LinkState.Aboard aboard, int tick) {}

    private BodyUplink() {}

    /**
     * Whether {@code body} carries an Uplink that works, a module or a section with the {@code uplink} component: one worn right out, or a
     * module on a section worn right out, does nothing until it is repaired.
     */
    public static boolean has(LivingEntity body) {
        BodyData data = Bodies.data(body);
        return hasModule(data) || pack(data).isPresent();
    }

    /**
     * How far a link through the Uplink {@code body} wears carries, in blocks, with nothing to add to it ({@link UplinkStats}); the longest
     * when it wears more than one. Empty when it has a working Uplink Module, which wins over any of them and has a seat's range, and when it
     * has no Uplink at all ({@link #has}).
     */
    public static Optional<Double> shortRange(LivingEntity body) {
        BodyData data = Bodies.data(body);
        return hasModule(data) ? Optional.empty() : pack(data);
    }

    /** {@link #shortRange} for a link {@code player} asks for from {@code seat}: empty for a seat in the world, or none, whatever the body wears. */
    static Optional<Double> range(ServerPlayer player, @javax.annotation.Nullable UUID seat) {
        return player.getUUID().equals(seat) ? shortRange(player) : Optional.empty();
    }

    /** Whether the signal from {@code seat}, a seat {@code player} is at or their own Uplink, reaches {@code target} from where they are. */
    static boolean reaches(ServerPlayer player, UUID seat, LinkState.Place target) {
        return Signal.read(player.server, Links.place(player), range(player, seat), target, Signal.Shielding.NONE).reachable();
    }

    /**
     * Why a link asked for through {@code player}'s own Uplink can't be made to a body at {@code target} now that it has been found, or empty:
     * the wait for its chunks can take seconds, in which the Uplink may have come off, and the list the first look read
     * ({@code ShellReach}) is as old as the last save. A link from a seat in the world is not asked: it was read as it was picked. An Uplink
     * Module is only asked whether it is still there.
     */
    static Optional<Links.Result> unheard(ServerPlayer player, @javax.annotation.Nullable UUID seat, LinkState.Place target) {
        if (!player.getUUID().equals(seat)) {
            return Optional.empty();
        }
        if (!has(player)) {
            return Optional.of(Links.Result.NO_UPLINK);
        }
        return shortRange(player).isPresent() && !reaches(player, seat, target) ? Optional.of(Links.Result.OUT_OF_RANGE) : Optional.empty();
    }

    /** The longest range among the sections of {@code data} that are Uplinks and not worn right out. */
    static Optional<Double> pack(BodyData data) {
        return data.sections().values().stream().filter(section -> Wear.efficiency(Wear.condition(section)) > 0f)
                .map(section -> section.get(ModDataComponents.UPLINK.get())).filter(java.util.Objects::nonNull).map(UplinkStats::range).max(Double::compare);
    }

    private static boolean hasModule(BodyData data) {
        return com.voidreclaimer.body.Docking.working(data).stream().anyMatch(entry -> entry.stack().is(ModTags.UPLINK_MODULES)
                && entry.effect() > 0f);
    }

    /**
     * Whether {@code player} can leave their body from here, telling them why not when they ride something or a moving ship. A seat aboard
     * a ship rides with it and keeps the ship loaded; a body doesn't, so a body aboard stays: stepping out of a moving ship would leave the
     * body where the ship was. A parked ship is fine (the owner's answer of 2026-11-14, Running page row {@code n1113h-i046-aboard}).
     */
    private static boolean free(ServerPlayer player) {
        if (Links.state(player).linked()) {
            return false;
        }
        if (!has(player)) {
            if (Bodies.data(player).sections().values().stream().anyMatch(section -> section.has(ModDataComponents.UPLINK.get()))) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.worn_out"), true);
            }
            return false;
        }
        if (player.isPassenger() || onMovingShip(player)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.aboard"), true);
            return false;
        }
        return true;
    }

    /**
     * Whether {@code player} rides a ship: a passenger (a seat, or anything else ridden), held to a ship's deck by its pull or Mag Boots
     * (i046; a hold among the world's own blocks doesn't move, so it doesn't count), or on a ship by flight's own rule ({@link Aboard#shipOf}:
     * carried by Sable as it stands on one, within {@code flight.shipFrameRange} of it).
     */
    public static boolean aboard(ServerPlayer player) {
        Hold hold = Holds.of(player);
        return player.isPassenger() || hold != null && !Holds.WORLD.equals(hold.ship) || Aboard.shipOf(player) != null;
    }

    /**
     * Whether {@code player} stands aboard a ship that moves (held to its deck, or on one by flight's own rule, {@link Aboard#shipOf}, which
     * takes a Helm seat's ship and leaves out one Sable still counts the body as on from past {@code flight.shipFrameRange}): the ship's
     * speed where the body stands, its turning included ({@link ShipHistory#pointVelocity}), is at least {@link #PARKED_SPEED}. A hold on a
     * ship that can't be found counts as moving, so a body is never left behind on a guess.
     */
    public static boolean onMovingShip(ServerPlayer player) {
        Hold hold = Holds.of(player);
        SubLevel ship = null;
        if (hold != null && !Holds.WORLD.equals(hold.ship)) {
            SubLevelContainer container = SubLevelContainer.getContainer(player.serverLevel());
            ship = container == null ? null : container.getSubLevel(hold.ship);
            if (ship == null || ship.isRemoved()) {
                return true;
            }
        }
        if (ship == null) {
            ship = Aboard.shipOf(player);
        }
        return ship instanceof ServerSubLevel server && ShipHistory.pointVelocity(server, player.position()).length() >= PARKED_SPEED;
    }

    /** Opens the picker for {@code player}, or tells them why not. A body with no Uplink hears nothing: the key does nothing for it. */
    public static void showPicker(ServerPlayer player) {
        if (!free(player)) {
            return;
        }
        Optional<Double> range = shortRange(player);
        if (range.isPresent()) {
            noteLoaded(player);
        }
        List<ShellRow> rows = Signal.rows(player, range);
        if (rows.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.no_shell"), true);
        } else {
            PacketDistributor.sendToPlayer(player, new ShellListPayload(Optional.empty(), rows));
        }
    }

    /**
     * Brings the rows of {@code player}'s bodies that are loaded up to where they stand now: a row is as old as the last save or chunk
     * crossed, which is nothing to a seat's range and much of a short one's.
     */
    static void noteLoaded(ServerPlayer player) {
        for (LinkState.KnownShell known : Links.state(player).shells()) {
            Entity body = UplinkLamp.loaded(player.server, known);
            if (body instanceof BodyHost shell) {
                Links.note(shell);
            } else if (body instanceof HelperDrone drone) {
                DroneRows.note(drone);
            }
        }
    }

    /** Takes {@code player} to {@code shell}, or tells them why not: false when it was refused here, before any link was asked for. */
    public static boolean connect(ServerPlayer player, UUID shell) {
        if (!free(player)) {
            return false;
        }
        if (shortRange(player).isPresent()) {
            noteLoaded(player);
        }
        SubLevel under = Aboard.shipOf(player);
        UUID ship = under == null ? null : under.getUniqueId();
        Links.requestLink(player, shell, player.getUUID(), result -> {
            if (result != Links.Result.LINKED) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", result.text()), true);
            } else if (ship != null) {
                leftOn(player, ship);
            }
        });
        return true;
    }

    /**
     * The link from this body's own seat is made, and the body was left on {@code ship}: where it stands in the ship's frame is kept with
     * the link, so the ship carries it from now on ({@link #ride}), and after a restart too. Only if it still stands on that ship: a far
     * shell's link can wait a few seconds for its chunks, and a body that stepped off meanwhile was left where it went, on no ship.
     */
    private static void leftOn(ServerPlayer player, UUID ship) {
        Links.state(player).link().filter(link -> link.seat().filter(player.getUUID()::equals).isPresent()).ifPresent(link -> {
            ServerLevel level = player.server.getLevel(link.from().dimension());
            SubLevel found = level == null ? null : Holds.ship(level, ship);
            Vec3 local = found == null ? null : found.logicalPose().transformPositionInverse(link.from().position());
            if (local != null && standsOn(level, found, local)) {
                org.joml.Vector3d facing = AboardFacing.local(found.logicalPose().orientation(), link.from().yaw(), link.from().pitch());
                Links.leftAboard(player, new LinkState.Aboard(ship, local, Optional.of(new Vec3(facing.x, facing.y, facing.z))));
            }
        });
    }

    /**
     * Whether a block of {@code ship} is at or just under {@code local}, a body's feet in the ship's own coordinates (where its blocks are
     * kept): within a block across and two down, which a body standing or held on its deck always has.
     */
    public static boolean standsOn(ServerLevel level, SubLevel ship, Vec3 local) {
        BlockPos feet = BlockPos.containing(local);
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -2, -1), feet.offset(1, 0, 1))) {
            SubLevel at = level.getBlockState(pos).isAir() ? null : Ships.shipAt(level, pos);
            if (at != null && at.getUniqueId().equals(ship.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The vessel {@code ship} is gone for good (a black hole's edge took it, {@code BlackHoleShips}): a body left aboard it through its own
     * Uplink has lost what held it, as a seat aboard has ({@link Links#seatLost}), so a wake goes clear of the black hole's reach
     * ({@link Links#mayWakeAtStart}) and the body stops charging. Only online players: one away has no link loaded to tell. Whether a link
     * was changed, for a caller that must save it at once.
     */
    public static boolean vesselGone(ServerLevel level, UUID ship) {
        boolean changed = false;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (Links.state(player).link().filter(link -> link.seat().filter(id::equals).isPresent()
                    && link.aboard().filter(aboard -> aboard.ship().equals(ship)).isPresent()).isPresent()) {
                changed |= Links.seatLost(player);
            }
        }
        return changed;
    }

    /**
     * The vessel {@code ship} is about to go through the Atmospheric Portal, and is a new vessel on the far side: the players whose main body
     * was left aboard it through its own Uplink, each to be carried along by {@link #crossed} once it has landed. One too big for the way
     * is left where it is, as a player's or a shell's is ({@code tooBig}). Only online players: one away has no link loaded to change.
     */
    public static List<ServerPlayer> leftAboard(ServerLevel level, UUID ship, java.util.function.Predicate<BodyData> tooBig) {
        return level.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> Links.state(player).link().filter(link -> link.seat().filter(player.getUUID()::equals).isPresent()
                        && link.from().dimension().equals(level.dimension())
                        && link.aboard().filter(aboard -> aboard.ship().equals(ship)).isPresent()
                        && BodySnapshot.load(link.home(), level.registryAccess()).filter(home -> !tooBig.test(home.body())).isPresent()).isPresent())
                .toList();
    }

    /**
     * {@code player}'s main body, left aboard a ship that came through the portal, is aboard the ship it is now, {@code ship} in {@code to}:
     * its spot is where {@code lies} puts it in the new ship's frame, and it faces as it did aboard ({@code faces} turns its facing with the
     * blocks). The ride carries it from there. With {@code ship} null (the hull came out as loose blocks) {@code lies} gives the place in the
     * world, and it stands there. Its mirror is made again on the far side.
     */
    public static void crossed(ServerPlayer player, ServerLevel to, @javax.annotation.Nullable SubLevel ship, java.util.function.UnaryOperator<Vec3> lies,
            java.util.function.UnaryOperator<Vec3> faces) {
        LinkState state = Links.state(player);
        LinkState.Link link = state.link().orElse(null);
        LinkState.Aboard aboard = link == null ? null : link.aboard().orElse(null);
        if (aboard == null) {
            return;
        }
        Vec3 local = lies.apply(aboard.local());
        Optional<Vec3> facing = aboard.facing().map(faces);
        LinkState.Place from = link.from();
        Vec3 at = ship == null ? local : ship.logicalPose().transformPosition(local);
        float[] look = facing.map(way -> AboardFacing.world(ship == null ? new org.joml.Quaterniond() : ship.logicalPose().orientation(),
                way.x, way.y, way.z, from.yaw())).orElse(new float[] {from.yaw(), from.pitch()});
        Optional<LinkState.Aboard> now = ship == null ? Optional.empty() : Optional.of(new LinkState.Aboard(ship.getUniqueId(), local, facing));
        player.setData(com.voidreclaimer.registry.ModAttachments.LINK, state.withLink(link.withAboard(now).carriedTo(to.dimension(), at, look[0], look[1])));
        drop(player.getUUID());
    }

    /**
     * Whether {@code at} is within the pull of a black hole, which may take a ship there whole: a body left aboard waits outside it, since
     * where the edge took the ship it would be lost on waking ({@link #ride}; Running page row {@code n1119n-uplink-black-hole}).
     */
    public static boolean inPull(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }

    /**
     * The body left on a ship goes where its spot on the deck goes, and its mirror with it, as a seat aboard carries its body
     * ({@code UplinkSeatBlockEntity}): a ship parked when the body was left can move later. A ship that isn't loaded doesn't move, so the
     * body stays where it was last carried to; one that is gone for good leaves it there too. A spot within a black hole's pull is not
     * followed ({@link #inPull}): the body waits at the last spot outside and rides on when the ship comes out. A ship that turns turns the
     * body's facing too ({@link AboardFacing}; a link from before the facing was kept keeps the facing it had). Ahead of the link's own
     * tick ({@link #onRide}), so a wake this tick lands on the spot, facing the way it faces, as it is now.
     */
    private static void ride(ServerPlayer player) {
        UUID id = player.getUUID();
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null || link.aboard().isEmpty() || link.seat().filter(id::equals).isEmpty()) {
            return;
        }
        LinkState.Aboard aboard = link.aboard().get();
        ServerLevel level = player.server.getLevel(link.from().dimension());
        SubLevel ship = level == null ? null : Holds.ship(level, aboard.ship());
        if (ship == null) {
            return;
        }
        Vec3 at = ship.logicalPose().transformPosition(aboard.local());
        if (inPull(level, at)) {
            return;
        }
        LinkState.Place from = link.from();
        float[] facing = aboard.facing()
                .map(local -> AboardFacing.world(ship.logicalPose().orientation(), local.x, local.y, local.z, from.yaw()))
                .orElse(new float[] {from.yaw(), from.pitch()});
        boolean turned = AboardFacing.turned(facing[0], from.yaw()) || Math.abs(facing[1] - from.pitch()) > AboardFacing.TURNED;
        if (at.distanceToSqr(from.position()) > CARRIED * CARRIED || turned) {
            Links.homeCarriedTo(player, at, facing[0], facing[1]);
        }
        BodyHost mirror = MIRRORS.get(id);
        if (mirror != null && !mirror.isRemoved()) {
            if (mirror.position().distanceToSqr(at) > CARRIED * CARRIED) {
                mirror.teleportTo(at.x, at.y, at.z);
            }
            if (AboardFacing.turned(facing[0], mirror.getYRot()) || Math.abs(facing[1] - mirror.getXRot()) > AboardFacing.TURNED) {
                mirror.setYRot(facing[0]);
                mirror.setXRot(facing[1]);
                mirror.setYBodyRot(facing[0]);
                mirror.setYHeadRot(facing[0]);
            }
        }
    }

    /**
     * The main body just woken where it was left on a ship ({@link LinkState.Link#aboard}) stands on that ship's deck as the deck is now
     * when any of its boxes, standing as the world is, would be in the hull ({@link Holds#inShip}): a deck that has rolled or pitched since
     * it was left, by a few degrees for a long body's bow or wingtip, and all of it on a ship turned over, whose deck is then over the
     * body's head. It is held in the ship's frame as the hold rule would hold it there, or set down clear of the hull where nothing would
     * ({@link Holds#standOn}), moving with the ship: it takes the ship's speed at its spot first, and its client is told. On a deck it
     * stands on clear of, level or not, it only takes the ship's speed at its spot, and the hold rule takes it a tick later, at rest in the
     * frame (known issue {@code held-server-moved-wake}: left at rest in the world, a moving deck's rule took it in at the deck's speed
     * backwards and it slid off). Only where it woke on its spot, as the ride keeps it ({@link #ON_SPOT}), and
     * carried the last step's travel of a ship that moves; a ship that isn't loaded yet is waited for ({@link #standOnceLoaded}); a spot within a black hole's pull (the link waits
     * outside it), leaves the body as it woke. Called last in the wake, after the player is saved and the link's end is told: an addon's
     * hold listener can stop only this.
     */
    static void standAboard(ServerPlayer player, LinkState.Link link) {
        LinkState.Aboard aboard = link.aboard().orElse(null);
        if (aboard == null || link.seat().filter(player.getUUID()::equals).isEmpty() || !player.level().dimension().equals(link.from().dimension())) {
            return;
        }
        SubLevel ship = Holds.ship(player.level(), aboard.ship());
        if (ship == null) {
            // After a far link the body's chunks, and the ship in them, come in only now that the player is back.
            WOKEN.put(player.getUUID(), new Woken(link, aboard, player.server.getTickCount()));
            return;
        }
        stand(player, link, aboard, ship);
    }

    /** Whether {@code player} woke on a ship that is not loaded yet and is still to be stood on it. */
    static boolean waitsForItsShip(ServerPlayer player) {
        return WOKEN.get(player.getUUID()) != null;
    }

    /**
     * One tick of a body woken before its ship was loaded ({@link #standAboard}): it is stood on the ship in the tick the ship is there, as
     * the wake would have stood it, and is left as it woke when that will not come ({@link #afterWake}).
     */
    private static void standOnceLoaded(ServerPlayer player) {
        Woken woken = WOKEN.get(player.getUUID());
        if (woken == null) {
            return;
        }
        LinkState.Place from = woken.link().from();
        UUID id = woken.aboard().ship();
        SubLevel ship = Holds.ship(player.level(), id);
        boolean elsewhere = !player.isAlive() || Links.state(player).linked() || !player.level().dimension().equals(from.dimension());
        boolean taken = Holds.isHeld(player) || player.isPassenger() || com.voidreclaimer.api.CarriedEntities.isCarried(player);
        SavedHold.Step step = afterWake(Holds.gone(player.level(), id), ship != null, elsewhere || taken, player.position(), from.position(),
                player.server.getTickCount() - woken.tick());
        if (step == SavedHold.Step.WAIT) {
            return;
        }
        WOKEN.remove(player.getUUID());
        if (step == SavedHold.Step.RESUME) {
            try {
                stand(player, woken.link(), woken.aboard(), ship);
            } catch (RuntimeException e) {
                VoidReclaimer.LOGGER.error("A hold listener threw as {} was stood on the ship {} it woke on", player.getUUID(), id, e);
            }
        }
    }

    /**
     * What a body woken before its ship was loaded does this tick, as a held body whose ship unloaded waits ({@link SavedHold#step}, and
     * its {@link SavedHold#WAIT_UNLOADED} ticks): {@code RESUME} stands it on the ship. It gives up once it is no longer the body that woke
     * there: {@code elsewhere} (dead, linked again, in another dimension, or held, seated or carried by something), or more than
     * {@link #ON_SPOT} from where its link was ({@code from}), where the wake leaves a body alone too. Pure.
     */
    static SavedHold.Step afterWake(boolean gone, boolean loaded, boolean elsewhere, Vec3 body, Vec3 from, int waited) {
        return SavedHold.step(gone, loaded, elsewhere || body.distanceToSqr(from) > ON_SPOT * ON_SPOT, waited);
    }

    /** The rest of {@link #standAboard}, once {@code ship} is there. */
    private static void stand(ServerPlayer player, LinkState.Link link, LinkState.Aboard aboard, SubLevel ship) {
        ServerLevel level = player.serverLevel();
        Vec3 at = ship.logicalPose().transformPosition(aboard.local());
        double trail = trail(level, aboard.ship(), at);
        Vec3 from = link.from().position();
        if (!wokeOnSpot(player.position(), from, at, trail, inPull(level, at))) {
            return;
        }
        if (at.distanceToSqr(player.position()) > CARRIED * CARRIED) {
            // The ride carries the link ahead of the link's own tick, but a wake from elsewhere in the tick comes after the ship moved.
            player.teleportTo(at.x, at.y, at.z);
        }
        // At the ship's speed there first, on any deck: one it stands on clear of, level and moving, takes it into its frame a tick later
        // by the hold rule, at rest only if it moves as the deck does (at rest in the world, it was taken in at the deck's speed backwards
        // and slid off: known issue held-server-moved-wake).
        moveWith(player, ship, at);
        if (!Holds.inShip(player, ship)) {
            return;
        }
        holdOrSetDown(player, ship, net.minecraft.core.Direction.UP, at);
    }

    /**
     * The wake's first choice ({@link #standAboard}): whether a body woken at {@code body} woke on its spot on the ship, so that the wake
     * stands it there. It did when it is within {@link #ON_SPOT} of where its link was ({@code from}), that place is within a tick's travel
     * of the spot ({@code trail}, {@link #trail}) and {@link #ON_SPOT} of the spot as the ship lies now ({@code at}), and the spot is out of
     * a black hole's pull ({@code inPull}). Pure: the wake and {@code link status} ({@code debug/UplinkRideReadout}) both ask it.
     */
    public static boolean wokeOnSpot(Vec3 body, Vec3 from, Vec3 at, double trail, boolean inPull) {
        return !(body.distanceToSqr(from) > ON_SPOT * ON_SPOT || at.distanceTo(from) > trail + ON_SPOT || inPull);
    }

    /**
     * A tick's travel, in blocks, of {@code at} on the ship {@code ship} at the ship's own speed (Sable's, which a teleport does not change),
     * which a wake after the ship's step and before the ride trails by: not ShipMotion's speed read over a second, which a teleport in that
     * second makes as long as the jump. Read only.
     */
    public static double trail(ServerLevel level, UUID ship, Vec3 at) {
        return ShipHistory.pointVelocity(level, ship, at).scale(1.0 / 20.0).length();
    }

    /** The mirror standing for {@code player}'s main body left through its own Uplink, or null where none is loaded. Read only. */
    @javax.annotation.Nullable
    public static LivingEntity mirror(UUID player) {
        BodyHost mirror = MIRRORS.get(player);
        return mirror == null || mirror.isRemoved() ? null : mirror;
    }

    /**
     * Gives {@code player}, at {@code at} on {@code ship}, the ship's speed there as a hold reads it ({@code ShipMotion.speedAt}), and tells
     * its client: so a hold, now or the rule's a tick later, takes it at rest in the ship's frame.
     */
    private static void moveWith(ServerPlayer player, SubLevel ship, Vec3 at) {
        // The speed a hold takes as the ship's there (Holds.relativeSpeed): so the body stands at rest in the frame. The client is told it
        // before the hold, whose word it reads its speed in the frame by: told after, it would take the body at the ship's speed less, and
        // the motion packet would come as a knock that brings it back but for the gap between the two sides' reads of the ship's speed.
        player.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(player.serverLevel(), ship, at));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
    }

    /** Holds {@code player}, moving with {@code ship} already ({@link #moveWith}), on its face {@code up}, or sets it down going on at the ship's own speed. */
    private static void holdOrSetDown(ServerPlayer player, SubLevel ship, net.minecraft.core.Direction up, Vec3 at) {
        if (!Holds.standOn(player, ship, up)) {
            setDown(player, ship, at);
        }
    }

    /** Set down, not held: {@code player} goes on at {@code ship}'s own speed there (Sable's, a tick's travel). */
    private static void setDown(ServerPlayer player, SubLevel ship, Vec3 at) {
        player.setDeltaMovement(ShipHistory.pointVelocity(player.serverLevel(), ship.getUniqueId(), at).scale(1.0 / 20.0));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
    }

    /** {@link #standOn} for a body that rode a deck held in the world's frame: it rides on so ({@link Holds#rideOn}). */
    static void rideOn(ServerPlayer player, Holds.Riding riding, Vec3 at) {
        moveWith(player, riding.deck(), at);
        if (!Holds.rideOn(player, riding)) {
            setDown(player, riding.deck(), at);
        }
    }

    /**
     * Stands {@code player}, put at its feet on {@code ship} at {@code at}, on the ship's face {@code up} at rest in the ship's frame
     * ({@link Holds#standOn}), or, where nothing holds it there, sets it down moving at the ship's own speed at {@code at}: a wake onto a
     * deck that has turned since ({@link #standAboard}), and a link or hop into a body the ship held ({@code Links.standOnItsShip}, known
     * issue {@code orbit-scene-aboard}: put down at rest in the world, the hold rule took it into the frame of a moving deck at the deck's
     * speed backwards, and it slid off). Its client is told its speed. Server only; an addon's hold listener may throw from in here.
     */
    static void standOn(ServerPlayer player, SubLevel ship, net.minecraft.core.Direction up, Vec3 at) {
        moveWith(player, ship, at);
        holdOrSetDown(player, ship, up, at);
    }

    /** Every tick, ahead of the link's own ({@code Links.onServerTick}), which may wake a body this tick. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onRide(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ride(player);
            standOnceLoaded(player);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                keepMirror(player);
                UplinkLamp.look(player);
            }
            MIRRORS.keySet().removeIf(id -> {
                boolean offline = server.getPlayerList().getPlayer(id) == null;
                if (offline) {
                    MIRRORS.get(id).discard();
                }
                return offline;
            });
        }
    }

    private static void keepMirror(ServerPlayer player) {
        UUID id = player.getUUID();
        Optional<LinkState.Link> link = Links.state(player).link().filter(found -> found.seat().filter(id::equals).isPresent());
        BodyHost mirror = MIRRORS.get(id);
        ServerLevel level = link.map(found -> player.server.getLevel(found.from().dimension())).orElse(null);
        if (link.isEmpty() || level == null) {
            drop(id);
        } else if ((mirror == null || mirror.isRemoved()) && level.hasChunkAt(BlockPos.containing(link.get().from().position()))) {
            LinkState.Place at = link.get().from();
            BodySnapshot.load(link.get().home(), level.registryAccess()).ifPresent(home -> {
                BodyHost made = BodyHost.spawn(level, at.position(), HostRole.MIRROR, home.body(), id);
                made.setYRot(at.yaw());
                made.setXRot(at.pitch());
                made.setYBodyRot(at.yaw());
                if (link.get().reach().isPresent()) {
                    made.setData(ModAttachments.UPLINK_LAMP, UplinkLamp.LINKED);
                }
                MIRRORS.put(id, made);
            });
        }
    }

    private static void drop(UUID player) {
        BodyHost mirror = MIRRORS.remove(player);
        if (mirror != null) {
            mirror.discard();
        }
    }

    /** At once: the body is about to stand where its mirror does. */
    @SubscribeEvent
    static void onLinkEnded(ShellLinkEvent.Ended event) {
        drop(event.getPlayer().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MIRRORS.clear();
    }
}
