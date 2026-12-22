package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A parked big body let go is lifted by its own boxes (known issue L44): let go as they stood, resting on the deck within a hair, they are
 * given the same real gap a small body's world-upright box gets, so a deck that moves on cannot reach them on the next tick. Its one small
 * entity box, which the lift went by before, stands a fin's depth above the deck and never asked for one.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldBigLetGoGameTests {
    private HeldBigLetGoGameTests() {}

    private static final String BATCH = "held_big_let_go";

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    /** A switched-off freighter parked on a deck turned 20°, at rest on its lowest box, is let go a real gap clear of the deck. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aParkedFreighterLetGoIsLiftedClearByItsOwnBoxes(GameTestHelper helper) {
        letGo(helper, new BlockPos(616_000, 230, 3_400), TestBodies.FREIGHTER, 20, HeldDecks.CLEAR, new BlockPos(0, 0, -12), 40, new Vec3(-6.0, 1.0, -6.0), (facts, numbers) -> {
            helper.assertTrue(Math.abs(numbers[0]) <= 0.01, "the parked body did not rest on its lowest box: " + facts);
            helper.assertTrue(numbers[2] >= 0.09 && numbers[2] <= 0.12 && numbers[3] <= 0.12, "it was not let go a real gap clear of the deck by its own boxes: " + facts);
        });
    }

    /**
     * A switched-off leviathan parked on a deck turned 20°: its neck boxes reach down to its feet, so its world-upright box (a player's, 0.6
     * wide, whatever its scale), which vanilla's move and Sable's collision go by once it is let go, starts with a corner about 0.1 in the deck. It is lifted until that box
     * is clear too, and its own boxes are then off the deck (the reviewer of `held-big-lift`, 2026-11-28).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aParkedLeviathanLetGoHasItsUprightBoxClearOfTheDeck(GameTestHelper helper) {
        letGo(helper, new BlockPos(617_000, 230, 3_800), TestBodies.LEVIATHAN, 30, 14, new BlockPos(7, 0, -2), 56, new Vec3(0.0, 1.0, 0.0), (facts, numbers) -> {
            helper.assertTrue(Math.abs(numbers[0]) <= 0.01, "the parked body did not rest on its lowest box: " + facts);
            helper.assertTrue(numbers[4] < -0.05, "the leviathan's upright box was not in the deck while parked, so this proves nothing: " + facts);
            helper.assertTrue(numbers[5] >= -1.0E-3 && numbers[2] >= 0.09, "it was let go with a box in the deck: " + facts);
        });
    }

    /**
     * Parks a switched-off body of {@code size} at {@code spot} on a deck turned 20° at {@code pos} ({@code half} and {@code clear} for the deck, a field of {@code field} from a generator at {@code generator}), lets it rest, lets it go and hands {@code check} its
     * numbers: its own boxes' gap to the deck held [0] and let go [2], its upright box's held [4] and let go [5], how far it was lifted [3],
     * and how many boxes it has [1].
     */
    private static void letGo(GameTestHelper helper, BlockPos pos, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> size,
                              int half, int clear, BlockPos generator, int field, Vec3 spot, java.util.function.BiConsumer<String, double[]> check) {
        letGo(helper, pos, size, 20.0, half, clear, generator, field, spot, check);
    }

    /** The same on a deck turned {@code degrees} about the world's x (the let-go sweep, {@code HeldLetGoSweepGameTests}). */
    public static void letGo(GameTestHelper helper, BlockPos pos, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> size, double degrees,
                      int half, int clear, BlockPos generator, int field, Vec3 spot, java.util.function.BiConsumer<String, double[]> check) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, half, clear, new Quaterniond().rotateX(Math.toRadians(degrees)),
                    (level, top) -> HeldDecks.generatorOn(level, top, generator, field));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(spot.x, spot.y, spot.z));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Bodies.store(player, TestBodies.of(helper, size, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                Holds.decide(player);
                tick(helper, 0, 50, () -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    try {
                        Hold hold = Holds.of(player);
                        helper.assertTrue(hold != null && hold.big() && hold.grounded, "the body was not parked at rest on the deck: " + hold);
                        // Read here, not through Holds.letGoBoxes, which the lift goes by: its own boxes at the heading it is given back, and its real box.
                        BodyView parkedView = Bodies.view(player);
                        double held = gap(deck, BodyBoxes.place(parkedView.chassis(), socket -> !parkedView.data().section(socket).isEmpty(), player.position(),
                                Holds.parkedHeading(player).rotation(), parkedView.stats().scale()));
                        double heldUpright = gap(deck, List.of(BodyBoxes.Box.of(net.minecraft.world.entity.EntityDimensions.fixed(player.getBbWidth(),
                                player.getBbHeight()).makeBoundingBox(player.position()))));
                        Vec3 before = player.position();
                        Holds.release(player);
                        BodyView view = Bodies.view(player);
                        List<BodyBoxes.Box> free = BodyBoxes.place(view.chassis(), socket -> !view.data().section(socket).isEmpty(),
                                player.position(), BodyTurning.of(player).rotation(), view.stats().scale());
                        double let = gap(deck, free);
                        double letUpright = gap(deck, List.of(BodyBoxes.Box.of(player.getBoundingBox())));
                        double lifted = player.position().distanceTo(before);
                        String facts = String.format(Locale.ROOT, "%s: its own boxes %.4f off the deck held, %.4f let go; its upright box %.4f held, "
                                + "%.4f let go; lifted %.4f; %d boxes", size.location().getPath(), held, let, heldUpright, letUpright, lifted, free.size());
                        VoidReclaimer.LOGGER.info("HOLD big let go: {}", facts);
                        helper.assertTrue(free.size() > 1, "the body has one box, so this proves nothing: " + facts);
                        check.accept(facts, new double[] {held, free.size(), let, lifted, heldUpright, letUpright});
                        helper.succeed();
                    } finally {
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /** How far the lowest corner of {@code boxes} is above the deck's top, along the deck's own up: negative is in it. */
    private static double gap(HeldDecks.Deck deck, List<BodyBoxes.Box> boxes) {
        double lowest = Double.MAX_VALUE;
        for (BodyBoxes.Box box : boxes) {
            for (Vec3 corner : BodyBoxes.corners(box)) {
                lowest = Math.min(lowest, deck.ship().logicalPose().transformPositionInverse(corner).y);
            }
        }
        return lowest - deck.top().y + 0.0;
    }

    /** One tick of the test, which asks for the next with a new lambda. */
    private static void tick(GameTestHelper helper, int at, int ticks, Runnable each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.run();
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }
}
