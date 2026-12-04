package com.voidreclaimer.gametest.held;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The client's half of a hold word ({@code Holds.applySync}), which no GameTest ran before (row n1201g-applysync-gametest): a client's own
 * player taken into a new frame keeps its own place there, read through its copy of the frame, unless the word is marked as the server's
 * placing ({@code HeldStatePayload.placed}) or a teleport was heard with it ({@code ThrusterFlight.movedByServer}); then it takes the word's
 * feet and speed. There is no client here, so the body is a stub {@link Player} that answers {@code isLocalPlayer}, in no level's list, fed
 * the words and the teleport ({@code ThrusterFlight.serverMoved}, what {@code ClientServerMovedMixin} calls) in a chosen order, with the
 * client's ticks and flight ticks ({@code ThrusterFlight.travel}) between. The frame is the world's own, whose pose is no turn and no shift,
 * so its own place is where it stands; the choice is the same for a ship's.
 *
 * <p>They run on the GameTest server only ({@code tools/gametest.sh}, the full CI) and pass untried in a client's own world: there a stub
 * that says it is the local player would clear the real client's waiting hold word ({@code Holds.PENDING}, the client thread's alone) from
 * the server's thread, and a word waiting for its ship could be lost ({@link #inAClient}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldClientSyncGameTests {
    private HeldClientSyncGameTests() {}

    /** Where the word says its feet are: three blocks off where the stub stands, so the two can't be mistaken. */
    private static final Vec3 WORD_OFFSET = new Vec3(0.0, 0.0, 3.0);
    /** The word's speed in the frame; the stub's own is {@link #OWN_SPEED}. */
    private static final Vec3 WORD_SPEED = new Vec3(-0.2, 0.0, 0.0);
    private static final Vec3 OWN_SPEED = new Vec3(0.1, 0.0, -0.05);

    /**
     * Whether this runs in a client (a {@code /test run} in the test client's own world), where these tests pass untried and say so in the
     * log. Their stub, as the local player, would clear the real client's waiting hold word ({@code PendingHold}, the client thread's alone)
     * from the server's thread. {@code isDedicatedServer} can't tell: the GameTest server answers false to it as well.
     */
    private static boolean inAClient(GameTestHelper helper) {
        if (!FMLEnvironment.dist.isClient()) {
            return false;
        }
        // A wrong guard would leave the suite green with these tests never run: the GameTest server is the one place they must run.
        helper.assertFalse(helper.getLevel().getServer() instanceof GameTestServer, "HeldClientSyncGameTests skipped on the GameTest server");
        VoidReclaimer.LOGGER.info("HeldClientSyncGameTests run on the GameTest server only (tools/gametest.sh): passed untried in a client");
        helper.succeed();
        return true;
    }

    /** A body that answers {@code isLocalPlayer} as {@code local} says: this client's own player, or another it sees. */
    private static Player stub(GameTestHelper helper, boolean local) {
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 3.0, 1.5));
        Player stub = new Player(helper.getLevel(), BlockPos.containing(at), 0.0F, new GameProfile(UUID.randomUUID(), "applysync_stub")) {
            @Override
            public boolean isLocalPlayer() {
                return local;
            }

            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        stub.setPos(at);
        stub.setDeltaMovement(OWN_SPEED);
        return stub;
    }

    /** The server's word that {@code stub} is held in the world's own frame, standing up, at the word's feet and speed. */
    private static HeldStatePayload word(Player stub, boolean placed) {
        HeldStatePayload word = HeldStatePayload.held(stub.getId(), Holds.WORLD, Direction.UP, 0.08, stub.position().add(WORD_OFFSET),
                WORD_SPEED, true, new Vec3(0.0, 1.0, 0.0), false, false, Float.NaN);
        return placed ? word.placedByServer() : word;
    }

    /** One client tick with no flight in it: the teleport noted ages. */
    private static void tick(Player stub) {
        stub.tickCount++;
    }

    /** One client tick with a flight tick in it, as the local player's {@code travel} runs. */
    private static void flightTick(Player stub) {
        stub.tickCount++;
        ThrusterFlight.travel(stub);
    }

    /**
     * Hands {@code stub} the word, reads where its new hold put it and lets it go again, and fails with {@code what} unless the hold took
     * the word's feet and speed ({@code server}) or the stub's own place and speed, as it stood when the word came.
     */
    private static void expect(GameTestHelper helper, Player stub, HeldStatePayload word, boolean server, String what) {
        Vec3 own = stub.position();
        Vec3 ownSpeed = ThrusterFlight.askedSpeed(stub) != null ? ThrusterFlight.askedSpeed(stub) : stub.getDeltaMovement();
        try {
            Holds.applySync(helper.getLevel(), stub, word);
            Hold hold = Holds.of(stub);
            helper.assertTrue(hold != null, what + ": the word took no hold");
            Vec3 feet = server ? word.feet() : own;
            Vec3 speed = server ? word.velocity() : ownSpeed;
            helper.assertTrue(hold.feet.distanceTo(feet) < 1.0e-6 && hold.velocity.distanceTo(speed) < 1.0e-6, String.format(Locale.ROOT,
                    "%s: the hold took feet %s speed %s, not %s (%s %s, %s %s)", what, hold.feet, hold.velocity, server ? "the word's" : "its own",
                    feet, speed, server ? "its own" : "the word's", server ? own : word.feet()));
        } finally {
            Holds.applySync(helper.getLevel(), stub, HeldStatePayload.letGo(stub.getId(), false));
        }
        helper.assertTrue(Holds.of(stub) == null && !Holds.held(helper.getLevel()).contains(stub), what + ": the let-go word left it held");
    }

    /**
     * A client's own body that came into a frame by its own flight keeps its own place: no mark and nothing heard; a teleport heard and
     * then flown past; one heard two client ticks before. Another body this client sees takes the word's feet whatever.
     */
    @GameTest(template = "empty")
    public static void aClientsOwnBodyThatLandedByItselfKeepsItsOwnPlace(GameTestHelper helper) {
        if (inAClient(helper)) {
            return;
        }
        Player quiet = stub(helper, true);
        expect(helper, quiet, word(quiet, false), false, "an unmarked word, nothing heard");

        Player flown = stub(helper, true);
        ThrusterFlight.serverMoved(flown);
        flightTick(flown);
        expect(helper, flown, word(flown, false), false, "an unmarked word a flight tick after a teleport");

        Player aged = stub(helper, true);
        ThrusterFlight.serverMoved(aged);
        tick(aged);
        tick(aged);
        expect(helper, aged, word(aged, false), false, "an unmarked word two client ticks after a teleport");

        Player other = stub(helper, false);
        expect(helper, other, word(other, false), true, "an unmarked word on a body that is not this client's own");
        helper.succeed();
    }

    /** A word the server marked as its placing places the client's own body, with nothing heard, and however many flight ticks fell first. */
    @GameTest(template = "empty")
    public static void aMarkedWordPlacesTheClientsOwnBody(GameTestHelper helper) {
        if (inAClient(helper)) {
            return;
        }
        Player quiet = stub(helper, true);
        expect(helper, quiet, word(quiet, true), true, "a marked word, nothing heard");

        Player flown = stub(helper, true);
        ThrusterFlight.serverMoved(flown);
        flightTick(flown);
        flightTick(flown);
        expect(helper, flown, word(flown, true), true, "a marked word two flight ticks after a teleport");
        helper.succeed();
    }

    /** An unmarked word heard with a teleport, in the same client tick or the next with no flight between, places the client's own body. */
    @GameTest(template = "empty")
    public static void aTeleportHeardBeforeTheWordPlacesTheClientsOwnBody(GameTestHelper helper) {
        if (inAClient(helper)) {
            return;
        }
        Player same = stub(helper, true);
        ThrusterFlight.serverMoved(same);
        expect(helper, same, word(same, false), true, "an unmarked word in the teleport's client tick");

        Player next = stub(helper, true);
        ThrusterFlight.serverMoved(next);
        tick(next);
        expect(helper, next, word(next, false), true, "an unmarked word the client tick after a teleport");
        helper.succeed();
    }
}
