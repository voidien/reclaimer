package com.voidreclaimer.display;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.machine.CloudSiphonBlockEntity;
import com.voidreclaimer.machine.ElectrolyzerBlockEntity;
import com.voidreclaimer.machine.SpinnerBlockEntity;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.DockCharge;
import com.voidreclaimer.station.DockFill;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.terraform.SpireBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The built-in readout kinds: each one's sampler (reads the world on the server) with its {@link Readouts} formatter. A kind
 * about a machine reads the nearest one within {@code holo.sourceRange} blocks of the projector; with none in reach it shows
 * nothing. A projector on a ship finds what is aboard, because both stand in the ship's plot. A projector pinned to a block
 * ({@link #lines(HoloReadout, Level, BlockPos, BlockPos)}) reads that block only: such a kind shows nothing when the block
 * there is not one it reads, and {@code device} reads the pinned block in place of the projector's neighbours. Every kind whose
 * formatter starts with its title in capitals is made {@code titled}, so a Control Panel row leaves that line out; {@code device} and
 * {@code player} start with a block's or a body's name, which a row keeps.
 */
public final class ReadoutKinds {
    public static final DeferredRegister<HoloReadout<?>> KINDS = DeferredRegister.create(VoidReclaimerRegistries.HOLO_READOUT, VoidReclaimer.MOD_ID);

    /** How far off a {@code player} readout sees a body, in blocks. */
    private static final double BODY_RANGE = 16;

    public static final Supplier<HoloReadout<Readouts.Clock>> CLOCK = KINDS.register("clock",
            () -> new HoloReadout<>((level, pos) -> new Readouts.Clock(level.getGameTime()), Readouts::clock, true));

    public static final Supplier<HoloReadout<Readouts.Helm>> HELM = KINDS.register("helm",
            () -> new HoloReadout<>((level, pos) -> {
                HelmBlockEntity helm = nearest(level, pos, HelmBlockEntity.class);
                if (helm == null) {
                    return null;
                }
                HelmBlockEntity.Readout r = helm.readout();
                return new Readouts.Helm(r.onShip(), r.thrusters(), r.speed(), r.attitude().heading(), r.attitude().pitch(), r.attitude().roll(),
                        r.fuel(), r.fuelCapacity(), r.energy(), r.energyCapacity());
            }, Readouts::helm, true));

    public static final Supplier<HoloReadout<Readouts.Thruster>> THRUSTER = KINDS.register("thruster",
            () -> new HoloReadout<>((level, pos) -> {
                BlockEntity entity = nearest(level, pos, BlockEntity.class, ThrusterLike.class::isInstance);
                if (entity instanceof ChemicalThrusterBlockEntity chemical) {
                    return new Readouts.Thruster(chemical.throttle(), chemical.force(),
                            "Fuel " + chemical.tank().getFluidAmount() + " / " + chemical.tank().getCapacity() + " mB");
                }
                if (entity instanceof ElectricThrusterBlockEntity electric) {
                    return new Readouts.Thruster(electric.throttle(), electric.force(),
                            "Energy " + electric.storedEnergy() + " / " + electric.energy().getMaxEnergyStored() + " FE");
                }
                return null;
            }, Readouts::thruster, true));

    public static final Supplier<HoloReadout<Readouts.Siphon>> SIPHON = KINDS.register("siphon",
            () -> new HoloReadout<>((level, pos) -> {
                CloudSiphonBlockEntity siphon = nearest(level, pos, CloudSiphonBlockEntity.class);
                return siphon == null ? null : new Readouts.Siphon(siphon.density(), siphon.power(), siphon.getSpeed(), count(siphon.inventory()),
                        siphon.state(), siphon.cloudItem() == null ? "" : siphon.cloudItem().getDescription().getString());
            }, Readouts::siphon, true));

    public static final Supplier<HoloReadout<Readouts.Electrolyzer>> ELECTROLYZER = KINDS.register("electrolyzer",
            () -> new HoloReadout<>((level, pos) -> {
                ElectrolyzerBlockEntity machine = nearest(level, pos, ElectrolyzerBlockEntity.class);
                return machine == null ? null : new Readouts.Electrolyzer(machine.progress(), machine.getSpeed(), machine.waterTank().getFluidAmount(),
                        machine.oxygenTank().getFluidAmount(), machine.hydrogenTank().getFluidAmount(), machine.waterTank().getCapacity());
            }, Readouts::electrolyzer, true));

    public static final Supplier<HoloReadout<Readouts.Spinner>> SPINNER = KINDS.register("spinner",
            () -> new HoloReadout<>((level, pos) -> {
                SpinnerBlockEntity machine = nearest(level, pos, SpinnerBlockEntity.class);
                return machine == null ? null : new Readouts.Spinner(machine.progress(), machine.getSpeed(),
                        machine.inventory().getStackInSlot(0).getCount(), machine.inventory().getStackInSlot(1).getCount());
            }, Readouts::spinner, true));

    public static final Supplier<HoloReadout<Readouts.Launch>> LAUNCH = KINDS.register("launch_complex",
            () -> new HoloReadout<>((level, pos) -> {
                LaunchControllerBlockEntity controller = nearest(level, pos, LaunchControllerBlockEntity.class);
                return controller == null ? null : new Readouts.Launch(controller.assembled(), controller.progress(), controller.launches(),
                        controller.getSpeed(), controller.firstPayloadSlot() >= 0);
            }, Readouts::launch, true));

    public static final Supplier<HoloReadout<Readouts.Dyson>> DYSON = KINDS.register("dyson",
            () -> new HoloReadout<>((level, pos) -> {
                DysonSphereData sphere = DysonSphereData.of(level);
                return new Readouts.Dyson(sphere.satellites(), sphere.trusses(), sphere.shellTotal(), sphere.tier(), sphere.shellProgress());
            }, Readouts::dyson, true));

    public static final Supplier<HoloReadout<Readouts.Spire>> SPIRE = KINDS.register("spire",
            () -> new HoloReadout<>((level, pos) -> {
                SpireBlockEntity spire = nearest(level, pos, SpireBlockEntity.class);
                return spire == null ? null : new Readouts.Spire(spire.running(), spire.progress(), spire.pulses(), spire.radius());
            }, Readouts::spire, true));

    public static final Supplier<HoloReadout<Readouts.Core>> BACKUP_CORE = KINDS.register("backup_core",
            () -> new HoloReadout<>((level, pos) -> {
                BackupCoreBlockEntity core = nearest(level, pos, BackupCoreBlockEntity.class);
                return core == null ? null : new Readouts.Core(core.name(), core.charges(), CoreCharging.MAX_CHARGES, core.sunFraction());
            }, Readouts::core, true));

    public static final Supplier<HoloReadout<Readouts.Gravity>> GRAVITY_GENERATOR = KINDS.register("gravity_generator",
            () -> new HoloReadout<>(ReadoutKinds::gravity, Readouts::gravity, true));

    public static final Supplier<HoloReadout<Readouts.Mass>> ARTIFICIAL_MASS = KINDS.register("artificial_mass",
            () -> new HoloReadout<>((level, pos) -> {
                ArtificialMassBlockEntity mass = nearest(level, pos, ArtificialMassBlockEntity.class);
                if (mass == null) {
                    return null;
                }
                var face = mass.pullFace();
                return new Readouts.Mass(mass.stateName(), mass.mass(), mass.gravityPercent(), face == null ? "" : face.getSerializedName(),
                        mass.storedEnergy(), mass.energyCapacity(), mass.energyPerTick());
            }, Readouts::mass, true));

    public static final Supplier<HoloReadout<Readouts.Anchor>> STATION_ANCHOR = KINDS.register("station_anchor",
            () -> new HoloReadout<>((level, pos) -> {
                StationAnchorBlockEntity anchor = nearest(level, pos, StationAnchorBlockEntity.class);
                return anchor == null ? null : new Readouts.Anchor(anchor.stationName(), anchor.state(), anchor.holdSwitch(),
                        anchor.reservePercent(), anchor.stationBlocks(), anchor.maxBlocks(), anchor.storedEnergy(), anchor.energyCapacity(),
                        anchor.energyPerTick(), anchor.holdCostShown(), anchor.losingShown());
            }, Readouts::anchor, true));

    public static final Supplier<HoloReadout<Readouts.Fabricator>> FABRICATOR = KINDS.register("fabricator",
            () -> new HoloReadout<>(ReadoutKinds::fabricator, Readouts::fabricator, true));

    public static final Supplier<HoloReadout<Readouts.ProbeLauncher>> PROBE_LAUNCHER = KINDS.register("probe_launcher",
            () -> new HoloReadout<>(ReadoutKinds::probeLauncher, Readouts::probeLauncher, true));

    public static final Supplier<HoloReadout<Readouts.Monolith>> DATA_MONOLITH = KINDS.register("data_monolith",
            () -> new HoloReadout<>(ReadoutKinds::monolith, Readouts::monolith, true));

    public static final Supplier<HoloReadout<Readouts.StationCore>> STATION_CORE = KINDS.register("station_core",
            () -> new HoloReadout<>(ReadoutKinds::stationCore, Readouts::stationCore, true));

    public static final Supplier<HoloReadout<Readouts.Body>> PLAYER = KINDS.register("player",
            () -> new HoloReadout<>((level, pos) -> {
                Vec3 center = Vec3.atCenterOf(pos);
                Player player = level.players().stream()
                        .filter(candidate -> !candidate.isSpectator() && candidate.distanceToSqr(center) <= BODY_RANGE * BODY_RANGE)
                        .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(center)))
                        .orElse(null);
                if (player == null) {
                    return null;
                }
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                return new Readouts.Body(player.getGameProfile().getName(), player.getHealth(), player.getMaxHealth(),
                        energy.energy(), energy.capacity(), energy.lowPower());
            }, Readouts::body));

    public static final Supplier<HoloReadout<Readouts.Cloud>> CLOUD = KINDS.register("cloud",
            () -> new HoloReadout<>((level, pos) -> {
                // There is no field outside deep space.
                DustField field = DustField.of(level);
                DustField.Sample sample = field == null ? DustField.Sample.NONE : field.sample(Vec3.atCenterOf(pos));
                return sample.inCloud() ? new Readouts.Cloud(sample.cloud().kind().getPath(), sample.density()) : new Readouts.Cloud("", 0);
            }, Readouts::cloud, true));

    public static final Supplier<HoloReadout<Readouts.Device>> DEVICE = KINDS.register("device",
            () -> new HoloReadout<>(ReadoutKinds::device, Readouts::device));

    /**
     * The condition of the vessel the projector stands on (block wear PR 8b, {@link WearCensus}), read at most once a second; off any
     * vessel it says so. A pin changes nothing: a pinned block of the projector's plot is on the same vessel.
     */
    public static final Supplier<HoloReadout<Readouts.Wear>> WEAR = KINDS.register("wear",
            () -> new HoloReadout<>(ReadoutKinds::wear, Readouts::wear, true));

    /** The block the readout being composed is pinned to, or null for the nearest; set only around one composing. */
    private static final ThreadLocal<BlockPos> PINNED = new ThreadLocal<>();

    private ReadoutKinds() {}

    /**
     * The lines a kind shows for the projector at {@code pos}, read from {@code pinned} when that is not null. The pin reaches
     * our own kinds' search for a block; an addon's kind reads as it always does.
     */
    public static List<String> lines(@Nullable HoloReadout<?> kind, Level level, BlockPos pos, @Nullable BlockPos pinned) {
        if (pinned == null) {
            return Readouts.lines(kind, level, pos);
        }
        PINNED.set(pinned.immutable());
        try {
            return Readouts.lines(kind, level, pos);
        } finally {
            PINNED.remove();
        }
    }

    /**
     * The lines {@code kind} reads from the block at {@code block} itself, through its sampler's {@link HoloReadout.Sampler#sampleBlock}
     * with the block pinned: our own kinds read that block only, an addon's kind what its {@code sampleBlock} reads.
     */
    public static <S> List<String> blockLines(HoloReadout<S> kind, Level level, BlockPos block) {
        PINNED.set(block.immutable());
        try {
            S snapshot = kind.sampler().sampleBlock(level, block);
            return snapshot == null ? List.of() : kind.formatter().apply(snapshot);
        } finally {
            PINNED.remove();
        }
    }

    /** The nearest Fabricator (the pinned one when pinned): the job in front, its queue, its output and orders, as its goggles show them. */
    @Nullable
    private static Readouts.Fabricator fabricator(Level level, BlockPos pos) {
        FabricatorBlockEntity fabricator = nearest(level, pos, FabricatorBlockEntity.class);
        if (fabricator == null) {
            return null;
        }
        List<FabricatorJob> jobs = fabricator.jobs();
        FabricatorJob head = jobs.isEmpty() ? null : jobs.get(0);
        return new Readouts.Fabricator(head == null ? "" : head.result().getHoverName().getString(), head == null ? 0 : head.share(),
                fabricator.waitingForRoom(), head != null && !head.isDone() && fabricator.powered(), com.voidreclaimer.Config.FABRICATOR_FE_SPEED.get(),
                jobs.size(), com.voidreclaimer.Config.FABRICATOR_QUEUE.get(), fabricator.itemsToTake(), fabricator.orders().size(),
                fabricator.storedEnergy(), fabricator.energyCapacity());
    }

    /** The nearest Probe Launcher (the pinned one when pinned): ready or what it lacks, its payload and casings, power, reach and aim, as its goggles show them. */
    @Nullable
    private static Readouts.ProbeLauncher probeLauncher(Level level, BlockPos pos) {
        com.voidreclaimer.probe.ProbeLauncherBlockEntity launcher = nearest(level, pos, com.voidreclaimer.probe.ProbeLauncherBlockEntity.class);
        if (launcher == null) {
            return null;
        }
        String missing = launcher.missing();
        ItemStack payload = launcher.payload().getStackInSlot(0);
        BlockPos target = launcher.target();
        return new Readouts.ProbeLauncher(missing == null ? "" : missing, payload.isEmpty() ? "" : payload.getHoverName().getString(),
                launcher.casings().getStackInSlot(0).getCount(), launcher.storedEnergy(), launcher.energyCapacity(), (long) launcher.range(),
                launcher.coilCount(), launcher.blind(), target == null ? "" : target.getX() + " " + target.getY() + " " + target.getZ());
    }

    /**
     * The nearest Data Monolith (the pinned one when pinned): how much of it is left to fill, or its power, trust, houses and archive, as its
     * right-click and its screen show them.
     */
    @Nullable
    private static Readouts.Monolith monolith(Level level, BlockPos pos) {
        com.voidreclaimer.monolith.MonolithBlockEntity monolith = nearest(level, pos, com.voidreclaimer.monolith.MonolithBlockEntity.class);
        if (monolith == null) {
            return null;
        }
        net.minecraft.world.inventory.ContainerData data = monolith.menuData();
        com.voidreclaimer.relic.Archives.State[] states = com.voidreclaimer.relic.Archives.State.values();
        String archive = states[Math.min(data.get(com.voidreclaimer.monolith.MonolithMenu.ARCHIVE_STATE), states.length - 1)].name().toLowerCase(java.util.Locale.ROOT);
        return new Readouts.Monolith(monolith.raised(), com.voidreclaimer.monolith.Monoliths.left(level, monolith.getBlockPos()).size(),
                com.voidreclaimer.monolith.Monoliths.shape(level).cells().size(), monolith.isLit(), monolith.storedEnergy(), monolith.energyCapacity(),
                monolith.energyPerTick(), monolith.trust(), data.get(com.voidreclaimer.monolith.MonolithMenu.HOUSES), monolith.housesAllowed(),
                monolith.villagers(), archive, data.get(com.voidreclaimer.monolith.MonolithMenu.ARCHIVE_PERCENT),
                data.get(com.voidreclaimer.monolith.MonolithMenu.SHARDS), Config.RELIC_SHARDS_A_LOG.get(),
                data.get(com.voidreclaimer.monolith.MonolithMenu.LOGS_READ), data.get(com.voidreclaimer.monolith.MonolithMenu.LOGS_ALL));
    }

    /** The nearest Station Core (the pinned one when pinned): its station's name and size, as its goggles show them, and its chest. */
    @Nullable
    private static Readouts.StationCore stationCore(Level level, BlockPos pos) {
        StationCoreBlockEntity core = nearest(level, pos, StationCoreBlockEntity.class);
        if (core == null) {
            return null;
        }
        ServerSubLevel ship = core.ship();
        return new Readouts.StationCore(core.stationName(), ship != null, ship != null && StationAssembly.isStation(ship), core.stationBlocks(),
                core.maxBlocks(), core.filledSlots(), core.chestSlots(), core.replicatorSpeed(), com.voidreclaimer.Config.STATION_RANGE.get());
    }

    /** The nearest Gravity Generator (the pinned one when pinned): its state as its goggles say it, its field and its power. */
    @Nullable
    private static Readouts.Gravity gravity(Level level, BlockPos pos) {
        GravityGeneratorBlockEntity generator = nearest(level, pos, GravityGeneratorBlockEntity.class);
        if (generator == null) {
            return null;
        }
        boolean box = generator.isBox();
        return new Readouts.Gravity(generator.stateName(), generator.mode().id(), generator.radius(),
                box ? generator.width() : -1, generator.height(), generator.depth(), generator.strength(),
                generator.storedEnergy(), generator.energyCapacity(), generator.energyPerTick());
    }

    /** The wear of the projector's vessel, or null off the server. */
    @Nullable
    private static Readouts.Wear wear(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(server, pos);
        if (ship == null) {
            return new Readouts.Wear(false, 0, 0, 0, 0, List.of());
        }
        WearCensus.Count count = WearCensus.of(server, ship, WearCensus.READOUT_TICKS).count();
        List<Readouts.Missing> missing = count.missing().entrySet().stream()
                .map(each -> new Readouts.Missing(nameOf(each.getKey()), each.getValue())).toList();
        return new Readouts.Wear(true, count.whole(), count.worn(), count.damaged(), count.failing(), missing);
    }

    /**
     * The English name of the block {@code id}, which the server knows (NeoForge gives it every mod's {@code en_us}), as the readout's lines
     * are English made on the server; the id's path for a block it doesn't know, a gone mod's (2026-11-28: a Hull Plate read "Hull plating").
     */
    static String nameOf(net.minecraft.resources.ResourceLocation id) {
        if (BuiltInRegistries.BLOCK.containsKey(id)) {
            String key = BuiltInRegistries.BLOCK.get(id).getDescriptionId();
            if (net.minecraft.locale.Language.getInstance().has(key)) {
                return net.minecraft.locale.Language.getInstance().getOrDefault(key);
            }
        }
        return id.getPath();
    }

    /** The nearest block entity of a type in reach of a projector, or null. */
    @Nullable
    static <T> T nearest(Level level, BlockPos pos, Class<T> type) {
        return nearest(level, pos, type, entity -> true);
    }

    @Nullable
    static <T> T nearest(Level level, BlockPos pos, Class<T> type, java.util.function.Predicate<? super T> test) {
        BlockPos pinned = PINNED.get();
        if (pinned != null) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pinned.getX() >> 4, pinned.getZ() >> 4);
            BlockEntity entity = chunk == null ? null : chunk.getBlockEntities().get(pinned);
            return type.isInstance(entity) && test.test(type.cast(entity)) ? type.cast(entity) : null;
        }
        int range = Config.HOLO_SOURCE_RANGE.get();
        long rangeSqr = (long) range * range;
        T best = null;
        BlockPos bestPos = null;
        double bestDistance = Double.MAX_VALUE;
        // Each loaded chunk's own list, not a cube of lookups: a projector does this twice a second.
        for (int cx = (pos.getX() - range) >> 4; cx <= (pos.getX() + range) >> 4; cx++) {
            for (int cz = (pos.getZ() - range) >> 4; cz <= (pos.getZ() + range) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    double distance = entity.getBlockPos().distSqr(pos);
                    if (distance > rangeSqr || !type.isInstance(entity)) {
                        continue;
                    }
                    T candidate = type.cast(entity);
                    if (test.test(candidate) && (distance < bestDistance
                            || distance == bestDistance && entity.getBlockPos().compareTo(bestPos) < 0)) {
                        best = candidate;
                        bestPos = entity.getBlockPos();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    /**
     * The first block next to the projector, the one below it first, that stores energy or fluid. Works for any mod's block.
     * Pinned, the pinned block, asked with no side first and then from each side.
     */
    @Nullable
    private static Readouts.Device device(Level level, BlockPos pos) {
        BlockPos pinned = PINNED.get();
        if (pinned != null) {
            if (!level.isLoaded(pinned)) {
                return null;
            }
            Readouts.Device any = deviceAt(level, pinned, null);
            for (int i = 0; any == null && i < SIDES.length; i++) {
                any = deviceAt(level, pinned, SIDES[i]);
            }
            return any;
        }
        for (Direction side : SIDES) {
            Readouts.Device found = deviceAt(level, pos.relative(side), side.getOpposite());
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** What the block at {@code at} stores, asked from {@code side} (null for no side), or null when it stores neither. */
    @Nullable
    private static Readouts.Device deviceAt(Level level, BlockPos at, @Nullable Direction side) {
        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
        IFluidHandler fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
        boolean tank = fluid != null && fluid.getTanks() > 0 && !DockFill.isDock(fluid);
        // A way in with no store of its own has nothing to read, as one with no tank. Nor has a Docking Clamp, though turned round it shows its ship's.
        energy = DockCharge.isDock(energy) || energy != null && energy.getMaxEnergyStored() <= 0 && !energy.canExtract() ? null : energy;
        if (energy == null && !tank) {
            return null;
        }
        BlockState state = level.getBlockState(at);
        return new Readouts.Device(state.getBlock().getName().getString(),
                energy == null ? 0 : energy.getEnergyStored(),
                energy == null ? -1 : energy.getMaxEnergyStored(),
                tank ? fluidName(fluid) : "",
                tank ? fluid.getFluidInTank(0).getAmount() : 0,
                tank ? fluid.getTankCapacity(0) : -1);
    }

    private static String fluidName(IFluidHandler handler) {
        return handler.getFluidInTank(0).isEmpty() ? "Empty" : handler.getFluidInTank(0).getHoverName().getString();
    }

    private static final Direction[] SIDES = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};

    private static int count(IItemHandler items) {
        int total = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            total += stack.getCount();
        }
        return total;
    }
}
