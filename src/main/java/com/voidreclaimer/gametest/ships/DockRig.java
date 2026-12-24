package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A row for a test of docking: a station with a Docking Clamp, a freighter whose bow touches that clamp and which has a clamp of its own
 * astern, and a shuttle whose bow touches the freighter's. Nothing is docked yet. The freighter carries a barrel, the shuttle a chest. All three
 * lie along z from {@code pos}, the station's Anchor.
 */
public final class DockRig {
    private final GameTestHelper helper;
    public final ServerLevel space;
    private final BlockPos pos;
    public final String station;
    public final String freighter;
    public final String shuttle;

    /** The row built at {@code pos}, in a chunk held for the test. Call it from the test's own first step. */
    public DockRig(GameTestHelper helper, BlockPos pos) {
        this.helper = helper;
        this.space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        this.pos = pos;
        this.station = "vr_test_" + pos.getX() + "_station";
        this.freighter = "vr_test_" + pos.getX() + "_freighter";
        this.shuttle = "vr_test_" + pos.getX() + "_shuttle";
        BlockState clamp = ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH);
        var built = StationRigs.anchorStation(space.getServer(), space, pos, station, 1, (level, top) -> level.setBlockAndUpdate(pos.south(2), clamp));
        helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
        ship(freighter, 3, Blocks.STONE.defaultBlockState(), Blocks.BARREL.defaultBlockState(), clamp);
        ship(shuttle, 6, Blocks.STONE.defaultBlockState(), Blocks.CHEST.defaultBlockState(), Blocks.STONE.defaultBlockState());
    }

    /** Nothing built: a shuttle by the name of {@code shuttle} from another rig, for a piston it has aboard ({@link #push} and those after it). */
    DockRig(GameTestHelper helper, ServerLevel space, String shuttle) {
        this.helper = helper;
        this.space = space;
        this.pos = BlockPos.ZERO;
        this.station = "";
        this.freighter = "";
        this.shuttle = shuttle;
    }

    private void ship(String name, int from, BlockState... row) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int i = 0; i < row.length; i++) {
            BlockPos at = pos.south(from + i);
            space.setBlockAndUpdate(at, row[i]);
            blocks.add(at);
        }
        BlockPos first = blocks.getFirst();
        BlockPos last = blocks.getLast();
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, first, blocks, new BoundingBox3i(first, last));
        helper.assertTrue(ship != null, "no ship from " + first.toShortString());
        ship.setName(name);
    }

    /** The ship named {@code name}, which must be there. */
    public ServerSubLevel ship(String name) {
        ServerSubLevel ship = StationGameTests.shipNamed(space, name);
        helper.assertTrue(ship != null, "no ship named " + name);
        return ship;
    }

    /** The blocks of the ship named {@code name} that are {@code block}, in its plot. */
    public List<BlockPos> all(String name, net.minecraft.world.level.block.Block block) {
        return StationAssembly.blocksOf(space, ship(name)).stream().filter(at -> space.getBlockState(at).is(block)).toList();
    }

    /** The one {@code block} aboard the ship named {@code name}. */
    public BlockPos the(String name, net.minecraft.world.level.block.Block block) {
        List<BlockPos> found = all(name, block);
        helper.assertTrue(found.size() == 1, found.size() + " of " + block + " aboard " + name + ", not one");
        return found.getFirst();
    }

    /**
     * Gives the shuttle, still by itself, a Sticky Mechanical Piston behind its last stone that pushes a gold block up and can pull it in: its pole hangs under it, and a
     * second stone holds it to the shuttle once the pole has gone up into it.
     */
    public void pistonOnTheShuttle() {
        BlockPos last = the(shuttle, Blocks.CHEST).south();
        space.setBlockAndUpdate(last.above(), Blocks.STONE.defaultBlockState());
        space.setBlockAndUpdate(last.south(), com.simibubi.create.AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                .setValue(com.simibubi.create.content.contraptions.piston.PistonExtensionPoleBlock.FACING, Direction.UP));
        space.setBlockAndUpdate(last.south().above(), com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState()
                .setValue(com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock.FACING, Direction.UP));
        space.setBlockAndUpdate(last.south().above(2), Blocks.GOLD_BLOCK.defaultBlockState());
    }

    /** Has the shuttle's piston, aboard the ship named {@code name} now, push its gold block a block out: none of it is a block until it stops. */
    public void push(String name) {
        StationGameTests.pushOut(space, ship(name));
        helper.assertTrue(all(name, Blocks.GOLD_BLOCK).isEmpty(), "the shuttle's piston aboard " + name + " does not push its gold block");
    }

    /** Has the shuttle's piston, a block out aboard the ship named {@code name}, stop there, as one that reaches its end does by itself. */
    public void stopPushing(String name) {
        BlockPos piston = the(name, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.get());
        ((com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity) space.getBlockEntity(piston)).disassemble();
        helper.assertTrue(all(name, Blocks.GOLD_BLOCK).size() == 1, "the shuttle's piston aboard " + name + " did not set its gold block down");
    }

    /** Has the shuttle's piston, out aboard the ship named {@code name}, pull its gold block in again and stop. */
    public void pullIn(String name) {
        BlockPos at = the(name, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.get());
        var piston = (com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity) space.getBlockEntity(at);
        piston.setSpeed(32);
        try {
            piston.assemble();
        } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
            throw new IllegalStateException("the piston can't start: " + e.component.getString());
        }
        helper.assertTrue(all(name, Blocks.GOLD_BLOCK).isEmpty(), "the shuttle's piston aboard " + name + " does not pull its gold block");
        piston.offset = 0;
        piston.setSpeed(0);
        stopPushing(name);
    }

    /** The whole of the shuttle's piston is aboard the shuttle, by itself now, and none of it aboard the ship named {@code from}. */
    public void assertTookItsPiston(String from) {
        var piston = com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.get();
        var head = com.simibubi.create.AllBlocks.MECHANICAL_PISTON_HEAD.get();
        var pole = com.simibubi.create.AllBlocks.PISTON_EXTENSION_POLE.get();
        helper.assertTrue(all(shuttle, Blocks.GOLD_BLOCK).size() == 1 && all(from, Blocks.GOLD_BLOCK).isEmpty(), "the shuttle's gold block stayed with " + from);
        helper.assertTrue(all(shuttle, piston).size() == 1 && all(from, piston).isEmpty(), "the shuttle's piston stayed with " + from);
        // Out, the pole is in the piston and the head is a block; in, the other way round.
        helper.assertTrue(all(shuttle, head).size() + all(shuttle, pole).size() == 1 && all(from, head).isEmpty() && all(from, pole).isEmpty(),
                "the shuttle has " + all(shuttle, head).size() + " heads and " + all(shuttle, pole).size() + " poles of its piston, and " + from + " "
                        + all(from, head).size() + " and " + all(from, pole).size());
    }

    /** Puts a Gantry Carriage behind the shuttle's last stone, still by itself, on two upright Gantry Shafts. */
    public void gantryOnTheShuttle() {
        BlockPos shaft = the(shuttle, Blocks.CHEST).south(2);
        BlockState upright = com.simibubi.create.AllBlocks.GANTRY_SHAFT.getDefaultState()
                .setValue(com.simibubi.create.content.kinetics.gantry.GantryShaftBlock.FACING, Direction.UP);
        space.setBlockAndUpdate(shaft, upright);
        space.setBlockAndUpdate(shaft.above(), upright);
        space.setBlockAndUpdate(shaft.south(), com.simibubi.create.AllBlocks.GANTRY_CARRIAGE.getDefaultState()
                .setValue(com.simibubi.create.content.contraptions.gantry.GantryCarriageBlock.FACING, Direction.SOUTH));
    }

    /** Has the shuttle's carriage, aboard the ship named {@code name}, on its way and a block up, as a shaft would have it. */
    public void rideUp(String name) {
        BlockPos at = the(name, com.simibubi.create.AllBlocks.GANTRY_CARRIAGE.get());
        var gantry = new com.simibubi.create.content.contraptions.gantry.GantryContraption(Direction.UP);
        try {
            helper.assertTrue(gantry.assemble(space, at), "the carriage takes nothing up");
        } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
            throw new IllegalStateException("the carriage can't start: " + e.component.getString());
        }
        gantry.removeBlocksFromWorld(space, BlockPos.ZERO);
        var ride = com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity.create(space, gantry, Direction.UP);
        ride.setPos(at.getX(), at.getY() + 1, at.getZ());
        space.addFreshEntity(ride);
        helper.assertTrue(all(name, com.simibubi.create.AllBlocks.GANTRY_CARRIAGE.get()).isEmpty(), "the carriage aboard " + name + " does not ride");
    }

    /** The clamp aboard {@code name} that is the station's own ({@code own}) or the freighter's, by what stands before its face. */
    public DockingClampBlockEntity clamp(String name, boolean own) {
        for (BlockPos at : all(name, ModBlocks.DOCKING_CLAMP.get())) {
            boolean behindStone = space.getBlockState(at.relative(space.getBlockState(at).getValue(DockingClampBlock.FACING).getOpposite())).is(Blocks.STONE);
            if (behindStone == own && space.getBlockEntity(at) instanceof DockingClampBlockEntity clamp) {
                return clamp;
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("no clamp " + (own ? "of the station" : "of the freighter") + " aboard " + name);
    }

    /** Takes every ship of the row away. */
    public void remove() {
        for (String name : List.of(shuttle, freighter, station)) {
            if (StationGameTests.shipNamed(space, name) != null) {
                StationRigs.remove(space.getServer(), space, pos, name);
            }
        }
    }
}
