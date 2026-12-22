package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.BodySwapEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyHeading;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * A player climbs out of their main body into another of their own that stands parked beside them: that one is the main body from then on,
 * and the one they leave is an ordinary shell where they stood (the owner's answer, 2026-12-22). Nothing is linked and nobody waits at home,
 * so it needs no signal and ends by itself never: the way back is to climb again.
 *
 * <p>Each body keeps what is its own ({@link BodySnapshot}): items, charge, health, tether, effects, parts, paint and name. The reserve is
 * the mind's and comes along, up to what the new main body can store; the rest waits in the body left ({@link LeftDust}).
 *
 * <p>The order is {@link Docks}'s and {@link Links}'s, for the same reason. Every refusal comes first ({@link #gate}). The body left is in
 * the outbox, under a new id, and the one entered is gone from the list, in the same player-file write that puts the new body on the player
 * ({@link Links#saveNow}); a chunk saves later. So a crash before that write finds everything as it was, and one after it rebuilds the body
 * left from the outbox and has the old copy of the one entered give way ({@link Links#replaced}).
 */
public final class Climbs {
    private static final Logger LOGGER = LogUtils.getLogger();

    private Climbs() {}

    /**
     * What {@link #climb} asks before an addon has its say, with nothing changed: the first no, or null. A refusal by a number (too far,
     * speeds that differ) keeps what was {@code measured} and the {@code most} allowed, NaN for every other.
     */
    public record Gate(@Nullable Links.Result refusal, double measured, double most) {
        static Gate of(@Nullable Links.Result refusal) {
            return new Gate(refusal, Double.NaN, Double.NaN);
        }
    }

    /** {@link #climb}'s gate for {@code player} into {@code shell}, asked without climbing. */
    public static Gate gate(ServerPlayer player, BodyHost shell) {
        if (!Links.present(player)) {
            return Gate.of(Links.Result.PLAYER_GONE);
        }
        LinkState state = Links.state(player);
        if (state.linked()) {
            return Gate.of(Links.Result.ALREADY_LINKED);
        }
        // A link asked for from this body, by its Uplink and its signal, would start from the other.
        if (Links.linkOnItsWay(player)) {
            return Gate.of(Links.Result.WAITING);
        }
        if (player.isPassenger()) {
            return Gate.of(Links.Result.RIDING);
        }
        if (shell.isRemoved() || shell.isDeadOrDying() || shell.role() != HostRole.SHELL) {
            return Gate.of(Links.Result.NOT_A_SHELL);
        }
        if (!player.getUUID().equals(shell.owner())) {
            return Gate.of(Links.Result.NOT_YOURS);
        }
        // One the list does not know can't be told from a copy a crash left, and climbing into such a copy would make its items twice.
        if (Links.stale(shell) || state.known(shell.getUUID()).isEmpty()) {
            return Gate.of(Links.Result.NOT_A_SHELL);
        }
        // What the frame keeps for its undock (LinkState.Dock) is the main body's: a frame left behind would lose it.
        if (holdsOne(Bodies.data(player)) || holdsOne(Bodies.data(shell))) {
            return Gate.of(Links.Result.BODY_DOCKED);
        }
        if (shell.level() != player.level()) {
            return Gate.of(Links.Result.BODY_TOO_FAR);
        }
        double gap = Docks.gap(player.getBoundingBox(), shell.getBoundingBox());
        if (gap > Config.LINK_DOCK_REACH.get()) {
            return new Gate(Links.Result.BODY_TOO_FAR, gap, Config.LINK_DOCK_REACH.get());
        }
        double speed = Docks.speedAgainst(player, shell);
        if (speed > Config.LINK_DOCK_MOST_SPEED.get()) {
            return new Gate(Links.Result.BODY_MOVING, speed, Config.LINK_DOCK_MOST_SPEED.get());
        }
        if (Holds.frameIfLeft(player) == null && onMovingShip(player, shell)) {
            return Gate.of(Links.Result.WOULD_DRIFT_OFF);
        }
        return Gate.of(null);
    }

    /**
     * Whether the two are aboard a ship that moves: the player's by the Uplink's own rule, or, for one who flies over a deck without having
     * touched it, the ship the parked body stands held on.
     */
    private static boolean onMovingShip(ServerPlayer player, BodyHost shell) {
        Links.HeldOn on = Links.HeldOn.of(shell);
        return BodyUplink.onMovingShip(player) || on != null && Holds.ship(player.level(), on.ship()) instanceof ServerSubLevel ship
                && ShipHistory.pointVelocity(ship, player.position()).length() >= BodyUplink.PARKED_SPEED;
    }

    /**
     * The ship and face that will hold the body {@code player} leaves: the frame the hold rule finds for it as it is parked, which it has
     * for a player who flies over the deck too, and is held by nothing until they leave. Where there is none, the one that holds it now.
     */
    @Nullable
    private static Links.HeldOn leftOn(ServerPlayer player) {
        HoldRule.Frame frame = Holds.frameIfLeft(player);
        if (frame == null) {
            return Links.HeldOn.of(player);
        }
        return Holds.isWorld(frame.ship()) ? null : new Links.HeldOn(frame.ship(), frame.up());
    }

    private static boolean holdsOne(BodyData body) {
        return body.docked() != null || !body.unread().docked().isEmpty();
    }

    /** {@code player} climbs into {@code shell}, a parked body of theirs. Everything that can refuse is asked first. */
    public static Links.Result climb(ServerPlayer player, BodyHost shell) {
        Gate gate = gate(player, shell);
        if (gate.refusal() != null) {
            return gate.refusal();
        }
        UUID entered = shell.getUUID();
        if (cancelled(player, entered)) {
            return Links.Result.CANCELLED;
        }
        // Asked again: a listener may have moved, linked or docked one of the two, or taken the shell off the list.
        gate = gate(player, shell);
        if (gate.refusal() != null) {
            return gate.refusal();
        }
        ServerLevel level = player.serverLevel();
        LinkState.Place stood = Links.place(player);
        BodyHeading heading = BodyTurning.of(player);
        LinkState.Place at = Links.inWorld(level, new LinkState.Place(stood.dimension(), standsAt(player), heading.yaw(), heading.pitch()));
        Links.HeldOn leftOn = leftOn(player);
        Links.HeldOn enteredOn = Links.HeldOn.of(shell);

        BodySnapshot own = BodySnapshot.take(player);
        BodySnapshot parked = BodySnapshot.of(shell);
        // The reserve is the mind's, and its room is the main body's: what the new one can't store waits in the body left.
        DustData reserve = player.getData(ModAttachments.DUST);
        DustData all = reserve.plus(own.leftDust()).plus(parked.leftDust());
        float capacity = Config.DUST_CAPACITY.get().floatValue() + parked.dustCapacity(player.registryAccess());
        BodySnapshot leaving = own.withLeftDust(all.over(capacity));
        CompoundTag tag = Links.saved(leaving, player);
        if (tag == null) {
            return Links.Result.FAILED;
        }
        UUID left = UUID.randomUUID();
        // Read after the snapshot, which may tidy the cursor into the body, and after the event, whose listeners may have changed the list.
        LinkState before = Links.state(player);
        LinkState.KnownShell known = before.known(entered).orElseGet(() -> Links.seen(shell));
        // The hand's slot stays the one picked: the items change with the body, the choice does not jump.
        // Its issued parts are the main body's again, so of the issue the player is on now: one taken off goes back on.
        BodySnapshot entering = parked.withLeftDust(DustData.EMPTY).withSelected(own.selected())
                .withBody(IssuedParts.reissued(parked.body(), IssuedParts.current(player)));
        // A big body flies the way it points, so its player looks along it, as after a link; in any other the view goes on as it was.
        boolean turnsSlowly = Double.isFinite(BodyTurning.degreesPerTick(Bodies.view(shell).stats()));
        Links.arrive(player, level, shell.position(), turnsSlowly ? shell.getYRot() : stood.yaw(), turnsSlowly ? shell.getXRot() : stood.pitch());
        // A dock left on the list with nothing docked (a debug reset) is no one's, as at a dock.
        player.setData(ModAttachments.LINK, before.withoutDocks().withoutOutbox(entered).withKnown(known.destroyed())
                .withOutbox(new LinkState.Outbox(left, Links.FIRST_EPOCH, tag, at, false))
                .withKnown(new LinkState.KnownShell(left, Links.FIRST_EPOCH, at, false, false).withRelays(RangeModule.carries(leaving))));
        Optional<BodyHost> put = Links.restored(level, at, left, Links.FIRST_EPOCH, leaving, player);
        if (!Links.wear(player, entering)) {
            put.ifPresent(BodyHost::discard);
            player.setData(ModAttachments.LINK, before);
            Links.wear(player, own);
            Links.arrive(player, level, stood.position(), stood.yaw(), stood.pitch());
            return Links.Result.FAILED;
        }
        player.setData(ModAttachments.DUST, all.upTo(capacity));
        // One the level won't take yet stays in the outbox, which puts it back once it can.
        put.ifPresentOrElse(host -> {
            Outboxes.settled(left);
            standAsItWas(host, leftOn);
        }, () -> LOGGER.warn("The body {} climbed out of could not be put in the world yet: it stays in the outbox", player.getScoreboardName()));
        shell.discard();
        Links.settle(player);
        Links.standOnItsShip(player, enteredOn);
        Links.saveNow(player.server);
        Links.tell(new BodySwapEvent.Swapped(player, entered, left));
        return Links.Result.CLIMBED;
    }

    /**
     * Where {@code player}'s body stands in the world: for one a ship holds, its feet there by the ship's pose now. Its own place is put
     * right once a tick, after the ships move, so in between it can be a tick of the deck's travel behind, and the body left would be too.
     */
    private static Vec3 standsAt(ServerPlayer player) {
        Hold hold = Holds.of(player);
        var ship = hold == null || Holds.isWorld(hold.ship) ? null : Holds.ship(player.level(), hold.ship);
        return ship == null ? player.position() : ship.logicalPose().transformPosition(hold.feet);
    }

    /**
     * The body left, where a ship will hold it ({@link #leftOn}): it goes on with the ship, held on that face, where the hold rule would hold it.
     * An addon's hold listener that throws counts as one that refuses: logged, and the body is left free there.
     */
    private static void standAsItWas(BodyHost host, @Nullable Links.HeldOn on) {
        Links.movesWithItsShip(host, on);
        var ship = on == null ? null : Holds.ship(host.level(), on.ship());
        if (ship == null) {
            return;
        }
        try {
            Holds.standOn(host, ship, on.up());
        } catch (RuntimeException e) {
            LOGGER.error("A hold listener threw as the body {} was left standing on the ship {}", host.getUUID(), on.ship(), e);
        }
    }

    /** Tells {@code player} on the action bar what a climb into {@code shell} did: done, with any dust that had no room, or "Can't:" and why. */
    public static void say(ServerPlayer player, Links.Result result, BodyHost shell) {
        player.displayClientMessage(result == Links.Result.CLIMBED ? done(player) : refused(player, result, shell), true);
    }

    private static Component done(ServerPlayer player) {
        float left = lastLeft(player);
        return left > 0f ? Component.translatable("message.void_reclaimer.climb.done_dust", (int) Math.ceil(left))
                : Component.translatable("message.void_reclaimer.climb.done");
    }

    /** The dust in the body {@code player} climbed out of last: the newest on their list. */
    private static float lastLeft(ServerPlayer player) {
        var shells = Links.state(player).shells();
        return !shells.isEmpty() && player.serverLevel().getEntity(shells.get(shells.size() - 1).shell()) instanceof BodyHost host
                ? LeftDust.in(host).total() : 0f;
    }

    private static Component refused(ServerPlayer player, Links.Result result, BodyHost shell) {
        String key = result == Links.Result.BODY_MOVING ? "message.void_reclaimer.separate.dock_refused_speed"
                : result == Links.Result.BODY_TOO_FAR ? "message.void_reclaimer.separate.dock_refused_far" : null;
        Gate gate = key == null ? null : gate(player, shell);
        if (gate != null && gate.refusal() == result && !Double.isNaN(gate.measured())) {
            String[] shown = DockNumbers.shown(gate.measured(), gate.most());
            return Component.translatable(key, result.text(), shown[0], shown[1]);
        }
        return Component.translatable("message.void_reclaimer.separate.dock_refused", result.text());
    }

    /** The nearest parked shell of {@code player}'s within {@code reach} blocks, box to box, in their level: for the debug command. */
    public static Optional<BodyHost> nearest(ServerPlayer player, double reach) {
        AABB box = player.getBoundingBox();
        return player.level().getEntitiesOfClass(BodyHost.class, box.inflate(reach),
                        host -> host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()) && Docks.gap(box, host.getBoundingBox()) <= reach)
                .stream().min(Comparator.comparingDouble(host -> Docks.gap(box, host.getBoundingBox())));
    }

    /** An addon's listener that throws counts as a no: nothing has changed yet. */
    private static boolean cancelled(ServerPlayer player, UUID entered) {
        try {
            return NeoForge.EVENT_BUS.post(new BodySwapEvent.Pre(player, entered)).isCanceled();
        } catch (RuntimeException e) {
            LOGGER.error("A listener threw before {} could climb into another body", player.getScoreboardName(), e);
            return true;
        }
    }
}
