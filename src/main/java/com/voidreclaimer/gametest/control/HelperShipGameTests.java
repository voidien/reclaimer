package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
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
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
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

    /**
     * Whether {@code drone}'s point, the one it steers by, is inside one of {@code deck}'s blocks: the deck is a ship, so its blocks are looked
     * for in its plot. Its box reaches a little above the point, into the cell over its own, under a ship as under a world block.
     */
    private static boolean insideDeck(ServerLevel space, HeldDecks.Deck deck, HelperDrone drone) {
        BlockPos at = BlockPos.containing(deck.ship().logicalPose().transformPositionInverse(drone.position()));
        return !space.getBlockState(at).getCollisionShape(space, at).isEmpty();
    }

    /**
     * A drone under a ship's deck, linked from the chest on top of it to a chest under it: it goes round the deck's edge both ways rather than
     * through the hull (the owner's answer, 2026-11-14), and brings the stone down.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void aDroneGoesRoundAShipsHullAndNotThroughIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(331_008, 230, 3_008);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 7, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.below(6);
            worldChest(space, dest);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.below(3)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            int[] inside = new int[1];
            Vec3[] where = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        if (insideDeck(space, deck, drone)) {
                            inside[0]++;
                            where[0] = drone.position();
                        }
                        helper.assertTrue(stones(space, dest) > 0, "nothing came down from the deck's chest: mark " + drone.mark() + ", at " + drone.position());
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(inside[0] == 0, "the drone flew through the hull: " + inside[0] + " ticks inside it, the last at " + where[0]);
                        helper.assertTrue(stones(space, onShip) + stones(space, dest) == 8, "stones lost or made: " + stones(space, onShip) + " and " + stones(space, dest));
                        clean(space, pos, deck);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Looking for a ship's block in a cell carries the cell into the ship's plot, and a plot chunk that is not loaded is never loaded for it
     * (helper/CLAUDE.md): a cell in a loaded world chunk far off the deck lands in a plot chunk that is not loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aDroneLooksForAShipsBlocksAndLoadsNoPlotChunk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(331_408, 230, 3_008);
        ServerLevel space = space(helper);
        // A world chunk six chunks east, loaded, whose cells lie six chunks off the deck in its plot too.
        int farChunk = (pos.getX() >> 4) + 6;
        space.setChunkForced(farChunk, pos.getZ() >> 4, true);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 0);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.above(3)), HelperLinks.EMPTY, null);
            BlockPos far = new BlockPos((farChunk << 4) + 8, pos.getY(), pos.getZ());
            helper.startSequence()
                    .thenIdle(12)
                    .thenExecute(() -> {
                        helper.assertTrue(!drone.canFlyThrough(pos.getX(), pos.getY(), pos.getZ()), "the deck's middle block is free to the drone");
                        helper.assertTrue(drone.canFlyThrough(pos.getX(), pos.getY() + 3, pos.getZ()), "the air over the deck is not free");
                        helper.assertTrue(space.isLoaded(far), "the far world chunk is not loaded, so the plot is never looked at");
                        space.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                        BlockPos plot = BlockPos.containing(deck.ship().logicalPose().transformPositionInverse(Vec3.atCenterOf(far)));
                        helper.assertTrue(!space.hasChunk(plot.getX() >> 4, plot.getZ() >> 4), "the plot chunk is already loaded: " + plot);
                        helper.assertTrue(drone.canFlyThrough(far.getX(), far.getY(), far.getZ()), "a cell over a plot chunk that is not loaded is not free");
                        helper.assertTrue(!space.hasChunk(plot.getX() >> 4, plot.getZ() >> 4), "looking at the cell loaded its plot chunk " + plot);
                        space.setChunkForced(farChunk, pos.getZ() >> 4, false);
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
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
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

    /**
     * Sable gives a removed ship's plot to the next ship, so a new deck made as the old one goes has its chest at the very plot place the drone
     * is linked to. That is not the drone's ship: it stays gone, and the drone takes nothing from the new one. In a batch of its own, so the
     * next free plot is this test's (another test's ship taking it is how {@code aDroneHoldsStillForAShipThatHasGone} once saw WORKING).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "helper_reused_plot")
    public static void aDroneDoesNotTakeANewShipInItsGoneShipsPlotForItsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_800, 230, 3_400);
        BlockPos second = pos.north(14);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), new HelperLinks(Optional.of(onShip), Optional.of(dest)), null);
            HeldDecks.Deck[] next = new HeldDecks.Deck[1];
            Vec3[] held = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WORKING, "the drone never set off for its ship: " + drone.mark()))
                    .thenExecute(() -> {
                        // The same tick: the drone has no tick between the first ship going and the second taking its plot.
                        deck.remove(space);
                        next[0] = deckWithChest(space, second, 8);
                        held[0] = drone.position();
                        if (!chestOn(next[0]).equals(onShip)) {
                            clean(space, pos, next[0]);
                            helper.fail("the second deck did not take the first one's plot, so this checks nothing: " + chestOn(next[0]) + " for " + onShip);
                        }
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        HelperStatus mark = drone.mark();
                        Vec3 now = drone.position();
                        int left = stones(space, onShip);
                        clean(space, pos, next[0]);
                        helper.assertTrue(mark == HelperStatus.SHIP_GONE, "the mark of a drone whose ship's plot holds a new ship: " + mark);
                        helper.assertTrue(now.distanceTo(held[0]) < 0.5, "it flew for the new ship: " + held[0] + " to " + now);
                        helper.assertTrue(left == 8, "it took from the new ship's chest: " + left + " stones left");
                    })
                    .thenSucceed();
        });
    }

    /**
     * The same as {@link #aDroneDoesNotTakeANewShipInItsGoneShipsPlotForItsOwn}, with the drone saved and loaded again between its ship going
     * and the new one taking the plot, as when its chunk unloads (the owner's answer {@code n1209n-q-drone-ship-id-saved}; known issue
     * drone-ship-gone-flaky): the link's ship is saved with it. Also: the ship is kept the moment the link is made ({@code assign}), before
     * the drone has looked. A batch of its own, for the plot.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "helper_reused_plot_saved")
    public static void aDroneLoadedAgainKeepsItsLinksShipAndTakesNoNewShipInItsPlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_800, 230, 3_500);
        BlockPos second = pos.north(14);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            HelperLinks links = new HelperLinks(Optional.of(onShip), Optional.of(dest));
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), HelperLinks.EMPTY, null);
            drone.assign(links);
            java.util.UUID ship = com.voidreclaimer.ship.Ships.idAt(space, onShip);
            helper.assertTrue(ship != null && drone.linkShip(onShip).equals(Optional.of(ship)),
                    "the link's ship was not kept when the link was made: " + drone.linkShip(onShip) + " for " + ship);
            HeldDecks.Deck[] next = new HeldDecks.Deck[1];
            HelperDrone[] again = new HelperDrone[1];
            Vec3[] held = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WORKING, "the drone never set off for its ship: " + drone.mark()))
                    .thenExecute(() -> {
                        net.minecraft.nbt.CompoundTag saved = drone.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                        drone.discard();
                        deck.remove(space);
                        next[0] = deckWithChest(space, second, 8);
                        if (!chestOn(next[0]).equals(onShip)) {
                            clean(space, pos, next[0]);
                            helper.fail("the second deck did not take the first one's plot, so this checks nothing: " + chestOn(next[0]) + " for " + onShip);
                        }
                        again[0] = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), space);
                        again[0].load(saved);
                        space.addFreshEntity(again[0]);
                        held[0] = again[0].position();
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        HelperStatus mark = again[0].mark();
                        Vec3 now = again[0].position();
                        int left = stones(space, onShip);
                        clean(space, pos, next[0]);
                        helper.assertTrue(mark == HelperStatus.SHIP_GONE, "the mark of a drone loaded again whose ship's plot holds a new ship: " + mark);
                        helper.assertTrue(now.distanceTo(held[0]) < 0.5, "it flew for the new ship: " + held[0] + " to " + now);
                        helper.assertTrue(left == 8, "it took from the new ship's chest: " + left + " stones left");
                    })
                    .thenSucceed();
        });
    }

    /**
     * The same, with the drone picked up as an item (saved and read back, as in a chest) and placed again between its ship going and the new
     * one taking the plot (the owner's answer {@code n1210n-q-drone-ship-ids-on-item}; known issue drone-ship-item-reused-plot): the item's
     * links carry the link's ship. A batch of its own, for the plot.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "helper_reused_plot_item")
    public static void aDronePickedUpAndPlacedAgainKeepsItsLinksShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(322_800, 230, 3_600);
        BlockPos second = pos.north(14);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = deckWithChest(space, pos, 8);
            BlockPos onShip = chestOn(deck);
            BlockPos dest = pos.east(7);
            worldChest(space, dest);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(dest.above(2)), HelperLinks.EMPTY, null);
            drone.assign(new HelperLinks(Optional.of(onShip), Optional.of(dest)));
            java.util.UUID ship = com.voidreclaimer.ship.Ships.idAt(space, onShip);
            HeldDecks.Deck[] next = new HeldDecks.Deck[1];
            HelperDrone[] again = new HelperDrone[1];
            Vec3[] held = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == HelperStatus.WORKING, "the drone never set off for its ship: " + drone.mark()))
                    .thenExecute(() -> {
                        Vec3 at = drone.position();
                        net.minecraft.nbt.Tag saved = drone.toItem().save(space.registryAccess());
                        drone.discard();
                        ItemStack item = ItemStack.parse(space.registryAccess(), saved).orElseThrow();
                        HelperLinks carried = item.getOrDefault(com.voidreclaimer.registry.ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY);
                        deck.remove(space);
                        next[0] = deckWithChest(space, second, 8);
                        if (!chestOn(next[0]).equals(onShip)) {
                            clean(space, pos, next[0]);
                            helper.fail("the second deck did not take the first one's plot, so this checks nothing: " + chestOn(next[0]) + " for " + onShip);
                        }
                        if (ship == null || !carried.ships().equals(java.util.Map.of(onShip, ship))) {
                            clean(space, pos, next[0]);
                            helper.fail("the item did not carry the link's ship: " + carried.ships() + " for " + ship);
                        }
                        again[0] = HelperDrone.spawn(space, at, carried, null);
                        held[0] = again[0].position();
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        HelperStatus mark = again[0].mark();
                        Optional<java.util.UUID> kept = again[0].linkShip(onShip);
                        Vec3 now = again[0].position();
                        int left = stones(space, onShip);
                        clean(space, pos, next[0]);
                        helper.assertTrue(kept.equals(Optional.ofNullable(ship)), "the placed drone took another ship for its link: " + kept + " for " + ship);
                        helper.assertTrue(mark == HelperStatus.SHIP_GONE, "the mark of a placed drone whose ship's plot holds a new ship: " + mark);
                        helper.assertTrue(now.distanceTo(held[0]) < 0.5, "it flew for the new ship: " + held[0] + " to " + now);
                        helper.assertTrue(left == 8, "it took from the new ship's chest: " + left + " stones left");
                    })
                    .thenSucceed();
        });
    }
}
