package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BodyChangedEvent;
import com.voidreclaimer.api.event.BodyStatsEvent;
import com.voidreclaimer.api.event.DustGainEvent;
import com.voidreclaimer.api.event.ModuleUseEvent;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.event.MilestoneReachedEvent;
import com.voidreclaimer.api.event.ReplicatorJobFinishedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.gametest.world.FarRocksGameTests;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Listeners standing in for an addon's. They only touch test players that carry one of the tags below, so other
 * tests see the mod's normal behaviour.
 *
 * <p>On the GameTest server only: {@link GameTestPack} registers them there. Many key on a height, a position, a count or a ship's
 * name rather than a tag, so in a real world they would refuse a crate arriving at one height, a shell joining at another or a
 * railgun shot of 13 stacks, throw at a probe landing at y 313, and keep every crate, probe, collision and weather event in their
 * lists for as long as the game runs.
 *
 * <p>A listener here only ever cancels: it never clears a cancel that the mod's own listener, or an addon's, set before it.
 */
public final class TestEventListeners {
    /** A probe aimed straight up by this much is refused. */
    public static final int REFUSED_PROBE_RISE = 77;
    /** A probe landing at this height makes the listener throw, as a broken addon would. */
    public static final int FAILING_PROBE_Y = 313;
    /** A probe landing at this height fires another, that much higher. */
    public static final int CHAINED_PROBE_Y = 317;
    public static final int CHAINED_PROBE_RISE = 9;
    /** A crate coming down over a Catcher at this height is refused. */
    public static final int REFUSED_CRATE_Y = 401;
    /** A shell joining at this height is refused. */
    public static final int REFUSED_SHELL_Y = 405;
    /** A shot of just this many stacks is refused. */
    public static final int REFUSED_CRATE_STACKS = 13;
    /** Where crates have been caught. */
    public static final java.util.Set<net.minecraft.core.BlockPos> CAUGHT_CRATES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Places where every block put down is refused, whoever puts it there (a test adds and removes them). */
    public static final java.util.Set<net.minecraft.core.BlockPos> REFUSED_PLACES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Cells a Blueprint Printer is refused to print (a test adds and removes them); the Swarm is not refused here. */
    public static final java.util.Set<net.minecraft.core.BlockPos> REFUSED_PRINTS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** A test player with this tag has the blocks each of its placings tells recorded in {@link #TOLD_PLACED}. */
    public static final String TELL_PLACED = "vr_test_tell_placed";
    /** The blocks the placings of {@link #TELL_PLACED} players told, in order. */
    public static final java.util.List<net.minecraft.core.BlockPos> TOLD_PLACED = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    /** Where probes have landed. */
    public static final java.util.Set<net.minecraft.core.BlockPos> LANDED_PROBES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Dust gain is replaced by exactly 1 per tick. */
    public static final String FIXED_DUST = "vr_test_fixed_dust";
    /** Dust gain is cancelled. */
    public static final String NO_DUST = "vr_test_no_dust";
    /** Finished Replicator jobs also deliver a diamond. */
    public static final String BONUS_OUTPUT = "vr_test_bonus_output";

    /** This player's body can't come apart or go back together. */

    /** A log of this kind is refused when it is done. */
    public static final net.minecraft.resources.ResourceLocation REFUSED_LOG_KIND = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "refused");

    /** A body carrying this tag is refused by {@code BodyHoldEvent.Enter}: the extension test of the hold event. */
    public static final String REFUSE_HOLD = "vr_test_refuse_hold";
    /** A body carrying this tag has {@code BodyHoldEvent.Enter} throw: an addon's listener gone wrong, which an Uplink's wake must outlive. */
    public static final String THROW_HOLD = "vr_test_throw_hold";
    /** A player carrying this tag has {@code BodyHoldEvent.Enter} throw for its own shells: a frame an undock parks on a deck (L76). */
    public static final String THROW_SHELL_HOLD = "vr_test_throw_shell_hold";
    /** A player carrying this tag is listed in {@link #ENDED_LINKS} when its link ends ({@code ShellLinkEvent.Ended}). */
    public static final String NOTE_ENDED = "vr_test_note_ended";
    public static final java.util.List<java.util.UUID> ENDED_LINKS = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** A body carrying this tag counts its hold events in its persistent data, under {@link #ENTERS} and {@link #LEAVES}. */
    public static final String COUNT_HOLD = "vr_test_count_hold";
    public static final String ENTERS = "vr_test_enters";
    public static final String LEAVES = "vr_test_leaves";
    /** An entity carrying this tag is carried by a stand-in addon ({@code CarriedEntities}, registered by {@link GameTestPack}). */
    public static final String CARRIED = "vr_test_carried";
    /** An entity carrying this tag makes the stand-in addon's other carried-entity test throw. */
    public static final String CARRIED_BROKEN = "vr_test_carried_broken";
    /** A ship by this name is let rest when Sable puts it to sleep, rather than kept moving. */
    public static final String LET_REST = "vr_test_let_rest";

    /** A ship by this name gets half its spin back each time it is kept moving: a drag an addon adds. */
    public static final String HALF_BACK = "vr_test_half_back";

    /** A ship by this name comes back with half the speeds it went with, from an addon ({@code ShipResumeEvent}). */
    public static final String RESUME_HALF = "vr_test_resume_half";

    /** Fills the tests' ship watches ({@link ShipWatch}) after the ship history has taken the tick's samples. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void watchShips(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            ShipWatch.afterTick(level);
        }
    }

    @SubscribeEvent
    static void resumeHalf(com.voidreclaimer.api.event.ShipResumeEvent event) {
        var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel()).getSubLevel(event.getShip());
        if (ship != null && ship.getName() != null && ship.getName().startsWith(RESUME_HALF)) {
            event.setLinear(event.getLinear().scale(0.5));
            event.setAngular(event.getAngular().scale(0.5));
        }
    }

    /** A ship by this name is given back a spin that isn't a number, by a broken addon: it must get its own back. */
    public static final String BAD_BACK = "vr_test_bad_back";

    /** A ship by this name is only watched: what the keeper gives it back is kept for a test, and nothing is changed. */
    public static final String WATCH_BACK = "vr_test_watch_back";
    /** What the keeper gave ships named {@link #WATCH_BACK} back, each its drift then its spin, in order, for the tests to read. */
    public static final java.util.List<net.minecraft.world.phys.Vec3[]> GIVEN_BACK = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void letRest(com.voidreclaimer.api.event.ShipKeepMovingEvent event) {
        var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel()).getSubLevel(event.getShip());
        if (ship != null && WATCH_BACK.equals(ship.getName())) {
            GIVEN_BACK.add(new net.minecraft.world.phys.Vec3[] {event.getLinear(), event.getAngular()});
        }
        if (ship != null && LET_REST.equals(ship.getName())) {
            event.setCanceled(true);
        }
        if (ship != null && HALF_BACK.equals(ship.getName())) {
            event.setAngular(event.getAngular().scale(0.5));
        }
        if (ship != null && BAD_BACK.equals(ship.getName())) {
            event.setAngular(new net.minecraft.world.phys.Vec3(Double.NaN, 0.0, 0.0));
        }
    }

    /**
     * A ship by this name, hit or hitting, parts from what it hit as fast as they closed: a full bounce. Against the world it also tries to
     * take none of the stop, which the event must refuse.
     */
    public static final String BOUNCE = "vr_test_bounce";
    /** A ship by this name loses nothing in a hit, on either side of the event: the other ship takes the whole stop, an armoured ram. */
    public static final String UNSTOPPABLE = "vr_test_unstoppable";
    /** A ship by this name is only watched: its hits are kept for a test, and nothing is changed. */
    public static final String WATCH_HIT = "vr_test_watch_hit";
    /** The hits of ships with the test names above, in order, for the tests to read. */
    public static final java.util.List<com.voidreclaimer.api.event.ShipHitEvent> SHIP_HITS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Every Station Anchor taking hold ("anchored <ship>") and letting go ("let_go <ship>", or "let_go_empty <ship>"), in order, for the tests to read. */
    public static final java.util.List<String> ANCHOR_EVENTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Places an addon would list for jumps, in deep space, as a test sets them ({@code JumpKnownGameTests}); emptied when it ends. */
    public static final java.util.List<com.voidreclaimer.api.event.JumpPlacesEvent.Place> JUMP_PLACES = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void listJumpPlaces(com.voidreclaimer.api.event.JumpPlacesEvent event) {
        if (event.getLevel().dimension().equals(com.voidreclaimer.space.ModDimensions.DEEP_SPACE)) {
            for (var place : JUMP_PLACES) {
                event.add(place.kind(), place.id(), place.name(), place.at());
            }
        }
    }

    /** Every wreck that was woken ("<design> <its middle>"), in order, for the tests to read. */
    public static final java.util.List<String> WOKEN = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onWreckWoken(com.voidreclaimer.api.event.WreckWokenEvent event) {
        WOKEN.add(event.getDesign() + " " + event.getPos());
    }

    /** A player with this tag is kept from waking a wreck with its Waker: the charge never starts. */
    public static final String NO_WAKER = "vr_test_no_waker";
    /** Every Waker's charge that began ("start <player> <design> <middle>") or ended ("end ... <woken>"), in order, for the tests to read. */
    public static final java.util.List<String> WAKER_CHARGES = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onWakerStarts(com.voidreclaimer.api.event.WakerChargeEvent.Start event) {
        if (event.getEntity().getTags().contains(NO_WAKER)) {
            event.setCanceled(true);
            return;
        }
        WAKER_CHARGES.add("start " + event.getEntity().getUUID() + " " + event.getDesign() + " " + event.getWreck());
    }

    @SubscribeEvent
    static void onWakerEnds(com.voidreclaimer.api.event.WakerChargeEvent.End event) {
        WAKER_CHARGES.add("end " + event.getEntity().getUUID() + " " + event.getDesign() + " " + event.getWreck() + " " + event.isWoken());
    }

    /** The blocks whose sorted puts are kept, by their place, and what was kept, in order, for the tests to read. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WATCH_SORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final java.util.List<com.voidreclaimer.api.event.StorageSortedEvent> SORTED = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onStorageSorted(com.voidreclaimer.api.event.StorageSortedEvent event) {
        if (WATCH_SORTED.contains(event.getSource())) {
            SORTED.add(event);
        }
    }

    @SubscribeEvent
    static void onShipAnchored(com.voidreclaimer.api.event.ShipAnchoredEvent event) {
        ANCHOR_EVENTS.add("anchored " + event.getShip());
    }

    @SubscribeEvent
    static void onShipLetGo(com.voidreclaimer.api.event.ShipLetGoEvent event) {
        ANCHOR_EVENTS.add((event.isEmpty() ? "let_go_empty " : "let_go ") + event.getShip());
    }

    @SubscribeEvent
    static void onShipHit(com.voidreclaimer.api.event.ShipHitEvent event) {
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel());
        var ship = container.getSubLevel(event.getShip());
        var other = event.getOther() == null ? null : container.getSubLevel(event.getOther());
        java.util.List<String> names = java.util.Arrays.asList(ship == null ? null : ship.getName(), other == null ? null : other.getName());
        if (names.contains(BOUNCE)) {
            event.setBounce(1.0);
            if (event.getOther() == null) {
                event.setShare(0.0);
            }
        }
        // As an addon would: its ship may be either side.
        if (UNSTOPPABLE.equals(names.get(0))) {
            event.setShare(0.0);
        } else if (UNSTOPPABLE.equals(names.get(1))) {
            event.setShare(1.0);
        }
        if (names.contains(BOUNCE) || names.contains(UNSTOPPABLE) || names.contains(WATCH_HIT)) {
            SHIP_HITS.add(event);
        }
    }

    @SubscribeEvent
    static void countEnter(com.voidreclaimer.api.event.BodyHoldEvent.Enter event) {
        count(event.getEntity(), ENTERS);
    }

    @SubscribeEvent
    static void countLeave(com.voidreclaimer.api.event.BodyHoldEvent.Leave event) {
        count(event.getEntity(), LEAVES);
    }

    private static void count(net.minecraft.world.entity.Entity entity, String key) {
        if (entity.getTags().contains(COUNT_HOLD)) {
            entity.getPersistentData().putInt(key, entity.getPersistentData().getInt(key) + 1);
        }
    }

    /** A ship this player saves as a blueprint is refused. */
    public static final String REFUSE_BLUEPRINT = "vr_test_refuse_blueprint";
    /** A watch drone with this tag is never heard: its warnings are cancelled ({@code WatchDroneWarningEvent}). */
    public static final String QUIET_WATCH = "vr_test_quiet_watch";

    @SubscribeEvent
    static void quietWatch(com.voidreclaimer.api.event.WatchDroneWarningEvent event) {
        if (event.getDrone().getTags().contains(QUIET_WATCH)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void refuseBlueprint(com.voidreclaimer.api.event.BlueprintSaveEvent event) {
        if (event.player().getTags().contains(REFUSE_BLUEPRINT)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void refuseHold(com.voidreclaimer.api.event.BodyHoldEvent.Enter event) {
        if (event.getEntity().getTags().contains(REFUSE_HOLD)) {
            event.setCanceled(true);
        }
        if (event.getEntity().getTags().contains(THROW_HOLD)) {
            throw new IllegalStateException(THROW_HOLD + ": a hold listener that throws, on purpose");
        }
        if (event.getEntity() instanceof com.voidreclaimer.link.BodyHost shell && shell.owner() != null
                && shell.level().getPlayerByUUID(shell.owner()) instanceof net.minecraft.world.entity.player.Player owner
                && owner.getTags().contains(THROW_SHELL_HOLD)) {
            throw new IllegalStateException(THROW_SHELL_HOLD + ": a hold listener that throws for a shell, on purpose");
        }
    }

    @SubscribeEvent
    static void noteEnded(com.voidreclaimer.api.event.ShellLinkEvent.Ended event) {
        if (event.getPlayer().getTags().contains(NOTE_ENDED)) {
            ENDED_LINKS.add(event.getPlayer().getUUID());
        }
    }

    @SubscribeEvent
    static void onCrateJoining(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof com.voidreclaimer.railgun.CargoCrate && (int) event.getEntity().getY() == REFUSED_CRATE_Y + 2) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onShellJoining(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof com.voidreclaimer.link.BodyHost && (int) event.getEntity().getY() == REFUSED_SHELL_Y) {
            event.setCanceled(true);
        }
    }

    /** A ship by this name is held to 50 blocks a second, and one by the other may go 300: an addon's hauler and racer. */
    public static final String LIMIT_50 = "vr_test_limit_50";
    public static final String LIMIT_300 = "vr_test_limit_300";
    /** How often each ship with one of those names was asked its limit. */
    public static final java.util.Map<java.util.UUID, java.util.concurrent.atomic.AtomicInteger> LIMIT_ASKS = new java.util.concurrent.ConcurrentHashMap<>();

    /** A ship by this name has a broken addon's handler throw when asked its limit: it must keep the config's. */
    public static final String LIMIT_THROWS = "vr_test_limit_throws";

    /** A gravity source standing here is answered as {@link #fieldAnswer} says; every other source is left alone. */
    public static final net.minecraft.core.BlockPos FIELD_AT = new net.minecraft.core.BlockPos(337_300, 230, 3_000);
    /** What a listener does with the field of the source at {@link #FIELD_AT}: one of the names below, {@link #FIELD_NONE} between tests. */
    public static final String FIELD_NONE = "none";
    public static final String FIELD_HALVE = "halve";
    public static final String FIELD_CANCEL = "cancel";
    public static final String FIELD_TOO_MUCH = "too_much";
    public static final String FIELD_THROW = "throw";
    public static volatile String fieldAnswer = FIELD_NONE;
    /** How often the source at {@link #FIELD_AT} was asked about, and the ship it was last said to be on. */
    public static final java.util.concurrent.atomic.AtomicInteger FIELD_ASKS = new java.util.concurrent.atomic.AtomicInteger();

    @SubscribeEvent
    static void onGravityField(com.voidreclaimer.api.event.GravityFieldEvent event) {
        if (event.getLevel().isClientSide() || !FIELD_AT.equals(event.getSource().getBlockPos()) || event.getShip() != null) {
            return;
        }
        FIELD_ASKS.incrementAndGet();
        var made = event.getMade();
        switch (fieldAnswer) {
            case FIELD_HALVE -> event.setMade(com.voidreclaimer.api.gravity.GravitySource.Made.point(made.radius() / 2.0, made.strength() / 2.0));
            case FIELD_CANCEL -> event.setCanceled(true);
            case FIELD_TOO_MUCH -> event.setMade(com.voidreclaimer.api.gravity.GravitySource.Made.point(10_000.0, 5.0));
            case FIELD_THROW -> throw new IllegalStateException("a broken addon's gravity field (test)");
            default -> { }
        }
    }

    @SubscribeEvent
    static void onShipSpeedLimit(com.voidreclaimer.api.event.ShipSpeedLimitEvent event) {
        var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel()).getSubLevel(event.getShip());
        String name = ship == null ? null : ship.getName();
        if (LIMIT_THROWS.equals(name)) {
            throw new IllegalStateException("a broken addon's speed limit (test)");
        }
        if (LIMIT_50.equals(name)) {
            event.setLimit(50.0);
        } else if (LIMIT_300.equals(name)) {
            event.setLimit(300.0);
        } else {
            return;
        }
        LIMIT_ASKS.computeIfAbsent(event.getShip(), id -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
    }

    @SubscribeEvent
    static void onRailgunFired(com.voidreclaimer.api.event.RailgunFiredEvent event) {
        if (event.stacks() == REFUSED_CRATE_STACKS) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onRailgunArrived(com.voidreclaimer.api.event.RailgunArrivedEvent event) {
        if (event.caught()) {
            CAUGHT_CRATES.add(net.minecraft.core.BlockPos.containing(event.place()));
        }
    }

    /** A placing of several blocks is told as one event of them all, a placing of one as its own (NeoForge's CommonHooks). */
    @SubscribeEvent
    static void onPlaced(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (REFUSED_PLACES.contains(event.getPos())) {
            event.setCanceled(true);
        }
        if (event.getEntity() == null || !event.getEntity().getTags().contains(TELL_PLACED)) {
            return;
        }
        if (event instanceof net.neoforged.neoforge.event.level.BlockEvent.EntityMultiPlaceEvent multi) {
            multi.getReplacedBlockSnapshots().forEach(snapshot -> TOLD_PLACED.add(snapshot.getPos()));
        } else {
            TOLD_PLACED.add(event.getPos());
        }
    }

    @SubscribeEvent
    static void onBlueprintPrint(com.voidreclaimer.api.event.BlueprintPrintEvent event) {
        if (event.printer() != null && REFUSED_PRINTS.contains(event.at())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onProbeFired(com.voidreclaimer.api.event.ProbeFiredEvent event) {
        if (event.target().equals(event.launcher().offset(0, REFUSED_PROBE_RISE, 0))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onProbeLanded(com.voidreclaimer.api.event.ProbeLandedEvent event) {
        LANDED_PROBES.add(event.pos());
        if (event.pos().getY() == CHAINED_PROBE_Y) {
            com.voidreclaimer.probe.ProbeFlights.launch(event.level(), event.payload(), event.pos().above(CHAINED_PROBE_RISE), null, 100_000);
        }
        if (event.pos().getY() == FAILING_PROBE_Y) {
            throw new IllegalStateException("A test listener failing on purpose");
        }
    }

    @SubscribeEvent
    static void onLogDecoded(com.voidreclaimer.api.event.RelicLogDecodedEvent event) {
        if (REFUSED_LOG_KIND.equals(event.kind())) {
            event.setCanceled(true);
        }
    }

    /**
     * What Repair Bays told of the vessels put in this map, oldest first (the extension test of {@code RepairBayEvent}): "taken", "done"
     * with the blocks put back and the stages mended, and "let_go" with the reason in lower case. Vessels not in it are not written down.
     */
    public static final Map<UUID, List<String>> BAY_EVENTS = new ConcurrentHashMap<>();

    /**
     * For the vessels put in this map, what the bay's {@code status()} read as each {@code Done} and {@code LetGo} was told, oldest first:
     * "done" or "let_go" and the status in lower case (the events are told once the bay's state has changed).
     */
    public static final Map<UUID, List<String>> BAY_STATUSES = new ConcurrentHashMap<>();

    /** For the vessels in this set, the listener calls the bay's {@code stop()} inside each {@code LetGo}: it must find nothing held. */
    public static final java.util.Set<UUID> BAY_STOP_IN_LET_GO = ConcurrentHashMap.newKeySet();

    private static void bayEvent(com.voidreclaimer.api.event.RepairBayEvent event, String what) {
        List<String> heard = BAY_EVENTS.get(event.getVessel());
        if (heard != null) {
            heard.add(what);
        }
    }

    /** Whether the listener is inside the {@code stop()} it calls from a LetGo (server thread only). */
    private static boolean stoppingInLetGo;

    private static void bayStatus(com.voidreclaimer.api.event.RepairBayEvent event, String what) {
        List<String> read = BAY_STATUSES.get(event.getVessel());
        if (read != null && event.getLevel().getBlockEntity(event.getBay()) instanceof com.voidreclaimer.station.RepairBayBlockEntity bay) {
            read.add(what + " " + bay.status().name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    @SubscribeEvent
    static void onBayTaken(com.voidreclaimer.api.event.RepairBayEvent.Taken event) {
        bayEvent(event, "taken");
    }

    /**
     * For the vessels put in this map, each {@code WentShort} told of them, oldest first: "short", what it lacks ({@code dust:<kind>},
     * {@code item:<id>} or {@code energy:<FE>}) and the bay's status as it was told, in lower case.
     */
    public static final Map<UUID, List<String>> BAY_SHORTS = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onBayWentShort(com.voidreclaimer.api.event.RepairBayEvent.WentShort event) {
        List<String> heard = BAY_SHORTS.get(event.getVessel());
        if (heard != null && event.getLevel().getBlockEntity(event.getBay()) instanceof com.voidreclaimer.station.RepairBayBlockEntity bay) {
            String lack = event.getEnergy() > 0 ? "energy:" + event.getEnergy() : event.getDust() != null ? "dust:" + event.getDust() : "item:" + event.getItem();
            heard.add("short " + lack + " " + bay.status().name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    @SubscribeEvent
    static void onBayDone(com.voidreclaimer.api.event.RepairBayEvent.Done event) {
        bayEvent(event, "done " + event.getPutBack() + " " + event.getMended());
        bayStatus(event, "done");
    }

    @SubscribeEvent
    static void onBayLetGo(com.voidreclaimer.api.event.RepairBayEvent.LetGo event) {
        bayEvent(event, "let_go " + event.getReason().name().toLowerCase(java.util.Locale.ROOT));
        bayStatus(event, "let_go");
        // Not inside its own stop(): a bay telling LetGo before it lets go would recurse for ever; this way it tells a second LetGo.
        if (!stoppingInLetGo && BAY_STOP_IN_LET_GO.contains(event.getVessel())
                && event.getLevel().getBlockEntity(event.getBay()) instanceof com.voidreclaimer.station.RepairBayBlockEntity bay) {
            stoppingInLetGo = true;
            try {
                bay.stop();
            } finally {
                stoppingInLetGo = false;
            }
        }
    }

    /** This player can't climb into another body: the extension test of {@code BodySwapEvent}. */
    public static final String REFUSE_CLIMB = "vr_test_refuse_climb";
    /** What each player's climbs have done, oldest first: "climb" and the shell entered, then "climbed", that shell and the body left. */
    public static final Map<UUID, List<String>> CLIMB_EVENTS = new ConcurrentHashMap<>();
    /** Run as this entity leaves its level, once: what a crash test ends the game with in the middle of a move. */
    public static final Map<UUID, Runnable> AS_IT_LEAVES = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onClimb(com.voidreclaimer.api.event.BodySwapEvent.Pre event) {
        CLIMB_EVENTS.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add("climb " + event.getEntered());
        if (event.getPlayer().getTags().contains(REFUSE_CLIMB)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onClimbed(com.voidreclaimer.api.event.BodySwapEvent.Swapped event) {
        CLIMB_EVENTS.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>())
                .add("climbed " + event.getEntered() + " " + event.getLeft());
    }

    @SubscribeEvent
    static void onLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        Runnable then = event.getLevel().isClientSide() ? null : AS_IT_LEAVES.remove(event.getEntity().getUUID());
        if (then != null) {
            then.run();
        }
    }

    /** This player's body can't dock or undock: the extension test of {@code BodyDockEvent}. */
    public static final String REFUSE_DOCK = "vr_test_refuse_dock";
    /** What each player's docks have done, oldest first: the event's name and the frame's id. */
    public static final Map<UUID, List<String>> DOCK_EVENTS = new ConcurrentHashMap<>();

    private static void dockEvent(com.voidreclaimer.api.event.BodyDockEvent event, String what) {
        DOCK_EVENTS.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(what + " " + event.getFrame());
    }

    @SubscribeEvent
    static void onDock(com.voidreclaimer.api.event.BodyDockEvent.Dock event) {
        dockEvent(event, "dock");
        if (event.getPlayer().getTags().contains(REFUSE_DOCK)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onDocked(com.voidreclaimer.api.event.BodyDockEvent.Docked event) {
        dockEvent(event, "docked");
    }

    /**
     * What each player's last escape pod undock found as it was told: whether the body was still docked, whether the player was moving yet
     * (over 0.1 blocks a tick; the throw is 0.25), and whether the event read cancelled after this listener's cancel for a player tagged
     * {@link #REFUSE_DOCK}.
     */
    public static final Map<UUID, String> ESCAPE_UNDOCKS = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onUndock(com.voidreclaimer.api.event.BodyDockEvent.Undock event) {
        net.minecraft.server.level.ServerPlayer player = event.getPlayer();
        dockEvent(event, event.isEscape() ? "undock-escape" : "undock");
        if (player.getTags().contains(REFUSE_DOCK)) {
            event.setCanceled(true);
        }
        if (event.isEscape()) {
            ESCAPE_UNDOCKS.put(player.getUUID(), "docked " + (com.voidreclaimer.body.Bodies.data(player).docked() != null)
                    + ", moving " + (player.getDeltaMovement().length() > 0.1) + ", cancelled " + event.isCanceled());
        }
    }

    @SubscribeEvent
    static void onUndocked(com.voidreclaimer.api.event.BodyDockEvent.Undocked event) {
        dockEvent(event, event.isWrecked() ? "escaped" : "undocked");
    }

    /** This pilot's jumps are refused: the extension test of {@code ShipJumpEvent.Pre}. */
    public static final String REFUSE_JUMP = "vr_test_refuse_jump";
    /** Each vessel's jumps, oldest first, by its Sable id: the FE paid and the riders moved, from {@code ShipJumpEvent.Post}. */
    public static final Map<UUID, List<String>> JUMPS = new ConcurrentHashMap<>();

    /** The hulls each vessel's last jump took along, itself first, by its Sable id, from {@code ShipJumpEvent.Post#getHulls}. */
    public static final Map<UUID, List<UUID>> JUMP_HULLS = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onJumpPre(com.voidreclaimer.api.event.ShipJumpEvent.Pre event) {
        if (event.getPilot() != null && event.getPilot().getTags().contains(REFUSE_JUMP)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onJumpPost(com.voidreclaimer.api.event.ShipJumpEvent.Post event) {
        JUMPS.computeIfAbsent(event.getShip(), id -> new java.util.concurrent.CopyOnWriteArrayList<>())
                .add("paid " + event.getCost() + " riders " + event.getRiders());
        JUMP_HULLS.put(event.getShip(), event.getHulls());
    }

    /** Why each vessel's spools stopped with no jump, oldest first, by its Sable id, from {@code ShipJumpEvent.Stopped}. */
    public static final Map<UUID, List<String>> JUMPS_STOPPED = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onJumpStopped(com.voidreclaimer.api.event.ShipJumpEvent.Stopped event) {
        JUMPS_STOPPED.computeIfAbsent(event.getShip(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(event.getReason());
    }

    /** A vessel by this name is not caught up along its orbit: an addon cancels it, the extension test of {@code ShipCaughtUpEvent}. */
    public static final String REFUSE_CATCH_UP = "vr_test_refuse_catch_up";
    /** Each vessel's catch-ups heard, oldest first, by its Sable id: the seconds and the blocks moved, from {@code ShipCaughtUpEvent}. */
    public static final Map<UUID, List<String>> CAUGHT_UP = new ConcurrentHashMap<>();
    /** Where each vessel's last catch-up heard was to put its middle, by its Sable id (the event's {@code to}): the landing exactly. */
    public static final Map<UUID, net.minecraft.world.phys.Vec3> CAUGHT_UP_TO = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onCaughtUp(com.voidreclaimer.api.event.ShipCaughtUpEvent event) {
        CAUGHT_UP_TO.put(event.getShip(), event.getTo());
        CAUGHT_UP.computeIfAbsent(event.getShip(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(String.format(java.util.Locale.ROOT,
                "%.1f s, %.0f blocks", event.getSeconds(), event.getFrom().distanceTo(event.getTo())));
        var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel()).getSubLevel(event.getShip());
        if (ship != null && ship.getName() != null && ship.getName().startsWith(REFUSE_CATCH_UP)) {
            event.setCanceled(true);
        }
    }

    /** Hints are refused for this player: the extension test of {@code HintShownEvent}. */
    public static final String REFUSE_HINTS = "vr_test_refuse_hints";

    @SubscribeEvent
    static void onHintShown(com.voidreclaimer.api.event.HintShownEvent event) {
        if (event.getPlayer().getTags().contains(REFUSE_HINTS)) {
            event.setCanceled(true);
        }
    }

    /** This player's body can't push a ship. */
    public static final String NO_SHIP_PUSH = "vr_test_no_ship_push";
    /** This entity's pushes are written down. */
    public static final String LOG_SHIP_PUSH = "vr_test_log_ship_push";
    /** Each push by an entity tagged {@link #LOG_SHIP_PUSH}: the pushing speed, the landing speed, and 1 for a landing. */
    public static final java.util.List<double[]> SHIP_PUSH_LOG = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onShipPushed(com.voidreclaimer.api.event.ShipPushedEvent event) {
        if (event.getEntity().getTags().contains(LOG_SHIP_PUSH)) {
            SHIP_PUSH_LOG.add(new double[] {event.getSpeed().length(), event.getLandingSpeed().length(), event.isLanding() ? 1.0 : 0.0});
        }
        if (event.getEntity().getTags().contains(NO_SHIP_PUSH)) {
            event.setCanceled(true);
        }
        if (event.getEntity().getTags().contains(SHIP_PUSH_THROWS)) {
            throw new IllegalStateException("a broken addon's push listener (test)");
        }
    }

    /** A push by an entity with this tag makes the listener throw, as a broken addon's would. */
    public static final String SHIP_PUSH_THROWS = "vr_test_ship_push_throws";

    /** A crash at a block in this set makes the listener throw, as a broken addon's would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> CRASH_THROWS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * A place put in this map gets one line from each crash there, in the order they were heard: the stages its {@code ShipCrashEvent} said
     * the hit would wear the block, and "breaks" or "stays" as the event said of it.
     */
    public static final java.util.Map<net.minecraft.core.BlockPos, java.util.List<String>> CRASH_TOLD = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onShipCrash(com.voidreclaimer.api.event.ShipCrashEvent event) {
        java.util.List<String> told = CRASH_TOLD.get(event.getPos());
        if (told != null) {
            told.add(event.getStages() + (event.isBreak() ? " breaks" : " stays"));
        }
        if (CRASH_THROWS.contains(event.getPos())) {
            throw new IllegalStateException("a broken addon's crash listener (test)");
        }
    }

    /** Wear at a block in this set is cancelled, as an addon's armour plating would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WEAR_REFUSED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Wear at a block in this set goes twice as far, as an addon's brittle block would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WEAR_DOUBLED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Wear at a block in this set makes the listener throw, as a broken addon's would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WEAR_THROWS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Who broke a block at a place in this map's keys, as the block-destroy game event names them ("none" for nobody). */
    public static final java.util.Map<net.minecraft.core.BlockPos, String> BROKEN_BY = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onGameEvent(net.neoforged.neoforge.event.VanillaGameEvent event) {
        if (!BROKEN_BY.isEmpty() && event.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY)) {
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(event.getEventPosition());
            if (BROKEN_BY.containsKey(pos)) {
                BROKEN_BY.put(pos, event.getCause() == null ? "none" : event.getCause().getType().toShortString());
            }
        }
    }

    /** A mend at a block in this set is cancelled, as an addon would; one in {@link #MEND_DOUBLED} mends twice the stages. */
    public static final java.util.Set<net.minecraft.core.BlockPos> MEND_REFUSED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final java.util.Set<net.minecraft.core.BlockPos> MEND_DOUBLED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onBlockMend(com.voidreclaimer.api.event.BlockMendEvent event) {
        if (MEND_CAUSES.containsKey(event.getPos())) {
            MEND_CAUSES.put(event.getPos().immutable(), event.getCause());
        }
        if (MEND_REFUSED.contains(event.getPos())) {
            event.setCanceled(true);
        } else if (MEND_DOUBLED.contains(event.getPos())) {
            event.setStages(event.getStages() * 2);
        }
    }

    /** A place put in this map with any value gets the cause of the last mend there, as its {@code BlockMendEvent} said it. */
    public static final java.util.Map<net.minecraft.core.BlockPos, net.minecraft.resources.ResourceLocation> MEND_CAUSES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Wear at a block in this set makes the listener break the block to air itself, without cancelling, as an addon's own rule would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WEAR_BREAKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** A place put in this map with any value gets the cause of the last wear there, as its {@code BlockWearEvent} said it. */
    public static final java.util.Map<net.minecraft.core.BlockPos, net.minecraft.resources.ResourceLocation> WEAR_CAUSES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A place put in this map gets one line from each wear there, in the order they were heard: "asked" with the stages, cause and vessel
     * its {@code BlockWearEvent} said (the vessel's id, or "world"), and "worn" with the stages it went from and to, the cause, the
     * vessel and whether the block had already changed in the level when {@code BlockWornEvent} came, as an addon's listener would read it.
     */
    public static final Map<net.minecraft.core.BlockPos, List<String>> WEAR_TOLD = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onBlockWear(com.voidreclaimer.api.event.BlockWearEvent event) {
        List<String> told = WEAR_TOLD.get(event.getPos());
        if (told != null) {
            told.add("asked " + event.getStages() + " by " + event.getCause().getPath() + " on " + (event.getShip() == null ? "world" : event.getShip()));
        }
        if (WEAR_CAUSES.containsKey(event.getPos())) {
            WEAR_CAUSES.put(event.getPos().immutable(), event.getCause());
        }
        if (WEAR_BREAKS.contains(event.getPos())) {
            event.getLevel().setBlock(event.getPos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
            return;
        }
        if (WEAR_THROWS.contains(event.getPos())) {
            event.setStages(3);
            throw new IllegalStateException("a broken addon's wear listener (test)");
        }
        if (WEAR_REFUSED.contains(event.getPos())) {
            event.setCanceled(true);
        } else if (WEAR_DOUBLED.contains(event.getPos())) {
            event.setStages(event.getStages() * 2);
        }
    }

    @SubscribeEvent
    static void onBlockWorn(com.voidreclaimer.api.event.BlockWornEvent event) {
        List<String> told = WEAR_TOLD.get(event.getPos());
        if (told != null) {
            boolean changed = event.getLevel().getBlockState(event.getPos()) != event.getState();
            told.add("worn " + event.getFrom() + ">" + event.getTo() + (event.isBroken() ? " broken" : "") + " by " + event.getCause().getPath()
                    + " on " + (event.getShip() == null ? "world" : event.getShip()) + (changed ? " after" : " before"));
        }
    }

    /**
     * A place put in this map gets one line from each {@code DoorMovedEvent} of a door that has a block there: how far open it was and goes,
     * how many blocks it has, its vessel's id or "world", and, for a door wholly open or shut, whether every block of it already stood so.
     */
    public static final Map<net.minecraft.core.BlockPos, List<String>> DOORS_TOLD = new ConcurrentHashMap<>();

    /** A Hull or Pressure Door whose foot is put in this set is shut again at once, inside its own event, each time it opens. */
    public static final java.util.Set<net.minecraft.core.BlockPos> DOORS_SHUT_AGAIN = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onDoorMoved(com.voidreclaimer.api.event.DoorMovedEvent event) {
        if (DOORS_TOLD.isEmpty()) {
            return;
        }
        var open = net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
        boolean between = event.getTo() > 0f && event.getTo() < 1f;
        boolean stands = event.getBlocks().stream().allMatch(at -> event.getLevel().getBlockState(at).getValue(open) == event.isOpen());
        String line = event.getFrom() + ">" + event.getTo() + " of " + event.getBlocks().size() + " on " + (event.getShip() == null ? "world" : event.getShip())
                + (between ? "" : stands ? " after" : " before");
        event.getBlocks().stream().map(DOORS_TOLD::get).filter(java.util.Objects::nonNull).distinct().forEach(told -> told.add(line));
        var state = event.getLevel().getBlockState(event.getPos());
        if (event.isOpen() && DOORS_SHUT_AGAIN.contains(event.getPos()) && state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock door) {
            door.setOpen(null, event.getLevel(), state, event.getPos(), false);
        }
    }

    /** Weather does not reach this player. */
    public static final String NO_WEATHER = "vr_test_no_weather";
    /** What weather did, by id, for every level. */
    public static final java.util.List<String> WEATHER_LOG = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onWeatherWarning(com.voidreclaimer.api.event.SpaceWeatherEvent.Warning event) {
        WEATHER_LOG.add("warning " + event.getId());
    }

    @SubscribeEvent
    static void onWeatherStarted(com.voidreclaimer.api.event.SpaceWeatherEvent.Started event) {
        WEATHER_LOG.add("started " + event.getId());
    }

    @SubscribeEvent
    static void onWeatherEnded(com.voidreclaimer.api.event.SpaceWeatherEvent.Ended event) {
        WEATHER_LOG.add("ended " + event.getId());
    }

    @SubscribeEvent
    static void onWeatherExposed(com.voidreclaimer.api.event.SpaceWeatherEvent.Exposed event) {
        if (event.getPlayer().getTags().contains(NO_WEATHER)) {
            event.setCanceled(true);
        }
    }

    /** Every start and end of a test pack discovery ({@code void_reclaimer_test}), as "start ID at X Y Z" and "end ID". */
    public static final java.util.List<String> DISCOVERY_LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Where a test pack discovery's start is moved to, if set. */
    public static volatile net.minecraft.world.phys.Vec3 DISCOVERY_MOVE_TO;
    /** Whether a test pack discovery's start is cancelled. */
    public static volatile boolean DISCOVERY_REFUSE;

    @SubscribeEvent
    static void onDiscoveryStart(com.voidreclaimer.api.event.DiscoveryStartEvent event) {
        if (!event.getId().getNamespace().equals("void_reclaimer_test")) {
            return;
        }
        if (DISCOVERY_REFUSE) {
            event.setCanceled(true);
            DISCOVERY_LOG.add("refused " + event.getId());
            return;
        }
        if (DISCOVERY_MOVE_TO != null) {
            event.setSpot(DISCOVERY_MOVE_TO);
        }
        net.minecraft.world.phys.Vec3 spot = event.getSpot();
        DISCOVERY_LOG.add("start " + event.getId() + " at " + (int) Math.floor(spot.x) + " " + (int) Math.floor(spot.y) + " " + (int) Math.floor(spot.z));
    }

    @SubscribeEvent
    static void onDiscoveryEnd(com.voidreclaimer.api.event.DiscoveryEndEvent event) {
        if (event.getRun().entry().getNamespace().equals("void_reclaimer_test")) {
            DISCOVERY_LOG.add("end " + event.getRun().entry());
        }
    }

    /** A crash does nothing. */
    public static final String NO_CRASH = "vr_test_no_crash";

    /** A tagged test player's crash leaves {@link #CRASH_SAID_BREAKS} on it if the event offered to break blocks (BodyCrashEvent.breaksBlocks). */
    public static final String CRASH_SAYS = "vr_test_crash_says";
    public static final String CRASH_SAID_BREAKS = "vr_test_crash_said_breaks";
    /** A tagged test player's crash is set to endless damage, as a careless addon might. */
    public static final String CRASH_ENDLESS = "vr_test_crash_endless";

    @SubscribeEvent
    static void onCrash(com.voidreclaimer.api.event.BodyCrashEvent event) {
        if (event.getPlayer().getTags().contains(CRASH_SAYS) && event.breaksBlocks()) {
            event.getPlayer().addTag(CRASH_SAID_BREAKS);
        }
        if (event.getPlayer().getTags().contains(CRASH_ENDLESS)) {
            event.setDamage(Float.POSITIVE_INFINITY);
        }
        if (event.getPlayer().getTags().contains(NO_CRASH)) {
            event.setCanceled(true);
        }
    }

    /** A black hole's inner band leaves a body tagged {@link #NO_BODY_TIDES} whole (BodyWornByBlackHoleEvent cancelled), and wears one tagged {@link #DOUBLE_BODY_TIDES} twice as much. */
    public static final String NO_BODY_TIDES = "vr_test_no_body_tides";
    public static final String DOUBLE_BODY_TIDES = "vr_test_double_body_tides";

    @SubscribeEvent
    static void onBodyWornByBlackHole(com.voidreclaimer.api.event.BodyWornByBlackHoleEvent event) {
        if (event.getPlayer().getTags().contains(NO_BODY_TIDES)) {
            event.setCanceled(true);
        } else if (event.getPlayer().getTags().contains(DOUBLE_BODY_TIDES)) {
            event.setAmount(event.getAmount() * 2f);
        }
    }

    /** A black hole's edge leaves a tagged test player alone (BlackHoleCrossedEvent cancelled), and each crossing it is told of tags it with {@link #BLACK_HOLE_TOLD}. */
    public static final String NO_BLACK_HOLE = "vr_test_no_black_hole";
    public static final String BLACK_HOLE_TOLD = "vr_test_black_hole_told";
    /** A test player tagged {@link #CREW_CHECK} whose crossing is told while it is on no seat and in no hold is tagged {@link #CREW_FREE}. */
    public static final String CREW_CHECK = "vr_test_crew_check";
    public static final String CREW_FREE = "vr_test_crew_free";

    @SubscribeEvent
    static void onBlackHoleCrossed(com.voidreclaimer.api.event.BlackHoleCrossedEvent event) {
        if (event.getEntity().getTags().contains(CREW_CHECK) && event.getEntity().getVehicle() == null
                && !com.voidreclaimer.space.hold.Holds.isHeld(event.getEntity())) {
            event.getEntity().addTag(CREW_FREE);
        }
        if (event.getEntity().getTags().contains(NO_BLACK_HOLE)) {
            event.getEntity().addTag(BLACK_HOLE_TOLD);
            event.setCanceled(true);
        }
    }

    /** A living thing tagged {@link #UNDYING} lives through any death, as another mod's charm might keep it: the death is called off at one health. */
    public static final String UNDYING = "vr_test_undying";

    @SubscribeEvent
    static void onUndyingDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity().getTags().contains(UNDYING)) {
            event.setCanceled(true);
            event.getEntity().setHealth(1.0F);
        }
    }

    /**
     * A player tagged so has every death called off at one health, at the highest priority, as {@code BodyDockEvent} and the
     * extension-points table tell an addon to stop a docked body's escape (row {@code n1203s-escape-veto}). Registered after the mod's own
     * listeners, as an addon's are, so it comes first only because ours are at HIGH. Each call-off adds the player's id to
     * {@link #DEATHS_CALLED_OFF}.
     */
    public static final String CALL_OFF_DEATH = "vr_test_call_off_death";
    public static final List<UUID> DEATHS_CALLED_OFF = new CopyOnWriteArrayList<>();

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    static void onDeathCalledOff(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity().getTags().contains(CALL_OFF_DEATH)) {
            event.setCanceled(true);
            event.getEntity().setHealth(1.0F);
            DEATHS_CALLED_OFF.add(event.getEntity().getUUID());
        }
    }

    /**
     * A black hole's edge leaves the test vessels whose names start with this alone (ShipCrossedBlackHoleEvent cancelled); the name of each test vessel
     * it is told of (those starting {@code vr_test_edge}) goes in {@link #SHIPS_AT_EDGE}.
     */
    public static final String SPARED_SHIP = "vr_test_edge_spared";
    public static final java.util.Set<String> SHIPS_AT_EDGE = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onShipCrossedBlackHole(com.voidreclaimer.api.event.ShipCrossedBlackHoleEvent event) {
        if (event.getName() != null && event.getName().startsWith("vr_test_edge")) {
            SHIPS_AT_EDGE.add(event.getName());
            if (event.getName().startsWith(SPARED_SHIP)) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * What each test vessel whose name starts {@code vr_test_orbit} was told of its orbit, in order: "entered", or "left " and the reason
     * (ShipEnteredOrbitEvent, ShipLeftOrbitEvent).
     */
    public static final java.util.Map<String, java.util.List<String>> ORBIT_EVENTS = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onShipEnteredOrbit(com.voidreclaimer.api.event.ShipEnteredOrbitEvent event) {
        if (event.getName() != null && event.getName().startsWith("vr_test_orbit")) {
            ORBIT_EVENTS.computeIfAbsent(event.getName(), n -> new java.util.concurrent.CopyOnWriteArrayList<>()).add("entered");
        }
    }

    @SubscribeEvent
    static void onShipLeftOrbit(com.voidreclaimer.api.event.ShipLeftOrbitEvent event) {
        if (event.getName() != null && event.getName().startsWith("vr_test_orbit")) {
            ORBIT_EVENTS.computeIfAbsent(event.getName(), n -> new java.util.concurrent.CopyOnWriteArrayList<>()).add("left " + event.getReason());
        }
    }

    /**
     * A black hole's inner band leaves the edge tests' vessels whole (those named {@code vr_test_edge...}), so they stay about the edge, and
     * the test vessel named {@link #KEPT_WHOLE} too (ShipTornByBlackHoleEvent cancelled); the name of each test vessel starting
     * {@code vr_test_tear} it is told of goes in {@link #SHIPS_TORN}.
     */
    public static final String KEPT_WHOLE = "vr_test_tear_kept";
    public static final java.util.Set<String> SHIPS_TORN = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onShipTorn(com.voidreclaimer.api.event.ShipTornByBlackHoleEvent event) {
        String name = event.getName();
        if (name == null) {
            return;
        }
        if (name.startsWith("vr_test_edge")) {
            event.setCanceled(true);
        } else if (name.startsWith("vr_test_tear")) {
            SHIPS_TORN.add(name);
            if (KEPT_WHOLE.equals(name)) {
                event.setCanceled(true);
            }
        }
    }

    /** A black hole's inner band leaves the rock at a place in {@link #ROCK_KEPT} whole (RockTornByBlackHoleEvent cancelled); a rock test adds its own places and takes them out again. */
    public static final java.util.Set<net.minecraft.core.BlockPos> ROCK_KEPT = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onRockTorn(com.voidreclaimer.api.event.RockTornByBlackHoleEvent event) {
        if (ROCK_KEPT.contains(event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** A Dust Tank broken at a place in {@link #SPILLS_HALVED} spills half its dust (DustSpillEvent.setDust); at one in {@link #SPILLS_STOPPED}, none (cancelled). */
    public static final java.util.Set<net.minecraft.core.BlockPos> SPILLS_HALVED = ConcurrentHashMap.newKeySet();
    public static final java.util.Set<net.minecraft.core.BlockPos> SPILLS_STOPPED = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onDustSpill(com.voidreclaimer.api.event.DustSpillEvent event) {
        if (SPILLS_STOPPED.contains(event.getPos())) {
            event.setCanceled(true);
        } else if (SPILLS_HALVED.contains(event.getPos())) {
            java.util.Map<net.minecraft.resources.ResourceLocation, Float> half = new java.util.HashMap<>();
            event.getDust().forEach((kind, amount) -> half.put(kind, amount / 2f));
            event.setDust(half);
        }
    }

    /** G-force harms nothing. */
    public static final String NO_G_FORCE = "vr_test_no_g_force";
    /** A tagged test player's G-force harm is set to a tenth of its health each tick it is harmed (GForceEvent.setHarm). */
    public static final String G_FORCE_TENTH = "vr_test_g_force_tenth";

    @SubscribeEvent
    static void onGForce(com.voidreclaimer.api.event.GForceEvent event) {
        if (event.getEntity().getTags().contains(NO_G_FORCE)) {
            event.setCanceled(true);
        } else if (event.getEntity().getTags().contains(G_FORCE_TENTH)) {
            event.setHarm(0.1);
        }
    }

    /** A strike of lightning near a player with this tag is cancelled. */
    public static final String NO_LIGHTNING = "vr_test_no_lightning";
    /** Every strike near a tagged test player, cancelled or not. */
    public static final List<com.voidreclaimer.api.event.LightningStrikeEvent> LIGHTNING_STRIKES = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onLightningStrike(com.voidreclaimer.api.event.LightningStrikeEvent event) {
        if (event.getNear().getTags().contains(NO_LIGHTNING)) {
            event.setCanceled(true);
            LIGHTNING_STRIKES.add(event);
        }
    }

    /** A rock about to drift near a player with this tag stays where it is. */
    public static final String NO_DRIFT = "vr_test_no_drift";
    /** A rock about to drift near a player with this tag is sent east at 2 blocks a second, with no tumble. */
    public static final String DRIFT_EAST = "vr_test_drift_east";
    /** Every rock that was about to drift near a tagged test player, cancelled or not. */
    public static final List<com.voidreclaimer.api.event.AsteroidDriftEvent> ASTEROID_DRIFTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onAsteroidDrift(com.voidreclaimer.api.event.AsteroidDriftEvent event) {
        var tags = event.getPlayer().getTags();
        if (tags.contains(NO_DRIFT)) {
            event.setCanceled(true);
        } else if (tags.contains(DRIFT_EAST)) {
            event.setVelocity(new net.minecraft.world.phys.Vec3(2.0, 0.0, 0.0));
            event.setSpin(net.minecraft.world.phys.Vec3.ZERO);
        }
        if (tags.contains(NO_DRIFT) || tags.contains(DRIFT_EAST)) {
            ASTEROID_DRIFTS.add(event);
        }
    }

    /** While set, no rock splits. It is the whole server's, so its test runs alone. */
    public static volatile boolean noFractures;

    @SubscribeEvent
    static void onRockFracture(com.voidreclaimer.api.event.RockFractureEvent event) {
        if (noFractures) {
            event.setCanceled(true);
        }
    }

    /** Counts the far rocks asked about and keeps them while the test says so; the flags are {@link FarRocksGameTests}', reset each warm run. */
    @SubscribeEvent
    static void onFarRock(com.voidreclaimer.api.event.FarRockRemoveEvent event) {
        FarRocksGameTests.asked++;
        if (FarRocksGameTests.keep) {
            event.setCanceled(true);
        }
    }

    /** Body stats get +10 max health. */
    public static final String TOUGH = "vr_test_tough";
    /** Tool module use is cancelled. */
    public static final String NO_MODULES = "vr_test_no_modules";

    /** A Helper Drone with this tag charges at 240 per tick. */
    public static final String CHARGED_DRONE = "vr_test_charged_drone";

    /** Body changes per player, for every player. */
    public static final Map<UUID, Integer> BODY_CHANGES = new ConcurrentHashMap<>();

    /**
     * What the last body change of a player looked like through the api's {@code BodyParts}, as an addon's listener reads it (i189): the
     * modules fitted before and after, whether a Storage module is fitted now, and the core socket now.
     */
    public record BodySeen(int modulesBefore, int modulesAfter, boolean storageAfter, String coreSocket) {}

    public static final Map<UUID, BodySeen> BODY_SEEN = new ConcurrentHashMap<>();

    /** The modules fitted in the body that the last {@code BodyStatsEvent} of a TOUGH player showed, through {@code BodyParts}. */
    public static final Map<UUID, Integer> STATS_MODULES = new ConcurrentHashMap<>();

    /** Milestones reached per player, in order, for every player. */
    public static final Map<UUID, List<ResourceKey<Milestone>>> REACHED = new ConcurrentHashMap<>();

    /** Mass Drivers whose base stands at this X turn every launch into five trusses instead of the payload's own count. */
    public static final int FIVE_TRUSS_DRIVER_X = 89_256;
    /** Mass Drivers whose base stands at this X launch nothing (the event is cancelled). */
    public static final int CANCELLED_DRIVER_X = 89_288;

    /** Sectors restored, in order. */
    public static final List<Integer> SECTORS_RESTORED = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final java.util.concurrent.atomic.AtomicInteger PLANETS_RESTORED = new java.util.concurrent.atomic.AtomicInteger();
    public static final java.util.concurrent.atomic.AtomicInteger SHIELDS_RAISED = new java.util.concurrent.atomic.AtomicInteger();
    /** A tribute to a Monolith here is refused. */
    public static final java.util.Set<net.minecraft.core.BlockPos> NO_TRIBUTES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Villagers who came to a village, by their ids. */
    public static final List<java.util.UUID> VILLAGERS_ARRIVED = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Houses villagers finished, by their corners. */
    public static final List<net.minecraft.core.BlockPos> HOUSES_BUILT = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Where Monoliths rose: tests in one batch can raise one each. */
    public static final List<net.minecraft.core.BlockPos> MONOLITHS_RAISED = new java.util.concurrent.CopyOnWriteArrayList<>();

    private TestEventListeners() {}

    /** A link by a test player with this tag is refused. */
    public static final String REFUSE_LINK = "vr_test_refuse_link";
    /** Listeners throw before and after a link by a test player with these tags, as a broken addon's would. */
    public static final String THROW_BEFORE_LINK = "vr_test_throw_before_link";
    public static final String THROW_AFTER_LINK = "vr_test_throw_after_link";
    /** What each player's links have done, oldest first. */
    public static final Map<UUID, List<String>> LINK_EVENTS = new ConcurrentHashMap<>();
    /** The same events with which kind of body each is about ({@code ShellLinkEvent.isDrone}, {@code Hopped.isLeftDrone}), oldest first. */
    public static final Map<UUID, List<String>> LINK_DRONES = new ConcurrentHashMap<>();

    private static void linkDrone(com.voidreclaimer.api.event.ShellLinkEvent event, String what) {
        LINK_DRONES.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(what);
    }

    private static String body(boolean drone) {
        return drone ? "drone" : "shell";
    }

    /** The last collision a test player had: how far along the move it was stopped. */
    public static final java.util.Map<java.util.UUID, java.util.UUID> WRECKS = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onMainBodyWrecked(com.voidreclaimer.api.event.MainBodyWreckedEvent event) {
        WRECKS.put(event.getPlayer().getUUID(), event.getWreck());
    }

    /** The players whose main body was gone for good. */
    public static final java.util.Set<java.util.UUID> GONE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onMainBodyGone(com.voidreclaimer.api.event.MainBodyGoneEvent event) {
        GONE.add(event.getPlayer().getUUID());
    }

    public static final java.util.Map<java.util.UUID, Double> COLLISIONS = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onCollision(com.voidreclaimer.api.event.BodyCollisionEvent event) {
        COLLISIONS.put(event.getPlayer().getUUID(), event.lost().length());
    }

    /**
     * A test player with this tag has what {@link #MID_MOVE} holds for them done, once, when a link or a hop asks its listeners
     * ({@code ShellLinkEvent.Pre}) or a move to another level asks the travel event: an addon's listener acting in the middle of a move,
     * breaking a Tether Anchor (which frees the clips the link's saved copies hold), waking the player or linking them elsewhere.
     */
    public static final String MID_MOVE_TAG = "vr_test_mid_move";
    public static final Map<UUID, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>> MID_MOVE = new ConcurrentHashMap<>();

    static void midMove(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && player.getTags().contains(MID_MOVE_TAG)) {
            java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action = MID_MOVE.remove(player.getUUID());
            if (action != null) {
                action.accept(player);
            }
        }
    }

    @SubscribeEvent
    static void onTravel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        midMove(event.getEntity());
    }

    @SubscribeEvent
    static void onLinkPre(com.voidreclaimer.api.event.ShellLinkEvent.Pre event) {
        midMove(event.getPlayer());
        linkDrone(event, "pre " + body(event.isDrone()));
        if (event.getPlayer().getTags().contains(THROW_BEFORE_LINK)) {
            throw new IllegalStateException("a broken addon's listener");
        }
        if (event.getPlayer().getTags().contains(REFUSE_LINK)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLinkStarted(com.voidreclaimer.api.event.ShellLinkEvent.Started event) {
        // A hop is a start too, heard here: a listener on Started must hear it.
        LINK_EVENTS.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>())
                .add(event instanceof com.voidreclaimer.api.event.ShellLinkEvent.Hopped hop
                        ? "hopped from " + hop.getLeft() + (hop.isLost() ? " lost" : "") + (hop.isLeftGone() ? " gone" : "") : "started");
        linkDrone(event, event instanceof com.voidreclaimer.api.event.ShellLinkEvent.Hopped hop
                ? "hopped " + body(hop.isDrone()) + " from " + body(hop.isLeftDrone()) : "started " + body(event.isDrone()));
        if (event.getPlayer().getTags().contains(THROW_AFTER_LINK)) {
            throw new IllegalStateException("a broken addon's listener");
        }
    }

    @SubscribeEvent
    static void onLinkEnded(com.voidreclaimer.api.event.ShellLinkEvent.Ended event) {
        LINK_EVENTS.computeIfAbsent(event.getPlayer().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add("ended " + event.getReason() + (event.isGone() ? " gone" : ""));
        linkDrone(event, "ended " + body(event.isDrone()));
        if (event.getPlayer().getTags().contains(THROW_AFTER_LINK)) {
            throw new IllegalStateException("a broken addon's listener");
        }
    }

    @SubscribeEvent
    static void onMassDriverLaunch(com.voidreclaimer.api.event.MassDriverLaunchEvent event) {
        if (event.getDriverPos().getX() == FIVE_TRUSS_DRIVER_X) {
            event.setSatellites(0);
            event.setTrusses(5);
        } else if (event.getDriverPos().getX() == CANCELLED_DRIVER_X) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onHelperCharge(com.voidreclaimer.api.event.HelperChargeEvent event) {
        if (event.getDrone().getTags().contains(CHARGED_DRONE)) {
            event.setCharge(240f);
        }
    }

    @SubscribeEvent
    static void onSectorRestored(com.voidreclaimer.api.event.SectorRestoredEvent event) {
        SECTORS_RESTORED.add(event.getSector());
    }

    @SubscribeEvent
    static void onShieldRaised(com.voidreclaimer.api.event.ClimateShieldRaisedEvent event) {
        SHIELDS_RAISED.incrementAndGet();
    }

    @SubscribeEvent
    static void onTribute(com.voidreclaimer.api.event.VillageTributeEvent event) {
        if (NO_TRIBUTES.contains(event.getMonolith())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onVillagerArrived(com.voidreclaimer.api.event.VillagerArrivedEvent event) {
        VILLAGERS_ARRIVED.add(event.getVillager().getUUID());
    }

    @SubscribeEvent
    static void onHouseBuilt(com.voidreclaimer.api.event.VillageHouseBuiltEvent event) {
        HOUSES_BUILT.add(event.getHouse());
    }

    @SubscribeEvent
    static void onMonolithRaised(com.voidreclaimer.api.event.MonolithRaisedEvent event) {
        MONOLITHS_RAISED.add(event.getPos());
    }

    @SubscribeEvent
    static void onPlanetRestored(com.voidreclaimer.api.event.PlanetRestoredEvent event) {
        PLANETS_RESTORED.incrementAndGet();
    }

    /** A test player with this tag has the density of each dust gain kept in {@link #GAIN_DENSITY}, by player. */
    public static final String RECORD_GAIN_DENSITY = "vr_test_record_gain_density";
    public static final Map<UUID, Double> GAIN_DENSITY = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onDustGain(DustGainEvent event) {
        if (event.getEntity().getTags().contains(RECORD_GAIN_DENSITY)) {
            GAIN_DENSITY.put(event.getEntity().getUUID(), event.getDensity());
        }
        if (event.getEntity().getTags().contains(NO_DUST)) {
            event.setCanceled(true);
        } else if (event.getEntity().getTags().contains(FIXED_DUST)) {
            event.setAmount(1f);
        }
    }

    /** The next body change on a test player with this tag throws, as a broken addon's listener would. */
    public static final String THROW_ON_BODY_CHANGE = "vr_test_throw_on_body_change";

    @SubscribeEvent
    static void onBodyChangedThrow(com.voidreclaimer.api.event.BodyChangedEvent event) {
        if (event.getEntity().removeTag(THROW_ON_BODY_CHANGE)) {
            throw new IllegalStateException("a listener failed, as a test asked");
        }
    }

    @SubscribeEvent
    static void onBodyStats(BodyStatsEvent event) {
        if (event.getEntity().getTags().contains(TOUGH)) {
            STATS_MODULES.put(event.getEntity().getUUID(), event.getBody().fittedModules().size());
            BodyStats s = event.getStats();
            event.setStats(new BodyStats(s.size(), s.scale(), s.sizeRank(), s.mass(), s.massBudget(), s.coreTier(), s.flight(),
                    s.energyUse(), s.energyCapacity(), s.solarRate(), s.maxHealth() + 10f, s.reach(), s.dustIntake(), s.rows(),
                    s.dustCapacity(), s.stability(), s.turnRate(), s.rollBoost(), s.dysonSolar(), s.turnsWithWeight()));
        }
    }

    @SubscribeEvent
    static void onBodyChanged(BodyChangedEvent event) {
        BODY_CHANGES.merge(event.getEntity().getUUID(), 1, Integer::sum);
        BODY_SEEN.put(event.getEntity().getUUID(), new BodySeen(event.getPrevious().fittedModules().size(), event.getCurrent().fittedModules().size(),
                event.getCurrent().hasInstalled(ModuleKind.STORAGE, stack -> true), event.getCurrent().coreSocket()));
    }

    @SubscribeEvent
    static void onModuleUse(ModuleUseEvent event) {
        if (event.getEntity().getTags().contains(NO_MODULES)) {
            event.setCanceled(true);
        }
    }

    /** Systems that came online for the first time, per player, in order, as "kind id". */
    public static final Map<UUID, List<String>> ONLINE = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onSystemOnline(com.voidreclaimer.api.event.SystemOnlineEvent event) {
        ONLINE.computeIfAbsent(event.getPlayer().getUUID(), id -> new CopyOnWriteArrayList<>())
                .add(event.kind().getSerializedName() + " " + event.id());
    }

    @SubscribeEvent
    static void onMilestone(MilestoneReachedEvent event) {
        REACHED.computeIfAbsent(event.getEntity().getUUID(), id -> new CopyOnWriteArrayList<>()).add(event.getMilestone());
    }

    /** A tagged test player's Fabricator jobs are refused, before anything is paid. */
    public static final String NO_FABRICATING = "vr_test_no_fabricating";
    /** A tagged test player's Fabricator jobs make a diamond too. */
    public static final String FABRICATOR_BONUS = "vr_test_fabricator_bonus";
    /** Each owner's finished Fabricator jobs, by recipe id, as the finished event saw them. */
    public static final java.util.Map<java.util.UUID, java.util.List<net.minecraft.resources.ResourceLocation>> FABRICATED = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onFabricatorQueued(com.voidreclaimer.api.event.FabricatorJobQueuedEvent event) {
        if (event.getEntity().getTags().contains(NO_FABRICATING)) {
            event.setCanceled(true);
        } else if (event.getEntity().getTags().contains(FABRICATOR_BONUS)) {
            event.getResults().add(new ItemStack(Items.DIAMOND));
        }
    }

    @SubscribeEvent
    static void onFabricatorFinished(com.voidreclaimer.api.event.FabricatorJobFinishedEvent event) {
        event.getOwner().ifPresent(owner -> FABRICATED.computeIfAbsent(owner, id -> new CopyOnWriteArrayList<>()).add(event.getRecipe()));
    }

    @SubscribeEvent
    static void onJobFinished(ReplicatorJobFinishedEvent event) {
        if (event.getEntity().getTags().contains(BONUS_OUTPUT)) {
            event.getOutputs().add(new ItemStack(Items.DIAMOND));
        }
    }

    /**
     * Test players load the chunks around them like any player: at the default view distance of 10 that is 441 chunks
     * each, and a deep-space chunk (254 sections) is about 1 MB, so a run with 150 test players spent its heap and its
     * time loading chunks no test looks at, and chunks next to a player were slow to reach entity ticking. A test needs
     * a few chunks around its player: 3 keeps a 7 x 7.
     */
    @SubscribeEvent
    static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        if (event.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) {
            event.getServer().getPlayerList().setViewDistance(3);
            event.getServer().getPlayerList().setSimulationDistance(3);
            // A Fabricator takes dust for a job nobody queued by hand from a player standing near it (the owner's answer of 2026-11-14), and the suite's
            // test players stand beside Fabricators whose computer jobs are meant to find no dust: the suite runs with the range at 0, and the test of
            // the reach (FabricatorBodyDustGameTests) sets it itself, in a batch of its own.
            com.voidreclaimer.Config.FABRICATOR_BODY_DUST_RANGE.set(0);
            // A computer's job costs Forge Energy (the owner's answer of 2026-11-14), and the suite's Fabricators have none: the suite runs with
            // such jobs free, and the tests of the charge (FabricatorComputerEnergyGameTests, each in a batch of its own) set the rate themselves.
            com.voidreclaimer.Config.FABRICATOR_FE_PER_ENERGY.set(0);
            // A black hole's broken ring (blackhole-ring) lies 4 edges out at the hole's height, where the black hole tests fly bodies and vessels: the
            // suite's new chunks have none, and the ring's own test (BlackHoleRingGameTests) builds its ring from the seed with a share of 1.
            com.voidreclaimer.Config.BLACK_HOLE_RING_SHARE.set(0.0);
            // Natural gravity runs only in its own tests here (NaturalGravityGameTests): the rocks of a fresh test world are anywhere.
            com.voidreclaimer.space.NaturalFields.pause(true);
            // And rocks drift by themselves only in their own tests (DriftingRockGameTests), for the same reason and because test players fly
            // about them: a rock lifted beside another test would be a ship it never made.
            com.voidreclaimer.asteroid.DriftingRocks.pause(true);
            // Worn satellites come down as derelicts only in their own tests (SwarmDerelictGameTests): one set beside another test would be
            // blocks it never made.
            com.voidreclaimer.Config.DYSON_DERELICT_SHARE.set(0.0);
            // No clear of an earlier run's ships here: tools/gametest.sh deletes Sable's saved ships before every run on a kept world, CI starts
            // with none, and a restart test's second half needs the ships its first half saved (the full CI on 8cc1c9c97, 2026-12-02).
        }
    }

    /** A ship by this name is only watched: its comings to rest are kept for a test, and nothing is changed. */
    public static final String WATCH_REST = "vr_test_watch_rest";
    /** The comings to rest of ships named {@link #WATCH_REST} or {@link #LET_REST}, in order, for the tests to read. */
    public static final java.util.List<com.voidreclaimer.api.event.ShipRestedEvent> SHIP_RESTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onShipRested(com.voidreclaimer.api.event.ShipRestedEvent event) {
        var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(event.getLevel()).getSubLevel(event.getShip());
        if (ship != null && (WATCH_REST.equals(ship.getName()) || LET_REST.equals(ship.getName()))) {
            SHIP_RESTS.add(event);
        }
    }

    /**
     * The dockings ({@code ShipDockedEvent}) and lettings go ({@code ShipUndockedEvent}) of ships whose names start {@code vr_test_}, in
     * order, for the tests to read. Nothing is changed.
     */
    public static final java.util.List<net.neoforged.bus.api.Event> SHIP_DOCKINGS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** The Relays, by their ids, whose comings online and goings dark are kept for a test in {@link #RELAY_POWER}. Nothing is changed. */
    public static final java.util.Set<java.util.UUID> WATCHED_RELAYS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final java.util.List<com.voidreclaimer.api.event.RelayPowerEvent> RELAY_POWER = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onRelayPower(com.voidreclaimer.api.event.RelayPowerEvent event) {
        if (WATCHED_RELAYS.contains(event.getRelay())) {
            RELAY_POWER.add(event);
        }
    }

    /**
     * The pilots taking and leaving Helms ({@code HelmPilotEvent}) built into ships whose names start {@code vr_test_}, in order, for the
     * tests to read. Nothing is changed.
     */
    public static final java.util.List<com.voidreclaimer.api.event.HelmPilotEvent> HELM_PILOTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    // The event's class is abstract, and the bus takes a listener only for a class that is not: one each.
    @SubscribeEvent
    static void onHelmPilotSeated(com.voidreclaimer.api.event.HelmPilotEvent.Seated event) {
        onHelmPilot(event);
    }

    @SubscribeEvent
    static void onHelmPilotLeft(com.voidreclaimer.api.event.HelmPilotEvent.Left event) {
        onHelmPilot(event);
    }

    /** Every autopilot command that ended by itself on a test ship's Helm (a ship named {@code vr_test_...}), in order. */
    public static final java.util.List<com.voidreclaimer.api.event.HelmAutopilotEndedEvent> AUTOPILOTS_ENDED = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Helms on no ship whose ends a test records too, by their block position: such an end names no vessel to tell it by. */
    public static final java.util.Set<net.minecraft.core.BlockPos> WATCHED_HELMS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onHelmAutopilotEnded(com.voidreclaimer.api.event.HelmAutopilotEndedEvent event) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(event.getLevel(), event.getHelm());
        // A docked vessel is no more, and its Helm's place in its plot is empty: tests tell their own by the vessel's id.
        if (com.voidreclaimer.api.event.HelmAutopilotEndedEvent.DOCKED.equals(event.getReason())
                || ship != null && ship.getName() != null && ship.getName().startsWith("vr_test_") || WATCHED_HELMS.contains(event.getHelm())) {
            AUTOPILOTS_ENDED.add(event);
        }
    }

    private static void onHelmPilot(com.voidreclaimer.api.event.HelmPilotEvent event) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(event.getLevel(), event.getHelm());
        if (ship != null && ship.getName() != null && ship.getName().startsWith("vr_test_")) {
            HELM_PILOTS.add(event);
        }
    }

    @SubscribeEvent
    static void onShipDocked(com.voidreclaimer.api.event.ShipDockedEvent event) {
        if (event.getName().startsWith("vr_test_")) {
            SHIP_DOCKINGS.add(event);
        }
    }

    @SubscribeEvent
    static void onShipUndocked(com.voidreclaimer.api.event.ShipUndockedEvent event) {
        if (event.getName().startsWith("vr_test_")) {
            SHIP_DOCKINGS.add(event);
        }
    }

    /** A tug built into a ship of this name is kept from taking any rock ({@code RockTowEvent.Grab} cancelled). */
    public static final String REFUSE_TOW = "vr_test_refuse_tow";
    /** Every grab and letting go ({@code RockTowEvent}) of tugs on ships whose names start {@code vr_test_}, in order, for the tests to read. */
    public static final java.util.List<com.voidreclaimer.api.event.RockTowEvent> ROCK_TOWS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** The Spire whose pulse cost the listener changes ({@code SpirePulseCostEvent}), and how: "refuse" cancels, "free" takes nothing. Set by the test. */
    public static volatile net.minecraft.core.BlockPos SPIRE_COST_AT;
    public static volatile String SPIRE_COST_MODE = "";
    /** Every pulse cost asked at {@link #SPIRE_COST_AT}, in order. */
    public static final java.util.List<com.voidreclaimer.api.event.SpirePulseCostEvent> SPIRE_COSTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onSpirePulseCost(com.voidreclaimer.api.event.SpirePulseCostEvent event) {
        if (!event.getSpire().equals(SPIRE_COST_AT)) {
            return;
        }
        SPIRE_COSTS.add(event);
        if ("refuse".equals(SPIRE_COST_MODE)) {
            event.setCanceled(true);
        } else if ("free".equals(SPIRE_COST_MODE)) {
            event.setCatalysts(0);
            event.setWater(0);
            event.setSlurry(0);
            event.setOxygen(0);
        }
    }

    @SubscribeEvent
    static void onRockGrab(com.voidreclaimer.api.event.RockTowEvent.Grab event) {
        if (testShip(event.getLevel(), event.getTug())) {
            ROCK_TOWS.add(event);
            if (REFUSE_TOW.equals(com.voidreclaimer.ship.Ships.shipAt(event.getLevel(), event.getTug()).getName())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    static void onRockLetGo(com.voidreclaimer.api.event.RockTowEvent.LetGo event) {
        if (testShip(event.getLevel(), event.getTug())) {
            ROCK_TOWS.add(event);
        }
    }

    /** A Mag Clamp built into a ship of this name is kept from locking to anything ({@code MagClampEvent.Lock} cancelled). */
    public static final String REFUSE_MAG_LOCK = "vr_test_refuse_mag_lock";
    /** Every lock, hold made and letting go ({@code MagClampEvent}) of Mag Clamps on ships whose names start {@code vr_test_}, in order, for the tests to read. */
    public static final java.util.List<com.voidreclaimer.api.event.MagClampEvent> MAG_CLAMPS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onMagLock(com.voidreclaimer.api.event.MagClampEvent.Lock event) {
        if (testShip(event.getLevel(), event.getClamp())) {
            MAG_CLAMPS.add(event);
            if (REFUSE_MAG_LOCK.equals(com.voidreclaimer.ship.Ships.shipAt(event.getLevel(), event.getClamp()).getName())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    static void onMagLocked(com.voidreclaimer.api.event.MagClampEvent.Locked event) {
        if (testShip(event.getLevel(), event.getClamp())) {
            MAG_CLAMPS.add(event);
        }
    }

    @SubscribeEvent
    static void onMagLetGo(com.voidreclaimer.api.event.MagClampEvent.LetGo event) {
        if (testShip(event.getLevel(), event.getClamp())) {
            MAG_CLAMPS.add(event);
        }
    }

    /** Every rock a clamp kept or let go ({@code RockKeptEvent}), in order; a test reads those of its own clamp by the clamp's place. */
    public static final java.util.List<com.voidreclaimer.api.event.RockKeptEvent> ROCK_KEEPS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent
    static void onRockKept(com.voidreclaimer.api.event.RockKeptEvent.Kept event) {
        ROCK_KEEPS.add(event);
    }

    @SubscribeEvent
    static void onRockLetGo(com.voidreclaimer.api.event.RockKeptEvent.LetGo event) {
        ROCK_KEEPS.add(event);
    }

    /** A Matter Extractor at a place in this set earns nothing ({@code MatterExtractedEvent} cancelled), as an addon's quota would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> EXTRACT_REFUSED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** One at a place in this set earns three diamonds and no dust instead of what it rolled, as an addon's own yield would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> EXTRACT_SWAPPED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** What each pass at a place in this map's keys was offered, before the sets above changed it: kind, hole, share, items, dust. */
    public static final java.util.Map<net.minecraft.core.BlockPos, java.util.List<String>> EXTRACTED = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onMatterExtracted(com.voidreclaimer.api.event.MatterExtractedEvent event) {
        java.util.List<String> seen = EXTRACTED.get(event.getPos());
        if (seen != null) {
            seen.add(event.getKind() + " " + event.getHole() + " " + event.getShare() + " " + event.getItems().size() + " "
                    + new java.util.TreeMap<>(event.getDust()));
        }
        if (EXTRACT_REFUSED.contains(event.getPos())) {
            event.setCanceled(true);
        }
        if (EXTRACT_SWAPPED.contains(event.getPos())) {
            event.getItems().clear();
            event.getItems().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            event.setDust(null);
        }
    }

    /** A test player with this tag has its grid's chest rows dropped and {@link #GRID_ADDED} added ({@code GridGatherEvent}), as an addon would. */
    public static final String GRID_EDIT = "vr_test_grid_edit";
    /** A test player with this tag has {@link #GRID_FLOOD_ROWS} rows added to its grid's, more than the grid's cap, and a null put first. */
    public static final String GRID_FLOOD = "vr_test_grid_flood";
    public static final int GRID_FLOOD_ROWS = 300;
    /** The kind of the rows the two listeners add. */
    public static final net.minecraft.resources.ResourceLocation GRID_ADDED =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "added");

    /** A test player with this tag has {@link #gridFarRow} added to its grid's rows ({@code GridGatherEvent}), as an addon would (far-open-grid). */
    public static final String GRID_FAR = "vr_test_grid_far";
    /** The row {@link #GRID_FAR} adds; set by the test that tags its player, null otherwise. */
    public static volatile com.voidreclaimer.api.control.GridRow gridFarRow;

    static {
        // A warm run starts with what a cold server starts with: no row, answer, spire or fracture switch left by the run before (each test
        // also clears its own in a finally, pass or fail).
        WarmRuns.onBegin(() -> {
            gridFarRow = null;
            fieldAnswer = FIELD_NONE;
            noFractures = false;
            SPIRE_COST_AT = null;
            SPIRE_COST_MODE = "";
        });
    }

    @SubscribeEvent
    static void onGridGather(com.voidreclaimer.api.event.GridGatherEvent event) {
        var rows = event.getRows();
        var far = gridFarRow;
        if (far != null && event.getPlayer().getTags().contains(GRID_FAR)) {
            rows.add(far);
        }
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(net.minecraft.world.level.block.Blocks.BELL);
        if (event.getPlayer().getTags().contains(GRID_EDIT)) {
            var chest = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(net.minecraft.world.level.block.Blocks.CHEST);
            rows.removeIf(row -> row.block().equals(chest));
            rows.add(new com.voidreclaimer.api.control.GridRow(net.minecraft.core.GlobalPos.of(event.getGrid().dimension(),
                    event.getPlayer().blockPosition()), block, GRID_ADDED));
        }
        if (event.getPlayer().getTags().contains(GRID_FLOOD)) {
            for (int i = 0; i < GRID_FLOOD_ROWS; i++) {
                rows.add(new com.voidreclaimer.api.control.GridRow(net.minecraft.core.GlobalPos.of(event.getGrid().dimension(),
                        event.getPlayer().blockPosition().above(i)), block, GRID_ADDED));
            }
            rows.add(0, null);
        }
    }

    /** A player with this tag is refused every rename ({@code BlockRenameEvent}), as an addon could refuse one. */
    public static final String REFUSE_RENAME = "vr_test_refuse_rename";
    /** A rename to this name is refused, whoever asks (a CC computer has no player), as an addon could refuse one. */
    public static final String REFUSED_NAME = "vr_test_refused_name";

    @SubscribeEvent
    static void refuseRename(com.voidreclaimer.api.event.BlockRenameEvent event) {
        if (REFUSED_NAME.equals(event.getName()) || event.getPlayer() != null && event.getPlayer().getTags().contains(REFUSE_RENAME)) {
            event.setCanceled(true);
        }
    }

    /** A player with this tag cuts and fills nothing with a Plate Carver ({@code CarveEvent}), as an addon could refuse one. */
    public static final String REFUSE_CARVE = "vr_test_refuse_carve";
    /** A player with this tag has the block broken as it is about to be cut or filled, and the cut not refused. */
    public static final String BREAK_CARVE = "vr_test_break_carve";

    @SubscribeEvent
    static void refuseCarve(com.voidreclaimer.api.event.CarveEvent event) {
        if (event.getPlayer().getTags().contains(REFUSE_CARVE)) {
            event.setCanceled(true);
        }
        if (event.getPlayer().getTags().contains(BREAK_CARVE)) {
            event.getLevel().destroyBlock(event.getPos(), false);
        }
    }

    /** A player with this tag has every setting write cancelled ({@code ControlSettingEvent}'s Pre of each kind), as an addon could refuse one. */
    public static final String CANCEL_SETTING = "vr_test_cancel_setting";
    /**
     * A player with this tag has the value changed before it is written (each kind's Pre): a toggle turned the other way, a choice moved
     * to its next option, a slider asked for {@link #FLIPPED_SLIDER}, past any stand-in's range.
     */
    public static final String FLIP_SETTING = "vr_test_flip_setting";
    public static final double FLIPPED_SLIDER = 99;
    /** A player with this tag has the value spoilt (each kind's Pre), as a broken addon would: a choice made an option not offered, a slider NaN. */
    public static final String SPOIL_SETTING = "vr_test_spoil_setting";
    /** The values each kind's Post saw written to a test pack setting, by the barrel's position, in order. */
    public static final java.util.Map<net.minecraft.core.BlockPos, java.util.List<Object>> SETTINGS_POSTED = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean tagged(com.voidreclaimer.api.event.ControlSettingEvent event, String tag) {
        return event.getPlayer() != null && event.getPlayer().getTags().contains(tag);
    }

    @SubscribeEvent
    static void onTogglePre(com.voidreclaimer.api.event.ControlSettingEvent.TogglePre event) {
        if (tagged(event, CANCEL_SETTING)) {
            event.setCanceled(true);
        }
        if (tagged(event, FLIP_SETTING)) {
            event.setValue(!event.getValue());
        }
    }

    @SubscribeEvent
    static void onChoicePre(com.voidreclaimer.api.event.ControlSettingEvent.ChoicePre event) {
        if (tagged(event, CANCEL_SETTING)) {
            event.setCanceled(true);
        }
        if (tagged(event, FLIP_SETTING)) {
            var options = event.getSetting().options();
            event.setValue(options.get((options.indexOf(event.getValue()) + 1) % options.size()));
        }
        if (tagged(event, SPOIL_SETTING)) {
            event.setValue("spoilt");
        }
    }

    @SubscribeEvent
    static void onSliderPre(com.voidreclaimer.api.event.ControlSettingEvent.SliderPre event) {
        if (tagged(event, CANCEL_SETTING)) {
            event.setCanceled(true);
        }
        if (tagged(event, FLIP_SETTING)) {
            event.setValue(FLIPPED_SLIDER);
        }
        if (tagged(event, SPOIL_SETTING)) {
            event.setValue(Double.NaN);
        }
    }

    private static void posted(com.voidreclaimer.api.event.ControlSettingEvent event, Object value) {
        if (event.getId().getNamespace().equals(GameTestPack.NAMESPACE)) {
            SETTINGS_POSTED.computeIfAbsent(event.getPos().immutable(), pos -> java.util.Collections.synchronizedList(new java.util.ArrayList<>()))
                    .add(value);
        }
    }

    @SubscribeEvent
    static void onTogglePost(com.voidreclaimer.api.event.ControlSettingEvent.TogglePost event) {
        posted(event, event.getValue());
    }

    @SubscribeEvent
    static void onChoicePost(com.voidreclaimer.api.event.ControlSettingEvent.ChoicePost event) {
        posted(event, event.getValue());
    }

    @SubscribeEvent
    static void onSliderPost(com.voidreclaimer.api.event.ControlSettingEvent.SliderPost event) {
        posted(event, event.getValue());
    }

    private static boolean testShip(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(level, at);
        return ship != null && ship.getName() != null && ship.getName().startsWith("vr_test_");
    }

    /** This player's Lifter is refused every lift: the extension test of {@code LifterEvent}. */
    public static final String REFUSE_LIFT = "vr_test_refuse_lift";
    /** This player's Lifter is refused every set-down. */
    public static final String REFUSE_SET_DOWN = "vr_test_refuse_set_down";
    /** What each player's Lifter has done, oldest first: the event, the block, whether the pack it gave held one, and "death" for one set down by a death. */
    public static final Map<UUID, List<String>> LIFTER_EVENTS = new ConcurrentHashMap<>();

    private static void lifterEvent(com.voidreclaimer.api.event.LifterEvent event, String what) {
        LIFTER_EVENTS.computeIfAbsent(event.getEntity().getUUID(), id -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(what + " "
                + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).getPath() + " "
                + (com.voidreclaimer.body.lifter.Lifters.load(event.getPack()) != null ? "held" : "free"));
    }

    @SubscribeEvent
    static void onLift(com.voidreclaimer.api.event.LifterEvent.Lift event) {
        lifterEvent(event, "lift");
        if (event.getEntity().getTags().contains(REFUSE_LIFT)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLifted(com.voidreclaimer.api.event.LifterEvent.Lifted event) {
        lifterEvent(event, "lifted");
    }

    @SubscribeEvent
    static void onSetDown(com.voidreclaimer.api.event.LifterEvent.SetDown event) {
        lifterEvent(event, event.isAtDeath() ? "death" : "set_down");
        if (event.getEntity().getTags().contains(REFUSE_SET_DOWN)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLifterPlaced(com.voidreclaimer.api.event.LifterEvent.Placed event) {
        lifterEvent(event, "placed");
    }

    /** Run as the blocks round this place are told it changed, once: what a crash test ends the game with between a Lifter's two writes. */
    public static final Map<net.minecraft.core.BlockPos, Runnable> AS_IT_CHANGES = new ConcurrentHashMap<>();

    @SubscribeEvent
    static void onNeighbours(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent event) {
        Runnable then = AS_IT_CHANGES.isEmpty() ? null : AS_IT_CHANGES.remove(event.getPos());
        if (then != null) {
            then.run();
        }
    }

    /** A Recycler at a place in this set is refused every item ({@code ItemRecycleEvent} cancelled), as an addon's rule would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> RECYCLE_REFUSED = ConcurrentHashMap.newKeySet();
    /** One at a place in this map gives this dust for whatever it takes. */
    public static final Map<net.minecraft.core.BlockPos, Map<net.minecraft.resources.ResourceLocation, Float>> RECYCLE_DUST = new ConcurrentHashMap<>();
    /** What a Recycler at a place in this map's keys asked about, before the two above answered: the item and the dust it would give. */
    public static final Map<net.minecraft.core.BlockPos, java.util.List<String>> RECYCLE_ASKED = new ConcurrentHashMap<>();

    /** A listener for one at a place in this set throws, once, as an addon's fault would. */
    public static final java.util.Set<net.minecraft.core.BlockPos> RECYCLE_THROWS = ConcurrentHashMap.newKeySet();

    @SubscribeEvent
    static void onItemRecycle(com.voidreclaimer.api.event.ItemRecycleEvent event) {
        java.util.List<String> seen = RECYCLE_ASKED.get(event.getPos());
        if (seen != null) {
            seen.add(event.getStack() + " " + new java.util.TreeMap<>(event.getDust()));
        }
        if (RECYCLE_THROWS.remove(event.getPos())) {
            throw new IllegalStateException("a test's listener, throwing on purpose");
        }
        if (RECYCLE_REFUSED.contains(event.getPos())) {
            event.setCanceled(true);
        }
        if (RECYCLE_DUST.containsKey(event.getPos())) {
            event.setDust(RECYCLE_DUST.get(event.getPos()));
        }
    }
}
