package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.BellSquares;
import com.voidreclaimer.hull.EngineBellBlock;
import com.voidreclaimer.hull.EngineBellBlockEntity;
import com.voidreclaimer.hull.IntakeBlock;
import com.voidreclaimer.hull.IrisHatches;
import com.voidreclaimer.hull.StrappedTankBlock;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.EngineLook;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The pieces for a vessel's engines (the owner's answers of 2026-12-25): bells that join and glow, a tank that holds fluid, and an intake. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class EnginePiecesGameTests {
    private static void click(ServerPlayer player, BlockPos on, Direction face) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false));
    }

    private static BellSquares.Place place(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(ModBlocks.ENGINE_BELL.get()) ? EngineBellBlock.place(state) : null;
    }

    /**
     * Nine bells on a wall are one of three a side, put there by hand or not; one taken out leaves a smaller one and single ones, and one that
     * looks another way is none of theirs. A bell knows how many rows it has behind it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bellsSideBySideAreOneBell(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1_875_000, 80, 0);
        TestAreas.inLoadedArea(helper, corner, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Direction facing = Direction.NORTH;
            BlockState bell = ModBlocks.ENGINE_BELL.get().defaultBlockState().setValue(EngineBellBlock.FACING, facing);
            BlockPos.betweenClosed(corner.offset(-2, -2, -4), corner.offset(4, 4, 2)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            for (int across = 0; across < 3; across++) {
                for (int up = 0; up < 3; up++) {
                    level.setBlock(IrisHatches.offset(corner, facing.getAxis(), across, up), bell, 3);
                }
            }
            helper.runAfterDelay(4, () -> {
                for (int across = 0; across < 3; across++) {
                    for (int up = 0; up < 3; up++) {
                        BellSquares.Place is = place(level, IrisHatches.offset(corner, facing.getAxis(), across, up));
                        helper.assertTrue(new BellSquares.Place(3, across, up).equals(is), "nine bells in a square: at " + across + ", " + up + " is " + is);
                    }
                }
                helper.assertTrue(EngineBellBlock.rows(level, corner, level.getBlockState(corner)) == 3, "with nothing behind it: "
                        + EngineBellBlock.rows(level, corner, level.getBlockState(corner)));
                level.setBlock(corner.offset(2, 2, -2), Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(EngineBellBlock.rows(level, corner, level.getBlockState(corner)) == 2, "with a stone in its third row: "
                        + EngineBellBlock.rows(level, corner, level.getBlockState(corner)));
                level.removeBlock(corner.offset(2, 2, -2), false);
                level.removeBlock(corner.offset(2, 2, 0), false);
                helper.runAfterDelay(4, () -> {
                    helper.assertTrue(new BellSquares.Place(2, 1, 1).equals(place(level, corner.offset(1, 1, 0))) && BellSquares.Place.ALONE.equals(place(level, corner.offset(2, 0, 0)))
                            && BellSquares.Place.ALONE.equals(place(level, corner.offset(0, 2, 0))), "one of nine taken out: " + place(level, corner.offset(1, 1, 0)));
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, corner.getX() + 0.5, corner.getY() + 0.5, corner.getZ() - 3.5);
                    try {
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ENGINE_BELL.get(), 2));
                        // On the east side of the bell beside the hole: it looks the way that one does, and the square is whole.
                        click(player, corner.offset(1, 2, 0), Direction.EAST);
                        helper.assertTrue(new BellSquares.Place(3, 2, 2).equals(place(level, corner.offset(2, 2, 0))) && new BellSquares.Place(3, 0, 0).equals(place(level, corner)),
                                "the ninth put in by hand: " + level.getBlockState(corner.offset(2, 2, 0)));
                        player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                        click(player, corner, Direction.EAST);
                        helper.assertTrue(BellSquares.Place.ALONE.equals(place(level, corner)) && level.getBlockState(corner).getValue(EngineBellBlock.FACING) != facing,
                                "turned by a wrench: " + level.getBlockState(corner));
                    } finally {
                        TestPlayers.remove(player);
                    }
                    helper.runAfterDelay(4, () -> {
                        // The lowest square of two that is left: the two on the bottom row and the two over them.
                        BellSquares.Place is = place(level, corner.offset(2, 1, 0));
                        BlockPos.betweenClosed(corner, corner.offset(2, 2, 0)).forEach(at -> level.removeBlock(at, false));
                        helper.assertTrue(new BellSquares.Place(2, 1, 1).equals(is), "the others, once one of them looks away: " + is);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A thruster that pushes a vessel south lights the bell whose mouth looks north, not the one that looks south, and it goes out with the thruster. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBellGlowsWhileTheVesselIsPushedItsWay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_878_000, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            BlockState bell = ModBlocks.ENGINE_BELL.get().defaultBlockState();
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 2, new Quaterniond(), (at, top) -> {
                at.setBlock(top, ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH), 3);
                at.setBlock(top.east(), bell.setValue(EngineBellBlock.FACING, Direction.NORTH), 3);
                at.setBlock(top.west(), bell.setValue(EngineBellBlock.FACING, Direction.SOUTH), 3);
            });
            ElectricThrusterBlockEntity[] thruster = {null};
            EngineBellBlockEntity[] lit = {null}, dark = {null};
            for (BlockPos at : Ships.blocksOf(level, deck.ship())) {
                if (level.getBlockEntity(at) instanceof ElectricThrusterBlockEntity is) {
                    thruster[0] = is;
                } else if (level.getBlockEntity(at) instanceof EngineBellBlockEntity is) {
                    (level.getBlockState(at).getValue(EngineBellBlock.FACING) == Direction.NORTH ? lit : dark)[0] = is;
                }
            }
            helper.assertTrue(thruster[0] != null && lit[0] != null && dark[0] != null, "the deck has not its thruster and two bells");
            for (int i = 0; i < 100; i++) {
                thruster[0].energy().receiveEnergy(Integer.MAX_VALUE, false);
            }
            BlockPos signal = thruster[0].getBlockPos().above();
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertTrue(lit[0].look().told() == 0, "a bell on a vessel at rest glows: " + lit[0].look().told());
                        level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(lit[0].look().told() == EngineLook.STEPS, "at full thrust the bell is told " + lit[0].look().told() + ", force "
                            + thruster[0].force() + " of " + thruster[0].maxForce()))
                    .thenExecute(() -> {
                        helper.assertTrue(dark[0].look().told() == 0, "the bell that would push the other way glows: " + dark[0].look().told());
                        level.removeBlock(signal, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(lit[0].look().told() == 0, "the thruster is off and the bell is told " + lit[0].look().told()))
                    .thenExecute(() -> deck.remove(level))
                    .thenSucceed();
        });
    }

    private static StrappedTankBlockEntity tank(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StrappedTankBlockEntity tank ? tank : null;
    }

    private static int fill(StrappedTankBlockEntity tank, Fluid fluid, int amount) {
        return tank.handler().fill(new FluidStack(fluid, amount), FluidAction.EXECUTE);
    }

    private static int total(ServerLevel level, BlockPos pos) {
        return tank(level, pos).row().total();
    }

    private static void row(ServerLevel level, BlockPos from, Direction.Axis axis, int length) {
        for (int i = 0; i < length; i++) {
            level.setBlock(from.relative(axis, i), ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState().setValue(StrappedTankBlock.AXIS, axis), 3);
        }
    }

    /**
     * Five pieces in a row hold five times a piece's, through any of them; cut in the middle, each half keeps what it had and takes half of
     * what the broken piece held; and a piece broken off a full tank takes its own with it and no more. No second fluid goes in, a bucket does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRowOfTanksIsOneTank(GameTestHelper helper) {
        BlockPos from = new BlockPos(1_876_000, 80, 0);
        TestAreas.inLoadedArea(helper, from, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            int each = StrappedTankBlockEntity.capacity();
            BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(7, 2, 2)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            row(level, from, Direction.Axis.X, 5);
            level.setBlock(from.above(), ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState(), 3);
            BlockState first = level.getBlockState(from), second = level.getBlockState(from.east());
            helper.assertTrue(!first.getValue(StrappedTankBlock.LOW) && first.getValue(StrappedTankBlock.HIGH) && second.getValue(StrappedTankBlock.LOW)
                    && second.getValue(StrappedTankBlock.HIGH), "the first two of five: " + first + ", " + second);
            IFluidHandler middle = level.getCapability(Capabilities.FluidHandler.BLOCK, from.east(2), Direction.UP);
            helper.assertTrue(middle != null && middle.getTankCapacity(0) == each * 5, "a row of five holds " + (middle == null ? "nothing" : middle.getTankCapacity(0)));
            helper.assertTrue(fill(tank(level, from.east(2)), Fluids.WATER, each * 6) == each * 5 && total(level, from) == each * 5 && total(level, from.above()) == 0,
                    "filled with six pieces' worth: " + total(level, from) + ", and the one standing on it " + total(level, from.above()));
            helper.assertTrue(level.getBlockState(from).getAnalogOutputSignal(level, from) == 15 && level.getBlockState(from.above()).getAnalogOutputSignal(level, from.above()) == 0,
                    "a full tank's comparator reads " + level.getBlockState(from).getAnalogOutputSignal(level, from));
            helper.assertTrue(fill(tank(level, from), Fluids.LAVA, 1000) == 0, "lava went in with water");
            FluidStack out = tank(level, from.east(4)).handler().drain(each * 3, FluidAction.EXECUTE);
            helper.assertTrue(out.is(Fluids.WATER) && out.getAmount() == each * 3 && tank(level, from.east(1)).share().getAmount() == each * 2 / 5, "drained at its end: " + out
                    + ", the second piece has " + tank(level, from.east(1)).share());
            level.removeBlock(from.east(2), false);
            helper.assertTrue(total(level, from) == each && total(level, from.east(4)) == each && !level.getBlockState(from.east()).getValue(StrappedTankBlock.HIGH),
                    "cut in the middle, the halves have " + total(level, from) + " and " + total(level, from.east(4)));
            fill(tank(level, from), Fluids.WATER, each * 2);
            level.removeBlock(from, false);
            helper.assertTrue(total(level, from.east()) == each, "a piece broken off a full tank left " + total(level, from.east()) + " in the other");
            // Between water and lava, an empty piece joins one of them and mixes neither.
            tank(level, from.east(4)).handler().drain(each * 2, FluidAction.EXECUTE);
            fill(tank(level, from.east(4)), Fluids.LAVA, 1500);
            row(level, from.east(2), Direction.Axis.X, 1);
            helper.assertTrue(total(level, from.east()) == each && total(level, from.east(4)) == 1500 && tank(level, from.east(4)).share().is(Fluids.LAVA),
                    "a piece between two fluids: " + total(level, from.east()) + " and " + total(level, from.east(4)));
            // That piece takes what a piece broken beside it held, whichever of the two fluids it was.
            level.removeBlock(from.east(3), false);
            helper.assertTrue(total(level, from.east()) == each, "an empty piece broken out took " + (each - total(level, from.east())));
            BlockPos.betweenClosed(from, from.offset(5, 0, 0)).forEach(at -> level.removeBlock(at, false));
            row(level, from, Direction.Axis.X, 1);
            fill(tank(level, from), Fluids.LAVA, 700);
            row(level, from.east(2), Direction.Axis.X, 1);
            fill(tank(level, from.east(2)), Fluids.WATER, 900);
            row(level, from.east(), Direction.Axis.X, 1);
            level.removeBlock(from.east(2), false);
            helper.assertTrue(tank(level, from).share().is(Fluids.LAVA) && tank(level, from).share().getAmount() == 700 && tank(level, from.east()).share().is(Fluids.WATER)
                    && tank(level, from.east()).share().getAmount() == 900, "lava, an empty piece and water, the water's broken: " + tank(level, from).share() + " and " + tank(level, from.east()).share());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, from.getX() + 0.5, from.getY() + 3.5, from.getZ() + 0.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
                click(player, from.above(), Direction.UP);
                helper.assertTrue(total(level, from.above()) == 1000 && player.getMainHandItem().is(Items.BUCKET), "a bucket on a tank: " + total(level, from.above()) + ", in hand "
                        + player.getMainHandItem());
            } finally {
                TestPlayers.remove(player);
            }
            CompoundTag saved = tank(level, from.above()).saveWithoutMetadata(level.registryAccess());
            StrappedTankBlockEntity loaded = new StrappedTankBlockEntity(from.above(), level.getBlockState(from.above()));
            loaded.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(loaded.share().is(Fluids.WATER) && loaded.share().getAmount() == 1000, "saved and loaded it holds " + loaded.share());
            CompoundTag gone = new CompoundTag(), fluid = new CompoundTag();
            fluid.putString("id", "a_mod_that_is_gone:juice");
            fluid.putInt("amount", 700);
            gone.put("held_fluid", fluid);
            loaded.loadWithComponents(gone, level.registryAccess());
            helper.assertTrue(fill(loaded, Fluids.WATER, 1000) == 0 && fluid.equals(loaded.saveWithoutMetadata(level.registryAccess()).get("held_fluid")),
                    "a gone mod's fluid is not kept as it was: " + loaded.saveWithoutMetadata(level.registryAccess()));
            BlockPos.betweenClosed(from, from.offset(5, 1, 0)).forEach(at -> level.removeBlock(at, false));
            helper.succeed();
        });
    }

    /** Two pieces of a row with different fluids each end in a dome there; an empty piece joins both, and they join again once one fluid is gone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoFluidsInARowHaveADomeBetweenThem(GameTestHelper helper) {
        BlockPos from = new BlockPos(1_900_000, 80, 0);
        TestAreas.inLoadedArea(helper, from, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(3, 1, 1)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            row(level, from, Direction.Axis.X, 1);
            row(level, from.east(2), Direction.Axis.X, 1);
            fill(tank(level, from), Fluids.WATER, 2000);
            fill(tank(level, from.east(2)), Fluids.LAVA, 1000);
            row(level, from.east(), Direction.Axis.X, 1);
            helper.assertTrue(ends(level, from).equals("1 11 1"), "an empty piece between two fluids joins " + ends(level, from));
            fill(tank(level, from), Fluids.WATER, 2000);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(ends(level, from).equals("1 10 0"), "water beside lava: the ends that go on are " + ends(level, from));
                tank(level, from.east(2)).handler().drain(1000, FluidAction.EXECUTE);
                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(ends(level, from).equals("1 11 1"), "with the lava gone, the ends that go on are " + ends(level, from));
                    BlockPos.betweenClosed(from, from.east(2)).forEach(at -> level.removeBlock(at, false));
                    helper.succeed();
                });
            });
        });
    }

    /** For three pieces: the first one's high end, both ends of the second, and the third one's low end; 1 where the tank goes on. */
    private static String ends(ServerLevel level, BlockPos from) {
        BlockState second = level.getBlockState(from.east());
        return bit(level.getBlockState(from).getValue(StrappedTankBlock.HIGH)) + " " + bit(second.getValue(StrappedTankBlock.LOW)) + bit(second.getValue(StrappedTankBlock.HIGH)) + " "
                + bit(level.getBlockState(from.east(2)).getValue(StrappedTankBlock.LOW));
    }

    private static String bit(boolean on) {
        return on ? "1" : "0";
    }

    /** A Sable vessel that takes a tank aboard has every piece's share, and the ground none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTankGoesAboardWithWhatIsInIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_879_000, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 2, new Quaterniond(), (at, top) -> {
                row(at, top.west(), Direction.Axis.X, 3);
                fill(tank(at, top), Fluids.WATER, 7000);
            });
            try {
                List<StrappedTankBlockEntity> aboard = new ArrayList<>();
                for (BlockPos at : Ships.blocksOf(level, deck.ship())) {
                    if (tank(level, at) != null) {
                        aboard.add(tank(level, at));
                    }
                }
                // A vessel lists its blocks in no order: the second along the row is the one to break.
                aboard.sort(java.util.Comparator.comparing(StrappedTankBlockEntity::getBlockPos));
                helper.assertTrue(aboard.size() == 3 && aboard.get(0).row().pieces().size() == 3 && aboard.get(0).row().total() == 7000 && aboard.get(0).row().fluid().is(Fluids.WATER),
                        "aboard: " + aboard.size() + " pieces with " + (aboard.isEmpty() ? 0 : aboard.get(0).row().total()));
                level.destroyBlock(aboard.get(1).getBlockPos(), false);
                helper.assertTrue(aboard.get(0).row().total() + aboard.get(2).row().total() == 7000, "broken aboard, the two ends have " + aboard.get(0).row().total() + " and "
                        + aboard.get(2).row().total());
            } finally {
                deck.remove(level);
            }
            helper.succeed();
        });
    }

    /** An Intake's mouth looks to whoever puts it there, on every face; a wrench turns it and leaves it on its face. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anIntakeLooksToWhoPutItThere(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_877_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 3.5);
            try {
                level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                Block intake = ModBlocks.INTAKE.get();
                for (Direction face : Direction.values()) {
                    BlockPos at = hull.relative(face);
                    level.removeBlock(at, false);
                    // Looking south and a little down: on the north and south faces the mouth looks up.
                    player.setYRot(0);
                    player.setXRot(20);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(intake));
                    click(player, hull, face);
                    BlockState is = level.getBlockState(at);
                    Direction mouth = face.getAxis() == Direction.Axis.Z ? Direction.UP : Direction.NORTH;
                    helper.assertTrue(is.is(intake) && is.getValue(IntakeBlock.FACING) == face && IntakeBlock.mouth(is) == mouth, "on the " + face + " face: " + is);
                    player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                    click(player, at, face);
                    BlockState turned = level.getBlockState(at);
                    helper.assertTrue(turned.getValue(IntakeBlock.FACING) == face && IntakeBlock.mouth(turned).getAxis() != mouth.getAxis(), "a wrench on the " + face + " face: " + turned);
                }
            } finally {
                TestPlayers.remove(player);
                for (Direction face : Direction.values()) {
                    level.removeBlock(hull.relative(face), false);
                }
                level.removeBlock(hull, false);
            }
            helper.succeed();
        });
    }
}
