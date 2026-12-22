package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.event.BodyDockEvent;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.slf4j.Logger;

/**
 * A body docks into a bigger frame of its own and becomes its core, and leaves it again (the modular body; the Modular Body page, rows
 * {@code n1119k-body-*}; {@code docs/design/body.md}). The main body only, one body in one frame for now ({@link Links.Result#ONE_DOCK}).
 *
 * <p>A dock is {@link Links}'s join, and for the same reason: the frame's row on the list says gone in the same write that puts its body
 * and items on the player, and the player file is saved first, so a copy of the frame a crash leaves on disk gives way. Its items join the
 * body's, among the waiting items, and its own charge and the docked body's own health wait in the list ({@link LinkState.Dock}): the two
 * run on the docked core and fly on the frame's health. The frame's own tether and effects wait there too, and go back to it (L76); a
 * frame put back beyond its leash from its anchor comes back unclipped ({@link #leftClipped}).
 *
 * <p>An undock is the split: the frame goes into the outbox before it is put back in the world, under its own id, list row and picker
 * number at a newer link number, so any older copy on disk stays a stale one. It takes the inventory rows the docked body does not open, and
 * its charge back; the docked body takes its health back. Where the two stood parked on a deck, the frame is parked there in their place.
 *
 * <p>A death is an undock too, the escape pod ({@link #onDeath}): the frame is left a wreck where the two died, and the docked body flies on.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Docks {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Ticks in a second, for {@code link.dockMostSpeed}. */
    private static final double TICKS_PER_SECOND = 20.0;
    /** The main inventory's size: the slots above it (armor, the offhand) stay with the player on an undock. */
    private static final int MAIN = 36;
    /** How fast the escape pod throws the docked body clear of its wrecked frame, in blocks a tick: five blocks a second. */
    private static final double THROWN = 0.25;

    private Docks() {}

    /**
     * What {@link #dock} asks before an addon has its say, in the same order and with nothing changed: {@code refusal} the first no, or
     * null where the dock goes on to fire {@link BodyDockEvent.Dock}; {@code whole} the two as one body, where the gate got that far; and
     * {@code spot}, where the frame stands parked on a deck, the place the two take there. {@code link dockgate} reads it too
     * ({@code debug/DockGateReadout}), so the readout can never tell another rule than the dock's. A refusal by a number (too far, speeds
     * that differ) keeps what was {@code measured} and the {@code most} allowed, which the "Can't: ..." message shows ({@link #say}); NaN
     * for every other gate.
     */
    public record Gate(@Nullable Links.Result refusal, @Nullable BodyView whole, @Nullable Vec3 spot, double measured, double most) {
        public Gate(@Nullable Links.Result refusal, @Nullable BodyView whole, @Nullable Vec3 spot) {
            this(refusal, whole, spot, Double.NaN, Double.NaN);
        }

        static Gate no(Links.Result refusal) {
            return new Gate(refusal, null, null);
        }

        static Gate no(Links.Result refusal, double measured, double most) {
            return new Gate(refusal, null, null, measured, most);
        }
    }

    /** {@link #dock}'s gate for {@code player} into {@code frame}, asked without docking ({@link Gate}). */
    public static Gate gate(ServerPlayer player, BodyHost frame) {
        if (!Links.present(player)) {
            return Gate.no(Links.Result.PLAYER_GONE);
        }
        LinkState state = Links.state(player);
        if (state.linked()) {
            return Gate.no(Links.Result.ALREADY_LINKED);
        }
        if (frame.isRemoved() || frame.isDeadOrDying() || frame.role() != HostRole.SHELL || Links.stale(frame)) {
            return Gate.no(Links.Result.NOT_A_SHELL);
        }
        if (!player.getUUID().equals(frame.owner())) {
            return Gate.no(Links.Result.NOT_YOURS);
        }
        BodyData body = Bodies.data(player);
        BodyData frameBody = Bodies.data(frame);
        if (holdsOne(body) || holdsOne(frameBody)) {
            return Gate.no(Links.Result.ONE_DOCK);
        }
        if (!Bodies.chassisKey(body).filter(Bodies.view(frame).chassis()::takes).isPresent()) {
            return Gate.no(Links.Result.WRONG_FRAME);
        }
        if (frame.level() != player.level()) {
            return Gate.no(Links.Result.FRAME_TOO_FAR);
        }
        double gap = gap(player.getBoundingBox(), frame.getBoundingBox());
        if (gap > Config.LINK_DOCK_REACH.get()) {
            return Gate.no(Links.Result.FRAME_TOO_FAR, gap, Config.LINK_DOCK_REACH.get());
        }
        double speed = speedAgainst(player, frame);
        if (speed > Config.LINK_DOCK_MOST_SPEED.get()) {
            return Gate.no(Links.Result.SPEEDS_DIFFER, speed, Config.LINK_DOCK_MOST_SPEED.get());
        }
        BodyView whole = whole(player, frame);
        if (!BodyRules.coreRuns(whole.stats().coreTier(), frameBody)) {
            return new Gate(Links.Result.CORE_TOO_WEAK, whole, null);
        }
        // A frame parked on a deck gives the two its place there, still parked.
        Hold hold = Holds.of(frame);
        Vec3 spot = null;
        if (hold != null && hold.big()) {
            spot = Holds.parkSpotFor(frame, whole);
            if (spot == null) {
                return new Gate(Links.Result.NO_ROOM, whole, null);
            }
        }
        return new Gate(null, whole, spot);
    }

    /** {@code player}'s body docked into {@code frame}, as one body: what {@link #gate} weighs the core and the room by. */
    public static BodyView whole(ServerPlayer player, BodyHost frame) {
        return Bodies.preview(Bodies.data(frame).withDocked(Bodies.data(player)), player.registryAccess());
    }

    /** Whether {@code frame}'s chassis takes the body {@code player} flies as its core, whatever else the gate asks. */
    public static boolean takes(net.minecraft.world.entity.player.Player player, BodyHost frame) {
        return Bodies.chassisKey(Bodies.data(player)).filter(Bodies.view(frame).chassis()::takes).isPresent();
    }

    /** Docks {@code player}'s main body into {@code frame}, a parked shell of theirs, as its core. Everything that can refuse is asked first. */
    public static Links.Result dock(ServerPlayer player, BodyHost frame) {
        Gate gate = gate(player, frame);
        if (gate.refusal() != null) {
            return gate.refusal();
        }
        BodyData frameBody = Bodies.data(frame);
        Vec3 spot = gate.spot();
        if (cancelled(player, new BodyDockEvent.Dock(player, frame.getUUID()))) {
            return Links.Result.CANCELLED;
        }
        BodySnapshot.take(player);
        BodySnapshot parked = BodySnapshot.of(frame);
        ModCodecs.Kept<ItemStack> carried = parked.stacks(player.registryAccess());
        BodyData inner = Bodies.data(player);
        // Only the outer body's waiting items are handed out, so the docked body's wait with the frame's.
        BodyData.Unread innerUnread = inner.unread();
        BodyData docked = frameBody.withDocked(inner.withPending(List.of())
                        .withUnread(new BodyData.Unread(innerUnread.sections(), innerUnread.modules(), List.of(), innerUnread.docked())))
                .plusPending(inner.pending()).plusUnreadPending(innerUnread.pending())
                .plusPending(carried.read()).plusUnreadPending(carried.unread());
        UUID id = frame.getUUID();
        // Read again: a listener of the event, or the snapshot tidying the cursor, may have changed the list since.
        LinkState now = Links.state(player);
        LinkState.KnownShell known = now.known(id).orElseGet(() -> Links.seen(frame));
        // A dock left on the list by a body replaced around it (a debug reset) has nothing docked to go back to: one body in one frame.
        player.setData(ModAttachments.LINK, now.withoutDocks().withoutOutbox(id).withKnown(known.destroyed())
                .withDock(new LinkState.Dock(id, Math.max(frame.epoch(), known.epoch()), player.getHealth(), parked.energy().energy(),
                        parked.tether(), parked.effects().stream().map(effect -> (CompoundTag) effect).toList())));
        Bodies.store(player, docked);
        // Dust left in the frame joins as its items do: what the reserve has room for now, the rest as room opens.
        LeftDust.set(player, LeftDust.in(player).plus(parked.leftDust()));
        LeftDust.pour(player, player);
        player.setHealth(Math.max(1f, Math.min(parked.health(), player.getMaxHealth())));
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(Math.min(energy.energy(), energy.capacity()), energy.capacity(), energy.lowPower()), true);
        if (spot != null) {
            // Before the frame goes, whose hold it takes; and before the save, so the player file has the two where they stand.
            Links.parkInPlaceOf(player, frame, spot);
        } else {
            Links.arrive(player, (ServerLevel) frame.level(), frame.position(), frame.getYRot(), frame.getXRot());
        }
        frame.discard();
        Links.settle(player);
        Links.saveNow(player.server);
        Links.tell(new BodyDockEvent.Docked(player, id));
        return Links.Result.DOCKED;
    }

    /**
     * Takes {@code player}'s docked body out of its frame: the frame is a parked shell again where the two stood, with the inventory rows the
     * docked body does not open, and the player flies the docked body.
     */
    public static Links.Result undock(ServerPlayer player) {
        if (!Links.present(player)) {
            return Links.Result.PLAYER_GONE;
        }
        LinkState state = Links.state(player);
        if (state.linked()) {
            return Links.Result.ALREADY_LINKED;
        }
        if (Bodies.data(player).docked() == null) {
            return Links.Result.NOT_DOCKED;
        }
        Optional<LinkState.Dock> dock = innermost(state);
        if (dock.isEmpty()) {
            LOGGER.warn("{}'s docked body has no dock on the list, so its frame leaves as a new shell", player.getScoreboardName());
        }
        UUID id = dock.map(LinkState.Dock::frame).orElseGet(UUID::randomUUID);
        if (cancelled(player, new BodyDockEvent.Undock(player, id))) {
            return Links.Result.CANCELLED;
        }
        return part(player, state, dock, id, false) ? Links.Result.UNDOCKED : Links.Result.FAILED;
    }

    /**
     * The escape pod (the Modular Body page, {@code n1119k-body-*}; modular body PR 2c): a main body with a body docked in it dies, and the
     * docked body gets out alive while the frame is left a wreck, with the inventory rows the docked body does not open. Not when the player
     * flies a shell ({@link Links#onDeath} has that), keeps its inventory by the game rule (the whole body is kept then), or dies the way a
     * black hole's edge kills ({@code #void_reclaimer:leaves_no_wreck}: everything is gone). At HIGH, with {@link Links#onDeath}, so the
     * death is called off before any listener of ours at NORMAL or below hears of it: no items fall, no death marker is set and no Backup
     * Core charge is spent. Not HIGHEST, which is left to addons: one that calls off the death there stops the escape, and nothing of it
     * happens (row {@code n1203s-escape-veto}; {@code DockingGameTests.anAddonAtHighestStopsAnEscape}). The two at HIGH never both act on
     * one death (this one only for a player not flying a shell, that one only for one who is, and either cancels when it acts), so the
     * order between them, the order they register in, changes nothing. If the frame can't be saved, the death goes on as one: the two are
     * one wreck.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator() && !player.isRemoved() && !player.hasDisconnected()
                && !Links.state(player).linked() && Bodies.data(player).docked() != null
                && !player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)
                && !event.getSource().is(ModTags.LEAVES_NO_WRECK)) {
            // Standing, so the snapshot puts an open crafting grid back in the inventory rather than on the floor.
            player.setHealth(1f);
            if (escape(player)) {
                event.setCanceled(true);
            } else {
                player.setHealth(0f);
            }
        }
    }

    /**
     * The escape pod's undock: as {@link #undock}, and the frame is left a wreck. Addons are told first, with an {@link BodyDockEvent.Undock}
     * that can't be cancelled ({@code isEscape}): a death is not an addon's to call off here, but its own death listener's (known issue L75).
     */
    static boolean escape(ServerPlayer player) {
        LinkState state = Links.state(player);
        Optional<LinkState.Dock> dock = innermost(state);
        if (dock.isEmpty()) {
            LOGGER.warn("{}'s docked body has no dock on the list, so its frame is left a wreck as a new shell", player.getScoreboardName());
        }
        UUID id = dock.map(LinkState.Dock::frame).orElseGet(UUID::randomUUID);
        Links.tell(new BodyDockEvent.Undock(player, id, true));
        boolean out = part(player, state, dock, id, true);
        if (out) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.body.escaped"), false);
        }
        return out;
    }

    /** The innermost dock on the list, the one an undock ends. */
    private static Optional<LinkState.Dock> innermost(LinkState state) {
        return state.docks().isEmpty() ? Optional.empty() : Optional.of(state.docks().get(state.docks().size() - 1));
    }

    /**
     * What an undock and the escape pod share: the frame, with the inventory rows the docked body does not open (armor and the offhand stay),
     * goes into the outbox and back on its row, under {@code id} at the next link number, before it is put back in the world where the two
     * stood; then the player wears the docked body with its own health back. A {@code wrecked} frame is a wreck on its row and in the world,
     * keeping everything it carried and was built from, issued parts too: the player goes on in the docked body, not a new starter one. False,
     * with nothing changed, if the frame can't be saved.
     */
    private static boolean part(ServerPlayer player, LinkState state, Optional<LinkState.Dock> dock, UUID id, boolean wrecked) {
        BodySnapshot.take(player);
        BodyData whole = Bodies.data(player);
        BodyData inner = whole.docked();
        BodyData frameBody = whole.withDocked(null);
        BodyStats innerStats = Bodies.preview(inner, player.registryAccess()).stats();
        BodyStats frameStats = Bodies.preview(frameBody, player.registryAccess()).stats();
        Inventory inventory = player.getInventory();
        List<Integer> leaving = new java.util.ArrayList<>();
        ListTag left = beyond(player, innerStats.inventorySlots(), leaving);
        float frameEnergy = Math.min(dock.map(LinkState.Dock::frameEnergy).orElse(0f), frameStats.energyCapacity());
        // The frame's own tether and effects, set aside at the dock (L76); a dock from before they were kept has none.
        ListTag frameEffects = new ListTag();
        dock.ifPresent(kept -> frameEffects.addAll(kept.frameEffects()));
        BodySnapshot frame = new BodySnapshot(frameBody, new EnergyData(frameEnergy, frameStats.energyCapacity(), frameEnergy <= 0f),
                dock.map(LinkState.Dock::frameTether).map(tether -> leftClipped(tether, player)).orElse(TetherData.NONE), left, 0, Math.min(player.getHealth(), frameStats.maxHealth()), frameEffects);
        CompoundTag tag = Links.saved(frame, player);
        if (tag == null) {
            return false;
        }
        // While the player still wears the two, whose hold this is.
        Links.HeldOn heldOn = Links.HeldOn.of(player);
        // Read again: a listener of the event, or the snapshot tidying the cursor, may have changed the list since.
        state = Links.state(player);
        // The newer of the dock's and the row's: a row that could not be read is dropped from the list, and a copy on disk must still give way.
        long epoch = dock.isPresent() ? Math.max(dock.get().epoch(), state.known(id).map(LinkState.KnownShell::epoch).orElse(0L)) + 1 : Links.FIRST_EPOCH;
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(player);
        LinkState.Place here = Links.place(player);
        LinkState.Place at = Links.inWorld(player.serverLevel(), new LinkState.Place(here.dimension(), Links.standsAt(player), heading.yaw(), heading.pitch()));
        // The row keeps its place on the list, so the frame keeps its picker number.
        player.setData(ModAttachments.LINK, state.withoutInnermostDock().withOutbox(new LinkState.Outbox(id, epoch, tag, at, false))
                .withKnown(new LinkState.KnownShell(id, epoch, at, wrecked, false).withRelays(RangeModule.carries(frame))));
        // One the level won't take stays in the outbox, and is looked for again, though an earlier put-back this session settled its id.
        Outboxes.undocking(id);
        Optional<BodyHost> back = Links.restored(player.serverLevel(), at, id, epoch, frame, player);
        back.ifPresentOrElse(host -> {
            Outboxes.settled(id);
            if (wrecked) {
                Wrecks.make(host);
                Wrecks.setDrifting(host);
                // The wreck as made, in the outbox at a newer link number, as after a scrap: a crash brings it back as it is, issued parts
                // and all, where the shell's copy above would come back with them left out, as a main body's wreck has them.
                Links.salvaged(host);
            } else {
                parkInTheirPlace(player, host);
                // One not parked there (held as one box, as a Mech is, or with no room to park) is held where the two stood, at once.
                if (Holds.of(host) == null) {
                    Links.standAsItWas(host, heldOn);
                }
            }
        }, () -> Outboxes.lookAgain(id));
        for (int slot : leaving) {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        Bodies.store(player, inner);
        player.setHealth(Math.max(1f, Math.min(dock.map(LinkState.Dock::health).orElse(player.getMaxHealth()), player.getMaxHealth())));
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(Math.min(energy.energy(), energy.capacity()), energy.capacity(), energy.lowPower()), true);
        player.inventoryMenu.sendAllDataToRemote();
        // At rest, as any body that arrives: the speed check must not hold the docked body to the speed the frame's thrusters flew.
        Links.settle(player);
        if (wrecked) {
            // Thrown out, away from the way the wreck drifts, so the two come apart.
            Vec3 drift = back.map(BodyHost::driftSpeed).filter(way -> way.lengthSqr() > 0.0).orElse(new Vec3(0.0, 1.0, 0.0));
            player.setDeltaMovement(drift.normalize().scale(-THROWN));
            player.hurtMarked = true;
        }
        Links.saveNow(player.server);
        Links.tell(new BodyDockEvent.Undocked(player, id, wrecked));
        // A docked body that is gone is no better to go on in than its frame was.
        GoneBodies.goOn(player);
        return true;
    }

    /** What {@code player} carries in the inventory rows past the first {@code open} slots, as saved, with those slots added to {@code leaving}. */
    static ListTag beyond(ServerPlayer player, int open, List<Integer> leaving) {
        ListTag all = new ListTag();
        player.getInventory().save(all);
        ListTag left = new ListTag();
        for (Tag entry : all) {
            int slot = ((CompoundTag) entry).getByte("Slot") & 255;
            if (slot >= open && slot < MAIN) {
                left.add(entry.copy());
                leaving.add(slot);
            }
        }
        return left;
    }

    /**
     * A frame put back where the two stood parked on a deck is parked there in their place, as a dock parks the two in the frame's (known
     * issue L76): the same frame and face, pointing the same way in it, going on over the deck as the two went. Before, it was put back free:
     * it stood still in the world while a moving deck went on, and the hold rule took it a tick later at the deck's own speed backwards, so
     * it slid. Before the player wears the docked body, whose hold this is. A frame held as one box (a Mech) is never parked; and where the
     * frame would not fit there, or an addon's hold listener refuses it or throws, it goes on as one held as one box does
     * ({@code Links.standAsItWas}): held on that face, or free at the ship's speed there, clear of its hull.
     */
    private static void parkInTheirPlace(ServerPlayer player, BodyHost frame) {
        Vec3 spot = Holds.parkSpotFor(player, Bodies.view(frame));
        if (spot != null) {
            Links.parkInPlaceOf(frame, player, spot);
        }
    }

    /**
     * The frame's tether as it is put back where the two stand: clipped still only within its leash of the anchor, in the anchor's level.
     * Nothing held it on the way there, and a leash met from beyond its length stops the frame leaving and pulls it back across the
     * distance. It keeps the anchor to recall to, and the recall's cooldown. An anchor built into a ship is far off in the ship's plot,
     * so a frame clipped to one comes back unclipped. Public for its GameTest.
     */
    public static TetherData leftClipped(TetherData tether, ServerPlayer player) {
        if (!tether.clipped() || tether.anchor().isEmpty()) {
            return tether;
        }
        net.minecraft.core.GlobalPos anchor = tether.anchor().get();
        boolean near = anchor.dimension() == player.level().dimension()
                && Vec3.atCenterOf(anchor.pos()).distanceTo(player.position()) <= com.voidreclaimer.Config.TETHER_LENGTH.get();
        return near ? tether : tether.withClipped(false);
    }

    /**
     * The separation key's dock or undock (modular body PR 3): a main body with a body docked in it undocks, innermost first; one near a parked
     * frame of its own that takes it docks into the nearest; otherwise nothing, and the key goes on to come apart or join as before. A player
     * flying a shell has nothing to dock.
     */
    public static Optional<Links.Result> byKey(ServerPlayer player) {
        if (Links.state(player).linked()) {
            return Optional.empty();
        }
        if (Bodies.data(player).docked() != null) {
            return Optional.of(undock(player));
        }
        return nearest(player).map(frame -> dock(player, frame));
    }

    /** Tells {@code player} on the action bar what a dock or an undock by key or by hand did: done, or "Can't:" and why. */
    public static void say(ServerPlayer player, Links.Result result) {
        say(player, result, null);
    }

    /**
     * {@link #say(ServerPlayer, Links.Result)} for a dock into {@code frame} (null where none was tried): a refusal by a number says it too,
     * what the gate measured and the most it allows ("Can't: match the frame's speed to dock (3.5 of 2.0 b/s)."), asked of {@link #gate}
     * again, which a refused dock left as it was; where the gate now says otherwise, only the reason.
     */
    public static void say(ServerPlayer player, Links.Result result, @Nullable BodyHost frame) {
        Component message = switch (result) {
            case DOCKED -> Component.translatable("message.void_reclaimer.separate.docked");
            case UNDOCKED -> Component.translatable("message.void_reclaimer.separate.undocked");
            default -> refused(player, result, frame);
        };
        player.displayClientMessage(message, true);
    }

    private static Component refused(ServerPlayer player, Links.Result result, @Nullable BodyHost frame) {
        String key = result == Links.Result.SPEEDS_DIFFER ? "message.void_reclaimer.separate.dock_refused_speed"
                : result == Links.Result.FRAME_TOO_FAR ? "message.void_reclaimer.separate.dock_refused_far" : null;
        if (key != null && frame != null) {
            Gate gate = gate(player, frame);
            if (gate.refusal() == result && !Double.isNaN(gate.measured())) {
                String[] shown = DockNumbers.shown(gate.measured(), gate.most());
                return Component.translatable(key, result.text(), shown[0], shown[1]);
            }
        }
        return Component.translatable("message.void_reclaimer.separate.dock_refused", result.text());
    }

    /** The nearest parked frame of {@code player}'s within {@code link.dockReach}, box to box, whose chassis takes the player's body. */
    public static Optional<BodyHost> nearest(ServerPlayer player) {
        double reach = Config.LINK_DOCK_REACH.get();
        AABB box = player.getBoundingBox();
        return Bodies.chassisKey(Bodies.data(player)).flatMap(mine -> player.level().getEntitiesOfClass(BodyHost.class, box.inflate(reach),
                        host -> host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()) && !host.isRemoved() && !Links.stale(host)
                                && Bodies.view(host).chassis().takes(mine) && gap(box, host.getBoundingBox()) <= reach)
                .stream().min(java.util.Comparator.comparingDouble(host -> gap(box, host.getBoundingBox()))));
    }

    /** Whether {@code body} holds a docked body, one that can't be read included. */
    private static boolean holdsOne(BodyData body) {
        return body.docked() != null || !body.unread().docked().isEmpty();
    }

    /** The shortest way between two boxes, 0 where they touch or overlap. */
    public static double gap(AABB a, AABB b) {
        double x = Math.max(0.0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double y = Math.max(0.0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
        double z = Math.max(0.0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return Math.sqrt(x * x + y * y + z * z);
    }

    /**
     * How fast {@code player} moves against {@code frame}, in blocks a second: the player as the server has seen it over the last few ticks
     * ({@code FlightTracker.motion}), the frame over its last tick. Both in the world, so a ship carrying the two carries no speed between them.
     */
    public static double speedAgainst(ServerPlayer player, BodyHost frame) {
        Vec3 own = player.getData(ModAttachments.FLIGHT_TRACKER).motion();
        Vec3 its = frame.position().subtract(frame.xo, frame.yo, frame.zo);
        return own.subtract(its).length() * TICKS_PER_SECOND;
    }

    /** An addon's listener that throws counts as a no: nothing has changed yet. */
    private static <T extends BodyDockEvent & ICancellableEvent> boolean cancelled(ServerPlayer player, T event) {
        try {
            return NeoForge.EVENT_BUS.post(event).isCanceled();
        } catch (RuntimeException e) {
            LOGGER.error("A listener threw before {} could dock or undock", player.getScoreboardName(), e);
            return true;
        }
    }
}
