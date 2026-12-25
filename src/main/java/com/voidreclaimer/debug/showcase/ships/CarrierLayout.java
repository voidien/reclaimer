package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.hull.BridgeConsoleBlock;
import com.voidreclaimer.hull.ColumnPieceBlock;
import com.voidreclaimer.hull.EngineHousingBlock;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.HullHatchBlock;
import com.voidreclaimer.hull.NavLightBlock;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.TrimBlock;
import com.voidreclaimer.hull.TrimLine;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.CrewStationBlock;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.identity.RegistryPlateBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The blocks of the showcase's small carrier and its shuttle ({@link CarrierExhibit}), bow north. The carrier is a hangar behind one big door, a
 * crew room behind that and a bridge on top. Its edges are Wired Hull Plate, one net, so a single Creative Energy block in the crew room feeds
 * every thruster, lamp and light; {@link #unwired} says what the net misses. The hull goes down before the fittings, which hang on it.
 */
final class CarrierLayout {
    /** Where the visitor's Creative Energy block goes: on the hazard plate in the crew room, against the wired wall. */
    static final BlockPos SOCKET = new BlockPos(0, 5, 7);
    static final BlockPos HELM = new BlockPos(0, 11, 4);
    static final BlockPos CREW = new BlockPos(-2, 11, 4);
    /** One block of the hangar's door, and one cradle of its pad. */
    static final BlockPos GATE = new BlockPos(0, 5, -10);
    static final BlockPos PAD = new BlockPos(0, 4, -6);
    /** A block of the carrier to assemble it from. */
    static final BlockPos SEED = new BlockPos(5, 4, 0);
    static final BlockPos SHUTTLE = new BlockPos(0, 7, -16);
    static final BlockPos SHUTTLE_HELM = SHUTTLE.above();
    /** The shuttle's: between its two thrusters. */
    static final BlockPos SHUTTLE_SOCKET = SHUTTLE.north(2);

    private static final int BOW = -10;
    private static final int STERN = 8;
    private static final int SIDE = 5;
    private static final int DECK = 4;
    private static final int ROOF = 10;
    private static final int BRIDGE_ROOF = 14;

    private final Map<BlockPos, BlockState> hull = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> fittings = new LinkedHashMap<>();

    private CarrierLayout() {}

    static CarrierLayout carrier() {
        CarrierLayout out = new CarrierLayout();
        out.shell();
        out.bridge();
        out.wiring();
        out.openings();
        out.inside();
        out.outside();
        out.engines();
        return out;
    }

    /** The hull's blocks, to go down first. */
    List<Placed> hull() {
        return placed(hull);
    }

    /** What hangs on the hull or stands in it. */
    List<Placed> fittings() {
        return placed(fittings);
    }

    /** How many of the carrier's blocks are {@code block}. */
    int count(Block block) {
        return (int) java.util.stream.Stream.concat(hull.values().stream(), fittings.values().stream()).filter(state -> state.is(block)).count();
    }

    private static List<Placed> placed(Map<BlockPos, BlockState> blocks) {
        List<Placed> out = new ArrayList<>();
        blocks.forEach((at, state) -> out.add(new Placed(at, state)));
        return out;
    }

    /** The box: tread plates to walk on, a dark belly under them, steel walls and roof, and a padded wall between the hangar and the crew room. */
    private void shell() {
        fill(-SIDE, DECK, BOW, SIDE, DECK, STERN, plate(HullGrade.TREAD));
        fill(-3, DECK - 1, BOW + 1, 3, DECK - 1, STERN - 1, plate(HullGrade.DARK));
        for (int side : new int[] {-SIDE, SIDE}) {
            fill(side, DECK + 1, BOW, side, ROOF - 1, STERN, plate(HullGrade.STEEL));
            fill(side, 7, -7, side, 8, -2, ModBlocks.VIEWPORT.get().defaultBlockState());
        }
        fill(-4, DECK + 1, STERN, 4, ROOF - 1, STERN, plate(HullGrade.STEEL));
        fill(-SIDE, ROOF, BOW, SIDE, ROOF, STERN, plate(HullGrade.STEEL));
        fill(-4, DECK + 1, 0, 4, ROOF - 1, 0, plate(HullGrade.PADDED));
        fill(-4, DECK, BOW + 1, 4, DECK, BOW + 1, plate(HullGrade.HAZARD));
        fill(-2, DECK, -8, 2, DECK, -4, ModBlocks.HANGAR_CRADLE.get().defaultBlockState());
        hull.put(SOCKET.below(), plate(HullGrade.HAZARD));
        for (int z = 2; z <= 6; z += 2) {
            for (int side : new int[] {-SIDE, SIDE}) {
                hull.put(new BlockPos(side, 6, z), ModBlocks.PORTHOLE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
        }
    }

    /** The bridge on the roof over the crew room: windows ahead, portholes at the sides. */
    private void bridge() {
        fill(-2, ROOF, 2, 2, ROOF, STERN - 1, plate(HullGrade.TREAD));
        for (int side : new int[] {-3, 3}) {
            fill(side, ROOF + 1, 1, side, BRIDGE_ROOF - 1, STERN, plate(HullGrade.STEEL));
            hull.put(new BlockPos(side, 12, 3), ModBlocks.PORTHOLE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        fill(-2, ROOF + 1, 1, 2, ROOF + 1, 1, plate(HullGrade.STEEL));
        fill(-2, ROOF + 2, 1, 2, BRIDGE_ROOF - 1, 1, ModBlocks.VIEWPORT.get().defaultBlockState());
        fill(-2, ROOF + 1, STERN, 2, BRIDGE_ROOF - 1, STERN, plate(HullGrade.STEEL));
        fill(-2, BRIDGE_ROOF, 1, 2, BRIDGE_ROOF, STERN, plate(HullGrade.STEEL));
    }

    /** One net of Wired Hull Plate along the hull's edges, up the back wall and round the bridge's roof, and the lamps that touch it. */
    private void wiring() {
        BlockState wired = ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState();
        for (int y : new int[] {DECK, ROOF}) {
            fill(-SIDE, y, BOW, SIDE, y, BOW, wired);
            fill(-SIDE, y, STERN, SIDE, y, STERN, wired);
            fill(-SIDE, y, BOW, -SIDE, y, STERN, wired);
            fill(SIDE, y, BOW, SIDE, y, STERN, wired);
        }
        for (int side : new int[] {-SIDE, SIDE}) {
            fill(side, DECK, BOW, side, ROOF, BOW, wired);
            fill(side, DECK, STERN, side, ROOF, STERN, wired);
        }
        fill(-4, 5, STERN, 4, 6, STERN, wired);
        BlockState lamp = ModBlocks.HULL_LAMP.get().defaultBlockState();
        for (int side : new int[] {-1, 1}) {
            fill(3 * side, 7, STERN, 3 * side, BRIDGE_ROOF, STERN, wired);
            fill(3 * side, BRIDGE_ROOF, 1, 3 * side, BRIDGE_ROOF, STERN, wired);
            for (int z : new int[] {-8, -5, -2, 3, 6}) {
                hull.put(new BlockPos(4 * side, ROOF, z), lamp);
            }
            hull.put(new BlockPos(2 * side, BRIDGE_ROOF, 4), lamp);
        }
    }

    /** The hangar's one big door, the doors to the crew room and the roof, and the hatch up to the bridge. */
    private void openings() {
        BlockState gate = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z)
                .setValue(SlidingHatchBlock.SLIDE, Direction.UP);
        fill(-4, DECK + 1, BOW, 4, ROOF - 1, BOW, gate);
        hull.put(new BlockPos(-3, 7, 0), ModBlocks.VIEWPORT.get().defaultBlockState());
        hull.put(new BlockPos(3, 7, 0), ModBlocks.VIEWPORT.get().defaultBlockState());
        door(new BlockPos(0, DECK + 1, 0), Direction.SOUTH);
        door(new BlockPos(-3, ROOF + 1, 6), Direction.EAST);
        hull.put(new BlockPos(2, ROOF, STERN - 1), ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, Direction.UP)
                .setValue(HullHatchBlock.HINGE, Direction.NORTH));
    }

    private void door(BlockPos at, Direction facing) {
        BlockState door = ModBlocks.HULL_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, facing);
        hull.put(at, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        hull.put(at.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** The crew room's rails, trays, rungs and gyroscopes, and the bridge's desk and two seats. */
    private void inside() {
        for (int z = 1; z < STERN; z++) {
            if (z < STERN - 1) {
                fittings.put(new BlockPos(-4, 7, z), face(ModBlocks.GRAB_RAIL.get(), Direction.EAST, true));
                fittings.put(new BlockPos(4, 7, z), face(ModBlocks.GRAB_RAIL.get(), Direction.WEST, true));
            }
            fittings.put(new BlockPos(-3, ROOF - 1, z), face(ModBlocks.CABLE_TRAY.get(), Direction.DOWN, false));
            fittings.put(new BlockPos(3, ROOF - 1, z), face(ModBlocks.CABLE_TRAY.get(), Direction.DOWN, false));
        }
        for (int y = DECK + 1; y < ROOF; y++) {
            fittings.put(new BlockPos(2, y, STERN - 1), face(ModBlocks.HULL_RUNGS.get(), Direction.NORTH, false));
        }
        fittings.put(new BlockPos(-4, DECK + 1, STERN - 1), ModBlocks.GYROSCOPE.get().defaultBlockState());
        fittings.put(new BlockPos(4, DECK + 1, STERN - 1), ModBlocks.GYROSCOPE.get().defaultBlockState());
        for (int x = -2; x <= 2; x++) {
            fittings.put(new BlockPos(x, ROOF + 1, 2), ModBlocks.BRIDGE_CONSOLE.get().defaultBlockState().setValue(BridgeConsoleBlock.FACING, Direction.SOUTH));
        }
        fittings.put(HELM, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH));
        fittings.put(CREW, ModBlocks.CREW_STATION.get().defaultBlockState().setValue(CrewStationBlock.FACING, Direction.NORTH));
    }

    /** Railings round the hangar's roof, a mast and a dish, radiators, landing legs, the name on both sides, and the lights. */
    private void outside() {
        for (int z = BOW + 2; z <= STERN - 2; z++) {
            fittings.put(new BlockPos(-SIDE, ROOF + 1, z), railing(TrimLine.WEST));
            fittings.put(new BlockPos(SIDE, ROOF + 1, z), railing(TrimLine.EAST));
        }
        for (int x = -4; x <= 4; x++) {
            fittings.put(new BlockPos(x, ROOF + 1, BOW), railing(TrimLine.NORTH));
        }
        column(ModBlocks.ANTENNA_MAST.get(), new BlockPos(-2, BRIDGE_ROOF + 1, 7), Direction.UP, 3);
        fittings.put(new BlockPos(1, BRIDGE_ROOF + 1, 5), face(ModBlocks.ANTENNA_DISH.get(), Direction.UP, false));
        for (int side : new int[] {-1, 1}) {
            Direction out = side < 0 ? Direction.WEST : Direction.EAST;
            for (int z = 1; z <= 6; z++) {
                fittings.put(new BlockPos(6 * side, 8, z), face(ModBlocks.RADIATOR_PANEL.get(), out, false));
                fittings.put(new BlockPos(6 * side, 9, z), face(ModBlocks.RADIATOR_PANEL.get(), out, false));
            }
            column(ModBlocks.LANDING_LEG.get(), new BlockPos(4 * side, DECK - 1, -6), Direction.DOWN, 2);
            column(ModBlocks.LANDING_LEG.get(), new BlockPos(4 * side, DECK - 1, 5), Direction.DOWN, 2);
            for (int z = -7; z <= -3; z++) {
                fittings.put(new BlockPos(6 * side, 5, z), ModBlocks.REGISTRY_PLATE.get().defaultBlockState().setValue(RegistryPlateBlock.FACING, out));
            }
            // Red to port and green to starboard, as every ship has them.
            fittings.put(new BlockPos(6 * side, ROOF, -7), light(out, side < 0 ? DyeColor.RED : DyeColor.GREEN));
        }
        fittings.put(new BlockPos(3, BRIDGE_ROOF + 1, STERN), light(Direction.UP, DyeColor.WHITE).setValue(NavLightBlock.FLASHING, true));
    }

    /** A railing on the deck with this one line; its lines are {@link TrimLine}'s own properties, not the game's of the same names. */
    private static BlockState railing(TrimLine only) {
        BlockState state = ModBlocks.DECK_RAILING.get().defaultBlockState().setValue(TrimBlock.FACING, Direction.UP);
        for (TrimLine line : TrimLine.values()) {
            state = state.setValue(line.property(), line == only);
        }
        return state;
    }

    private void column(Block piece, BlockPos from, Direction way, int length) {
        for (int i = 0; i < length; i++) {
            fittings.put(from.relative(way, i), piece.defaultBlockState().setValue(ColumnPieceBlock.FACING, way).setValue(ColumnPieceBlock.END, i == length - 1));
        }
    }

    private static BlockState light(Direction out, DyeColor color) {
        return ModBlocks.NAV_LIGHT.get().defaultBlockState().setValue(BlockStateProperties.FACING, out).setValue(ShipLightBlock.COLOR, color);
    }

    /** Eight Ion Thrusters astern in two housings, and pairs of RCS jets at the hull's corners, eight for each of the other five ways. */
    private void engines() {
        for (int side : new int[] {-1, 1}) {
            for (int x = 2; x <= 5; x++) {
                for (int y = DECK; y <= 7; y++) {
                    boolean engine = (x == 3 || x == 4) && (y == 5 || y == 6);
                    fittings.put(new BlockPos(x * side, y, STERN + 1), engine ? ion(Direction.SOUTH)
                            : ModBlocks.ENGINE_HOUSING.get().defaultBlockState().setValue(EngineHousingBlock.FACING, Direction.SOUTH));
                }
            }
            for (int z : new int[] {BOW, BOW + 1, STERN - 1, STERN}) {
                jet(new BlockPos(SIDE * side, ROOF, z), Direction.UP);
                jet(new BlockPos(SIDE * side, DECK, z), Direction.DOWN);
                jet(new BlockPos(SIDE * side, ROOF, z), side < 0 ? Direction.WEST : Direction.EAST);
                jet(new BlockPos(SIDE * side, DECK, z), side < 0 ? Direction.WEST : Direction.EAST);
            }
            for (int y = DECK; y <= ROOF; y += 2) {
                jet(new BlockPos(SIDE * side, y, BOW), Direction.NORTH);
            }
        }
    }

    private void jet(BlockPos on, Direction way) {
        fittings.put(on.relative(way), rcs(way));
    }

    /**
     * The shuttle: a Helm on a wired deck of 3 by 3, jets round it and two thrusters behind, 5 by 5 in all, which is the pad's size. Its bow is
     * south, at the hangar's door.
     */
    static List<Placed> shuttle() {
        List<Placed> out = new ArrayList<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                out.add(new Placed(SHUTTLE.offset(x, 0, z), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState()));
            }
        }
        for (int side : new int[] {-1, 1}) {
            Direction way = side < 0 ? Direction.WEST : Direction.EAST;
            out.add(new Placed(SHUTTLE.offset(side, 0, -2), ion(Direction.NORTH)));
            out.add(new Placed(SHUTTLE.offset(side, 0, 2), rcs(Direction.SOUTH)));
            out.add(new Placed(SHUTTLE.offset(2 * side, 0, 0), rcs(way)));
            out.add(new Placed(SHUTTLE.offset(side, 1, -1), rcs(Direction.UP)));
            out.add(new Placed(SHUTTLE.offset(side, -1, 0), rcs(Direction.DOWN)));
        }
        out.add(new Placed(SHUTTLE_HELM, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.SOUTH)));
        out.add(new Placed(SHUTTLE.offset(0, 1, -1), ModBlocks.GYROSCOPE.get().defaultBlockState()));
        return out;
    }

    /** The power users among {@code blocks} that no wired plate joined to one beside {@code socket} touches: none, or a visitor's block leaves them dark. */
    static List<String> unwired(List<Placed> blocks, BlockPos socket) {
        Map<BlockPos, BlockState> at = new LinkedHashMap<>();
        blocks.forEach(placed -> at.put(placed.at(), placed.state()));
        Set<BlockPos> net = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>(List.of(socket));
        while (!open.isEmpty()) {
            BlockPos from = open.poll();
            for (Direction way : Direction.values()) {
                BlockPos next = from.relative(way);
                BlockState there = at.get(next);
                if (there != null && there.is(ModBlocks.WIRED_HULL_PLATE.get()) && net.add(next)) {
                    open.add(next);
                }
            }
        }
        Set<Block> users = Set.of(ModBlocks.ION_THRUSTER.get(), ModBlocks.RCS_THRUSTER.get(), ModBlocks.GYROSCOPE.get(), ModBlocks.HULL_LAMP.get(), ModBlocks.NAV_LIGHT.get());
        List<String> out = new ArrayList<>();
        at.forEach((pos, state) -> {
            if (users.contains(state.getBlock()) && java.util.Arrays.stream(Direction.values()).noneMatch(way -> net.contains(pos.relative(way)))) {
                out.add(state.getBlock().getName().getString() + " at " + pos.toShortString() + " touches no wired plate");
            }
        });
        return out;
    }

    private static BlockState ion(Direction exhaust) {
        return ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, exhaust);
    }

    private static BlockState rcs(Direction way) {
        return ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way);
    }

    private static BlockState plate(HullGrade grade) {
        return ModBlocks.HULL.get(grade.name()).block().get().defaultBlockState();
    }

    private static BlockState face(Block piece, Direction out, boolean across) {
        return piece.defaultBlockState().setValue(FacePieceBlock.FACING, out).setValue(FacePieceBlock.ACROSS, across);
    }

    private void fill(int x, int y, int z, int toX, int toY, int toZ, BlockState state) {
        BlockPos.betweenClosed(x, y, z, toX, toY, toZ).forEach(at -> hull.put(at.immutable(), state));
    }
}
