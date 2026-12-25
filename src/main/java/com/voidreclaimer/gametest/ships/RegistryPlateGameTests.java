package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.VesselLogPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.identity.RegistryPlateBlock;
import com.voidreclaimer.ship.identity.RegistryPlateBlockEntity;
import com.voidreclaimer.ship.identity.VesselRegister;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Registry Plate: which plates join, and whose name and number it shows on a vessel, docked, on a station and set down. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RegistryPlateGameTests {
    /** Longer than a plate waits between two looks at its vessel. */
    private static final int LOOK = 25;

    private RegistryPlateGameTests() {}

    private static BlockState plate(Direction facing) {
        return ModBlocks.REGISTRY_PLATE.get().defaultBlockState().setValue(RegistryPlateBlock.FACING, facing);
    }

    /** "UDLR", a letter for each side {@code state} joins on. */
    private static String joints(BlockState state) {
        return (state.getValue(RegistryPlateBlock.UP) ? "U" : "") + (state.getValue(RegistryPlateBlock.DOWN) ? "D" : "")
                + (state.getValue(RegistryPlateBlock.LEFT) ? "L" : "") + (state.getValue(RegistryPlateBlock.RIGHT) ? "R" : "");
    }

    static RegistryPlateBlockEntity plateOf(GameTestHelper helper, ServerLevel level, ServerSubLevel ship, Predicate<RegistryPlateBlockEntity> which) {
        RegistryPlateBlockEntity found = Ships.entitiesOf(level, ship).stream().filter(RegistryPlateBlockEntity.class::isInstance)
                .map(RegistryPlateBlockEntity.class::cast).filter(which).findFirst().orElse(null);
        helper.assertTrue(found != null, "no such Registry Plate aboard");
        return found;
    }

    /** Facing each way, plates in a square join on their inner sides as a reader sees them; one of another facing, and a broken one, join nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void platesOfOneFacingJoinAsAReaderSeesThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_837_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Direction right = RegistryPlateBlock.right(facing);
                BlockPos[] square = {pos, pos.relative(right), pos.below(), pos.below().relative(right)};
                for (BlockPos at : square) {
                    level.setBlockAndUpdate(at, plate(facing));
                }
                // A reader looks the other way than the plate faces: to their right is clockwise of where they look.
                helper.assertTrue(right == facing.getOpposite().getClockWise(), "right of a plate facing " + facing + " is " + right);
                String[] want = {"DR", "DL", "UR", "UL"};
                for (int i = 0; i < 4; i++) {
                    String has = joints(level.getBlockState(square[i]));
                    helper.assertTrue(has.equals(want[i]), "facing " + facing + ", plate " + i + " joins on " + has + ", not " + want[i]);
                }
                BlockState corner = level.getBlockState(pos);
                helper.assertTrue(corner.rotate(level, pos, Rotation.CLOCKWISE_90).equals(corner.setValue(RegistryPlateBlock.FACING, facing.getClockWise())), "turned, its joints moved");
                Mirror over = facing.getAxis() == Direction.Axis.X ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK;
                String seen = joints(corner.mirror(over));
                helper.assertTrue(seen.equals("DL"), "in a mirror beside it, facing " + facing + ", it joins on " + seen);
                level.setBlockAndUpdate(square[1], plate(facing.getOpposite()));
                level.removeBlock(square[2], false);
                String has = joints(level.getBlockState(pos));
                for (BlockPos at : square) {
                    level.removeBlock(at, false);
                }
                helper.assertTrue(has.isEmpty(), "with one turned about and one broken it still joins on " + has);
            }
            helper.succeed();
        });
    }

    /** Put on a wall it lies on it; on a plate's edge it goes on with that plate; on a floor it faces who places it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlateIsPlacedToGoOnWithTheOneBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_837_100, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            // It looks west, at the east side of a wall.
            player.setYRot(90);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            BlockState wall = placed(level, player, pos, Direction.EAST);
            level.setBlockAndUpdate(pos.east(), plate(Direction.EAST));
            BlockState beside = placed(level, player, pos.east(), Direction.NORTH);
            BlockState below = placed(level, player, pos.east(), Direction.DOWN);
            BlockState floor = placed(level, player, pos, Direction.UP);
            // A real click with a plate in hand puts it there, and opens no log.
            TestPlayers.Recorder sent = TestPlayers.record(player, VesselLogPayload.TYPE);
            ItemStack more = new ItemStack(ModItems.REGISTRY_PLATE.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, more);
            player.gameMode.useItemOn(player, level, more, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos.east()).relative(Direction.NORTH, 0.5), Direction.NORTH, pos.east(), false));
            boolean put = level.getBlockState(pos.east().north()).is(ModBlocks.REGISTRY_PLATE.get());
            int logs = sent.count(VesselLogPayload.class);
            level.removeBlock(pos.east().north(), false);
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.assertTrue(put && logs == 0, "a click on a plate with another in hand put it beside: " + put + ", logs opened: " + logs);
            helper.assertTrue(wall.getValue(RegistryPlateBlock.FACING) == Direction.EAST && joints(wall).isEmpty(), "on a wall it is " + wall);
            helper.assertTrue(beside.getValue(RegistryPlateBlock.FACING) == Direction.EAST && joints(beside).equals("L"), "beside a plate it is " + beside);
            helper.assertTrue(below.getValue(RegistryPlateBlock.FACING) == Direction.EAST && joints(below).equals("U"), "under a plate it is " + below);
            helper.assertTrue(floor.getValue(RegistryPlateBlock.FACING) == Direction.EAST, "on a floor it is " + floor);
            helper.succeed();
        });
    }

    private static BlockState placed(ServerLevel level, ServerPlayer player, BlockPos on, Direction side) {
        Vec3 where = Vec3.atCenterOf(on).relative(side, 0.5);
        return ModBlocks.REGISTRY_PLATE.get().getStateForPlacement(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.REGISTRY_PLATE.get()), new BlockHitResult(where, side, on, false)));
    }

    /**
     * A vessel with a plate and no Helm is registered; the plate shows its name and number, as it is sent to clients, takes a new name, and
     * opens the log. Set down as blocks it keeps them, and so does the vessel put together again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlateShowsItsVesselsNameAndNumber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_838_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            List<BlockPos> blocks = List.of(pos.north(), pos, pos.south(), pos.east());
            BoundingBox3i box = new BoundingBox3i(pos.north(), pos.south().east());
            List.of(pos.north(), pos, pos.south()).forEach(at -> level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
            level.setBlockAndUpdate(pos.east(), plate(Direction.EAST));
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, blocks, box);
            TestPlayers.Recorder sent = TestPlayers.record(player, VesselLogPayload.TYPE);
            String[] was = new String[1];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                VesselRegister.Entry entry = ShipRegistryGameTests.entry(helper, level, ship);
                RegistryPlateBlockEntity plate = plateOf(helper, level, ship, one -> true);
                helper.assertTrue(!entry.name().isEmpty() && plate.shownName().equals(entry.name()) && plate.shownNumber() == entry.number(),
                        "it shows " + plate.shownName() + " " + plate.shownNumber() + " for " + entry.name() + " " + entry.registry());
                level.getBlockState(plate.getBlockPos()).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(plate.getBlockPos()), Direction.EAST, plate.getBlockPos(), false));
                VesselLogPayload log = sent.lastSent(VesselLogPayload.class);
                helper.assertTrue(log != null && log.log().number() == entry.number(), "a use opened " + log);
                helper.assertTrue(plate.renameVessel("Long Way Round") && plate.shownName().equals("Long Way Round"), "renamed, it shows " + plate.shownName());
                var tag = plate.getUpdateTag(level.registryAccess());
                helper.assertTrue(tag.toString().contains("Long Way Round"), "a client is sent " + tag);
                was[0] = entry.registry();
                SimAssemblyHelper.disassembleSubLevel(level, ship, plate.getBlockPos(), pos.east(), Rotation.NONE, true);
            }).thenExecuteAfter(LOOK, () -> {
                helper.assertTrue(level.getBlockEntity(pos.east()) instanceof RegistryPlateBlockEntity plate && plate.shownName().equals("Long Way Round"),
                        "set down as blocks, the plate at its place is " + level.getBlockState(pos.east()));
                SubLevelAssemblyHelper.assembleBlocks(level, pos, blocks, box).setName(null);
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel again = ShipRegistryGameTests.nearest(level, pos);
                VesselRegister.Entry entry = ShipRegistryGameTests.entry(helper, level, again);
                String name = again.getName();
                ShipRegistryGameTests.remove(level, again);
                TestPlayers.remove(player);
                helper.assertTrue(entry.registry().equals(was[0]) && "Long Way Round".equals(name), "put together again it is " + entry.registry() + " " + name + ", not " + was[0]);
            }).thenSucceed();
        });
    }

    /** Docked, a vessel's plate still shows the vessel; the station's own shows the station, with no number and no log. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void dockedAPlateShowsItsOwnVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_839_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            ServerLevel level = rig.space;
            ServerSubLevel vessel = rig.ship(rig.freighter);
            level.setBlockAndUpdate(rig.the(rig.freighter, Blocks.BARREL).above(), plate(Direction.EAST));
            BlockPos anchor = rig.clamp(rig.station, true).getBlockPos();
            BlockPos spot = java.util.stream.Stream.of(Direction.values()).map(anchor::relative).filter(at -> level.getBlockState(at).isAir()).findFirst().orElseThrow();
            level.setBlockAndUpdate(spot, plate(Direction.EAST));
            int[] number = new int[1];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                number[0] = ShipRegistryGameTests.entry(helper, level, vessel).number();
                helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "it did not dock");
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel station = rig.ship(rig.station);
                RegistryPlateBlockEntity theirs = plateOf(helper, level, station, one -> one.shownNumber() == number[0]);
                RegistryPlateBlockEntity ours = plateOf(helper, level, station, one -> one != theirs);
                String shown = theirs.shownName() + ", " + ours.shownName() + " " + ours.shownNumber();
                boolean log = theirs.vesselEntry() != null, stationLog = ours.vesselEntry() != null;
                boolean renamed = theirs.renameVessel("Test Homespun");
                String holds = rig.clamp(rig.station, true).dockedName();
                rig.remove();
                helper.assertTrue(shown.equals(rig.freighter + ", " + rig.station + " 0"), "docked, the two plates show " + shown);
                helper.assertTrue(log && !stationLog, "docked it has a log: " + log + ", the station's plate: " + stationLog);
                helper.assertTrue(renamed && "Test Homespun".equals(holds), "renamed docked, its clamp calls it " + holds);
            }).thenSucceed();
        });
    }

    /**
     * Docked to a clamp of another vessel, and that vessel docked to a station in its turn, a plate is still its own vessel's: renamed there it is
     * that vessel that is renamed, by its own clamp and not its host's, and both leave with their own names and numbers (the review of ship identity).
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void dockedToAnotherVesselAPlateKeepsItsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_857_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            ServerLevel level = rig.space;
            level.setBlockAndUpdate(rig.the(rig.freighter, Blocks.BARREL).above(), plate(Direction.EAST));
            level.setBlockAndUpdate(rig.the(rig.shuttle, Blocks.CHEST).above(), plate(Direction.EAST));
            int[] host = new int[1], guest = new int[1];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                host[0] = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.freighter)).number();
                guest[0] = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.shuttle)).number();
                helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
            }).thenExecuteAfter(LOOK, () -> {
                RegistryPlateBlockEntity plate = plateOf(helper, level, rig.ship(rig.freighter), one -> one.shownNumber() == guest[0]);
                helper.assertTrue(plate.shownName().equals(rig.shuttle), "docked to the freighter the shuttle's plate shows " + plate.shownName());
                helper.assertTrue(plate.renameVessel("Test Homespun") && rig.clamp(rig.freighter, false).dockedName().equals("Test Homespun"), "its clamp calls it " + rig.clamp(rig.freighter, false).dockedName());
                helper.assertTrue(ShipRegistryGameTests.entry(helper, level, rig.ship(rig.freighter)).number() == host[0], "the freighter lost its number, or its name to the shuttle's");
                helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station");
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel station = rig.ship(rig.station);
                RegistryPlateBlockEntity plate = plateOf(helper, level, station, one -> one.shownNumber() == guest[0]);
                plateOf(helper, level, station, one -> one.shownNumber() == host[0] && one.shownName().equals(rig.freighter));
                helper.assertTrue(plate.renameVessel("Test Wren"), "it could not be renamed");
                String names = rig.clamp(rig.station, false).dockedName() + ", " + rig.clamp(rig.station, true).dockedName();
                helper.assertTrue(names.equals("Test Wren, " + rig.freighter), "renamed, the freighter's clamp and the station's call theirs " + names);
                helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                helper.assertTrue(rig.clamp(rig.freighter, false).release() == Status.RELEASED, "the shuttle was not let go");
            }).thenExecuteAfter(LOOK, () -> {
                VesselRegister.Entry shuttle = ShipRegistryGameTests.entry(helper, level, rig.ship("Test Wren"));
                VesselRegister.Entry freighter = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.freighter));
                ShipRegistryGameTests.remove(level, rig.ship("Test Wren"));
                rig.remove();
                helper.assertTrue(shuttle.number() == guest[0] && freighter.number() == host[0] && freighter.name().equals(rig.freighter),
                        "let go they are " + shuttle.registry() + " and " + freighter.registry() + " " + freighter.name() + ", not " + guest[0] + " and " + host[0]);
            }).thenSucceed();
        });
    }

    /**
     * The clamp that holds a vessel to another one is broken, and the vessel's Helm and plate take their look before it is its own ship again: no
     * clamp holds them then, and they stand on the host, whose number they do not take. The vessel leaves with its number, name and log.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselWhoseClampIsBrokenKeepsItsNumber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_857_200, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            ServerLevel level = rig.space;
            level.setBlockAndUpdate(rig.the(rig.freighter, Blocks.BARREL).above(), plate(Direction.EAST));
            BlockPos chest = rig.the(rig.shuttle, Blocks.CHEST);
            level.setBlockAndUpdate(chest.above(), plate(Direction.EAST));
            level.setBlockAndUpdate(chest.above(2), ModBlocks.HELM.get().defaultBlockState());
            int[] host = new int[1], guest = new int[1];
            BlockPos[] stood = new BlockPos[1];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                host[0] = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.freighter)).number();
                guest[0] = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.shuttle)).number();
                helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
            }).thenExecuteAfter(LOOK, () -> {
                RegistryPlateBlockEntity plate = plateOf(helper, level, rig.ship(rig.freighter), one -> one.shownNumber() == guest[0]);
                HelmBlockEntity helm = ShipRegistryGameTests.helmOf(level, rig.ship(rig.freighter));
                helper.assertTrue(helm.vesselEntry() != null && helm.vesselEntry().number() == guest[0], "docked, its Helm lost its number");
                String freighter = rig.ship(rig.freighter).getUniqueId().toString().substring(0, 8);
                helper.assertTrue(com.voidreclaimer.debug.VesselsReadout.mismatches(level.getServer()).stream().noneMatch(line -> line.contains(freighter)),
                        "what a clamp holds is listed as wrong: " + com.voidreclaimer.debug.VesselsReadout.mismatches(level.getServer()));
                // A rename has the Helm look again on its next tick, and a plate read from its save looks on its first.
                helper.assertTrue(helm.renameVessel("Cast Adrift"), "it could not be renamed docked");
                BlockEntity fresh = BlockEntity.loadStatic(plate.getBlockPos(), plate.getBlockState(), plate.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                fresh.setLevel(level);
                stood[0] = plate.getBlockPos();
                level.removeBlock(rig.clamp(rig.freighter, false).getBlockPos(), false);
                tick(level, fresh);
                tick(level, helm);
                int plates = ((RegistryPlateBlockEntity) fresh).shownNumber();
                helper.assertTrue(plates == guest[0] && helm.vesselEntry() != null && helm.vesselEntry().number() == guest[0],
                        "as it leaves its plate says " + plates + ", of " + guest[0] + " and its host " + host[0]);
            }).thenExecuteAfter(LOOK, () -> {
                VesselRegister.Entry shuttle = ShipRegistryGameTests.entry(helper, level, rig.ship("Cast Adrift"));
                VesselRegister.Entry freighter = ShipRegistryGameTests.entry(helper, level, rig.ship(rig.freighter));
                helper.assertTrue(!com.voidreclaimer.station.DockedShip.isLeaving(level, stood[0]), "it has left, and its blocks still count as leaving");
                int carried = ShipRegistryGameTests.helmOf(level, rig.ship("Cast Adrift")).vesselEntry().number();
                ShipRegistryGameTests.remove(level, rig.ship("Cast Adrift"));
                rig.remove();
                helper.assertTrue(shuttle.number() == guest[0] && carried == guest[0] && freighter.number() == host[0],
                        "let go they are " + shuttle.registry() + " (its Helm says " + carried + ") and " + freighter.registry() + ", not " + guest[0] + " and " + host[0]);
            }).thenSucceed();
        });
    }

    /** One tick of the block entity {@code entity}, out of its turn. */
    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> void tick(ServerLevel level, T entity) {
        BlockState state = entity.getBlockState();
        var ticker = (net.minecraft.world.level.block.entity.BlockEntityTicker<T>) state.getTicker(level, entity.getType());
        ticker.tick(level, entity.getBlockPos(), state, entity);
    }

    /** Sable takes a ship's blocks away without telling those beside them: a plate left behind stops joining on one that went. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlateLeftBehindJoinsNothingThatWent(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_857_100, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            BlockPos right = pos.relative(RegistryPlateBlock.right(Direction.EAST));
            level.setBlockAndUpdate(pos, plate(Direction.EAST));
            level.setBlockAndUpdate(right, plate(Direction.EAST));
            helper.assertTrue(joints(level.getBlockState(pos)).equals("R"), "the two do not join");
            level.setBlock(right, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            helper.assertTrue(joints(level.getBlockState(pos)).equals("R"), "it was told of it, so this shows nothing");
            helper.runAfterDelay(LOOK, () -> {
                String has = joints(level.getBlockState(pos));
                level.removeBlock(pos, false);
                helper.assertTrue(has.isEmpty(), "it still joins on " + has);
                helper.succeed();
            });
        });
    }
}
