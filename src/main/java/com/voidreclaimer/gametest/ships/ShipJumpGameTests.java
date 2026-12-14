package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipJump;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The jump drive's jump (the Jump Drive page, rows {@code n1119l-jump-*}): for now the debug jump that tries it, {@code debug shipjump}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipJumpGameTests {
    private ShipJumpGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /**
     * A drifting deck with a Gravity Generator and a pig held on it jumps 3,000 blocks: it is there at once with its blocks, still
     * drifting as it was ({@code n1119l-jump-motion}), and the held pig is on its deck at the far end.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aJumpedDeckArrivesWithItsBlocksItsDriftAndItsHeldPig(GameTestHelper helper) {
        ServerLevel space = space(helper);
        BlockPos pos = new BlockPos(549_000, 230, 0);
        Vec3 by = new Vec3(0, 0, 3_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> TestAreas.inEntityTickingArea(helper, space, pos.offset(0, 0, 3_000), 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(2, 0, 2), 8));
            Pig pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(0, 0, 0));
            helper.runAfterDelay(20, () -> {
                HeldDecks.setMoving(deck, 0.0, new Vec3(2.0, 0, 0));
                helper.runAfterDelay(5, () -> {
                    Vec3 before = deck.world(deck.top());
                    ShipJump.Result jumped = ShipJump.jumpBy(deck.ship(), by);
                    helper.runAfterDelay(20, () -> {
                        Vec3 now = deck.world(deck.top());
                        Vec3 moved = now.subtract(before);
                        Vec3 onDeck = deck.ship().logicalPose().transformPositionInverse(pig.position()).subtract(deck.top());
                        var hold = Holds.of(pig);
                        String facts = String.format(Locale.ROOT, "moved %.3f %.3f %.3f, speed %.4f then %.4f b/s, pig at %.2f %.2f %.2f on the deck, %s",
                                moved.x, moved.y, moved.z, jumped.speedBefore().length(), jumped.speedAfter().length(), onDeck.x, onDeck.y, onDeck.z,
                                hold == null ? "not held" : "held");
                        VoidReclaimer.LOGGER.info("SHIPJUMP: {}", facts);
                        helper.assertTrue(Math.abs(jumped.distance() - 3_000) < 0.001, "the jump went " + jumped.distance() + " blocks, not 3,000");
                        helper.assertTrue(Math.abs(moved.z - 3_000) < 0.05 && Math.abs(moved.y) < 0.05, "the deck is not 3,000 blocks on: " + facts);
                        helper.assertTrue(moved.x > 1.0, "the deck lost its drift in the jump: " + facts);
                        helper.assertTrue(Math.abs(jumped.speedAfter().length() - jumped.speedBefore().length()) < 0.01, "the jump changed the speed: " + facts);
                        helper.assertTrue(!space.getBlockState(BlockPos.containing(deck.top()).below()).is(Blocks.AIR), "the deck's blocks are gone: " + facts);
                        helper.assertTrue(pig.isAlive() && hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the pig did not stay held on the deck: " + facts);
                        helper.assertTrue(onDeck.horizontalDistance() < 1.0 && Math.abs(onDeck.y) < 0.5, "the pig was left behind or thrown off: " + facts);
                        pig.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        }));
    }

    /**
     * A pig held on a deck by its Gravity Generator comes through a jump of 10 blocks unhurt, still held, and its meter reads nothing
     * of it: one held aboard is moved with its vessel, and under 16 blocks a tick that read as flight, 125 g, before
     * {@code short-jump-no-g-force}.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShortJumpIsNoGForceForAPigHeldOnTheDeck(GameTestHelper helper) {
        ServerLevel space = space(helper);
        BlockPos pos = new BlockPos(575_000, 230, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            JumpGoGameTests.clear(space, pos.offset(0, 0, 10), 13);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(2, 0, 2), 8));
            Pig pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(0, 0, 0));
            helper.runAfterDelay(25, () -> {
                float health = pig.getHealth();
                GForceTrack track = GForceMeter.track(pig);
                double before = track.peak();
                boolean measured = track.measured();
                ShipJump.jumpBy(deck.ship(), new Vec3(0, 0, 10));
                helper.runAfterDelay(20, () -> {
                    var hold = Holds.of(pig);
                    String facts = String.format(Locale.ROOT, "pig alive %s, health %.1f of %.1f, read %.1f g (%.1f g before the jump, measured %s), %s",
                            pig.isAlive(), pig.getHealth(), health, track.peak(), before, measured, hold == null ? "not held" : "held");
                    VoidReclaimer.LOGGER.info("SHORT JUMP HELD: {}", facts);
                    try {
                        helper.assertTrue(measured && before < 2.0, "the held pig's meter was not at rest before the jump: " + facts);
                        helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the pig did not stay held on the deck: " + facts);
                        helper.assertTrue(pig.isAlive() && pig.getHealth() == health && track.peak() < 2.0, "the short jump hurt the held pig, or its meter read it: " + facts);
                        helper.succeed();
                    } finally {
                        pig.discard();
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * {@code debug shiplevel} puts a deck turned 60° about two axes back unturned, where it was, with its blocks: the camera check's
     * held cases level the scene ship with it before each case (camera-harness).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLevelledDeckIsUnturnedWhereItWas(GameTestHelper helper) {
        ServerLevel space = space(helper);
        BlockPos pos = new BlockPos(577_000, 230, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(60)).rotateZ(Math.toRadians(60)),
                    (level, top) -> { });
            helper.runAfterDelay(10, () -> {
                var before = deck.ship().logicalPose().position();
                Vec3 from = new Vec3(before.x(), before.y(), before.z());
                ShipJump.level(deck.ship());
                helper.runAfterDelay(10, () -> {
                    try {
                        var pose = deck.ship().logicalPose();
                        double turned = Math.toDegrees(pose.orientation().angle());
                        turned = Math.min(turned, 360.0 - turned);
                        double moved = from.distanceTo(new Vec3(pose.position().x(), pose.position().y(), pose.position().z()));
                        String facts = String.format(Locale.ROOT, "turned %.2f° from as built, moved %.3f b", turned, moved);
                        helper.assertTrue(turned < 1.0, "the deck was not levelled: " + facts);
                        helper.assertTrue(moved < 0.5, "levelling moved the deck: " + facts);
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                    }
                });
            });
        });
    }
}
