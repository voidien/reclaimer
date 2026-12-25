package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.AlarmLightBlock;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.HullLinkBlock;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A room of hull plate with every piece of ship decor that does something (2026-12-25): lockers, a suit rack, shelves, an alarm with its switch, a pair
 * of redstone links that light a lamp, and a landing circle on the floor. World blocks, as the doors of {@link HatchesExhibit} are, so all can be tried
 * in a room that can't drift off.
 */
public final class CrewRoomExhibit implements Exhibit {
    private static final Direction OUT = Direction.NORTH;
    private static final BlockPos LOCKER = new BlockPos(-6, 0, 4);
    private static final BlockPos RACK = new BlockPos(-4, 0, 4);
    private static final BlockPos CRATE = new BlockPos(-2, 0, 4);
    private static final BlockPos PANEL = new BlockPos(3, 1, 4);
    private static final BlockPos ALARM = PANEL.above();
    private static final BlockPos SENDER = new BlockPos(5, 1, 4);
    private static final BlockPos RECEIVER = new BlockPos(7, 1, 4);
    private static final BlockPos CIRCLE = new BlockPos(-3, 0, -2);
    private static final int WIDE = 3;

    @Override
    public String id() {
        return "crew_room";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 10;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-14, -3, -14, 13, 8, 12);
    }

    @Override
    public List<String> label() {
        return List.of("Crew room: ship decor that does something",
                "Lockers and the crate open; put things on",
                "the shelf and the hooks. An empty hand on",
                "the rack swaps your modules for its set",
                "The panel sounds the alarm. The lever by",
                "the first link lights the lamp by the other",
                "Paint on the walls: Stencil, or a Marking");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), Supplies.of("void_reclaimer:stencil", 1), Supplies.of("void_reclaimer:marking", 16), Supplies.of(Items.CYAN_DYE, 4),
                Supplies.of(Items.CLOCK, 1), Supplies.of(Items.SPYGLASS, 1), Supplies.of(Items.IRON_PICKAXE, 1), Supplies.of(Items.APPLE, 4));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(12, 12);
        plan.blocks(blocks());
        plan.then("set the links", at -> {
            for (BlockPos rel : List.of(SENDER, RECEIVER)) {
                if (at.level().getBlockEntity(at.at(rel)) instanceof HullLinkBlockEntity link) {
                    link.setFrequency(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.REDSTONE));
                }
            }
        });
        plan.then("hang a set on the rack", at -> {
            if (at.level().getBlockEntity(at.at(RACK)) instanceof com.voidreclaimer.hull.SuitRackBlockEntity rack) {
                rack.hang(com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DIVER, true).modules().entrySet().stream()
                        .map(worn -> new com.voidreclaimer.body.ModuleSet.Piece(worn.getKey(), worn.getValue())).toList());
            }
        });
    }

    static List<Placed> blocks() {
        List<Placed> out = new ArrayList<>();
        BlockState plate = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
        for (int x = -8; x <= 8; x++) {
            for (int y = 0; y <= 3; y++) {
                out.add(new Placed(new BlockPos(x, y, 5), RECEIVER.south().above().equals(new BlockPos(x, y, 5)) ? Blocks.REDSTONE_LAMP.defaultBlockState() : plate));
            }
        }
        for (int z = 0; z <= 4; z++) {
            for (int y = 0; y <= 3; y++) {
                out.add(new Placed(new BlockPos(-8, y, z), plate));
                out.add(new Placed(new BlockPos(8, y, z), plate));
            }
        }
        out.add(new Placed(LOCKER, facing(ModBlocks.CREW_LOCKER.get())));
        out.add(new Placed(RACK, facing(ModBlocks.SUIT_RACK.get()).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)));
        out.add(new Placed(RACK.above(), facing(ModBlocks.SUIT_RACK.get()).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER)));
        out.add(new Placed(CRATE, ModBlocks.CARGO_CRATE.get().defaultBlockState()));
        out.add(new Placed(CRATE.above(2), facing(ModBlocks.MEDICINE_CABINET.get())));
        out.add(new Placed(new BlockPos(0, 1, 4), facing(ModBlocks.WALL_SHELF.get())));
        out.add(new Placed(new BlockPos(1, 1, 4), facing(ModBlocks.TOOL_HOOKS.get())));
        out.add(new Placed(PANEL, facing(ModBlocks.ALARM_PANEL.get())));
        CompoundTag charged = new CompoundTag();
        charged.putInt("energy", 4_000);
        out.add(new Placed(ALARM, facing(ModBlocks.ALARM_LIGHT.get()), charged));
        out.add(new Placed(SENDER, facing(ModBlocks.HULL_LINK.get()).setValue(HullLinkBlock.RECEIVER, false)));
        out.add(new Placed(RECEIVER, facing(ModBlocks.HULL_LINK.get()).setValue(HullLinkBlock.RECEIVER, true)));
        out.add(new Placed(SENDER.below(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACING, OUT)));
        out.add(new Placed(new BlockPos(3, 0, 0), ModBlocks.TABLE.get().defaultBlockState()));
        out.add(new Placed(new BlockPos(2, 0, 0), ModBlocks.STOOL.get().defaultBlockState()));
        out.add(new Placed(new BlockPos(4, 0, 0), ModBlocks.STOOL.get().defaultBlockState()));
        BlockState sheet = ModBlocks.MARKING.get().defaultBlockState().setValue(MarkingBlock.FACING, Direction.UP);
        for (int down = 0; down < WIDE; down++) {
            for (int across = 0; across < WIDE; across++) {
                CompoundTag painted = new CompoundTag();
                painted.putString("marking", "landing_circle");
                painted.putString("color", "blue"); // white hardly shows on this floor
                painted.putInt("ring_wide", WIDE);
                painted.putInt("ring_across", across);
                painted.putInt("ring_down", down);
                out.add(new Placed(CIRCLE.relative(MarkingBlock.right(sheet), across).relative(MarkingBlock.side(sheet, 2), down), sheet, painted));
            }
        }
        return out;
    }

    /** {@code piece} on the back wall, its front to the room. */
    private static BlockState facing(Block piece) {
        BlockState state = piece.defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, OUT) : state.setValue(FacePieceBlock.FACING, OUT);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = site.level();
        for (Placed piece : blocks()) {
            BlockState is = level.getBlockState(site.at(piece.at()));
            if (!is.is(piece.state().getBlock())) {
                problems.add("no " + piece.state().getBlock() + " at " + site.at(piece.at()).toShortString() + ": " + is);
            }
        }
        if (level.getBlockState(site.at(ALARM)).getValue(AlarmLightBlock.LIT)) {
            problems.add("the alarm sounds with nobody at its panel");
        }
        for (BlockPos rel : List.of(SENDER, RECEIVER)) {
            if (!(level.getBlockEntity(site.at(rel)) instanceof HullLinkBlockEntity link) || !link.frequency(true).is(Items.IRON_INGOT) || !link.frequency(false).is(Items.REDSTONE)) {
                problems.add("the link at " + site.at(rel).toShortString() + " has not its two items");
            }
        }
        if (!(level.getBlockEntity(site.at(RACK)) instanceof com.voidreclaimer.hull.SuitRackBlockEntity rack) || rack.set().isEmpty()) {
            problems.add("no set hangs on the rack at " + site.at(RACK).toShortString());
        }
        if (!(level.getBlockEntity(site.at(CIRCLE)) instanceof MarkingBlockEntity circle) || circle.ring().wide() != WIDE) {
            problems.add("no landing circle at " + site.at(CIRCLE).toShortString());
        }
        return problems;
    }
}
