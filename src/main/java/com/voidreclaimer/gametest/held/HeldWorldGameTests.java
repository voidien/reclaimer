package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bodies held in the world's own frame ({@code Holds.WORLD}, held bodies plan step 3.3): among the world's blocks, where no ship is. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldWorldGameTests {
    private HeldWorldGameTests() {}

    private static final double PULL = 0.08;

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Empties the space round {@code pos} and stands a 5 x 5 stone wall there, its east face at {@code pos.getX() + 1}. */
    private static void wall(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
            level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
        }
    }

    private static void unbuild(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** A pig {@code off} blocks east of the wall's face, held in the world's frame with east as its up. */
    private static Entity pigOffTheWall(ServerLevel level, BlockPos pos, double off) {
        Entity pig = EntityType.PIG.create(level);
        pig.moveTo(pos.getX() + 1.0 + off, pos.getY() + 0.5, pos.getZ() + 0.5, 0f, 0f);
        ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
        level.addFreshEntity(pig);
        Holds.holdInWorld(pig, Direction.EAST, PULL, HoldRule.axis(Direction.EAST));
        return pig;
    }

    /**
     * A pig held in the world's frame with east as its up, a block and a half off a wall of world blocks: it falls west onto the wall and
     * stands on its face, where the frame has it (the world's coordinates are the frame's), its box lying along the wall's up.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_wall")
    public static void aBodyHeldInTheWorldStandsOnAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 1.5);
                Vec3 start = pig.position();
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    Vec3 at = pig.position();
                    AABB box = pig.getBoundingBox();
                    String facts = String.format(Locale.ROOT, "held %s, standing %s, at %s (began %s), feet %s, box %s", hold != null,
                            hold != null && hold.grounded, at, start, hold == null ? null : hold.feet, box);
                    helper.assertTrue(hold != null && Holds.isWorld(hold.ship) && hold.grounded, "the pig is not standing held in the world's frame: " + facts);
                    helper.assertTrue(Math.abs(at.x - (pos.getX() + 1.0)) < 0.02, "the pig's feet are not on the wall's face: " + facts);
                    helper.assertTrue(Math.abs(at.y - start.y) < 0.02 && Math.abs(at.z - start.z) < 0.02, "the pig slid along the wall: " + facts);
                    helper.assertTrue(at.distanceTo(hold.feet) < 1.0E-9, "the world's frame put the pig somewhere other than its feet: " + facts);
                    helper.assertTrue(Math.abs(box.minX - (pos.getX() + 1.0)) < 0.02 && Math.abs(box.getXsize() - pig.getBbHeight()) < 0.02,
                            "the pig's box does not lie along the wall's up: " + facts);
                    Holds.release(pig);
                    pig.discard();
                    unbuild(space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * {@code debug held} says what pushed a held body from outside its own walk (n1127d-debug-held-outside-push): a pig standing held on a
     * world wall has never been pushed; pushed along the wall, it says once, with the push in its frame (the world's own: the push as given).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_knock")
    public static void debugHeldSaysWhatPushedAHeldBodyFromOutside(GameTestHelper helper) {
        BlockPos pos = new BlockPos(342_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.5);
                helper.runAfterDelay(30, () -> {
                    String before = heldLine(pig, "  pushed from outside");
                    pig.push(0.0, 0.0, 0.4);
                    helper.runAfterDelay(3, () -> {
                        String after = heldLine(pig, "  pushed from outside");
                        String facts = "before: " + before + " | after: " + after;
                        Holds.release(pig);
                        pig.discard();
                        unbuild(space, pos);
                        helper.assertTrue("  pushed from outside its walk: never since it was taken".equals(before),
                                "debug held did not say a pig standing on a wall was never pushed: " + facts);
                        helper.assertTrue(after != null && after.startsWith("  pushed from outside its walk: 1 time since it was taken; the last (0.000, 0.000, 0.400) (0.4000 b/t) in its frame "),
                                "debug held did not say the push along the wall: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** {@code debug held}'s line for {@code entity} that starts with {@code start}, or null. */
    private static String heldLine(Entity entity, String start) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream().filter(line -> line.startsWith(start)).findFirst().orElse(null);
    }

    /**
     * A pig standing held on a world wall is saved and loaded again: it is held in the world's frame again at once, at the same feet, with
     * no wait (the world is always here) and no saved hold left on it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_save")
    public static void aBodyHeldInTheWorldIsHeldAgainWhenItLoads(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.5);
                helper.runAfterDelay(40, () -> {
                    Hold before = Holds.of(pig);
                    helper.assertTrue(before != null && before.grounded, "the pig was not standing on the wall before it saved");
                    Vec3 feet = before.feet;
                    CompoundTag tag = new CompoundTag();
                    helper.assertTrue(pig.save(tag), "the pig would not save");
                    pig.discard();
                    Entity copy = EntityType.create(tag, space).orElseThrow();
                    ((Mob) copy).goalSelector.removeAllGoals(goal -> true);
                    space.addFreshEntity(copy);
                    helper.runAfterDelay(5, () -> {
                        Hold hold = Holds.of(copy);
                        String facts = String.format(Locale.ROOT, "held %s, feet %s (saved %s), at %s, saved hold left %s", hold != null,
                                hold == null ? null : hold.feet, feet, copy.position(), copy.hasData(ModAttachments.SAVED_HOLD));
                        helper.assertTrue(hold != null && Holds.isWorld(hold.ship) && hold.up == Direction.EAST, "the loaded pig was not held in the world's frame again: " + facts);
                        helper.assertTrue(hold.feet.distanceTo(feet) < 0.02 && copy.position().distanceTo(feet) < 0.02, "the loaded pig is not where it stood: " + facts);
                        helper.assertTrue(hold.grounded, "the loaded pig is not standing: " + facts);
                        helper.assertTrue(!copy.hasData(ModAttachments.SAVED_HOLD), "the pig kept its saved hold once held: " + facts);
                        Holds.release(copy);
                        copy.discard();
                        unbuild(space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Saving a held body (an autosave, a chunk's save) writes its hold into the saved tag and leaves none on the body, still held here: a
     * live hold never sits beside a saved one. An autosave that fell inside the test above once left the loaded pig a saved hold.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_save_live")
    public static void aHeldBodyThatSavesKeepsNoSavedHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.5);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(Holds.of(pig) != null, "the pig was not held on the wall");
                    CompoundTag tag = new CompoundTag();
                    helper.assertTrue(pig.save(tag), "the pig would not save");
                    boolean live = pig.hasData(ModAttachments.SAVED_HOLD);
                    boolean saved = tag.getCompound(net.neoforged.neoforge.attachment.AttachmentHolder.ATTACHMENTS_NBT_KEY).contains(VoidReclaimer.id("saved_hold").toString());
                    Holds.release(pig);
                    pig.discard();
                    unbuild(space, pos);
                    helper.assertTrue(saved, "the saved tag has no hold: " + tag.getCompound(net.neoforged.neoforge.attachment.AttachmentHolder.ATTACHMENTS_NBT_KEY).getAllKeys());
                    helper.assertFalse(live, "the pig, still held, kept a saved hold after it saved");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A pig walking along a world wall in the world's frame steps up onto an open trapdoor lying on the wall, three sixteenths of a block
     * proud of it, as it would on a ship: the world's blocks are its frame's own, swept square (and so with a step up), not met a second
     * time as blocks of the world beside a ship.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_step")
    public static void aBodyHeldInTheWorldStepsUpAlongAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            space.setBlock(pos.offset(1, 0, 1), Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true), 3);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.0);
                pig.setPos(pig.getX(), pig.getY(), pos.getZ() - 1.0);
                Holds.of(pig).feet = pig.position();
                helper.runAfterDelay(10, () -> {
                    Holds.of(pig).walk = new Vec3(0.0, 0.0, 0.1);
                    helper.runAfterDelay(22, () -> {
                        Hold hold = Holds.of(pig);
                        Vec3 at = pig.position();
                        String facts = String.format(Locale.ROOT, "held %s, standing %s, at %s", hold != null, hold != null && hold.grounded, at);
                        helper.assertTrue(hold != null && at.z > pos.getZ() + 1.0 && at.z < pos.getZ() + 2.0, "the pig did not walk onto the trapdoor: " + facts);
                        helper.assertTrue(Math.abs(at.x - (pos.getX() + 1.0 + 3.0 / 16.0)) < 0.02, "the pig is not standing on the trapdoor: " + facts);
                        Holds.release(pig);
                        pig.discard();
                        space.setBlock(pos.offset(1, 0, 1), Blocks.AIR.defaultBlockState(), 3);
                        unbuild(space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A lit Gravity Generator at {@code at}, full of energy, at strength 1: for the held-body tests here and in {@code MagBootsGameTests}. */
    public static com.voidreclaimer.station.GravityGeneratorBlockEntity generator(ServerLevel level, BlockPos at, Direction facing,
            com.voidreclaimer.space.GravityMode mode, int radius) {
        level.setBlock(at, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState()
                .setValue(com.voidreclaimer.station.GravityGeneratorBlock.FACING, facing), 3);
        com.voidreclaimer.station.GravityGeneratorBlockEntity generator = (com.voidreclaimer.station.GravityGeneratorBlockEntity) level.getBlockEntity(at);
        generator.setMode(mode);
        generator.setRadius(radius);
        generator.setStrength(1.0);
        generator.energy().receiveEnergy(generator.energyCapacity(), false);
        return generator;
    }

    private static Entity pig(ServerLevel level, double x, double y, double z) {
        Entity pig = EntityType.PIG.create(level);
        pig.moveTo(x, y, z, 0f, 0f);
        ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
        level.addFreshEntity(pig);
        return pig;
    }

    /**
     * A Gravity Generator on a wall of world blocks, facing east off it (plan step 3.3, the rule): its field takes a pig beside the wall
     * into the world's own frame with east as its up, {@code BodyHoldEvent.Enter} saying so with the world's id, and the pig stands on the
     * wall. A pig the event refuses is not held. With the generator gone the rule lets the pig go.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_world_rule")
    public static void aWorldFieldHoldsABodyInTheWorldsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_600, 230, 3_000);
        ServerLevel space = space(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            BlockPos corner = pos.offset(0, -2, -2);
            generator(space, corner, Direction.EAST, com.voidreclaimer.space.GravityMode.PLANE, 6);
            helper.runAfterDelay(5, () -> {
                Entity pig = pig(space, pos.getX() + 2.0, pos.getY() + 0.5, pos.getZ() + 1.5);
                pig.addTag(TestEventListeners.COUNT_HOLD);
                Entity refused = pig(space, pos.getX() + 2.0, pos.getY() + 0.5, pos.getZ() - 0.5);
                refused.addTag(TestEventListeners.REFUSE_HOLD);
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    int enters = pig.getPersistentData().getInt(TestEventListeners.ENTERS);
                    String facts = String.format(Locale.ROOT, "held %s, by the rule %s, frame %s, up %s, standing %s, at %s, entered %d times; the refused pig held %s",
                            hold != null, hold != null && hold.byRule, hold == null ? null : hold.ship, hold == null ? null : hold.up,
                            hold != null && hold.grounded, pig.position(), enters, Holds.isHeld(refused));
                    helper.assertTrue(hold != null && hold.byRule && Holds.isWorld(hold.ship) && hold.up == Direction.EAST,
                            "the world field did not take the pig into the world's frame: " + facts);
                    helper.assertTrue(hold.grounded && Math.abs(pig.getX() - (pos.getX() + 1.0)) < 0.02, "the pig is not standing on the wall: " + facts);
                    helper.assertTrue(enters == 1, "the pig's hold was not announced once: " + facts);
                    helper.assertTrue(!Holds.isHeld(refused), "a pig the event refused was held: " + facts);
                    space.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(10, () -> {
                        int leaves = pig.getPersistentData().getInt(TestEventListeners.LEAVES);
                        helper.assertTrue(!Holds.isHeld(pig) && leaves == 1, "with its field gone the pig was not let go once: held "
                                + Holds.isHeld(pig) + ", left " + leaves + " times");
                        com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                        pig.discard();
                        refused.discard();
                        unbuild(space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static final double LAP_PACE = 0.15;

    /**
     * The plan's test for step 3.3: a pig walks round an asteroid seven blocks across, a point field's generator at its middle. Dropped
     * on top, it is held in the world's frame and walks east: over the edge onto the east face, the underside, the west face and back
     * onto the top, held and never thrown off, standing where it began.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "held_world_lap")
    public static void aPigWalksRoundAnAsteroid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_800, 230, 3_000);
        ServerLevel space = space(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                boolean rock = Math.abs(at.getX() - pos.getX()) <= 3 && Math.abs(at.getY() - pos.getY()) <= 3 && Math.abs(at.getZ() - pos.getZ()) <= 3;
                space.setBlock(at, (rock ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            generator(space, pos, Direction.UP, com.voidreclaimer.space.GravityMode.POINT, 10);
            helper.runAfterDelay(5, () -> {
                Entity pig = pig(space, pos.getX() + 0.5, pos.getY() + 4.2, pos.getZ() + 0.5);
                lap(helper, space, pos, pig, new java.util.ArrayList<>(), 0);
            });
        });
    }

    /** One tick of the lap: the pig walks across its up, clockwise seen from the south, and the faces it stands on are noted in turn. */
    private static void lap(GameTestHelper helper, ServerLevel space, BlockPos pos, Entity pig, java.util.List<Direction> faces, int tick) {
        Hold hold = Holds.of(pig);
        Vec3 middle = Vec3.atCenterOf(pos);
        String facts = String.format(Locale.ROOT, "tick %d, faces %s, held %s, standing %s, at %s, %.2f from the middle", tick, faces, hold != null,
                hold != null && hold.grounded, pig.position(), pig.position().distanceTo(middle));
        if (hold == null) {
            helper.assertTrue(tick < 20 && faces.isEmpty(), "the pig is not held on the asteroid: " + facts);
        } else {
            helper.assertTrue(Holds.isWorld(hold.ship) && hold.byRule, "the pig is held in a frame other than the world's: " + facts);
            // Seven blocks across: its faces are 3.5 from the middle, its edges 4.95; a pig further out has been thrown off.
            helper.assertTrue(pig.position().distanceTo(middle) < 6.5, "the pig left the asteroid: " + facts);
            if (faces.isEmpty() || faces.get(faces.size() - 1) != hold.up) {
                faces.add(hold.up);
            }
            Vec3 up = hold.exactUp;
            Holds.walk(pig, new Vec3(up.y, -up.x, 0.0).normalize().scale(LAP_PACE));
            if (faces.equals(java.util.List.of(Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST, Direction.UP)) && hold.feet.x >= middle.x) {
                helper.assertTrue(hold.grounded && Math.abs(hold.feet.y - (pos.getY() + 4.0)) < 0.05 && Math.abs(hold.feet.z - middle.z) < 0.5,
                        "the pig did not come back to where it began: " + facts);
                VoidReclaimer.LOGGER.info("Asteroid lap: {}", facts);
                com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                Holds.release(pig);
                pig.discard();
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
                return;
            }
        }
        helper.assertTrue(tick < 800, "the pig did not get round the asteroid: " + facts);
        if (tick % 40 == 0) {
            VoidReclaimer.LOGGER.info("Asteroid lap: {}", facts);
        }
        helper.runAfterDelay(1, () -> lap(helper, space, pos, pig, faces, tick + 1));
    }

    /**
     * The lap of {@link #aPigWalksRoundAnAsteroid} with a player: a Mech on foot, looking east and level, holds forward and walks over
     * the edge, down the east face, under the rock, up the west face and back onto the top. Its look is carried with its up all the way
     * round (plan step 3.2e), so forward stays forward and it ends looking the way it began.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "held_world_player_lap")
    public static void aPlayerWalkingRoundAnAsteroidKeepsItsLook(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_400, 230, 3_000);
        ServerLevel space = space(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                boolean rock = Math.abs(at.getX() - pos.getX()) <= 3 && Math.abs(at.getY() - pos.getY()) <= 3 && Math.abs(at.getZ() - pos.getZ()) <= 3;
                space.setBlock(at, (rock ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            generator(space, pos, Direction.UP, com.voidreclaimer.space.GravityMode.POINT, 10);
            helper.runAfterDelay(5, () -> {
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4.2, pos.getZ() + 0.5);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                player.setYRot(-90f);
                player.setYHeadRot(-90f);
                player.setXRot(0f);
                playerLap(helper, space, pos, player, new java.util.ArrayList<>(), 0);
            });
        });
    }

    /** One tick of the player's lap: it holds forward, and the faces it stands on are noted in turn. */
    private static void playerLap(GameTestHelper helper, ServerLevel space, BlockPos pos, net.minecraft.server.level.ServerPlayer player,
            java.util.List<Direction> faces, int tick) {
        player.doTick();
        Hold hold = Holds.of(player);
        Vec3 middle = Vec3.atCenterOf(pos);
        Vec3 view = player.getViewVector(1.0f);
        String facts = String.format(Locale.ROOT, "tick %d, faces %s, held %s, standing %s, at %s, %.2f from the middle, looking %s", tick, faces,
                hold != null, hold != null && hold.grounded, player.position(), player.position().distanceTo(middle), view);
        boolean done = false;
        try {
            if (hold == null) {
                helper.assertTrue(tick < 20 && faces.isEmpty(), "the player is not held on the asteroid: " + facts);
            } else {
                helper.assertTrue(Holds.isWorld(hold.ship) && hold.byRule, "the player is held in a frame other than the world's: " + facts);
                helper.assertTrue(player.position().distanceTo(middle) < 6.5, "the player left the asteroid: " + facts);
                if (faces.isEmpty()) {
                    // The first mouse turn gives a held player its look in the frame; from then on the look is the frame's to carry.
                    helper.assertTrue(Holds.turnLook(player, 0.0, 0.0), "a Mech on foot on the asteroid did not look in its frame: " + facts);
                }
                helper.assertTrue(hold.look != null, "the player lost its look in the frame going over an edge: " + facts);
                if (faces.isEmpty() || faces.get(faces.size() - 1) != hold.up) {
                    faces.add(hold.up);
                }
                player.zza = 0.98f;
                Holds.travel(player);
                // Carried with its box's up, a level look stays level across it: on the east face it looks down, under the rock west.
                double offLevel = Math.abs(90.0 - Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, player.getViewVector(1.0f).dot(Holds.boxUp(hold)))))));
                helper.assertTrue(offLevel < 1.0, "a level look did not stay level across the player's up: " + offLevel + "° off, up " + Holds.boxUp(hold)
                        + ", now looking " + player.getViewVector(1.0f) + ", " + facts);
                if (faces.equals(java.util.List.of(Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST, Direction.UP)) && hold.feet.x >= middle.x) {
                    // Where it began, level and east; its up here leans a little off the world's, so east is laid across that up.
                    Vec3 up = Holds.boxUp(hold);
                    Vec3 east = new Vec3(1.0, 0.0, 0.0);
                    Vec3 began = east.subtract(up.scale(east.dot(up))).normalize();
                    Vec3 now = player.getViewVector(1.0f);
                    double off = Math.toDegrees(Math.atan2(now.cross(began).length(), now.dot(began)));
                    VoidReclaimer.LOGGER.info("Player lap: {}, {}° off its first look", facts, String.format(Locale.ROOT, "%.3f", off));
                    done = true;
                    helper.assertTrue(hold.grounded && Math.abs(hold.feet.y - (pos.getY() + 4.0)) < 0.05 && Math.abs(hold.feet.z - middle.z) < 0.5,
                            "the player did not come back to where it began: " + facts);
                    helper.assertTrue(off < 1.0, "the player's look was not carried round the asteroid: " + off + "° off, " + facts);
                    helper.succeed();
                    return;
                }
            }
            helper.assertTrue(tick < 800, "the player did not get round the asteroid: " + facts);
        } catch (RuntimeException failed) {
            done = true;
            throw failed;
        } finally {
            if (done) {
                com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                Holds.release(player);
                TestPlayers.remove(player);
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        if (tick % 40 == 0) {
            VoidReclaimer.LOGGER.info("Player lap: {}", facts);
        }
        helper.runAfterDelay(1, () -> playerLap(helper, space, pos, player, faces, tick + 1));
    }

    /**
     * A body leaning on a point field climbs a step (plan step 3.2c's step-up): on an asteroid seven blocks across, a pig off the middle
     * of the top, leaning along its exact up, walks east onto a row of slabs half a block high and stands on them. Before, a box off its
     * face's axis had no step-up and stopped at the slabs for good.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_world_lean_step")
    public static void aPigLeaningOnAnAsteroidClimbsAStep(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_000, 230, 3_000);
        ServerLevel space = space(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                boolean rock = Math.abs(at.getX() - pos.getX()) <= 3 && Math.abs(at.getY() - pos.getY()) <= 3 && Math.abs(at.getZ() - pos.getZ()) <= 3;
                space.setBlock(at, (rock ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            for (int z = -3; z <= 3; z++) {
                space.setBlock(pos.offset(3, 4, z), Blocks.STONE_SLAB.defaultBlockState(), 3);
            }
            generator(space, pos, Direction.UP, com.voidreclaimer.space.GravityMode.POINT, 10);
            helper.runAfterDelay(5, () -> {
                Entity pig = pig(space, pos.getX() + 1.5, pos.getY() + 4.2, pos.getZ() + 0.5);
                helper.runAfterDelay(40, () -> leanStep(helper, space, pos, pig, 0));
            });
        });
    }

    /** One tick of the walk onto the slabs: east across the pig's up until its feet are well over them. */
    private static void leanStep(GameTestHelper helper, ServerLevel space, BlockPos pos, Entity pig, int tick) {
        Hold hold = Holds.of(pig);
        helper.assertTrue(hold != null && Holds.isWorld(hold.ship), "the pig is not held on the asteroid at tick " + tick + ", at " + pig.position());
        double lean = Math.toDegrees(Math.acos(Math.min(1.0, hold.exactUp.y)));
        double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(hold.exactUp, hold.feet, pig.getBbWidth(), pig.getBbHeight()).bounds().minY
                - (pos.getY() + 4.0);
        String facts = String.format(Locale.ROOT, "tick %d, feet %s, leaning %.1f degrees, its box's bottom %.3f above the rock, standing %s", tick,
                hold.feet, lean, bottom, hold.grounded);
        if (tick == 0) {
            helper.assertTrue(hold.grounded && lean > 5.0 && bottom < 0.05, "the pig does not stand leaning on the rock before its walk: " + facts);
            VoidReclaimer.LOGGER.info("Lean step: {}", facts);
        }
        if (hold.feet.x >= pos.getX() + 3.6) {
            VoidReclaimer.LOGGER.info("Lean step: {}", facts);
            helper.assertTrue(hold.grounded && lean > 20.0 && bottom > 0.49 && bottom < 0.53, "the pig is not standing on the slabs: " + facts);
            com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
            Holds.release(pig);
            pig.discard();
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 4, 3))) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
            return;
        }
        helper.assertTrue(tick < 200, "the pig did not climb onto the slabs: " + facts);
        Vec3 up = hold.exactUp;
        Holds.walk(pig, new Vec3(up.y, -up.x, 0.0).normalize().scale(0.1));
        helper.runAfterDelay(1, () -> leanStep(helper, space, pos, pig, tick + 1));
    }

    /**
     * A held player moves itself in its frame by the pull its own client was last told: a Gravity Generator turned down to half while the
     * player stands in its field halves the server's pull, and the player is told the new pull in a word of the mark alone, though its
     * frame stays. Others who see it learn it from the sync every few ticks; the player itself is left out of that.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_world_pull_told")
    public static void aHeldPlayerIsToldWhenItsFieldsPullChanges(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_600, 230, 3_000);
        ServerLevel space = space(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                boolean floor = at.getY() == pos.getY() && Math.abs(at.getX() - pos.getX()) <= 2 && Math.abs(at.getZ() - pos.getZ()) <= 2;
                space.setBlock(at, (floor ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            com.voidreclaimer.station.GravityGeneratorBlockEntity generator = generator(space, pos.offset(-2, 0, -2), Direction.UP,
                    com.voidreclaimer.space.GravityMode.PLANE, 6);
            helper.runAfterDelay(5, () -> {
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
                // A Mech on foot, as the lap test's: the rule holds no flying body, and a bare test player is a Drone on its thrusters.
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                TestPlayers.Recorder told = TestPlayers.record(player,
                        com.voidreclaimer.network.HeldStatePayload.TYPE);
                tickThen(helper, player, 40, () -> {
                    Hold before = Holds.of(player);
                    double pullBefore = before == null ? Double.NaN : before.pull;
                    int toldBefore = told.count(com.voidreclaimer.network.HeldStatePayload.class);
                    generator.setStrength(0.5);
                    tickThen(helper, player, 20, () -> {
                        Hold hold = Holds.of(player);
                        java.util.List<com.voidreclaimer.network.HeldStatePayload> since = told.all(com.voidreclaimer.network.HeldStatePayload.class).stream().skip(toldBefore)
                                .filter(payload -> payload.entity() == player.getId()).toList();
                        double pullNow = hold == null ? Double.NaN : hold.pull;
                        boolean toldNow = since.stream().anyMatch(payload -> payload.held() && payload.markOnly() && Math.abs(payload.pull() - pullNow) < 1.0E-9);
                        String facts = String.format(Locale.ROOT, "held before %s (pull %.4f), held now %s (pull %.4f, frame %s, up %s), told since: %s",
                                before != null, pullBefore, hold != null, pullNow, hold == null ? null : hold.ship, hold == null ? null : hold.up, since);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                        com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.assertTrue(before != null && hold == before && Holds.isWorld(hold.ship) && hold.up == Direction.UP,
                                "the player was not held on the floor in one frame throughout: " + facts);
                        helper.assertTrue(Math.abs(pullNow - pullBefore / 2.0) < 1.0E-6, "the generator at half did not halve the server's pull: " + facts);
                        helper.assertTrue(toldNow, "the player was not told its new pull: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Vanilla's in-a-block screen (the block's texture over the whole view) looks for its block at a player's world-upright eyes. A Mech
     * standing face down on a ceiling of world blocks, held in the world's frame, has those in the ceiling while its own eyes, along its
     * frame's up, are in the room below, so the screen goes ({@link Holds#hidesBlockScreen}; the client draws by {@link Holds#eyeBlock}). It
     * stands for a body whose eyes in its frame are in a block, and for one not held. Seen in the test client on 2026-11-19: the ceiling's
     * iron covered the whole view of a Mech walking a ceiling under a pushing floor field.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_ceiling")
    public static void aPlayerOnAWorldCeilingSeesTheRoomBelow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // A ceiling three blocks thick, its underside at pos.getY() + 3, so the world-upright eyes are in it whatever the pose.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                boolean ceiling = at.getY() >= pos.getY() + 3 && at.getY() <= pos.getY() + 5 && Math.abs(at.getX() - pos.getX()) <= 2
                        && Math.abs(at.getZ() - pos.getZ()) <= 2;
                space.setBlock(at, (ceiling ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            helper.runAfterDelay(5, () -> {
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                Hold hold = Holds.holdInWorld(player, Direction.DOWN, PULL, HoldRule.axis(Direction.DOWN));
                hold.feet = new Vec3(pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                player.setPos(hold.feet.x, hold.feet.y, hold.feet.z);
                BlockPos upright = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
                boolean uprightInCeiling = space.getBlockState(upright).isViewBlocking(space, upright);
                Vec3 eyes = Holds.eyes(player);
                boolean hidden = Holds.hidesBlockScreen(player);
                // Its feet put up into the ceiling, so its eyes in its frame are in the stone.
                hold.feet = hold.feet.add(0, 2.5, 0);
                player.setPos(hold.feet.x, hold.feet.y, hold.feet.z);
                Vec3 eyesIn = Holds.eyes(player);
                boolean hiddenIn = Holds.hidesBlockScreen(player);
                Holds.release(player);
                boolean hiddenLetGo = Holds.hidesBlockScreen(player);
                String facts = String.format(Locale.ROOT, "world-upright eyes at y %.3f in the ceiling %s, eyes in the frame %s, screen hidden %s; "
                        + "eyes put in the stone %s, hidden %s; let go, hidden %s", upright.getY() + 0.0, uprightInCeiling, eyes, hidden, eyesIn, hiddenIn, hiddenLetGo);
                VoidReclaimer.LOGGER.info("HOLD ceiling screen: {}", facts);
                TestPlayers.remove(player);
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 3, -2), pos.offset(2, 5, 2))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.assertTrue(uprightInCeiling && eyes != null && eyes.y < pos.getY() + 3.0, "the case is not the one seen: " + facts);
                helper.assertTrue(hidden, "the ceiling's screen covers a body that looks into the room: " + facts);
                helper.assertTrue(!hiddenIn && eyesIn != null && eyesIn.y > pos.getY() + 3.0, "a body whose eyes are in the stone lost its screen: " + facts);
                helper.assertTrue(!hiddenLetGo, "a body let go lost vanilla's screen: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * The other half of the ceiling's screen: a Mech held face down on a ceiling one block thick, its world-upright eyes in the air above
     * it and its eyes in its frame in a stone hung in the room below, sees that stone's screen ({@link Holds#eyeBlock}, which the client's
     * {@code ScreenEffectRendererMixin} draws by), where vanilla, looking at the world-upright eyes, found nothing (known issue,
     * held-ceiling-screen, 2026-11-19). Let go, it is vanilla's again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_ceiling")
    public static void aPlayerWhoseEyesInItsFrameAreInABlockSeesThatBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_800, 230, 3_400);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                boolean ceiling = at.getY() == pos.getY() + 3 && Math.abs(at.getX() - pos.getX()) <= 2 && Math.abs(at.getZ() - pos.getZ()) <= 2;
                space.setBlock(at, (ceiling ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            helper.runAfterDelay(5, () -> {
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                Hold hold = Holds.holdInWorld(player, Direction.DOWN, PULL, HoldRule.axis(Direction.DOWN));
                hold.feet = new Vec3(pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                player.setPos(hold.feet.x, hold.feet.y, hold.feet.z);
                Vec3 eyes = Holds.eyes(player);
                BlockPos hung = BlockPos.containing(eyes);
                space.setBlock(hung, Blocks.STONE.defaultBlockState(), 3);
                BlockPos upright = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
                boolean uprightClear = !space.getBlockState(upright).isViewBlocking(space, upright);
                java.util.Optional<BlockPos> seen = Holds.eyeBlock(player);
                boolean hidden = Holds.hidesBlockScreen(player);
                Holds.release(player);
                java.util.Optional<BlockPos> seenLetGo = Holds.eyeBlock(player);
                String facts = String.format(Locale.ROOT, "eyes in the frame %s, the stone at %s; world-upright eyes at %s, clear %s; seen %s, hidden %s; "
                        + "let go, seen %s", eyes, hung, upright, uprightClear, seen, hidden, seenLetGo);
                VoidReclaimer.LOGGER.info("HOLD eyes in a block: {}", facts);
                TestPlayers.remove(player);
                space.setBlock(hung, Blocks.AIR.defaultBlockState(), 3);
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 3, -2), pos.offset(2, 3, 2))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.assertTrue(eyes != null && eyes.y < pos.getY() + 3.0 && uprightClear, "the case is not the one meant: " + facts);
                helper.assertTrue(seen != null && seen.isPresent() && seen.get().equals(hung), "a body whose eyes in its frame are in the stone does not see it: "
                        + facts);
                helper.assertTrue(!hidden, "a body whose eyes in its frame are in the stone has its screen hidden: " + facts);
                helper.assertTrue(seenLetGo == null, "a body let go is not left to vanilla: " + facts);
                helper.succeed();
            });
        });
    }

    /** Puts the hold rule's switch back after {@link #aHeldPlayerIsToldWhenItsFieldsPullChanges}, even when it failed. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "held_world_pull_told")
    public static void afterPullTold(ServerLevel level) {
        com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
    }

    /**
     * Vanilla chooses a player's pose by what fits at its world-upright box ({@code Player.updatePlayerPose}): a body rising to a ceiling
     * of world blocks found swimming fitted on the way up and then nothing did, so it hung on the ceiling swimming, its eyes 0.48 from
     * its feet (seen in the test client on 2026-11-19). Held, the fit is judged in its frame ({@link Holds#fitsInFrame}): a Mech held
     * face down under a stone ceiling stands, from swimming, after a tick; with a floor one block below its feet in its frame it swims,
     * from standing, since neither standing nor crouching fits there. Let go, vanilla judges again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_pose")
    public static void aPlayerOnAWorldCeilingStandsInItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // The ceiling as in the screen test: three thick, its underside at pos.getY() + 3.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                boolean ceiling = at.getY() >= pos.getY() + 3 && at.getY() <= pos.getY() + 5 && Math.abs(at.getX() - pos.getX()) <= 2
                        && Math.abs(at.getZ() - pos.getZ()) <= 2;
                space.setBlock(at, (ceiling ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            helper.runAfterDelay(5, () -> {
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                Hold hold = Holds.holdInWorld(player, Direction.DOWN, PULL, HoldRule.axis(Direction.DOWN));
                hold.feet = new Vec3(pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5);
                player.setPos(hold.feet.x, hold.feet.y, hold.feet.z);
                // As it came up: swimming, the one pose vanilla found room for below the ceiling.
                player.setPose(Pose.SWIMMING);
                player.doTick();
                Pose risen = player.getPose();
                double eyeHeight = player.getEyeHeight();
                // A floor in its frame one block below its feet: a stone layer from pos.getY() + 1 to + 2.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 1, -2), pos.offset(2, 1, 2))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                }
                player.setPose(Pose.STANDING);
                player.doTick();
                Pose squeezed = player.getPose();
                boolean stillHeld = Holds.of(player) != null;
                Holds.release(player);
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 1, -2), pos.offset(2, 5, 2))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                TestPlayers.remove(player);
                String facts = String.format(Locale.ROOT, "under the ceiling from swimming: %s, eyes %.3f from its feet; with a floor a block below "
                        + "its feet in its frame, from standing: %s; held through both %s", risen, eyeHeight, squeezed, stillHeld);
                VoidReclaimer.LOGGER.info("HOLD ceiling pose: {}", facts);
                helper.assertTrue(stillHeld, "the case is not the one seen, it was let go: " + facts);
                helper.assertTrue(risen == Pose.STANDING, "a body on a ceiling kept swimming: " + facts);
                helper.assertTrue(squeezed == Pose.SWIMMING, "a body a block from its floor in its frame stood up into it: " + facts);
                helper.succeed();
            });
        });
    }

    /** Ticks {@code player} (a test player ticks only when asked) once a tick for {@code ticks} ticks, then runs {@code then}. */
    private static void tickThen(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, int ticks, Runnable then) {
        if (ticks <= 0) {
            then.run();
            return;
        }
        player.doTick();
        helper.runAfterDelay(1, () -> tickThen(helper, player, ticks - 1, then));
    }

    /**
     * A ship that moves into a pig held in the world's frame, standing on a wall of world blocks, pushes it aside along its way, as it
     * pushes a body that isn't held, and does not pass through it (the owner's answer of 2026-11-28, {@code n1128o-ship-meets-walker}: the
     * ship's blocks are not the world's, so it went through and left the pig standing inside its hull).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_ship")
    public static void aShipThatMovesIntoABodyHeldInTheWorldPushesItAside(GameTestHelper helper) {
        shipMovesIntoTheHeldPig(helper, new BlockPos(334_300, 230, 3_300), 2.0, 25);
    }

    /**
     * As {@link #aShipThatMovesIntoABodyHeldInTheWorldPushesItAside}, with the ship at 4.5 blocks a second, just under the most a hold
     * pushes a body in a tick ({@code BodyBoxes.MOST_PUSH}, 0.25 a tick, 5 a second): it still pushes the pig aside and does not go
     * into it (known issue L42 was tested at 2 blocks a second only).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_ship")
    public static void aShipNearlyAtTheMostPushStillPushesABodyHeldInTheWorldAside(GameTestHelper helper) {
        shipMovesIntoTheHeldPig(helper, new BlockPos(494_000, 230, 15_000), 4.5, 11);
    }

    /**
     * The ship of {@link #aShipThatMovesIntoABodyHeldInTheWorldPushesItAside}, built two blocks short of a pig held to a wall of world
     * blocks, moves along the wall at {@code speed} blocks a second for {@code ticks} ticks: it must not go into the pig and must push it
     * aside.
     */
    private static void shipMovesIntoTheHeldPig(GameTestHelper helper, BlockPos pos, double speed, int ticks) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            HeldDecks.Deck ship = HeldDecks.build(space, pos.offset(0, 0, -24), 0, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                // One block, clear of the wall's face by a fifth, two blocks short of the pig along the wall and across its height.
                Vec3 middle = ship.world(ship.local(0.0, -0.5, 0.0));
                Vec3 to = new Vec3(pos.getX() + 1.7, pos.getY() + 0.5, pos.getZ() - 1.5);
                var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship.ship());
                org.joml.Vector3d at = new org.joml.Vector3d(ship.ship().logicalPose().position()).add(to.x - middle.x, to.y - middle.y, to.z - middle.z);
                handle.teleport(at, new org.joml.Quaterniond());
                Entity pig = pigOffTheWall(space, pos, 0.0);
                Vec3 start = pig.position();
                helper.runAfterDelay(5, () -> {
                    // Two blocks short of the ship's block, its hold meets none of it (n1128f-debug-held-ships-near).
                    String apart = heldLine(pig, "  ships near: ");
                    HeldDecks.setMoving(ship, 0.0, new Vec3(0.0, 0.0, speed));
                    helper.runAfterDelay(ticks, () -> {
                        Hold hold = Holds.of(pig);
                        String met = heldLine(pig, "  ships near: ");
                        Vec3 block = ship.world(ship.local(0.0, -0.5, 0.0));
                        AABB hull = new AABB(block, block).inflate(0.5);
                        AABB box = pig.getBoundingBox();
                        double in = box.intersects(hull) ? Math.min(Math.min(box.maxX, hull.maxX) - Math.max(box.minX, hull.minX),
                                Math.min(box.maxZ, hull.maxZ) - Math.max(box.minZ, hull.minZ)) : 0.0;
                        String facts = String.format(Locale.ROOT, "at %.1f b/s: held %s, pig %s (began %s), box %s, the ship's block %s, %.3f into it; %s, then %s",
                                speed, hold != null, pig.position(), start, box, hull, in, apart, met);
                        Holds.release(pig);
                        pig.discard();
                        ship.remove(space);
                        unbuild(space, pos);
                        helper.assertTrue(hold != null && Holds.isWorld(hold.ship), "the pig is not held in the world's frame: " + facts);
                        helper.assertTrue(block.z - to.z > 2.0, "the ship did not move along the wall: " + facts);
                        helper.assertTrue(in < 0.3, "the ship went into the pig: " + facts);
                        helper.assertTrue(pig.position().z - start.z > 0.5, "the ship did not push the pig aside: " + facts);
                        helper.assertTrue("  ships near: none (no ship's block within 0.25 of its box)".equals(apart),
                                "debug held did not say no ship is near the pig two blocks short of the ship: " + facts);
                        helper.assertTrue(met != null && met.matches("  ships near: \\d+ parts? of 1 ship"),
                                "debug held did not say the pig the ship pushes meets its blocks: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A pig held to the world's blocks, with east as its up, stands on the face of a ship's deck turned on its side so its top faces east;
     * let go, its upright box is lifted along its up clear of the hull, as it is of a wall of world blocks, not left in the hull for Sable
     * to kick out (the owner's answer on {@code n1128o-ship-meets-walker}: a world-held body meets a ship as one that isn't held; the let-go
     * lifted it clear of the world's blocks alone before).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_ship")
    public static void aBodyHeldInTheWorldLetGoOnAHullsFaceIsLiftedClearOfIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(503_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new org.joml.Quaterniond().rotateZ(-Math.PI / 2), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 face = deck.world(deck.local(0.0, 0.0, 0.0));
                Entity pig = EntityType.PIG.create(space);
                pig.moveTo(face.x + 1.5, face.y, face.z, 0f, 0f);
                ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                Holds.holdInWorld(pig, Direction.EAST, PULL, HoldRule.axis(Direction.EAST));
                helper.runAfterDelay(40, () -> {
                    Hold hold = Holds.of(pig);
                    String held = String.format(Locale.ROOT, "held %s, standing %s, pig %s, the hull's face at x %.3f", hold != null,
                            hold != null && hold.grounded, pig.position(), face.x);
                    boolean standing = hold != null && Holds.isWorld(hold.ship) && hold.grounded && Math.abs(pig.getX() - face.x) < 0.05;
                    Holds.release(pig);
                    AABB box = pig.getBoundingBox();
                    String facts = held + String.format(Locale.ROOT, "; let go at %s, its box %s", pig.position(), box);
                    pig.discard();
                    deck.remove(space);
                    helper.assertTrue(standing, "the pig is not standing on the hull's face, held in the world's frame: " + facts);
                    helper.assertTrue(box.minX > face.x - 1.0E-3, String.format(Locale.ROOT,
                            "let go, the pig's upright box is %.3f into the hull: %s", face.x - box.minX, facts));
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A body held to the world's blocks that stands on a moving ship's deck rides it by the deck's speed (the owner's answer of
     * 2026-11-28, {@code n1128f-world-hold-on-deck}): a pig held in the world's frame with up as its up, a block off the middle of a deck
     * that drifts at over 2 blocks a second, rises and turns, then starts fast, keeps its spot on the deck within 0.05 and stands on it;
     * before, the deck slid away under it.
     * Hopping off, it keeps the deck's speed in the air, as a body jumping off a moving deck does, and back down it is where it left
     * the deck, within 0.1: it slides on no further when it lands (the reviewer's finding).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyHeldToTheWorldRidesAMovingDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(340_000, 230, 3_300);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                Entity pig = EntityType.PIG.create(space);
                pig.moveTo(world.x, world.y, world.z, 0f, 0f);
                ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                Holds.holdInWorld(pig, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                Runnable tidy = () -> {
                    Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(5, () -> {
                    Vec3 onDeck = deck.ship().logicalPose().transformPositionInverse(pig.position());
                    Vec3 deckFrom = deck.world(deck.local(0.0, 0.0, 0.0));
                    // Rising as it drifts and turns, then a fast start: carried by the deck's pose, the pig slips by no step of it.
                    HeldDecks.setMoving(deck, 0.3, new Vec3(2.0, 0.5, 1.0));
                    helper.runAfterDelay(15, () -> {
                        if (!onItsSpot(helper, deck, pig, onDeck, deckFrom, 1.0, 0.05, "rising", tidy)) {
                            return;
                        }
                        HeldDecks.setMoving(deck, 0.3, new Vec3(6.0, 0.0, -3.0));
                        helper.runAfterDelay(15, () -> {
                            if (!onItsSpot(helper, deck, pig, onDeck, deckFrom, 2.5, 0.05, "after a fast start", tidy)) {
                                return;
                            }
                            // debug held says which deck it rides, and how far the deck carried it last tick.
                            String riding = deckLine(pig);
                            if (riding == null || !riding.startsWith("  rides the deck of ") || !riding.contains("b/t)")) {
                                tidy.run();
                                helper.fail("debug held does not say the pig rides the deck: " + riding);
                                return;
                            }
                            // A hop: up off the deck, with nothing of the deck's speed of its own. The deck goes about 0.4 blocks a tick
                            // there (over 8 blocks a second, and its turn): one that didn't keep it lands blocks behind its spot.
                            Holds.of(pig).velocity = new Vec3(0.0, 0.3, 0.0);
                            helper.runAfterDelay(3, () -> {
                                Hold air = Holds.of(pig);
                                if (air == null || air.grounded) {
                                    tidy.run();
                                    helper.fail("the pig did not leave the deck: held " + (air != null) + ", grounded " + (air != null && air.grounded));
                                    return;
                                }
                                // In the air, debug held gives the deck's speed it kept, carried apart from its own.
                                String offDeck = deckLine(pig);
                                if (offDeck == null || !offDeck.startsWith("  off a deck, keeping its speed ")) {
                                    tidy.run();
                                    helper.fail("in the air, debug held says " + offDeck);
                                    return;
                                }
                                whenLanded(helper, () -> Holds.of(pig), () -> {}, 40, tidy, () -> helper.runAfterDelay(10, () -> {
                                    if (onItsSpot(helper, deck, pig, onDeck, deckFrom, 5.0, 0.1, "after a hop", tidy)) {
                                        tidy.run();
                                        helper.succeed();
                                    }
                                }));
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A body held to the world's blocks that stands on a vessel's deck is aboard that vessel, as one held in its frame is (the owner's
     * answer {@code n1129l-away-world-held-deck}: it rides the vessel, so it goes where the vessel goes; before, neither a black hole's
     * edge nor the crew-away ledger counted it): a pig held in the world's frame two blocks over a deck is aboard none while it falls, and
     * aboard the deck's vessel once it stands on it ({@code BlackHoleShips.vesselOf}, which the edge, the ledger, jump marks and the black
     * hole's pull ask).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyHeldToTheWorldOnADeckIsAboardItsVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(340_000, 230, 4_500);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 2.0, 0.0));
                Entity pig = EntityType.PIG.create(space);
                pig.moveTo(world.x, world.y, world.z, 0f, 0f);
                ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
                space.addFreshEntity(pig);
                Holds.holdInWorld(pig, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                Runnable tidy = () -> {
                    Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(1, () -> {
                    Hold falling = Holds.of(pig);
                    var inTheAir = com.voidreclaimer.blackhole.BlackHoleShips.vesselOf(pig);
                    if (falling == null || falling.grounded || inTheAir != null) {
                        tidy.run();
                        helper.fail("falling onto the deck, held " + (falling != null) + ", grounded " + (falling != null && falling.grounded)
                                + ", aboard " + (inTheAir == null ? "none" : inTheAir.getUniqueId()));
                        return;
                    }
                    whenLanded(helper, () -> Holds.of(pig), () -> {}, 60, tidy, () -> helper.runAfterDelay(2, () -> {
                        var aboard = com.voidreclaimer.blackhole.BlackHoleShips.vesselOf(pig);
                        Hold standing = Holds.of(pig);
                        boolean worldHeld = standing != null && Holds.isWorld(standing.ship);
                        tidy.run();
                        if (aboard != deck.ship() || !worldHeld) {
                            helper.fail("standing on the deck held to the world's blocks (" + worldHeld + "), it is aboard "
                                    + (aboard == null ? "none" : aboard.getUniqueId()) + ", not the deck's vessel " + deck.ship().getUniqueId());
                            return;
                        }
                        helper.succeed();
                    }));
                });
            });
        });
    }

    /**
     * An item held to the world's blocks rides a moving deck too (known issue {@code held-rides-deck}: an item or XP orb, which moves in its
     * own tick, {@code Holds.tickLoose}, stayed put and the deck slid away under it): a cobblestone item held in the world's frame with up
     * as its up, a block off the middle of a deck that drifts, rises and turns, then starts fast, keeps its spot on the deck within 0.05
     * and lies on it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anItemHeldToTheWorldRidesAMovingDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(340_000, 230, 3_900);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(space, world.x, world.y, world.z,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE), 0.0, 0.0, 0.0);
                item.setNeverPickUp();
                item.setUnlimitedLifetime();
                space.addFreshEntity(item);
                Holds.holdInWorld(item, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                Runnable tidy = () -> {
                    Holds.release(item);
                    item.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(5, () -> {
                    Vec3 onDeck = deck.ship().logicalPose().transformPositionInverse(item.position());
                    Vec3 deckFrom = deck.world(deck.local(0.0, 0.0, 0.0));
                    HeldDecks.setMoving(deck, 0.3, new Vec3(2.0, 0.5, 1.0));
                    helper.runAfterDelay(15, () -> {
                        if (!onItsSpot(helper, deck, item, onDeck, deckFrom, 1.0, 0.05, "rising", tidy)) {
                            return;
                        }
                        HeldDecks.setMoving(deck, 0.3, new Vec3(6.0, 0.0, -3.0));
                        helper.runAfterDelay(15, () -> {
                            if (onItsSpot(helper, deck, item, onDeck, deckFrom, 2.5, 0.05, "after a fast start", tidy)) {
                                tidy.run();
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        });
    }

    /** The deck line {@code debug held} gives for a body held to the world's blocks, or null if it gives none. */
    private static String deckLine(Entity entity) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream()
                .filter(line -> line.startsWith("  rides the deck of ") || line.startsWith("  off a deck") || line.startsWith("  on no ship's deck")).findFirst().orElse(null);
    }

    /**
     * The reviewer's finding on a player: a test player held to the world's blocks, walked by the server as its client would walk it
     * ({@code Holds.travel}), rides a deck flying at over 6 blocks a second within 0.05 of its spot, and hopping off and back down it is
     * where it left the deck, within 0.1: the air's drag on its walk takes none of the deck's speed it kept (before, it fell back by
     * blocks), and it slides on no further when it lands.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerHeldToTheWorldHopsOnAMovingDeckAndLandsOnItsSpot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(473_000, 230, 3_300);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, world.x, world.y, world.z);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                Runnable tidy = () -> {
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                // A player's move is its client's; here the server runs it each tick, as a client would.
                Runnable walk = () -> {
                    player.doTick();
                    Holds.travel(player);
                };
                eachTick(helper, walk, 5, () -> {
                    Vec3 onDeck = deck.ship().logicalPose().transformPositionInverse(player.position());
                    Vec3 deckFrom = deck.world(deck.local(0.0, 0.0, 0.0));
                    HeldDecks.setMoving(deck, 0.0, new Vec3(6.0, 0.0, -3.0));
                    eachTick(helper, walk, 15, () -> {
                        if (!onItsSpot(helper, deck, player, onDeck, deckFrom, 1.5, 0.05, "riding", tidy)) {
                            return;
                        }
                        Holds.of(player).velocity = new Vec3(0.0, 0.3, 0.0);
                        eachTick(helper, walk, 3, () -> {
                            Hold air = Holds.of(player);
                            if (air == null || air.grounded) {
                                tidy.run();
                                helper.fail("the player did not leave the deck: held " + (air != null) + ", grounded " + (air != null && air.grounded));
                                return;
                            }
                            whenLanded(helper, () -> Holds.of(player), walk, 40, tidy, () -> eachTick(helper, walk, 10, () -> {
                                if (onItsSpot(helper, deck, player, onDeck, deckFrom, 4.0, 0.1, "after a hop", tidy)) {
                                    tidy.run();
                                    helper.succeed();
                                }
                            }));
                        });
                    });
                });
            });
        });
    }

    /**
     * The reviewer's finding on a sinking deck: a player's client rides its own copy of the deck, which lags the server's, so on a sinking
     * deck it claims feet a little above the server's deck, all the way down. A test player held to the world's blocks on a deck sinking at
     * 3 blocks a second claims, each tick, feet 0.3 above the server's deck at its spot (as a client a few ticks behind does), for 70 ticks,
     * 10.5 blocks; then the deck stops and it claims feet on the deck. It is not hurt: its fall is counted over the deck, not as the
     * 10.5 blocks it went down (before, about 7 points of fall damage at the bottom).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerRidingASinkingDeckIsNotHurtAtTheBottom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(479_000, 230, 3_300);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, world.x, world.y, world.z);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                Vec3 spot = deck.ship().logicalPose().transformPositionInverse(world);
                Runnable tidy = () -> {
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                double[] gap = {0.3};
                // Its client's claim: the feet over the deck's spot, by the gap; the server sees ships through the player's own watch.
                Runnable claim = () -> {
                    player.doTick();
                    com.voidreclaimer.body.ShipMotion.watch(player);
                    Hold hold = Holds.of(player);
                    if (hold != null) {
                        Vec3 feet = deck.ship().logicalPose().transformPosition(spot).add(0.0, gap[0], 0.0);
                        Holds.acceptMove(player, new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, feet, Vec3.ZERO));
                    }
                };
                HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, -3.0, 0.0));
                eachTick(helper, claim, 70, () -> {
                    HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, 3.0, 0.0));
                    gap[0] = 0.0;
                    eachTick(helper, claim, 10, () -> {
                        Hold hold = Holds.of(player);
                        double sunk = world.y - deck.world(deck.local(1.0, 0.0, 0.0)).y;
                        String facts = String.format(Locale.ROOT, "held %s, standing %s, the deck sank %.2f, health %.1f of %.1f", hold != null,
                                hold != null && hold.grounded, sunk, player.getHealth(), player.getMaxHealth());
                        tidy.run();
                        helper.assertTrue(hold != null && hold.grounded, "the player is not standing on the deck: " + facts);
                        helper.assertTrue(sunk > 8.0, "the deck did not sink: " + facts);
                        helper.assertTrue(player.getHealth() >= player.getMaxHealth(), "riding the deck down hurt the player at the bottom: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A sneaking player held to the world's blocks stops at their edge with a ship beside it: a ship of one block, level with the floor past
     * its edge, 0.2 from the player's side and under nothing on its way. It walks off once it stops sneaking. The stop was off wherever a
     * ship was near (known issue {@code ship-meets-walker}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aSneakingPlayerHeldToTheWorldStopsAtAnEdgeWithAShipBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_620_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, 4, 4))) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            // The ship first, so the floor laid against it is the world's.
            HeldDecks.Deck ship = HeldDecks.build(space, pos.offset(3, 0, 1), 0, new org.joml.Quaterniond(), (level, top) -> {});
            Iterable<BlockPos> floor = BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2));
            floor.forEach(at -> space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Vec3 top = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, top.x, top.y, top.z);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, PULL, HoldRule.axis(Direction.UP));
                HeldPlayerGameTests.sneakToAnEdge(helper, player, top, () -> {
                    TestPlayers.remove(player);
                    floor.forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                    ship.remove(space);
                });
            });
        });
    }

    /**
     * The same on a ship's deck that leans 10 degrees, for two players held to the world's blocks, one sneaking up the lean and one down it:
     * each stops at its edge and stays on the deck, and walks off once it stops sneaking. Before, the side of the leaning deck counted as
     * floor past the upper edge, and the pull slid the other over the lower one (the reviewer of {@code sneak-edge-both-frames}).
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "held_edges")
    public static void sneakingPlayersHeldToTheWorldStopAtBothEdgesOfALeaningDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_672_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            double lean = Math.toRadians(10.0);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond().rotateZ(lean), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 top = deck.world(deck.top());
                net.minecraft.server.level.ServerPlayer[] players = new net.minecraft.server.level.ServerPlayer[2];
                for (int i = 0; i < 2; i++) {
                    // The first up the lean, along +x, the second down it, each on its own lane.
                    players[i] = TestPlayers.survivalInDeepSpace(helper, top.x, top.y + 0.1, top.z + (i == 0 ? 1.2 : -1.2));
                    players[i].setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                    players[i].setYRot(i == 0 ? -90f : 90f);
                    players[i].setYHeadRot(players[i].getYRot());
                    players[i].setXRot(0f);
                    Holds.holdInWorld(players[i], Direction.UP, PULL, HoldRule.axis(Direction.UP));
                }
                Vec3[] stopped = new Vec3[2];
                boolean[] standing = new boolean[2];
                HeldPlayerGameTests.tick(helper, 0, 220, at -> {
                    for (int i = 0; i < 2; i++) {
                        boolean sneaking = at < 170;
                        players[i].setShiftKeyDown(sneaking);
                        players[i].zza = at < 10 ? 0.0f : sneaking ? 0.98f * 0.3f : 0.98f;
                        Hold hold = Holds.of(players[i]);
                        if (at == 169 && hold != null) {
                            stopped[i] = hold.feet.subtract(top);
                            standing[i] = hold.grounded;
                        }
                        Holds.travel(players[i]);
                    }
                }, () -> {
                    double edge = 2.5 * Math.cos(lean);
                    boolean[] atEdge = new boolean[2];
                    boolean[] off = new boolean[2];
                    StringBuilder facts = new StringBuilder("the edges are " + edge + " from the middle");
                    for (int i = 0; i < 2; i++) {
                        Hold hold = Holds.of(players[i]);
                        Vec3 after = hold == null ? null : hold.feet.subtract(top);
                        double back = stopped[i] == null ? Double.NaN : (i == 0 ? stopped[i].x : -stopped[i].x) - 0.3;
                        atEdge[i] = standing[i] && back < edge && back > edge - 0.1;
                        off[i] = after != null && after.y < -2.0;
                        facts.append(i == 0 ? "; up the lean" : "; down the lean").append(" it came to ").append(stopped[i]).append(", standing ")
                                .append(standing[i]).append(", and walking on to ").append(after);
                        Holds.release(players[i]);
                        TestPlayers.remove(players[i]);
                    }
                    VoidReclaimer.LOGGER.info("HOLD edges of a leaning deck: {}", facts);
                    deck.remove(space);
                    helper.assertTrue(atEdge[0], "the one going up did not stop at the edge: " + facts);
                    helper.assertTrue(atEdge[1], "the one going down did not stop at the edge: " + facts);
                    helper.assertTrue(off[0] && off[1], "they did not walk off once they stopped sneaking: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /** {@code tick} once a tick for {@code ticks} ticks, a new task each tick, then {@code done}. */
    private static void eachTick(GameTestHelper helper, Runnable tick, int ticks, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> {
            tick.run();
            eachTick(helper, tick, ticks - 1, done);
        });
    }

    /**
     * {@code done} once the hold stands again, {@code tick} running once a tick until then; after {@code ticks} ticks of not, tidies up
     * and fails the test.
     */
    private static void whenLanded(GameTestHelper helper, java.util.function.Supplier<Hold> hold, Runnable tick, int ticks, Runnable tidy, Runnable done) {
        Hold now = hold.get();
        if (now != null && now.grounded) {
            done.run();
        } else if (ticks <= 0) {
            tidy.run();
            helper.fail("it did not land: held " + (now != null));
        } else {
            helper.runAfterDelay(1, () -> {
                tick.run();
                whenLanded(helper, hold, tick, ticks - 1, tidy, done);
            });
        }
    }

    /**
     * Whether {@code body} is held in the world's frame, stands on the deck and is within {@code within} of its spot on it, the deck having
     * flown at least {@code least} blocks; if not, tidies up and fails the test.
     */
    private static boolean onItsSpot(GameTestHelper helper, HeldDecks.Deck deck, Entity body, Vec3 onDeck, Vec3 deckFrom, double least, double within,
            String when, Runnable tidy) {
        Hold hold = Holds.of(body);
        Vec3 now = deck.ship().logicalPose().transformPositionInverse(body.position());
        double flown = deck.world(deck.local(0.0, 0.0, 0.0)).distanceTo(deckFrom);
        String facts = String.format(Locale.ROOT, "%s: held %s, grounded %s, the deck flew %.2f, the body on the deck at %s (began %s), %.3f off its spot",
                when, hold != null && Holds.isWorld(hold.ship), hold != null && hold.grounded, flown, now, onDeck, now.distanceTo(onDeck));
        if (hold != null && Holds.isWorld(hold.ship) && hold.grounded && flown >= least && now.distanceTo(onDeck) <= within) {
            return true;
        }
        tidy.run();
        helper.fail(hold == null || !Holds.isWorld(hold.ship) ? "it is not held in the world's frame: " + facts
                : flown < least ? "the deck did not fly: " + facts : "it is not on its spot on the deck: " + facts);
        return false;
    }
}
