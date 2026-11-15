package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.HelperStatus;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Helper drones serving a chest on a ship (the owner's answer, 2026-11-13): a drone follows the chest while its ship is loaded and no faster
 * than {@code helper.vesselSpeed}, and otherwise holds still and says why.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperShipGameTests {
    private static final String BATCH = "helper_ship";

    private HelperShipGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** A small deck with a chest of {@code stones} stone on its top, assembled as a ship. */
    private static HeldDecks.Deck deckWithChest(ServerLevel space, BlockPos pos, int stones) {
        HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
        ChestBlockEntity chest = (ChestBlockEntity) space.getBlockEntity(chestOn(deck));
        chest.setItem(0, new ItemStack(Items.STONE, stones));
        return deck;
    }

    /** The chest's place in the ship's own coordinates, which are its block's position in the level. */
    private static BlockPos chestOn(HeldDecks.Deck deck) {
        return BlockPos.containing(deck.local(0.0, 0.5, 0.0));
    }

    private static ChestBlockEntity worldChest(ServerLevel space, BlockPos pos) {
        space.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        return (ChestBlockEntity) space.getBlockEntity(pos);
    }

    private static int stones(ServerLevel space, BlockPos pos) {
        IItemHandler handler = space.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int total = 0;
        for (int slot = 0; handler != null && slot < handler.getSlots(); slot++) {
            total += handler.getStackInSlot(slot).is(Items.STONE) ? handler.getStackInSlot(slot).getCount() : 0;
        }
        return total;
    }

    private static Vec3 where(HeldDecks.Deck deck) {
        Vector3d at = deck.ship().logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    private static void clean(ServerLevel space, BlockPos pos, HeldDecks.Deck deck) {
        space.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(60)).forEach(HelperDrone::discard);
        space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(60)).forEach(ItemEntity::discard);
        deck.remove(space);
    }

    /** A drone linked from a chest on a ship drifting away, to a chest in the world: it catches the chest, takes the stone and brings it back. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aDroneFollowsAChestOnAMovingShipAndBringsItsItemsBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_000, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            Vec3 start = where(deck);
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(-1.5, 0.0, 0.0), new Vector3d());
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(stones(space, dest) > 0, "nothing came from the ship's chest: mark " + drone.mark() + ", at " + drone.position()))
                    .thenExecute(() -> {
                        helper.assertTrue(stones(space, onShip) + stones(space, dest) == 8, "stones lost or made: " + stones(space, onShip) + " and " + stones(space, dest));
                        helper.assertTrue(where(deck).distanceTo(start) > 1.0, "the ship did not move, so nothing was followed: " + where(deck).distanceTo(start));
                        clean(space, pos, deck);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A ship going faster than the drone can fly (8 blocks a second, the drone 7) but under {@code helper.vesselSpeed}: the ship carries the
     * drone along as it follows (the owner's answer, 2026-11-14), so it still catches the chest and brings the stone back.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aDroneCatchesAChestOnAShipFasterThanItself(GameTestHelper helper) {
        // At its chunk's east edge, so the ship has the forced chunk west of it, 31 blocks, to go in before the drone catches it.
        BlockPos pos = new BlockPos(323_215, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(-8.0, 0.0, 0.0), new Vector3d());
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(stones(space, dest) > 0, "nothing came from the fast ship's chest: mark " + drone.mark() + ", drone at "
                            + drone.position() + ", ship at " + where(deck)))
                    .thenExecute(() -> {
                        helper.assertTrue(stones(space, onShip) + stones(space, dest) == 8, "stones lost or made: " + stones(space, onShip) + " and " + stones(space, dest));
                        clean(space, pos, deck);
                    })
                    .thenSucceed();
        });
    }

    /** A ship faster than the limit is waited for, with a mark saying so, and the drone does not move; once it has slowed the drone goes on. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aDroneHoldsStillForAShipTooFastToFollowAndGoesOnWhenItSlows(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_400, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            RigidBodyHandle body = RigidBodyHandle.of(deck.ship());
            body.addLinearAndAngularVelocity(new Vector3d(-11.0, 0.0, 0.0), new Vector3d());
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            Vec3[] held = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.SHIP_FAST, "the mark of a drone for a fast ship: " + drone.mark()))
                    .thenExecute(() -> held[0] = drone.position())
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertTrue(drone.mark() == HelperStatus.SHIP_FAST, "the mark after ten ticks: " + drone.mark());
                        helper.assertTrue(drone.position().equals(held[0]), "it moved while its ship was too fast: " + held[0] + " to " + drone.position());
                        // The brake: the speed it has now, taken off.
                        body.addLinearAndAngularVelocity(body.getLinearVelocity(new Vector3d()).negate(), new Vector3d());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(stones(space, dest) > 0, "it did not go on when the ship slowed: mark " + drone.mark() + ", ship at "
                            + body.getLinearVelocity(new Vector3d()).length() + " blocks a second"))
                    .thenExecute(() -> clean(space, pos, deck))
                    .thenSucceed();
        });
    }

    /** A chest whose ship has gone: the drone holds still and the mark says its ship is not there. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDroneHoldsStillForAShipThatHasGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_800, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            Vec3[] held = new Vec3[1];
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> deck.remove(space))
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.SHIP_GONE, "the mark of a drone whose ship is gone: " + drone.mark()))
                    .thenExecute(() -> held[0] = drone.position())
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertTrue(drone.mark() == HelperStatus.SHIP_GONE, "the mark after ten ticks: " + drone.mark());
                        helper.assertTrue(drone.position().equals(held[0]), "it moved for a ship that has gone: " + held[0] + " to " + drone.position());
                        space.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(60)).forEach(HelperDrone::discard);
                        space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(60)).forEach(ItemEntity::discard);
                    })
                    .thenSucceed();
        });
    }
}
