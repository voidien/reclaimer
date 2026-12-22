package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rules the Codex's "First vessel" page states (first-vessel-words), where no other test has them: what a Physics Assembler takes, what
 * a Station Anchor takes, that a hull an Anchor joined flies once its hold is off, and the way of the power. Which way a thruster pushes is
 * {@code AeronauticsGameTests.anIonThrusterPushesItsShip}'s, and what a gyroscope does {@code aGyroscopeTurnsAShipWithNoThrusters}'s.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class FirstVesselGameTests {
    private FirstVesselGameTests() {}

    private static Block plate() {
        return ModBlocks.HULL.get("hull_plating").block().get();
    }

    /** Sets four plates in a row east of {@code pos} with a Physics Assembler on the first, pulls its lever and says how many blocks left the world. */
    private static int assembled(ServerLevel space, BlockPos pos, boolean glued) {
        for (int i = 0; i < 4; i++) {
            space.setBlock(pos.east(i), plate().defaultBlockState(), 3);
        }
        BlockState assembler = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", "physics_assembler")).defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
        space.setBlock(pos.above(), assembler, 3);
        if (glued) {
            space.addFreshEntity(new SuperGlueEntity(space, SuperGlueEntity.span(pos, pos.east(3))));
        }
        var before = new HashSet<Object>(SubLevelContainer.getContainer(space).getAllSubLevels());
        ((PhysicsAssemblerBlockEntity) space.getBlockEntity(pos.above())).assembleOrDisassemble();
        int blocks = 0;
        for (ServerSubLevel ship : AeronauticsGameTests.madeSince(space, before)) {
            for (BlockPos p : StationAssembly.blocksOf(space, ship)) {
                blocks += space.getBlockState(p).isAir() ? 0 : 1;
            }
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        return blocks;
    }

    /** "It takes only blocks held by Super Glue": four touching plates with no glue give it the one it sits on; glued, all four. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPhysicsAssemblerTakesOnlyWhatIsGlued(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_628_000, 200, 8);
        TestAreas.inEntityTickingArea(helper, pos, 10, () -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
            clearArea(server, space, pos);
            int bare = assembled(space, pos, false);
            int left = 0;
            for (int i = 0; i < 4; i++) {
                left += space.getBlockState(pos.east(i)).isAir() ? 0 : 1;
            }
            clearArea(server, space, pos);
            int glued = assembled(space, pos.south(5), true);
            clearArea(server, space, pos);
            helper.assertTrue(bare == 2 && left == 3, "with no glue the assembler took " + bare + " blocks, wanted the plate under it and itself, and left " + left + " of four plates");
            helper.assertTrue(glued == 5, "glued, the assembler took " + glued + " blocks, wanted the four plates and itself");
            helper.succeed();
        });
    }

    /** "Super Glue, which is made with slime, or Honey Glue, which is made with honey": the recipes as the packs load them. */
    @GameTest(template = "empty")
    public static void superGlueTakesSlimeAndHoneyGlueHoney(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        var slime = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SLIME_BALL);
        var glue = recipes.getRecipes().stream().map(net.minecraft.world.item.crafting.RecipeHolder::value)
                .filter(recipe -> recipe.getResultItem(helper.getLevel().registryAccess()).is(com.simibubi.create.AllItems.SUPER_GLUE.get())).toList();
        helper.assertTrue(!glue.isEmpty() && glue.stream().allMatch(recipe -> recipe.getIngredients().stream().anyMatch(i -> i.test(slime))),
                "a Super Glue recipe takes no slime: " + glue);
        var honey = recipes.getRecipes().stream().map(net.minecraft.world.item.crafting.RecipeHolder::value)
                .filter(recipe -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipe.getResultItem(helper.getLevel().registryAccess()).getItem())
                        .toString().equals("simulated:honey_glue")).toList();
        var drop = new net.neoforged.neoforge.fluids.FluidStack(com.simibubi.create.AllFluids.HONEY.get().getSource(), 1000);
        helper.assertTrue(!honey.isEmpty() && honey.stream().allMatch(recipe -> recipe instanceof com.simibubi.create.content.processing.recipe.ProcessingRecipe<?, ?> made
                && made.getFluidIngredients().stream().anyMatch(i -> i.ingredient().test(drop))), "a Honey Glue recipe takes no honey: " + honey);
        helper.succeed();
    }

    /** "Each block has to touch the next by a face or an edge. A corner is not enough": and an Anchor needs no glue for it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAnchorTakesWhatTouchesByAFaceOrAnEdgeAndNotByACorner(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_629_000, 200, 8);
        TestAreas.inLoadedArea(helper, pos, 10, () -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
            String name = "vr_test_1629000";
            BlockPos edge = pos.offset(1, 1, 1);
            BlockPos corner = pos.offset(-1, 1, 4);
            var result = StationRigs.anchorStation(server, space, pos, name, 3, (level, deck) -> {
                level.setBlock(edge, plate().defaultBlockState(), 3);
                level.setBlock(corner, plate().defaultBlockState(), 3);
            });
            boolean tookEdge = space.getBlockState(edge).isAir();
            boolean tookCorner = space.getBlockState(corner).isAir();
            StationRigs.remove(server, space, pos, name);
            clearArea(server, space, pos);
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.assertTrue(tookEdge, "the plate touching by an edge was left behind");
            helper.assertTrue(!tookCorner, "the plate touching by a corner was taken along");
            helper.succeed();
        });
    }

    /**
     * "A Station Anchor set in the hull takes every block that touches ... I switch its hold off to fly": a hull of an Anchor, a full Hull
     * Battery, a Wired Hull Plate and an Ion Thruster stays put under its pilot's W while the charged Anchor holds it, and flies the way its
     * Helm faces once the hold is off. The thruster is fed by the battery through the plate, and touches nothing else.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHullAnAnchorJoinedFliesOnceItsHoldIsOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_630_000, 200, 40);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -3; chunks <= 1; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            space.setBlock(pos.north(2), plate().defaultBlockState(), 3);
            space.setBlock(pos.north(), ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            space.setBlock(pos.south(), ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH), 3);
            space.setBlock(pos.north(2).above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
            space.setBlock(pos.north().below(), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            ((HullBatteryBlockEntity) space.getBlockEntity(pos.north())).changeStored(100_000);
            var placed = (StationAnchorBlockEntity) space.getBlockEntity(pos.north().below());
            placed.setStationName("vr_test_" + pos.getX());
            var result = StationAssembly.assemble(placed);
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos,
                    PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false));
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, 60, () -> {
                StationAnchorBlockEntity anchor = StationRigs.anchorOf(space, "vr_test_" + pos.getX());
                boolean held = anchor.holds();
                double start = pos.getZ();
                double heldAt = AeronauticsGameTests.shipNamed(space, pos).logicalPose().position().z();
                helper.runAfterDelay(20, () -> {
                    double stillAt = AeronauticsGameTests.shipNamed(space, pos).logicalPose().position().z();
                    anchor.setHoldSwitch(false);
                    helper.runAfterDelay(50, () -> {
                        double flownTo = AeronauticsGameTests.shipNamed(space, pos).logicalPose().position().z();
                        AeronauticsGameTests.removeShip(server, space, pos);
                        TestPlayers.remove(player);
                        String seen = "from " + start + ", held at " + heldAt + " and " + stillAt + ", let go to " + flownTo;
                        helper.assertTrue(held, "the charged Anchor does not hold: " + seen);
                        helper.assertTrue(Math.abs(heldAt - stillAt) < 0.3, "it flew off its hold: " + seen);
                        helper.assertTrue(stillAt - flownTo > 3.0, "it did not fly north with its hold off: " + seen);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * "A Solar Panel fills a Hull Battery it touches, and Wired Hull Plates carry the charge to all they touch", and the thrusters and the
     * gyroscope run on it: a panel on an empty battery, two plates, an Ion Thruster, an RCS Thruster and a gyroscope on the far plate.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void sunlightReachesTheThrustersAndTheGyroscopeThroughABatteryAndPlates(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_631_000, 200, 8);
        TestAreas.inLoadedArea(helper, pos, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Runnable clear = () -> BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(4, 2, 2)).forEach(p -> space.removeBlock(p, false));
            clear.run();
            space.setBlock(pos, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            space.setBlock(pos.above(), ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            BlockPos far = pos.east(2);
            space.setBlock(pos.east(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            space.setBlock(far, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            space.setBlock(far.east(), ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
            space.setBlock(far.north(), ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH), 3);
            space.setBlock(far.south(), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            var battery = (HullBatteryBlockEntity) space.getBlockEntity(pos);
            var ion = (ElectricThrusterBlockEntity) space.getBlockEntity(far.east());
            var rcs = (ElectricThrusterBlockEntity) space.getBlockEntity(far.north());
            var gyro = (GyroscopeBlockEntity) space.getBlockEntity(far.south());
            // A plate fills its neighbours one after the other, so the hand-on is timed from a battery with charge in it, not from the panel's trickle.
            helper.runAfterDelay(60, () -> {
                int fromTheSun = battery.storedEnergy();
                battery.changeStored(50_000);
                helper.runAfterDelay(120, () -> {
                    List<Integer> got = List.of(fromTheSun, battery.storedEnergy(), ion.energy().getEnergyStored(), rcs.energy().getEnergyStored(), gyro.energy().getEnergyStored());
                    clear.run();
                    helper.assertTrue(got.stream().allMatch(fe -> fe > 0), "the battery after three seconds of sun, then with charge in it the battery, the Ion Thruster, the RCS Thruster and the gyroscope hold " + got);
                    helper.succeed();
                });
            });
        });
    }
}
