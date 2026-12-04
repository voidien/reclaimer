package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipKeeper;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Keeping slow ships moving ({@code ship.motion.ShipKeeper}). Alone, Sable stops a ship spinning at 0.05 radians a second, or drifting at
 * 0.08 blocks a second, two seconds after it starts (`shipPrecisionBench`); kept, both go on for ten seconds at their speed. With the
 * precision corrector on too, a ship drifting over 0.02 blocks a second is never put to sleep (its moves keep it awake) and goes exactly. A ship that slows to a stop
 * stays stopped, one stopped on purpose too, and an addon can let one rest.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipKeeperGameTests {
    private ShipKeeperGameTests() {}

    private static final int TICKS = 200;

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static void withDeck(GameTestHelper helper, BlockPos pos, String name, java.util.function.Consumer<HeldDecks.Deck> test) {
        withDeck(helper, pos, name, new Quaterniond(), test);
    }

    private static void withDeck(GameTestHelper helper, BlockPos pos, String name, Quaterniond turn, java.util.function.Consumer<HeldDecks.Deck> test) {
        withDeck(helper, pos, name, turn, (level, top) -> {}, test);
    }

    private static void withDeck(GameTestHelper helper, BlockPos pos, String name, Quaterniond turn,
                                 java.util.function.BiConsumer<ServerLevel, BlockPos> extra, java.util.function.Consumer<HeldDecks.Deck> test) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, turn, extra);
            if (name != null) {
                deck.ship().setName(name);
            }
            helper.runAfterDelay(20, () -> test.accept(deck));
        });
    }

    private static void ticks(GameTestHelper helper, int at, int count, IntConsumer each, Runnable done) {
        if (at >= count) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> ticks(helper, at + 1, count, each, done));
    }

    /** The corrector's setting before {@link #aSlowDriftKeepsGoingWithoutTheCorrector} turned it off. */
    private static volatile Boolean precisionBefore;

    /** After the batch, so a failed test can't leave the corrector off for the rest of the run. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_keeper_alone")
    public static void restoreTheCorrector(ServerLevel level) {
        if (precisionBefore != null) {
            com.voidreclaimer.Config.SHIP_PRECISION.set(precisionBefore);
        }
    }

    private static long kept(HeldDecks.Deck deck) {
        var keep = ShipKeeper.keep(deck.ship());
        return keep == null ? 0 : keep.kept;
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_spin")
    public static void aSlowSpinKeepsTurning(GameTestHelper helper) {
        withDeck(helper, new BlockPos(3_200, 230, 0), null, deck -> {
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, start));
                String facts = String.format(Locale.ROOT, "turned %.4f of %.4f rad, kept %d times", turned, 0.05 * TICKS / 20.0, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER spin: {}", facts);
                helper.assertTrue(Math.abs(turned - 0.05 * TICKS / 20.0) <= 0.002 * 0.05 * TICKS / 20.0 && kept(deck) > 0, "a slow spin stopped or slowed: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_drift")
    public static void aSlowDriftKeepsGoing(GameTestHelper helper) {
        withDeck(helper, new BlockPos(3_400, 230, 0), null, deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(0.1, 0, 0));
            double startX = deck.world(deck.top()).x;
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double went = deck.world(deck.top()).x - startX;
                String facts = String.format(Locale.ROOT, "went %.4f of %.4f, kept %d times", went, 0.1 * TICKS / 20.0, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER drift: {}", facts);
                helper.assertTrue(Math.abs(went - 0.1 * TICKS / 20.0) <= 0.03 * 0.1 * TICKS / 20.0, "a slow drift stopped: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * The keeper alone, the corrector off, near the origin where Sable's own rounding of a move is small: a drift Sable would stop at two
     * seconds goes on. Its own batch: the corrector's setting is for every ship in the run.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_alone")
    public static void aSlowDriftKeepsGoingWithoutTheCorrector(GameTestHelper helper) {
        if (precisionBefore == null) {
            precisionBefore = com.voidreclaimer.Config.SHIP_PRECISION.get();
        }
        com.voidreclaimer.Config.SHIP_PRECISION.set(false);
        withDeck(helper, new BlockPos(-56, 48, -56), null, deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(0.08, 0, 0));
            double startX = deck.world(deck.top()).x;
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double went = deck.world(deck.top()).x - startX;
                String facts = String.format(Locale.ROOT, "went %.4f of %.4f, kept %d times", went, 0.08 * TICKS / 20.0, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER alone: {}", facts);
                helper.assertTrue(Math.abs(went - 0.08 * TICKS / 20.0) <= 0.05 * 0.08 * TICKS / 20.0 && kept(deck) > 0, "a slow drift stopped: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * The step the keeper makes up for each sleep, on a deck tilted 30 degrees and spinning about its own up, the corrector off so it can't
     * hide a wrong move: its whole turn is where ten seconds of the spin put it, and its centre of mass stays put.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_alone")
    public static void aTiltedSpinIsKeptExactly(GameTestHelper helper) {
        if (precisionBefore == null) {
            precisionBefore = com.voidreclaimer.Config.SHIP_PRECISION.get();
        }
        com.voidreclaimer.Config.SHIP_PRECISION.set(false);
        // A column on one corner puts the centre of mass off the deck's middle, so a turn about the wrong point would move it.
        withDeck(helper, new BlockPos(56, 48, 56), null, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {
            level.setBlock(top.offset(2, 0, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(top.offset(2, 1, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        }, deck -> {
            HeldDecks.setMoving(deck, 0.05, Vec3.ZERO);
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
            Vec3 centre = com.voidreclaimer.ship.motion.ShipHistory.centreOfMass(deck.ship());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                Quaterniond expected = new Quaterniond().fromAxisAngleRad(up.x, up.y, up.z, 0.05 * TICKS / 20.0).mul(start);
                Quaterniond now = new Quaterniond(deck.ship().logicalPose().orientation());
                double off = now.difference(expected, new Quaterniond()).angle();
                double moved = com.voidreclaimer.ship.motion.ShipHistory.centreOfMass(deck.ship()).distanceTo(centre);
                String facts = String.format(Locale.ROOT, "%.5f rad off the expected turn, centre of mass moved %.5f, kept %d times", off, moved, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER tilted: {}", facts);
                helper.assertTrue(off < 0.001 && moved < 0.001 && kept(deck) > 0, "a kept tilted spin went wrong: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /** How often the keeper may give a deck at a wall its leftover spin back: once, never again and again. */
    private static final long LEFTOVER_KEEPS = 1;
    /** The most drift toward the wall, in blocks a second, and spin, in radians a second, a keep may give a deck pressed against it. */
    private static final double LEFTOVER_DRIFT = 0.01;
    private static final double LEFTOVER_SPIN = 0.01;

    /**
     * A slow push against a stone wall the deck touches: the wall stops it, and what stops it there is not sleep, so the keeper never
     * sets it going on into the wall. The hit leaves the deck a real spin of about 0.002 radians a second; since the precision corrector
     * leaves a nearly still ship alone (i119, 2026-11-12) Sable puts the deck to sleep, and the keeper may give that leftover back once.
     * It must end there: the deck at the wall, still, and not kept again and again; and what a keep gives back is only that leftover, never
     * the drift it hit the wall with ({@link TestEventListeners#WATCH_BACK}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_wall")
    public static void aSlowDriftStopsAtAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3_900, 230, 0);
        TestEventListeners.GIVEN_BACK.clear();
        withDeck(helper, pos, TestEventListeners.WATCH_BACK, deck -> {
            ServerLevel space = space(helper);
            // Against the deck's east edge (it is five blocks wide about pos, so its edge is three blocks east of pos).
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(3, -3, -3), pos.offset(3, 3, 3))) {
                space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            }
            ShipSpeed.set(deck.ship(), new Vec3(0.08, 0, 0));
            ticks(helper, 0, 300, tick -> {}, () -> {
                double edge = deck.world(deck.top()).x + 2.5;
                var speed = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d());
                double drift = 0.0;
                double spin = 0.0;
                for (Vec3[] given : TestEventListeners.GIVEN_BACK) {
                    drift = Math.max(drift, given[0].x);
                    spin = Math.max(spin, given[1].length());
                }
                String facts = String.format(Locale.ROOT, "east edge at %.4f against a wall at %.1f, going %.5f a second, kept %d times,"
                                + " given back at most %.5f toward the wall and a spin of %.5f (%d heard)", edge, pos.getX() + 3.0, speed.x, kept(deck),
                        drift, spin, TestEventListeners.GIVEN_BACK.size());
                VoidReclaimer.LOGGER.info("KEEPER wall: {}", facts);
                helper.assertTrue(edge > pos.getX() + 2.9 && edge < pos.getX() + 3.02 && Math.abs(speed.x) < 0.01 && kept(deck) <= LEFTOVER_KEEPS
                                && TestEventListeners.GIVEN_BACK.size() == kept(deck) && drift < LEFTOVER_DRIFT && spin < LEFTOVER_SPIN,
                        "a slow drift into a wall: " + facts);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /**
     * Slowed to nothing a little each tick, as thrusters braking would: its speeds were never steady, so when it stops it stays stopped.
     * Straight through Sable's handle, as a thruster pushes, not through the speed command, which says it stops the ship on purpose.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_brake")
    public static void aShipThatSlowsToAStopStaysStopped(GameTestHelper helper) {
        withDeck(helper, new BlockPos(3_600, 230, 0), null, deck -> {
            RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
            handle.addLinearAndAngularVelocity(new Vector3d(0.3, 0, 0), new Vector3d());
            // Twelve ticks takes it to 0.043 a second, where Sable has not yet put it to sleep and the keeper would give back what it saw.
            ticks(helper, 0, 12, tick -> handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).mul(-0.15), new Vector3d()), () -> {
                handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(), new Vector3d());
                stillAfter(helper, deck, "a ship that slowed to a stop was set moving again");
            });
        });
    }

    /**
     * Stopped dead on purpose after turning steadily, exactly, by code that tells the keeper so ({@code ShipKeeper.letRest}), as the
     * Station Anchor will: it stays stopped, though it was kept moving before. Stopped without telling, it would be set going again.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_stop")
    public static void aShipStoppedOnPurposeStaysStopped(GameTestHelper helper) {
        withDeck(helper, new BlockPos(3_700, 230, 0), null, deck -> {
            RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            helper.runAfterDelay(60, () -> {
                long keptBefore = kept(deck);
                handle.addLinearAndAngularVelocity(new Vector3d(), handle.getAngularVelocity(new Vector3d()).negate());
                ShipKeeper.letRest(deck.ship(), true, true);
                stillAfter(helper, deck, "a ship stopped on purpose (kept " + keptBefore + " times before) was set moving again");
            });
        });
    }

    /** Waits for Sable to put the ship to sleep, then checks it neither moves nor turns for five seconds and was never kept since. */
    private static void stillAfter(GameTestHelper helper, HeldDecks.Deck deck, String failure) {
        long keptBefore = kept(deck);
        helper.runAfterDelay(60, () -> {
            double from = deck.world(deck.top()).x;
            Quaterniond facing = new Quaterniond(deck.ship().logicalPose().orientation());
            helper.runAfterDelay(100, () -> {
                double moved = Math.abs(deck.world(deck.top()).x - from) + Math.toRadians(HeldDecks.turnedSince(deck, facing));
                var speed = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d()).add(RigidBodyHandle.of(deck.ship()).getAngularVelocity(new Vector3d()));
                String facts = String.format(Locale.ROOT, "moved and turned %.5f in the last 100 ticks at %.5f a second, kept %d times since it stopped", moved,
                        speed.length(), kept(deck) - keptBefore);
                VoidReclaimer.LOGGER.info("KEEPER still: {}", facts);
                helper.assertTrue(moved < 0.001 && kept(deck) == keptBefore, failure + ": " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * An addon that halves the spin given back: the deck turns 0.05 a second until Sable's first sleep, then ever slower, so in ten seconds
     * it turns about 0.2 radians, not 0.5, and not the 0.1 of a spin let rest.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_half")
    public static void anAddonCanChangeTheSpeedsGivenBack(GameTestHelper helper) {
        withDeck(helper, new BlockPos(4_000, 230, 0), TestEventListeners.HALF_BACK, deck -> {
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, start));
                var spin = RigidBodyHandle.of(deck.ship()).getAngularVelocity(new Vector3d());
                String facts = String.format(Locale.ROOT, "turned %.4f rad, spinning at %.5f, kept %d times", turned, spin.length(), kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER half: {}", facts);
                helper.assertTrue(turned > 0.15 && turned < 0.3 && kept(deck) > 0, "an addon's halved spin: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * A broken addon gives back a spin that isn't a number ({@code vr_test_bad_back}): the event refuses it, and the deck gets its own spin
     * back, so in ten seconds it turns about the 0.5 radians of a plain keep, never a pose that isn't a number.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_bad")
    public static void anAddonsBadSpinIsRefused(GameTestHelper helper) {
        withDeck(helper, new BlockPos(4_700, 230, 0), TestEventListeners.BAD_BACK, deck -> {
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, start));
                var spin = RigidBodyHandle.of(deck.ship()).getAngularVelocity(new Vector3d());
                String facts = String.format(Locale.ROOT, "turned %.4f rad, spinning at %.5f, kept %d times", turned, spin.length(), kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER bad: {}", facts);
                helper.assertTrue(Double.isFinite(turned) && Double.isFinite(spin.length()) && turned > 0.35 && kept(deck) > 0,
                        "an addon's spin that isn't a number: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * Another mod's lock that stops a ship dead every tick, without telling the keeper, starting just after the keeper set it going: what
     * stops it within two seconds of that isn't Sable's sleep, so the keeper doesn't fight the lock each step.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_lock")
    public static void anotherModsLockIsNotFought(GameTestHelper helper) {
        withDeck(helper, new BlockPos(4_100, 230, 0), null, deck -> {
            RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            afterAKeep(helper, deck, 0, () -> {
                long keptBefore = kept(deck);
                ticks(helper, 0, 40, tick -> handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(),
                        handle.getAngularVelocity(new Vector3d()).negate()), () -> {
                    String facts = String.format(Locale.ROOT, "kept %d times in two seconds of the lock", kept(deck) - keptBefore);
                    VoidReclaimer.LOGGER.info("KEEPER lock: {}", facts);
                    helper.assertTrue(kept(deck) == keptBefore, "the keeper fought another mod's lock: " + facts);
                    deck.remove(space(helper));
                    helper.succeed();
                });
            });
        });
    }

    /** A slow spin locked one second in, before Sable could have put it to sleep (two seconds): not read as sleep, so not kept. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_locked")
    public static void aShipLockedBeforeSableCouldSleepItIsNotKept(GameTestHelper helper) {
        lockedAfter(helper, new BlockPos(4_200, 230, 0), 0.05, 20);
    }

    /** A spin too fast for Sable ever to put to sleep, locked after a steady while: not read as sleep, so not kept. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_locked")
    public static void aFastShipLockedIsNotKept(GameTestHelper helper) {
        lockedAfter(helper, new BlockPos(4_300, 230, 0), 0.3, 60);
    }

    /** Spins a deck at {@code spin} for {@code ticks}, then locks it still every tick for two seconds, as another mod might: never kept. */
    private static void lockedAfter(GameTestHelper helper, BlockPos pos, double spin, int ticks) {
        withDeck(helper, pos, null, deck -> {
            RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, spin, 0));
            helper.runAfterDelay(ticks, () -> ticks(helper, 0, 40, tick -> handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(),
                    handle.getAngularVelocity(new Vector3d()).negate()), () -> {
                String facts = String.format(Locale.ROOT, "spun at %.2f for %d ticks, then locked: kept %d times", spin, ticks, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER locked: {}", facts);
                helper.assertTrue(kept(deck) == 0, "the keeper set a locked ship going: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            }));
        });
    }

    /** Runs {@code then} on the tick after the keeper first sets {@code deck} going (Sable puts a slow spin to sleep within about 41 ticks). */
    private static void afterAKeep(GameTestHelper helper, HeldDecks.Deck deck, int waited, Runnable then) {
        if (kept(deck) > 0) {
            then.run();
        } else if (waited > 120) {
            helper.fail("the keeper never set the deck going");
        } else {
            helper.runAfterDelay(1, () -> afterAKeep(helper, deck, waited + 1, then));
        }
    }

    /** An addon that cancels the keeping lets the ship rest: Sable's sleep stands. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_rest")
    public static void anAddonCanLetAShipRest(GameTestHelper helper) {
        withDeck(helper, new BlockPos(3_800, 230, 0), TestEventListeners.LET_REST, deck -> {
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, start));
                String facts = String.format(Locale.ROOT, "turned %.4f rad, kept %d times", turned, kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER rest: {}", facts);
                helper.assertTrue(turned < 0.5 * 0.05 * TICKS / 20.0 && kept(deck) == 0, "a ship an addon let rest was kept moving: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /**
     * A ship spinning slowly at its Helm keeps turning while the RCS lock is off (i042: a spin of 8 to 13 degrees a second once stopped dead
     * about two seconds after the last torque, the lock off or not). The pilot is seated with the dampener off too and holds no key, and a
     * charged Reaction Wheel Gyroscope aboard could stop the spin in under a second, so a Helm that held the turn would show. At 0.2
     * radians a second, 11 degrees, Sable no longer puts it to sleep: measured 2026-11-14, the keeper gave nothing back, at 0.05 neither,
     * with a pilot seated (`aSlowSpinKeepsTurning` is the keeper's own test, on a bare deck).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_helm")
    public static void aSlowSpinAtAnUnlockedHelmKeepsTurning(GameTestHelper helper) {
        double rate = 0.2;
        withDeck(helper, new BlockPos(4_800, 230, 0), null, new Quaterniond(), (level, top) -> {
            level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
            level.setBlock(top.east(), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            ((GyroscopeBlockEntity) level.getBlockEntity(top.east())).energy().receiveEnergy(Integer.MAX_VALUE, false);
        }, deck -> {
            ServerLevel space = space(helper);
            HelmBlockEntity helm = null;
            for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                    helm = found;
                }
            }
            helper.assertTrue(helm != null, "no Helm aboard");
            Vec3 seat = deck.world(deck.top());
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
            helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
            pilot.setData(ModAttachments.FLIGHT_SETTINGS, FlightSettings.DEFAULT.withDampener(false).withRcsLock(false));
            pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
            HelmBlockEntity seated = helm;
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, rate, 0));
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, start));
                double expected = rate * TICKS / 20.0;
                boolean flown = seated.pilot() != null && seated.pilot().getUUID().equals(pilot.getUUID());
                String facts = String.format(Locale.ROOT, "turned %.4f of %.4f rad, kept %d times, pilot still seated %s", turned, expected, kept(deck), flown);
                VoidReclaimer.LOGGER.info("KEEPER helm spin: {}", facts);
                TestPlayers.remove(pilot);
                deck.remove(space);
                helper.assertTrue(flown && Math.abs(turned - expected) <= 0.01 * expected, "a slow spin at an unlocked Helm stopped or slowed: " + facts);
                helper.succeed();
            });
        });
    }

    /** What the test listener heard of {@code deck} coming to rest since it had heard {@code from} of any ship. */
    private static java.util.List<com.voidreclaimer.api.event.ShipRestedEvent> restsOf(HeldDecks.Deck deck, int from) {
        var all = TestEventListeners.SHIP_RESTS;
        return all.subList(Math.min(from, all.size()), all.size()).stream().filter(rest -> rest.getShip().equals(deck.ship().getUniqueId())).toList();
    }

    private static String describe(java.util.List<com.voidreclaimer.api.event.ShipRestedEvent> rests) {
        return rests.stream().map(rest -> String.format(Locale.ROOT, "[drift %s, spin %s]", rest.getLinear(), rest.getAngular())).toList().toString();
    }

    /**
     * A slow spin an addon lets rest ({@code ShipKeepMovingEvent} cancelled) comes to rest when Sable puts it to sleep, and the addons are
     * told once ({@code ShipRestedEvent}), with the spin it had.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_rested")
    public static void aShipLetRestIsToldItCameToRest(GameTestHelper helper) {
        withDeck(helper, new BlockPos(4_400, 230, 0), TestEventListeners.LET_REST, deck -> {
            // Only what comes after it is set spinning: a deck just built may settle first.
            int from = TestEventListeners.SHIP_RESTS.size();
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                var rests = restsOf(deck, from);
                String facts = String.format(Locale.ROOT, "came to rest %d times %s, kept %d times", rests.size(), describe(rests), kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER rested: {}", facts);
                helper.assertTrue(rests.size() == 1 && Math.abs(rests.get(0).getAngular().y - 0.05) < 0.005 && rests.get(0).getLinear().length() < 1.0E-3,
                        "a ship let rest comes to rest once, told the spin it had: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    /** A slow spin kept moving by the keeper never comes to rest, though Sable puts it to sleep again and again. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_keeper_rested")
    public static void aShipKeptMovingNeverComesToRest(GameTestHelper helper) {
        withDeck(helper, new BlockPos(4_500, 230, 0), TestEventListeners.WATCH_REST, deck -> {
            // Only what comes after it is set spinning: a deck just built may settle first.
            int from = TestEventListeners.SHIP_RESTS.size();
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.05, 0));
            ticks(helper, 0, TICKS, tick -> {}, () -> {
                var rests = restsOf(deck, from);
                String facts = String.format(Locale.ROOT, "came to rest %d times %s, kept %d times", rests.size(), describe(rests), kept(deck));
                VoidReclaimer.LOGGER.info("KEEPER never rested: {}", facts);
                helper.assertTrue(rests.isEmpty() && kept(deck) > 0, "a ship kept moving came to rest: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }
}
