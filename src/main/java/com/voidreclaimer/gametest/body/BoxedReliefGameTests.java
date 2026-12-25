package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyHarm;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.Wedges;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Relief when boxed (the owner's answers in chat of 2026-12-03 on known issue L32): a body whose box is deep in the world's blocks is moved out
 * with its eyes clear too, and relief puts a stuck body where it can move a block along one of the 26 directions, where there is such a spot
 * within eight blocks. A body that only touches its blocks (a deck, a wall, a narrow hole) or a moving ship's is not moved.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class BoxedReliefGameTests {
    private BoxedReliefGameTests() {}

    /** A Mech: scale 1.0, a box 0.6 by 1.8, its eyes 1.62 up. */
    private static ServerPlayer mech(GameTestHelper helper, Vec3 feet) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, feet.x, feet.y, feet.z);
        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
        TestPlayers.endSpawnProtection(player);
        player.refreshDimensions();
        return player;
    }

    /**
     * L32's probe of 2026-11-24, at every feet offset: a Mech held to the world's rock with its up 45 degrees off vertical, in a shaft of radius
     * 0.75 cut along that up, is let go; its box and eyes are in the rock, and relief's looks, a second apart, move it. Then
     * forty quarter-block moves along the up (vanilla's move, as thrust gives) take it out, at least five blocks. Before, at 14 of the 64 offsets,
     * relief set it one block off in a pocket its upright box fits and cannot leave, and the moves took it 0.07 to 0.69 blocks.
     * (The probe's Mech was 0.72 by 2.16 in a shaft of radius 0.9; both are a sixth smaller here, as the Mech is since 2026-12-22.)
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechLetGoInASlantedShaftIsFreedAtEveryOffset(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Vec3 up = new Vec3(1.0, 1.0, 0.0).normalize();
            Wedges.Shape rock = Wedges.rock(pos.offset(-4, -3, -3), pos.offset(10, 6, 3));
            List<String> wedged = new ArrayList<>();
            List<String> misread = new ArrayList<>();
            int[] farLooks = {0};
            int stuckAtLetGo = 0;
            try {
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 8; j++) {
                        Vec3 feet = new Vec3(pos.getX() + i / 8.0, pos.getY() + j / 8.0, pos.getZ() + 0.5);
                        ServerPlayer player = mech(helper, feet);
                        try {
                            Wedges.lay(level, rock.less(Wedges.shaft(feet, 45, 0.75, -1.0, Wedges.OPEN)), Blocks.STONE.defaultBlockState(), 3);
                            Holds.holdInWorld(player, Direction.UP, 0.08, up);
                            player.setPos(player.position());
                            Holds.release(player);
                            stuckAtLetGo += level.noCollision(player) ? 0 : 1;
                            // Relief's looks, a second apart, until one moves it: the near ones, then the wide one of the fifth second.
                            // debug relief's near-look line, read first, must say what the first look then does.
                            String nearLine = BodyHarm.reliefLines(player).get(2);
                            Vec3 letGo = player.position();
                            Vec3 afterNear = null;
                            for (int look = 1; look <= 5 && player.position().equals(letGo); look++) {
                                player.tickCount = look * BodyHarm.RELIEF_TICKS;
                                BodyHarm.relieve(player);
                                afterNear = look == 1 ? player.position() : afterNear;
                            }
                            String told = nearLineTold(nearLine, afterNear.subtract(letGo), farLooks);
                            if (told != null) {
                                misread.add(String.format(Locale.ROOT, "feet +%.3f +%.3f: %s", i / 8.0, j / 8.0, told));
                            }
                            Vec3 from = player.position();
                            for (int move = 0; move < 40; move++) {
                                player.move(MoverType.SELF, up.scale(0.25));
                            }
                            double along = player.position().subtract(from).dot(up);
                            if (along < 5.0) {
                                wedged.add(String.format(Locale.ROOT, "feet +%.3f +%.3f: %.2f blocks out", i / 8.0, j / 8.0, along));
                            }
                        } finally {
                            TestPlayers.remove(player);
                        }
                    }
                }
            } finally {
                Wedges.clear(level, rock, 3);
            }
            helper.assertTrue(stuckAtLetGo == 64, "the shaft should leave every let-go Mech in the rock, as the probe found: " + stuckAtLetGo + " of 64");
            helper.assertTrue(wedged.isEmpty(), wedged.size() + " of 64 Mechs were left wedged: " + String.join("; ", wedged));
            helper.assertTrue(misread.isEmpty(), "debug relief's near-look line did not say what the near look did, at " + misread.size() + " of 64: "
                    + String.join("; ", misread));
            helper.assertTrue(farLooks[0] > 0, "no near look in the shaft found only spots it cannot leave within " + BodyHarm.NEAR_RADIUS
                    + " blocks, so the line that says so is never read");
            helper.succeed();
        });
    }

    private static final java.util.regex.Pattern OFF = java.util.regex.Pattern.compile("(-?\\d+) (-?\\d+) (-?\\d+) off");

    /**
     * Whether {@code debug relief}'s near-look line ({@code line}, read before the look) says what the first near look did ({@code moved}), as
     * null, or what it got wrong: a spot it can leave within {@link BodyHarm#NEAR_RADIUS} is where the body went; a near look that finds only spots
     * it cannot leave there looks out further at once, so the body went to that line's spot, beyond the near radius or one it cannot leave (each
     * such line counted in {@code farLooks}); one that finds no clear spot did not move it.
     */
    private static String nearLineTold(String line, Vec3 moved, int[] farLooks) {
        java.util.regex.Matcher off = OFF.matcher(line);
        BlockPos said = off.find() ? new BlockPos(Integer.parseInt(off.group(1)), Integer.parseInt(off.group(2)), Integer.parseInt(off.group(3))) : null;
        BlockPos went = BlockPos.containing(Math.round(moved.x), Math.round(moved.y), Math.round(moved.z));
        boolean within = said != null && Math.abs(said.getX()) <= BodyHarm.NEAR_RADIUS && Math.abs(said.getY()) <= BodyHarm.NEAR_RADIUS
                && Math.abs(said.getZ()) <= BodyHarm.NEAR_RADIUS;
        if (line.contains("finds no clear spot")) {
            return moved.lengthSqr() < 1.0E-12 ? null : "it says no clear spot, but the look moved it " + went + ": " + line;
        }
        if (said == null || !said.equals(went)) {
            return "the look moved it " + went + ": " + line;
        }
        if (line.contains("the near look's spot")) {
            return within && line.contains("a spot it can leave") ? null : "a near spot beyond the near radius or one it cannot leave: " + line;
        }
        if (line.contains("finds only spots it cannot leave")) {
            farLooks[0]++;
            return !within || line.contains("none it can leave") ? null : "a spot it can leave within the near radius, said to be beyond it: " + line;
        }
        return "not a near-look line: " + line;
    }

    /**
     * A Mech whose feet are half a block deep in a stone floor, its eyes well clear of it, is stuck: relief moves it out, to where it can move on. Before,
     * only a body with its eyes in a block was moved. {@code debug relief} reads the same.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBoxDeepInRockWithItsEyesClearIsMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = mech(helper, new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
            Iterable<BlockPos> floor = BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2));
            try {
                floor.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(!player.isInWall() && !level.noCollision(player), "the Mech's feet should be in the floor and its eyes clear");
                List<String> lines = BodyHarm.reliefLines(player);
                helper.assertTrue(lines.get(0).contains("box deeper than 0.001 in them yes") && lines.get(0).endsWith("so stuck")
                        && lines.get(2).contains("the near look's spot") && lines.get(2).contains("0 1 0 off, a spot it can leave")
                        && lines.get(3).contains("the wide look's spot") && lines.get(3).contains("a spot it can leave"),
                        "debug relief should say it is stuck and has a spot it can leave, on a near look and a wide one: " + lines);
                Vec3 at = player.position();
                player.tickCount = BodyHarm.RELIEF_TICKS;
                BodyHarm.relieve(player);
                helper.assertTrue(level.noCollision(player) && player.position().distanceTo(at) > 0.5, "the Mech was not moved out of the floor: "
                        + at + " to " + player.position());
                helper.assertTrue(player.position().distanceTo(at) < 1.01, "the nearest spot it can leave is a block up: " + at + " to " + player.position());
            } finally {
                floor.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A Mech standing on a deck with its side against a wall, each a ten-thousandth of a block into its box (deeper than a floating-point touch, under
     * the 0.001 that counts), is not moved, on a near look or a wide one.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyOnADeckAgainstAWallIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Iterable<BlockPos> deck = BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, -1, 2));
            Iterable<BlockPos> wall = BlockPos.betweenClosed(pos.offset(1, 0, -2), pos.offset(1, 3, 2));
            notMoved(helper, pos, "a Mech on a deck against a wall", () -> {
                deck.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                wall.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            }, player -> player.setPos(pos.getX() + 1.0 - player.getBbWidth() / 2.0 + 1.0E-4, pos.getY() - 1.0E-4, pos.getZ() + 0.5), () -> {
                deck.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                wall.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            });
        });
    }

    /**
     * A Mech in a hole one block wide and three deep, standing on its floor flush against one wall (0.4 from the other), only touches the rock
     * round it: it is not moved.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyInAOneWideHoleIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Iterable<BlockPos> rock = BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2));
            notMoved(helper, pos, "a Mech in a one-wide hole", () -> rock.forEach(p -> level.setBlock(p,
                    p.getX() == pos.getX() && p.getZ() == pos.getZ() && p.getY() >= pos.getY() ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3)),
                    player -> player.setPos(pos.getX() + player.getBbWidth() / 2.0, pos.getY(), pos.getZ() + 0.5),
                    () -> rock.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3)));
        });
    }

    /** A Mech held on a wall of rock, its upright box in the rock, is the hold's to move: relief leaves it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyHeldOnAWallIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Iterable<BlockPos> wall = BlockPos.betweenClosed(pos.offset(-1, -2, -2), pos.offset(-1, 3, 2));
            notMoved(helper, pos, "a Mech held on a wall", () -> wall.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3)), player -> {
                player.setPos(pos.getX() - 0.1, pos.getY(), pos.getZ() + 0.5);
                Holds.holdInWorld(player, Direction.EAST, 0.08, HoldRule.axis(Direction.EAST));
                player.setPos(player.position());
                helper.assertTrue(Holds.isHeld(player), "the Mech should be held on the wall");
            }, () -> {
                wall.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            });
        });
    }

    /**
     * A Mech on a deck that rises into it at 3 blocks a second, the deck's top up to most of a block into its box with its eyes clear, is not moved:
     * a vessel's blocks count only at its eyes, as before, so relief never shoves a body a ship moves against.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyOnAMovingShipIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_600, 230, 3_300);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 feet = deck.world(deck.local(0.0, 0.0, 0.0));
                ServerPlayer player = mech(helper, feet);
                Runnable tidy = () -> {
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, 3.0, 0.0));
                rising(helper, player, deck, feet, 6, tidy);
            });
        });
    }

    /**
     * A passenger the server has a little behind their ship, their eyes in the wall aft of them while the ship flies on, is not moved for four looks,
     * and is freed on the fifth; on a ship at rest, or eyes in the wall ahead, at once. Before, relief lifted a passenger off the deck as their ship
     * started, and the ship flew out from under them (the two-player run of 2026-12-24).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPassengerBehindTheirShipIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_600, 230, 3_700);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {
                for (int up = 0; up < 4; up++) {
                    for (int z = -3; z <= 3; z++) {
                        level.setBlock(top.offset(-3, up, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        level.setBlock(top.offset(3, up, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            ServerPlayer player = mech(helper, deck.world(deck.local(0.0, 0.0, 0.0)));
            var tracked = com.voidreclaimer.ship.Aboard.trackedBy;
            com.voidreclaimer.ship.Aboard.trackedBy = any -> any == player ? deck.ship() : tracked.apply(any);
            Runnable tidy = () -> {
                com.voidreclaimer.ship.Aboard.trackedBy = tracked;
                TestPlayers.remove(player);
                deck.remove(space);
            };
            // The eyes' square a tenth of a block into the wall behind (the walls' inner faces are 2.5 off the middle), or into the one ahead.
            double in = 2.5 - player.getBbWidth() * 0.4 + 0.1;
            boolean[] moved = new boolean[10];
            Vec3[] speed = new Vec3[1];
            helper.startSequence().thenExecuteAfter(5, () -> moved[0] = lookedAt(player, deck, -in))
                    .thenExecute(() -> HeldDecks.setMoving(deck, 0.0, new Vec3(3.0, 0.0, 0.0)))
                    .thenExecuteAfter(10, () -> {
                        for (int look = 1; look <= 5; look++) {
                            moved[look] = lookedAt(player, deck, -in);
                        }
                        speed[0] = com.voidreclaimer.flight.ShipFrame.speed(player);
                        // Once it has moved the body the count starts again, and so it does after a look relief does not take.
                        for (int look = 1; look <= 4; look++) {
                            moved[8] |= lookedAt(player, deck, -in);
                        }
                        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                        lookedAt(player, deck, -in);
                        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                        moved[9] = lookedAt(player, deck, -in);
                        moved[6] = lookedAt(player, deck, in);
                        // A look that finds the body clear starts the count again.
                        lookedAt(player, deck, -in);
                        lookedAt(player, deck, 0.0);
                        for (int look = 1; look <= 4; look++) {
                            moved[7] |= lookedAt(player, deck, -in);
                        }
                    }).thenExecute(() -> {
                        tidy.run();
                        String looks = java.util.Arrays.toString(moved) + " at " + speed[0] + " a tick";
                        helper.assertTrue(speed[0].x > 0.1, "the body does not fly in the moving deck's frame: " + looks);
                        helper.assertTrue(moved[0], "a body in a wall of a ship at rest should be freed at once: " + looks);
                        helper.assertFalse(moved[1] || moved[2] || moved[3] || moved[4], "a passenger only behind their ship was moved: " + looks);
                        helper.assertTrue(moved[5], "a body still in the wall at the fifth look should be freed: " + looks);
                        helper.assertTrue(moved[6], "a body in the wall ahead of it is not behind its ship, so it should be freed at once: " + looks);
                        helper.assertFalse(moved[8], "the count of looks should start again after relief has moved the body: " + looks);
                        helper.assertFalse(moved[9], "the count of looks should start again after a time relief leaves the body alone: " + looks);
                        helper.assertFalse(moved[7], "the count of looks should start again after a clear one: " + looks);
                        helper.succeed();
                    });
        });
    }

    /** Puts {@code player} on the deck {@code along} blocks forward of its middle, works out its ship's frame, and says whether one near look moves it. */
    private static boolean lookedAt(ServerPlayer player, HeldDecks.Deck deck, double along) {
        Vec3 feet = deck.world(deck.local(along, 0.01, 0.0));
        player.setPos(feet.x, feet.y, feet.z);
        com.voidreclaimer.flight.ShipFrame.tick(player);
        player.tickCount = BodyHarm.RELIEF_TICKS;
        BodyHarm.relieve(player);
        return player.position().distanceToSqr(feet) > 1.0E-6;
    }

    /** Looks at {@code player} once a tick as the deck rises, {@code ticks} times, then checks how far the deck came into its box. */
    private static void rising(GameTestHelper helper, ServerPlayer player, HeldDecks.Deck deck, Vec3 feet, int ticks, Runnable tidy) {
        helper.runAfterDelay(1, () -> {
            player.tickCount = ticks % 2 == 0 ? 0 : BodyHarm.RELIEF_TICKS;
            BodyHarm.relieve(player);
            if (player.position().distanceToSqr(feet) > 1.0E-6) {
                tidy.run();
                helper.fail("relief moved a Mech a ship's deck rose into: " + feet + " to " + player.position());
                return;
            }
            if (ticks > 1) {
                rising(helper, player, deck, feet, ticks - 1, tidy);
                return;
            }
            double into = deck.world(deck.local(0.0, 0.0, 0.0)).y - feet.y;
            tidy.run();
            helper.assertTrue(into > 0.3 && into < 1.5, String.format(Locale.ROOT, "the deck should have risen into the Mech's feet, not past its eyes: %.2f", into));
            helper.succeed();
        });
    }

    /**
     * A pilot getting up from a Helm on the world's blocks stands on the chair's base, 1.25 blocks up, and relief leaves it there, on a near look
     * and a wide one. Set down a block up, as before relief-when-boxed's review (2026-12-03), its box was a quarter of a block in the base, and relief
     * moved every such pilot.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotLeavingAHelmOnTheWorldsBlocksIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_700, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> leavesTheHelm(helper, level, pos, false,
                Vec3.atBottomCenterOf(pos).add(0.0, HelmBlock.BASE_TOP, 0.0)));
    }

    /**
     * A pilot getting up from a Helm in a cabin three blocks tall, where a Mech (1.8 tall, from 1.25 up) has no room on the base, is set down beside the chair
     * on the deck, on its right (the Helm faces north, so east), as vanilla's seats do; relief leaves it there.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotLeavingAHelmUnderALowCeilingIsSetDownBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_800, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> leavesTheHelm(helper, level, pos, true, Vec3.atBottomCenterOf(pos.east())));
    }

    /** A Helm facing north at {@code pos} on a stone deck, under a ceiling three blocks up if {@code ceiling}: a Mech sits in it, gets up, and is looked at. */
    private static void leavesTheHelm(GameTestHelper helper, ServerLevel level, BlockPos pos, boolean ceiling, Vec3 expected) {
        Iterable<BlockPos> deck = BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, -1, 2));
        Iterable<BlockPos> roof = BlockPos.betweenClosed(pos.offset(-2, 3, -2), pos.offset(2, 3, 2));
        notMoved(helper, pos, ceiling ? "a pilot set down beside a Helm under a low ceiling" : "a pilot set down from a Helm", () -> {
            deck.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            if (ceiling) {
                roof.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            }
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
        }, player -> {
            player.setPos(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            helper.assertTrue(level.getBlockEntity(pos) instanceof HelmBlockEntity helm && helm.seat(player) && player.getVehicle() instanceof HelmSeat,
                    "the Mech was not seated at the Helm");
            player.stopRiding();
            helper.assertTrue(player.position().distanceTo(expected) < 1.0E-6, "the pilot was set down at " + player.position() + ", not " + expected);
            helper.assertTrue(level.noBlockCollision(player, player.getBoundingBox().deflate(1.0E-3)), "the pilot was set down in blocks: "
                    + player.getBoundingBox());
        }, () -> {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            deck.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            roof.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
        });
    }

    /**
     * A boat drifted into a Mech's feet on a deck, its eyes clear, is not the world's blocks: the box rule reads blocks only (relief-when-boxed's
     * review, 2026-12-03), so relief does not move the Mech for it, on a near look or a wide one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyABoatPressesIntoIsNotMoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_900, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            Iterable<BlockPos> deck = BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, -1, 2));
            Boat[] boat = new Boat[1];
            notMoved(helper, pos, "a Mech a boat presses into", () -> {
                deck.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                boat[0] = new Boat(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.assertTrue(level.addFreshEntity(boat[0]), "the boat was not added");
            }, player -> {
                // The boat (1.375 wide) reaches 1.1875 east of the block's west side; the Mech's box starts 0.29 inside it.
                player.setPos(pos.getX() + 0.9 + player.getBbWidth() / 2.0, pos.getY(), pos.getZ() + 0.5);
                helper.assertTrue(!player.isInWall() && !level.noCollision(player) && level.noBlockCollision(player, player.getBoundingBox()),
                        "the boat should be in the Mech's box, and no block");
            }, () -> {
                if (boat[0] != null) {
                    boat[0].discard();
                }
                deck.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            });
        });
    }

    /**
     * A Colossus whose eyes are in a block, in a shaft its trunk just fits, is not set down where its trunk is clear and its arms are deep in the rock
     * (relief-when-boxed's review, 2026-12-03): relief forgets where it was clear, so the flight rules would never pull it out. Every spot within
     * the near look's three blocks where its trunk is clear leaves its arms in the rock, so the near look moves nothing and {@code debug relief}
     * says so; the wide look sets it above the rock.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aColossusIsNotSetDownWithItsArmsInRock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_950, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            TestPlayers.endSpawnProtection(player);
            // A hair under scale 5, so its trunk (2.994 wide) never touches the walls of a shaft three blocks wide whatever a float width of 3 rounds to;
            // its arms, which the body's own scale places, still reach 2.2 blocks out.
            player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(0.99);
            player.refreshDimensions();
            // Rock round a shaft three blocks square, open to the space above it; one block in the shaft at the Colossus's eyes.
            Wedges.Shape rock = Wedges.rock(pos.offset(-7, -12, -7), pos.offset(7, 4, 7))
                    .less(Wedges.slot(Vec3.atCenterOf(pos), 0, 1, 1, -Wedges.OPEN, Wedges.OPEN));
            BlockPos eyeBlock = pos.above(8);
            try {
                Wedges.lay(level, rock, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(eyeBlock, Blocks.STONE.defaultBlockState(), 3);
                double armsAtStart = BoxCollision.overlap(player);
                helper.assertTrue(player.getBbWidth() > 2.9f && player.isInWall() && armsAtStart >= ServerFlightHandler.DEEP_OVERLAP,
                        "the Colossus should start with its eyes in the block and its arms deep in the rock: width " + player.getBbWidth() + ", arms " + armsAtStart);
                List<String> lines = BodyHarm.reliefLines(player);
                Vec3 at = player.position();
                player.tickCount = BodyHarm.RELIEF_TICKS;
                BodyHarm.relieve(player);
                helper.assertTrue(player.position().equals(at), "the near look set the Colossus down at " + player.position().subtract(at) + " off, its arms "
                        + BoxCollision.overlap(player) + " deep in the rock");
                player.tickCount = 0;
                BodyHarm.relieve(player);
                double arms = BoxCollision.overlap(player);
                helper.assertTrue(!player.position().equals(at) && level.noCollision(player) && arms < ServerFlightHandler.DEEP_OVERLAP,
                        "the wide look should set the Colossus clear, arms and all: " + player.position().subtract(at) + " off, arms " + arms + " deep");
                helper.assertTrue(lines.get(2).contains("the near look (each second) finds no clear spot within 3 blocks"),
                        "debug relief should have said the near look finds nowhere to put it: " + lines);
            } finally {
                Wedges.clear(level, rock, 3);
                level.setBlock(eyeBlock, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A Mech buried in rock whose nearest clear spot, a block east, is a pocket two blocks high whose only way out runs into a vessel's hull (a column of iron
     * assembled as a ship, against the rock's face) is not set down in that pocket: relief sweeps a spot's way out against the vessels near it
     * too, so it picks a spot the Mech can leave. Before, the sweep saw the world's blocks only, took the pocket, and the Mech was wedged between
     * the rock and the hull (known issue relief-when-boxed).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPocketWhoseWayOutIsAHullIsNotWhereReliefPutsABody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_100, 120, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck hull = HeldDecks.column(space, pos.east(2), 3);
            Wedges.Shape rock = Wedges.rock(pos.offset(-3, -3, -3), pos.offset(1, 5, 3)).less(Wedges.slot(Vec3.atCenterOf(pos.east()), 0, 0, 0, 0, 1));
            Wedges.lay(space, rock, Blocks.STONE.defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = mech(helper, Vec3.atBottomCenterOf(pos));
                try {
                    Vec3 at = player.position();
                    helper.assertTrue(!space.noCollision(player), "the Mech should be buried in the rock");
                    player.tickCount = BodyHarm.RELIEF_TICKS;
                    BodyHarm.relieve(player);
                    Vec3 moved = player.position().subtract(at);
                    helper.assertTrue(moved.distanceToSqr(new Vec3(1.0, 0.0, 0.0)) > 1.0E-6, "relief set the Mech in the pocket whose way out is the hull: "
                            + BodyHarm.reliefLines(player));
                    helper.assertTrue(moved.lengthSqr() > 1.0E-6 && space.noCollision(player) && !BodyHarm.inVessel(space, player.getBoundingBox()),
                            "relief should have set the Mech clear elsewhere, moved " + moved + "; " + BodyHarm.reliefLines(player));
                } finally {
                    Wedges.clear(space, rock, 3);
                    TestPlayers.remove(player);
                    hull.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /**
     * {@link HeldDecks#column} stands {@code height} blocks of hull up from its cell and no more, lined up with the world's cells, with the
     * deck's top at the column's top face: the relief test above leans on each of those.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHeldDecksColumnFillsItsCellsAndNoMore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_140, 120, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            HeldDecks.Deck column = HeldDecks.column(space, pos, 3);
            // As the relief test above: a few ticks for the new ship's pose and boxes to settle where it was built.
            helper.runAfterDelay(5, () -> {
                try {
                    for (int up = 0; up < 3; up++) {
                        helper.assertTrue(BodyHarm.inVessel(space, new net.minecraft.world.phys.AABB(pos.above(up)).deflate(0.1)),
                                "the column should fill the cell " + up + " up from its foot");
                    }
                    helper.assertFalse(BodyHarm.inVessel(space, new net.minecraft.world.phys.AABB(pos.above(3)).deflate(0.1)),
                            "the column should stop at three blocks");
                    helper.assertFalse(BodyHarm.inVessel(space, new net.minecraft.world.phys.AABB(pos.east()).deflate(0.1)),
                            "the column should be one block wide");
                    double top = column.world(column.top()).y;
                    helper.assertTrue(Math.abs(top - (pos.getY() + 3)) < 1.0E-3, "the deck's top should be the column's top face, not " + top);
                } finally {
                    column.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /** Builds a scene, places a Mech in it, and checks that relief's looks, a near one and a wide one, leave it where it is. */
    private static void notMoved(GameTestHelper helper, BlockPos pos, String what, Runnable build, Consumer<ServerPlayer> place, Runnable clear) {
        ServerPlayer player = mech(helper, Vec3.atBottomCenterOf(pos));
        try {
            build.run();
            place.accept(player);
            Vec3 at = player.position();
            for (int look : new int[] {BodyHarm.RELIEF_TICKS, 0}) {
                player.tickCount = look;
                BodyHarm.relieve(player);
            }
            helper.assertTrue(player.position().distanceToSqr(at) < 1.0E-9, what + " was moved: " + at + " to " + player.position() + "; " + BodyHarm.reliefLines(player));
        } finally {
            clear.run();
            Holds.release(player);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }
}
