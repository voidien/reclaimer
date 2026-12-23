package com.voidreclaimer.gametest.held;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A body flying loose in a ship under way that touches the ship's own hull ({@code ThrusterFlight.keepHullSpeed}, seat-keeps-speed). Sable lets
 * a server's player through a ship's blocks, since its client has met them already, so the body here is a stub {@link Player} that answers
 * {@code isLocalPlayer}, in no level's list, as in {@link HeldClientSyncGameTests}. Each flies 2 blocks a second faster than its deck into a wall.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HullContactGameTests {
    private HullContactGameTests() {}

    /** The deck's speed and what the body has over it, blocks a tick. */
    private static final Vec3 DECK = new Vec3(0.0, 0.0, -0.4);
    private static final Vec3 OVER = new Vec3(0.0, 0.0, -0.1);

    private static Player stub(ServerLevel level, Vec3 at) {
        Player stub = new Player(level, BlockPos.containing(at), 0.0F, new GameProfile(UUID.randomUUID(), "hullcontact_stub")) {
            @Override
            public boolean isLocalPlayer() {
                return true;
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
        stub.setData(ModAttachments.FLIGHT_SETTINGS, stub.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(false));
        return stub;
    }

    /** What the body did after it was let go: whether it met the wall, the most it was off the deck's speed, and the ticks it called a crash. */
    private static final class Flown {
        boolean met;
        double off;
        int crashes;
        Vec3 last = Vec3.ZERO;
    }

    private interface After {
        void check(Flown flown);
    }

    /**
     * A deck turned by {@code turn} with a wall across it, going {@link #DECK}, and a body a block behind the wall that goes with it and then
     * {@link #OVER} faster for 40 ticks, the deck stopped dead after 15 if {@code stops}.
     */
    private static void fly(GameTestHelper helper, BlockPos pos, Quaterniond turn, boolean stops, After after) {
        if (FMLEnvironment.dist.isClient()) {
            helper.succeed();
            return;
        }
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, 12, turn, (level, top) -> {
                for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, -3), top.offset(3, 3, -3))) {
                    level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            Vec3 spot = deck.local(0.0, 0.8, -1.2);
            Player[] body = new Player[1];
            Flown flown = new Flown();
            var heard = ThrusterFlight.crashed;
            GameTestSequence steps = helper.startSequence();
            steps.thenIdle(5).thenExecute(() -> {
                HeldDecks.setMoving(deck, 0.0, DECK.scale(20.0));
                body[0] = stub(space, deck.world(spot));
            }).thenExecuteFor(25, () -> {
                body[0].tickCount++;
                body[0].setPos(deck.world(spot));
                ShipFrame.tick(body[0], true);
            }).thenExecute(() -> {
                body[0].setDeltaMovement(ShipFrame.speed(body[0]).add(OVER));
                ThrusterFlight.crashed = lost -> flown.crashes++;
            }).thenExecuteFor(15, () -> step(body[0], flown)).thenExecute(() -> {
                if (stops) {
                    RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(0.0, 0.0, -DECK.z * 20.0), new Vector3d());
                }
            }).thenExecuteFor(25, () -> step(body[0], flown)).thenExecute(() -> {
                ThrusterFlight.crashed = heard;
                deck.remove(space);
                after.check(flown);
                helper.succeed();
            });
        });
    }

    private static void step(Player body, Flown flown) {
        body.tickCount++;
        ShipFrame.tick(body, true);
        ThrusterFlight.travel(body);
        flown.met |= body.horizontalCollision || body.verticalCollision;
        flown.last = body.getDeltaMovement();
        flown.off = Math.max(flown.off, flown.last.distanceTo(DECK));
    }

    private static String facts(Flown flown) {
        return String.format(Locale.ROOT, "met the wall %s, at most %.2f b/s off the ship's 8 b/s, %d crashes, going %s b/s at the end", flown.met,
                flown.off * 20.0, flown.crashes, flown.last.scale(20.0));
    }

    /** The wall ahead takes only the speed a body has over the ship's: before, one touch cost a third of it all. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyThatTouchesTheWallAheadInAShipKeepsTheShipsSpeed(GameTestHelper helper) {
        fly(helper, new BlockPos(337_000, 230, 21_000), new Quaterniond(), false, flown -> helper.assertTrue(
                flown.met && flown.off < 0.13 && flown.last.distanceTo(DECK) < 0.03 && flown.crashes == 0, facts(flown)));
    }

    /** The same on a ship pitched 30 degrees, whose walls lean: the wall's own square way counts, not the world's axes. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyThatTouchesALeaningWallInAShipKeepsTheShipsSpeed(GameTestHelper helper) {
        fly(helper, new BlockPos(338_000, 230, 21_000), new Quaterniond().rotateAxis(Math.toRadians(30.0), 1.0, 0.0, 0.0), false, flown -> helper.assertTrue(
                flown.met && flown.off < 0.13 && flown.crashes == 0, facts(flown)));
    }

    /** A ship that stops dead stops the body in it too, and that is one crash, not one for every tick the ship's speed takes to read as nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipThatStopsDeadCrashesTheBodyInItOnce(GameTestHelper helper) {
        fly(helper, new BlockPos(339_000, 230, 21_000), new Quaterniond(), true, flown -> helper.assertTrue(
                flown.met && flown.last.length() < 0.02 && flown.crashes == 1, facts(flown) + "; a crash counts from " + BodyCrash.reportedFrom() + " b/s"));
    }
}
