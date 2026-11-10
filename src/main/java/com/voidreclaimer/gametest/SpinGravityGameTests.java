package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** Spin gravity (held bodies plan, Phase 5, part one): a spinning ship throws the loose things aboard it outward. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpinGravityGameTests {
    private SpinGravityGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE));
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(Vec3.ZERO);
        return item;
    }

    private static double fromAxis(Vec3 at, Vec3 centre) {
        return Math.hypot(at.x - centre.x, at.z - centre.z);
    }

    /**
     * A deck with a mast, level in the world. At rest an item floating beside the mast stays where it is. Spun about its up at one
     * radian a second, the item is thrown outward from the mast, and an item above the ship's bounds is left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinningShipThrowsWhatIsAboardOutward(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_400, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 centre = deck.world(deck.local(0.0, 2.5, 0.0));
                ItemEntity aboard = item(space, deck.world(deck.local(2.5, 2.5, 0.0)));
                ItemEntity over = item(space, deck.world(deck.local(2.5, 14.0, 0.0)));
                Vec3 aboardStart = aboard.position();
                Vec3 overStart = over.position();
                Runnable clean = () -> {
                    aboard.discard();
                    over.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(10, () -> {
                    double atRest = aboard.position().distanceTo(aboardStart);
                    HeldDecks.setMoving(deck, 1.0, Vec3.ZERO);
                    helper.runAfterDelay(30, () -> {
                        double thrown = fromAxis(aboard.position(), centre) - fromAxis(aboardStart, centre);
                        double rose = Math.abs(aboard.getY() - aboardStart.y);
                        double overMoved = over.position().distanceTo(overStart);
                        clean.run();
                        helper.assertTrue(atRest < 0.01, "an item aboard a ship at rest moved " + atRest);
                        helper.assertTrue(thrown > 1.0, "the spinning ship threw the item outward by " + thrown);
                        helper.assertTrue(rose < 0.05, "the item moved " + rose + " along the ship's axis");
                        helper.assertTrue(overMoved < 0.01, "an item above the ship's bounds moved " + overMoved);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Part two: what a client goes by. On a deck spinning steadily, the spin read from the poses this side has seen
     * ({@code ShipMotion.spin}) is Sable's own, the point the pose turns on is the centre of mass, and so the pull worked out from
     * poses ({@code SpinFields.fromPoses}) is the server's. A ship nobody watched has no history and pulls nothing that way.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theSpinReadFromPosesIsTheShipsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_600, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateZ(Math.toRadians(25)), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                // Off to one side, so the centre of mass is not the middle of the plot.
                level.setBlock(top.offset(3, 0, 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(3, 1, 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                Vec3 beside = deck.world(deck.local(0.0, 9.0, 0.0));
                net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, beside.x, beside.y, beside.z);
                Vec3 unwatched = com.voidreclaimer.space.SpinFields.fromPoses(space, deck.ship(), deck.world(deck.local(2.5, 2.5, 0.0)), 0.1);
                HeldDecks.setMoving(deck, 0.8, Vec3.ZERO);
                // Fewer ticks than the history's window, so the time between the poses is what was really seen.
                watch(helper, player, 12, () -> {
                    var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                    org.joml.Vector3d real = handle.getAngularVelocity(new org.joml.Vector3d());
                    Vec3 read = com.voidreclaimer.body.ShipMotion.spin(space, deck.ship());
                    var middle = deck.ship().getMassTracker().getCenterOfMass();
                    Vec3 mass = deck.ship().logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
                    Vec3 turnsOn = com.voidreclaimer.space.SpinFields.turnsOn(deck.ship());
                    Vec3 at = deck.world(deck.local(2.5, 2.5, 0.0));
                    Vec3 servers = com.voidreclaimer.space.SpinFields.pull(space, at);
                    Vec3 fromPoses = com.voidreclaimer.space.SpinFields.fromPoses(space, deck.ship(), at, 0.1);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(unwatched.equals(Vec3.ZERO), "a ship with no history here pulled " + unwatched);
                    helper.assertTrue(real.length() > 0.5, "the deck does not spin: " + real);
                    helper.assertTrue(read.distanceTo(new Vec3(real.x, real.y, real.z)) < 0.02 * real.length(), "the spin read from poses is " + read + ", Sable's " + real);
                    helper.assertTrue(turnsOn.distanceTo(mass) < 0.01, "the pose turns on " + turnsOn + ", the centre of mass is " + mass);
                    helper.assertTrue(servers.length() > 0.001 && fromPoses.distanceTo(servers) < 0.05 * servers.length(),
                            "the pull from poses is " + fromPoses + ", the server's " + servers);
                    helper.succeed();
                });
            });
        });
    }

    /** Watches the ships near {@code player} for {@code ticks} ticks, as a body's own tick does, then runs {@code then}. */
    private static void watch(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, int ticks, Runnable then) {
        com.voidreclaimer.body.ShipMotion.watch(player);
        if (ticks <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> watch(helper, player, ticks - 1, then));
        }
    }
}
