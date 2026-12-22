package com.voidreclaimer.terraform;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.dyson.MirroredLight;
import com.voidreclaimer.api.event.SpirePulseCostEvent;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.terraform.TerraformProfile;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.earth.UnrestoredGround;
import com.voidreclaimer.machine.MachineMath;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A Terraforming Spire, the controller of its tower ({@link SpireAssembly}), and its Genesis Pulse: a square wave that
 * sweeps out from the tower's centre over {@code duration} ticks, rewriting each ring's blocks as it passes by the
 * {@code void_reclaimer:restored} profile, then rewriting the biome of the whole area and resending its chunks. A tower's
 * pulse stops at the edges of the {@link Sectors sector} it stands in, however far from the middle, and restores that
 * sector when it ends. A pulse in progress is saved with the block and carries on after a reload, whatever happens to the
 * tower. The tower is drawn from this block entity (GeckoLib, {@code geo/entity/spire_tower.geo.json}).
 *
 * <p>A pulse is paid for. Firing checks the cost and starts a charge, which needs the shaft turning all the way; the cost
 * (catalysts from the one slot, Purified Water, Bio-Nutrient Slurry and oxygen from the tanks) is taken when the charge ends and
 * the wave leaves, so nothing is spent on a charge that does not finish. Automation only puts things in ({@link #items()},
 * {@link #fluids()}).
 */
public class SpireBlockEntity extends KineticBlockEntity implements GeoBlockEntity, com.voidreclaimer.machine.MachineGoggles.Readout, net.minecraft.world.Clearable,
        com.voidreclaimer.registry.KeepsUnread {
    public enum Start {
        STARTED, BUSY, WRONG_WORLD, NOT_ASSEMBLED, OFF_PLANET, SECTOR_RESTORED, NO_PROFILE, NO_CATALYST, NO_WATER, NO_SLURRY, NO_ROTATION,
        /** Another tower in the same sector is charging or pulsing: one tower at work per sector, so one pays for it. */
        SECTOR_BUSY,
        /** Short of oxygen, the third input (oxygen, 2026-11-19); last, so the earlier keys keep their order. */
        NO_OXYGEN;

        /** The name scripts and lang keys use. */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How often an assembled tower checks its frame and column. */
    static final int CHECK_TICKS = 20;

    /** Particle points along each ring: the corners and the edge middles. */
    private static final int[][] RING_POINTS = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};

    /** The key its catalyst slot is saved under, and what it kept as saved there is carried under (L134). */
    private static final String CATALYST = "catalyst";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.void_reclaimer.spire_tower.idle");
    /** The petals open and the emitter swells, and stay so until the charge is paid or stopped: the pose the pulse starts in. */
    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlayAndHold("animation.void_reclaimer.spire_tower.charge");
    private static final RawAnimation PULSE = RawAnimation.begin().thenLoop("animation.void_reclaimer.spire_tower.pulse");
    /** Ticks the tower takes to go from one of them to the next, so no petal jumps. */
    private static final int TURN_TICKS = 10;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ItemStackHandler catalyst = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.SPIRE_CATALYSTS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * The catalyst slot's saved stacks it can't read whole (a gone mod's item or component), kept as saved and written back after the
     * slot's own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a client.
     */
    private java.util.List<CompoundTag> keptCatalyst = java.util.List.of();
    private final FluidTank water = tank(ModTags.SPIRE_WATER);
    private final FluidTank slurry = tank(ModTags.SPIRE_SLURRY);
    /** Oxygen, any fluid of {@code #void_reclaimer:spire/oxygen} (the Oxygen Calls page, 2026-11-19: the Greenhouse's and the Electrolyzer's alike). */
    private final FluidTank oxygen = tank(ModTags.SPIRE_OXYGEN);
    private final IItemHandler itemHandler = new ItemHandler();
    private final IFluidHandler fluidHandler = new FluidHandler();
    /** A charge is under way; {@link #charge} counts ticks at the reference speed. */
    private boolean charging;
    private float charge;
    private boolean assembled;
    private int checkIn;
    /** Ticks into the pulse; -1 when idle. */
    private int elapsed = -1;
    private int radius;
    private int duration;
    private int pulses;
    /** Where the running pulse sweeps out from: the tower's centre, or this block for a pulse saved before towers. */
    private BlockPos pulseCentre;
    /** The sector the running pulse is restoring, or {@link Sectors#NONE} for one that only rewrites its square. */
    private int sector = Sectors.NONE;
    /** How many chunks the last finished pulse resent. Not saved. */
    private int lastChunksResent;

    public SpireBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        pulseCentre = pos;
    }

    public SpireBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SPIRE.get(), pos, state);
    }

    /** The way the tower stands from the Spire. */
    public Direction facing() {
        return getBlockState().getValue(HorizontalKineticBlock.HORIZONTAL_FACING);
    }

    /** Whether the frame was complete and the column filled the last time the tower was assembled. */
    public boolean assembled() {
        return assembled;
    }

    void setAssembled(boolean value) {
        if (assembled == value) {
            return;
        }
        assembled = value;
        checkIn = 0;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean running() {
        return elapsed >= 0;
    }

    /** Whether the tower is charging for a pulse. */
    public boolean charging() {
        return charging;
    }

    /**
     * Whether the charge is full and held: another tower in this sector is pulsing, so this one waits without paying. It pays when that
     * pulse ends, or not at all if that pulse restored the sector. Server side; a client reads it from the goggles.
     */
    public boolean waiting() {
        return charging && charge >= Config.SPIRE_CHARGE_TICKS.get() && level instanceof ServerLevel server && sector() != Sectors.NONE
                && otherAtWork(server, sector(), true);
    }

    /**
     * Whether another tower in {@code sector} is pulsing over it, or with {@code pulsingOnly} false also charging there. A pulse holds
     * its sector by the level's saved claim ({@link Spires#heldByOther}), so one in an unloaded chunk counts. A charge counts only in a
     * loaded chunk ({@link Spires}' list, which keeps a pulsing tower even once its frame falls), and each tower is read live, so a
     * stale row never holds a sector. A pulse counts by the sector it restores, so a debug pulse that names none holds nothing.
     */
    private boolean otherAtWork(ServerLevel server, int sector, boolean pulsingOnly) {
        if (Spires.heldByOther(server, sector, worldPosition)) {
            return true;
        }
        for (SpireList.Entry entry : Spires.of(server).spires()) {
            if (entry.sector() != sector || entry.pos().equals(worldPosition) || !server.isLoaded(entry.pos())) {
                continue;
            }
            if (server.getBlockEntity(entry.pos()) instanceof SpireBlockEntity other && !other.isRemoved()
                    && (other.running() ? other.sector == sector : !pulsingOnly && other.charging && other.sector() == sector)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lists the tower as soon as its chunk loads, so a tower that was charging or pulsing holds its sector before its first tick. The
     * saved claim is put right by what the block says: a pulse saved before claims, or whose claim a crash lost, takes its sector, and
     * a Spire that is not pulsing over a sector holds none.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        Spires.note(this);
        if (level instanceof ServerLevel server) {
            syncClaim(server);
        }
    }

    /** The sector the running pulse restores, or {@link Sectors#NONE}: idle, or a pulse that only rewrites its square. */
    public int pulseSector() {
        return running() ? sector : Sectors.NONE;
    }

    /** Makes the level's saved claim say what this Spire is doing: it holds the sector its pulse restores, and nothing otherwise. */
    private void syncClaim(ServerLevel server) {
        if (!RuinedEarth.is(server)) {
            return;
        }
        int held = pulseSector();
        if (held == Sectors.NONE || Spires.claims(server).holder(held).filter(worldPosition::equals).isEmpty()) {
            Spires.release(server, worldPosition);
        }
        if (held != Sectors.NONE) {
            // Drops another holder its loaded chunk does not bear out, so this pulse takes the sector that holder left.
            Spires.heldByOther(server, held, worldPosition);
            Spires.claim(server, held, worldPosition);
        }
    }

    /** How much faster the swarm's mirrored light charges it on Ruined Earth ({@link MirroredLight}); 1 anywhere else. */
    public double mirroredLight() {
        return level instanceof ServerLevel server ? MirroredLight.at(server) : 1.0;
    }

    /** How far the charge has come, 0 to 1; 0 when none is under way. */
    public float chargeProgress() {
        return charging ? Math.min(1f, charge / Math.max(1, Config.SPIRE_CHARGE_TICKS.get())) : 0f;
    }

    /** What automation sees: catalysts go in, nothing comes out. */
    public IItemHandler items() {
        return itemHandler;
    }

    /** What pipes see: the two fluids go in, nothing comes out. */
    public IFluidHandler fluids() {
        return fluidHandler;
    }

    /** The raw catalyst slot, for the block itself, scripts and tests. */
    public ItemStackHandler catalyst() {
        return catalyst;
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the drops of a break would come as well as the copy (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < catalyst.getSlots(); slot++) {
            catalyst.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        // The copy has what it kept as saved too.
        keptCatalyst = java.util.List.of();
    }

    /** Its one list, under the key its catalyst slot is saved by: the entries it can't read, each with its slot, as the slot saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(CATALYST, entry -> entry, () -> keptCatalyst, list -> keptCatalyst = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its catalysts drop; the rest stays for its item (L134). */
    void dropKept(net.minecraft.world.level.Level level) {
        keptCatalyst = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptCatalyst, entry -> entry, "A Terraforming Spire");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken Spire, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    public FluidTank waterTank() {
        return water;
    }

    public FluidTank slurryTank() {
        return slurry;
    }

    public FluidTank oxygenTank() {
        return oxygen;
    }

    /** Ticks into the running pulse, -1 when idle. */
    public int elapsed() {
        return elapsed;
    }

    /** How far the running pulse has swept, 0 to 1; 0 when idle. */
    public float progress() {
        return running() ? Math.min(1f, elapsed / (float) Math.max(1, duration)) : 0f;
    }

    /** The sector this tower stands in, or {@link Sectors#NONE} off the planet and in any other dimension. */
    public int sector() {
        if (level == null || !RuinedEarth.is(level)) {
            return Sectors.NONE;
        }
        BlockPos centre = SpireTower.centre(worldPosition, facing());
        return Sectors.at(centre.getX(), centre.getZ());
    }

    /** Blocks from the tower to the furthest edge of the running pulse's area, or of the next one; 0 with no sector. */
    public int radius() {
        if (running()) {
            return radius;
        }
        int here = sector();
        BlockPos centre = SpireTower.centre(worldPosition, facing());
        return here == Sectors.NONE ? 0 : Sectors.reach(here, centre.getX(), centre.getZ());
    }

    /** Pulses finished here so far. */
    public int pulses() {
        return pulses;
    }

    /** Where the running or last pulse swept out from. */
    public BlockPos pulseCentre() {
        return pulseCentre;
    }

    public int lastChunksResent() {
        return lastChunksResent;
    }

    /**
     * Starts the charge for a pulse over the tower's sector, if the tower stands in one that is not restored yet, none is under way
     * here or at another tower in the sector ({@link Start#SECTOR_BUSY}), the cost is there and the shaft turns. {@link Start#STARTED} means charging has begun.
     */
    public Start tryStart() {
        Start blocked = blocked();
        if (blocked != null) {
            return blocked;
        }
        charging = true;
        charge = 0f;
        setChanged();
        // Listed at once, so a second tower in the sector asked in this same tick is refused.
        Spires.note(this);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.6f);
        return Start.STARTED;
    }

    /**
     * What a hand that asked for a pulse is told about {@code start}. A tower in a restored sector also says where the nearest ground
     * not yet restored lies from it, by the compass ({@link UnrestoredGround}; the owner's answer of 2026-11-23, row
     * n1123n-sector-edge-shown): a pulse leaves no Ashen Slag in its sector, and the next one needs some.
     */
    public Component line(Start start) {
        if (start == Start.BUSY && charging) {
            // Nothing sweeps out yet: say how far the charge is, and what holds it when it stands still.
            return Component.translatable("message.void_reclaimer.spire." + chargeState(), Math.round(chargeProgress() * 100f));
        }
        if (start != Start.SECTOR_RESTORED || level == null) {
            return Component.translatable("message.void_reclaimer.spire." + start.key());
        }
        BlockPos centre = SpireTower.centre(worldPosition, facing());
        UnrestoredGround.Near near = UnrestoredGround.from(centre.getX(), centre.getZ(), SectorMap.of(level)::isRestored);
        if (near == null) {
            return Component.translatable("message.void_reclaimer.spire.all_restored");
        }
        return Component.translatable("message.void_reclaimer.spire.sector_restored_near" + (near.blocks() == 1 ? "_one" : ""), near.blocks(),
                Component.translatable("direction.void_reclaimer." + near.way()));
    }

    /** Why {@link #tryStart} would not start a charge now, or null when it would: its checks, with nothing started. */
    @javax.annotation.Nullable
    private Start blocked() {
        if (level == null || !RuinedEarth.is(level)) {
            return Start.WRONG_WORLD;
        }
        if (running() || charging) {
            return Start.BUSY;
        }
        if (!assembled) {
            return Start.NOT_ASSEMBLED;
        }
        int here = sector();
        if (here == Sectors.NONE) {
            return Start.OFF_PLANET;
        }
        if (SectorMap.of(level).isRestored(here)) {
            return Start.SECTOR_RESTORED;
        }
        if (level instanceof ServerLevel server && otherAtWork(server, here, false)) {
            return Start.SECTOR_BUSY;
        }
        if (profile(level).isEmpty()) {
            return Start.NO_PROFILE;
        }
        if (catalyst.getStackInSlot(0).getCount() < Config.SPIRE_CATALYSTS.get()) {
            return Start.NO_CATALYST;
        }
        if (water.getFluidAmount() < Config.SPIRE_WATER.get()) {
            return Start.NO_WATER;
        }
        if (slurry.getFluidAmount() < Config.SPIRE_SLURRY.get()) {
            return Start.NO_SLURRY;
        }
        if (oxygen.getFluidAmount() < Config.SPIRE_OXYGEN.get()) {
            return Start.NO_OXYGEN;
        }
        if (!MachineMath.runs(getSpeed(), Config.SPIRE_MIN_RPM.get())) {
            return Start.NO_ROTATION;
        }
        return null;
    }

    /** On a client, what the goggles show as the server said: a client has no sector map and is never sent the tanks. */
    private String stateSeen = "";
    private int catalystsSeen;
    private int waterSeen;
    private int slurrySeen;
    private int oxygenSeen;
    /** What the goggles said when the client last heard, see {@link com.voidreclaimer.machine.MachineGoggles#shown}. */
    private int shown;

    /** What the charge under way does, as the end of a lang key: held full by another tower's pulse, stopped by a slow shaft, or going on. */
    private String chargeState() {
        if (waiting()) {
            return "waiting";
        }
        return MachineMath.runs(getSpeed(), Config.SPIRE_MIN_RPM.get()) ? "charging" : "charge_stalled";
    }

    /** The goggles' first line as a lang key, server side: the pulse or the charge under way, ready, or why not. */
    private String goggleState() {
        if (running()) {
            return "goggles.void_reclaimer.spire.pulse";
        }
        if (charging) {
            return "goggles.void_reclaimer.spire." + chargeState();
        }
        Start blocked = blocked();
        return "goggles.void_reclaimer.spire." + (blocked == null ? "ready" : blocked.key());
    }

    /** What a client knows of it is what the goggles show, so it hears when that changes, about twice a second at most. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide) {
            int now = com.voidreclaimer.machine.MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** The pulse or the charge and how far along, ready, or why not; then what it holds of a pulse's cost. */
    @Override
    public void addMachineLines(java.util.List<Component> lines) {
        boolean client = level != null && level.isClientSide;
        String state = client ? stateSeen : goggleState();
        if (state.endsWith(".pulse")) {
            lines.add(Component.translatable(state, Math.round(progress() * 100f)).withStyle(ChatFormatting.AQUA));
        } else if (state.endsWith(".charging")) {
            lines.add(Component.translatable(state, Math.round(chargeProgress() * 100f)).withStyle(ChatFormatting.AQUA));
        } else if (state.endsWith(".charge_stalled")) {
            lines.add(Component.translatable(state, Math.round(chargeProgress() * 100f)).withStyle(ChatFormatting.GOLD));
        } else if (!state.isEmpty()) {
            lines.add(Component.translatable(state).withStyle(state.endsWith(".ready") ? ChatFormatting.AQUA : ChatFormatting.GOLD));
        }
        com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.GRAY, "spire.catalysts",
                client ? catalystsSeen : catalyst.getStackInSlot(0).getCount(), Config.SPIRE_CATALYSTS.get());
        com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.GRAY, "spire.water", client ? waterSeen : water.getFluidAmount(), Config.SPIRE_WATER.get());
        com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.GRAY, "spire.slurry", client ? slurrySeen : slurry.getFluidAmount(), Config.SPIRE_SLURRY.get());
        com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.GRAY, "spire.oxygen", client ? oxygenSeen : oxygen.getFluidAmount(), Config.SPIRE_OXYGEN.get());
    }

    /** One tick of the charge: stops if the tower fell; waits while the shaft is still or another tower here pulses; pays and fires at the end. */
    private void chargeTick(ServerLevel server) {
        if (!assembled) {
            charging = false;
            charge = 0f;
            setChanged();
            return;
        }
        charge += (float) (MachineMath.progressPerTick(getSpeed(), Config.SPIRE_MIN_RPM.get()) * MirroredLight.at(server));
        if (charge > 0f && server.getGameTime() % 10 == 0) {
            BlockPos top = SpireTower.centre(worldPosition, facing()).above(SpireTower.HEIGHT);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, top.getX() + 0.5, top.getY() + 0.5, top.getZ() + 0.5, 8, 1.0, 0.5, 1.0, 0.05);
        }
        if (charge < Config.SPIRE_CHARGE_TICKS.get()) {
            return;
        }
        int here = sector();
        // Another tower here is pulsing (its chunk was unloaded when this one started): hold the full charge and pay nothing until it ends.
        if (here != Sectors.NONE && !SectorMap.of(server).isRestored(here) && otherAtWork(server, here, true)) {
            charge = Config.SPIRE_CHARGE_TICKS.get();
            return;
        }
        charging = false;
        charge = 0f;
        setChanged();
        // Another tower may have finished this sector during the charge, or the numbers changed: nothing is paid then.
        if (here == Sectors.NONE || SectorMap.of(server).isRestored(here) || !pay(server, here)) {
            return;
        }
        start(radius(), Config.SPIRE_PULSE_TICKS.get(), here);
    }

    /** Takes one pulse's cost, all of it or none, as an addon left it ({@link SpirePulseCostEvent}): false if cancelled or short. */
    private boolean pay(ServerLevel server, int sector) {
        SpirePulseCostEvent cost = NeoForge.EVENT_BUS.post(new SpirePulseCostEvent(server, worldPosition, sector,
                Config.SPIRE_CATALYSTS.get(), Config.SPIRE_WATER.get(), Config.SPIRE_SLURRY.get(), Config.SPIRE_OXYGEN.get()));
        if (cost.isCanceled()) {
            return false;
        }
        int catalysts = cost.getCatalysts();
        int waterCost = cost.getWater();
        int slurryCost = cost.getSlurry();
        int oxygenCost = cost.getOxygen();
        if (catalyst.getStackInSlot(0).getCount() < catalysts || water.getFluidAmount() < waterCost || slurry.getFluidAmount() < slurryCost
                || oxygen.getFluidAmount() < oxygenCost) {
            return false;
        }
        catalyst.extractItem(0, catalysts, false);
        water.drain(waterCost, IFluidHandler.FluidAction.EXECUTE);
        slurry.drain(slurryCost, IFluidHandler.FluidAction.EXECUTE);
        oxygen.drain(oxygenCost, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    /** Starts a pulse of the given size now, whatever the dimension: from the tower's centre, or this block without a tower. */
    public void start(int radius, int duration) {
        start(radius, duration, Sectors.NONE);
    }

    /** As {@link #start(int, int)}, kept inside {@code sector}, which it restores when it ends; {@link Sectors#NONE} for neither. */
    public void start(int radius, int duration, int sector) {
        this.radius = radius;
        this.duration = duration;
        this.sector = sector;
        this.elapsed = 0;
        this.pulseCentre = assembled ? SpireTower.centre(worldPosition, facing()) : worldPosition;
        setChanged();
        if (level instanceof ServerLevel server) {
            // Saved with the level, so the sector stays held while this chunk is unloaded.
            syncClaim(server);
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3f, 0.6f);
        }
    }

    /** Biomes a profile named that this world lacks, each logged once. */
    private static final java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>> WARNED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** The restored profile, when there is one whose biome this world has: otherwise no pulse starts, and a running one stops. */
    private static Optional<TerraformProfile> profile(Level level) {
        return level.registryAccess().registry(VoidReclaimerRegistries.TERRAFORM_PROFILE)
                .flatMap(registry -> Optional.ofNullable(registry.get(TerraformProfiles.RESTORED)))
                .filter(profile -> knowsBiome(level, profile));
    }

    /**
     * Whether this world has {@code profile}'s biome. A datapack can name one that isn't there (a mod removed, a typo), and the pulse's
     * end rewrote every column to it: the server crashed there, and again at each load while the pulse was saved as running.
     */
    public static boolean knowsBiome(Level level, TerraformProfile profile) {
        boolean known = level.registryAccess().registryOrThrow(Registries.BIOME).containsKey(profile.biome());
        if (!known && WARNED.add(profile.biome())) {
            com.voidreclaimer.VoidReclaimer.LOGGER.warn("The terraform profile {} names the biome {}, which this world does not have: no Spire will pulse",
                    TerraformProfiles.RESTORED.location(), profile.biome().location());
        }
        return known;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (assembled && ++checkIn >= CHECK_TICKS) {
            checkIn = 0;
            SpireAssembly.check(this);
        }
        applyCapacity();
        if (charging) {
            chargeTick(server);
        }
        pulseTick(server);
        if (elapsed >= 0 && com.voidreclaimer.relic.SeedVault.near(server, worldPosition)) {
            pulseTick(server);
        }
        // A running pulse says again, once a second, that it holds its sector: whatever order loads, moves and breaks came in, the claim
        // ends up with a pulse that is really there.
        if (running() && server.getGameTime() % CHECK_TICKS == 0) {
            syncClaim(server);
        }
        // The planet's list of towers, for the Planetary Grid: written only when this tower's row changes.
        Spires.note(this);
    }

    private void pulseTick(ServerLevel server) {
        if (elapsed < 0) {
            return;
        }
        Optional<TerraformProfile> profile = profile(server);
        if (profile.isEmpty()) {
            elapsed = -1;
            setChanged();
            syncClaim(server);
            return;
        }
        PulseSchedule schedule = new PulseSchedule(radius, duration);
        elapsed++;
        schedule.forNewRings(elapsed, ring -> {
            PulseSchedule.forRing(ring, (dx, dz) -> {
                int x = pulseCentre.getX() + dx;
                int z = pulseCentre.getZ() + dz;
                if (inArea(x, z)) {
                    Terraforming.swapColumn(server, profile.get(), x, z);
                }
            });
            for (int[] point : RING_POINTS) {
                int x = pulseCentre.getX() + point[0] * ring;
                int z = pulseCentre.getZ() + point[1] * ring;
                if (!inArea(x, z)) {
                    continue;
                }
                int y = server.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, y + 0.5, z + 0.5, 3, 0.4, 0.6, 0.4, 0.0);
            }
        });
        if (schedule.isDone(elapsed)) {
            finish(server, profile.get());
        } else if (elapsed % 20 == 0) {
            setChanged();
        }
    }

    /** Whether the running pulse may touch the column at (x, z). */
    private boolean inArea(int x, int z) {
        return sector == Sectors.NONE || Sectors.contains(sector, x, z);
    }

    private void finish(ServerLevel level, TerraformProfile profile) {
        var found = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(profile.biome());
        if (found.isEmpty()) {
            elapsed = -1;
            setChanged();
            syncClaim(level);
            return;
        }
        var biome = found.get();
        int minX = pulseCentre.getX() - radius;
        int maxX = pulseCentre.getX() + radius;
        int minZ = pulseCentre.getZ() - radius;
        int maxZ = pulseCentre.getZ() + radius;
        if (sector != Sectors.NONE) {
            minX = Math.max(minX, Sectors.minX(sector));
            maxX = Math.min(maxX, Sectors.minX(sector) + Sectors.SIZE - 1);
            minZ = Math.max(minZ, Sectors.minZ(sector));
            maxZ = Math.min(maxZ, Sectors.minZ(sector) + Sectors.SIZE - 1);
        }
        lastChunksResent = Terraforming.rewriteBiomes(level, minX, maxX, minZ, maxZ, biome);
        if (sector != Sectors.NONE) {
            EarthRestoration.restore(level, sector);
        }
        sector = Sectors.NONE;
        elapsed = -1;
        pulses++;
        setChanged();
        syncClaim(level);
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 3f, 0.5f);
    }

    /** A tank that holds what a fluid tag allows; its size is set by {@link #applyCapacity}. */
    private FluidTank tank(TagKey<Fluid> allowed) {
        return new FluidTank(Config.SPIRE_TANK.getDefault(), stack -> stack.is(allowed)) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    /** The tank size is a config value, which isn't loaded when the block entity is constructed. */
    private void applyCapacity() {
        int capacity = Config.SPIRE_TANK.get();
        if (water.getCapacity() != capacity) {
            water.setCapacity(capacity);
            slurry.setCapacity(capacity);
            oxygen.setCapacity(capacity);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("assembled", assembled);
        tag.putInt("elapsed", elapsed);
        tag.putInt("radius", radius);
        tag.putInt("duration", duration);
        tag.putInt("pulses", pulses);
        tag.putLong("pulseCentre", pulseCentre.asLong());
        tag.putInt("sector", sector);
        tag.putBoolean("charging", charging);
        tag.putFloat("charge", charge);
        if (clientPacket) {
            tag.putString("goggles", goggleState());
            tag.putInt("catalysts", catalyst.getStackInSlot(0).getCount());
            tag.putInt("waterAmount", water.getFluidAmount());
            tag.putInt("slurryAmount", slurry.getFluidAmount());
            tag.putInt("oxygenAmount", oxygen.getFluidAmount());
        }
        if (!clientPacket) {
            tag.put(CATALYST, com.voidreclaimer.registry.SavedStacks.saveHandler(catalyst, keptCatalyst, registries));
            tag.put("water", water.writeToNBT(registries, new CompoundTag()));
            tag.put("slurry", slurry.writeToNBT(registries, new CompoundTag()));
            tag.put("oxygen", oxygen.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        assembled = tag.getBoolean("assembled");
        elapsed = tag.contains("elapsed") ? tag.getInt("elapsed") : -1;
        radius = tag.getInt("radius");
        duration = Math.max(1, tag.getInt("duration"));
        pulses = tag.getInt("pulses");
        // A Spire saved before towers has no centre: its pulse carries on from the block itself.
        pulseCentre = tag.contains("pulseCentre") ? BlockPos.of(tag.getLong("pulseCentre")) : worldPosition;
        sector = tag.contains("sector") ? tag.getInt("sector") : Sectors.NONE;
        charging = tag.getBoolean("charging");
        charge = tag.getFloat("charge");
        if (clientPacket) {
            stateSeen = tag.getString("goggles");
            catalystsSeen = tag.getInt("catalysts");
            waterSeen = tag.getInt("waterAmount");
            slurrySeen = tag.getInt("slurryAmount");
            oxygenSeen = tag.getInt("oxygenAmount");
        }
        if (!clientPacket) {
            if (tag.contains(CATALYST)) {
                // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9).
                keptCatalyst = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(CATALYST), catalyst, registries, "A Terraforming Spire's catalysts");
            }
            water.readFromNBT(registries, tag.getCompound("water"));
            slurry.readFromNBT(registries, tag.getCompound("slurry"));
            // A Spire saved before oxygen has none: its tank starts empty.
            oxygen.readFromNBT(registries, tag.getCompound("oxygen"));
        }
    }

    /** What the tower does shows what a client already knows: {@code elapsed} and {@code charging} come with the goggles' readings ({@link #lazyTick}). */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spire", TURN_TICKS, state -> state.setAndContinue(running() ? PULSE : charging ? CHARGE : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    private final class ItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return catalyst.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return catalyst.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return catalyst.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return catalyst.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return catalyst.isItemValid(slot, stack);
        }
    }

    private final class FluidHandler implements IFluidHandler {
        private FluidTank tank(int index) {
            return index == 0 ? water : index == 1 ? slurry : oxygen;
        }

        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            return tank(index).getFluid();
        }

        @Override
        public int getTankCapacity(int index) {
            return tank(index).getCapacity();
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return tank(index).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return water.isFluidValid(resource) ? water.fill(resource, action) : slurry.isFluidValid(resource) ? slurry.fill(resource, action)
                    : oxygen.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
