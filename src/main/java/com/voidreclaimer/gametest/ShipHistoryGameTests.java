package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ship layer's history ({@code ship.motion.ShipHistory}): each ship's exact motion every tick. Run near the origin, where Sable's
 * single-precision physics moves a ship smoothly (`shipPrecisionBench`), so the measured motion can be held up against it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipHistoryGameTests {
    private ShipHistoryGameTests() {}

    /** A deck drifting at 1 block a second and turning at half a radian a second: the history has both, and a corner's speed is right. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_history")
    public static void theHistoryHasAShipsExactMotion(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_400, 230, 2_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
                RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    var latest = ShipHistory.latest(deck.ship());
                    var before = ShipHistory.ago(deck.ship(), 1);
                    helper.assertTrue(latest != null && before != null && ShipHistory.size(deck.ship()) >= 20, "too little history: " + ShipHistory.size(deck.ship()));
                    // A corner of the deck: how far it went in the last tick, against the speed the history gives for it.
                    Vec3 cornerLocal = deck.local(2.5, 0, 2.5);
                    var nowPose = deck.ship().logicalPose();
                    Vec3 corner = nowPose.transformPosition(cornerLocal);
                    Vec3 speed = ShipHistory.pointVelocity(deck.ship(), corner);
                    // The pose a tick ago: this one, with that tick's place and turn.
                    var then = new dev.ryanhcode.sable.companion.math.Pose3d(nowPose);
                    then.position().set(before.position().x, before.position().y, before.position().z);
                    then.orientation().set(before.orientation());
                    Vec3 went = corner.subtract(then.transformPosition(cornerLocal));
                    String facts = String.format(Locale.ROOT, "linear %s, angular %s; the corner went %s in a tick, the history says %s a second", latest.linear(),
                            latest.angular(), went, speed);
                    helper.assertTrue(latest.linear().distanceTo(new Vec3(1, 0, 0)) < 0.01 && latest.angular().distanceTo(new Vec3(0, 0.5, 0)) < 0.01,
                            "the history's speeds are wrong: " + facts);
                    helper.assertTrue(went.scale(20.0).distanceTo(speed) < 0.05 * speed.length(), "the corner's speed is wrong: " + facts);
                    helper.assertTrue(ShipHistory.acceleration(deck.ship()).length() < 0.05, "a coasting ship accelerates: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }
}
