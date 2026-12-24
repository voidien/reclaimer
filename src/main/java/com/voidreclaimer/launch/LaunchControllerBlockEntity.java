package com.voidreclaimer.launch;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.MassDriverLaunchEvent;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.machine.MassDriver;
import com.voidreclaimer.machine.MassDriverMath;
import com.voidreclaimer.network.LaunchStreakPayload;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Launch Controller's block entity: the launch complex's payload store and its firing logic. Spun by a shaft while
 * assembled and loaded, it winds up ({@link MassDriverMath#launchTicks}) and fires one payload from the pad's gun into
 * the Dyson Sphere. Below the minimum speed, unassembled, or with the {@code massDriver} toggle off it does nothing.
 * Belts, funnels, arms and hoppers insert payloads from any side; nothing takes them out. The whole complex is drawn
 * from this block entity (GeckoLib, {@code geo/entity/mass_driver.geo.json}); the wind-up and the last launch are synced
 * every {@value #SYNC_TICKS} ticks for its code animation, and whether it is winding up is synced as it changes, for the rumble a
 * body on the pad hears ({@code client/sound/AmbienceSounds}).
 */
public class LaunchControllerBlockEntity extends KineticBlockEntity implements GeoBlockEntity, com.voidreclaimer.machine.MachineGoggles.Readout, net.minecraft.world.Clearable,
        com.voidreclaimer.registry.KeepsUnread {
    public static final int SLOTS = 2;
    public static final int SLOT_LIMIT = 16;
    /** The key its inventory is saved under, and what it kept as saved there is carried under (L134). */
    private static final String INVENTORY = "inventory";
    /** How often an assembled complex checks its ring and pad. */
    static final int CHECK_TICKS = 20;
    /** How often the wind-up is synced to the client while it builds. */
    static final int SYNC_TICKS = 10;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return SLOT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return LaunchComplex.isPayload(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * The inventory's saved stacks it can't read whole (a gone mod's item or component), kept as saved and written back after the
     * inventory's own, never dropped (extensibility rule 9, n1201a-x-machine-unread). Never sent to a client.
     */
    private java.util.List<CompoundTag> keptInventory = java.util.List.of();
    private final IItemHandler handler = new Handler();
    private boolean assembled;
    /** Whether the ring's item handlers were told to ask again since this controller loaded ({@link LaunchComplex#invalidate}). */
    private boolean toldRing;
    private float progress;
    private int launches;
    private int checkIn;
    private int syncIn;
    /** Game time of the last launch, -1 before any; synced for the renderer's recoil. */
    private long lastLaunch = -1L;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Client only: the wind-up as drawn, eased towards the synced value so the gun moves smoothly between updates. */
    private float shownProgress;
    private float shownAt;

    public LaunchControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public LaunchControllerBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.LAUNCH_CONTROLLER.get(), pos, state);
    }

    /** The way the pad lies from the controller. */
    public Direction facing() {
        return getBlockState().getValue(HorizontalKineticBlock.HORIZONTAL_FACING);
    }

    /** Whether the ring was complete and the pad filled the last time the complex was assembled. */
    public boolean assembled() {
        return assembled;
    }

    /** Wind-up of the next launch, 0 to 1. */
    public float progress() {
        return progress;
    }

    /** On a client, the payloads waiting as the server said: a client is never sent the inventory. */
    private int waitingSeen;
    /** What the goggles said when the client last heard, see {@link com.voidreclaimer.machine.MachineGoggles#shown}. */
    private int shown;

    /** Payloads this complex has fired. */
    public int launches() {
        return launches;
    }

    /**
     * Whether it wound up on its last tick: assembled, switched on, loaded and spun fast enough. Never saved: a server works it out again
     * on its first tick. A client hears it with each change ({@link #setWinding}), for the launch rumble.
     */
    private boolean winding;

    public boolean winding() {
        return winding;
    }

    /** Sends the client the change when winding starts or stops: a stop sends nothing else, as the wind-up stays where it was. */
    private void setWinding(boolean value) {
        if (winding != value) {
            winding = value;
            sendData();
        }
    }

    /** Game time of the last launch, or -1 before any. */
    public long lastLaunch() {
        return lastLaunch;
    }

    /** Client only: the wind-up to draw, eased towards the last synced {@link #progress()}; a launch (progress back to 0) snaps. */
    public float shownProgress(float partialTick) {
        float now = (level == null ? 0L : level.getGameTime()) + partialTick;
        float dt = Mth.clamp(now - shownAt, 0f, 20f);
        shownAt = now;
        shownProgress = progress < shownProgress ? progress : Mth.lerp(Math.min(1f, dt * 0.15f), shownProgress, progress);
        return shownProgress;
    }

    /** What automation sees: payloads go in, nothing comes out. */
    public IItemHandler items() {
        return handler;
    }

    /** The raw inventory, for the controller itself, tests and drops. */
    public ItemStackHandler inventory() {
        return inventory;
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the drops of a break would come as well as the copy (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        // The copy has what it kept as saved too.
        keptInventory = java.util.List.of();
    }

    /** Its one list, under the key its inventory is saved by: the entries it can't read, each with its slot, as the inventory saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(INVENTORY, entry -> entry, () -> keptInventory, list -> keptInventory = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its payloads drop; the rest stays for its item (L134). */
    void dropKept(net.minecraft.world.level.Level level) {
        keptInventory = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptInventory, entry -> entry, "A Launch Controller");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken controller, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /** The first slot that holds a payload, or -1. */
    public int firstPayloadSlot() {
        for (int i = 0; i < SLOTS; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    void setAssembled(boolean value) {
        if (assembled == value) {
            return;
        }
        assembled = value;
        progress = 0f;
        checkIn = 0;
        setChanged();
        LaunchComplex.invalidate(this);
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!toldRing) {
            // Loaded after its ring, or with it: whatever asked a ring block for an item handler before now was told there is none.
            toldRing = true;
            if (assembled) {
                LaunchComplex.invalidate(this);
            }
        }
        if (assembled && ++checkIn >= CHECK_TICKS) {
            checkIn = 0;
            LaunchComplex.check(this);
        }
        if (!assembled || !Config.isEnabled("massDriver")) {
            setWinding(false);
            return;
        }
        int slot = firstPayloadSlot();
        float perTick = MassDriverMath.progressPerTick(getSpeed(), Config.MASS_DRIVER_MIN_RPM.get(), Config.MASS_DRIVER_FAST_RPM.get(),
                Config.MASS_DRIVER_SLOW_TICKS.get(), Config.MASS_DRIVER_FAST_TICKS.get());
        if (slot < 0 || perTick <= 0f) {
            setWinding(false);
            return;
        }
        setWinding(true);
        progress += perTick;
        if (++syncIn >= SYNC_TICKS) {
            syncIn = 0;
            sendData();
        }
        if (progress >= 1f) {
            progress = 0f;
            fire(server, slot);
        }
    }

    private void fire(ServerLevel server, int slot) {
        ItemStack payload = inventory.extractItem(slot, 1, false);
        if (payload.isEmpty()) {
            return;
        }
        boolean satellite = MassDriver.isSatellite(payload);
        boolean truss = MassDriver.isTruss(payload);
        // A Cargo Relay is its own payload: it counts as neither, so the swarm's count, tier and dishes never see it (n1207b-relay-swarm).
        com.voidreclaimer.railgun.CargoRelayLink relay = com.voidreclaimer.railgun.CargoRelayItem.launchable(payload);
        MassDriverLaunchEvent event = new MassDriverLaunchEvent(server, worldPosition, payload.copy(), satellite ? 1 : 0, truss ? 1 : 0);
        NeoForge.EVENT_BUS.post(event);
        launches++;
        lastLaunch = server.getGameTime();
        setChanged();
        sendData();
        Vec3 muzzle = LaunchPad.muzzle(worldPosition, facing());
        server.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.MASS_DRIVER_LAUNCH.get(), SoundSource.BLOCKS, 2f, 1f);
        server.sendParticles(ParticleTypes.CLOUD, muzzle.x, muzzle.y + 0.5, muzzle.z, 32, 0.4, 0.2, 0.4, 0.1);
        if (event.isCanceled()) {
            return;
        }
        if (event.getSatellites() > 0) {
            Dyson.launchSatellites(server.getServer(), event.getSatellites());
        }
        if (event.getTrusses() > 0) {
            Dyson.launchTrusses(server.getServer(), event.getTrusses());
        }
        if (relay != null) {
            com.voidreclaimer.railgun.CargoRelays.launch(server.getServer(), relay.railgun().orElseThrow(), relay.catcher().orElseThrow());
            // Its row is on the disk now: this too, after it, or a crash before the chunk's next write gives a spare relay.
            com.voidreclaimer.link.WorldWrites.block(server, worldPosition);
        }
        PacketDistributor.sendToAllPlayers(new LaunchStreakPayload(BlockPos.containing(muzzle), truss && !satellite));
    }

    /** Payloads in its slots. */
    private int waiting() {
        if (level != null && level.isClientSide) {
            return waitingSeen;
        }
        int count = 0;
        for (int i = 0; i < SLOTS; i++) {
            count += inventory.getStackInSlot(i).getCount();
        }
        return count;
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
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** Assembled or not, then what it is doing and why, the payloads waiting and the launches so far. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        var say = (java.util.function.BiConsumer<net.minecraft.ChatFormatting, String>) (style, key) -> com.voidreclaimer.machine.MachineGoggles.say(lines, style, key);
        int waiting = waiting();
        if (!assembled) {
            say.accept(net.minecraft.ChatFormatting.GOLD, "launch.not_assembled");
            // Which side its ring must be on: a controller facing along its ring said nothing until the ring would not count (finding 67).
            say.accept(net.minecraft.ChatFormatting.GRAY, "launch.pad." + facing().getSerializedName());
        } else if (!Config.isEnabled("massDriver")) {
            say.accept(net.minecraft.ChatFormatting.GRAY, "thruster.off");
        } else if (waiting == 0) {
            say.accept(net.minecraft.ChatFormatting.GRAY, "launch.waiting");
        } else if (MassDriverMath.progressPerTick(getSpeed(), Config.MASS_DRIVER_MIN_RPM.get(), Config.MASS_DRIVER_FAST_RPM.get(),
                Config.MASS_DRIVER_SLOW_TICKS.get(), Config.MASS_DRIVER_FAST_TICKS.get()) <= 0f) {
            say.accept(net.minecraft.ChatFormatting.GOLD, "launch.slow");
        } else {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.AQUA, "launch.winding", Math.round(progress * 100f));
        }
        com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.GRAY, "launch.counts", waiting, launches);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("waiting", waiting());
            tag.putBoolean("winding", winding);
        }
        tag.putBoolean("assembled", assembled);
        tag.putFloat("progress", progress);
        tag.putInt("launches", launches);
        tag.putLong("lastLaunch", lastLaunch);
        if (!clientPacket) {
            tag.put(INVENTORY, com.voidreclaimer.registry.SavedStacks.saveHandler(inventory, keptInventory, registries));
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        assembled = tag.getBoolean("assembled");
        progress = tag.getFloat("progress");
        launches = tag.getInt("launches");
        lastLaunch = tag.contains("lastLaunch") ? tag.getLong("lastLaunch") : -1L;
        if (!clientPacket) {
            // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9).
            keptInventory = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Launch Controller's payloads");
        } else {
            waitingSeen = tag.getInt("waiting");
            winding = tag.getBoolean("winding");
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "launch_complex", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    private final class Handler implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return SLOT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return inventory.isItemValid(slot, stack);
        }
    }
}
