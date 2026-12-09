package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The hold rule (Phase 1.2): a Gravity Generator's field on a ship takes the bodies it reaches into the ship's frame, unless they are
 * tagged {@code #void_reclaimer:never_held} or {@code BodyHoldEvent.Enter} refuses them, and lets them go when it no longer reaches them.
 * Behind config {@code gravity.holdBodies}, which these tests turn on in batches of their own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldRuleGameTests {
    private HeldRuleGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static <T extends Entity> T spawn(ServerLevel level, HeldDecks.Deck deck, T entity, Vec3 local) {
        Vec3 world = deck.world(local);
        entity.moveTo(world.x, world.y, world.z, 0f, 0f);
        if (entity instanceof Mob mob) {
            mob.goalSelector.removeAllGoals(goal -> true);
        }
        level.addFreshEntity(entity);
        return entity;
    }

    /**
     * On a deck turned 45° with a generator on it, a pig is taken into the deck's frame and comes to rest on it, standing; a cow (tagged by
     * the GameTest pack), a shulker (tagged by default: it builds its own upright box, known issue L37) and a pig the hold event refuses are
     * not; switching the field off lets the pig go.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_on")
    public static void aShipsFieldHoldsWhatItReachesAndLetsGoWhenOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 2.0, 1.5));
                Entity cow = spawn(space, deck, EntityType.COW.create(space), deck.local(-1.5, 2.0, 1.5));
                Entity refused = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 2.0, -1.5));
                Entity shulker = spawn(space, deck, EntityType.SHULKER.create(space), deck.local(-1.5, 2.0, -1.5));
                refused.addTag(TestEventListeners.REFUSE_HOLD);
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    String facts = String.format(Locale.ROOT, "pig held %s (up %s, standing %s, %.4f off the deck), cow held %s, shulker held %s, refused pig held %s", hold != null,
                            hold == null ? null : hold.up, hold != null && hold.grounded, deck.above(pig), Holds.isHeld(cow), Holds.isHeld(shulker), Holds.isHeld(refused));
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP, "the deck's field did not hold the pig: " + facts);
                    helper.assertTrue(hold.grounded && Math.abs(deck.above(pig)) <= 0.02, "the held pig is not standing on the deck: " + facts);
                    helper.assertTrue(!Holds.isHeld(cow), "a cow, tagged never held, was held: " + facts);
                    helper.assertTrue(!Holds.isHeld(shulker), "a shulker, tagged never held by default, was held: " + facts);
                    helper.assertTrue(!Holds.isHeld(refused), "the hold event's refusal was not kept: " + facts);
                    var generator = HeldDecks.generatorAboard(space, deck);
                    helper.assertTrue(generator != null, "no generator aboard");
                    generator.setStrength(0.0);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(!Holds.isHeld(pig), "the pig is still held with the field off");
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        pig.discard();
                        cow.discard();
                        shulker.discard();
                        refused.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A ship's field holds loose items, XP orbs and parked shells too, bringing them to rest on the deck; a linked player's own body (a
     * mirror) stays where the player left it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_loose")
    public static void itemsXpAndShellsAreHeldButNotAMirror(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_200, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Vec3 itemAt = deck.world(deck.local(2.5, 1.5, 2.5));
                var item = new net.minecraft.world.entity.item.ItemEntity(space, itemAt.x, itemAt.y, itemAt.z, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
                item.setDeltaMovement(Vec3.ZERO);
                space.addFreshEntity(item);
                Vec3 orbAt = deck.world(deck.local(-1.5, 1.5, 2.5));
                var orb = new net.minecraft.world.entity.ExperienceOrb(space, orbAt.x, orbAt.y, orbAt.z, 3);
                orb.setDeltaMovement(Vec3.ZERO);
                space.addFreshEntity(orb);
                var shell = com.voidreclaimer.link.BodyHost.spawn(space, deck.world(deck.local(1.5, 2.0, -1.0)), com.voidreclaimer.link.HostRole.SHELL,
                        com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), null);
                var mirror = com.voidreclaimer.link.BodyHost.spawn(space, deck.world(deck.local(-1.5, 2.0, -1.0)), com.voidreclaimer.link.HostRole.MIRROR,
                        com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), null);
                helper.runAfterDelay(60, () -> {
                    String facts = String.format(Locale.ROOT, "item held %s, %.3f off the deck; orb held %s, %.3f off; shell held %s, %.3f off; mirror held %s",
                            Holds.isHeld(item), deck.above(item), Holds.isHeld(orb), deck.above(orb), Holds.isHeld(shell), deck.above(shell), Holds.isHeld(mirror));
                    helper.assertTrue(Holds.isHeld(item) && Math.abs(deck.above(item)) <= 0.02, "the item was not held to the deck: " + facts);
                    helper.assertTrue(Holds.isHeld(orb) && Math.abs(deck.above(orb)) <= 0.02, "the orb was not held to the deck: " + facts);
                    helper.assertTrue(Holds.isHeld(shell) && Math.abs(deck.above(shell)) <= 0.02, "the shell was not held to the deck: " + facts);
                    helper.assertTrue(!Holds.isHeld(mirror), "a mirror was held: " + facts);
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    for (Entity entity : java.util.List.of(item, orb, shell, mirror)) {
                        Holds.release(entity);
                        entity.discard();
                    }
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A deck turned over is a ceiling: a pig under it is pulled up onto it and held there, standing, unhurt. Vanilla's world-upright box of a
     * body standing on a ceiling sits in the ceiling, so the field is sampled where the body really is. (It can't suffocate there: vanilla's
     * check looks at world blocks, and a ship's are in its plot.)
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_ceiling")
    public static void aPigStandsOnACeilingUnhurt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(180)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 1.5, 1.5));
                helper.runAfterDelay(100, () -> {
                    Hold hold = Holds.of(pig);
                    String facts = String.format(Locale.ROOT, "held %s, standing %s, %.4f off the ceiling, health %.1f of %.1f", hold != null, hold != null && hold.grounded,
                            deck.above(pig), ((net.minecraft.world.entity.LivingEntity) pig).getHealth(), ((net.minecraft.world.entity.LivingEntity) pig).getMaxHealth());
                    helper.assertTrue(hold != null && hold.grounded && Math.abs(deck.above(pig)) <= 0.02, "the pig is not standing on the ceiling: " + facts);
                    helper.assertTrue(((net.minecraft.world.entity.LivingEntity) pig).getHealth() == ((net.minecraft.world.entity.LivingEntity) pig).getMaxHealth(), "the pig was hurt: " + facts);
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A point field holds a pig on the face nearest its way, and keeps its up exactly (plan step 3.2): away from the field's centre, not
     * the face's axis. The pig stands off the middle of a generator's top, so its way leans well off the deck's up; that way is what it
     * saves, too, and what a client works out from the fields it sees ({@code Holds.refreshUp}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_point")
    public static void aPointFieldKeepsItsUpExactly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(321_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8);
                if (level.getBlockEntity(top) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
                    generator.setMode(com.voidreclaimer.space.GravityMode.POINT);
                }
            });
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(0.6, 3.0, 0.3));
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    var generator = HeldDecks.generatorAboard(space, deck);
                    helper.assertTrue(generator != null && generator.mode() == com.voidreclaimer.space.GravityMode.POINT, "no point field aboard");
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP && hold.grounded,
                            "the point field did not stand the pig on the generator's top: " + (hold == null ? "not held" : "up " + hold.up + ", standing " + hold.grounded));
                    Vec3 centre = deck.ship().logicalPose().transformPositionInverse(Holds.centre(pig));
                    Vec3 away = centre.subtract(Vec3.atCenterOf(generator.getBlockPos())).normalize();
                    double off = Math.acos(Math.min(1.0, hold.exactUp.dot(away)));
                    double lean = Math.acos(Math.min(1.0, hold.exactUp.y));
                    String facts = String.format(Locale.ROOT, "exact up %s, away from the centre %s (%.5f rad off), %.3f rad off the deck's up", hold.exactUp, away, off, lean);
                    helper.assertTrue(Math.abs(hold.exactUp.length() - 1.0) < 1.0E-9 && off < 1.0E-3, "the hold's up is not the field's way: " + facts);
                    helper.assertTrue(lean > 0.2, "the hold's up is the face's, not the field's way: " + facts);
                    // What a client does before each move, from the fields it sees: the same way, from the face's axis.
                    Vec3 ruled = hold.exactUp;
                    hold.exactUp = new Vec3(0, 1, 0);
                    Holds.refreshUp(pig, hold);
                    helper.assertTrue(hold.exactUp.distanceTo(ruled) < 1.0E-9, "the client's way " + hold.exactUp + " is not the rule's " + ruled);
                    // The saved tag carries the hold; the pig, still held, keeps none of its own (Holds.afterSave).
                    var tag = pig.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    var savedTag = tag.getCompound(net.neoforged.neoforge.attachment.AttachmentHolder.ATTACHMENTS_NBT_KEY)
                            .get(com.voidreclaimer.VoidReclaimer.id("saved_hold").toString());
                    var saved = savedTag == null ? null
                            : com.voidreclaimer.space.hold.SavedHold.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, savedTag).result().orElse(null);
                    helper.assertTrue(saved != null && saved.exactUp().equals(hold.exactUp), "the saved hold's up is " + (saved == null ? null : saved.exactUp()) + ": " + facts);
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Off its face's axis a held body moves as a box turned to its exact up (plan step 3.2c). A pig stands off the middle of a deck with a
     * point field's generator built into it: it comes to rest leaning along its exact up with the bottom of its turned box on the deck, and
     * stays where it stands rather than sliding to the middle (it is pressed onto the face it stands on, a default the owner may change).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_point_lean")
    public static void aPigOffCentreOnAPointFieldStandsLeaning(GameTestHelper helper) {
        BlockPos pos = new BlockPos(321_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> pointGenerator(level, top.below()));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(0.55, 0.4, 0.35));
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP && hold.grounded,
                            "the point field did not stand the pig on the deck: " + (hold == null ? "not held" : "up " + hold.up + ", standing " + hold.grounded));
                    double lean = Math.acos(Math.min(1.0, hold.exactUp.y));
                    double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(hold.exactUp, hold.feet, pig.getBbWidth(), pig.getBbHeight())
                            .bounds().minY - deck.top().y;
                    String facts = String.format(Locale.ROOT, "exact up %s, %.3f rad off the deck's up; its turned box's bottom %.4f above the deck",
                            hold.exactUp, lean, bottom);
                    helper.assertTrue(lean > 0.3, "the pig stands too near the middle to lean: " + facts);
                    helper.assertTrue(bottom > -0.01 && bottom < 0.02, "the pig's box is not turned to its up on the deck: " + facts);
                    Vec3 feet = hold.feet;
                    helper.runAfterDelay(20, () -> {
                        String after = String.format(Locale.ROOT, "%s; 20 ticks on it moved %.4f and goes %.4f b/t, standing %s", facts,
                                hold.feet.distanceTo(feet), hold.velocity.length(), hold.grounded);
                        helper.assertTrue(Holds.of(pig) == hold && hold.grounded && hold.feet.distanceTo(feet) < 0.005 && hold.velocity.length() < 0.01,
                                "the pig did not stay where it stood: " + after);
                        VoidReclaimer.LOGGER.info("Point lean: {}", after);
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(pig);
                        pig.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * What is wrong with a leaning body's eyes or box (plan step 3.2d), or nothing: each is along its exact up from its feet, by
     * the ship's pose, and its own box is the world box round its box turned to that up, not the one standing on its face's axis.
     */
    private static String leaningBox(Entity body, Hold hold, dev.ryanhcode.sable.companion.math.Pose3dc pose) {
        Vec3 eyes = pose.transformPosition(hold.feet.add(hold.exactUp.scale(body.getEyeHeight())));
        Vec3 onAxis = pose.transformPosition(hold.feet.add(hold.upVector().scale(body.getEyeHeight())));
        AABB turned = null;
        for (Vec3 corner : com.voidreclaimer.body.BodyBoxes.corners(
                com.voidreclaimer.space.hold.TurnedSweep.bodyBox(hold.exactUp, hold.feet, body.getBbWidth(), body.getBbHeight()))) {
            Vec3 at = pose.transformPosition(corner);
            turned = turned == null ? new AABB(at, at) : turned.minmax(new AABB(at, at));
        }
        AABB own = body.getBoundingBox();
        double boxOff = Math.max(new Vec3(own.minX, own.minY, own.minZ).distanceTo(new Vec3(turned.minX, turned.minY, turned.minZ)),
                new Vec3(own.maxX, own.maxY, own.maxZ).distanceTo(new Vec3(turned.maxX, turned.maxY, turned.maxZ)));
        Vec3 lit = Holds.eyes(body);
        java.util.List<String> wrong = new java.util.ArrayList<>();
        if (eyes.distanceTo(onAxis) < 0.05) {
            wrong.add(String.format(Locale.ROOT, "its eyes along its exact up are only %.4f from those on the axis: the check shows nothing", eyes.distanceTo(onAxis)));
        }
        if (lit == null || lit.distanceTo(eyes) > 1.0E-6) {
            wrong.add(String.format(Locale.ROOT, "Holds.eyes is %s, %.4f from %s", lit, lit == null ? Double.NaN : lit.distanceTo(eyes), eyes));
        }
        if (body.getEyePosition().distanceTo(eyes) > 1.0E-4) {
            wrong.add(String.format(Locale.ROOT, "its eye position is %s, %.4f from %s", body.getEyePosition(), body.getEyePosition().distanceTo(eyes), eyes));
        }
        if (boxOff > 1.0E-6) {
            wrong.add(String.format(Locale.ROOT, "its box is %s, %.4f from the turned box's bounds %s", own, boxOff, turned));
        }
        org.joml.Quaterniond drawn = Holds.drawnTurn(body, pose, 1.0f);
        org.joml.Vector3d drawnUp = drawn == null ? null : drawn.transform(new org.joml.Vector3d(0, 1, 0));
        Vec3 worldUp = pose.transformNormal(hold.exactUp).normalize();
        if (drawnUp == null || new Vec3(drawnUp.x, drawnUp.y, drawnUp.z).distanceTo(worldUp) > 1.0E-6) {
            wrong.add("it is drawn with its up " + drawnUp + ", not its exact up in the world " + worldUp);
        }
        return String.join("; ", wrong);
    }

    /**
     * A case where a leaning body's turned square at its eyes and a square across its face's axis give different answers to the wall
     * check (PROGRESS 1985): for the one check, its feet are put along its box's up until its eyes stand a little short of the next
     * block along the axis, so a square across the axis, 0.5E-6 thick, stays in its own block, while the turned square's furthest
     * corner reaches half its reach into the next. A block of iron where that corner is, is a wall its eyes are in; with none it is
     * in none. The feet go back and the iron goes before anything ticks. {@code facts[0]} says what was seen, {@code facts[1]} what
     * was wrong. The face's way must be a positive one (east here).
     */
    private static boolean turnedWallTells(ServerLevel space, Entity pig, Hold hold, String[] facts) {
        Direction.Axis axis = hold.up.getAxis();
        Vec3 up = Holds.boxUp(hold);
        Vec3 feet = hold.feet;
        double across = pig.getBbWidth() * 0.8 / 2.0;
        // How far past the eyes along the axis the turned square reaches: its furthest corner, the square standing at nought.
        com.voidreclaimer.body.BodyBoxes.Box square = new com.voidreclaimer.body.BodyBoxes.Box("eyes", new org.joml.Vector3d(),
                new org.joml.Vector3d(across, 0.5E-6, across), com.voidreclaimer.space.hold.TurnedSweep.turnTo(up));
        double reach = com.voidreclaimer.body.BodyBoxes.corners(square).stream().mapToDouble(corner -> corner.get(axis)).max().orElse(0.0);
        double before = feet.add(up.scale(pig.getEyeHeight())).get(axis);
        double target = Math.floor(before) + 1.0 - reach / 2.0;
        if (target < before) {
            target += 1.0;
        }
        // Lifted, never pushed into the ball.
        double lift = (target - before) / up.get(axis);
        Vec3 eyes = feet.add(up.scale(lift + pig.getEyeHeight()));
        Vec3 corner = com.voidreclaimer.body.BodyBoxes.corners(new com.voidreclaimer.body.BodyBoxes.Box("eyes", new org.joml.Vector3d(eyes.x, eyes.y, eyes.z),
                square.half(), square.turn())).stream().max(java.util.Comparator.comparingDouble(at -> at.get(axis))).orElseThrow();
        BlockPos wall = BlockPos.containing(corner);
        BlockPos own = BlockPos.containing(eyes);
        java.util.List<String> wrong = new java.util.ArrayList<>();
        if (reach < 0.05) {
            wrong.add("the turned square reaches only " + reach + " along the axis: the pig hardly leans");
        }
        if (net.minecraft.util.Mth.floor(eyes.get(axis) + 0.5E-6) != own.get(axis) || wall.get(axis) != own.get(axis) + 1) {
            wrong.add("the axis's square would reach the iron too, or the corner is not in the next block: eyes " + eyes + " in " + own + ", corner " + corner + " in " + wall);
        }
        boolean free = space.getBlockState(wall).isAir();
        hold.feet = feet.add(up.scale(lift));
        Boolean open = Holds.inWall(pig);
        Boolean walled = null;
        if (free) {
            space.setBlock(wall, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
            walled = Holds.inWall(pig);
            space.setBlock(wall, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        } else {
            wrong.add("the block where the corner is was not air: " + space.getBlockState(wall));
        }
        hold.feet = feet;
        if (!Boolean.FALSE.equals(open)) {
            wrong.add("with no iron its eyes were in a wall (" + open + ")");
        }
        if (free && !Boolean.TRUE.equals(walled)) {
            wrong.add("its eyes were not in the iron its turned square reaches (" + walled + ")");
        }
        facts[0] = String.format(Locale.ROOT, "lifted %.4f along its box's up %s, eyes %.4f along the axis (block %d), the turned square reaching %.4f past them to %.4f (block %d); "
                + "with no iron in a wall %s, with iron %s", lift, up, eyes.get(axis), own.get(axis), reach, corner.get(axis), wall.get(axis), open, walled);
        facts[1] = String.join("; ", wrong);
        return wrong.isEmpty();
    }

    /**
     * A pig dropped beside a ball of iron five blocks across, a point field's generator at its middle (plan step 3.2c), is held to the
     * ball's side, not its top, and comes to rest on it leaning along its exact up off that side's axis, and stays. Let go, its
     * world-upright box would stand half in the ball, so it is lifted clear along the up its box stands along, not the side's axis.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_point_ball")
    public static void aPigDroppedBesideABallRestsOnItsSide(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // The ball stands on a one-block deck, its middle block two above the deck's top block.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 0, new Quaterniond(), (level, top) -> {
                BlockPos middle = top.above(2);
                for (BlockPos at : BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2))) {
                    if (at.distSqr(middle) <= 6.25) {
                        level.setBlock(at, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
                pointGenerator(level, middle);
            });
            Vec3 middle = deck.local(0.0, 2.5, 0.0);
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), middle.add(3.4, 0.5, 1.0));
                helper.runAfterDelay(80, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.EAST && hold.grounded,
                            "the ball's field did not stand the pig on its side: " + (hold == null ? "not held" : "up " + hold.up + ", standing " + hold.grounded));
                    double lean = Math.acos(Math.min(1.0, hold.exactUp.x));
                    // The ball's east side is the face of its blocks two east of the middle one.
                    double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(hold.exactUp, hold.feet, pig.getBbWidth(), pig.getBbHeight())
                            .bounds().minX - (middle.x + 2.5);
                    String facts = String.format(Locale.ROOT, "exact up %s, %.3f rad off east; its turned box %.4f out from the ball's side",
                            hold.exactUp, lean, bottom);
                    helper.assertTrue(lean > 0.15, "the pig's up is too near east to lean: " + facts);
                    helper.assertTrue(bottom > -0.01 && bottom < 0.02, "the pig's box is not turned to its up on the ball's side: " + facts);
                    Vec3 feet = hold.feet;
                    helper.runAfterDelay(20, () -> {
                        String after = String.format(Locale.ROOT, "%s; 20 ticks on it moved %.4f and goes %.4f b/t, standing %s", facts,
                                hold.feet.distanceTo(feet), hold.velocity.length(), hold.grounded);
                        helper.assertTrue(Holds.of(pig) == hold && hold.grounded && hold.feet.distanceTo(feet) < 0.005 && hold.velocity.length() < 0.01,
                                "the pig did not stay on the ball's side: " + after);
                        VoidReclaimer.LOGGER.info("Point ball: {}", after);
                        String box = leaningBox(pig, hold, deck.ship().logicalPose());
                        // Its eyes are in the open; a block of iron put where they are, in the ship's coordinates, is a wall they are in.
                        Boolean open = Holds.inWall(pig);
                        BlockPos eyes = BlockPos.containing(hold.feet.add(hold.exactUp.scale(pig.getEyeHeight())));
                        space.setBlock(eyes, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        Boolean walled = Holds.inWall(pig);
                        space.setBlock(eyes, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        String[] turnedWall = new String[2];
                        boolean turnedRight = turnedWallTells(space, pig, hold, turnedWall);
                        // Let go, its world-upright box would stand half in the ball's side: it is lifted clear along the up its box
                        // stands along, off the face's axis, not along east.
                        Vec3 up = deck.ship().logicalPose().transformNormal(Holds.boxUp(hold)).normalize();
                        Vec3 before = pig.position();
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(pig);
                        Vec3 lift = pig.position().subtract(before);
                        double offUp = lift.length() == 0.0 ? Math.PI : Math.acos(Math.min(1.0, lift.normalize().dot(up)));
                        String lifted = String.format(Locale.ROOT, "let go, it was lifted %.4f, %.5f rad off its box's up %s, %.4f off east",
                                lift.length(), offUp, up, lift.length() == 0.0 ? Math.PI : Math.acos(Math.min(1.0, lift.normalize().x)));
                        VoidReclaimer.LOGGER.info("Point ball: {}", lifted);
                        pig.discard();
                        deck.remove(space);
                        helper.assertTrue(box.isEmpty(), "a leaning pig's box and eyes are not along its exact up: " + box + " (" + facts + ")");
                        helper.assertTrue(Boolean.FALSE.equals(open) && Boolean.TRUE.equals(walled),
                                "a leaning pig's eyes are in a wall with none there (" + open + ") or not in the block put on them (" + walled + ")");
                        VoidReclaimer.LOGGER.info("Point ball: turned wall: {}", turnedWall[0]);
                        helper.assertTrue(turnedRight, "a leaning pig's wall check is not its turned square's: " + turnedWall[0] + "; " + turnedWall[1]);
                        helper.assertTrue(lift.length() > 0.1 && offUp < 1.0E-3,
                                "a leaning pig let go off a ball's side was not lifted clear along its box's up: " + lifted + " (" + facts + ")");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A pig standing on a deck held by a plane field whose generator then switches to a point field (plan step 3.2c): the hold stays, and
     * the pig's box turns from the deck's up to its exact up on the deck, not into it. There its corner would dip about 0.3, more
     * than one tick's push ({@code BodyBoxes.MOST_PUSH}), so it turns part of the way a tick, and it comes to rest leaning with its box's bottom on the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_point_switch")
    public static void aStandingPigTurnsWhenItsFieldBecomesAPoint(GameTestHelper helper) {
        BlockPos pos = new BlockPos(323_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> HeldDecks.generatorOn(level, top.below(), BlockPos.ZERO, 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(0.55, 0.4, 0.47));
                helper.runAfterDelay(40, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP && hold.grounded
                                    && com.voidreclaimer.space.hold.TurnedSweep.onAxis(hold.exactUp, Direction.UP),
                            "the plane field did not stand the pig on the deck: " + (hold == null ? "not held" : "up " + hold.exactUp + ", standing " + hold.grounded));
                    com.voidreclaimer.station.GravityGeneratorBlockEntity generator = HeldDecks.generatorAboard(space, deck);
                    helper.assertTrue(generator != null, "no generator aboard the deck");
                    generator.setMode(com.voidreclaimer.space.GravityMode.POINT);
                    helper.runAfterDelay(30, () -> {
                        double lean = Math.acos(Math.min(1.0, hold.exactUp.y));
                        double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(hold.exactUp, hold.feet, pig.getBbWidth(), pig.getBbHeight())
                                .bounds().minY - deck.top().y;
                        Hold now = Holds.of(pig);
                        String facts = String.format(Locale.ROOT, "same hold %s, up %s; exact up %s, %.3f rad off the deck's up; its turned box's bottom %.4f above the deck; "
                                + "held now %s", now == hold, hold.up, hold.exactUp, lean, bottom,
                                now == null ? "not" : now.up + " " + now.exactUp + " feet " + now.feet + " standing " + now.grounded + " (deck top " + deck.top() + ")");
                        VoidReclaimer.LOGGER.info("Point switch: {}", facts);
                        helper.assertTrue(Holds.of(pig) == hold && hold.up == Direction.UP && hold.grounded, "the pig is no longer held standing on the deck's top: " + facts);
                        // Its feet rose by the whole turn's push: more than one tick's, so it turned in parts.
                        double lift = hold.feet.y - deck.top().y;
                        helper.assertTrue(lean > 0.3 && lift > com.voidreclaimer.body.BodyBoxes.MOST_PUSH,
                                "the pig stands too near the middle to need a turn in parts: lifted " + lift + "; " + facts);
                        helper.assertTrue(bottom > -0.01 && bottom < 0.02, "the pig's box did not turn to its up on the deck: " + facts);
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(pig);
                        pig.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A body held by a ship's field meets the world's blocks too (the owner's answer of 2026-11-09): a pig dropped in the field of a deck
     * turned 30 degrees, over a flat floor of the world's stone beside the deck, stands on the floor rather than sinking through it, as it
     * did over the tour's floor, and stays where it stands, though in the deck's frame that floor leans 30 degrees (the reviewer's finding:
     * it crept down it for good).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_world_floor")
    public static void aHeldPigStandsStillOnTheWorldsFloorBesideItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(30)),
                    (level, top) -> HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8));
            Vec3 middle = deck.world(deck.local(0.0, 0.0, 0.0));
            // Its top above the deck's plane where the pig lands, so the pig stays in front of the plane field.
            int floorY = (int) Math.ceil(middle.y);
            java.util.List<BlockPos> floor = new java.util.ArrayList<>();
            for (int x = 3; x <= 5; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos at = BlockPos.containing(middle.x + x, floorY, middle.z + z);
                    floor.add(at);
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                }
            }
            helper.runAfterDelay(5, () -> {
                Entity pig = EntityType.PIG.create(space);
                pig.moveTo(middle.x + 4.5, floorY + 2.0, middle.z + 1.5);
                space.addFreshEntity(pig);
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    Vec3 feet = hold == null ? null : hold.feet;
                    helper.runAfterDelay(40, () -> {
                        Hold now = Holds.of(pig);
                        double moved = now == null || feet == null ? Double.NaN : now.feet.distanceTo(feet);
                        double bottom = pig.position().y - (floorY + 1);
                        String facts = now == null ? "not held, at " + pig.position()
                                : String.format(Locale.ROOT, "held, standing %s, moved %.4f in 40 ticks, speed %.4f, feet %.4f above the world's floor", now.grounded,
                                        moved, now.velocity.length(), bottom);
                        VoidReclaimer.LOGGER.info("World floor: {}", facts);
                        floor.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        if (now != null) {
                            Holds.release(pig);
                        }
                        pig.discard();
                        deck.remove(space);
                        // Upright in a frame leaning 30 degrees, a pig's box rests on a corner: its feet half its width times sin 30 above the floor.
                        double resting = pig.getBbWidth() / 2.0 * Math.sin(Math.toRadians(30));
                        helper.assertTrue(now != null && now.grounded && Math.abs(bottom - resting) < 0.02,
                                "the pig did not rest on the world's floor beside the deck (feet " + resting + " above it): " + facts);
                        helper.assertTrue(moved < 0.01 && now.velocity.length() < 0.01, "the pig crept on the world's floor: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A body held on a deck steps up onto the world's block beside it ({@code Holds.worldSweep}, the step the known issue "the step where the
     * world's blocks are beside a deck is untested" named): a pig walking off an unturned deck's east edge onto a world slab flush against it,
     * half a block above the deck's top and so within a pig's step (0.6), climbs onto the slab and stands on it, its feet half a block above the
     * deck's plane. Without the step it would stop at the slab's face, a foot short of the deck's edge.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_step_beside_deck")
    public static void aHeldPigStepsUpOntoTheWorldsSlabBesideItsDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(580_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            // Three slabs deep and three wide, flush against the deck's east edge, their tops half a block above the deck's: placed after the
            // deck is assembled, so they are the world's and not the ship's.
            Vec3 edge = deck.world(deck.local(3.5, 0.0, 0.0));
            java.util.List<BlockPos> slabs = new java.util.ArrayList<>();
            for (int x = 0; x < 3; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos at = BlockPos.containing(edge.x + 0.5 + x, edge.y + 0.5, edge.z + z);
                    slabs.add(at);
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE_SLAB.defaultBlockState(), 3);
                }
            }
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2.0, 0.3, 0.0));
                helper.runAfterDelay(20, () -> {
                    Hold hold = Holds.of(pig);
                    boolean settled = hold != null && hold.grounded && Math.abs(deck.above(pig)) < 0.02;
                    if (hold != null) {
                        hold.walk = new Vec3(0.1, 0.0, 0.0);
                    }
                    helper.runAfterDelay(30, () -> {
                        Hold now = Holds.of(pig);
                        double above = now == null ? Double.NaN : deck.above(pig);
                        double along = now == null ? Double.NaN : now.feet.x - deck.top().x;
                        String facts = String.format(Locale.ROOT, "settled on the deck first %s, held %s, standing %s, %.3f along the deck (its edge at 3.5) and %.3f above it "
                                + "(the slabs' tops at 0.5)", settled, now != null, now != null && now.grounded, along, above);
                        VoidReclaimer.LOGGER.info("World step beside a deck: {}", facts);
                        if (now != null) {
                            Holds.release(pig);
                        }
                        pig.discard();
                        slabs.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
                        deck.remove(space);
                        helper.assertTrue(settled, "the pig did not settle on the deck before it walked: " + facts);
                        helper.assertTrue(now != null && now.grounded && along > 3.6, "the pig did not walk off the deck onto the slabs: " + facts);
                        helper.assertTrue(Math.abs(above - 0.5) < 0.05, "the pig did not climb onto the slabs: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A running Gravity Generator at {@code at} with a point field reaching 8 blocks: for {@link HeldDecks#build}'s {@code extra}. */
    private static void pointGenerator(ServerLevel level, BlockPos at) {
        HeldDecks.generatorOn(level, at, BlockPos.ZERO, 8);
        if (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
            generator.setMode(com.voidreclaimer.space.GravityMode.POINT);
        }
    }

    /** With the switch off a ship's field holds nothing: the pig is pulled by zero-G's rules, as before. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_rule_off")
    public static void nothingIsHeldWithTheSwitchOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_200, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(false);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 2.0, 1.5));
                helper.runAfterDelay(40, () -> {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    helper.assertTrue(!Holds.isHeld(pig), "the switch is off and the pig is held");
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A caged magma cube does not drive the deck (the reviewer agent's idea, p1116-debug-batch): a real size-4 magma cube with its goals
     * kept is held on a sleeping deck inside a glass cage and hops as it likes for 400 ticks. A slime's hop goes along its frame's up
     * ({@code HeldMagmaHopMixin}), so it goes up and lands again and again, and each landing wakes the deck; but a fall begun at rest inside the
     * field pushes nothing, so the deck must end where it was, as still. It would also catch any later mob whose jump the mixin misses.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_magma_cage")
    public static void aCagedMagmaCubeDoesNotDriveTheDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(343_800, 230, 9_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> cage(level, top, 3, 6));
            helper.runAfterDelay(60, () -> {
                Vec3 from = deck.world(deck.top());
                MagmaCube cube = EntityType.MAGMA_CUBE.create(space);
                cube.setSize(4, true);
                cube.setPersistenceRequired();
                cube.setInvulnerable(true);
                Vec3 at = deck.world(deck.local(0.0, 0.05, 0.0));
                cube.moveTo(at.x, at.y, at.z, 0f, 0f);
                space.addFreshEntity(cube);
                Holds.hold(cube, deck.ship(), Direction.UP, HeldDecks.PULL);
                // landings, ticks held, the highest its feet rose above the deck, and whether it stood last tick
                double[] seen = new double[4];
                seen[3] = 1.0;
                watchCube(helper, deck, cube, seen, 400, () -> {
                    org.joml.Vector3d speed = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d());
                    double gone = deck.world(deck.top()).distanceTo(from);
                    boolean alive = cube.isAlive();
                    Holds.release(cube);
                    cube.discard();
                    deck.remove(space);
                    String facts = String.format(Locale.ROOT, "over 400 ticks a size-4 magma cube was held %d ticks, landed %d times and rose at most %.2f "
                            + "blocks; the deck goes %.6f b/s and has gone %.6f blocks", (int) seen[1], (int) seen[0], seen[2], speed.length(), gone);
                    VoidReclaimer.LOGGER.info("HOLD magma cage: {}", facts);
                    helper.assertTrue(alive && seen[1] >= 395, "the magma cube was not held all along: " + facts);
                    helper.assertTrue(seen[0] >= 3 && seen[2] > 0.5, "the magma cube did not hop, so the test shows nothing: " + facts);
                    helper.assertTrue(speed.length() < 1.0e-4 && gone < 1.0e-3, "a caged magma cube's hops drove the deck: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /** One tick of {@link #aCagedMagmaCubeDoesNotDriveTheDeck}'s watch, then the next, {@code left} times (a new task each tick). */
    private static void watchCube(GameTestHelper helper, HeldDecks.Deck deck, MagmaCube cube, double[] seen, int left, Runnable then) {
        if (left == 0) {
            then.run();
            return;
        }
        Hold hold = Holds.of(cube);
        if (hold != null) {
            seen[1]++;
            if (hold.grounded && seen[3] == 0.0) {
                seen[0]++;
            }
            seen[3] = hold.grounded ? 1.0 : 0.0;
            seen[2] = Math.max(seen[2], deck.above(cube));
        }
        helper.runAfterDelay(1, () -> watchCube(helper, deck, cube, seen, left - 1, then));
    }

    /**
     * A held slime and a held magma cube hop along their deck's up, not the world's (the known issue "Held slimes and magma cubes still hop
     * along the world's up", 2026-11-11): both, with their goals kept, are held on a deck turned 60° and hop as they like for 300 ticks.
     * Their own hops never reach the method the held-jump mixin answers for; a hop along the world's up has more than half its speed across
     * so steep a deck, so it walked them across it a block or more each time. Along the deck's up their feet come down where they went up.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "held_slime_hop")
    public static void aHeldSlimeHopsAlongItsDecksUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(344_400, 230, 9_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(60)), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                Slime slime = hopper(space, deck, EntityType.SLIME.create(space), -2.0);
                Slime cube = hopper(space, deck, EntityType.MAGMA_CUBE.create(space), 2.0);
                // for each: hops (landings), ticks held, the highest its feet rose above the deck, whether it stood last tick, and the
                // furthest its feet went across the deck from where they were set down
                double[][] seen = {{0, 0, 0, 1, 0}, {0, 0, 0, 1, 0}};
                Vec3[] from = {Holds.of(slime).feet, Holds.of(cube).feet};
                watchHops(helper, deck, new Slime[] {slime, cube}, from, seen, 300, () -> {
                    String facts = String.format(Locale.ROOT, "over 300 ticks on a deck at 60°: the slime %s; the magma cube %s",
                            hopFacts(seen[0]), hopFacts(seen[1]));
                    VoidReclaimer.LOGGER.info("HOLD slime hop: {}", facts);
                    for (Slime each : new Slime[] {slime, cube}) {
                        Holds.release(each);
                        each.discard();
                    }
                    deck.remove(space);
                    for (double[] one : seen) {
                        helper.assertTrue(one[1] >= 295, "a hopper was not held all along: " + facts);
                        helper.assertTrue(one[4] < 0.25, "a hopper's hops took it across its deck: " + facts);
                        helper.assertTrue(one[0] >= 3 && one[2] > 0.3, "a hopper did not hop, so the test shows nothing: " + facts);
                    }
                    helper.succeed();
                });
            });
        });
    }

    /** A size-2 slime or magma cube, goals kept, set down {@code x} blocks from the deck's middle and held to it. */
    private static Slime hopper(ServerLevel level, HeldDecks.Deck deck, Slime slime, double x) {
        slime.setSize(2, true);
        slime.setPersistenceRequired();
        slime.setInvulnerable(true);
        Vec3 at = deck.world(deck.local(x, 0.05, 0.0));
        slime.moveTo(at.x, at.y, at.z, 0f, 0f);
        level.addFreshEntity(slime);
        Holds.hold(slime, deck.ship(), Direction.UP, HeldDecks.PULL);
        return slime;
    }

    private static String hopFacts(double[] seen) {
        return String.format(Locale.ROOT, "held %d ticks, landed %d times, rose at most %.2f blocks and went at most %.3f across",
                (int) seen[1], (int) seen[0], seen[2], seen[4]);
    }

    /** One tick of {@link #aHeldSlimeHopsAlongItsDecksUp}'s watch, then the next, {@code left} times (a new task each tick). */
    private static void watchHops(GameTestHelper helper, HeldDecks.Deck deck, Slime[] hoppers, Vec3[] from, double[][] seen, int left,
            Runnable then) {
        if (left == 0) {
            then.run();
            return;
        }
        for (int i = 0; i < hoppers.length; i++) {
            Hold hold = Holds.of(hoppers[i]);
            double[] one = seen[i];
            if (hold != null) {
                one[1]++;
                if (hold.grounded && one[3] == 0.0) {
                    one[0]++;
                }
                one[3] = hold.grounded ? 1.0 : 0.0;
                one[2] = Math.max(one[2], deck.above(hoppers[i]));
                Vec3 moved = hold.feet.subtract(from[i]);
                one[4] = Math.max(one[4], Math.sqrt(moved.x * moved.x + moved.z * moved.z));
            }
        }
        helper.runAfterDelay(1, () -> watchHops(helper, deck, hoppers, from, seen, left - 1, then));
    }

    /**
     * A held rabbit and a held sniffer that mean to move stay where they stand when they jump (the known issue of held-slime-hop,
     * 2026-11-19): their own {@code jumpFromGround}s call the cancelled one and then nudged them 0.1 along their world facing, which the
     * frame took in as a push. Each is held on a deck turned 30°, given a far place to go, and jumps once; 30 ticks later its feet are
     * where they were.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_jump_nudge")
    public static void aHeldRabbitIsNotNudgedByItsJump(GameTestHelper helper) {
        BlockPos pos = new BlockPos(344_800, 230, 9_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                Mob[] jumpers = {spawn(space, deck, EntityType.RABBIT.create(space), deck.local(-2.0, 0.05, 0.0)),
                        spawn(space, deck, EntityType.SNIFFER.create(space), deck.local(2.0, 0.05, 0.0))};
                for (Mob each : jumpers) {
                    Holds.hold(each, deck.ship(), Direction.UP, HeldDecks.PULL);
                }
                helper.runAfterDelay(30, () -> {
                    Vec3[] from = new Vec3[jumpers.length];
                    boolean stood = true;
                    for (int i = 0; i < jumpers.length; i++) {
                        Hold hold = Holds.of(jumpers[i]);
                        stood &= hold != null && hold.grounded;
                        from[i] = hold == null ? Vec3.ZERO : hold.feet;
                        Vec3 far = deck.world(deck.local(i == 0 ? -40.0 : 40.0, 0.0, 40.0));
                        jumpers[i].getMoveControl().setWantedPosition(far.x, far.y, far.z, 1.0);
                        jumpers[i].jumpFromGround();
                    }
                    boolean settled = stood;
                    helper.runAfterDelay(30, () -> {
                        double[] went = new double[jumpers.length];
                        boolean held = true;
                        for (int i = 0; i < jumpers.length; i++) {
                            Hold hold = Holds.of(jumpers[i]);
                            held &= hold != null;
                            Vec3 moved = hold == null ? Vec3.ZERO : hold.feet.subtract(from[i]);
                            went[i] = Math.sqrt(moved.x * moved.x + moved.z * moved.z);
                        }
                        String facts = String.format(Locale.ROOT, "on a deck at 30°, 30 ticks after one jump toward a far place: the rabbit went %.3f "
                                + "across, the sniffer %.3f; both stood first %s, still held %s", went[0], went[1], settled, held);
                        VoidReclaimer.LOGGER.info("HOLD jump nudge: {}", facts);
                        for (Mob each : jumpers) {
                            Holds.release(each);
                            each.discard();
                        }
                        deck.remove(space);
                        helper.assertTrue(settled && held, "a jumper did not stand on its deck, so the test shows nothing: " + facts);
                        helper.assertTrue(went[0] < 0.01 && went[1] < 0.01, "a held jumper was nudged across its deck: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Where {@link #aBodyTakenAgainAcrossAGapBringsInOnlyWhatItFirstDid} lays its deck. */
    private static final BlockPos GAP_SPOT = new BlockPos(327_600, 230, 3_000);

    /** Removes the deck of the gap test when it failed before removing it, so it does not stay loaded for the rest of the run. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "held_rule_gap")
    public static void afterTheGap(ServerLevel level) {
        HeldDecks.removeShipsNear(level.getServer().getLevel(ModDimensions.DEEP_SPACE), GAP_SPOT, 20);
    }

    /**
     * Two fields with a gap between them on one deck are no ledge drive (known issue L62; the owner's answer n1201c-ki-ledge-drive): a
     * Gravity Generator on a pillar holds a pig that starts at rest above the pillar's top, and pulls it down past that top, where its
     * field ends; the pig crosses two blocks with no field and the deck's own generator takes it again, at the half a block a tick the
     * first field gave it. That speed is the first field's, which pulled the deck as hard as the pig: the new hold keeps what the first
     * one brought in (nothing), and its landing pushes nothing. A second pig that waits in the gap past two seconds and then comes down
     * at the same speed is a fresh hold, and its landing does push.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "held_rule_gap")
    public static void aBodyTakenAgainAcrossAGapBringsInOnlyWhatItFirstDid(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, GAP_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, GAP_SPOT, 4, new Quaterniond(), (level, top) -> {
                for (int up = 0; up < 5; up++) {
                    level.setBlock(top.offset(-3, up, 0), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                // The ledge's field, on the pillar: it pulls down to a quarter block under the pillar's top, five blocks over the deck.
                HeldDecks.generatorOn(level, top, new BlockPos(-3, 5, 0), 3);
                // The deck's field: up to 2.7 blocks over the deck where the pigs come down, so the gap is two blocks.
                HeldDecks.generatorOn(level, top, new BlockPos(1, 0, 0), 3);
            });
            helper.runAfterDelay(5, () -> crossTheGap(helper, space, deck, 0, soon -> crossTheGap(helper, space, deck,
                    com.voidreclaimer.space.hold.BroughtIn.KEPT_TICKS + 5, late -> {
                deck.remove(space);
                String facts = "within two seconds: " + soon + "; after them: " + late;
                VoidReclaimer.LOGGER.info("HOLD gap: {}", facts);
                helper.assertTrue(soon.exit() > 0.3 && late.exit() > 0.3, "the first field gave a pig too little speed to show anything: " + facts);
                helper.assertTrue(soon.gap() <= com.voidreclaimer.space.hold.BroughtIn.KEPT_TICKS, "the first pig took too long over the gap: " + facts);
                helper.assertTrue(soon.pushes().stream().allMatch(each -> each[0] < 1.0e-6),
                        "the pig taken again across the gap pushed the deck with the speed the first field gave it: " + facts);
                helper.assertTrue(late.pushes().stream().anyMatch(each -> each[0] > 0.3),
                        "the pig that waited past two seconds in the gap brought in nothing, as if the first hold were kept: " + facts);
                helper.succeed();
            })));
        });
    }

    /**
     * What a pig's way down across the gap showed: the speed it left the first field with and how many ticks it was in the gap (blocks a
     * tick, and ticks), and each push its landing posted ({@code TestEventListeners.SHIP_PUSH_LOG}: pushing speed, landing speed, 1).
     */
    private record Crossing(double exit, long gap, java.util.List<double[]> pushes) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "left the first field at %.3f b/t, %d ticks in the gap, posted %s", exit, gap,
                    pushes.stream().map(java.util.Arrays::toString).toList());
        }
    }

    /**
     * A pig at rest over the pillar's top, held by its field and let go under that top; held in the gap for {@code wait} ticks first (no
     * wait: none) and then sent on down at the speed it left with; taken by the deck's field and landed; {@code then} is told how it went.
     */
    private static void crossTheGap(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, long wait, java.util.function.Consumer<Crossing> then) {
        TestEventListeners.SHIP_PUSH_LOG.clear();
        Mob pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(-1.0, 6.5, 0.0));
        pig.setInvulnerable(true);
        pig.addTag(TestEventListeners.LOG_SHIP_PUSH);
        waitFor(helper, 40, () -> Holds.isHeld(pig), "the pillar's field to hold the pig", () ->
                waitFor(helper, 60, () -> !Holds.isHeld(pig), "the pig to leave the pillar's field", () -> {
                    double exit = -pig.getDeltaMovement().y;
                    long left = space.getGameTime();
                    if (wait > 0) {
                        pig.setDeltaMovement(Vec3.ZERO);
                    }
                    helper.runAfterDelay(Math.max(1L, wait), () -> {
                        helper.assertTrue(wait == 0 || !Holds.isHeld(pig), "the pig waiting in the gap was held");
                        if (wait > 0) {
                            pig.setDeltaMovement(0.0, -exit, 0.0);
                        }
                        waitFor(helper, 60, () -> Holds.isHeld(pig), "the deck's field to take the pig", () -> {
                            long gap = space.getGameTime() - left;
                            waitFor(helper, 80, () -> Holds.of(pig) != null && Holds.of(pig).grounded, "the pig to land", () ->
                                    helper.runAfterDelay(3, () -> {
                                        java.util.List<double[]> pushes = java.util.List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                                        Holds.release(pig);
                                        pig.discard();
                                        then.accept(new Crossing(exit, gap, pushes));
                                    }));
                        });
                    });
                }));
    }

    /** Runs {@code then} on the first tick {@code done} holds, checking once a tick for up to {@code ticks} ticks; fails naming {@code what} after that. */
    private static void waitFor(GameTestHelper helper, int ticks, java.util.function.BooleanSupplier done, String what, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
        } else if (ticks <= 0) {
            helper.fail("waited too long for " + what);
        } else {
            helper.runAfterDelay(1, () -> waitFor(helper, ticks - 1, done, what, then));
        }
    }

    /** Glass walls {@code high} blocks high round a square {@code half} blocks from the deck's middle: for {@link HeldDecks#build}'s {@code extra}. */
    private static void cage(ServerLevel level, BlockPos top, int half, int high) {
        for (int y = 0; y < high; y++) {
            for (int i = -half; i <= half; i++) {
                for (BlockPos at : new BlockPos[] {top.offset(i, y, -half), top.offset(i, y, half), top.offset(-half, y, i), top.offset(half, y, i)}) {
                    level.setBlock(at, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                }
            }
        }
    }
}
