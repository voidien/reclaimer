package com.voidreclaimer.debug;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.voidreclaimer.compat.cc.BaseSceneComputer;
import com.voidreclaimer.compat.cc.CCCompat;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.LightStripBlock;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAnchorBlock;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * {@code scene base} (the owner's asks of 2026-12-12 and 2026-12-13): a player base as one could build it early to mid game, through the
 * real code. A station held by a charged Station Anchor, two decks: below, a power room (the Anchor, a stack of Hull Batteries under a roof
 * of Solar Panels), a machine room (a Crafts &amp; Additions Electric Motor off the batteries turning a Spinner fed from a chest by a hopper,
 * its thread into a chest under it, and an Electrolyzer with a tank of water beside it) and a dock room with a Docking Clamp on the east
 * wall and the station's door, an Iris Hatch north of the clamp worked by a computer and two buttons with CC ({@link BaseSceneComputer#DOOR});
 * above, a control room with an Uplink Seat. Docked at the clamp by its nose, the {@value #VESSEL_NAME}: a light-alloy hull with a hatch in
 * its bow wall facing the station's door, a cockpit (the Helm behind bow viewports, a passenger seat, with CC a computer with
 * {@code patrol} and a Vessel Sensor), an iris to the hold (cargo, a charged Jump Drive, the gyroscope), ceiling lights, a fuelled
 * chemical engine astern and RCS jets outside. A Gravity Generator in the floor of each (the station's machine room, the vessel's hold) holds a
 * body to their floors. The player's jump list gets a mark at the station. Built once: building again only goes back
 * to it.
 */
public final class BaseScene {
    public static final String STATION_NAME = "Base Station";
    public static final String VESSEL_NAME = "Base Vessel";
    /** What a new build renames a {@value #VESSEL_NAME} of an earlier one to. */
    public static final String OLD_VESSEL_NAME = "Old Base Vessel";
    /** The clamp, from the scene's origin: on the east wall of the dock room, looking east. */
    public static final BlockPos CLAMP = new BlockPos(7, 1, 0);
    /** The dockmaster computer, from the scene's origin: beside the clamp, to its south (CC only). */
    public static final BlockPos DOCKMASTER = new BlockPos(7, 1, 1);
    /** The station's door, from the origin: the lowest north segment of an Iris Hatch 2 wide and 3 tall in the dock room's east wall (3 tall so a Mech, about 2.2 blocks, walks through), north of the clamp. */
    public static final BlockPos STATION_DOOR = new BlockPos(6, 1, -2);
    /** The door's computer in the wall north of the iris, touching it (a wall block without CC). */
    public static final BlockPos DOOR_COMPUTER = new BlockPos(6, 1, -3);
    /** The door's buttons, each touching the computer and neither touching the iris, so a press is the computer's to answer (CC only). */
    public static final BlockPos INSIDE_BUTTON = new BlockPos(5, 1, -3);
    public static final BlockPos OUTSIDE_BUTTON = new BlockPos(7, 1, -3);
    /** The vessel's hatch, from the origin: an Iris Hatch 2 wide and 3 tall in its bow wall, across a block of space from the station's door when docked. */
    public static final BlockPos SHIP_HATCH = new BlockPos(9, 1, -2);
    /** The iris in the bulkhead between the cockpit and the hold, from the origin: its lowest north segment, 2 wide and 3 tall like the hatch. */
    public static final BlockPos HOLD_DOOR = new BlockPos(12, 1, -2);
    /**
     * The Gravity Generators (the owner's ask of 2026-12-13: a scene with a vessel or a station gives it gravity, so a body stands on its
     * floors), from the origin: each set in a floor facing up with an endless energy source beside it in the floor, its box field over
     * the rooms. The station's, in the machine room, reaches over both decks and out over the porch; the vessel's, in the hold behind
     * the bulkhead, over the cockpit and the hold.
     */
    public static final BlockPos STATION_GRAVITY = new BlockPos(1, 0, 0);
    public static final BlockPos VESSEL_GRAVITY = new BlockPos(13, 0, 0);
    /** The station's field: 15 across x (west wall to the gap before the docked vessel), 8 up (both decks), 9 across z (wall to wall). */
    public static final int[] STATION_FIELD = {15, 8, 9};
    /** The vessel's field: 7 along it (bow wall to stern wall), 4 up (its floor to its roof), 5 across (side wall to side wall). */
    public static final int[] VESSEL_FIELD = {7, 4, 5};
    /** The vessel's nose: the one block of it in front of the clamp, so the ROM's dock brings that block and no other to the clamp. */
    public static final BlockPos NOSE = new BlockPos(8, 1, 0);
    /** The vessel's Helm and Jump Drive, from the origin, as built before it docks. */
    public static final BlockPos HELM = new BlockPos(10, 1, 1);
    public static final BlockPos JUMP_DRIVE = new BlockPos(16, 1, -2);
    public static final BlockPos GYROSCOPE = new BlockPos(15, 1, -2);
    /** The passenger seat beside the computer, to ride along on patrol without taking the Helm. */
    public static final BlockPos PASSENGER_SEAT = new BlockPos(11, 1, 1);
    /** The vessel's computer, beside the Helm (CC only). */
    public static final BlockPos SHIP_COMPUTER = new BlockPos(10, 1, 2);
    /** The release buttons (the owner's answer of 2026-12-13): in the dock room on the wall behind the dockmaster, whose computer it reaches through that wall; in the cockpit on the vessel's computer, which asks the dockmaster over its modem (CC only). */
    public static final BlockPos DOCK_RELEASE_BUTTON = new BlockPos(5, 1, 1);
    public static final BlockPos COCKPIT_RELEASE_BUTTON = new BlockPos(11, 1, 2);
    /** The station's Vessel Sensor under the dockmaster, on a battery of its own: it sees the released vessel leave (CC only). */
    public static final BlockPos DOCK_SENSOR = new BlockPos(7, 0, 1);
    /** The Vessel Sensor in the floor under the computer, which patrol scans with. */
    public static final BlockPos SENSOR = new BlockPos(10, 0, 2);
    /** How long a button holds the station's door open, seconds (the door program's own number). */
    public static final int DOOR_SECONDS = 5;
    public static final BlockPos ANCHOR = new BlockPos(-5, 1, 0);
    public static final BlockPos SPINNER = new BlockPos(-1, 1, 2);
    private static final int FUEL = 4000;
    private static final int CHARGE = 2000;
    private static final int MOST_BLOCKS = 4096;
    /**
     * Ticks between building the vessel and the clamp taking it: past the tick Sable splits the new vessel's plot in, and short, as a vessel
     * assembled against the station drifts off the clamp's cell (a block off after 10 ticks in a client run).
     */
    public static final int DOCK_DELAY_TICKS = 2;
    private static final Object DOCK_KEY = new Object();
    /** The key a Jump Drive keeps its charge under in its saved data ({@code JumpDriveBlockEntity.CHARGE}). */
    private static final String JUMP_CHARGE_KEY = "charge";

    /** What was built, where to look from, and what to tell the player. */
    public record Built(TestScenes.View view, List<String> lines) {}

    private BaseScene() {}

    /** Builds the scene at {@code origin} in deep space, or goes back to it. {@code player} owns the station and gets the jump mark; null in a test. */
    public static Built build(ServerLevel level, BlockPos origin, @Nullable ServerPlayer player) {
        TestScenes.View view = new TestScenes.View(Vec3.atCenterOf(origin).add(22, 9, -22), 45f, 18f);
        boolean built = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .anyMatch(ship -> !ship.isRemoved() && STATION_NAME.equals(ship.getName()));
        List<String> lines = new ArrayList<>();
        int computerId = -1;
        if (!built) {
            // A vessel of an earlier build that flew off its station: renamed, so this build's vessel is the one the name finds.
            SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                    .filter(ship -> !ship.isRemoved() && VESSEL_NAME.equals(ship.getName())).forEach(ship -> ship.setName(OLD_VESSEL_NAME));
            ServerSubLevel station = station(level, origin, player);
            int[] computer = {-1};
            ServerSubLevel vessel = station == null ? null : vessel(level, origin, computer);
            computerId = computer[0];
            if (station != null && vessel != null) {
                // Docked a few ticks later, never in the tick it was assembled: Sable still splits the new vessel's plot that tick, and an
                // emptied ship's plot there crashes the server ("Sub-level assembly attempted inside plot of already removed sub-level").
                long due = level.getGameTime() + DOCK_DELAY_TICKS;
                SceneArrival.whenLoaded(DOCK_KEY, () -> level.getGameTime() >= due, () -> dockVessel(level), () -> {});
                lines.add("Built " + STATION_NAME + " and " + VESSEL_NAME + "; the clamp takes the vessel at once.");
            } else {
                lines.add("Could not assemble " + (station == null ? STATION_NAME : VESSEL_NAME) + ".");
            }
        } else {
            lines.add(STATION_NAME + " stands already: went back to it.");
        }
        if (player != null && level.dimension().equals(ModDimensions.DEEP_SPACE)) {
            boolean marked = JumpMarks.markAt(player, STATION_NAME, ModDimensions.DEEP_SPACE, Vec3.atCenterOf(origin)).isPresent();
            lines.add(marked ? "Marked " + STATION_NAME + " in your jump list." : "Your jump list is full: no mark at the station.");
        }
        lines.add("Station, west to east: power room (Station Anchor, Hull Batteries, Solar Panels on its roof), machine room (Electric Motor, Spinner between two chests, Electrolyzer), dock room with the Docking Clamp on its east wall; above, the control room with an Uplink Seat.");
        lines.add("Gravity: a Gravity Generator in the floor of the station's machine room and one in the vessel's hold keep you on the floors of both, and on the porch outside the station's door.");
        lines.add(VESSEL_NAME + ", docked at the clamp: a cockpit at the bow (Helm, viewports, a seat), an iris aft to the hold (a chest of cargo, the charged Jump Drive, the gyroscope), lights, a chemical engine astern and RCS jets outside.");
        lines.add(!CCCompat.isLoaded()
                ? "Doors: click an iris to open or shut it. The station's door is in the dock room's east wall, north of the clamp; the lever inside beside it holds it open. The vessel's hatch faces it across a block of space."
                : "Doors: the station's door is in the dock room's east wall, north of the clamp. Press a button beside it, inside or out, and its computer opens it for " + DOOR_SECONDS
                        + " seconds; or type door open or door close at that computer. The vessel's hatch faces it across a block of space: click it to open or shut it.");
        lines.add((CCCompat.isLoaded()
                ? "Fly it: press the release button to undock (in the dock room on the wall by the clamp, or in the cockpit on the computer); the clamp is powered again once the vessel is away, so it docks when you come back. Then sit at the Helm."
                : "Fly it: use the clamp to let it go, then sit at the Helm in the cockpit.")
                + " At the Helm, open the jump list to jump, and back to " + STATION_NAME + ".");
        lines.add(!CCCompat.isLoaded() ? "CC: Tweaked is not loaded: no computer aboard, fly it from the Helm."
                : "Or by CC: type patrol on the computer at its bow" + (computerId >= 0 ? " (computer " + computerId + ")" : "")
                        + ": it saves home, undocks, flies a loop round the station (round anything its Vessel Sensor finds in the way) and docks"
                        + " again; it writes how it went to patrol.log. To ride along, sit in the passenger seat, not the Helm: a pilot there takes over. The computer"
                        + " beside the clamp is the dockmaster: the release buttons and patrol ask it to let go, and it powers the clamp again once the vessel is away.");
        return new Built(view, lines);
    }

    /**
     * The station's door: an Iris Hatch 2 wide and 3 tall in the dock room's east wall, a porch of hull round it outside, as tall (the clamp is part of its south
     * side), and with CC a computer north of it running {@code door} with a button inside and out. Each button touches the computer and
     * is fixed to a block that does not touch the iris, so a press reaches the computer and not the iris, which a signal would hold open
     * against the program's close. Without CC that wall block stays, with a lever on it inside that holds the iris open.
     */
    private static void door(ServerLevel level, BlockPos o, BlockState hull) {
        BlockState iris = ModBlocks.IRIS_HATCH.get().defaultBlockState().setValue(IrisHatchBlock.AXIS, Direction.Axis.X);
        BlockPos door = o.offset(STATION_DOOR.getX(), STATION_DOOR.getY(), STATION_DOOR.getZ());
        for (int z = 0; z <= 1; z++) {
            for (int y = 0; y <= 2; y++) {
                set(level, door.offset(0, y, z), iris);
            }
        }
        size(level, door);
        for (int z = -3; z <= 0; z++) {
            set(level, o.offset(7, 0, z), hull);
            set(level, o.offset(7, 4, z), hull);
        }
        for (int y = 2; y <= 3; y++) {
            set(level, o.offset(7, y, -3), hull);
            set(level, o.offset(7, y, 0), hull);
        }
        BlockPos computer = o.offset(DOOR_COMPUTER.getX(), DOOR_COMPUTER.getY(), DOOR_COMPUTER.getZ());
        BlockPos inside = o.offset(INSIDE_BUTTON.getX(), INSIDE_BUTTON.getY(), INSIDE_BUTTON.getZ());
        if (CCCompat.isLoaded() && BaseSceneComputer.placeDoor(level, computer, Direction.WEST) >= 0) {
            set(level, inside, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH));
            set(level, o.offset(OUTSIDE_BUTTON.getX(), OUTSIDE_BUTTON.getY(), OUTSIDE_BUTTON.getZ()),
                    Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR).setValue(ButtonBlock.FACING, Direction.EAST));
        } else {
            set(level, computer, Blocks.WHITE_CONCRETE.defaultBlockState());
            set(level, inside, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.WEST));
        }
    }

    /** Placed by command, an iris doesn't know its size: told it was placed, as a hand would, it works it out ({@code HatchesExhibit}). */
    private static void size(ServerLevel level, BlockPos segment) {
        BlockState state = level.getBlockState(segment);
        state.getBlock().setPlacedBy(level, segment, state, null, ItemStack.EMPTY);
    }

    /**
     * A Gravity Generator set in the floor at {@code at}, facing up, its box field {@code field} (width across x, height, depth across z),
     * its buffer full and Crafts &amp; Additions' endless source beside it to the south, in the floor too, so the field never goes dark.
     */
    private static void gravity(ServerLevel level, BlockPos at, int[] field) {
        net.minecraft.world.level.block.Block endless = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(FrameScenes.ENDLESS_ENERGY);
        if (endless != Blocks.AIR) {
            set(level, at.south(), endless.defaultBlockState());
        }
        set(level, at, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(com.voidreclaimer.station.GravityGeneratorBlock.FACING, Direction.UP));
        if (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
            generator.setBoxShape(true);
            generator.setBox(field[0], field[1], field[2]);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    /**
     * Puts up to {@code amount} FE into the block, as a cable would over many ticks: a store takes only so much each call (a Hull Battery
     * 1,000 FE, a Jump Drive its charge rate), so this gives again until it is full or the amount is in.
     */
    private static void charge(ServerLevel level, BlockPos pos, int amount) {
        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (energy == null) {
            return;
        }
        long left = amount;
        for (int call = 0; call < 100_000 && left > 0; call++) {
            int took = energy.receiveEnergy((int) Math.min(Integer.MAX_VALUE, left), false);
            if (took <= 0) {
                break;
            }
            left -= took;
        }
    }

    /** The station: floor, walls with windows, two decks, its machines, assembled by its Anchor. Null if it did not assemble. */
    @Nullable
    private static ServerSubLevel station(ServerLevel level, BlockPos o, @Nullable ServerPlayer player) {
        BlockState hull = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState window = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        BlockState wall = Blocks.WHITE_CONCRETE.defaultBlockState();
        // The lower deck: floor at 0, rooms 1 to 3, ceiling (the upper deck's floor) at 4.
        for (int x = -6; x <= 6; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean lit = x % 4 == 0 && z % 4 == 0;
                set(level, o.offset(x, 0, z), lit ? lamp : hull);
                set(level, o.offset(x, 4, z), lit ? lamp : hull);
                boolean edge = x == -6 || x == 6 || z == -4 || z == 4;
                boolean partition = x == -2 || x == 3;
                for (int y = 1; y <= 3; y++) {
                    if (edge) {
                        set(level, o.offset(x, y, z), y == 2 && !(x == -6 || x == 6) && Math.abs(x) % 2 == 1 ? window : wall);
                    } else if (partition) {
                        // A doorway through each partition, two high, in the middle.
                        set(level, o.offset(x, y, z), z == 0 && y <= 2 ? Blocks.AIR.defaultBlockState() : wall);
                    } else {
                        set(level, o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        set(level, o.offset(6, 2, 0), window);
        gravity(level, o.offset(STATION_GRAVITY.getX(), STATION_GRAVITY.getY(), STATION_GRAVITY.getZ()), STATION_FIELD);
        // The control room above the machine room: walls 5 to 7, roof at 8, a hatch through its floor.
        for (int x = -2; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean edge = x == -2 || x == 3 || z == -3 || z == 3;
                for (int y = 5; y <= 7; y++) {
                    set(level, o.offset(x, y, z), edge ? (y == 6 ? window : wall) : Blocks.AIR.defaultBlockState());
                }
                set(level, o.offset(x, 8, z), x == 0 && z == 0 ? lamp : hull);
            }
        }
        set(level, o.offset(1, 4, -2), Blocks.AIR.defaultBlockState());
        set(level, o.offset(0, 5, 0), ModBlocks.UPLINK_SEAT.get().defaultBlockState());
        set(level, o.offset(0, 5, 2), Blocks.CHEST.defaultBlockState());
        // The power room: the Anchor, a battery row it touches, a battery stack up to the Solar Panels on the roof.
        set(level, o.offset(ANCHOR.getX(), ANCHOR.getY(), ANCHOR.getZ()), ModBlocks.STATION_ANCHOR.get().defaultBlockState().setValue(StationAnchorBlock.FACING, Direction.EAST));
        List<BlockPos> batteries = new ArrayList<>(List.of(o.offset(-4, 1, 0), o.offset(-4, 1, 1), o.offset(-4, 1, 2), o.offset(-4, 2, 0), o.offset(-4, 3, 0), o.offset(-4, 4, 0)));
        for (BlockPos battery : batteries) {
            set(level, battery, ModBlocks.HULL_BATTERY.get().defaultBlockState());
        }
        for (int x = -6; x <= -3; x++) {
            for (int z = -3; z <= 3; z++) {
                set(level, o.offset(x, 5, z), ModBlocks.SOLAR_PANEL.get().defaultBlockState());
            }
        }
        // The machine room: motor off the batteries, a shaft through the partition, the Spinner fed from above, the Electrolyzer.
        BlockPos motor = o.offset(-3, 1, 2);
        Block electric = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createaddition", "electric_motor"));
        BlockState motorState = electric == Blocks.AIR ? AllBlocks.CREATIVE_MOTOR.get().defaultBlockState() : electric.defaultBlockState();
        if (motorState.hasProperty(BlockStateProperties.FACING)) {
            motorState = motorState.setValue(BlockStateProperties.FACING, Direction.EAST);
        } else if (motorState.hasProperty(DirectionalKineticBlock.FACING)) {
            motorState = motorState.setValue(DirectionalKineticBlock.FACING, Direction.EAST);
        }
        set(level, motor, motorState);
        BlockState shaft = AllBlocks.SHAFT.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        set(level, o.offset(-2, 1, 2), shaft);
        BlockPos spinner = o.offset(SPINNER.getX(), SPINNER.getY(), SPINNER.getZ());
        set(level, spinner, ModBlocks.SPINNER.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, spinner.above(2), Blocks.AIR.defaultBlockState());
        set(level, spinner.above(2), Blocks.CHEST.defaultBlockState());
        set(level, spinner.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        set(level, spinner.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.SOUTH));
        set(level, spinner.below().south(), Blocks.AIR.defaultBlockState());
        set(level, spinner.below().south(), Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(spinner.above(2)) instanceof Container input) {
            for (int slot = 0; slot < 4; slot++) {
                input.setItem(slot, new ItemStack(com.voidreclaimer.registry.ModMaterials.HIGH_PURITY_GRAPHITE.get(), 32));
            }
        }
        set(level, o.offset(0, 1, 2), shaft);
        BlockPos electrolyzer = o.offset(1, 1, 2);
        set(level, electrolyzer, ModBlocks.ELECTROLYZER.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        set(level, electrolyzer.south(), AllBlocks.FLUID_TANK.get().defaultBlockState());
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, electrolyzer.south(), null);
        if (tank != null) {
            tank.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        }
        // The dock room: the clamp outside the east wall, a chest of spare fuel cells for the vessel.
        set(level, o.offset(CLAMP.getX(), CLAMP.getY(), CLAMP.getZ()), ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.EAST));
        set(level, o.offset(5, 1, 3), Blocks.CHEST.defaultBlockState());
        door(level, o, hull);
        // The dockmaster beside the clamp, which powers it for the vessel's patrol (CC only).
        if (CCCompat.isLoaded() && BaseSceneComputer.placeDockmaster(level, o.offset(DOCKMASTER.getX(), DOCKMASTER.getY(), DOCKMASTER.getZ())) >= 0) {
            BaseSceneComputer.placeEnderModem(level, o.offset(DOCKMASTER.getX(), DOCKMASTER.getY() + 1, DOCKMASTER.getZ()));
            // The release button in the dock room, on the wall behind the dockmaster: a press powers that wall, which the dockmaster reads.
            set(level, o.offset(DOCK_RELEASE_BUTTON.getX(), DOCK_RELEASE_BUTTON.getY(), DOCK_RELEASE_BUTTON.getZ()),
                    Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.WEST));
            BlockPos dockSensor = o.offset(DOCK_SENSOR.getX(), DOCK_SENSOR.getY(), DOCK_SENSOR.getZ());
            set(level, dockSensor, ModBlocks.VESSEL_SENSOR.get().defaultBlockState());
            set(level, dockSensor.below(), ModBlocks.HULL_BATTERY.get().defaultBlockState());
            batteries.add(dockSensor.below());
            charge(level, dockSensor, Integer.MAX_VALUE);
        }
        // Charge before assembly: what a block holds moves with it.
        for (BlockPos battery : batteries) {
            charge(level, battery, Integer.MAX_VALUE);
        }
        if (!(level.getBlockEntity(o.offset(ANCHOR.getX(), ANCHOR.getY(), ANCHOR.getZ())) instanceof StationAnchorBlockEntity anchor)) {
            return null;
        }
        charge(level, anchor.getBlockPos(), anchor.energyCapacity());
        anchor.setHoldSwitch(true);
        anchor.setStationName(STATION_NAME);
        anchor.setOwner(player == null ? null : player.getUUID());
        StationAssembly.assemble(anchor);
        return named(level, STATION_NAME);
    }

    /** The vessel, its bow at the clamp's face, assembled and named. Null if Sable would not assemble it. */
    @Nullable
    private static ServerSubLevel vessel(ServerLevel level, BlockPos o, int[] computer) {
        BlockState hull = ModBlocks.HULL.get(HullGrade.LIGHT_ALLOY.name()).block().get().defaultBlockState();
        BlockState viewport = ModBlocks.VIEWPORT.get().defaultBlockState();
        BlockState battery = ModBlocks.HULL_BATTERY.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        // A light-alloy box (then shaped as a ship, {@link #shape}), bow wall at x 9 and stern wall at x 17, walls at z -3 and 3, floor at 0 and roof at 4: inside, 7 long, 5
        // wide and 3 high. Light alloy keeps the mass down for the same jets.
        for (int x = 9; x <= 17; x++) {
            for (int y = 0; y <= 4; y++) {
                for (int z = -3; z <= 3; z++) {
                    boolean shell = x == 9 || x == 17 || y == 0 || y == 4 || z == -3 || z == 3;
                    set(level, o.offset(x, y, z), shell ? hull : air);
                }
            }
        }
        shape(level, o);
        gravity(level, o.offset(VESSEL_GRAVITY.getX(), VESSEL_GRAVITY.getY(), VESSEL_GRAVITY.getZ()), VESSEL_FIELD);
        // The bow wall: the hatch to the north, viewports to fly by beside it; side viewports along the cockpit and the hold.
        BlockPos hatch = o.offset(SHIP_HATCH.getX(), SHIP_HATCH.getY(), SHIP_HATCH.getZ());
        BlockState iris = ModBlocks.IRIS_HATCH.get().defaultBlockState().setValue(IrisHatchBlock.AXIS, Direction.Axis.X);
        for (int z = 0; z <= 1; z++) {
            for (int y = 0; y <= 2; y++) {
                set(level, hatch.offset(0, y, z), iris);
            }
        }
        size(level, hatch);
        for (int y = 1; y <= 3; y++) {
            for (int z = 0; z <= 2; z++) {
                set(level, o.offset(9, y, z), viewport);
            }
        }
        // The hold's sit a row higher, above the swept wings.
        for (int x : new int[] {11, 14}) {
            int y = x == 14 ? 3 : 2;
            set(level, o.offset(x, y, -3), viewport);
            set(level, o.offset(x, y, 3), viewport);
        }
        // The nose, the one block before the bow wall: it lands in the clamp's cell, so the docked hatch faces the station's door.
        set(level, o.offset(NOSE.getX(), NOSE.getY(), NOSE.getZ()), hull);
        // The cockpit: the Helm looking out of the bow viewports, the computer beside it (CC only), a seat.
        set(level, o.offset(HELM.getX(), HELM.getY(), HELM.getZ()), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.WEST));
        BlockPos desk = o.offset(SHIP_COMPUTER.getX(), SHIP_COMPUTER.getY(), SHIP_COMPUTER.getZ());
        computer[0] = CCCompat.isLoaded() ? BaseSceneComputer.place(level, desk) : -1;
        if (computer[0] >= 0) {
            BaseSceneComputer.placeEnderModem(level, desk.above());
            // The cockpit's release button, on the computer's east face: the computer asks the dockmaster to let go.
            set(level, o.offset(COCKPIT_RELEASE_BUTTON.getX(), COCKPIT_RELEASE_BUTTON.getY(), COCKPIT_RELEASE_BUTTON.getZ()),
                    Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST));
        }
        // The passenger seat, to ride along on patrol: a pilot at the Helm takes over from the computer.
        set(level, o.offset(PASSENGER_SEAT.getX(), PASSENGER_SEAT.getY(), PASSENGER_SEAT.getZ()), AllBlocks.SEATS.get(DyeColor.LIGHT_BLUE).get().defaultBlockState());
        // A Vessel Sensor set in the floor under the computer, on a battery under the Helm: patrol scans with it to fly round what is in its way.
        BlockPos sensor = o.offset(SENSOR.getX(), SENSOR.getY(), SENSOR.getZ());
        set(level, sensor, ModBlocks.VESSEL_SENSOR.get().defaultBlockState());
        // A bulkhead between the cockpit and the hold, with an iris in it in line with the hatch, 2 wide and 3 tall like it.
        for (int y = 1; y <= 3; y++) {
            for (int z = -2; z <= 2; z++) {
                set(level, o.offset(12, y, z), hull);
            }
        }
        BlockPos holdDoor = o.offset(HOLD_DOOR.getX(), HOLD_DOOR.getY(), HOLD_DOOR.getZ());
        for (int z = 0; z <= 1; z++) {
            for (int y = 0; y <= 2; y++) {
                set(level, holdDoor.offset(0, y, z), iris);
            }
        }
        size(level, holdDoor);
        // Lights: a strip along the ceiling, through a lamp in the bulkhead, fed by a battery in the stern wall.
        List<BlockPos> batteries = new ArrayList<>();
        for (int x = 10; x <= 16; x++) {
            set(level, o.offset(x, 3, 0), x == 12 ? ModBlocks.HULL_LAMP.get().defaultBlockState()
                    : ModBlocks.LIGHT_STRIP.get().defaultBlockState().setValue(LightStripBlock.FACING, Direction.DOWN));
        }
        batteries.add(o.offset(17, 3, 0));
        batteries.add(sensor.north());
        // The hold: a chest of cargo, the Jump Drive and the gyroscope, each on a battery set in the floor.
        BlockPos cargo = o.offset(16, 1, 2);
        set(level, cargo, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(cargo) instanceof Container hold) {
            hold.setItem(0, new ItemStack(Items.IRON_INGOT, 32));
            hold.setItem(1, new ItemStack(Items.COPPER_INGOT, 32));
            hold.setItem(2, new ItemStack(AllBlocks.SHAFT.get(), 16));
        }
        BlockPos drive = o.offset(JUMP_DRIVE.getX(), JUMP_DRIVE.getY(), JUMP_DRIVE.getZ());
        set(level, drive, ModBlocks.JUMP_DRIVE.get().defaultBlockState());
        set(level, o.offset(GYROSCOPE.getX(), GYROSCOPE.getY(), GYROSCOPE.getZ()), ModBlocks.GYROSCOPE.get().defaultBlockState());
        batteries.add(drive.below());
        batteries.add(o.offset(GYROSCOPE.getX(), GYROSCOPE.getY() - 1, GYROSCOPE.getZ()));
        // The engine astern takes its shaft from behind, so its motor sits between it and the stern wall.
        set(level, o.offset(18, 2, 0), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        BlockPos engine = o.offset(19, 2, 0);
        set(level, engine, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        if (level.getBlockEntity(engine) instanceof ChemicalThrusterBlockEntity thruster) {
            thruster.tank().fill(new FluidStack(ModFluids.NEBULITE_PROPELLANT.source().get(), FUEL), IFluidHandler.FluidAction.EXECUTE);
        }
        // RCS outside, each jet on a Hull Battery set in the hull, as a jet's own buffer is five seconds of full thrust: one each way off
        // the sides, roof and floor near the bow and the stern for yaw and pitch, one over and under a stub wing each side for roll, and a
        // wing tip each side with a jet looking forward, the vessel's thrust astern, which a holdPosition behind it needs.
        java.util.Map<BlockPos, Direction> jets = new java.util.LinkedHashMap<>();
        for (int x : new int[] {10, 16}) {
            for (BlockPos cell : List.of(o.offset(x, 2, -3), o.offset(x, 2, 3), o.offset(x, 4, 0), o.offset(x, 0, 0))) {
                batteries.add(cell);
            }
            jets.put(o.offset(x, 2, -4), Direction.NORTH);
            jets.put(o.offset(x, 2, 4), Direction.SOUTH);
            jets.put(o.offset(x, 5, 0), Direction.UP);
            jets.put(o.offset(x, -1, 0), Direction.DOWN);
        }
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
            BlockPos wall = o.offset(13, 2, 0).relative(side, 3);
            BlockPos wing = wall.relative(side);
            BlockPos tip = wing.relative(side);
            batteries.addAll(List.of(wall, wing, tip));
            jets.put(wing.above(), Direction.UP);
            jets.put(wing.below(), Direction.DOWN);
            jets.put(tip.west(), Direction.WEST);
        }
        batteries.forEach(cell -> set(level, cell, battery));
        jets.forEach((jet, way) -> {
            set(level, jet, ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way));
            charge(level, jet, CHARGE);
        });
        batteries.forEach(cell -> charge(level, cell, Integer.MAX_VALUE));
        charge(level, sensor, Integer.MAX_VALUE);
        // The Jump Drive starts full and its battery full, to top it up after a jump. A drive takes only its charge rate a tick from
        // every source, so it is filled through its own saved charge, as a save holding a full drive would load it.
        if (level.getBlockEntity(drive) instanceof JumpDriveBlockEntity jump) {
            CompoundTag saved = jump.saveWithoutMetadata(level.registryAccess());
            saved.putLong(JUMP_CHARGE_KEY, jump.capacity());
            jump.loadWithComponents(saved, level.registryAccess());
            jump.setChanged();
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(o.offset(13, 0, 0), level, MOST_BLOCKS, null);
        ServerSubLevel vessel = SubLevelAssemblyHelper.assembleBlocks(level, o.offset(13, 0, 0), gathered.blocks(), gathered.boundingBox());
        if (vessel != null) {
            vessel.setName(VESSEL_NAME);
        }
        return vessel;
    }

    /**
     * The vessel's lines, so it reads as a ship and not a box (the owner's undo of 2026-12-13, "less just a box and more of a ship"):
     * its long edges and its bow and stern edges sloped with Light Alloy stairs and the eight corners cut away, a glass canopy over
     * the cockpit, a dorsal fin rising toward the stern, the stub wings swept back in cyan, and a cowling round the engine's motor.
     * Only the outside changes: every room, hatch, seat and machine stays where the scene's tests and programs look for it.
     */
    private static void shape(ServerLevel level, BlockPos o) {
        ModBlocks.HullSet light = ModBlocks.HULL.get(HullGrade.LIGHT_ALLOY.name());
        BlockState stairs = light.stairs().get().defaultBlockState();
        BlockState hull = light.block().get().defaultBlockState();
        BlockState cyan = ModBlocks.HULL.get(HullGrade.CYAN.name()).block().get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        // Long edges: a roof edge is a lower stair rising inward, a keel edge an upper one.
        for (int x = 10; x <= 16; x++) {
            for (int side : new int[] {-3, 3}) {
                Direction in = side < 0 ? Direction.SOUTH : Direction.NORTH;
                set(level, o.offset(x, 4, side), slope(stairs, in, Half.BOTTOM));
                set(level, o.offset(x, 0, side), slope(stairs, in, Half.TOP));
            }
        }
        // Bow and stern edges, across the beam; the corners where three edges meet are cut away.
        for (int z = -2; z <= 2; z++) {
            set(level, o.offset(9, 4, z), slope(stairs, Direction.EAST, Half.BOTTOM));
            set(level, o.offset(9, 0, z), slope(stairs, Direction.EAST, Half.TOP));
            set(level, o.offset(17, 4, z), slope(stairs, Direction.WEST, Half.BOTTOM));
            set(level, o.offset(17, 0, z), slope(stairs, Direction.WEST, Half.TOP));
        }
        for (int x : new int[] {9, 17}) {
            for (int y : new int[] {0, 4}) {
                for (int z : new int[] {-3, 3}) {
                    set(level, o.offset(x, y, z), air);
                }
            }
        }
        // The canopy: roof glass either side of the cockpit's middle line, which holds the ceiling light and a jet's battery.
        BlockState viewport = ModBlocks.VIEWPORT.get().defaultBlockState();
        for (int x = 10; x <= 11; x++) {
            set(level, o.offset(x, 4, -1), viewport);
            set(level, o.offset(x, 4, 1), viewport);
        }
        // The fin, on the roof's middle line ahead of the stern jet, rising toward the stern, its top edge in cyan.
        set(level, o.offset(13, 5, 0), slope(stairs, Direction.EAST, Half.BOTTOM));
        set(level, o.offset(14, 5, 0), hull);
        set(level, o.offset(14, 6, 0), slope(stairs, Direction.EAST, Half.BOTTOM));
        set(level, o.offset(15, 5, 0), hull);
        set(level, o.offset(15, 6, 0), cyan);
        // The wings swept back from the stub wings (their batteries and jets are set later, at x 13).
        for (int side : new int[] {-1, 1}) {
            set(level, o.offset(14, 2, 4 * side), cyan);
            set(level, o.offset(15, 2, 4 * side), cyan);
            set(level, o.offset(14, 2, 5 * side), cyan);
        }
        // The engine's cowling: a ring round the motor between the stern wall and the engine.
        for (int y = 1; y <= 3; y++) {
            for (int z = -1; z <= 1; z++) {
                if (y != 2 || z != 0) {
                    set(level, o.offset(18, y, z), hull);
                }
            }
        }
    }

    private static BlockState slope(BlockState stairs, Direction high, Half half) {
        return stairs.setValue(StairBlock.FACING, high).setValue(StairBlock.HALF, half);
    }

    /** Has the station's clamp take the vessel, whose bow block stands in front of it: {@link DockingClampBlockEntity.Status#FAILED} with either gone. */
    public static DockingClampBlockEntity.Status dockVessel(ServerLevel level) {
        ServerSubLevel station = named(level, STATION_NAME);
        DockingClampBlockEntity clamp = station == null || named(level, VESSEL_NAME) == null ? null : clampOf(level, station);
        return clamp == null ? DockingClampBlockEntity.Status.FAILED : clamp.dock();
    }

    /** The station's Docking Clamp, in its plot; null if it has none. */
    @Nullable
    public static DockingClampBlockEntity clampOf(ServerLevel level, ServerSubLevel station) {
        for (BlockPos block : Ships.blocksOf(level, station)) {
            if (level.getBlockEntity(block) instanceof DockingClampBlockEntity clamp) {
                return clamp;
            }
        }
        return null;
    }

    /** The live ship of that name, or null. */
    @Nullable
    public static ServerSubLevel named(ServerLevel level, String name) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && name.equals(ship.getName())).findFirst().orElse(null);
    }
}
