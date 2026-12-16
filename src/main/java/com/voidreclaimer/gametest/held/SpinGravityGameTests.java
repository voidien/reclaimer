package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** Spin gravity (held bodies plan, Phase 5, part one): a spinning ship throws the loose things aboard it outward. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpinGravityGameTests {
    private SpinGravityGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE));
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(Vec3.ZERO);
        return item;
    }

    private static double fromAxis(Vec3 at, Vec3 centre) {
        return Math.hypot(at.x - centre.x, at.z - centre.z);
    }

    /**
     * A deck with a mast, level in the world. At rest an item floating beside the mast stays where it is. Spun about its up at one
     * radian a second, the item is thrown outward from the mast, and an item above the ship's bounds is left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinningShipThrowsWhatIsAboardOutward(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_400, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 centre = deck.world(deck.local(0.0, 2.5, 0.0));
                ItemEntity aboard = item(space, deck.world(deck.local(2.5, 2.5, 0.0)));
                ItemEntity over = item(space, deck.world(deck.local(2.5, 14.0, 0.0)));
                Vec3 aboardStart = aboard.position();
                Vec3 overStart = over.position();
                Runnable clean = () -> {
                    aboard.discard();
                    over.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(10, () -> {
                    double atRest = aboard.position().distanceTo(aboardStart);
                    HeldDecks.setMoving(deck, 1.0, Vec3.ZERO);
                    helper.runAfterDelay(30, () -> {
                        double thrown = fromAxis(aboard.position(), centre) - fromAxis(aboardStart, centre);
                        double rose = Math.abs(aboard.getY() - aboardStart.y);
                        double overMoved = over.position().distanceTo(overStart);
                        clean.run();
                        helper.assertTrue(atRest < 0.01, "an item aboard a ship at rest moved " + atRest);
                        helper.assertTrue(thrown > 1.0, "the spinning ship threw the item outward by " + thrown);
                        helper.assertTrue(rose < 0.05, "the item moved " + rose + " along the ship's axis");
                        helper.assertTrue(overMoved < 0.01, "an item above the ship's bounds moved " + overMoved);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * The same deck and mast tilted 45 degrees, spun about its own up: an item beside the mast is thrown outward, and one off its axis
     * three blocks under the deck, past its blocks but inside the square-to-the-world box Sable finds the ship by, is left alone
     * (2026-11-28: it was thrown too).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTiltedSpinningShipLeavesWhatIsPastItsBlocksAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateZ(Math.toRadians(45)), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                ItemEntity aboard = item(space, deck.world(deck.local(2.5, 2.5, 0.0)));
                ItemEntity past = item(space, deck.world(deck.local(0.0, -3.0, 2.0)));
                Vec3 aboardStart = aboard.position();
                Vec3 pastStart = past.position();
                helper.runAfterDelay(10, () -> {
                    HeldDecks.setMoving(deck, 1.0, Vec3.ZERO);
                    helper.runAfterDelay(30, () -> {
                        Vec3 out = aboard.position().subtract(aboardStart);
                        double thrown = out.subtract(up.scale(out.dot(up))).length();
                        double pastMoved = past.position().distanceTo(pastStart);
                        aboard.discard();
                        past.discard();
                        deck.remove(space);
                        helper.assertTrue(thrown > 1.0, "the tilted spinning ship threw the item beside its mast by " + thrown);
                        helper.assertTrue(pastMoved < 0.01, "an item past the tilted ship's blocks, inside the box square to the world, moved " + pastMoved);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Part two: what a client goes by. On a deck spinning steadily, the spin read from the poses this side has seen
     * ({@code ShipMotion.spin}) is Sable's own, the point the pose turns on is the centre of mass, and so the pull worked out from
     * poses ({@code SpinFields.fromPoses}) is the server's. A ship nobody watched has no history and pulls nothing that way.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theSpinReadFromPosesIsTheShipsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_600, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateZ(Math.toRadians(25)), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                // Off to one side, so the centre of mass is not the middle of the plot.
                level.setBlock(top.offset(3, 0, 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(3, 1, 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                Vec3 beside = deck.world(deck.local(0.0, 9.0, 0.0));
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, beside.x, beside.y, beside.z);
                Vec3 unwatched = com.voidreclaimer.space.SpinFields.fromPoses(space, deck.ship(), deck.world(deck.local(2.5, 2.5, 0.0)), 0.1);
                HeldDecks.setMoving(deck, 0.8, Vec3.ZERO);
                // Fewer ticks than the history's window, so the time between the poses is what was really seen.
                watch(helper, player, 12, () -> {
                    var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                    org.joml.Vector3d real = handle.getAngularVelocity(new org.joml.Vector3d());
                    Vec3 read = com.voidreclaimer.body.ShipMotion.spin(space, deck.ship());
                    var middle = deck.ship().getMassTracker().getCenterOfMass();
                    Vec3 mass = deck.ship().logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
                    Vec3 turnsOn = com.voidreclaimer.space.SpinFields.turnsOn(deck.ship());
                    Vec3 at = deck.world(deck.local(2.5, 2.5, 0.0));
                    Vec3 servers = com.voidreclaimer.space.SpinFields.pull(space, at);
                    Vec3 fromPoses = com.voidreclaimer.space.SpinFields.fromPoses(space, deck.ship(), at, 0.1);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(unwatched.equals(Vec3.ZERO), "a ship with no history here pulled " + unwatched);
                    helper.assertTrue(real.length() > 0.5, "the deck does not spin: " + real);
                    helper.assertTrue(read.distanceTo(new Vec3(real.x, real.y, real.z)) < 0.02 * real.length(), "the spin read from poses is " + read + ", Sable's " + real);
                    helper.assertTrue(turnsOn.distanceTo(mass) < 0.01, "the pose turns on " + turnsOn + ", the centre of mass is " + mass);
                    helper.assertTrue(servers.length() > 0.001 && fromPoses.distanceTo(servers) < 0.05 * servers.length(),
                            "the pull from poses is " + fromPoses + ", the server's " + servers);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Part 5.2b: a deck with a wall around its edge, spun about its up. A pig floating over the deck is taken into the ship's frame with
     * its up toward the axis, as it is in the world: at rest, so in the ship's frame it drifts against the spin while it falls outward,
     * meets a wall and stands on it as on a floor (which wall is the drift's business). Spun down under the threshold, it is let go.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "hold_bodies_on")
    public static void aSpinningShipHoldsAPigToItsRim(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_800, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                // A wall on all four edges: the centre of mass stays over the middle, and a thing drifting round the rim meets one.
                for (int side : new int[] {-4, 4}) {
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(side, 0, -4), top.offset(side, 3, 4))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, side), top.offset(3, 3, side))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.world(deck.local(2.0, 1.5, 0.0));
                var pig = net.minecraft.world.entity.EntityType.PIG.create(space);
                pig.moveTo(start.x, start.y, start.z, 0f, 0f);
                pig.goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                Runnable clean = () -> {
                    com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                    com.voidreclaimer.space.hold.Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(5, () -> {
                    boolean heldAtRest = com.voidreclaimer.space.hold.Holds.isHeld(pig);
                    // 2.5 rad/s: two blocks out that pulls 39% of normal, over the quarter that takes a body.
                    HeldDecks.setMoving(deck, 2.5, Vec3.ZERO);
                    helper.runAfterDelay(100, () -> {
                        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(pig);
                        String facts = hold == null ? "not held, at " + deck.ship().logicalPose().transformPositionInverse(pig.position())
                                : "held by " + (hold.ship.equals(deck.ship().getUniqueId()) ? "the deck" : "another frame") + ", up " + hold.up
                                        + ", feet " + hold.feet + ", standing " + hold.grounded;
                        // On a wall: its up level and toward the axis, its feet on that wall's inner face, 3.5 out from the middle. Its
                        // exact up is toward the axis, so off the wall's middle it tilts, its box meets the wall corner first and its
                        // middle rests that much higher (as on a tilted deck, Holds.BOOTS_REACH): half its width by the tilt. The drift
                        // usually carries it into a corner of this square room, the furthest place from the axis, where it keeps its
                        // face (HoldRule.spinUp) and stands tilted 45 degrees against both walls: measured 0.49 over, so 0.05 is allowed.
                        Vec3 out = hold == null ? Vec3.ZERO : hold.feet.subtract(deck.local(0.0, 0.0, 0.0));
                        double far = hold == null ? 0.0 : -out.dot(Vec3.atLowerCornerOf(hold.up.getNormal()));
                        double aside = Math.sqrt(Math.max(0.0, out.x * out.x + out.z * out.z - far * far));
                        double rise = 3.5 - far;
                        boolean onTheRim = hold != null && hold.ship.equals(deck.ship().getUniqueId()) && hold.up.getAxis().isHorizontal() && hold.grounded
                                && rise >= -0.02 && rise <= 0.05 + pig.getBbWidth() / 2.0 * aside / Math.max(far, 1.0);
                        String seen = facts + ", " + rise + " over the wall, " + aside + " aside";
                        var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                        org.joml.Vector3d spin = handle.getAngularVelocity(new org.joml.Vector3d());
                        handle.addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(spin).mul(-0.97));
                        helper.runAfterDelay(10, () -> {
                            boolean stillHeld = com.voidreclaimer.space.hold.Holds.isHeld(pig);
                            clean.run();
                            helper.assertTrue(!heldAtRest, "a pig over a deck at rest, with no field, was held");
                            helper.assertTrue(onTheRim, "the spinning deck did not stand the pig on a wall of its rim: " + seen);
                            helper.assertTrue(!stillHeld, "the pig is still held with the deck spun down under the threshold");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * The spin mark: a pig the spin stands on the rim is marked so on the server, a player who sees it is told (a word of the mark alone
     * among them), {@code debug held} names the spin, and only a marked hold takes its up from the spin ({@code Holds.refreshUp}): with
     * the mark off, a hold no field of its frame reaches keeps the up it has.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "hold_bodies_on")
    public static void aBodyTheSpinHoldsIsMarkedAndItsClientsTold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_200, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int side : new int[] {-4, 4}) {
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(side, 0, -4), top.offset(side, 3, 4))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, side), top.offset(3, 3, side))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            net.minecraft.server.level.ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 12.0, pos.getZ() + 0.5);
            TestPlayers.Recorder told = TestPlayers.record(near, com.voidreclaimer.network.HeldStatePayload.TYPE);
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.world(deck.local(2.0, 1.5, 0.0));
                var pig = net.minecraft.world.entity.EntityType.PIG.create(space);
                pig.moveTo(start.x, start.y, start.z, 0f, 0f);
                pig.goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                helper.runAfterDelay(5, () -> {
                    HeldDecks.setMoving(deck, 2.5, Vec3.ZERO);
                    helper.runAfterDelay(100, () -> {
                        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(pig);
                        java.util.List<com.voidreclaimer.network.HeldStatePayload> about = told.all(com.voidreclaimer.network.HeldStatePayload.class).stream()
                                .filter(payload -> payload.entity() == pig.getId()).toList();
                        com.voidreclaimer.network.HeldStatePayload last = about.isEmpty() ? null : about.get(about.size() - 1);
                        boolean marked = hold != null && hold.spin && !hold.boots;
                        boolean markTold = about.stream().anyMatch(payload -> payload.markOnly() && payload.spin());
                        boolean lastSays = last != null && last.held() && last.spin() && !last.boots();
                        String read = String.join(" | ", com.voidreclaimer.space.hold.HoldReadout.lines(pig));
                        // Only a marked hold takes its up from the spin. In its corner the pig's exact up is well off its face's axis.
                        Vec3 axis = hold == null ? Vec3.ZERO : hold.upVector();
                        Vec3 exact = hold == null ? Vec3.ZERO : hold.exactUp;
                        Vec3 unmarked = Vec3.ZERO;
                        Vec3 again = Vec3.ZERO;
                        if (hold != null) {
                            hold.spin = false;
                            hold.exactUp = axis;
                            com.voidreclaimer.space.hold.Holds.refreshUp(pig, hold);
                            unmarked = hold.exactUp;
                            hold.spin = true;
                            com.voidreclaimer.space.hold.Holds.refreshUp(pig, hold);
                            again = hold.exactUp;
                        }
                        String facts = "hold " + (hold == null ? "none" : "spin " + hold.spin + ", boots " + hold.boots + ", exact up " + exact + ", face " + axis)
                                + "; " + about.size() + " told, last " + last + "; unmarked up " + unmarked + ", marked up " + again;
                        com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                        com.voidreclaimer.space.hold.Holds.release(pig);
                        pig.discard();
                        TestPlayers.remove(near);
                        deck.remove(space);
                        helper.assertTrue(marked, "the pig the spin holds is not marked so: " + facts);
                        helper.assertTrue(markTold, "no word of the mark alone reached the player: " + facts);
                        helper.assertTrue(lastSays, "the last word to the player does not say the spin holds it: " + facts);
                        helper.assertTrue(read.contains("by the ship's spin"), "debug held does not name the spin: " + read);
                        helper.assertTrue(exact.distanceTo(axis) > 0.05, "the pig's up is along its face, so the test shows nothing: " + facts);
                        helper.assertTrue(unmarked.distanceTo(axis) < 1.0E-9, "an unmarked hold took its up from the spin: " + facts);
                        helper.assertTrue(again.distanceTo(exact) < 0.05, "a marked hold did not take its up from the spin: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A ring stopping (IDEA-003, row {@code n1207a-ring-stop}): a walled deck spun at 2.5 radians a second holds a pig to its rim by the
     * spin, and a Mech with its thrusters off on the deck floor, two blocks out, by its Mag Boots: they rank above the spin's pull
     * ({@code Holds.decide}), so it keeps the floor and its face though the spin alone would take it to a wall. Spun down bit by bit to
     * a stop, the pig is let go while the ring still turns, once the pull falls under the hold's keep, and drifts (no fall toward the
     * world's down); the booted Mech keeps its spot on the deck all the way.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "hold_bodies_on")
    public static void aStoppingRingLetsTheUnbootedGoAndTheBootedKeepTheDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_200, 230, 3_600);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int side : new int[] {-4, 4}) {
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(side, 0, -4), top.offset(side, 3, 4))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, side), top.offset(3, 3, side))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.world(deck.local(2.0, 1.5, 0.0));
                var pig = net.minecraft.world.entity.EntityType.PIG.create(space);
                pig.moveTo(start.x, start.y, start.z, 0f, 0f);
                pig.goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                Vec3 at = deck.world(deck.local(0.0, 0.2, -2.0));
                net.minecraft.server.level.ServerPlayer mech = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Runnable clean = () -> {
                    com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                    com.voidreclaimer.space.hold.Holds.release(pig);
                    com.voidreclaimer.space.hold.Holds.release(mech);
                    pig.discard();
                    TestPlayers.remove(mech);
                    deck.remove(space);
                };
                com.voidreclaimer.body.Bodies.store(mech, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                mech.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS,
                        mech.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
                com.voidreclaimer.space.hold.Holds.decide(mech);
                com.voidreclaimer.space.hold.Hold booted = com.voidreclaimer.space.hold.Holds.of(mech);
                if (booted == null || !booted.boots) {
                    clean.run();
                    helper.fail("the Mech's boots did not take it on the deck at rest");
                    return;
                }
                // Settled on the floor at rest, then spun: two blocks out the spin pulls 39% of normal, over the quarter that takes a body.
                ringTicks(helper, 0, 20, t -> bootStep(mech), () -> {
                    Vec3 spot = booted.feet;
                    HeldDecks.setMoving(deck, 2.5, Vec3.ZERO);
                    String[] spinning = {null};
                    ringTicks(helper, 0, 100, t -> bootStep(mech), () -> {
                        com.voidreclaimer.space.hold.Hold pigHold = com.voidreclaimer.space.hold.Holds.of(pig);
                        boolean pigBySpin = pigHold != null && pigHold.spin && pigHold.up.getAxis().isHorizontal();
                        boolean mechByBoots = com.voidreclaimer.space.hold.Holds.of(mech) == booted && booted.boots && !booted.spin
                                && booted.up == net.minecraft.core.Direction.UP;
                        spinning[0] = "pig " + (pigHold == null ? "free" : "held, spin " + pigHold.spin + ", up " + pigHold.up)
                                + "; Mech " + (com.voidreclaimer.space.hold.Holds.of(mech) == booted ? "same hold" : "another hold or free")
                                + ", boots " + booted.boots + ", spin " + booted.spin + ", up " + booted.up + ", slipped " + booted.feet.distanceTo(spot);
                        if (!pigBySpin || !mechByBoots) {
                            clean.run();
                            helper.fail("while the ring spins, the pig is not held by the spin to a wall or the Mech not by its boots to the floor: " + spinning[0]);
                            return;
                        }
                        // Spun down: a tenth of its spin off every other tick, until a stop.
                        double[] letGoAt = {-1.0};
                        double[] letGoY = {0.0};
                        double[] mostSlip = {0.0};
                        boolean[] mechKept = {true};
                        ringTicks(helper, 0, 80, t -> {
                            var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                            org.joml.Vector3d spin = handle.getAngularVelocity(new org.joml.Vector3d());
                            if (t % 2 == 0) {
                                double slow = spin.length() < 0.2 ? -1.0 : -0.1;
                                handle.addLinearAndAngularVelocity(new org.joml.Vector3d(), new org.joml.Vector3d(spin).mul(slow));
                            }
                            bootStep(mech);
                            if (letGoAt[0] < 0.0 && !com.voidreclaimer.space.hold.Holds.isHeld(pig)) {
                                letGoAt[0] = spin.length();
                                letGoY[0] = pig.getY();
                            }
                            mechKept[0] &= com.voidreclaimer.space.hold.Holds.of(mech) == booted && booted.boots;
                            mostSlip[0] = Math.max(mostSlip[0], booted.feet.distanceTo(spot));
                        }, () -> {
                            double spinLeft = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship())
                                    .getAngularVelocity(new org.joml.Vector3d()).length();
                            boolean pigFree = !com.voidreclaimer.space.hold.Holds.isHeld(pig);
                            double fell = letGoY[0] - pig.getY();
                            String facts = String.format(java.util.Locale.ROOT,
                                    "pig let go at %.2f rad/s, %.3f lower since, free now %b; Mech kept %b, most slip %.4f, standing %b; spin left %.3f; before: %s",
                                    letGoAt[0], fell, pigFree, mechKept[0], mostSlip[0], booted.grounded, spinLeft, spinning[0]);
                            VoidReclaimer.LOGGER.info("RING stop: {}", facts);
                            clean.run();
                            helper.assertTrue(spinLeft < 1.0E-3, "the ring did not stop: " + facts);
                            helper.assertTrue(letGoAt[0] > 0.5, "the pig was not let go while the ring still turned fast, once the pull fell under the hold's keep: " + facts);
                            helper.assertTrue(pigFree, "the pig is held again after the ring stopped: " + facts);
                            helper.assertTrue(Math.abs(fell) < 0.5, "the pig let go fell toward the world's down instead of drifting: " + facts);
                            helper.assertTrue(mechKept[0] && booted.grounded, "the booted Mech lost the deck as the ring stopped: " + facts);
                            helper.assertTrue(mostSlip[0] < 0.05, "the booted Mech slid on the deck as the ring stopped: " + facts);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Runs {@code each} once a tick for {@code ticks} ticks, a new task each tick, then {@code done}. */
    private static void ringTicks(GameTestHelper helper, int at, int ticks, java.util.function.IntConsumer each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> ringTicks(helper, at + 1, ticks, each, done));
    }

    /** A test player's tick as the game would run it: the hold rule (posted in the entity tick event a test player skips), its tick, its move. */
    private static void bootStep(net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.space.hold.Holds.decide(player);
        player.doTick();
        com.voidreclaimer.space.hold.Holds.travel(player);
    }

    /**
     * {@code debug spin}: sets a tilted deck turning about its own up, whatever it turned at before, and about another of its axes;
     * reads the rate and the pull where you stand as {@code SpinFields} gives it; takes the nearest vessel when you are in none, and
     * none from too far.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void debugSpinSetsAndReadsAShipsSpin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateZ(Math.toRadians(25)), (level, top) -> {
                // A column, so the point aboard (3 out, half a block up) is inside the ship's blocks' bounds (SpinFields.within).
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 aboard = deck.world(deck.local(3.0, 0.5, 0.0));
                Vec3 beside = deck.world(deck.local(0.0, 30.0, 0.0));
                Vec3 far = deck.world(deck.local(0.0, 200.0, 0.0));
                String atRest = String.join(" | ", com.voidreclaimer.debug.SpinReadout.lines(space, aboard));
                boolean nearest = com.voidreclaimer.debug.SpinReadout.pick(space, beside) == deck.ship();
                boolean tooFar = com.voidreclaimer.debug.SpinReadout.pick(space, far) == null;
                HeldDecks.setMoving(deck, 0.3, Vec3.ZERO);
                boolean set = com.voidreclaimer.debug.SpinReadout.set(space, aboard, 0.6, net.minecraft.core.Direction.Axis.Y) == deck.ship();
                helper.runAfterDelay(5, () -> {
                    var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                    org.joml.Vector3d real = handle.getAngularVelocity(new org.joml.Vector3d());
                    Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                    Vec3 here = deck.world(deck.local(3.0, 0.5, 0.0));
                    double pull = com.voidreclaimer.space.SpinFields.pull(space, here).length();
                    String turning = String.join(" | ", com.voidreclaimer.debug.SpinReadout.lines(space, here));
                    com.voidreclaimer.debug.SpinReadout.set(space, here, -0.4, net.minecraft.core.Direction.Axis.X);
                    helper.runAfterDelay(5, () -> {
                        org.joml.Vector3d other = handle.getAngularVelocity(new org.joml.Vector3d());
                        Vec3 side = deck.ship().logicalPose().transformNormal(new Vec3(1, 0, 0)).normalize();
                        deck.remove(space);
                        VoidReclaimer.LOGGER.info("debug spin: {} / {}", atRest, turning);
                        helper.assertTrue(atRest.contains("not turning"), "a deck at rest read: " + atRest);
                        helper.assertTrue(nearest && tooFar, "the nearest vessel was not taken from 30 blocks, or one was from 200: " + nearest + ", " + tooFar);
                        helper.assertTrue(set && new Vec3(real.x, real.y, real.z).distanceTo(up.scale(0.6)) < 0.03, "set to 0.6 about its up, it turns at " + real + ", up " + up);
                        helper.assertTrue(pull > 0.0 && turning.contains("turning 0.6") && turning.contains(String.format(java.util.Locale.ROOT, "pull %.4f", pull)),
                                "the readout does not give the rate and the pull " + pull + ": " + turning);
                        helper.assertTrue(new Vec3(other.x, other.y, other.z).distanceTo(side.scale(-0.4)) < 0.03, "set to -0.4 about its x, it turns at " + other + ", x " + side);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Gravity sync PR 3 (i084): a player near a vessel is sent its spin as Sable has it and the point it turns on in its own blocks (the
     * centre of mass), once when it comes (an empty list: nothing turns yet), again when the spin is set, not again while it holds
     * steady, and a list without the vessel once it turns too slowly to pull; a client given the list pulls as the server does
     * ({@code SpinFields.fromSent}).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPlayerIsSentTheSpinOfAVesselNearIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(339_200, 230, 6_200);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateZ(Math.toRadians(25)), (level, top) -> {
                // A column, so the point aboard (3 out, half a block up) is inside the ship's blocks' bounds (SpinFields.within).
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 beside = deck.world(deck.local(0.0, 30.0, 0.0));
                var player = TestPlayers.survivalInDeepSpace(helper, beside.x, beside.y, beside.z);
                var told = TestPlayers.record(player, com.voidreclaimer.network.ShipSpinsPayload.TYPE);
                java.util.function.Function<Integer, java.util.List<com.voidreclaimer.space.SpinSync.Spin>> list =
                        index -> told.all(com.voidreclaimer.network.ShipSpinsPayload.class).get(index).spins();
                Runnable clean = () -> {
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                java.util.function.BiConsumer<Boolean, String> check = (ok, message) -> {
                    if (!ok) {
                        clean.run();
                        helper.fail(message);
                    }
                };
                helper.runAfterDelay(3, () -> {
                    check.accept(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) == 1 && list.apply(0).isEmpty(), "a player near a deck at rest was not sent one empty list: " + told);
                    Vec3 aboard = deck.world(deck.local(3.0, 0.5, 0.0));
                    com.voidreclaimer.debug.SpinReadout.set(space, aboard, 0.6, net.minecraft.core.Direction.Axis.Y);
                    helper.runAfterDelay(3, () -> {
                        check.accept(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) == 2 && list.apply(1).size() == 1, "set turning, the player was sent " + told.all(com.voidreclaimer.network.ShipSpinsPayload.class).subList(1, told.count(com.voidreclaimer.network.ShipSpinsPayload.class)));
                        int sent = told.count(com.voidreclaimer.network.ShipSpinsPayload.class);
                        helper.runAfterDelay(10, () -> {
                            check.accept(!list.apply(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) - 1).isEmpty(), "the deck turning at 0.6 was left out of the last list: " + told.all(com.voidreclaimer.network.ShipSpinsPayload.class).subList(sent, told.count(com.voidreclaimer.network.ShipSpinsPayload.class)));
                            var spin = list.apply(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) - 1).get(0);
                            org.joml.Vector3d real = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getAngularVelocity(new org.joml.Vector3d());
                            var middle = deck.ship().getMassTracker().getCenterOfMass();
                            Vec3 at = deck.world(deck.local(3.0, 0.5, 0.0));
                            Vec3 servers = com.voidreclaimer.space.SpinFields.pull(space, at);
                            Vec3 clients = com.voidreclaimer.space.SpinFields.fromSent(spin, deck.ship(), at, com.voidreclaimer.Config.SPIN_GRAVITY_THRESHOLD.get());
                            check.accept(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) == sent, "a steady spin was sent " + (told.count(com.voidreclaimer.network.ShipSpinsPayload.class) - sent) + " more times in 10 ticks: " + told.all(com.voidreclaimer.network.ShipSpinsPayload.class).subList(sent, told.count(com.voidreclaimer.network.ShipSpinsPayload.class)));
                            check.accept(spin.ship().equals(deck.ship().getUniqueId()) && spin.spin().distanceTo(new Vec3(real.x, real.y, real.z)) < 0.01,
                                    "the deck was sent as " + spin + ", Sable's spin is " + real);
                            check.accept(spin.centre().equals(new Vec3(middle.x(), middle.y(), middle.z())), "the centre sent " + spin.centre() + " is not the centre of mass " + middle);
                            check.accept(servers.length() > 0.001 && clients.distanceTo(servers) < 0.01 * servers.length(),
                                    "a client with the list pulls " + clients + ", the server " + servers);
                            com.voidreclaimer.debug.SpinReadout.set(space, at, 0.05, net.minecraft.core.Direction.Axis.Y);
                            helper.runAfterDelay(3, () -> {
                                clean.run();
                                helper.assertTrue(told.count(com.voidreclaimer.network.ShipSpinsPayload.class) == sent + 1 && list.apply(sent).isEmpty(),
                                        "turning too slowly to pull, the deck was not left out of one more list: " + told.all(com.voidreclaimer.network.ShipSpinsPayload.class).subList(sent, told.count(com.voidreclaimer.network.ShipSpinsPayload.class)));
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /** Watches the ships near {@code player} for {@code ticks} ticks, as a body's own tick does, then runs {@code then}. */
    private static void watch(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, int ticks, Runnable then) {
        com.voidreclaimer.body.ShipMotion.watch(player);
        if (ticks <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> watch(helper, player, ticks - 1, then));
        }
    }
}
