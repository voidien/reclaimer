package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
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

    /** A switched-off Frigate parked on a deck turned 20°, at rest on its lowest box, is let go a real gap clear of the deck. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aParkedFrigateLetGoIsLiftedClearByItsOwnBoxes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(616_000, 230, 3_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Config.HOLD_BODIES.set(true);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 20, new Quaterniond().rotateX(Math.toRadians(20)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -12), 40));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(-6.0, 1.0, -6.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP, true));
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
                        helper.assertTrue(hold != null && hold.big() && hold.grounded, "the Frigate was not parked at rest on the deck: " + hold);
                        double held = gap(deck, Holds.letGoBoxes(player, hold));
                        Vec3 before = player.position();
                        Holds.release(player);
                        BodyView view = Bodies.view(player);
                        List<BodyBoxes.Box> free = BodyBoxes.place(view.chassis(), socket -> !view.data().section(socket).isEmpty(),
                                player.position(), BodyTurning.of(player).rotation(), view.stats().scale());
                        double let = gap(deck, free);
                        double lifted = player.position().distanceTo(before);
                        String facts = String.format(Locale.ROOT, "its lowest box %.4f off the deck held, %.4f once let go; lifted %.4f; %d boxes",
                                held, let, lifted, free.size());
                        VoidReclaimer.LOGGER.info("HOLD big let go: {}", facts);
                        helper.assertTrue(Math.abs(held) <= 0.01, "the parked Frigate did not rest on its lowest box: " + facts);
                        helper.assertTrue(free.size() > 1, "the Frigate has one box, so this proves nothing: " + facts);
                        helper.assertTrue(let >= 0.09 && let <= 0.12 && lifted <= 0.12, "it was not let go a real gap clear of the deck by its own boxes: " + facts);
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
