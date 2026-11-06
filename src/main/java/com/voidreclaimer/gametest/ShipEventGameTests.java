package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipHitEvent;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.ship.motion.ShipSpeedLimit;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ship layer's events for addons ({@code api.event}), each through a test listener ({@link TestEventListeners}) that acts only on ships
 * with its test name. Fast ships use the sweep's own settings ({@link ShipSpeedLimitGameTests#sweepSetup}): the owner's 200 and crashes
 * breaking nothing, so a deck can't break up on what it hits.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipEventGameTests {
    private ShipEventGameTests() {}

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_hit_event")
    public static void afterHits(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /** The hits the test listener saw with {@code ship} on either side. */
    private static List<ShipHitEvent> hitsOf(UUID ship) {
        return TestEventListeners.SHIP_HITS.stream().filter(hit -> hit.getShip().equals(ship) || ship.equals(hit.getOther())).toList();
    }

    private static String describe(List<ShipHitEvent> hits) {
        return hits.stream().map(hit -> String.format(Locale.ROOT, "[%s hit %s at %s closing %.1f, bounce %.2f, share %.2f]",
                hit.getShip().toString().substring(0, 8), hit.getOther() == null ? "the world" : hit.getOther().toString().substring(0, 8),
                hit.getAt(), hit.getClosing(), hit.getBounce(), hit.getShare())).toList().toString();
    }

    private static void clear(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /**
     * An addon's full bounce ({@code ShipHitEvent}, a test listener on ships named {@link TestEventListeners#BOUNCE}): a deck at the limit
     * flown into a stone plate comes back as fast as it went, where on its own it stops dead at the plate. The event says it hit the world
     * at the plate, closing at the limit.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void anAddonCanMakeAShipBounceOffAWall(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos pos = new BlockPos(5_000, 200, 2_400);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos.offset(-6, -40, -6), pos.offset(6, 20, 6));
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            deck.ship().setName(TestEventListeners.BOUNCE);
            helper.runAfterDelay(20, () -> {
                // A plate 11 blocks above the deck's top.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(deck.ship(), new Vec3(0, limit, 0));
                RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
                double[] lowest = {Double.POSITIVE_INFINITY};
                double[] highest = {Double.NEGATIVE_INFINITY};
                watch(helper, 6, () -> {
                    if (!deck.ship().isRemoved()) {
                        lowest[0] = Math.min(lowest[0], handle.getLinearVelocity(new Vector3d()).y);
                        highest[0] = Math.max(highest[0], deck.world(deck.top()).y);
                    }
                }, () -> {
                    List<ShipHitEvent> hits = hitsOf(deck.ship().getUniqueId());
                    String facts = String.format(Locale.ROOT, "sent up at %.1f into a plate at y %d: slowest %.1f, top highest %.2f; hits %s", limit,
                            pos.getY() + 12, lowest[0], highest[0], describe(hits));
                    VoidReclaimer.LOGGER.info("SHIPEVENT bounce: {}", facts);
                    helper.assertTrue(lowest[0] < -0.85 * limit, "a deck that bounces comes back as fast as it went: " + facts);
                    helper.assertTrue(highest[0] < pos.getY() + 13, "the bouncing deck went through the plate: " + facts);
                    helper.assertTrue(hits.stream().anyMatch(hit -> hit.getOther() == null && hit.getShip().equals(deck.ship().getUniqueId())
                            && Math.abs(hit.getClosing() - limit) < 0.15 * limit && Math.abs(hit.getAt().y - (pos.getY() + 12)) < 1.0
                            && hit.getInto().y > 0.99 && hit.getOtherMass() == Double.POSITIVE_INFINITY && hit.getShare() == 1.0),
                            "the event tells of a hit against the world at the plate, closing at the limit: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * An addon changes how a hit is shared ({@code ShipHitEvent}, a test listener on ships named {@link TestEventListeners#UNSTOPPABLE}):
     * a deck at the limit rams an equal one sitting still and loses nothing, so both go on at the limit, where shared by their masses each
     * goes on at half ({@code ShipSpeedLimitGameTests.aFastShipRammingAStillOneSharesItsSpeed}). The event names the other deck.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void anAddonCanChangeHowAHitIsShared(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos low = new BlockPos(5_000, 200, 2_600);
        BlockPos high = low.above(12);
        NaniteGameTests.inEntityTickingArea(helper, space, low, 2, () -> {
            clear(space, low.offset(-6, -6, -6), high.offset(6, 6, 6));
            HeldDecks.Deck ram = HeldDecks.build(space, low, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck hit = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            ram.ship().setName(TestEventListeners.UNSTOPPABLE);
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(3, () -> {
                    double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
                    double hitSpeed = RigidBodyHandle.of(hit.ship()).getLinearVelocity(new Vector3d()).y;
                    List<ShipHitEvent> hits = hitsOf(ram.ship().getUniqueId());
                    String facts = String.format(Locale.ROOT, "rammed at %.1f: the rammer goes %.2f, the one hit %.2f; hits %s", limit, ramSpeed, hitSpeed,
                            describe(hits));
                    VoidReclaimer.LOGGER.info("SHIPEVENT share: {}", facts);
                    helper.assertTrue(Math.abs(ramSpeed - limit) < 0.15 * limit && Math.abs(hitSpeed - limit) < 0.15 * limit,
                            "a rammer that loses nothing, and the one it hit taking it all: " + facts);
                    helper.assertTrue(hits.stream().anyMatch(event -> event.getShip().equals(ram.ship().getUniqueId())
                            && hit.ship().getUniqueId().equals(event.getOther()) && Math.abs(event.getClosing() - limit) < 0.15 * limit
                            && Double.isFinite(event.getOtherMass()) && event.getShare() == 0.0),
                            "the event tells of the rammer hitting the other deck, closing at the limit: " + facts);
                    ram.remove(space);
                    hit.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /** Runs {@code each} every tick for {@code ticks} ticks, then {@code done}; a new task each tick, as {@code GameTestInfo} needs. */
    private static void watch(GameTestHelper helper, int ticks, Runnable each, Runnable done) {
        each.run();
        if (ticks == 0) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> watch(helper, ticks - 1, each, done));
    }
}
