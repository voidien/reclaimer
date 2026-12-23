package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.CatchUpTides;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.gametest.WarmRuns;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.network.AddSpeedPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.ship.motion.ShipCatchUp;
import com.voidreclaimer.ship.motion.ShipCatchUpRules;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPath;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The orbit catch-up's wake ({@code ship/motion/ShipCatchUp}): a deck on a circle round the black hole nearest spawn, woken as if back
 * after time away ({@link ShipCatchUp#wokeAfter}), is moved on along its circle by that time, capped, and lands on it at the circle's
 * speed, with what lies loose on it; with the switch off, or its resume cancelled by an addon, it stays where it was. Each batch sets its own config and puts it back
 * (cloud drag off, so a cloud on the circle does not stop the catch-up); each deck flies its own circle, and its chunks follow it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleCatchUpGameTests {
    private static final String ON = "black_hole_catch_up";
    private static final String CAPPED = "black_hole_catch_up_capped";
    private static final String OFF = "black_hole_catch_up_off";
    /** The parked-Helm decks, apart from {@link #ON}'s, whose landings leave no room for four more waits. */
    private static final String HELM = "black_hole_catch_up_helm";
    /** The guests who log out in a deck's frame and back in through the real save, alone: their catch-up waits on a landing far off. */
    private static final String GUEST = "black_hole_catch_up_guest";
    /** A guest back before their deck, unloaded for real, loads again: the let-go of its chunks is the test's own, alone. */
    private static final String REJOIN = "black_hole_catch_up_rejoin";
    /** The ticks each deck is woken as if away: 10 seconds. */
    private static final long AWAY = 200;
    /** How far above (or below) their deck's hull the far armed guests stand: well out of the carry box, a block round the hull. */
    private static final double FAR_GUEST = 20;

    private BlackHoleCatchUpGameTests() {}

    /** Each flight a test began, for its batch's end to take away what a failed test left. */
    private static final Set<Flight> FLIGHTS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Where each flight of a batch starts and is planned to land: a test whose spot lies near another's fails at once, naming both. */
    private static final CatchUpSpots SPOTS = new CatchUpSpots();

    static {
        WarmRuns.onBegin(SPOTS::clear);
    }

    @AfterBatch(batch = ON)
    public static void afterOn(ServerLevel level) {
        restore();
    }

    @AfterBatch(batch = CAPPED)
    public static void afterCapped(ServerLevel level) {
        restore();
    }

    @AfterBatch(batch = HELM)
    public static void afterHelm(ServerLevel level) {
        restore();
    }

    @AfterBatch(batch = GUEST)
    public static void afterGuest(ServerLevel level) {
        restore();
    }

    @AfterBatch(batch = REJOIN)
    public static void afterRejoin(ServerLevel level) {
        restore();
    }

    @AfterBatch(batch = OFF)
    public static void afterOff(ServerLevel level) {
        restore();
    }

    private static void restore() {
        SPOTS.clear();
        for (Flight flight : java.util.List.copyOf(FLIGHTS)) {
            flight.end();
        }
        // Back to the defaults, whatever they are, so a batch that runs after these finds the switch as a new world would.
        Config.SHIP_CATCH_UP_ORBITS.set(Config.SHIP_CATCH_UP_ORBITS.getDefault());
        Config.SHIP_CATCH_UP_MAX_TICKS.set(Config.SHIP_CATCH_UP_MAX_TICKS.getDefault());
        Config.SHIP_CLOUD_DRAG.set(Config.SHIP_CLOUD_DRAG.getDefault());
        Config.SHIP_FRAME_RANGE.set(Config.SHIP_FRAME_RANGE.getDefault());
    }

    private static void switchOn(int maxTicks) {
        Config.SHIP_CATCH_UP_ORBITS.set(true);
        Config.SHIP_CATCH_UP_MAX_TICKS.set(maxTicks);
        Config.SHIP_CLOUD_DRAG.set(0.0);
    }

    /**
     * A deck on a circle 7 edge radii out, woken 10 seconds behind, lands on its circle (within 0.75 blocks of its radius), as far on
     * along it as 10 seconds of the circle's speed take it (within 2.5 blocks), at the circle's speed there (within 1%) and along it (2%), and is still
     * loaded and on its circle 60 ticks on.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aDeckOnACircleCatchesUpAlongIt(GameTestHelper helper) {
        switchOn(24_000);
        caughtUp(helper, new Vec3(1, 0, 0), 7, AWAY, AWAY / 20.0);
    }

    /** {@code ships.catchUpMaxTicks} at 100: a deck 200 ticks behind is moved on by 100 ticks' worth. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = CAPPED)
    public static void aCatchUpGoesNoFurtherThanItsMostTicks(GameTestHelper helper) {
        switchOn(100);
        caughtUp(helper, new Vec3(0, 0, 1), 7, AWAY, 100 / 20.0);
    }

    /**
     * An item lying loose on a deck as it is caught up goes with it ({@code Jumps.carryLoose}): it is as far from the deck's middle, the
     * same way, after the move as before (within a block, for the ticks between), though the deck was moved on 30 seconds of its circle.
     * A player floating in the same hull, riding nothing and tracked to no vessel (flying through its hangar), stays where they were: a
     * catch-up carries a player only riding the vessel (the owner, n1129l-wake-fly-through).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aLooseItemOnADeckIsCaughtUpWithItAndAPlayerFlyingThroughIsNot(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(1, 0, 1).normalize(), 8);
        ServerLevel space = flight.space;
        net.minecraft.world.entity.item.ItemEntity[] item = new net.minecraft.world.entity.item.ItemEntity[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] woke = new Vec3[1];
        net.minecraft.server.level.ServerPlayer[] flier = new net.minecraft.server.level.ServerPlayer[1];
        Vec3[] flierAt = new Vec3[1];
        // Kept lying on the deck until the move: an item drags in the void, so one left to itself falls behind a deck on its orbit while
        // the catch-up waits for its landing to load, and is no longer in the hull when it goes.
        helper.onEachTick(() -> {
            if (item[0] != null && flight.deck != null && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isEmpty()) {
                item[0].setPos(flight.deck.world(flight.deck.local(1.0, 0.3, -1.0)));
                item[0].setDeltaMovement(speed(flight.deck).scale(1 / 20.0));
                if (flier[0] != null) {
                    flierAt[0] = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                    flier[0].teleportTo(flierAt[0].x, flierAt[0].y, flierAt[0].z);
                    flier[0].setDeltaMovement(Vec3.ZERO);
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    Vec3 at = flight.deck.world(flight.deck.local(1.0, 0.3, -1.0));
                    item[0] = JumpGoGameTests.loose(space, new net.minecraft.world.entity.item.ItemEntity(space, 0, 0, 0,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND)), at);
                    item[0].setDeltaMovement(speed(flight.deck).scale(1 / 20.0));
                    item[0].setPickUpDelay(32_767);
                    flierAt[0] = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                    flier[0] = TestPlayers.survivalInDeepSpace(helper, flierAt[0].x, flierAt[0].y, flierAt[0].z);
                    flier[0].setDeltaMovement(Vec3.ZERO);
                    woke[0] = middle(flight.deck);
                    offset[0] = item[0].position().subtract(woke[0]);
                    wake(helper, flight, 3 * AWAY, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                    Vec3 now = middle(flight.deck);
                    double moved = now.distanceTo(woke[0]);
                    helper.assertTrue(moved > 4, "the deck moved only " + moved + " blocks");
                    helper.assertTrue(item[0].isAlive(), "the item is gone");
                    Vec3 off = item[0].position().subtract(now);
                    helper.assertTrue(off.distanceTo(offset[0]) < 1.0, String.format(Locale.ROOT,
                            "the item is %.2f blocks from where it lay on the deck, which moved %.1f blocks", off.distanceTo(offset[0]), moved));
                    double flierMoved = flier[0].position().distanceTo(flierAt[0]);
                    helper.assertTrue(flierMoved < 1.0, String.format(Locale.ROOT,
                            "the player flying through the hull was carried %.1f blocks with the deck, which moved %.1f", flierMoved, moved));
                    TestPlayers.remove(flier[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    // It goes on with the deck: given the hull's change of speed, not left at the speed it had where the deck woke.
                    Vec3 deck = speed(flight.deck);
                    Vec3 itemSpeed = item[0].getDeltaMovement().scale(20);
                    helper.assertTrue(itemSpeed.distanceTo(deck) < 0.25 * deck.length(), String.format(Locale.ROOT,
                            "5 ticks after the move the item goes %.2f blocks a second off the deck's speed (%.2f)", itemSpeed.distanceTo(deck), deck.length()));
                    item[0].discard();
                    flight.end();
                })
                .thenSucceed();
    }

    /**
     * A player Sable tracks to a deck (standing on it) is caught up with it and keeps their place on it: a catch-up carries a player only
     * riding the vessel (the owner, n1129l-wake-fly-through), where one flying through its hull stays
     * ({@link #aLooseItemOnADeckIsCaughtUpWithItAndAPlayerFlyingThroughIsNot}). No client moves a test player, so Sable tracks none to a
     * vessel; the test says what Sable would ({@code Jumps.trackedBy}, the owner's "Build it" on n1130w-jumps-tracking-seam).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aPlayerSableTracksToADeckIsCaughtUpWithIt(GameTestHelper helper) {
        switchOn(24_000);
        // A spot of its own in the batch: on (1, 0, 1) at 8 it was built on the loose item's deck, and both read TOUCHING; on (1, 0, 2) at
        // 9 it woke 46 blocks from where aDeckOnACircleCatchesUpAlongIt lands, and its player and the chunks it held kept that landing
        // loaded, so that deck sometimes landed without waiting (failed 2026-11-30). Here it starts 270 blocks from that landing and
        // lands 80 or more from every other deck in the batch, where each starts and where each lands.
        Flight flight = withCircle(helper, new Vec3(-2, 0, 1).normalize(), 10);
        ServerLevel space = flight.space;
        ServerPlayer[] rider = new ServerPlayer[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] woke = new Vec3[1];
        var sables = Jumps.trackedBy;
        // Kept standing on the deck until the move, as a client would keep them: a test player is moved by nothing, and the deck goes on
        // round its circle while the catch-up waits for its landing to load.
        helper.onEachTick(() -> {
            if (rider[0] != null && flight.deck != null && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isEmpty()) {
                Vec3 at = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                rider[0].teleportTo(at.x, at.y, at.z);
                rider[0].setDeltaMovement(speed(flight.deck).scale(1 / 20.0));
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    Vec3 at = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                    rider[0] = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                    ServerPlayer tracked = rider[0];
                    ServerSubLevel deck = flight.deck.ship();
                    Jumps.trackedBy = who -> who == tracked ? deck : sables.apply(who);
                    helper.assertTrue(Jumps.aboard(tracked, deck), "the seam does not make the player one riding the deck");
                    woke[0] = middle(flight.deck);
                    offset[0] = at.subtract(woke[0]);
                    wake(helper, flight, 3 * AWAY, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    Jumps.trackedBy = sables;
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    Vec3 now = middle(flight.deck);
                    double moved = now.distanceTo(woke[0]);
                    Vec3 off = rider[0].position().subtract(now);
                    String facts = String.format(Locale.ROOT, "the deck moved %.1f blocks (%s); the player is %.2f blocks from their place on it",
                            moved, outcome.why(), off.distanceTo(offset[0]));
                    TestPlayers.remove(rider[0]);
                    helper.assertTrue(outcome.moved().isPresent() && moved > 4, "the deck was not caught up far: " + facts);
                    helper.assertTrue(off.distanceTo(offset[0]) < 1.0, "the player riding the deck was not carried with it: " + facts);
                    flight.end();
                })
                .thenSucceed();
    }

    /** Slows {@code flight}'s deck to a fifth of its circle's speed: an ellipse whose closest pass lies deep inside the edge. */
    private static void slowToAFall(Flight flight) {
        RigidBodyHandle handle = RigidBodyHandle.of(flight.deck.ship());
        Vector3d now = handle.getLinearVelocity(new Vector3d());
        handle.addLinearAndAngularVelocity(new Vector3d(-0.8 * now.x, -now.y, -0.8 * now.z), new Vector3d());
    }

    /** A test player 40 blocks off {@code flight}'s deck, riding nothing, written down as back from a logout aboard it and armed. */
    private static ServerPlayer armedGuest(GameTestHelper helper, Flight flight) {
        Vec3 at = middle(flight.deck);
        ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, at.x + 40.5, at.y, at.z + 0.5);
        CrewAway.write(flight.space.getServer(), guest.getUUID(), CrewAway.Aboard.at(flight.space.dimension(), flight.deck.ship().getUniqueId(), Optional.empty(), 0));
        CrewAway.arm(guest);
        TestPlayers.acceptTeleports(guest);
        helper.assertTrue(CrewAway.armed(guest.getUUID()), "the guest is not armed");
        return guest;
    }

    /**
     * A deck whose path crossed its black hole's edge while it was away is taken by it as it wakes, as a live crossing takes one, and a
     * guest back and armed for it (a pilot whose seat went with the unload), though far from it, goes with it (the edge PR).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aDeckWhosePathCrossedTheEdgeIsTakenWithItsArmedGuest(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-1, 0, -1).normalize(), 10);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        // What lay near the deck as it was woken (the plan runs inside wokeAfter), for a failure that reads TOUCHING.
        String[] near = {""};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    slowToAFall(flight);
                    guest[0] = armedGuest(helper, flight);
                    near[0] = nearby(space, flight.deck);
                    wake(helper, flight, 24_000, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(flight.deck.ship().isRemoved(),
                        "the deck was not taken: " + ShipCatchUp.last(space, flight.deck.ship().getUniqueId())))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).orElse(null);
                        helper.assertTrue(outcome != null && outcome.moved().equals(Optional.of(OrbitPath.Fate.LOST)),
                                "the deck's catch-up: " + outcome + near[0]);
                        DamageSource last = guest[0].getLastDamageSource();
                        helper.assertTrue(guest[0].isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                "the armed guest was not taken with it: " + (last == null ? "no damage" : last.getMsgId()));
                        helper.assertTrue(CrewAway.of(server, guest[0].getUUID()).isEmpty() && !CrewAway.armed(guest[0].getUUID()),
                                "the guest's line outlived the take: " + CrewAway.of(server, guest[0].getUUID()));
                    } finally {
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(server, guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /** A deck whose path crossed the edge, which an addon spares from it as it may a live crossing, stays where it woke, for SPARED. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = ON)
    public static void aDeckAnAddonSparesFromTheEdgeStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(1, 0, -2).normalize(), 10);
        ServerLevel space = flight.space;
        Vec3[] woke = new Vec3[1];
        String[] near = {""};
        var aboard = new CCPeripheralGameTests.TestComputer("top");
        BlockPos[] helm = new BlockPos[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    helm[0] = helmOn(space, flight.deck, 1, 1);
                    ListeningComputers.listen(space, helm[0], aboard);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    flight.deck.ship().setName(TestEventListeners.SPARED_SHIP + "_catch_up");
                    slowToAFall(flight);
                    woke[0] = middle(flight.deck);
                    near[0] = nearby(space, flight.deck);
                    wake(helper, flight, 24_000, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never planned"))
                // The computers are told, if they are, in a task after the catch-up's step.
                .thenIdle(3)
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    helper.assertTrue(caughtUpHeard(aboard).isEmpty() && !ListeningComputers.holds(space, helm[0], CCEventBridge.SHIP_CAUGHT_UP),
                            "a deck spared where it woke was told it caught up: " + CCPeripheralGameTests.describe(aboard));
                    ListeningComputers.stop(space, helm[0], aboard);
                    helper.assertTrue(outcome.moved().isEmpty() && outcome.stayed().equals(Optional.of(ShipCatchUpRules.Reason.SPARED)),
                            "the spared deck's catch-up: " + outcome + near[0]);
                    helper.assertTrue(!flight.deck.ship().isRemoved() && middle(flight.deck).distanceTo(woke[0]) < 5,
                            "the spared deck is not where it woke: " + middle(flight.deck) + " against " + woke[0]);
                    flight.end();
                })
                .thenSucceed();
    }

    /**
     * A guest back and armed for a deck that has woken and waits to be caught up (its landing half a lap on, not loaded yet) stays armed
     * while it waits, since its catch-up may still cross the edge with it; once it is caught up and loaded, the arm ends as before.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aGuestStaysArmedWhileTheirVesselWaitsToCatchUp(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-1, 0, -2).normalize(), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        double r = 12 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                // The speed withCircle gives it is Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> {
                    guest[0] = armedGuest(helper, flight);
                    wake(helper, flight, halfLap, false, true);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    UUID id = flight.deck.ship().getUniqueId();
                    helper.assertTrue(ShipCatchUp.isBehind(space, id), "the deck was caught up at once: the wait this test reads never came, "
                            + ShipCatchUp.last(space, id));
                    helper.assertTrue(CrewAway.armed(guest[0].getUUID()), "the guest was disarmed while their vessel waited to catch up");
                })
                .thenWaitUntil(() -> helper.assertTrue(!ShipCatchUp.isBehind(space, flight.deck.ship().getUniqueId()), "the deck is still behind"))
                .thenWaitUntil(() -> helper.assertTrue(!CrewAway.armed(guest[0].getUUID()) && CrewAway.of(server, guest[0].getUUID()).isEmpty(),
                        "the guest is still armed with their vessel caught up and loaded"))
                .thenExecute(() -> {
                    TestPlayers.remove(guest[0]);
                    flight.end();
                })
                .thenSucceed();
    }

    /**
     * An armed guest whose client has not confirmed where it is yet (one still loading the world after their login) holds their vessel's
     * catch-up until it does: carried then, their client would take the carry's teleport late, the server would send it again 20 ticks on as
     * an absolute teleport, and that zeroes the kick taken before it; in solo 12-12b's LAN look the guest, left at rest, fell into the hole
     * (bh5-kick-resend). Once the client confirms, the catch-up carries them and sends the kick.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aCatchUpWaitsForAnArmedGuestsClientToConfirmWhereItIs(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(0, 0, 1), 14);
        ServerLevel space = flight.space;
        ServerPlayer[] guest = new ServerPlayer[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        Vec3[] offset = new Vec3[1];
        double[] flown = new double[1];
        Vec3[] woke = new Vec3[1];
        double r = 14 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                // The speed withCircle gives it is Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> {
                    guest[0] = armedGuest(helper, flight);
                    // A teleport the client has not confirmed: as the login's is, while the client loads the world.
                    ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) guest[0].connection)
                            .void_reclaimer$setAwaitingPosition(guest[0].position());
                    kicks[0] = TestPlayers.record(guest[0], AddSpeedPayload.TYPE);
                    woke[0] = middle(flight.deck);
                    offset[0] = guest[0].position().subtract(woke[0]);
                    wake(helper, flight, halfLap, false, true);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    UUID id = flight.deck.ship().getUniqueId();
                    helper.assertTrue(ShipCatchUp.last(space, id).isEmpty() && ShipCatchUp.isBehind(space, id),
                            "the deck was caught up while its armed guest's client had not confirmed where it is: " + ShipCatchUp.last(space, id));
                    helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 0, "the guest's client was sent a kick before it confirmed where it is");
                    flown[0] = middle(flight.deck).distanceTo(woke[0]);
                    TestPlayers.acceptTeleports(guest[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up once its guest's client confirmed"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1, "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one");
                        // The guest, at rest while the deck flew on through the wait, keeps their place to it as it woke (rejoin-dampener-frame).
                        helper.assertTrue(flown[0] > 3, String.format(Locale.ROOT, "the deck flew only %.1f blocks while it waited, too little to tell", flown[0]));
                        Vec3 off = guest[0].position().subtract(middle(flight.deck));
                        helper.assertTrue(off.distanceTo(offset[0]) < 1.5, String.format(Locale.ROOT,
                                "the guest is %.1f blocks from their place to the deck as it woke (it flew %.1f blocks while it waited)",
                                off.distanceTo(offset[0]), flown[0]));
                    } finally {
                        TestPlayers.stopRecording(guest[0]);
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(space.getServer(), guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * A deck that spins through its catch-up's wait for its armed guest's client sets the guest down at their place in its own coordinates,
     * turned with it, not at their offset in the world's as it woke, which the turn would put elsewhere on it, perhaps inside its blocks
     * (carried-frame-turn: at 0.25 rad/s over the 30-tick wait, a guest 40 blocks out would be 15 blocks off). Their place is read in the
     * hull's frame as it is when checked, so the tick or two it spins after the move, the guest left at rest, counts within the bound.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void anArmedGuestOfADeckThatSpunWhileItWaitedKeepsTheirPlaceInItsFrame(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-3, 0, -1).normalize(), 16);
        ServerLevel space = flight.space;
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3[] local = new Vec3[1];
        Quaterniond[] wokeTurn = new Quaterniond[1];
        double r = 16 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        double spin = 0.25;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> RigidBodyHandle.of(flight.deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, spin, 0)))
                // The speeds are Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> {
                    guest[0] = armedGuest(helper, flight);
                    // A teleport the client has not confirmed: as the login's is, while the client loads the world.
                    ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) guest[0].connection)
                            .void_reclaimer$setAwaitingPosition(guest[0].position());
                    wokeTurn[0] = new Quaterniond(flight.deck.ship().logicalPose().orientation());
                    local[0] = inFrame(flight.deck, guest[0].position());
                    wake(helper, flight, halfLap, false, true);
                })
                .thenIdle(30)
                .thenExecute(() -> TestPlayers.acceptTeleports(guest[0]))
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up once its guest's client confirmed"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        Quaterniond now = new Quaterniond(flight.deck.ship().logicalPose().orientation());
                        double turned = wokeTurn[0].difference(now, new Quaterniond()).angle();
                        turned = Math.min(turned, 2 * Math.PI - turned);
                        helper.assertTrue(turned > 0.2, String.format(Locale.ROOT, "the deck turned only %.2f rad while it waited, too little to tell", turned));
                        Vec3 place = inFrame(flight.deck, guest[0].position());
                        helper.assertTrue(place.distanceTo(local[0]) < 1.5, String.format(Locale.ROOT,
                                "the guest is %.1f blocks from their place in the deck's frame (it turned %.2f rad while it waited, %.1f blocks at their %.0f)",
                                place.distanceTo(local[0]), turned, turned * local[0].length(), local[0].length()));
                    } finally {
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(space.getServer(), guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * A carried guest whose client never confirms the carry's teleport is sent it again by vanilla 20 ticks on, as an absolute teleport to
     * the place the server waits for; that place follows the hull, so the resend lands on the guest's place on it, not where the hull was at
     * the carry (rejoin-resend-place: in rejoin-drift-cause's run 4 the resend set the guest about 15 blocks behind it). Test players confirm
     * nothing unless a test clears the wait, so the resend comes as it would to a slow client.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aResendOfACarriedGuestsTeleportLandsOnTheirPlaceOnTheHull(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(0, -1, 1).normalize(), 14);
        ServerLevel space = flight.space;
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3[] local = new Vec3[1];
        List<?>[] sent = new List<?>[1];
        long[] carriedAt = new long[1];
        int[] sentByCarry = new int[1];
        ClientboundPlayerPositionPacket[] resend = new ClientboundPlayerPositionPacket[1];
        long[] resentAt = new long[1];
        double r = 14 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                // The speed withCircle gives it is Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> {
                    guest[0] = armedGuest(helper, flight);
                    local[0] = inFrame(flight.deck, guest[0].position());
                    sent[0] = TestPlayers.recordPackets(guest[0], ClientboundPlayerPositionPacket.class);
                    wake(helper, flight, halfLap, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get().moved().isPresent(),
                            "the deck stayed: " + ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get().why());
                    helper.assertTrue(TestPlayers.pulledBack(guest[0]), "the carry left the server waiting for no confirmation: nothing to resend");
                    carriedAt[0] = space.getGameTime();
                    sentByCarry[0] = sent[0].size();
                })
                // The guest's client never confirms, though it sends its moves, from its place on the hull: vanilla answers the first
                // move 21 of its connection's ticks after the carry by sending the teleport again, absolute. The server does not tick a
                // test player's connection, so the test does, at the tick's end as the server would.
                .thenWaitUntil(() -> {
                    if (resend[0] == null) {
                        guest[0].connection.tick();
                        com.voidreclaimer.api.ship.ShipSample now = com.voidreclaimer.ship.motion.ShipHistory.latest(flight.deck.ship());
                        Vec3 onHull = com.voidreclaimer.ship.motion.ShipKinematics.atHull(local[0], now.position(), now.orientation());
                        guest[0].connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
                                onHull.x, onHull.y, onHull.z, false));
                        for (Object packet : sent[0].subList(sentByCarry[0], sent[0].size())) {
                            if (resend[0] == null && packet instanceof ClientboundPlayerPositionPacket position && position.getRelativeArguments().isEmpty()) {
                                resend[0] = position;
                                resentAt[0] = space.getGameTime();
                            }
                        }
                    }
                    helper.assertTrue(resend[0] != null, "the carry's teleport was never sent again (" + (sent[0].size() - sentByCarry[0])
                            + " position packets since the carry, " + sentByCarry[0] + " before; the server "
                            + (TestPlayers.pulledBack(guest[0]) ? "still waits" : "waits no more") + ")");
                })
                .thenExecute(() -> {
                    try {
                        UUID id = flight.deck.ship().getUniqueId();
                        Vec3 at = new Vec3(resend[0].getX(), resend[0].getY(), resend[0].getZ());
                        // The hull's pose the resend was made from: this tick's, or one or two before at most.
                        double off = Double.MAX_VALUE;
                        for (int ago = 0; ago <= 2; ago++) {
                            com.voidreclaimer.api.ship.ShipSample then = com.voidreclaimer.ship.motion.ShipHistory.ago(space, id, ago);
                            off = Math.min(off, at.distanceTo(com.voidreclaimer.ship.motion.ShipKinematics.atHull(local[0], then.position(), then.orientation())));
                        }
                        double flown = com.voidreclaimer.ship.motion.ShipHistory.ago(space, id, (int) (resentAt[0] - carriedAt[0])).position()
                                .distanceTo(com.voidreclaimer.ship.motion.ShipHistory.latest(flight.deck.ship()).position());
                        helper.assertTrue(flown > 4, String.format(Locale.ROOT, "the deck flew only %.1f blocks from the carry to the resend, too little to tell", flown));
                        helper.assertTrue(off < 1.5, String.format(Locale.ROOT,
                                "the resend of the carry's teleport set the guest %.1f blocks from their place on the hull (it flew %.1f blocks since the carry)",
                                off, flown));
                    } finally {
                        TestPlayers.stopRecording(guest[0]);
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(space.getServer(), guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * A vessel a catch-up has behind does not jump while it waits for its armed guest's client: a start then (here a computer's, which asks
     * the same rules as a pilot's) is refused as catching up and spools nothing, and the list's look says the same, so the guest stays armed
     * and is carried with the catch-up as it ends. A jump in the wait would have carried them past a hold's most move, which disarms them,
     * and the catch-up would then have moved the deck without them (catch-up-jump-leaves-guest; the owner's "Build it" on
     * n1212c-idea-jumps-wait-while-behind). Once caught up, catching up no longer refuses it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aVesselBehindDoesNotJumpAndItsArmedGuestIsCaughtUpWithIt(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(3, 0, -1).normalize(), 15, false,
                (level, top) -> level.setBlock(top.offset(-2, 0, -2), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3));
        ServerLevel space = flight.space;
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] target = new Vec3[1];
        double r = 15 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                // The speed withCircle gives it is Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> {
                    JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, flight.deck), Config.JUMP_BUFFER.get());
                    guest[0] = armedGuest(helper, flight);
                    // A teleport the client has not confirmed: as the login's is, while the client loads the world.
                    ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) guest[0].connection)
                            .void_reclaimer$setAwaitingPosition(guest[0].position());
                    Vec3 woke = middle(flight.deck);
                    offset[0] = guest[0].position().subtract(woke);
                    target[0] = woke.add(0, 0, 300);
                    wake(helper, flight, halfLap, false, true);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    ServerSubLevel ship = flight.deck.ship();
                    UUID id = ship.getUniqueId();
                    helper.assertTrue(ShipCatchUp.isBehind(space, id), "the deck was caught up at once: the wait this test reads never came, "
                            + ShipCatchUp.last(space, id));
                    JumpRefusal refused = Jumps.start(space, ship, space.dimension(), target[0], "Away", null);
                    helper.assertTrue(refused == JumpRefusal.CATCHING_UP, "a jump of a deck still behind was not refused as catching up: " + refused);
                    helper.assertTrue(Jumps.spooling(id) == null, "a deck still behind spools a jump");
                    JumpRefusal looked = Jumps.lookAt(space, ship).refusal(space.dimension(), target[0]);
                    helper.assertTrue(looked == JumpRefusal.CATCHING_UP, "the jump list's look at a deck still behind says " + looked + ", not catching up");
                    helper.assertTrue(CrewAway.armed(guest[0].getUUID()), "the guest was disarmed while their vessel waited to catch up");
                    TestPlayers.acceptTeleports(guest[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up once its guest's client confirmed"))
                .thenExecute(() -> {
                    try {
                        ServerSubLevel ship = flight.deck.ship();
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, ship.getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        Vec3 off = guest[0].position().subtract(middle(flight.deck));
                        helper.assertTrue(off.distanceTo(offset[0]) < 1.5, String.format(Locale.ROOT,
                                "the guest is %.1f blocks from their place to the deck as it woke: they were left behind", off.distanceTo(offset[0])));
                        JumpRefusal looked = Jumps.lookAt(space, ship).refusal(space.dimension(), target[0]);
                        helper.assertTrue(looked != JumpRefusal.CATCHING_UP, "a deck caught up still reads as catching up");
                    } finally {
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(space.getServer(), guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /** Where {@code at}, a place in the world, is in {@code deck}'s own frame: its offset from the middle, turned back by the deck's turn. */
    private static Vec3 inFrame(HeldDecks.Deck deck, Vec3 at) {
        Vec3 off = at.subtract(middle(deck));
        Vector3d local = deck.ship().logicalPose().orientation().transformInverse(new Vector3d(off.x, off.y, off.z), new Vector3d());
        return new Vec3(local.x, local.y, local.z);
    }

    /**
     * A guest who logs back in after their vessel has woken, while it waits to be caught up (loaded, still behind), is armed for it, as one
     * armed before the wake stays armed ({@link #aGuestStaysArmedWhileTheirVesselWaitsToCatchUp}). Their login ended their line as soon as
     * the vessel was loaded, so its catch-up a tick or two later left them where they came back: in solo 12-12b's catch-up look a guest who
     * logged out flying just over a deck orbiting a black hole came back at rest, the deck caught up elsewhere, and fell in
     * (crew-login-behind). The login is the real one ({@code PlayerLoggedInEvent}), the line as a logout aboard writes it. The catch-up
     * then sends the guest, back at rest, the hull's speed after it, not its change of speed, which a client at rest would take as its whole
     * speed: after this half lap that is twice the deck's speed, the wrong way round (bh5-rejoin-kick).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aGuestWhoLogsInWhileTheirVesselWaitsToCatchUpIsArmed(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(1, 0, 0), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        double r = 12 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                // The speed withCircle gives it is Sable's only after a step: woken at once, it would be planned from rest, a fall.
                .thenIdle(5)
                .thenExecute(() -> wake(helper, flight, halfLap, false, true))
                .thenIdle(1)
                .thenExecute(() -> {
                    UUID id = flight.deck.ship().getUniqueId();
                    try {
                        helper.assertTrue(ShipCatchUp.isBehind(space, id), "the deck was caught up at once: the wait this test reads never came, "
                                + ShipCatchUp.last(space, id));
                        Vec3 at = middle(flight.deck);
                        guest[0] = TestPlayers.survivalInDeepSpace(helper, at.x + 40.5, at.y, at.z + 0.5);
                        CrewAway.write(server, guest[0].getUUID(), CrewAway.Aboard.at(space.dimension(), id, Optional.empty(), 0));
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                                new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(guest[0]));
                        // Its client is through loading: the catch-up waits for no confirmation (bh5-kick-resend).
                        TestPlayers.acceptTeleports(guest[0]);
                        helper.assertTrue(CrewAway.of(server, guest[0].getUUID()).isPresent(),
                                "the guest's line ended at their login with their vessel loaded but still behind, before its catch-up");
                        helper.assertTrue(CrewAway.armed(guest[0].getUUID()), "the guest was not armed at their login while their vessel waits to catch up");
                        kicks[0] = TestPlayers.record(guest[0], AddSpeedPayload.TYPE);
                    } catch (RuntimeException | AssertionError failed) {
                        end(server, guest[0], flight);
                        throw failed;
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1, "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one");
                        // A block a tick: the deck's speed after the catch-up, all of it, as the guest's client holds none of it.
                        Vec3 hull = speed(flight.deck).scale(1 / 20.0);
                        Vec3 kick = kicks[0].all(AddSpeedPayload.class).get(0).speed();
                        helper.assertTrue(kick.distanceTo(hull) < 0.1 * hull.length() + 0.005, String.format(Locale.ROOT,
                                "the guest's client, back at rest, was sent %s blocks a tick to add, not the deck's speed %s", kick, hull));
                    } finally {
                        end(server, guest[0], flight);
                    }
                })
                .thenSucceed();
    }

    /**
     * A guest flying in a deck's frame just off it as they log out (a guest hovering on an orbit deck with thrusters on, whom its Gravity
     * Generator's field let go) is written down aboard it, and at the rejoin, through the real save, is armed and carried with it at its
     * catch-up, keeping their place to it and its frame (carry-hovering-guest, known issue rejoin-hovering-guest-left). One in the same
     * frame 10 blocks off, past {@code CrewAway.HOVER_MARGIN}, and one just off it who was never on it (no frame), are not written down.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = GUEST)
    public static void aGuestHoveringInADecksFrameAtLogoutIsCarriedAtTheRejoinAndOneFurtherOffIsNot(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(3, 0, 2).normalize(), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        // The hovering guest, the one 10 blocks off, the one never on the deck; then the hovering guest back.
        UUID[] ids = new UUID[3];
        String[] name = new String[1];
        ServerPlayer[] back = new ServerPlayer[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] left = new Vec3[1];
        Vec3[] woke = new Vec3[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        double r = 12 * flight.hole.edge();
        long halfLap = Math.round(Math.PI * r / OrbitMath.circularSpeed(flight.hole.strength(), r) * 20);
        Runnable end = () -> {
            if (back[0] != null) {
                TestPlayers.stopRecording(back[0]);
                TestPlayers.remove(back[0]);
            }
            for (UUID id : ids) {
                if (id != null) {
                    ServerPlayer online = server.getPlayerList().getPlayer(id);
                    if (online != null) {
                        TestPlayers.remove(online);
                    }
                    CrewAway.take(server, id);
                }
            }
            flight.end();
        };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        UUID deck = flight.deck.ship().getUniqueId();
                        double[] above = {2.0, 10.0, 2.0};
                        ServerPlayer[] guest = new ServerPlayer[3];
                        for (int i = 0; i < 3; i++) {
                            Vec3 stand = flight.deck.world(flight.deck.local(i == 2 ? 1.0 : -1.0, 0.2, i == 2 ? -1.0 : 1.0));
                            guest[i] = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y, stand.z);
                            ids[i] = guest[i].getUUID();
                            if (i < 2) {
                                // On the deck, then let go and flying above it: the deck is the ship they were last on, their frame.
                                Holds.hold(guest[i], flight.deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                                com.voidreclaimer.flight.ShipFrame.tick(guest[i]);
                                Holds.release(guest[i]);
                            }
                            Vec3 fly = flight.deck.world(flight.deck.local(i == 2 ? 1.0 : -1.0, above[i], i == 2 ? -1.0 : 1.0));
                            guest[i].teleportTo(fly.x, fly.y, fly.z);
                            guest[i].setDeltaMovement(Vec3.ZERO);
                            com.voidreclaimer.flight.ShipFrame.tick(guest[i]);
                            helper.assertTrue(BlackHoleShips.vesselOf(guest[i]) == null,
                                    "guest " + i + " is aboard the deck by the old rule, so this test reads no hovering body");
                            helper.assertTrue((com.voidreclaimer.flight.ShipFrame.ship(guest[i]) == flight.deck.ship()) == (i < 2),
                                    "guest " + i + " flies in the wrong frame: " + com.voidreclaimer.flight.ShipFrame.readout(guest[i]));
                        }
                        name[0] = guest[0].getGameProfile().getName();
                        woke[0] = middle(flight.deck);
                        left[0] = guest[0].position();
                        offset[0] = left[0].subtract(woke[0]);
                        // debug ledger crew_away why says the same before the logout (debug-away-why).
                        String[] said = {CrewAway.logoutNow(guest[0]).get(0), CrewAway.logoutNow(guest[1]).get(0), CrewAway.logoutNow(guest[2]).get(0)};
                        helper.assertTrue(said[0].contains("writes them down aboard") && said[0].contains("hovering"),
                                "debug ledger crew_away why did not say the hovering guest would be written down: " + said[0]);
                        helper.assertTrue(said[1].contains("past the margin"), "debug ledger crew_away why did not say the guest 10 blocks off is past the margin: " + said[1]);
                        helper.assertTrue(said[2].contains("no ship's frame"), "debug ledger crew_away why did not say the guest never on it flies in no frame: " + said[2]);
                        for (ServerPlayer one : guest) {
                            TestPlayers.remove(one);
                        }
                        Optional<CrewAway.Aboard> line = CrewAway.of(server, ids[0]);
                        helper.assertTrue(line.isPresent() && line.get().vessel().equals(deck),
                                "the guest hovering 2 blocks above the deck in its frame was not written down aboard it at logout: " + line);
                        helper.assertTrue(CrewAway.of(server, ids[1]).isEmpty(),
                                "the guest 10 blocks above the deck in its frame was written down aboard it: " + CrewAway.of(server, ids[1]));
                        helper.assertTrue(CrewAway.of(server, ids[2]).isEmpty(),
                                "the guest just above the deck who was never on it was written down aboard it: " + CrewAway.of(server, ids[2]));
                        wake(helper, flight, halfLap, false, true);
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    UUID deck = flight.deck.ship().getUniqueId();
                    try {
                        helper.assertTrue(ShipCatchUp.isBehind(space, deck), "the deck was caught up at once: the wait this test reads never came, "
                                + ShipCatchUp.last(space, deck));
                        back[0] = TestPlayers.joinAs(helper, ids[0], name[0]);
                        TestPlayers.acceptTeleports(back[0]);
                        helper.assertTrue(back[0].level() == space && back[0].position().distanceTo(left[0]) < 0.5,
                                "the guest did not come back where they logged out: " + back[0].position() + ", left at " + left[0]);
                        helper.assertTrue(CrewAway.armed(ids[0]), "the hovering guest was not armed at their login while their deck waits to catch up");
                        kicks[0] = TestPlayers.record(back[0], AddSpeedPayload.TYPE);
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        Vec3 now = middle(flight.deck);
                        double moved = now.distanceTo(woke[0]);
                        helper.assertTrue(moved > 4, "the deck moved only " + moved + " blocks");
                        Vec3 off = back[0].position().subtract(now);
                        helper.assertTrue(off.distanceTo(offset[0]) < 1.5, String.format(Locale.ROOT,
                                "the hovering guest is %.2f blocks from where they flew to the deck as it woke, which moved %.1f blocks",
                                off.distanceTo(offset[0]), moved));
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1, "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one");
                        helper.assertTrue(flight.deck.ship().getUniqueId().equals(com.voidreclaimer.flight.ShipFrame.carried(back[0])),
                                "the carried guest does not keep the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(back[0]));
                    } finally {
                        end.run();
                    }
                })
                .thenSucceed();
    }

    /**
     * A guest hovering in a deck's frame whose client reports its place on the hull each tick, then goes quiet some ticks before the logout
     * reaches the server, as a closing client does, is still written down aboard the deck, at the place their client last reported, though
     * the deck has flown on past {@code CrewAway.HOVER_MARGIN} from where the server last had them (rejoin-disarm: in its dedicated-server
     * look the server had the guest 8.2 blocks off a deck going 15.7 b/s at the logout, wrote them down aboard nothing, and they fell into
     * the black hole after the rejoin).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = REJOIN)
    public static void aHoveringGuestWhoseClientWentQuietBeforeTheLogoutIsWrittenDownAboard(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(3, 0, -2).normalize(), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3 local = new Vec3(-1.0, 2.0, 1.0);
        int[] reports = {0};
        Runnable end = () -> {
            if (guest[0] != null) {
                UUID id = guest[0].getUUID();
                if (server.getPlayerList().getPlayer(id) != null) {
                    TestPlayers.remove(guest[0]);
                }
                CrewAway.take(server, id);
            }
            flight.end();
        };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        Vec3 stand = flight.deck.world(flight.deck.local(local.x, 0.2, local.z));
                        guest[0] = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y, stand.z);
                        // On the deck, then let go and flying 2 blocks above it: the deck is the ship they were last on, their frame.
                        Holds.hold(guest[0], flight.deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        Holds.release(guest[0]);
                        Vec3 fly = flight.deck.world(flight.deck.local(local.x, local.y, local.z));
                        guest[0].teleportTo(fly.x, fly.y, fly.z);
                        guest[0].setDeltaMovement(Vec3.ZERO);
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        TestPlayers.acceptTeleports(guest[0]);
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                // Their client flies with the deck, reporting its place on it each tick, as one does with the dampener on.
                .thenWaitUntil(() -> {
                    Vec3 on = flight.deck.world(flight.deck.local(local.x, local.y, local.z));
                    guest[0].connection.tick();
                    guest[0].connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(on.x, on.y, on.z, false));
                    reports[0]++;
                    helper.assertTrue(reports[0] >= 6, "the guest's client has reported " + reports[0] + " moves");
                })
                // Then it goes quiet, as a closing client does, while the deck flies on past the margin from where the server has them.
                .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.ship.Aboard.distance(flight.deck.ship().boundingBox(), guest[0].position())
                        > 4.0, "the deck has not flown past the margin from the quiet guest yet"))
                .thenExecute(() -> {
                    try {
                        UUID deck = flight.deck.ship().getUniqueId();
                        UUID id = guest[0].getUUID();
                        String said = CrewAway.logoutNow(guest[0]).get(0);
                        double off = com.voidreclaimer.ship.Aboard.distance(flight.deck.ship().boundingBox(), guest[0].position());
                        TestPlayers.remove(guest[0]);
                        Optional<CrewAway.Aboard> line = CrewAway.of(server, id);
                        helper.assertTrue(line.isPresent() && line.get().vessel().equals(deck), String.format(Locale.ROOT,
                                "the guest, hovering on the deck as their client last reported and %.1f blocks off it where the server last had them,"
                                        + " was not written down aboard it at logout: %s (%s)", off, line, said));
                        Vec3 plot = line.get().place().map(place -> place.plot()).orElse(null);
                        Vec3 want = flight.deck.local(local.x, local.y, local.z);
                        helper.assertTrue(plot != null && plot.distanceTo(want) < 0.5,
                                "the guest's place on the deck is " + plot + ", not where their client last reported it, " + want);
                    } finally {
                        end.run();
                    }
                })
                .thenSucceed();
    }

    /**
     * A guest hovering in a deck's frame whose client reports its place on the hull each tick, then goes quiet while the deck flies on until
     * the server drops the guest's frame (past {@code flight.shipFrameRange}, lowered here to 3.5 blocks so a short flight does it, as 48 do
     * in about 3 seconds at 15.7 b/s), as a dropped connection or a hung client leaves them, is still written down aboard the deck at the
     * place their client last reported (rejoin-quiet-frame, known issue rejoin-quiet-past-frame-range).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = REJOIN)
    public static void aHoveringGuestWhoseFrameTheServerDroppedWhileQuietIsWrittenDownAboard(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-3, 0, 2).normalize(), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3 local = new Vec3(-1.0, 2.0, 1.0);
        int[] reports = {0};
        Runnable end = () -> {
            Config.SHIP_FRAME_RANGE.set(Config.SHIP_FRAME_RANGE.getDefault());
            if (guest[0] != null) {
                UUID id = guest[0].getUUID();
                if (server.getPlayerList().getPlayer(id) != null) {
                    TestPlayers.remove(guest[0]);
                }
                CrewAway.take(server, id);
            }
            flight.end();
        };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        Vec3 stand = flight.deck.world(flight.deck.local(local.x, 0.2, local.z));
                        guest[0] = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y, stand.z);
                        Holds.hold(guest[0], flight.deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        Holds.release(guest[0]);
                        Vec3 fly = flight.deck.world(flight.deck.local(local.x, local.y, local.z));
                        guest[0].teleportTo(fly.x, fly.y, fly.z);
                        guest[0].setDeltaMovement(Vec3.ZERO);
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        TestPlayers.acceptTeleports(guest[0]);
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenWaitUntil(() -> {
                    Vec3 on = flight.deck.world(flight.deck.local(local.x, local.y, local.z));
                    guest[0].connection.tick();
                    guest[0].connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(on.x, on.y, on.z, false));
                    reports[0]++;
                    helper.assertTrue(reports[0] >= 6, "the guest's client has reported " + reports[0] + " moves");
                })
                .thenExecute(() -> Config.SHIP_FRAME_RANGE.set(3.5))
                // Quiet now, while the deck flies on until the server drops the guest's frame.
                .thenWaitUntil(() -> {
                    com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                    helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(guest[0]) == null,
                            "the server still has the quiet guest in the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(guest[0]));
                })
                .thenExecute(() -> {
                    try {
                        UUID deck = flight.deck.ship().getUniqueId();
                        UUID id = guest[0].getUUID();
                        String said = CrewAway.logoutNow(guest[0]).get(0);
                        double off = com.voidreclaimer.ship.Aboard.distance(flight.deck.ship().boundingBox(), guest[0].position());
                        TestPlayers.remove(guest[0]);
                        Optional<CrewAway.Aboard> line = CrewAway.of(server, id);
                        helper.assertTrue(line.isPresent() && line.get().vessel().equals(deck), String.format(Locale.ROOT,
                                "the guest, hovering on the deck as their client last reported and %.1f blocks off it with no frame on the server,"
                                        + " was not written down aboard it at logout: %s (%s)", off, line, said));
                        Vec3 plot = line.get().place().map(place -> place.plot()).orElse(null);
                        Vec3 want = flight.deck.local(local.x, local.y, local.z);
                        helper.assertTrue(plot != null && plot.distanceTo(want) < 0.5,
                                "the guest's place on the deck is " + plot + ", not where their client last reported it, " + want);
                    } finally {
                        end.run();
                    }
                })
                .thenSucceed();
    }

    /**
     * A guest hovering in a deck's frame as they log out, whose deck then unloads for real (its chunks let go of, as on a server with nobody
     * else near), and who logs back in before it loads again, is armed by the login, stays armed through the deck's load and wake, and is
     * carried by its catch-up to their place on it as they logged out, though it flew on a second before it unloaded (rejoin-disarm, known
     * issue rejoin-carried-drift-out). Nothing here arms them by hand: the login, the load, the wake and the catch-up are the game's own. In the dedicated-server looks of rejoin-holdack such a guest came back uncarried, their
     * line gone, and fell into the black hole 3.5 to 5.5 s on.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = REJOIN)
    public static void aGuestBackBeforeTheirUnloadedDeckLoadsStaysArmedForItsCatchUp(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-2, 0, -3).normalize(), 12);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        UUID[] id = new UUID[1];
        UUID[] deck = new UUID[1];
        String name = "vr_test_rejoin_disarm";
        ServerPlayer[] back = new ServerPlayer[1];
        // The guest's place on the deck as they logged out, in its own coordinates, from their line.
        Vec3[] plot = new Vec3[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        // From the login to the catch-up, each tick: the first tick the guest was armed no more, with what the vessel was then.
        boolean[] watching = {false};
        String[] disarmed = {null};
        helper.onEachTick(() -> {
            if (!watching[0] || disarmed[0] != null || id[0] == null) {
                return;
            }
            if (ShipCatchUp.last(space, deck[0]).isPresent()) {
                watching[0] = false;
                return;
            }
            if (!CrewAway.armed(id[0])) {
                boolean loaded = Holds.ship(space, deck[0]) != null;
                disarmed[0] = "in game tick " + space.getGameTime() + ", the deck " + (loaded ? "loaded" : "not loaded") + ", behind "
                        + ShipCatchUp.isBehind(space, deck[0]) + ", waking " + com.voidreclaimer.ship.motion.ShipResume.waking(space, deck[0])
                        + ", the guest aboard " + (back[0] == null ? null : BlackHoleShips.vesselOf(back[0])) + ", the line " + CrewAway.of(server, id[0]);
            }
        });
        Runnable end = () -> {
            watching[0] = false;
            if (back[0] != null) {
                TestPlayers.stopRecording(back[0]);
                TestPlayers.remove(back[0]);
            }
            if (id[0] != null) {
                ServerPlayer online = server.getPlayerList().getPlayer(id[0]);
                if (online != null) {
                    TestPlayers.remove(online);
                }
                CrewAway.take(server, id[0]);
            }
            flight.end();
        };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        deck[0] = flight.deck.ship().getUniqueId();
                        Vec3 stand = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                        ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y, stand.z);
                        id[0] = guest.getUUID();
                        // On the deck, then let go and flying 2 blocks above it: the deck is the ship they were last on, their frame.
                        Holds.hold(guest, flight.deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                        com.voidreclaimer.flight.ShipFrame.tick(guest);
                        Holds.release(guest);
                        Vec3 fly = flight.deck.world(flight.deck.local(-1.0, 2.0, 1.0));
                        guest.teleportTo(fly.x, fly.y, fly.z);
                        guest.setDeltaMovement(Vec3.ZERO);
                        com.voidreclaimer.flight.ShipFrame.tick(guest);
                        TestPlayers.remove(guest);
                        helper.assertTrue(CrewAway.of(server, id[0]).map(CrewAway.Aboard::vessel).equals(Optional.of(deck[0])),
                                "the hovering guest was not written down aboard the deck at logout: " + CrewAway.of(server, id[0]));
                        plot[0] = CrewAway.of(server, id[0]).flatMap(CrewAway.Aboard::place).map(place -> place.plot()).orElse(null);
                        helper.assertTrue(plot[0] != null, "the hovering guest's line holds no place on the deck");
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                // The deck flies on a second after the logout before it unloads, as on a server whose chunks go a while after the last player.
                .thenIdle(20)
                .thenExecute(() -> {
                    WaitSpots.waitsOn(helper, space, middle(flight.deck), "the deck's unload");
                    flight.letGo();
                })
                .thenWaitUntil(() -> helper.assertTrue(Holds.ship(space, deck[0]) == null, "Sable has not unloaded the deck"))
                // Away a second, so the deck wakes behind.
                .thenIdle(20)
                .thenExecute(() -> {
                    try {
                        helper.assertTrue(Holds.ship(space, deck[0]) == null, "the deck loaded again before the login");
                        kicks[0] = TestPlayers.record(id[0], AddSpeedPayload.TYPE);
                        back[0] = TestPlayers.joinAs(helper, id[0], name);
                        TestPlayers.acceptTeleports(back[0]);
                        helper.assertTrue(CrewAway.armed(id[0]), "the guest was not armed at their login with their deck unloaded: " + CrewAway.of(server, id[0]));
                        watching[0] = true;
                        // Where Sable saved it: its chunks load again, as the guest's own would on a server.
                        var row = com.voidreclaimer.ship.motion.ShipResume.remembered(space, deck[0]);
                        helper.assertTrue(row.isPresent(), "the deck has no remembered row to wake with");
                        flight.forceAt(new Vec3(row.get().x(), row.get().y(), row.get().z()));
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenWaitUntil(() -> {
                    ServerSubLevel again = com.voidreclaimer.gametest.VesselReloads.loaded(space, deck[0]);
                    helper.assertTrue(again != null, "Sable has not loaded the deck again");
                    if (flight.paused) {
                        flight.loaded(again);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(disarmed[0] != null || ShipCatchUp.last(space, deck[0]).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        helper.assertTrue(disarmed[0] == null, "the guest was armed no more before their deck's catch-up: " + disarmed[0]);
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, deck[0]).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1,
                                "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one: the catch-up did not carry them");
                        helper.assertTrue(deck[0].equals(com.voidreclaimer.flight.ShipFrame.carried(back[0])),
                                "the carried guest does not keep the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(back[0]));
                        double off = back[0].position().distanceTo(flight.deck.world(plot[0]));
                        helper.assertTrue(off < 1.0, String.format(Locale.ROOT,
                                "the carried guest is %.1f blocks from their place on the deck as they logged out, which flew on before it unloaded", off));
                    } finally {
                        end.run();
                    }
                })
                .thenSucceed();
    }

    /**
     * A guest flying in a deck's frame just off it as they log out (hovering with thrusters on, let go by its Gravity Generator's field),
     * whose deck stays loaded and flies on, turning, while they are away (the host aboard, a lit Relay), comes back at their place on it as
     * it is posed at the login, looking the way they looked in it, with the hull's speed at that spot sent to add and its frame kept, and
     * their line ends (rejoin-hull-place, known issue rejoin-hovering-guest-left). Only once their client has confirmed where it is: a
     * client still loading confirms nothing, and the login's teleport sent again 20 ticks on would zero the speed sent (bh5-kick-resend).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = GUEST)
    public static void aGuestHoveringInALoadedDecksFrameComesBackToTheirPlaceOnIt(GameTestHelper helper) {
        hoveringGuestBack(helper, new Vec3(2, 0, 3).normalize(), 13, false);
    }

    /** The same guest, whose deck is gone by the rejoin (a disassembly), comes back where they logged out, sent no speed (rejoin-hull-place). */
    @GameTest(template = "empty", timeoutTicks = 400, batch = GUEST)
    public static void aGuestHoveringInADeckGoneByTheRejoinComesBackWhereTheyLoggedOut(GameTestHelper helper) {
        hoveringGuestBack(helper, new Vec3(-3, 0, 2).normalize(), 11, true);
    }

    /** The two tests above: a hovering guest logs out off a turning deck on its circle, which stays loaded 60 ticks, or is removed. */
    private static void hoveringGuestBack(GameTestHelper helper, Vec3 from, double out, boolean gone) {
        switchOn(24_000);
        Flight flight = withCircle(helper, from, out);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        UUID[] id = new UUID[1];
        String name = gone ? "vr_test_hull_gone" : "vr_test_hull_place";
        ServerPlayer[] back = new ServerPlayer[1];
        Vec3[] plot = new Vec3[1];
        Vec3[] lookInHull = new Vec3[1];
        Vec3[] left = new Vec3[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        Runnable end = () -> {
            if (back[0] != null) {
                TestPlayers.stopRecording(back[0]);
                TestPlayers.remove(back[0]);
            }
            if (id[0] != null) {
                CrewAway.take(server, id[0]);
            }
            flight.end();
        };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    // A slow turn about its up, so the place it is put back at turned with it.
                    RigidBodyHandle.of(flight.deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.3, 0));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        Vec3 stand = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                        ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, stand.x, stand.y, stand.z);
                        id[0] = guest.getUUID();
                        Holds.hold(guest, flight.deck.ship(), net.minecraft.core.Direction.UP, HeldDecks.PULL);
                        com.voidreclaimer.flight.ShipFrame.tick(guest);
                        Holds.release(guest);
                        Vec3 fly = flight.deck.world(flight.deck.local(-1.0, 2.0, 1.0));
                        guest.teleportTo(fly.x, fly.y, fly.z);
                        guest.setYRot(30f);
                        guest.setXRot(10f);
                        guest.setDeltaMovement(Vec3.ZERO);
                        com.voidreclaimer.flight.ShipFrame.tick(guest);
                        helper.assertTrue(BlackHoleShips.vesselOf(guest) == null && com.voidreclaimer.flight.ShipFrame.ship(guest) == flight.deck.ship(),
                                "the guest is not hovering in the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(guest));
                        var pose = flight.deck.ship().logicalPose();
                        left[0] = guest.position();
                        plot[0] = pose.transformPositionInverse(left[0]);
                        lookInHull[0] = com.voidreclaimer.ship.motion.ShipKinematics.lookInHull(guest.getLookAngle(), pose.orientation());
                        TestPlayers.remove(guest);
                        Optional<CrewAway.Aboard> line = CrewAway.of(server, id[0]);
                        helper.assertTrue(line.isPresent() && line.get().place().isPresent()
                                && line.get().place().get().plot().distanceTo(plot[0]) < 1.0E-6,
                                "the hovering guest's place in the deck was not written down with their line at logout: " + line);
                        if (gone) {
                            flight.deck.remove(space);
                        }
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    try {
                        kicks[0] = TestPlayers.record(id[0], AddSpeedPayload.TYPE);
                        back[0] = TestPlayers.joinAs(helper, id[0], name);
                        // A client still loading the world: the login's teleport is not confirmed yet.
                        ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) back[0].connection)
                                .void_reclaimer$setAwaitingPosition(back[0].position());
                        helper.assertTrue(CrewAway.of(server, id[0]).isEmpty() && !CrewAway.armed(id[0]),
                                "the guest's line did not end at the rejoin: " + CrewAway.of(server, id[0]) + ", armed " + CrewAway.armed(id[0]));
                        if (gone) {
                            helper.assertTrue(back[0].position().distanceTo(left[0]) < 0.01,
                                    "the guest whose deck is gone did not come back where they logged out: " + back[0].position() + ", left at " + left[0]);
                            helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 0, "the guest whose deck is gone was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds");
                            helper.assertFalse(com.voidreclaimer.ship.motion.RejoinPlace.waiting(id[0]),
                                    "the guest whose deck is gone waits to be put back on it");
                        }
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenIdle(gone ? 1 : 30)
                .thenExecute(() -> {
                    if (gone) {
                        return;
                    }
                    try {
                        // Past the 20 ticks after which the server sends an unconfirmed teleport again: still waiting, still where they logged out.
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 0 && com.voidreclaimer.ship.motion.RejoinPlace.waiting(id[0]),
                                "the guest was put back on the deck before their client confirmed where it is: " + kicks[0].count(AddSpeedPayload.class)
                                        + " added speeds, waiting " + com.voidreclaimer.ship.motion.RejoinPlace.waiting(id[0]));
                        helper.assertTrue(back[0].position().distanceTo(left[0]) < 0.01,
                                "the unconfirmed guest moved from where they logged out: " + back[0].position() + ", left at " + left[0]);
                        TestPlayers.acceptTeleports(back[0]);
                    } catch (RuntimeException | AssertionError failed) {
                        end.run();
                        throw failed;
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(gone || kicks[0].count(AddSpeedPayload.class) > 0, "the confirmed guest is not put back on the deck yet"))
                .thenExecute(() -> {
                    try {
                        if (gone) {
                            return;
                        }
                        var pose = flight.deck.ship().logicalPose();
                        Vec3 place = pose.transformPosition(plot[0]);
                        Vec3 hull = com.voidreclaimer.api.ship.ShipMotion.pointVelocity(space, flight.deck.ship().getUniqueId(), place).scale(1 / 20.0);
                        helper.assertTrue(place.distanceTo(left[0]) > 4, "the deck moved its guest's place only " + place.distanceTo(left[0]) + " blocks");
                        // Put at the place as posed at the put, which the deck may have carried on a tick since.
                        helper.assertTrue(back[0].position().distanceTo(place) < 1.5 * hull.length() + 0.01, String.format(Locale.ROOT,
                                "the guest is %.2f blocks from their place on the deck as it is now (%.2f a tick), %.2f from where they logged out",
                                back[0].position().distanceTo(place), hull.length(), back[0].position().distanceTo(left[0])));
                        Vec3 look = com.voidreclaimer.ship.motion.ShipKinematics.lookAtHull(lookInHull[0], pose.orientation());
                        helper.assertTrue(back[0].getLookAngle().distanceTo(look) < 0.05,
                                "the guest does not look the way they looked in the turned deck: " + back[0].getLookAngle() + ", not " + look);
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1, "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one");
                        helper.assertFalse(com.voidreclaimer.ship.motion.RejoinPlace.waiting(id[0]), "the guest put back still waits");
                        AddSpeedPayload kick = kicks[0].all(AddSpeedPayload.class).get(0);
                        helper.assertTrue(kick.speed().distanceTo(hull) < 0.1 * hull.length() + 0.005, String.format(Locale.ROOT,
                                "the guest's client was sent %s blocks a tick to add, not the deck's speed there %s", kick.speed(), hull));
                        helper.assertTrue(kick.frame().filter(frame -> frame.vessel().equals(flight.deck.ship().getUniqueId())).isPresent(),
                                "the guest's client was not told the deck's frame: " + kick.frame());
                        helper.assertTrue(flight.deck.ship().getUniqueId().equals(com.voidreclaimer.flight.ShipFrame.carried(back[0])),
                                "the guest back does not keep the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(back[0]));
                    } finally {
                        end.run();
                    }
                })
                .thenSucceed();
    }

    /** Ends {@link #aGuestWhoLogsInWhileTheirVesselWaitsToCatchUpIsArmed}: its guest, if they came, and its deck. */
    private static void end(MinecraftServer server, ServerPlayer guest, Flight flight) {
        if (guest != null) {
            TestPlayers.stopRecording(guest);
            TestPlayers.remove(guest);
            CrewAway.take(server, guest.getUUID());
        }
        flight.end();
    }

    /**
     * A guest back from a logout aboard a deck and armed for it (a pilot whose seat went with the unload), standing in its hull though
     * riding nothing and tracked to no vessel, is its crew: an ON catch-up carries them with it, where a player flying through the same
     * hull stays (n1129o-wake-armed-guest). The guest is kept armed, at rest where they stood as it woke, until the move, and keeps that place to it. Their client is sent a speed
     * once, to add to their own (n1129o-catchup-player-kick): back from a logout to a client at rest, the deck's speed after the move less
     * their own as the server sees it (bh5-rejoin-kick), a tick's gravity apart; the test asks that the deck's speed changed enough to tell.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void anArmedGuestInADecksHullIsCaughtUpWithIt(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(2, 0, 1).normalize(), 11);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] woke = new Vec3[1];
        Vec3[] before = new Vec3[1];
        Vec3[] own = new Vec3[1];
        TestPlayers.Recorder[] kicks = new TestPlayers.Recorder[1];
        List<?>[] sent = new List<?>[1];
        helper.onEachTick(() -> {
            // Left at rest where they came back, as a guest back from a logout is, while the deck flies on: they keep their place to it as
            // it woke (rejoin-dampener-frame).
            if (guest[0] != null && flight.deck != null && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isEmpty()) {
                guest[0].setDeltaMovement(Vec3.ZERO);
                CrewAway.arm(guest[0]);
                TestPlayers.acceptTeleports(guest[0]);
                before[0] = speed(flight.deck);
                own[0] = guest[0].getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER).motion();
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    Vec3 at = flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0));
                    guest[0] = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                    guest[0].setDeltaMovement(Vec3.ZERO);
                    CrewAway.write(server, guest[0].getUUID(), CrewAway.Aboard.at(space.dimension(), flight.deck.ship().getUniqueId(), Optional.empty(), 0));
                    CrewAway.arm(guest[0]);
                    TestPlayers.acceptTeleports(guest[0]);
                    helper.assertTrue(CrewAway.armed(guest[0].getUUID()), "the guest is not armed");
                    kicks[0] = TestPlayers.record(guest[0], AddSpeedPayload.TYPE);
                    sent[0] = TestPlayers.recordPackets(guest[0], ClientboundPlayerPositionPacket.class, ClientboundCustomPayloadPacket.class);
                    woke[0] = middle(flight.deck);
                    offset[0] = guest[0].position().subtract(woke[0]);
                    // Read here too: a catch-up done within this tick leaves the tick hook above no tick to read the speed before it.
                    before[0] = speed(flight.deck);
                    own[0] = guest[0].getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER).motion();
                    wake(helper, flight, 3 * AWAY, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        helper.assertTrue(BlackHoleShips.vesselOf(guest[0]) == null,
                                "the guest is tracked to a vessel, so this test reads a rider, not an armed guest");
                        Vec3 now = middle(flight.deck);
                        double moved = now.distanceTo(woke[0]);
                        helper.assertTrue(moved > 4, "the deck moved only " + moved + " blocks");
                        Vec3 off = guest[0].position().subtract(now);
                        helper.assertTrue(off.distanceTo(offset[0]) < 1.5, String.format(Locale.ROOT,
                                "the armed guest is %.2f blocks from where they stood on the deck as it woke, which moved %.1f blocks", off.distanceTo(offset[0]), moved));
                        // The hull's change of speed, a block a tick: what the guest's client is sent to add to their own.
                        Vec3 change = speed(flight.deck).subtract(before[0]).scale(1 / 20.0);
                        helper.assertTrue(change.length() > 0.02, String.format(Locale.ROOT,
                                "the deck's speed changed only %.3f blocks a tick, too little for this test to read a kick", change.length()));
                        helper.assertTrue(kicks[0].count(AddSpeedPayload.class) == 1, "the guest's client was sent " + kicks[0].count(AddSpeedPayload.class) + " added speeds, not one");
                        Vec3 kick = kicks[0].all(AddSpeedPayload.class).get(0).speed();
                        // An armed guest came back to a client at rest: the hull's speed now less their own as the server sees it (bh5-rejoin-kick).
                        Vec3 owed = speed(flight.deck).scale(1 / 20.0).subtract(own[0]);
                        helper.assertTrue(kick.distanceTo(owed) < 0.1 * owed.length() + 0.005, String.format(Locale.ROOT,
                                "the armed guest's client was sent %s blocks a tick to add, not the hull's speed less their own %s (their own %s)", kick, owed, own[0]));
                        helper.assertTrue(teleportedFirst(sent[0]),
                                "the guest's client was sent the kick before the carry's relative teleport, which would keep the speed it had before the kick");
                        // `debug flight` says the kick was sent, at its speed (n1130w-debug-flight-added-speed).
                        String said = com.voidreclaimer.flight.AddedSpeed.line(guest[0]);
                        String speed = String.format(Locale.ROOT, "%.1f b/s", kick.length() * 20.0);
                        helper.assertTrue(said.contains(speed) && said.contains("sent at server tick"),
                                "debug flight's added-speed line does not say the kick of " + speed + " was sent: " + said);
                        // Sable tracks the guest to nothing, so their dampener keeps the deck's frame until they first steer, on their
                        // client by the kick's vessel and on the server alike (the owner's answer n1212b-q-rejoin-dampener-frame).
                        UUID deckId = flight.deck.ship().getUniqueId();
                        helper.assertTrue(kicks[0].all(AddSpeedPayload.class).get(0).frame().map(AddSpeedPayload.Frame::vessel).equals(Optional.of(deckId)),
                                "the kick does not name the deck whose frame the guest keeps: " + kicks[0].all(AddSpeedPayload.class).get(0).frame());
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(guest[0]) == flight.deck.ship(),
                                "the carried guest, not steering, does not keep the deck's frame: " + com.voidreclaimer.flight.ShipFrame.readout(guest[0]));
                        guest[0].setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT,
                                com.voidreclaimer.flight.FlightInput.of(true, false, false, false, false, false));
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        com.voidreclaimer.flight.ShipFrame.tick(guest[0]);
                        // The steer ends the carry, and the deck stays the ship last on, for the range rule to end (n1212c-q-carried-deck-after-steer).
                        helper.assertTrue(com.voidreclaimer.flight.ShipFrame.ship(guest[0]) == flight.deck.ship()
                                        && com.voidreclaimer.flight.ShipFrame.carried(guest[0]) == null,
                                "the guest's first steer did not end the carry and keep the deck as the ship last on: "
                                        + com.voidreclaimer.flight.ShipFrame.readout(guest[0]));
                    } finally {
                        TestPlayers.stopRecording(guest[0]);
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(server, guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * A pilot back from a logout whose seat went with the unload is left at the seat's spot, inside the Helm's chair: an ON catch-up sets them
     * where a pilot getting up is, on the chair's base, clear of it ({@code HelmSeat.offChair}). Carried inside it, their client's copy of the
     * moving hull shoved them out, zeroing their speed with the deck on an axis, and the tide flung them 14 blocks off the deck
     * (rejoin-drift-cause, the third cause: the LAN look's trace read the body in the Helm for the coast's first five ticks).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void anArmedGuestLeftInTheHelmsChairIsCaughtUpOnItsBase(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-2, 0, 3).normalize(), 14, false, (level, top) -> {
            level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
            if (level.getBlockEntity(top) instanceof com.voidreclaimer.ship.HelmBlockEntity entity) {
                entity.setParked(false);
            }
        });
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[1];
        helper.onEachTick(() -> {
            if (guest[0] != null && flight.deck != null && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isEmpty()) {
                guest[0].setDeltaMovement(Vec3.ZERO);
                CrewAway.arm(guest[0]);
                TestPlayers.acceptTeleports(guest[0]);
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    // The seat's spot: the chair's bottom middle, the deck's top, as the look's guest came back (0.0, 0.5, 0.0) in the hull.
                    Vec3 seat = flight.deck.local(0, 0, 0);
                    helper.assertTrue(space.getBlockState(BlockPos.containing(seat.add(0, 0.5, 0))).is(ModBlocks.HELM.get()),
                            "no Helm on the deck's middle in its plot");
                    Vec3 at = flight.deck.world(seat);
                    guest[0] = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                    guest[0].setDeltaMovement(Vec3.ZERO);
                    CrewAway.write(server, guest[0].getUUID(), CrewAway.Aboard.at(space.dimension(), flight.deck.ship().getUniqueId(), Optional.empty(), 0));
                    CrewAway.arm(guest[0]);
                    TestPlayers.acceptTeleports(guest[0]);
                    Vec3 plot = flight.deck.ship().logicalPose().transformPositionInverse(guest[0].position());
                    helper.assertTrue(com.voidreclaimer.ship.HelmSeat.offChair(space, plot, guest[0]) != plot,
                            "the guest is not in the Helm's chair before the catch-up, so this test reads nothing: " + plot);
                    wake(helper, flight, 3 * AWAY, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        Vec3 plot = flight.deck.ship().logicalPose().transformPositionInverse(guest[0].position());
                        Vec3 base = com.voidreclaimer.ship.HelmSeat.dismountSpot(space, BlockPos.containing(flight.deck.local(0, 0.5, 0)), guest[0]);
                        helper.assertTrue(com.voidreclaimer.ship.HelmSeat.offChair(space, plot, guest[0]) == plot, String.format(Locale.ROOT,
                                "the carried guest is still in the Helm's chair, at %s in the deck's plot (its base's top at %s)", plot, base));
                        // On the base's top to a hair; across the deck within Sable's single-precision place this far out (a block's
                        // step at 14 million), as the other carried guests' tests allow.
                        double across = Math.hypot(plot.x - base.x, plot.z - base.z);
                        helper.assertTrue(Math.abs(plot.y - base.y) < 0.05 && across < 1.0, String.format(Locale.ROOT,
                                "the carried guest is %.2f blocks above and %.2f across from where a pilot getting up stands, on the chair's base:"
                                        + " at %s, not %s", plot.y - base.y, across, plot, base));
                    } finally {
                        TestPlayers.remove(guest[0]);
                        CrewAway.take(server, guest[0].getUUID());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * An armed guest far from their deck's hull, 20 blocks above it, is its crew all the same: an ON catch-up carries them with it wherever
     * they stand, keeping their place to it, as the edge takes them wherever they stand (the owner, n1129o-wake-armed-guest, 2026-11-30).
     * Before, only one in the hull or within a block of it went. A second armed guest, 20 blocks below it riding a pig, stays on the pig
     * where they were: moving a rider alone would break the ride (n1130w-armed-guest-held, a default taken alone). Both are kept there,
     * and armed, until the move.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void anArmedGuestFarFromTheirDecksHullIsCaughtUpWithItAndOneRidingStays(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-1, 0, 2).normalize(), 11);
        ServerLevel space = flight.space;
        MinecraftServer server = space.getServer();
        ServerPlayer[] guest = new ServerPlayer[2];
        Pig[] pig = new Pig[1];
        Vec3[] offset = new Vec3[1];
        Vec3[] woke = new Vec3[2];
        helper.onEachTick(() -> {
            if (guest[1] != null && flight.deck != null && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isEmpty()) {
                Vec3 at = farGuest(flight, 1);
                guest[0].teleportTo(at.x, at.y, at.z);
                guest[0].setDeltaMovement(Vec3.ZERO);
                CrewAway.arm(guest[0]);
                TestPlayers.acceptTeleports(guest[0]);
                CrewAway.arm(guest[1]);
                TestPlayers.acceptTeleports(guest[1]);
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    UUID deck = flight.deck.ship().getUniqueId();
                    Vec3 above = farGuest(flight, 1);
                    Vec3 below = farGuest(flight, -1);
                    pig[0] = EntityType.PIG.create(space);
                    pig[0].moveTo(below.x, below.y, below.z);
                    pig[0].setNoAi(true);
                    pig[0].setInvulnerable(true);
                    space.addFreshEntity(pig[0]);
                    guest[0] = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
                    guest[1] = TestPlayers.survivalInDeepSpace(helper, below.x, below.y, below.z);
                    helper.assertTrue(guest[1].startRiding(pig[0], true), "the second guest did not get on the pig");
                    for (ServerPlayer one : guest) {
                        one.setDeltaMovement(Vec3.ZERO);
                        CrewAway.write(server, one.getUUID(), CrewAway.Aboard.at(space.dimension(), deck, Optional.empty(), 0));
                        CrewAway.arm(one);
                        TestPlayers.acceptTeleports(one);
                        helper.assertTrue(CrewAway.armed(one.getUUID()), "a guest is not armed");
                        helper.assertFalse(Jumps.riders(ShipCatchUp.box(flight.deck.ship())).contains(one.position()),
                                "a guest stands within the carry box, so this test reads a guest in the hull");
                    }
                    woke[0] = middle(flight.deck);
                    woke[1] = guest[1].position();
                    offset[0] = guest[0].position().subtract(woke[0]);
                    wake(helper, flight, 3 * AWAY, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(),
                        "the deck was never caught up"))
                .thenExecute(() -> {
                    try {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        Vec3 now = middle(flight.deck);
                        double moved = now.distanceTo(woke[0]);
                        helper.assertTrue(moved > 4, "the deck moved only " + moved + " blocks");
                        Vec3 off = guest[0].position().subtract(now);
                        helper.assertTrue(off.distanceTo(offset[0]) < 1.5, String.format(Locale.ROOT,
                                "the armed guest %.0f blocks from the deck is %.2f blocks from where they stood to it, and the deck moved %.1f blocks",
                                offset[0].length(), off.distanceTo(offset[0]), moved));
                        helper.assertTrue(guest[1].getVehicle() == pig[0], "the armed guest riding a pig is off it");
                        double went = guest[1].position().distanceTo(woke[1]);
                        helper.assertTrue(went < 1.5, String.format(Locale.ROOT,
                                "the armed guest riding a pig went %.1f blocks as the deck moved %.1f blocks", went, moved));
                    } finally {
                        for (ServerPlayer one : guest) {
                            if (one != null) {
                                one.stopRiding();
                                TestPlayers.remove(one);
                                CrewAway.take(server, one.getUUID());
                            }
                        }
                        if (pig[0] != null) {
                            pig[0].discard();
                        }
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /** Where the far test's guest stands: {@link #FAR_GUEST} above the deck's hull ({@code side} 1), or below it (-1). */
    private static Vec3 farGuest(Flight flight, int side) {
        return flight.deck.world(flight.deck.local(-1.0, 0.2, 1.0)).add(0, side * FAR_GUEST, 0);
    }

    /**
     * A deck whose path dipped into the inner band while it was away is caught up, then torn as its pass would have torn it (the tides PR;
     * n1129j-catchup-unsafe): the block nearest the black hole at the pass first, a chest of diamonds there, which goes with all it held
     * and drops nothing (n1129k-wake-tide-loot: lost to the black hole). It is slowed four edge radii out onto an ellipse whose closest
     * pass keeps its hull outside the edge but inside the band, and woken a lap behind, so it lands back where it was, outside the band,
     * where no live look tears it; every block missing from it is one the replay counts.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aDeckWhosePathDippedIntoTheInnerBandIsTornAndWhatItHeldIsLost(GameTestHelper helper) {
        switchOn(24_000);
        Vec3 from = new Vec3(-2, 0, 1).normalize();
        Flight flight = withCircle(helper, from, 4);
        ServerLevel space = flight.space;
        BlackHoles.Hole hole = flight.hole;
        BlockPos[] chest = new BlockPos[1];
        Vec3[] chestAt = new Vec3[1];
        int[] blocks = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    ServerSubLevel ship = flight.deck.ship();
                    Vec3 middle = middle(flight.deck);
                    // How far the hull reaches from its middle: its farthest block's middle, and that block's half diagonal.
                    double hullReach = 0;
                    double nearest = Double.NEGATIVE_INFINITY;
                    List<BlockPos> plot = new ArrayList<>(StationAssembly.blocksOf(space, ship));
                    for (BlockPos pos : plot) {
                        Vec3 offset = ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).subtract(middle);
                        hullReach = Math.max(hullReach, offset.length() + Math.sqrt(3) / 2);
                        // At the closest pass the black hole lies along +from: the block farthest that way is nearest it.
                        if (offset.dot(from) > nearest) {
                            nearest = offset.dot(from);
                            chest[0] = pos.immutable();
                        }
                    }
                    blocks[0] = plot.size();
                    space.setBlock(chest[0], Blocks.CHEST.defaultBlockState(), 3);
                    helper.assertTrue(space.getBlockEntity(chest[0]) instanceof ChestBlockEntity, "no chest was set in the deck");
                    ((ChestBlockEntity) space.getBlockEntity(chest[0])).setItem(0, new ItemStack(Items.DIAMOND, 5));
                    chestAt[0] = ship.logicalPose().transformPosition(Vec3.atCenterOf(chest[0]));
                    // Its closest pass: the hull's nearest corner a quarter of the way from the edge to the band's outer side.
                    double rp = hole.edge() + 0.25 * (hole.innerBand() - hole.edge()) + hullReach;
                    double ra = middle.distanceTo(hole.centre());
                    helper.assertTrue(rp - hullReach < hole.innerBand() && rp < ra, "no ellipse dips into the band from here: " + rp + " of " + ra);
                    RigidBodyHandle handle = RigidBodyHandle.of(ship);
                    Vector3d now = handle.getLinearVelocity(new Vector3d());
                    double keep = Math.sqrt(2 * rp / (ra + rp));
                    handle.addLinearAndAngularVelocity(new Vector3d((keep - 1) * now.x, -now.y, (keep - 1) * now.z), new Vector3d());
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    Vec3 at = middle(flight.deck);
                    OrbitMath.Elements orbit = OrbitMath.elements(hole.strength(), hole.centre(), at, speed(flight.deck));
                    helper.assertTrue(orbit.bound() && orbit.periapsis() > hole.edge() && orbit.periapsis() < hole.innerBand() + 4,
                            "the deck's closest pass is " + orbit.periapsis() + " out, the edge " + hole.edge() + " and the band " + hole.innerBand());
                    wake(helper, flight, Math.round(orbit.period() * 20), false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never caught up"))
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    helper.assertTrue(outcome.moved().equals(Optional.of(OrbitPath.Fate.ON)) && outcome.why().contains("inner band"),
                            "the deck was not caught up through the inner band: " + outcome);
                })
                .thenWaitUntil(() -> helper.assertTrue(!CatchUpTides.replaying(flight.deck.ship().getUniqueId()), "its tides are still being torn"))
                .thenExecute(() -> {
                    try {
                        ServerSubLevel ship = flight.deck.ship();
                        int torn = CatchUpTides.torn(ship.getUniqueId());
                        helper.assertTrue(torn >= 1, "the replay tore nothing off the deck");
                        helper.assertTrue(ship.isRemoved() || StationAssembly.blocksOf(space, ship).size() == blocks[0] - torn,
                                "the deck has " + StationAssembly.blocksOf(space, ship).size() + " blocks of " + blocks[0] + ", but the replay tore " + torn);
                        helper.assertTrue(space.getBlockState(chest[0]).isAir(), "the chest, nearest the black hole at the pass, was not torn off");
                        Vec3 deckNow = ship.isRemoved() ? chestAt[0] : middle(flight.deck);
                        for (Vec3 near : List.of(chestAt[0], deckNow, Vec3.atCenterOf(chest[0]))) {
                            List<ItemEntity> loose = space.getEntitiesOfClass(ItemEntity.class, new AABB(near, near).inflate(32),
                                    item -> item.getItem().is(Items.DIAMOND) || item.getItem().is(Items.CHEST));
                            helper.assertTrue(loose.isEmpty(), loose.size() + " stacks the tear let loose near " + near + ": "
                                    + loose.stream().map(item -> item.getItem().toString()).toList());
                        }
                    } finally {
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /**
     * A deck whose landing is blocked meets what blocks it as a crash (the crash PR; n1129k-wake-crash-gap): on a circle ten edge radii
     * out, a cube of stone nine blocks a side round where its path ends, it is moved only as far as its path is clear, short of the stone
     * by at least the gap, at its circle's speed there, and meets the stone live: its hull reaches it no sooner than 4 ticks after the move
     * (the gap is 5 ticks of its flight, less up to a look's 0.4 blocks) and within 40 ticks.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aDeckWhoseLandingIsBlockedIsHandedBackShortOfItAndMeetsItLive(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(2, 0, -1).normalize(), 10);
        ServerLevel space = flight.space;
        BlackHoles.Hole hole = flight.hole;
        long[] lag = new long[1];
        AABB[] cube = new AABB[1];
        Vec3[] woke = new Vec3[1];
        double[] circle = new double[1];
        long[] moved = {-1};
        long[] met = {-1};
        helper.onEachTick(() -> {
            if (flight.deck == null || cube[0] == null || met[0] >= 0) {
                return;
            }
            UUID id = flight.deck.ship().getUniqueId();
            if (moved[0] < 0) {
                if (TestEventListeners.CAUGHT_UP_TO.containsKey(id)) {
                    moved[0] = space.getGameTime();
                }
                return;
            }
            // It has met the stone once its hull reaches it, or the stone has stopped it, or broken it up.
            if (flight.deck.ship().isRemoved() || ShipCatchUp.box(flight.deck.ship()).inflate(0.25).intersects(cube[0])
                    || speed(flight.deck).length() < 0.5 * circle[0]) {
                met[0] = space.getGameTime();
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> {
                    // Its path ends 30 blocks on: the chunks there are forced first, so the catch-up need not wait for them.
                    circle[0] = speed(flight.deck).length();
                    lag[0] = Math.round(30 / circle[0] * 20);
                    Vec3 end = OrbitMath.advance(hole.strength(), hole.centre(), middle(flight.deck), speed(flight.deck), (lag[0] + 5) / 20.0).at();
                    ChunkPos at = new ChunkPos(BlockPos.containing(end));
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (flight.far.add(ChunkPos.asLong(at.x + dx, at.z + dz))) {
                                space.setChunkForced(at.x + dx, at.z + dz, true);
                            }
                        }
                    }
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    woke[0] = middle(flight.deck);
                    Vec3 end = OrbitMath.advance(hole.strength(), hole.centre(), woke[0], speed(flight.deck), lag[0] / 20.0).at();
                    BlockPos middle = BlockPos.containing(end);
                    for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, -4, -4), middle.offset(4, 4, 4))) {
                        space.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                        flight.placed.add(pos.immutable());
                    }
                    cube[0] = new AABB(middle.offset(-4, -4, -4).getCenter().subtract(0.5, 0.5, 0.5), middle.offset(4, 4, 4).getCenter().add(0.5, 0.5, 0.5));
                    helper.assertTrue(!ShipCatchUp.box(flight.deck.ship()).intersects(cube[0]), "the stone was set round the deck itself");
                    wake(helper, flight, lag[0], false);
                })
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never caught up"))
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    helper.assertTrue(outcome.moved().isPresent() && outcome.why().contains("short of what it lands against"),
                            "the deck was not handed back short of the stone: " + outcome);
                    Vec3 to = TestEventListeners.CAUGHT_UP_TO.get(flight.deck.ship().getUniqueId());
                    helper.assertTrue(to != null && to.distanceTo(woke[0]) > 4 && to.distanceTo(woke[0]) < 30,
                            "the deck was handed back " + (to == null ? "nowhere" : to.distanceTo(woke[0]) + " blocks") + " from where it woke, its path 30 long");
                })
                .thenWaitUntil(() -> helper.assertTrue(met[0] >= 0, "the deck never met the stone"))
                .thenExecute(() -> {
                    try {
                        long after = met[0] - moved[0];
                        helper.assertTrue(after >= 4 && after <= 40, "the deck met the stone " + after + " ticks after it was handed back");
                    } finally {
                        TestEventListeners.CAUGHT_UP_TO.remove(flight.deck.ship().getUniqueId());
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /** A deck whose resume an addon cancelled wakes where it was: no catch-up, and the reason says why. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = ON)
    public static void aCancelledResumeIsNotCaughtUp(GameTestHelper helper) {
        switchOn(24_000);
        stays(helper, withCircle(helper, new Vec3(-1, 0, 0), 9, false), true, Optional.of(ShipCatchUpRules.Reason.CANCELLED));
    }

    /**
     * A deck parked against another vessel, joined to it by no clamp or tug (as a ship resting on a station's pad), stays where it woke
     * rather than be caught up alone and wake far from it (the owner, n1129l-wake-touching).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = ON)
    public static void aDeckParkedAgainstAnotherVesselStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        stays(helper, withCircle(helper, new Vec3(-1, 0, 1).normalize(), 8, true), false, Optional.of(ShipCatchUpRules.Reason.TOUCHING));
    }

    /**
     * A deck on a rope to another 14 blocks off, too far to touch it, stays where it woke: moved on alone it would stretch the rope over
     * the whole way (catchup-joined).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = ON)
    public static void aDeckRopedToAnotherVesselStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(1, 0, 3).normalize(), 20, false, com.voidreclaimer.gametest.ships.JumpChainGameTests::connector);
        helper.onEachTick(() -> {
            if (flight.deck != null && flight.neighbour == null) {
                flight.neighbour = HeldDecks.build(flight.space, BlockPos.containing(middle(flight.deck)).east(14), 2, new Quaterniond(),
                        com.voidreclaimer.gametest.ships.JumpChainGameTests::connector);
                RigidBodyHandle first = RigidBodyHandle.of(flight.deck.ship());
                RigidBodyHandle second = RigidBodyHandle.of(flight.neighbour.ship());
                second.addLinearAndAngularVelocity(first.getLinearVelocity(new Vector3d()).sub(second.getLinearVelocity(new Vector3d())),
                        second.getAngularVelocity(new Vector3d()).negate());
                helper.assertTrue(com.voidreclaimer.gametest.ships.JumpChainGameTests.tie(flight.space, flight.deck.ship(), flight.neighbour.ship()),
                        "no rope was tied between the decks");
            }
        });
        stays(helper, flight, false, Optional.of(ShipCatchUpRules.Reason.JOINED));
    }

    /**
     * A deck whose Helm is parked (nobody seated, no script), with a charged ion thruster aboard to hold with, stays where it woke, as an
     * Anchor's station does, for HELM_PARKED (the owner's yes to n1212c-idea-parked-helm-holds-catchup): its parking hold means "stay here"
     * while it is loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = HELM)
    public static void aDeckWhoseHelmIsParkedStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        stays(helper, withCircle(helper, new Vec3(0, 0, -1), 12, false, (level, top) -> helmOnTop(level, top, PARKED, true)), false,
                Optional.of(ShipCatchUpRules.Reason.HELM_PARKED));
    }

    /** A Helm holding after its script was lost (its parking switch off) holds the same: the hold on a loss is the parking hold without its switch. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = HELM)
    public static void aDeckWhoseHelmHoldsAfterItsScriptWasLostStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        stays(helper, withCircle(helper, new Vec3(1, 0, 4).normalize(), 17, false, (level, top) -> helmOnTop(level, top, AFTER_LOSS, true)),
                false, Optional.of(ShipCatchUpRules.Reason.HELM_PARKED));
    }

    /** The same deck with its Helm not parked catches up along its circle, as a deck with no Helm does. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = HELM)
    public static void aDeckWhoseHelmIsNotParkedCatchesUp(GameTestHelper helper) {
        switchOn(24_000);
        caughtUp(helper, withCircle(helper, new Vec3(1, 0, 2).normalize(), 9, false, (level, top) -> helmOnTop(level, top, NOT_HELD, true)),
                AWAY, AWAY / 20.0);
    }

    /** A parked Helm whose only thruster has no energy cannot hold, so it does not keep its deck: the deck catches up. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = HELM)
    public static void aDeckWhoseParkedHelmHasNothingToPushWithCatchesUp(GameTestHelper helper) {
        switchOn(24_000);
        caughtUp(helper, withCircle(helper, new Vec3(-3, 0, 1).normalize(), 13, false, (level, top) -> helmOnTop(level, top, PARKED, false)),
                AWAY, AWAY / 20.0);
    }

    /** How a test's Helm is set to hold: not at all, by its parking switch, or by the hold after a script's loss (as saved). */
    private static final int NOT_HELD = 0, PARKED = 1, AFTER_LOSS = 2;

    /**
     * A Helm at one corner of the deck's top, set to {@code hold}, and an ion thruster at the opposite one, charged if {@code charged}, before
     * the deck is assembled (what they save goes with them).
     */
    private static void helmOnTop(ServerLevel level, BlockPos top, int hold, boolean charged) {
        BlockPos at = top.offset(2, 0, 2);
        level.setBlock(at, com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3);
        if (!(level.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm)) {
            throw new AssertionError("no Helm at " + at);
        }
        if (hold == AFTER_LOSS) {
            net.minecraft.nbt.CompoundTag tag = helm.saveCustomOnly(level.registryAccess());
            tag.putBoolean("script_loss_hold", true);
            helm.loadCustomOnly(tag, level.registryAccess());
            if (!helm.holdsAfterScriptLoss() || helm.parked()) {
                throw new AssertionError("the Helm did not take the hold after a loss from its saved tag");
            }
        } else {
            helm.setParked(hold == PARKED);
        }
        BlockPos nozzle = top.offset(-2, 0, -2);
        level.setBlock(nozzle, com.voidreclaimer.registry.ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
        if (!(level.getBlockEntity(nozzle) instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity thruster)) {
            throw new AssertionError("no ion thruster at " + nozzle);
        }
        if (charged) {
            thruster.energy().receiveEnergy(Integer.MAX_VALUE, false);
            if (thruster.storedEnergy() <= 0) {
                throw new AssertionError("the ion thruster took no energy");
            }
        }
    }

    /**
     * An addon that cancels the catch-up ({@code ShipCaughtUpEvent}, the owner's n1129l-wake-event) has the last word: the deck, which every
     * rule let go and whose landing loaded, stays where it woke, for CANCELLED, and the addon heard it once.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void anAddonCancelsACatchUpAndTheDeckStaysWhereItWoke(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(1, 0, -1).normalize(), 8);
        ServerLevel space = flight.space;
        Vec3[] last = new Vec3[1];
        boolean[] jumped = new boolean[1];
        double step = OrbitMath.circularSpeed(flight.hole.strength(), 8 * flight.hole.edge()) / 20.0;
        helper.onEachTick(() -> {
            if (flight.deck == null || flight.deck.ship().isRemoved()) {
                return;
            }
            if (!TestEventListeners.REFUSE_CATCH_UP.equals(flight.deck.ship().getName())) {
                flight.deck.ship().setName(TestEventListeners.REFUSE_CATCH_UP);
            }
            Vec3 now = middle(flight.deck);
            jumped[0] |= last[0] != null && now.distanceTo(last[0]) > 10 * step + 2;
            last[0] = now;
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenIdle(5)
                .thenExecute(() -> wake(helper, flight, AWAY, false))
                .thenWaitUntil(() -> helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never judged"))
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    List<String> heard = TestEventListeners.CAUGHT_UP.getOrDefault(flight.deck.ship().getUniqueId(), List.of());
                    helper.assertTrue(!jumped[0] && outcome.moved().isEmpty(), "the cancelled deck was moved on: " + outcome);
                    helper.assertTrue(outcome.stayed().equals(Optional.of(ShipCatchUpRules.Reason.CANCELLED)) && outcome.why().contains("ShipCaughtUpEvent"),
                            "the deck stayed for " + outcome + ", not the addon's cancel");
                    helper.assertTrue(heard.size() == 1, "the addon heard the catch-up " + heard.size() + " times: " + heard);
                    flight.end();
                })
                .thenSucceed();
    }

    /**
     * A vessel's computers hear of its catch-up (CC {@code vr_ship_caught_up}, the owner's n1129j-catchup-event): from where it woke, to
     * where it was moved, and the seconds of its orbit, once, only after the move. A Helm nobody listens to yet keeps it for the first
     * computer that does, as one starting up after the wake.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aMovedDecksComputerHearsFromWhereToWhereEvenIfItListensAfter(GameTestHelper helper) {
        switchOn(24_000);
        Flight flight = withCircle(helper, new Vec3(-2, 0, -1).normalize(), 13);
        ServerLevel space = flight.space;
        double step = OrbitMath.circularSpeed(flight.hole.strength(), flight.out * flight.hole.edge()) / 20.0;
        var early = new CCPeripheralGameTests.TestComputer("top");
        var late = new CCPeripheralGameTests.TestComputer("back");
        BlockPos[] helms = new BlockPos[2];
        Vec3[] woke = new Vec3[1];
        long[] wokeAt = new long[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    helms[0] = helmOn(space, flight.deck, 1, 1);
                    helms[1] = helmOn(space, flight.deck, -1, -1);
                    ListeningComputers.listen(space, helms[0], early);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    woke[0] = middle(flight.deck);
                    wokeAt[0] = space.getGameTime();
                    wake(helper, flight, AWAY, false);
                    helper.assertTrue(caughtUpHeard(early).isEmpty(), "told before the move: " + CCPeripheralGameTests.describe(early));
                })
                .thenWaitUntil(() -> helper.assertTrue(!caughtUpHeard(early).isEmpty(),
                        "the listening computer was not told: " + ShipCatchUp.last(space, flight.deck.ship().getUniqueId())))
                .thenExecute(() -> {
                    try {
                        Vec3 now = middle(flight.deck);
                        ListeningComputers.listen(space, helms[1], late);
                        helper.assertTrue(caughtUpHeard(early).size() == 1 && caughtUpHeard(late).size() == 1,
                                "heard " + CCPeripheralGameTests.describe(early) + ", and listening after, " + CCPeripheralGameTests.describe(late));
                        Object[] told = caughtUpHeard(late).get(0);
                        helper.assertTrue(told.length == 9, "the event reads " + java.util.Arrays.toString(told));
                        Vec3 from = new Vec3((double) told[2], (double) told[3], (double) told[4]);
                        Vec3 to = new Vec3((double) told[5], (double) told[6], (double) told[7]);
                        // The deck flies on between the wake, the move and this look, a step a tick. "From" is where the move found it, and
                        // the move waits for its landing to load (ships.catchUpWaitTicks), longer on a loaded machine: so the ticks since
                        // the wake, not a fixed few (GitHub, aa673f7a9: 14 blocks off, more than 5 steps).
                        long since = space.getGameTime() - wokeAt[0];
                        helper.assertTrue(from.distanceTo(woke[0]) < (since + 1) * step + 2,
                                "told from " + from + ", it woke at " + woke[0] + ", " + since + " ticks ago at " + step + " blocks a tick");
                        helper.assertTrue(to.distanceTo(now) < 5 * step + 2 && from.distanceTo(to) > 10 * step + 2,
                                "told to " + to + " from " + from + ", it is at " + now);
                        helper.assertTrue(((double) told[8]) == AWAY / 20.0, "told " + told[8] + " s, away " + AWAY / 20.0);
                    } finally {
                        ListeningComputers.stop(space, helms[0], early);
                        ListeningComputers.stop(space, helms[1], late);
                        flight.end();
                    }
                })
                .thenSucceed();
    }

    /** A Helm set on {@code deck}'s top, {@code x} and {@code z} from its middle: its place in the ship's coordinates. */
    private static BlockPos helmOn(ServerLevel level, HeldDecks.Deck deck, int x, int z) {
        BlockPos pos = BlockPos.containing(deck.local(x, 0.5, z));
        level.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
        return pos;
    }

    private static List<Object[]> caughtUpHeard(CCPeripheralGameTests.TestComputer computer) {
        return computer.events.stream().filter(event -> CCEventBridge.SHIP_CAUGHT_UP.equals(event[0])).toList();
    }

    /** With {@code ships.catchUpOrbits} off (it is on by default) a deck woken behind is left where it was, as before the catch-up. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = OFF)
    public static void withTheCatchUpOffADeckWakesWhereItWas(GameTestHelper helper) {
        // The switch is on by default since the whole catch-up was built: off for this batch, which its end puts back.
        Config.SHIP_CATCH_UP_ORBITS.set(false);
        stays(helper, withCircle(helper, new Vec3(0, 0, -1), 7, false), false, Optional.empty());
    }

    /**
     * A deck {@code out} edge radii from the black hole along {@code from}, on its circle, woken {@code away} ticks behind: it must jump
     * on along the circle by {@code seconds} of it, land on it at its speed and stay loaded on it.
     */
    private static void caughtUp(GameTestHelper helper, Vec3 from, double out, long away, double seconds) {
        caughtUp(helper, withCircle(helper, from, out), away, seconds);
    }

    private static void caughtUp(GameTestHelper helper, Flight flight, long away, double seconds) {
        double out = flight.out;
        ServerLevel space = flight.space;
        BlackHoles.Hole hole = flight.hole;
        {
            Vec3[] last = new Vec3[1];
            Vec3[] before = new Vec3[1];
            Vec3[] after = new Vec3[1];
            int[] since = {-1};
            // How far back its rows were stamped while it waited for its landing: the ticks it catches up, the cap's and no more.
            long[] back = {0};
            // The game tick and the real time of the wake, and the real time its outcome was first seen: the wait's length in each.
            long[] woke = {-1, 0, 0};
            double step = OrbitMath.circularSpeed(hole.strength(), out * hole.edge()) / 20.0;
            helper.onEachTick(() -> {
                if (flight.deck == null || flight.deck.ship().isRemoved()) {
                    return;
                }
                long tick = space.getGameTime();
                if (woke[0] >= 0 && woke[2] == 0 && ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent()) {
                    woke[2] = System.nanoTime();
                }
                back[0] = Math.max(back[0], tick - ShipCatchUp.stamp(space, flight.deck.ship().getUniqueId(), tick));
                Vec3 now = middle(flight.deck);
                if (after[0] == null && last[0] != null && now.distanceTo(last[0]) > 10 * step + 2) {
                    before[0] = last[0];
                    after[0] = now;
                    since[0] = 0;
                } else if (since[0] >= 0) {
                    since[0]++;
                }
                last[0] = now;
            });
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        woke[0] = space.getGameTime();
                        woke[1] = System.nanoTime();
                        wake(helper, flight, away, false, true);
                    })
                    .thenWaitUntil(() -> {
                        helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never caught up");
                        helper.assertTrue(since[0] >= 0, "the deck was caught up but never moved: "
                                + ShipCatchUp.last(space, flight.deck.ship().getUniqueId()) + ", " + waitedFor(woke,
                                        ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get()));
                    })
                    .thenExecute(() -> {
                        ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                        double d = after[0].distanceTo(hole.centre());
                        double r = out * hole.edge();
                        double circle = OrbitMath.circularSpeed(hole.strength(), r);
                        double turned = angle(hole.centre(), before[0], after[0]);
                        double want = circle * seconds / r;
                        Vec3 v = speed(flight.deck);
                        VoidReclaimer.LOGGER.info("CATCHUP wake: {}, {}; {} -> {}, {} r, turned {} rad (want {}), going {} (circle {})", outcome.why(),
                                waitedFor(woke, outcome), before[0],
                                after[0], String.format(Locale.ROOT, "%.3f", d / hole.edge()), String.format(Locale.ROOT, "%.4f", turned),
                                String.format(Locale.ROOT, "%.4f", want), String.format(Locale.ROOT, "%.3f", v.length()),
                                String.format(Locale.ROOT, "%.3f", circle));
                        helper.assertTrue(outcome.moved().isPresent(), "the deck stayed: " + outcome.why());
                        // Its wait for its landing is counted in ticks, 5 s of them on a player's server: held to that here (paceTheWait),
                        // or a machine slow to make the landing's chunks leaves it where it woke (red main on e25ab833a).
                        long waited = outcome.tick() - woke[0];
                        long millis = (woke[2] - woke[1]) / 1_000_000L;
                        helper.assertTrue(waited <= 1 || millis >= (waited - 1) * 45, "its wait of " + waited + " ticks for its landing went by in "
                                + millis + " ms, not a normal server's " + waited * 50 + ": the GameTest server's flat-out ticks were not held");
                        List<String> heard = TestEventListeners.CAUGHT_UP.getOrDefault(flight.deck.ship().getUniqueId(), List.of());
                        helper.assertTrue(heard.size() == 1 && heard.get(0).startsWith(String.format(Locale.ROOT, "%.1f s, ", seconds)),
                                "an addon heard the catch-up as " + heard + ", not once for " + seconds + " s");
                        long owed = Math.round(seconds * 20);
                        // 0 is a deck that never waited: its landing was loaded already, by another deck's test player or held chunks near it.
                        helper.assertTrue(back[0] == owed, "while it waited for its landing its rows were stamped " + back[0]
                                + " ticks back, not the " + owed + " it catches up" + (back[0] == 0
                                ? " (it never waited: something near its landing, another test's deck or player, had it loaded already)" : ""));
                        helper.assertTrue(Math.abs(d - r) < 0.75, "the deck landed " + String.format(Locale.ROOT, "%.2f", d - r) + " blocks off its circle");
                        // One tick of the circle either way: the move comes between two looks of this test's.
                        helper.assertTrue(Math.abs(turned - want) * r < 2.5 + 2 * step, "the deck landed " + String.format(Locale.ROOT, "%.2f",
                                (turned - want) * r) + " blocks along its circle from where " + seconds + " s of it would take it");
                        helper.assertTrue(Math.abs(v.length() - circle) < 0.01 * circle, "the deck lands going " + v.length() + ", not the circle's " + circle);
                        // And along the circle where it is now, not the way it went where it woke.
                        Vec3 at = middle(flight.deck).subtract(hole.centre());
                        Vec3 along = new Vec3(-at.z, 0, at.x).normalize().scale(circle);
                        helper.assertTrue(v.distanceTo(along) < 0.02 * circle, String.format(Locale.ROOT,
                                "the deck lands going %s, not along its circle there (%s)", v, along));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(since[0] >= 60, "60 ticks have not passed"))
                    .thenExecute(() -> {
                        helper.assertTrue(!flight.deck.ship().isRemoved() && Holds.ship(space, flight.deck.ship().getUniqueId()) != null,
                                "the deck is not loaded 60 ticks after its catch-up");
                        double d = middle(flight.deck).distanceTo(hole.centre());
                        helper.assertTrue(Math.abs(d - out * hole.edge()) < 1.5, "60 ticks on, the deck is " + (d - out * hole.edge()) + " blocks off its circle");
                        flight.end();
                    })
                    .thenSucceed();
        }
    }

    /**
     * A deck slung straight out of one black hole's reach toward the next one stops where it would enter that one's reach, CLIPPED, going
     * as it would there, to fly on loaded from there (the owner, 2026-11-29, "stops at the other's edge"). It sets out nine edge radii
     * from the hole nearest spawn on the line to its nearest neighbour, going straight away along it (so its path does not bend), and is
     * woken a long time behind, so that its straight tail would run on deep into the other hole's reach.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = ON)
    public static void aDeckSlungTowardAnotherBlackHoleStopsAtItsReach(GameTestHelper helper) {
        switchOn(2_400_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole near = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(near != null, "no black hole within three regions of spawn");
        BlackHoles.Hole next = BlackHoles.fieldOf(space).near(near.centre().x, near.centre().z, 3.0 * Config.BLACK_HOLE_REGION.get()).stream()
                .filter(spot -> spot.key() != near.spot().key()).map(spot -> BlackHoles.of(space, spot)).filter(java.util.Objects::nonNull)
                .findFirst().orElse(null);
        helper.assertTrue(next != null, "no second black hole near the first");
        Vec3 line = next.centre().subtract(near.centre()).normalize();
        double apart = next.centre().distanceTo(near.centre());
        // Where its path meets the other's reach: on the line between the two, that reach short of the other's middle.
        Vec3 landing = near.centre().add(line.scale(apart - next.reach()));
        // Nine, not seven: at seven it was built 11 blocks from aDeckOnACircleCatchesUpAlongIt's deck (CatchUpSpots, 2026-12-10).
        Flight flight = withCircle(helper, line, 9);
        double r0 = 9 * near.edge();
        double escape = Math.sqrt(2 * near.strength() / r0);
        // Fast enough to be well out, and to reach the other in about 4,000 of its 120,000 seconds behind.
        double speed = Math.max(2 * escape, (apart - near.reach() - next.reach()) / 4_000.0);
        double out = Math.sqrt(speed * speed - 2 * near.strength() * (1 / r0 - 1 / near.reach()));
        long away = 2_400_000;
        Vec3[] last = new Vec3[1];
        Vec3[] after = new Vec3[1];
        helper.onEachTick(() -> {
            if (flight.deck == null || flight.deck.ship().isRemoved()) {
                return;
            }
            Vec3 now = middle(flight.deck);
            if (after[0] == null && last[0] != null && now.distanceTo(last[0]) > 1_000) {
                after[0] = now;
            }
            last[0] = now;
        });
        BlockPos land = BlockPos.containing(landing);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    RigidBodyHandle handle = RigidBodyHandle.of(flight.deck.ship());
                    Vector3d now = handle.getLinearVelocity(new Vector3d());
                    handle.addLinearAndAngularVelocity(new Vector3d(line.x * speed - now.x, line.y * speed - now.y, line.z * speed - now.z), new Vector3d());
                    // Its landing loaded and clear beforehand, so that the wait for it and what lies there are not what is tested.
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            flight.far.add(ChunkPos.asLong((land.getX() >> 4) + dx, (land.getZ() >> 4) + dz));
                        }
                    }
                })
                .thenExecute(() -> TestAreas.inEntityTickingArea(helper, space, land, 2, () -> {
                    for (BlockPos at : BlockPos.betweenClosed(land.offset(-8, -8, -8), land.offset(8, 8, 8))) {
                        if (!space.getBlockState(at).isAir()) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                    wake(helper, flight, away, false);
                }))
                .thenWaitUntil(() -> {
                    helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never caught up");
                    helper.assertTrue(after[0] != null, "the deck was caught up but never moved: " + ShipCatchUp.last(space, flight.deck.ship().getUniqueId()));
                })
                .thenExecute(() -> {
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).get();
                    Vec3 v = speed(flight.deck);
                    double off = after[0].distanceTo(next.centre()) - next.reach();
                    Vec3 rel = after[0].subtract(near.centre());
                    double aside = rel.subtract(line.scale(rel.dot(line))).length();
                    VoidReclaimer.LOGGER.info("CATCHUP other hole: {}; landed {} blocks outside its reach of {}, {} off the line, at {} (want {}), going {} (want {})",
                            outcome.why(), String.format(Locale.ROOT, "%.2f", off), String.format(Locale.ROOT, "%.0f", next.reach()),
                            String.format(Locale.ROOT, "%.2f", aside), after[0], landing, String.format(Locale.ROOT, "%.3f", v.length()),
                            String.format(Locale.ROOT, "%.3f", out));
                    helper.assertTrue(outcome.moved().equals(Optional.of(OrbitPath.Fate.CLIPPED)), "the deck was not stopped at the other's reach: " + outcome.why());
                    // A tick of its flight either way: the move comes between two of this test's looks.
                    helper.assertTrue(Math.abs(off) < 1.0 + out / 20.0, "the deck landed " + String.format(Locale.ROOT, "%.2f", off) + " blocks from the other's reach");
                    helper.assertTrue(aside < 8.0, "the deck landed " + String.format(Locale.ROOT, "%.2f", aside) + " blocks off the line between the two");
                    helper.assertTrue(Math.abs(v.length() - out) < 0.01 * out && v.normalize().dot(line) > 0.999,
                            "the deck lands going " + v + ", not " + out + " along the line");
                    flight.end();
                })
                .thenSucceed();
    }

    /**
     * A deck whose path rises past the top of the level stops there with its whole hull inside, CLIPPED, and is moved (the owner's
     * n1129k-wake-clipped; the wake's review, finding 8: it had stayed where it woke, since its middle stopped at the top and its hull went
     * past it, which a landing may not). It sets out seven edge radii straight above the hole nearest spawn, going straight up, so its path
     * keeps to its own column of chunks, and is woken long enough behind to reach the top many times over.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = ON)
    public static void aDeckRisingPastTheTopStopsThereWithItsHullInside(GameTestHelper helper) {
        switchOn(24_000);
        // All but straight up: the circle the flight starts it on needs a way round, which it is then given no speed along.
        Flight flight = withCircle(helper, new Vec3(1e-4, 1, 0).normalize(), 7);
        ServerLevel space = flight.space;
        BlackHoles.Hole hole = flight.hole;
        double r0 = 7 * hole.edge();
        double speed = 2 * Math.sqrt(2 * hole.strength() / r0);
        int top = space.getMaxBuildHeight();
        Vec3[] last = new Vec3[1];
        Vec3[] after = new Vec3[1];
        helper.onEachTick(() -> {
            if (flight.deck == null || flight.deck.ship().isRemoved()) {
                return;
            }
            Vec3 now = middle(flight.deck);
            if (after[0] == null && last[0] != null && now.distanceTo(last[0]) > 100) {
                after[0] = now;
            }
            last[0] = now;
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                .thenExecute(() -> {
                    RigidBodyHandle handle = RigidBodyHandle.of(flight.deck.ship());
                    Vector3d now = handle.getLinearVelocity(new Vector3d());
                    handle.addLinearAndAngularVelocity(new Vector3d(-now.x, speed - now.y, -now.z), new Vector3d());
                    // The top of its column clear, so that what lies there is not what is tested.
                    BlockPos under = BlockPos.containing(middle(flight.deck));
                    for (BlockPos at : BlockPos.betweenClosed(new BlockPos(under.getX() - 5, top - 16, under.getZ() - 5), new BlockPos(under.getX() + 5, top - 1, under.getZ() + 5))) {
                        if (!space.getBlockState(at).isAir()) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> wake(helper, flight, 24_000, false))
                .thenWaitUntil(() -> {
                    helper.assertTrue(ShipCatchUp.last(space, flight.deck.ship().getUniqueId()).isPresent(), "the deck was never caught up");
                    helper.assertTrue(after[0] != null, "the deck was caught up but never moved: " + ShipCatchUp.last(space, flight.deck.ship().getUniqueId()));
                })
                .thenExecute(() -> {
                    java.util.UUID id = flight.deck.ship().getUniqueId();
                    ShipCatchUp.Outcome outcome = ShipCatchUp.last(space, id).get();
                    helper.assertTrue(outcome.moved().equals(Optional.of(OrbitPath.Fate.CLIPPED)), "the deck was not stopped at the top: " + outcome.why());
                    // The hull's top as it landed: where the catch-up put its middle (the event's to, so no tick of flight after the move is
                    // in it), and how far the hull reaches above its middle, from its box now (ShipCatchUp.box: Sable's lags a tick).
                    Vec3 to = TestEventListeners.CAUGHT_UP_TO.remove(id);
                    helper.assertTrue(to != null, "no ShipCaughtUpEvent was heard for the deck");
                    double above = ShipCatchUp.box(flight.deck.ship()).maxY - middle(flight.deck).y;
                    double hullTop = to.y + above;
                    Vec3 v = speed(flight.deck);
                    VoidReclaimer.LOGGER.info("CATCHUP top: {}; the hull's top landed at {} under the level's top {}, its middle at {}, going {}",
                            outcome.why(), String.format(Locale.ROOT, "%.3f", hullTop), top, to, v);
                    helper.assertTrue(above > 0, "the hull reaches " + above + " above its middle");
                    helper.assertTrue(Math.abs(hullTop - (top - 1)) < 0.05,
                            "the hull's top was at " + hullTop + " as it landed, not a block under the level's top " + top);
                    helper.assertTrue(v.y > 0 && v.normalize().y > 0.99, "the deck lands going " + v + ", not straight up");
                    flight.end();
                })
                .thenSucceed();
    }

    /** A deck woken behind that must stay: it never jumps, and its outcome, if it has one, gives {@code reason}. */
    private static void stays(GameTestHelper helper, Flight flight, boolean cancelled, Optional<ShipCatchUpRules.Reason> reason) {
        ServerLevel space = flight.space;
        {
            double step = OrbitMath.circularSpeed(flight.hole.strength(), flight.out * flight.hole.edge()) / 20.0;
            Vec3[] last = new Vec3[1];
            boolean[] jumped = new boolean[1];
            helper.onEachTick(() -> {
                if (flight.deck == null || flight.deck.ship().isRemoved()) {
                    return;
                }
                Vec3 now = middle(flight.deck);
                jumped[0] |= last[0] != null && now.distanceTo(last[0]) > 10 * step + 2;
                last[0] = now;
            });
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flight.deck != null, "the deck is not built"))
                    .thenIdle(5)
                    .thenExecute(() -> wake(helper, flight, AWAY, cancelled))
                    .thenIdle(40)
                    .thenExecute(() -> {
                        Optional<ShipCatchUp.Outcome> outcome = ShipCatchUp.last(space, flight.deck.ship().getUniqueId());
                        helper.assertTrue(!jumped[0], "the deck was moved on: " + outcome);
                        helper.assertTrue(!ShipCatchUp.behind(space, flight.deck.ship().getUniqueId()), "the deck is still behind");
                        helper.assertTrue(outcome.flatMap(ShipCatchUp.Outcome::stayed).equals(reason),
                                "the deck's outcome is " + outcome + ", not a stay for " + reason);
                        flight.end();
                    })
                    .thenSucceed();
        }
    }

    /** The angle round {@code centre}, in the level's plane, from {@code a} to {@code b}, in radians, from -pi to pi: + is +x to +z. */
    private static double angle(Vec3 centre, Vec3 a, Vec3 b) {
        double from = Math.atan2(a.z - centre.z, a.x - centre.x);
        double to = Math.atan2(b.z - centre.z, b.x - centre.x);
        double turned = to - from;
        while (turned <= -Math.PI) {
            turned += 2 * Math.PI;
        }
        while (turned > Math.PI) {
            turned -= 2 * Math.PI;
        }
        return turned;
    }

    private static Vec3 middle(HeldDecks.Deck deck) {
        Vector3d at = deck.ship().logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        return deck.speed();
    }

    /**
     * The other vessels within 64 blocks of {@code deck}, or whose box (as the catch-up's TOUCHING reads it, {@code ShipCatchUp.box}) reaches within a block
     * of the deck's, each with its middle, its box's size, its speed and its name: for a failure that reads TOUCHING, which test's vessel
     * that was.
     */
    private static String nearby(ServerLevel space, HeldDecks.Deck deck) {
        Vec3 at = middle(deck);
        net.minecraft.world.phys.AABB near = ShipCatchUp.box(deck.ship()).inflate(1);
        StringBuilder out = new StringBuilder();
        for (dev.ryanhcode.sable.sublevel.ServerSubLevel other
                : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            Vector3d its = other.logicalPose().position();
            Vec3 there = new Vec3(its.x, its.y, its.z);
            net.minecraft.world.phys.AABB box = ShipCatchUp.box(other);
            if (other != deck.ship() && !other.isRemoved() && (there.distanceTo(at) < 64 || near.intersects(box))) {
                Vector3d v = RigidBodyHandle.of(other).getLinearVelocity(new Vector3d());
                out.append(String.format(Locale.ROOT, "; %s %.0f blocks off at %.1f, %.1f, %.1f, its box %.0f x %.0f x %.0f%s, going %.1f, %.1f, %.1f",
                        other.getName(), there.distanceTo(at), there.x, there.y, there.z, box.getXsize(), box.getYsize(), box.getZsize(),
                        near.intersects(box) ? " (touching)" : "", v.x, v.y, v.z));
            }
        }
        return out.isEmpty() ? "; no other vessel within 64 blocks" : out.toString();
    }

    /** As {@link #wake(GameTestHelper, Flight, long, boolean, boolean)}, for a test that does not time the wait for its landing. */
    private static void wake(GameTestHelper helper, Flight flight, long away, boolean cancelled) {
        wake(helper, flight, away, cancelled, false);
    }

    /**
     * Wakes {@code flight}'s deck as if back after {@code away} ticks ({@link ShipCatchUp#wokeAfter}), first writing down where its
     * catch-up is planned to land ({@link #plannedLanding}), which fails the test at once when another test of its batch starts or lands
     * near there ({@link CatchUpSpots}); {@code waits} if the test needs its landing to wait to load, which keeps every other test's spot
     * four chunks off ({@link WaitSpots#waitsOn}); else the landing is one the catch-up holds loaded ({@link WaitSpots#holds}). A resume cancelled from the start plans no landing, nor does a path the black hole takes, so neither is written down.
     */
    private static void wake(GameTestHelper helper, Flight flight, long away, boolean cancelled, boolean waits) {
        if (!cancelled) {
            plannedLanding(flight, away).ifPresent(landing -> {
                mark(helper, "planned landing", landing);
                if (waits) {
                    WaitSpots.waitsOn(helper, flight.space, landing, "planned landing");
                } else {
                    WaitSpots.holds(helper, flight.space, BlockPos.containing(landing), "planned landing");
                }
            });
        }
        ShipCatchUp.wokeAfter(flight.space, flight.deck.ship(), away, cancelled);
    }

    /** Writes down one of the test's spots in its batch's {@link #SPOTS}, and fails the test, naming both, if it lies near another's. */
    private static void mark(GameTestHelper helper, String what, Vec3 at) {
        String test = helper.testInfo.getTestName();
        SPOTS.mark(helper.testInfo.getTestFunction().batchName(), new CatchUpSpots.Mark(test, what, at.x, at.y, at.z))
                .ifPresent(clash -> helper.fail("a spot clash in the catch-up batch: " + clash));
    }

    /**
     * Where {@code flight}'s deck lands if woken now (none if its path ends in the black hole) {@code away} ticks behind: its path walked as the catch-up walks it
     * ({@code ShipCatchUp}'s plan: the cap on the ticks, the level's height, another black hole's reach), from the deck's middle and speed
     * now, without the hull's inset, which moves a landing by a block or two, well inside {@link CatchUpSpots#NEAR}.
     */
    private static Optional<Vec3> plannedLanding(Flight flight, long away) {
        Vec3 middle = middle(flight.deck);
        double seconds = ShipCatchUpRules.seconds(away, Config.SHIP_CATCH_UP_MAX_TICKS.get());
        if (seconds <= 0) {
            return Optional.of(middle);
        }
        BlackHoles.Hole hole = flight.hole;
        OrbitPath.Hole view = new OrbitPath.Hole(hole.centre(), hole.strength(), hole.edge(), hole.innerBand(), hole.reach());
        OrbitMath.Flight start = new OrbitMath.Flight(middle, speed(flight.deck));
        OrbitPath.Limits height = new OrbitPath.Limits(flight.space.getMinBuildHeight(), flight.space.getMaxBuildHeight(), List.of());
        OrbitPath.Path path = OrbitPath.walk(view, start, seconds, height, 0);
        List<OrbitPath.Ball> others = ShipCatchUp.otherReaches(flight.space, hole, path.end().at());
        if (!others.isEmpty()) {
            path = OrbitPath.walk(view, start, seconds, new OrbitPath.Limits(height.minY(), height.maxY(), others), 0);
        }
        // A path that crosses the edge ends in the black hole: the deck is lost there (or kept where it woke), and lands nowhere.
        return path.fate() == OrbitPath.Fate.LOST ? Optional.empty() : Optional.of(path.end().at());
    }

    /** How long a catch-up woken at game tick {@code woke[0]} and real time {@code woke[1]} waited for its landing, seen ended at {@code woke[2]}. */
    private static String waitedFor(long[] woke, ShipCatchUp.Outcome outcome) {
        return "waited " + (outcome.tick() - woke[0]) + " ticks for its landing in " + (woke[2] - woke[1]) / 1_000_000L + " ms";
    }

    /** A normal server's tick, which the catch-up's wait for its landing ({@code ships.catchUpWaitTicks}) is counted in. */
    private static final long TICK_NANOS = 50_000_000L;
    /** The game tick {@link #paceTheWait} last held: one hold a tick, however many decks wait. */
    private static long pacedTick = -1;

    /**
     * Holds the server thread for a normal server's tick, once a tick. The catch-up waits for its landing to load and tick up to
     * {@code ships.catchUpWaitTicks} (100) ticks, at least 5 s on a player's server; the GameTest server ticks flat out, so on a loaded CI
     * runner the same 100 ticks went by in well under a second while the landing's new chunks and entities were still loading, and the deck
     * stayed, NOT_READY (red main on e25ab833a, seed 3797596211, fix-catchup-not-ready). Held, the wait is at least as long in real time as a
     * player's; the chunk tasks left on the main thread run after the tick ({@code GameTestChunkTasksMixin}).
     */
    private static void paceTheWait(long tick) {
        if (tick == pacedTick) {
            return;
        }
        pacedTick = tick;
        long end = System.nanoTime() + TICK_NANOS;
        for (long left = TICK_NANOS; left > 0; left = end - System.nanoTime()) {
            java.util.concurrent.locks.LockSupport.parkNanos(left);
        }
    }

    /** A free deck on a circle round the black hole nearest spawn, and the chunks forced round it as it flies. */
    private static final class Flight {
        final Set<Long> forced = new HashSet<>();
        /** Chunks forced round a landing far off, which {@link #follow} leaves alone: let go of in {@link #end}. */
        final Set<Long> far = new HashSet<>();
        final ServerLevel space;
        final BlackHoles.Hole hole;
        final double out;
        HeldDecks.Deck deck;
        /** A second deck parked against the first's +x side, moving with it, or null. */
        HeldDecks.Deck neighbour;
        /** Blocks a test set in the level round the flight, set back to air in {@link #end}. */
        final List<BlockPos> placed = new ArrayList<>();
        /** While true, {@link #follow} forces nothing: the deck is let go of, to unload for real ({@link #letGo}). */
        boolean paused;

        Flight(ServerLevel space, BlackHoles.Hole hole, double out) {
            this.space = space;
            this.hole = hole;
            this.out = out;
        }

        /**
         * Keeps the 3 x 3 chunks round the deck's middle forced, and lets go of any other this flight forced; while the deck is behind,
         * holds the tick to a normal server's length ({@link #paceTheWait(long)}).
         */
        void follow() {
            if (paused || deck == null || deck.ship().isRemoved()) {
                return;
            }
            if (ShipCatchUp.isBehind(space, deck.ship().getUniqueId())) {
                paceTheWait(space.getGameTime());
            }
            ChunkPos at = new ChunkPos(BlockPos.containing(middle(deck)));
            Set<Long> wanted = new HashSet<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    wanted.add(ChunkPos.asLong(at.x + dx, at.z + dz));
                }
            }
            for (long chunk : wanted) {
                if (forced.add(chunk)) {
                    space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true);
                }
            }
            forced.removeIf(chunk -> {
                if (wanted.contains(chunk)) {
                    return false;
                }
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                return true;
            });
        }

        /** Lets go of every chunk the flight forced and stops following, so Sable unloads the deck as a logout's last player leaving does. */
        void letGo() {
            paused = true;
            for (long chunk : forced) {
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
            forced.clear();
        }

        /** Forces the 3 x 3 chunks round {@code at} again, where the deck went, and follows {@code back}, the deck Sable loads there. */
        void forceAt(Vec3 at) {
            ChunkPos middle = new ChunkPos(BlockPos.containing(at));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (forced.add(ChunkPos.asLong(middle.x + dx, middle.z + dz))) {
                        space.setChunkForced(middle.x + dx, middle.z + dz, true);
                    }
                }
            }
        }

        /** Follows {@code back}, the deck Sable loaded again (a new object with the same id), from now on. */
        void loaded(ServerSubLevel back) {
            deck = new HeldDecks.Deck(back, deck.top());
            paused = false;
        }

        void end() {
            FLIGHTS.remove(this);
            for (long chunk : forced) {
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
            forced.clear();
            for (long chunk : far) {
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
            far.clear();
            if (deck != null && !deck.ship().isRemoved()) {
                deck.remove(space);
            }
            if (neighbour != null && !neighbour.ship().isRemoved()) {
                neighbour.remove(space);
            }
            for (BlockPos pos : placed) {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            placed.clear();
        }
    }

    /**
     * A free 5 x 5 deck {@code out} edge radii from the black hole nearest spawn along {@code from} (a unit vector in the level's plane),
     * given its circle's speed, turning +x to +z, once its chunks tick; its chunks follow it each tick. From the test's top level: the
     * flight's {@code deck} is null until it is built.
     */
    private static Flight withCircle(GameTestHelper helper, Vec3 from, double out) {
        return withCircle(helper, from, out, false);
    }

    /** As {@link #withCircle(GameTestHelper, Vec3, double)}, with a second deck parked against the first's +x side if {@code neighbour}. */
    private static Flight withCircle(GameTestHelper helper, Vec3 from, double out, boolean neighbour) {
        return withCircle(helper, from, out, neighbour, (level, top) -> {});
    }

    /** As {@link #withCircle(GameTestHelper, Vec3, double, boolean)}, with {@code extra} setting blocks on the deck's top before it is assembled. */
    private static Flight withCircle(GameTestHelper helper, Vec3 from, double out, boolean neighbour,
            java.util.function.BiConsumer<ServerLevel, BlockPos> extra) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(from.scale(out * hole.edge())));
        // Its area (TestAreas, below) is written down as held in WaitSpots too.
        mark(helper, "start", Vec3.atCenterOf(pos));
        Flight flight = new Flight(space, hole, out);
        FLIGHTS.add(flight);
        helper.onEachTick(flight::follow);
        // The 3 x 3 inEntityTickingArea forces is the flight's to let go of.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                flight.forced.add(ChunkPos.asLong((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz));
            }
        }
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            flight.deck = HeldDecks.build(space, pos, 2, new Quaterniond(), extra);
            Vec3 at = middle(flight.deck).subtract(hole.centre());
            Vec3 along = new Vec3(-at.z, 0, at.x).normalize();
            double circle = OrbitMath.circularSpeed(hole.strength(), at.length());
            RigidBodyHandle handle = RigidBodyHandle.of(flight.deck.ship());
            Vector3d now = handle.getLinearVelocity(new Vector3d());
            Vector3d turning = handle.getAngularVelocity(new Vector3d());
            handle.addLinearAndAngularVelocity(new Vector3d(along.x * circle - now.x, -now.y, along.z * circle - now.z), turning.negate());
            if (neighbour) {
                // Five blocks on: its 5 x 5 begins where the first's box ends, so their boxes touch, and it flies with it.
                HeldDecks.Deck next = HeldDecks.build(space, pos.east(5), 2, new Quaterniond(), (level, top) -> {});
                RigidBodyHandle other = RigidBodyHandle.of(next.ship());
                Vector3d its = other.getLinearVelocity(new Vector3d());
                Vector3d spin = other.getAngularVelocity(new Vector3d());
                other.addLinearAndAngularVelocity(new Vector3d(along.x * circle - its.x, -its.y, along.z * circle - its.z), spin.negate());
                flight.neighbour = next;
            }
        });
        return flight;
    }

    /**
     * Whether, in what a player was sent, the last of the game's teleports before the added speed is relative in place: the carry's, which
     * keeps the client's speed, so the speed added after it stays. The test's own teleports come before both, absolute in place though
     * relative in rotation ({@code ServerPlayer.teleportTo}), which an earlier check of "any relative argument" took for the carry's.
     */
    private static boolean teleportedFirst(List<?> sent) {
        boolean relative = false;
        for (Object packet : sent) {
            if (packet instanceof ClientboundPlayerPositionPacket position) {
                relative = position.getRelativeArguments().containsAll(java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X,
                        net.minecraft.world.entity.RelativeMovement.Y, net.minecraft.world.entity.RelativeMovement.Z));
            } else if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof AddSpeedPayload) {
                return relative;
            }
        }
        return false;
    }
}
