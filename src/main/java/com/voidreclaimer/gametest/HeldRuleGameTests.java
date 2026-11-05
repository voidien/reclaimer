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
                        Config.HOLD_BODIES.set(false);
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
                    helper.assertTrue(!Holds.isHeld(pig), "the switch is off and the pig is held");
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }
}
