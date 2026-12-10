package com.voidreclaimer.probe;

import com.voidreclaimer.api.event.ProbeFiredEvent;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Optional;
import org.joml.Vector3d;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What a Probe Launcher holds and knows: one payload, a stack of casings, its coils, its Forge Energy, and where it is aimed. */
public class ProbeLauncherBlockEntity extends KineticBlockEntity implements MenuProvider, com.voidreclaimer.api.link.FarScreenHost, MachineGoggles.Readout, net.minecraft.world.Clearable,
        com.voidreclaimer.registry.KeepsUnread {
    public static final int COIL_SLOTS = 12;
    private static final String PAYLOAD = "payload";
    private static final String CASINGS = "casings";
    private static final String COILS = "coils";
    private static final String ENERGY = "energy";
    private static final String TARGET = "target";
    private static final String OWNER = "owner";
    private static final String BLIND = "blind";
    /** A blind shot stops this short of its range, so rounding to a block can't put it out of range. */
    private static final double BLIND_MARGIN = 2.0;
    private static final int PUFFS = 24;
    private static final int TICKS_PER_SECOND = 20;
    /** The reasons a launcher can't fire, in the order it finds them. */
    public static final List<String> WHY_NOT = List.of("no_payload", "no_casing", "no_target", "out_of_range", "no_rotation", "no_energy");

    private final ItemStackHandler payload = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            // Never an item carrying stacks its block kept and could not read: it lands as a plain block, and they would be lost.
            return stack.is(ModTags.PROBE_PAYLOADS) && !com.voidreclaimer.registry.SavedStacks.carriesUnread(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler casings = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.PROBE_CASINGS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler coils = new ItemStackHandler(COIL_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.LAUNCHER_COILS);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * The saved stacks of its payload, casing and coil slots that it can't read whole (a gone mod's item or component), kept as saved, each
     * with its slot, and written back after the slots' own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a
     * client.
     */
    private java.util.List<CompoundTag> keptPayload = java.util.List.of();
    private java.util.List<CompoundTag> keptCasings = java.util.List.of();
    private java.util.List<CompoundTag> keptCoils = java.util.List.of();
    private final IEnergyStorage energy = new Buffer();
    private int stored;
    @Nullable
    private BlockPos target;
    @Nullable
    private UUID owner;
    private boolean blind;
    /** On a client, why it can't fire as the server said ({@link #status}): only the server knows where a ship has taken it. */
    private int statusSeen = -1;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case ProbeMenu.ENERGY_PERCENT -> stored * 100 / Math.max(1, energyCapacity());
                case ProbeMenu.SPEED -> Math.round(Math.abs(getSpeed()));
                case ProbeMenu.RANGE -> ProbeMath.slotRange(range());
                case ProbeMenu.STATUS -> status();
                case ProbeMenu.BLIND -> blind ? 1 : 0;
                case ProbeMenu.COMPASS -> ProbeMath.compass(heading().x, heading().z);
                case ProbeMenu.ELEVATION -> ProbeMath.elevation(heading().y);
                case ProbeMenu.FLIGHT_SECONDS -> aim() == null ? 0 : Math.min(Short.MAX_VALUE, flightTicks(distanceTo(aim())) / TICKS_PER_SECOND);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return ProbeMenu.DATA;
        }
    };

    public ProbeLauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ProbeLauncherBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.PROBE_LAUNCHER.get(), pos, state);
    }

    public ItemStackHandler payload() {
        return payload;
    }

    public ItemStackHandler casings() {
        return casings;
    }

    public ItemStackHandler coils() {
        return coils;
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the drops of a break would come as well as the copy (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < payload.getSlots(); slot++) {
            payload.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        for (int slot = 0; slot < casings.getSlots(); slot++) {
            casings.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        for (int slot = 0; slot < coils.getSlots(); slot++) {
            coils.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        // The copy has what it kept as saved too.
        keptPayload = java.util.List.of();
        keptCasings = java.util.List.of();
        keptCoils = java.util.List.of();
    }

    /** Its three lists, each under the key its slots are saved by: the entries it can't read, each with its slot, as the slots save them. */
    @Override
    public List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return List.of(
                new com.voidreclaimer.registry.KeepsUnread.KeptList(PAYLOAD, entry -> entry, () -> keptPayload, list -> keptPayload = list),
                new com.voidreclaimer.registry.KeepsUnread.KeptList(CASINGS, entry -> entry, () -> keptCasings, list -> keptCasings = list),
                new com.voidreclaimer.registry.KeepsUnread.KeptList(COILS, entry -> entry, () -> keptCoils, list -> keptCoils = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays for its item (L134). */
    void dropKept(net.minecraft.world.level.Level level) {
        keptPayload = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptPayload, entry -> entry, "A Probe Launcher");
        keptCasings = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptCasings, entry -> entry, "A Probe Launcher");
        keptCoils = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptCoils, entry -> entry, "A Probe Launcher");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken launcher, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public int energyCapacity() {
        return Config.PROBE_FE_BUFFER.get();
    }

    public int storedEnergy() {
        return stored;
    }

    /** How many coils are fitted. */
    public int coilCount() {
        int count = 0;
        for (int slot = 0; slot < coils.getSlots(); slot++) {
            count += coils.getStackInSlot(slot).isEmpty() ? 0 : 1;
        }
        return count;
    }

    /** How far it fires now, in blocks. */
    public double range() {
        return ProbeMath.range(coilCount(), Config.PROBE_BASE_RANGE.get(), Config.PROBE_RANGE_PER_COIL.get());
    }

    /** Whether it has anyone a shell fired from a computer could belong to. */
    public boolean hasOwner() {
        return owner != null;
    }

    /** Who placed it: a shot from a computer gets its shell for them. */
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Nullable
    private ServerSubLevel ship() {
        return level instanceof ServerLevel server ? Ships.shipAt(server, worldPosition) : null;
    }

    /** Where this is, for a launcher on a ship too. A ship that has gone leaves it where its plot is, far out of any range. */
    public Vec3 place() {
        Vec3 centre = level instanceof ServerLevel server ? Ships.worldCentre(server, worldPosition) : null;
        return centre == null ? Vec3.atCenterOf(worldPosition) : centre;
    }

    /** Which way it faces in the world: the way it was placed, turned with whatever carries it, such as a Swivel Bearing. */
    public Vec3 heading() {
        Vector3d way = Ships.unit(getBlockState().getValue(ProbeLauncherBlock.HORIZONTAL_FACING));
        ServerSubLevel ship = ship();
        if (ship != null) {
            Ships.orientation(ship).transform(way);
        }
        return new Vec3(way.x, way.y, way.z);
    }

    /** Whether it ignores its target and fires as far as it can the way it faces. */
    public boolean blind() {
        return blind;
    }

    public void setBlind(boolean blind) {
        this.blind = blind;
        notifyUpdate();
    }

    /** Where a shot would go now, or null with nothing to aim at. */
    @Nullable
    public BlockPos aim() {
        return blind ? BlockPos.containing(place().add(heading().scale(Math.max(0.0, range() - BLIND_MARGIN)))) : target;
    }

    private double distanceTo(BlockPos spot) {
        return place().distanceTo(Vec3.atCenterOf(spot));
    }

    private int flightTicks(double distance) {
        return ProbeMath.flightTicks(distance, ProbeMath.secondsPerThousand(coilCount(), COIL_SLOTS, Config.PROBE_SLOWEST.get(), Config.PROBE_FASTEST.get()));
    }

    private int shotEnergy(double distance) {
        return ProbeMath.shotEnergy(distance, Config.PROBE_FE_BASE.get(), Config.PROBE_FE_PER_THOUSAND.get());
    }

    /** {@link #missing} as a number a menu can carry, 0 when it can fire: the player at a screen is the shell's owner, so what's short is all a screen says. */
    private int status() {
        String missing = missing();
        return missing == null ? 0 : WHY_NOT.indexOf(missing) + 1;
    }

    /** Why it can't fire now for a computer, as a word, or null when it can: a shell with nobody to belong to could never be used. */
    @Nullable
    public String blocked() {
        String missing = missing();
        return missing == null && owner == null && payload.getStackInSlot(0).has(ModDataComponents.SHELL_BODY.get()) ? "no_owner" : missing;
    }

    /** What it lacks to fire at all, whoever asks, as a {@link #WHY_NOT} word, or null when it can: what its goggles and readout say. */
    @Nullable
    public String missing() {
        if (payload.getStackInSlot(0).isEmpty()) {
            return "no_payload";
        }
        if (casings.getStackInSlot(0).isEmpty()) {
            return "no_casing";
        }
        BlockPos aim = aim();
        if (aim == null) {
            return "no_target";
        }
        double distance = distanceTo(aim);
        if (!ProbeMath.inRange(distance, range())) {
            return "out_of_range";
        }
        if (Math.abs(getSpeed()) < Config.PROBE_MIN_RPM.get()) {
            return "no_rotation";
        }
        return stored < shotEnergy(distance) ? "no_energy" : null;
    }

    /** Fires at its target, for {@code by} or whoever placed it. Returns why it didn't, or null when it went. */
    @Nullable
    public String fire(@Nullable UUID by) {
        String blocked = by == null ? blocked() : missing();
        if (blocked != null || !(level instanceof ServerLevel server)) {
            return blocked;
        }
        ItemStack shot = payload.getStackInSlot(0);
        BlockPos aim = aim();
        if (NeoForge.EVENT_BUS.post(new ProbeFiredEvent(server, worldPosition, shot.copy(), aim)).isCanceled()) {
            return "refused";
        }
        double distance = distanceTo(aim);
        int ticks = flightTicks(distance);
        stored -= shotEnergy(distance);
        casings.extractItem(0, 1, false);
        ItemStack sent = payload.extractItem(0, 1, false);
        UUID who = by != null ? by : owner;
        Vec3 from = place();
        // A line across a black hole's edge loses the probe to it: paid for as any shot, but no flight.
        Optional<LostShots.Loss> loss = LostShots.first(server, from, Vec3.atCenterOf(aim));
        if (loss.isPresent()) {
            LostShots.lose(server, worldPosition, sent, aim, loss.get(), who);
        } else {
            ProbeFlights.launch(server, sent, aim, who, ticks);
        }
        setChanged();
        server.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 2.0f, 0.7f);
        server.sendParticles(ParticleTypes.POOF, from.x, from.y + 0.8, from.z, PUFFS, 0.3, 0.3, 0.3, 0.05);
        return null;
    }

    /** Where it is aimed, or null. */
    @Nullable
    public BlockPos target() {
        return target;
    }

    public void setTarget(@Nullable BlockPos target) {
        this.target = target;
        notifyUpdate();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** None for a spectator, who hears vanilla's "can't open": a spectator neither aims nor fires. */
    @javax.annotation.Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return player.isSpectator() ? null : new ProbeMenu(id, inventory, this);
    }

    /** Where it is and whether it is opened from afar, for the client's menu: written here, so every way of opening it sends it (a spectator's right-click skips the block's own). */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    ContainerData menuData() {
        return menuData;
    }

    /** What a client knows of it is what the goggles show, so it hears when that changes, about twice a second at most. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        // Not from a removed ship's lingering plot, where Sable refuses a block update.
        if (level instanceof ServerLevel server && !Ships.lingering(server, worldPosition)) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /**
     * The goggles' line for its reach and its coils: {@code probe.range_one} for one coil, so it reads "with 1 coil", not "with 1 coils".
     * Both lines are given the same arguments, the singular one reading the range by position.
     */
    static MutableComponent rangeLine(long range, int coils) {
        return Component.translatable("goggles.void_reclaimer." + (coils == 1 ? "probe.range_one" : "probe.range"), range, coils);
    }

    /** The goggles' line for the casings stacked: {@code probe.casings_one} for one, so it reads "1 casing", not "1 casings". */
    static MutableComponent casingsLine(int casings) {
        return Component.translatable("goggles.void_reclaimer." + (casings == 1 ? "probe.casings_one" : "probe.casings"), casings);
    }

    /**
     * What the goggles add under Create's speed and stress: ready or what it lacks, as its screen says, then the payload loaded and the
     * casings stacked, power, reach and aim, in its readout's order ({@code display/Readouts.probeLauncher}; n1205f-idea-probe-goggles-load).
     */
    @Override
    public void addMachineLines(List<Component> tooltip) {
        int status = level != null && level.isClientSide ? statusSeen : status();
        if (status == 0) {
            MachineGoggles.say(tooltip, ChatFormatting.AQUA, "probe.ready");
        } else if (status > 0 && status <= WHY_NOT.size()) {
            tooltip.add(Component.translatable("screen.void_reclaimer.probe." + WHY_NOT.get(status - 1)).withStyle(ChatFormatting.GOLD));
        }
        ItemStack loaded = payload.getStackInSlot(0);
        if (!loaded.isEmpty()) {
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "probe.payload", loaded.getHoverName());
        }
        tooltip.add(casingsLine(casings.getStackInSlot(0).getCount()).withStyle(ChatFormatting.GRAY));
        MachineGoggles.energy(tooltip, stored, energyCapacity());
        tooltip.add(rangeLine((long) range(), coilCount()).withStyle(ChatFormatting.GRAY));
        if (blind) {
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "probe.blind");
        } else if (target != null) {
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "probe.target", target.getX(), target.getY(), target.getZ());
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("status", status());
        }
        tag.putInt(ENERGY, stored);
        // A client is sent the slots alone, never what they kept as saved.
        tag.put(PAYLOAD, com.voidreclaimer.registry.SavedStacks.saveHandler(payload, clientPacket ? List.of() : keptPayload, registries));
        tag.put(CASINGS, com.voidreclaimer.registry.SavedStacks.saveHandler(casings, clientPacket ? List.of() : keptCasings, registries));
        tag.put(COILS, com.voidreclaimer.registry.SavedStacks.saveHandler(coils, clientPacket ? List.of() : keptCoils, registries));
        if (target != null) {
            tag.put(TARGET, NbtUtils.writeBlockPos(target));
        }
        if (owner != null) {
            tag.putUUID(OWNER, owner);
        }
        tag.putBoolean(BLIND, blind);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stored = Math.max(0, tag.getInt(ENERGY));
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9). A client is
        // sent the slots alone, so only a save sets what each keeps; each is reset only with its slots, so a partial load leaves it.
        if (tag.contains(PAYLOAD)) {
            List<CompoundTag> kept = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(PAYLOAD), payload, registries, "A Probe Launcher's payload");
            if (!clientPacket) {
                keptPayload = kept;
            }
        }
        if (tag.contains(CASINGS)) {
            List<CompoundTag> kept = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(CASINGS), casings, registries, "A Probe Launcher's casings");
            if (!clientPacket) {
                keptCasings = kept;
            }
        }
        if (tag.contains(COILS)) {
            List<CompoundTag> kept = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(COILS), coils, registries, "A Probe Launcher's coils");
            if (!clientPacket) {
                keptCoils = kept;
            }
        }
        target = NbtUtils.readBlockPos(tag, TARGET).orElse(null);
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        blind = tag.getBoolean(BLIND);
        if (clientPacket) {
            statusSeen = tag.getInt("status");
        }
    }

    /** Takes energy up to its buffer. A shot spends it; nothing else gets it back out. */
    private final class Buffer implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int taken = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && taken > 0) {
                stored += taken;
                setChanged();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
