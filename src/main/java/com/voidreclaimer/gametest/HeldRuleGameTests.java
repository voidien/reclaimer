package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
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
     * the GameTest pack) and a pig the hold event refuses are not; switching the field off lets the pig go.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_rule_on")
    public static void aShipsFieldHoldsWhatItReachesAndLetsGoWhenOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 2.0, 1.5));
                Entity cow = spawn(space, deck, EntityType.COW.create(space), deck.local(-1.5, 2.0, 1.5));
                Entity refused = spawn(space, deck, EntityType.PIG.create(space), deck.local(1.5, 2.0, -1.5));
                refused.addTag(TestEventListeners.REFUSE_HOLD);
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    String facts = String.format(Locale.ROOT, "pig held %s (up %s, standing %s, %.4f off the deck), cow held %s, refused pig held %s", hold != null,
                            hold == null ? null : hold.up, hold != null && hold.grounded, deck.above(pig), Holds.isHeld(cow), Holds.isHeld(refused));
                    helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP, "the deck's field did not hold the pig: " + facts);
                    helper.assertTrue(hold.grounded && Math.abs(deck.above(pig)) <= 0.02, "the held pig is not standing on the deck: " + facts);
                    helper.assertTrue(!Holds.isHeld(cow), "a cow, tagged never held, was held: " + facts);
                    helper.assertTrue(!Holds.isHeld(refused), "the hold event's refusal was not kept: " + facts);
                    var generator = HeldDecks.generatorAboard(space, deck);
                    helper.assertTrue(generator != null, "no generator aboard");
                    generator.setStrength(0.0);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(!Holds.isHeld(pig), "the pig is still held with the field off");
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        pig.discard();
                        cow.discard();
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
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
                    pig.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    var saved = pig.getExistingDataOrNull(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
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

    /** With the switch off a ship's field holds nothing: the pig is pulled by zero-G's rules, as before. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_rule_off")
    public static void nothingIsHeldWithTheSwitchOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_200, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(false);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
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
}
