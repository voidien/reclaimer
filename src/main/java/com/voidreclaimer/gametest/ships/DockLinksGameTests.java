package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Helper Drone's links to blocks of a ship that docks and is let go ({@code earth/FormerShips}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockLinksGameTests {
    /** A little over the drone's once-a-second look for its links' ships. */
    private static final int LOOK = 25;

    private DockLinksGameTests() {}

    /**
     * One drone is there all the time, one is put away (as in a chunk that unloads) while the freighter is docked and the shuttle flies, and
     * comes back once both have docked and left again. Both take the shuttle's chest to the freighter's barrel.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDronesLinksGoWithAShipThatDocksAndLeaves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_792_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            HelperLinks job = new HelperLinks(Optional.of(rig.the(rig.shuttle, Blocks.CHEST)), Optional.of(rig.the(rig.freighter, Blocks.BARREL)));
            HelperDrone here = drone(rig, pos, job);
            HelperDrone away = drone(rig, pos.above(2), job);
            HelperDrone[] back = new HelperDrone[1];
            CompoundTag saved = new CompoundTag();
            helper.startSequence()
                    .thenExecuteAfter(LOOK, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock"))
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, here, rig.the(rig.shuttle, Blocks.CHEST), rig.the(rig.station, Blocks.BARREL), "with the freighter docked");
                        helper.assertTrue(away.save(saved), "the second drone was not saved");
                        away.discard();
                        helper.assertTrue(rig.clamp(rig.station, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter in the station");
                    })
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, here, rig.the(rig.station, Blocks.CHEST), rig.the(rig.station, Blocks.BARREL), "with both docked");
                        helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                    })
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, here, rig.the(rig.freighter, Blocks.CHEST), rig.the(rig.freighter, Blocks.BARREL), "with the freighter let go");
                        helper.assertTrue(rig.clamp(rig.freighter, false).release() == Status.RELEASED, "the shuttle was not let go");
                        back[0] = (HelperDrone) EntityType.loadEntityRecursive(saved, rig.space, entity -> entity);
                        rig.space.addFreshEntity(back[0]);
                    })
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, here, rig.the(rig.shuttle, Blocks.CHEST), rig.the(rig.freighter, Blocks.BARREL), "with both let go");
                        links(helper, back[0], rig.the(rig.shuttle, Blocks.CHEST), rig.the(rig.freighter, Blocks.BARREL), "put away since the first dock");
                        here.discard();
                        back[0].discard();
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /** What stands on the station's own blocks stays the station's, where the freighter's barrel was too once something new stands there. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aLinkToTheStationsOwnBlockNeverLeavesWithAShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_792_100, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            BlockPos anchor = rig.the(rig.station, ModBlocks.STATION_ANCHOR.get());
            HelperDrone[] drones = new HelperDrone[2];
            BlockPos[] barrel = new BlockPos[1];
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock");
                        barrel[0] = rig.the(rig.station, Blocks.BARREL);
                        drones[0] = drone(rig, pos, new HelperLinks(Optional.of(anchor), Optional.of(barrel[0])));
                    })
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, drones[0], anchor, barrel[0], "linked while the freighter is docked");
                        helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                        // A new barrel of the station's, where the freighter's was.
                        rig.space.setBlockAndUpdate(barrel[0], Blocks.BARREL.defaultBlockState());
                        drones[1] = drone(rig, pos.above(2), new HelperLinks(Optional.of(anchor), Optional.of(barrel[0])));
                    })
                    .thenExecuteAfter(LOOK, () -> {
                        links(helper, drones[0], anchor, rig.the(rig.freighter, Blocks.BARREL), "made on the docked freighter, which left");
                        links(helper, drones[1], anchor, barrel[0], "made on the station's own new barrel");
                        drones[0].discard();
                        drones[1].discard();
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /** A drone with no power, so that it stays where it is and only keeps its links. */
    private static HelperDrone drone(DockRig rig, BlockPos pos, HelperLinks links) {
        HelperDrone drone = HelperDrone.spawn(rig.space, Vec3.atCenterOf(pos.offset(4, 3, 0)), links, null);
        drone.setBattery(0f);
        return drone;
    }

    private static void links(GameTestHelper helper, HelperDrone drone, BlockPos source, BlockPos destination, String when) {
        HelperLinks links = drone.linksWithShips();
        Block from = links.source().map(at -> drone.level().getBlockState(at).getBlock()).orElse(Blocks.AIR);
        helper.assertTrue(links.source().equals(Optional.of(source)), when + ", the drone fetches at " + links.source() + " (" + from + "), not at " + source);
        helper.assertTrue(links.destination().equals(Optional.of(destination)), when + ", the drone brings to " + links.destination() + ", not to " + destination);
        for (BlockPos pos : links.places()) {
            helper.assertTrue(com.voidreclaimer.ship.Ships.sameShipAt(drone.level(), pos, links.ships().get(pos)), when + ", the link at " + pos + " names another ship");
        }
    }
}
