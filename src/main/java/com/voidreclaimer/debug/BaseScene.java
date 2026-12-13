package com.voidreclaimer.debug;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.voidreclaimer.compat.cc.BaseSceneComputer;
import com.voidreclaimer.compat.cc.CCCompat;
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
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * {@code scene base} (the owner's ask of 2026-12-12): a player base as one could build it early to mid game, through the real code. A
 * station held by a charged Station Anchor, two decks: below, a power room (the Anchor, a stack of Hull Batteries under a roof of Solar
 * Panels), a machine room (a Crafts &amp; Additions Electric Motor off the batteries turning a Spinner fed from a chest by a hopper, its thread
 * into a chest under it, and an Electrolyzer with a tank of water beside it) and a dock room with a Docking Clamp on the east wall; above,
 * a control room with an Uplink Seat. Docked at the clamp, the {@value #VESSEL_NAME}: a Helm, a Create seat, a Reaction Wheel Gyroscope, a
 * fuelled chemical engine, RCS jets, a charged Jump Drive fed by a Hull Battery, a chest of cargo and, with CC loaded, a computer at its
 * bow with {@code patrol} ({@link BaseSceneComputer}). The player's jump list gets a mark at the station. Built once: building again only
 * goes back to it.
 */
public final class BaseScene {
    public static final String STATION_NAME = "Base Station";
    public static final String VESSEL_NAME = "Base Vessel";
    /** What a new build renames a {@value #VESSEL_NAME} of an earlier one to. */
    public static final String OLD_VESSEL_NAME = "Old Base Vessel";
    /** The clamp, from the scene's origin: on the east wall of the dock room, looking east. */
    public static final BlockPos CLAMP = new BlockPos(7, 1, 0);
    /** The dockmaster computer, from the scene's origin: beside the clamp, to its north (CC only). */
    public static final BlockPos DOCKMASTER = new BlockPos(7, 1, -1);
    /** The vessel's Helm and Jump Drive, from the origin, as built before it docks. */
    public static final BlockPos HELM = new BlockPos(9, 1, 0);
    public static final BlockPos JUMP_DRIVE = new BlockPos(12, -1, 0);
    public static final BlockPos GYROSCOPE = new BlockPos(12, 1, 0);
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
        lines.add(VESSEL_NAME + ", docked at the clamp: Helm, seat, gyroscope, chemical engine and RCS, a charged Jump Drive, a chest of cargo.");
        lines.add("Fly it: sit at the Helm; use the clamp to let it go first. At the Helm, open the jump list to jump, and back to " + STATION_NAME + ".");
        lines.add(!CCCompat.isLoaded() ? "CC: Tweaked is not loaded: no computer aboard, fly it from the Helm."
                : "Or by CC: type patrol on the computer at its bow" + (computerId >= 0 ? " (computer " + computerId + ")" : "")
                        + ": it undocks, flies a loop round the station and docks again; it writes how it went to patrol.log. The computer"
                        + " beside the clamp is the dockmaster: it cuts the clamp's redstone to let the vessel go and powers it to dock.");
        return new Built(view, lines);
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
        List<BlockPos> batteries = List.of(o.offset(-4, 1, 0), o.offset(-4, 1, 1), o.offset(-4, 1, 2), o.offset(-4, 2, 0), o.offset(-4, 3, 0), o.offset(-4, 4, 0));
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
        set(level, o.offset(5, 1, -3), Blocks.CHEST.defaultBlockState());
        // The dockmaster beside the clamp, which powers it for the vessel's patrol (CC only).
        if (CCCompat.isLoaded() && BaseSceneComputer.placeDockmaster(level, o.offset(DOCKMASTER.getX(), DOCKMASTER.getY(), DOCKMASTER.getZ())) >= 0) {
            BaseSceneComputer.placeEnderModem(level, o.offset(DOCKMASTER.getX(), DOCKMASTER.getY() + 1, DOCKMASTER.getZ()));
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
        BlockState hull = Blocks.IRON_BLOCK.defaultBlockState();
        // The keel aft of the Helm, the wings and their tips are Hull Batteries: every jet touches one, as its own buffer is five seconds
        // of full thrust, and the batteries feed the gyroscope and the Jump Drive above and below the keel too.
        BlockState battery = ModBlocks.HULL_BATTERY.get().defaultBlockState();
        List<BlockPos> batteries = new ArrayList<>();
        for (int x = 8; x <= 13; x++) {
            set(level, o.offset(x, 0, 0), x >= 10 ? battery : hull);
            if (x >= 10) {
                batteries.add(o.offset(x, 0, 0));
            }
        }
        // The bow block lands in front of the clamp: the computer, so it touches the clamp while docked; plain hull without CC.
        BlockPos bow = o.offset(8, 1, 0);
        computer[0] = CCCompat.isLoaded() ? BaseSceneComputer.place(level, bow) : -1;
        if (computer[0] < 0) {
            set(level, bow, hull);
        } else {
            BaseSceneComputer.placeEnderModem(level, bow.above());
        }
        set(level, o.offset(HELM.getX(), HELM.getY(), HELM.getZ()), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.WEST));
        set(level, o.offset(11, 1, 0), AllBlocks.SEATS.get(DyeColor.LIGHT_BLUE).get().defaultBlockState());
        set(level, o.offset(GYROSCOPE.getX(), GYROSCOPE.getY(), GYROSCOPE.getZ()), ModBlocks.GYROSCOPE.get().defaultBlockState());
        set(level, o.offset(12, 2, 0), ModBlocks.HULL_BATTERY.get().defaultBlockState());
        BlockPos drive = o.offset(JUMP_DRIVE.getX(), JUMP_DRIVE.getY(), JUMP_DRIVE.getZ());
        set(level, drive, ModBlocks.JUMP_DRIVE.get().defaultBlockState());
        set(level, drive.below(), ModBlocks.HULL_BATTERY.get().defaultBlockState());
        BlockPos cargo = o.offset(12, 0, 1);
        set(level, cargo, Blocks.AIR.defaultBlockState());
        set(level, cargo, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(cargo) instanceof Container hold) {
            hold.setItem(0, new ItemStack(Items.IRON_INGOT, 32));
            hold.setItem(1, new ItemStack(Items.COPPER_INGOT, 32));
            hold.setItem(2, new ItemStack(AllBlocks.SHAFT.get(), 16));
        }
        // The engine takes its shaft from behind, so its motor sits between it and the keel.
        set(level, o.offset(14, 0, 0), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        BlockPos engine = o.offset(15, 0, 0);
        set(level, engine, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        if (level.getBlockEntity(engine) instanceof ChemicalThrusterBlockEntity thruster) {
            thruster.tank().fill(new FluidStack(ModFluids.NEBULITE_PROPELLANT.source().get(), FUEL), IFluidHandler.FluidAction.EXECUTE);
        }
        // A jet each way at the bow and the stern for yaw and pitch, one over and under each stub wing for roll.
        java.util.Map<BlockPos, Direction> jets = new java.util.LinkedHashMap<>();
        for (int x : new int[] {10, 13}) {
            for (Direction way : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN}) {
                jets.put(o.offset(x, 0, 0).relative(way), way);
            }
        }
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
            BlockPos wing = o.offset(11, 0, 0).relative(side);
            set(level, wing, battery);
            batteries.add(wing);
            jets.put(wing.above(), Direction.UP);
            jets.put(wing.below(), Direction.DOWN);
            // A wing tip each side with a jet looking forward: the vessel's thrust astern, which a holdPosition behind it needs.
            BlockPos tip = wing.relative(side);
            set(level, tip, battery);
            batteries.add(tip);
            jets.put(tip.west(), Direction.WEST);
        }
        jets.forEach((jet, way) -> {
            set(level, jet, ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way));
            charge(level, jet, CHARGE);
        });
        batteries.forEach(cell -> charge(level, cell, Integer.MAX_VALUE));
        charge(level, o.offset(12, 2, 0), Integer.MAX_VALUE);
        // The Jump Drive starts full and its battery full, to top it up after a jump. A drive takes only its charge rate a tick from
        // every source, so it is filled through its own saved charge, as a save holding a full drive would load it.
        charge(level, drive.below(), Integer.MAX_VALUE);
        if (level.getBlockEntity(drive) instanceof JumpDriveBlockEntity jump) {
            CompoundTag saved = jump.saveWithoutMetadata(level.registryAccess());
            saved.putLong(JUMP_CHARGE_KEY, jump.capacity());
            jump.loadWithComponents(saved, level.registryAccess());
            jump.setChanged();
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(o.offset(10, 0, 0), level, MOST_BLOCKS, null);
        ServerSubLevel vessel = SubLevelAssemblyHelper.assembleBlocks(level, o.offset(10, 0, 0), gathered.blocks(), gathered.boundingBox());
        if (vessel != null) {
            vessel.setName(VESSEL_NAME);
        }
        return vessel;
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
