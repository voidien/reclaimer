package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.compat.cc.ChargingPadPeripheral;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.helper.Repairing;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A helper drone's repair job (block wear PR 7, {@code helper/RepairWork}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperRepairGameTests {
    private static final double RANGE = 16.0;

    private HelperRepairGameTests() {}

    /**
     * A repair drone at its Charging Pad, with the pad's reach set to 16 blocks (block wear PR 7b, the owner's answers of 2026-11-18):
     * - a vessel 8 blocks off has a failing hull plating and a ghost where a hull plating broke; one about 17 blocks off (12 east, 12 south),
 *   inside the box Sable is asked for vessels in but out of reach, has a failing hull plating;
     * - with the pad's chest and Dust Tank empty, nothing is done and the drone waits at the pad;
     * - with 4 hull plating in the chest and dust in the tank, it mends the near hull to whole, three stages for a fifth of its worth each
     *   (0.15 Metallic and 0.05 Silicate), and puts the ghost back with one hull plating from the chest; the far vessel is left as it was;
     * - a failing hull plating beside the pad's vessel whose mend an addon refuses ({@code BlockMendEvent}) is left failing, its dust given
     *   back, and the drone goes on to other work and ends at its pad, not trying it again every second;
     * - a ghost kept by hand within reach at a place in a plot chunk that is not loaded is never looked at, and no chunk is loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "helper_repair")
    public static void aRepairDroneMendsAndPutsBackTheVesselsRoundItsPadPaidFromItsStorage(GameTestHelper helper) {
        BlockPos pad = new BlockPos(529_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pad, 4, () -> {
            Config.HELPER_HOME_RANGE.set(RANGE);
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            BlockState hull = set.block().get().defaultBlockState();
            BlockPos chest = pad.east();
            BlockPos tank = pad.west();
            BlockPos near = pad.north(8);
            // Inside the 16-block box Sable is asked for vessels in, and about 17 blocks off: only the reach itself leaves it out.
            BlockPos far = pad.offset(12, 0, 12);
            space.setBlock(pad, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(tank, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            space.setBlock(near, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(near.west(), set.slab().get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            space.setBlock(near.east(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            space.setBlock(near.east(2), hull, 2);
            space.setBlock(far, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(far.east(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            ServerSubLevel nearShip = assemble(space, near);
            ServerSubLevel farShip = assemble(space, far);
            helper.assertTrue(nearShip != null && farShip != null, "the vessels were not made");
            BlockPos failing = only(space, nearShip, BlockWearStage.FAILING, set.block().get());
            BlockPos farFailing = only(space, farShip, BlockWearStage.FAILING, set.block().get());
            BlockPos broken = failing.east();
            BlockPos refused = failing.west(2);
            helper.assertTrue(space.getBlockState(refused).is(set.slab().get()), "the near vessel lacks its slab: " + space.getBlockState(refused));
            TestEventListeners.MEND_REFUSED.add(refused);
            helper.assertTrue(failing != null && farFailing != null && space.getBlockState(broken).is(set.block().get()),
                    "the vessels lack their hulls: " + failing + ", " + farFailing);
            Ghosts.breakLeaving(space, broken, false, null);
            helper.assertTrue(Ghosts.raw(space, nearShip.getUniqueId()).containsKey(broken), "the broken hull left no ghost");
            // A ghost at a place in a chunk nothing holds: the drone must never read it, or load its chunk.
            // 16 blocks on in the plot: the next plot chunk, nothing in it, and about 8 blocks from the pad in the world, within reach.
            BlockPos unloaded = broken.offset(0, 0, 16);
            Ghosts.leave(space, nearShip.getUniqueId(), unloaded, hull);
            boolean loadedBefore = space.isLoaded(unloaded) || space.getChunkSource().hasChunk(unloaded.getX() >> 4, unloaded.getZ() >> 4);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pad.above(2)), HelperLinks.EMPTY.withRepair(pad), null);
            ServerSubLevel[] ships = {nearShip, farShip};
            helper.runAfterDelay(80, () -> {
                boolean idle = BlockWearStage.of(space.getBlockState(failing)) == BlockWearStage.FAILING && space.getBlockState(broken).isAir()
                        && drone.repairPhase() == Repairing.Phase.AT_PAD;
                Repairing.Phase unpaid = drone.repairPhase();
                ((ChestBlockEntity) space.getBlockEntity(chest)).setItem(0, new ItemStack(set.block().get(), 4));
                DustSource dust = space.getCapability(DustSources.BLOCK, tank, null);
                boolean filled = dust != null && dust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                helper.runAfterDelay(400, () -> {
                    BlockState mended = space.getBlockState(failing);
                    BlockState put = space.getBlockState(broken);
                    int left = ((ChestBlockEntity) space.getBlockEntity(chest)).getItem(0).getCount();
                    float metallic = dust == null ? -1f : dust.held().get(DustKinds.METALLIC);
                    float silicate = dust == null ? -1f : dust.held().get(DustKinds.SILICATE);
                    int farStage = BlockWearStage.of(space.getBlockState(farFailing));
                    boolean loadedAfter = space.isLoaded(unloaded) || space.getChunkSource().hasChunk(unloaded.getX() >> 4, unloaded.getZ() >> 4);
                    int refusedStage = BlockWearStage.of(space.getBlockState(refused));
                    TestEventListeners.MEND_REFUSED.remove(refused);
                    Repairing.Phase end = drone.repairPhase();
                    Config.HELPER_HOME_RANGE.set(128.0);
                    clean(space, pad, ships, drone);
                    helper.assertTrue(idle, "with nothing in the pad's storage the drone did work, or did not wait at the pad: " + unpaid);
                    helper.assertTrue(filled, "the Dust Tank took no dust");
                    helper.assertTrue(BlockWearStage.of(mended) == BlockWearStage.WHOLE, "the near failing hull was left " + mended);
                    helper.assertTrue(Math.abs(metallic - 9.55f) < 1e-3f && Math.abs(silicate - 9.85f) < 1e-3f,
                            "three stages took " + (10f - metallic) + " Metallic and " + (10f - silicate) + " Silicate, not 0.45 and 0.15");
                    helper.assertTrue(put.is(set.block().get()) && left == 3, "the ghost holds " + put + ", the chest " + left + " hull plating");
                    helper.assertTrue(farStage == BlockWearStage.FAILING, "the vessel out of the pad's reach was mended to " + farStage);
                    helper.assertTrue(refusedStage == BlockWearStage.FAILING, "a mend an addon refused was mended to " + refusedStage);
                    helper.assertTrue(!loadedBefore && !loadedAfter, "the far ghost's chunk was loaded: before " + loadedBefore + ", after " + loadedAfter);
                    helper.assertTrue(end == Repairing.Phase.AT_PAD, "with the work done the drone is " + end + ", not waiting at its pad");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A repair drone whose pad's storage can't pay for its work says what the nearest work wants (block wear PR 8c), over itself and to the
     * pad's computer ({@code getDrones}' {@code wants}):
     * - with the pad's Dust Tank empty, a failing hull plating's mend wants dust, Metallic first (by id);
     * - with dust given, it mends that hull to whole, and then wants hull plating to put a broken one back;
     * - with one in the chest, it puts it back and wants nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aRepairDroneShortOfWhatItsWorkTakesSaysWhat(GameTestHelper helper) {
        BlockPos pad = new BlockPos(532_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pad, 4, () -> {
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            BlockState hull = set.block().get().defaultBlockState();
            BlockPos chest = pad.east();
            BlockPos tank = pad.west();
            BlockPos near = pad.north(6);
            space.setBlock(pad, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(tank, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            space.setBlock(near, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(near.east(), hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            space.setBlock(near.west(), hull, 2);
            ServerSubLevel ship = assemble(space, near);
            helper.assertTrue(ship != null, "the vessel was not made");
            BlockPos failing = only(space, ship, BlockWearStage.FAILING, set.block().get());
            BlockPos whole = only(space, ship, BlockWearStage.WHOLE, set.block().get());
            helper.assertTrue(failing != null && whole != null, "the vessel lacks its hulls: " + failing + ", " + whole);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pad.above(2)), HelperLinks.EMPTY.withRepair(pad), null);
            ChargingPadBlockEntity padEntity = (ChargingPadBlockEntity) space.getBlockEntity(pad);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            ServerSubLevel[] ships = {ship};
            helper.runAfterDelay(80, () -> {
                Optional<RepairWork.Lack> dust = drone.repairWants();
                Object dustRow = wants(lua.getDrones(padEntity), drone);
                DustSource tankDust = space.getCapability(DustSources.BLOCK, tank, null);
                boolean given = tankDust != null && tankDust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                Ghosts.breakLeaving(space, whole, false, null);
                helper.runAfterDelay(300, () -> {
                    int mended = BlockWearStage.of(space.getBlockState(failing));
                    Optional<RepairWork.Lack> item = drone.repairWants();
                    Object itemRow = wants(lua.getDrones(padEntity), drone);
                    ((ChestBlockEntity) space.getBlockEntity(chest)).setItem(0, new ItemStack(set.block().get(), 1));
                    helper.runAfterDelay(150, () -> {
                        BlockState put = space.getBlockState(whole);
                        Optional<RepairWork.Lack> after = drone.repairWants();
                        Object afterRow = wants(lua.getDrones(padEntity), drone);
                        clean(space, pad, ships, drone);
                        String plating = BuiltInRegistries.ITEM.getKey(set.block().get().asItem()).toString();
                        helper.assertTrue(dust.equals(Optional.of(new RepairWork.Lack(true, DustKinds.METALLIC))), "with no dust it wanted " + dust);
                        helper.assertTrue(Map.of("dust", DustKinds.METALLIC.toString()).equals(dustRow), "the computer was told it wants " + dustRow);
                        helper.assertTrue(given, "the Dust Tank took no dust");
                        helper.assertTrue(mended == BlockWearStage.WHOLE, "with dust given the failing hull was left at stage " + mended);
                        helper.assertTrue(item.equals(Optional.of(new RepairWork.Lack(false, BuiltInRegistries.ITEM.getKey(set.block().get().asItem())))),
                                "with no hull plating it wanted " + item);
                        helper.assertTrue(Map.of("item", plating).equals(itemRow), "the computer was told it wants " + itemRow);
                        helper.assertTrue(put.is(set.block().get()) && after.isEmpty() && afterRow == null,
                                "given the plating, the ghost holds " + put + " and it still wants " + after + " / " + afterRow);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * {@code debug drone} (block wear PR 8d) shows a repair drone's work as the server has it:
     * - it finds the drone nearest within 32 blocks, and none from a corner 30 blocks off each way (42 away, inside the box looked in);
     * - with dust in the pad's Dust Tank and an empty chest, a failing hull plating slab whose mend an addon refuses is tried, then listed
     *   as left alone, "refused", with the seconds left;
     * - a ghost of hull plating, with none in the chest, is what its pad's storage lacks.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void debugDroneShowsARepairDronesWorkAndWhatItLeftAlone(GameTestHelper helper) {
        BlockPos pad = new BlockPos(533_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pad, 4, () -> {
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            BlockState hull = set.block().get().defaultBlockState();
            BlockPos chest = pad.east();
            BlockPos tank = pad.west();
            BlockPos near = pad.north(6);
            space.setBlock(pad, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(tank, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            space.setBlock(near, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(near.west(), set.slab().get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
            space.setBlock(near.east(), hull, 2);
            ServerSubLevel ship = assemble(space, near);
            helper.assertTrue(ship != null, "the vessel was not made");
            BlockPos whole = only(space, ship, BlockWearStage.WHOLE, set.block().get());
            BlockPos refused = whole == null ? null : whole.west(2);
            helper.assertTrue(refused != null && space.getBlockState(refused).is(set.slab().get()), "the vessel lacks its hull and slab");
            TestEventListeners.MEND_REFUSED.add(refused);
            Ghosts.breakLeaving(space, whole, false, null);
            DustSource dust = space.getCapability(DustSources.BLOCK, tank, null);
            boolean given = dust != null && dust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pad.above(2)), HelperLinks.EMPTY.withRepair(pad), null);
            ServerSubLevel[] ships = {ship};
            helper.runAfterDelay(250, () -> {
                HelperDrone found = com.voidreclaimer.debug.DroneDebug.nearest(space, Vec3.atCenterOf(pad));
                HelperDrone none = com.voidreclaimer.debug.DroneDebug.nearest(space, Vec3.atCenterOf(pad).add(30, 0, 30));
                List<String> lines = com.voidreclaimer.debug.DroneDebug.lines(space, drone);
                TestEventListeners.MEND_REFUSED.remove(refused);
                clean(space, pad, ships, drone);
                String all = String.join(" / ", lines);
                helper.assertTrue(given, "the Dust Tank took no dust");
                helper.assertTrue(found == drone && none == null, "the nearest drone was " + found + ", and from 42 blocks off " + none);
                helper.assertTrue(lines.get(0).contains("job repair"), "the first line: " + lines.get(0));
                helper.assertTrue(lines.contains("Left alone: 1") && lines.stream().anyMatch(line -> line.startsWith("  " + refused.toShortString() + ": refused, ")
                        && line.endsWith(" s left")), "the refused slab is not listed as left alone: " + all);
                String plating = BuiltInRegistries.ITEM.getKey(set.block().get().asItem()).toString();
                helper.assertTrue(lines.contains("Its pad's storage lacks " + plating), "the lack is not " + plating + ": " + all);
                helper.succeed();
            });
        });
    }

    /** The {@code wants} of {@code drone}'s row in a pad's {@code getDrones}, or null. */
    private static Object wants(List<Map<String, Object>> rows, HelperDrone drone) {
        for (Map<String, Object> row : rows) {
            if (drone.getUUID().toString().equals(row.get("id"))) {
                return row.get("wants");
            }
        }
        return "no row";
    }

    @AfterBatch(batch = "helper_repair")
    public static void afterRepair(ServerLevel level) {
        Config.HELPER_HOME_RANGE.set(128.0);
    }

    private static ServerSubLevel assemble(ServerLevel space, BlockPos at) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
        return SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
    }

    /** The one block of the vessel of that kind at that stage of wear. */
    private static BlockPos only(ServerLevel space, ServerSubLevel ship, int stage, net.minecraft.world.level.block.Block kind) {
        for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
            BlockState state = space.getBlockState(pos);
            if (state.is(kind) && BlockWearStage.of(state) == stage) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static void clean(ServerLevel space, BlockPos pad, ServerSubLevel[] ships, HelperDrone drone) {
        drone.discard();
        for (ServerSubLevel ship : ships) {
            if (ship != null && !ship.isRemoved()) {
                Ghosts.forget(space, ship.getUniqueId());
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
        for (BlockPos pos : new BlockPos[] {pad, pad.east(), pad.west()}) {
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        space.getEntitiesOfClass(ItemEntity.class, new AABB(pad).inflate(32)).forEach(ItemEntity::discard);
    }
}
