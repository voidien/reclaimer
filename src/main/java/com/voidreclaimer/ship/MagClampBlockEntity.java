package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.MagClampEvent;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.station.SensorEnergy;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Mag Clamp, built into a ship or station (`docs/design/ships-and-stations.md`, "Mag Clamp"): turned on, by redstone or a computer,
 * it locks to another ship whose solid block touches its face, by a fixed joint as the two lie, so they move as one; turned off, it lets
 * go, and the other ship drifts on as it was. It holds until let go or until the clamp breaks. On and free, with another ship's solid
 * block in front of its face within reach, it pulls the two gently together on its Forge Energy ({@link MagClampPull}) until they touch
 * and it locks. It tells the game bus as it locks and lets go ({@link MagClampEvent}), and a Helm's Mag Clamps key switches every clamp
 * aboard ({@link MagClamps#toggleAtHelm}). Locking to the world's blocks is a later step.
 */
public class MagClampBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    /** Ticks between looks: for something to lock to while on, or to hold again after a load. */
    static final int LOOK_TICKS = 5;

    /** What the clamp last did or found, for the peripheral and the message on use. */
    public enum Status {
        IDLE, NOT_ON_SHIP, NOTHING_THERE, LOCKED, RELEASED, LOST, FAILED, PULLING, NO_ENERGY, STALLED, REFUSED;

        /** Whether all is as asked: a click and the goggles say the others in a warning colour. */
        public boolean good() {
            return this == LOCKED || this == RELEASED || this == IDLE || this == PULLING;
        }
    }

    /** What a pulling clamp pulls toward: the other ship, and the point on it, in that ship's own plot. */
    public record Aim(UUID ship, Vec3 local) {}

    /** How far apart the points it tries along the line in front of its face are, in blocks. */
    private static final double REACH_STEP = 0.25;
    /**
     * A pull that has brought the ships no nearer than this, in blocks, in {@link #STALL_LOOKS} looks in a row (five seconds: 0.01 blocks
     * a second) is going nowhere: it stops, and pays no more.
     */
    private static final double STALL_GAIN = 0.05;
    private static final int STALL_LOOKS = 20;
    private static final String ENERGY = "energy";
    /** In an update tag alone, never saved: the status, for the client's goggles. */
    private static final String SHOWN_STATUS = "shown_status";
    /** Ticks between checks of what the client's goggles show: a whole number of {@link #LOOK_TICKS}. */
    private static final int TELL_TICKS = 20;

    /** The ship held, or null. */
    @Nullable
    private UUID held;
    /** Where the joint held it, in the held ship's plot ({@link RockJoints#anchorOn}): to know after a load that it still lies there. */
    @Nullable
    private Vec3 anchor;
    /** The level the held ship is in: a clamp carried to another level lets it go as lost. */
    @Nullable
    private ResourceKey<Level> heldLevel;
    /** Turned on by a computer; redstone turns it on as well. */
    private boolean computerOn;
    private Status status = Status.IDLE;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    /** The joint that holds it while both are loaded; made again from where they are after a load. Not saved. */
    @Nullable
    private PhysicsConstraintHandle joint;
    /** What it pulls toward while on and free, found at each look; read by the ship layer's pull. Not saved. */
    @Nullable
    private volatile Aim aim;
    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** The ship it last pulled, and how far the two have come together over the looks since ({@link #STALL_GAIN}). Not saved. */
    @Nullable
    private UUID pulling;
    private MagClampPullMath.Progress progress = MagClampPullMath.Progress.NONE;

    public MagClampBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAG_CLAMP.get(), pos, state);
    }

    /** Whether it holds a ship (held fast now or not: see {@link #jointHolds}). */
    public boolean isLocked() {
        return held != null;
    }

    /** The held ship's id, or null. */
    @Nullable
    public UUID held() {
        return held;
    }

    /** Whether the joint holds the ship now: false while either is not loaded. */
    public boolean jointHolds() {
        return RockJoints.holds(joint);
    }

    public Status status() {
        return status;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What a click says of it (a stall in a shorter line, to fit), then its power. */
    @Override
    public void addMachineLines(List<Component> lines) {
        String said = (status == Status.STALLED ? "goggles" : "message") + ".void_reclaimer.mag_clamp." + status.name().toLowerCase(java.util.Locale.ROOT);
        lines.add(Component.translatable(said).withStyle(status.good() ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        MachineGoggles.energy(lines, stored, energyCapacity());
    }

    /** What a client knows of it is what the goggles show: it hears once a second, when that has changed. */
    private void tellClients(ServerLevel server) {
        if (server.getGameTime() % TELL_TICKS == 0 && !Ships.lingering(server, worldPosition)) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The client gets what the goggles show: its power, and the status only the server knows. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(ENERGY, stored);
        tag.putString(SHOWN_STATUS, status.name());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The status an update tag names; {@code or} for one this build does not know. */
    private static Status statusNamed(String name, Status or) {
        for (Status one : Status.values()) {
            if (one.name().equals(name)) {
                return one;
            }
        }
        return or;
    }

    /** Whether it is on: by a computer, or by redstone. */
    public boolean isOn() {
        return computerOn || (level != null && level.hasNeighborSignal(worldPosition));
    }

    /** Whether a computer turned it on. */
    public boolean computerOn() {
        return computerOn;
    }

    /** A computer turns it on or off; it locks or lets go at its next look. */
    public void setComputerOn(boolean on) {
        if (computerOn != on) {
            computerOn = on;
            setChanged();
        }
    }

    /** What it pulls toward now, or null while it is not pulling. */
    @Nullable
    public Aim aim() {
        return aim;
    }

    /** Whether it is pulling another ship in. */
    public boolean isPulling() {
        return aim != null;
    }

    /** The middle of the clamp's face, in its own (plot) coordinates: where it pulls from. */
    public Vec3 faceLocal() {
        return Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(facing().getNormal()).scale(0.5));
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.MAG_CLAMP_FE_BUFFER.get();
    }

    /** The cell in front of the clamp's face, in the clamp's own (plot) coordinates. */
    public BlockPos front() {
        return worldPosition.relative(facing());
    }

    private Direction facing() {
        return getBlockState().getValue(MagClampBlock.FACING);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MagClampBlockEntity clamp) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean on = clamp.isOn();
        clamp.aim = null;
        if (clamp.isLocked()) {
            if (clamp.elsewhere() || MagClamps.gone(clamp.held)) {
                // Carried to another level without it, or its ship was removed for good: it will never be there again.
                clamp.letGo(MagClampEvent.LetGo.Reason.LOST);
                clamp.set(Status.LOST);
            } else if (!on) {
                clamp.release();
            } else if (!clamp.jointHolds()) {
                clamp.lockAgain(server);
            }
        } else if (on) {
            Status was = clamp.status;
            Status now = clamp.lock();
            if (now == Status.NOTHING_THERE) {
                now = clamp.reachOut(server);
            }
            if (now == Status.NOTHING_THERE && was == Status.LOST) {
                // A loss stays to be read, by a computer or a click, until the clamp finds something or is turned off.
                clamp.set(Status.LOST);
            }
        } else if (clamp.status == Status.NOT_ON_SHIP || clamp.status == Status.NOTHING_THERE || clamp.status == Status.FAILED
                || clamp.status == Status.PULLING || clamp.status == Status.NO_ENERGY || clamp.status == Status.STALLED || clamp.status == Status.REFUSED
                || clamp.status == Status.LOST) {
            clamp.set(Status.IDLE);
        }
        if (!on || clamp.isLocked()) {
            // Turned off, or holding: a pull that stalled may be tried again.
            clamp.pulling = null;
            clamp.progress = MagClampPullMath.Progress.NONE;
        }
        clamp.tellClients(server);
    }

    /** Locks to the other ship whose solid block touches the clamp's face, if there is one. */
    public Status lock() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (isLocked()) {
            return set(Status.LOCKED);
        }
        ServerSubLevel own = Ships.shipAt(server, worldPosition);
        if (own == null) {
            return set(Status.NOT_ON_SHIP);
        }
        ServerSubLevel other = touching(server, own);
        if (other == null) {
            return set(Status.NOTHING_THERE);
        }
        if (NeoForge.EVENT_BUS.post(new MagClampEvent.Lock(server, worldPosition, own.getUniqueId(), other.getUniqueId())).isCanceled()) {
            return set(Status.REFUSED);
        }
        PhysicsConstraintHandle made = RockJoints.join(server, own, front(), other);
        if (made == null) {
            return set(Status.FAILED);
        }
        dropJoint();
        joint = made;
        held = other.getUniqueId();
        anchor = RockJoints.anchorOn(own, front(), other);
        heldLevel = server.dimension();
        MagClamps.hold(held, worldPosition);
        setChanged();
        NeoForge.EVENT_BUS.post(new MagClampEvent.Locked(server, worldPosition, own.getUniqueId(), other.getUniqueId()));
        return set(Status.LOCKED);
    }

    /** Lets the held ship go: it drifts on as it was. */
    public Status release() {
        if (!isLocked()) {
            return set(Status.IDLE);
        }
        letGo(MagClampEvent.LetGo.Reason.RELEASED);
        return set(Status.RELEASED);
    }

    /**
     * The other ship with a solid block just past the clamp's face, or at the middle of its front cell; null if none. Its own cell in
     * front must be clear: a clamp facing a block of its own ship touches nothing else.
     */
    @Nullable
    private ServerSubLevel touching(ServerLevel server, ServerSubLevel own) {
        BlockPos front = front();
        if (!server.getBlockState(front).getCollisionShape(server, front).isEmpty()) {
            return null;
        }
        Vec3 face = Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(facing().getNormal()).scale(0.6));
        for (Vec3 local : new Vec3[] {face, Vec3.atCenterOf(front)}) {
            ServerSubLevel ship = solidShipAt(server, own, own.logicalPose().transformPosition(local));
            if (ship != null) {
                return ship;
            }
        }
        return null;
    }

    /**
     * Looks along the line in front of its face, up to config {@code magClamp.range} blocks, for another ship's solid block to pull in,
     * past nothing of its own ship. Found, it pays a look's pull ({@link #LOOK_TICKS} ticks of {@code magClamp.pullFePerTick}) and pulls
     * until the next look; without the energy it pulls nothing.
     */
    private Status reachOut(ServerLevel server) {
        ServerSubLevel own = Ships.shipAt(server, worldPosition);
        double range = Config.MAG_CLAMP_RANGE.get();
        if (own == null || !(range > 0.0)) {
            return Status.NOTHING_THERE;
        }
        Vec3 normal = Vec3.atLowerCornerOf(facing().getNormal());
        Vec3 face = faceLocal();
        for (double along = 0.1; along <= range; along += REACH_STEP) {
            Vec3 local = face.add(normal.scale(along));
            BlockPos cell = BlockPos.containing(local);
            if (Ships.shipAt(server, cell) == own && !server.getBlockState(cell).getCollisionShape(server, cell).isEmpty()) {
                // Its own hull is in the way.
                return set(Status.NOTHING_THERE);
            }
            Vec3 point = own.logicalPose().transformPosition(local);
            ServerSubLevel other = solidShipAt(server, own, point);
            if (other != null) {
                if (MagClampPull.heldAboard(server, own, other.getUniqueId()) || MagClampPull.heldAboard(server, other, own.getUniqueId())) {
                    // A clamp of this ship holds it already, or one of its own holds this ship: there is nothing to pull it in by.
                    return set(Status.NOTHING_THERE);
                }
                if (stalled(own, other)) {
                    return set(Status.STALLED);
                }
                int left = SensorEnergy.afterUse(stored, Config.MAG_CLAMP_PULL_FE.get() * LOOK_TICKS);
                if (left < 0) {
                    return set(Status.NO_ENERGY);
                }
                if (left != stored) {
                    stored = left;
                    setChanged();
                }
                aim = new Aim(other.getUniqueId(), other.logicalPose().transformPositionInverse(point));
                return set(Status.PULLING);
            }
        }
        return set(Status.NOTHING_THERE);
    }

    /**
     * Whether pulling {@code other} has gone nowhere: the ships' distance (their centres of mass) has fallen less than {@link #STALL_GAIN}
     * over {@link #STALL_LOOKS} looks in a row (held by something stronger, or against rock between them). It stays so, paying nothing,
     * until the clamp is turned off and on, or finds another ship.
     */
    private boolean stalled(ServerSubLevel own, ServerSubLevel other) {
        if (!other.getUniqueId().equals(pulling)) {
            pulling = other.getUniqueId();
            progress = MagClampPullMath.Progress.NONE;
        }
        if (progress.stalled(STALL_LOOKS)) {
            return true;
        }
        progress = progress.look(ShipHistory.centreOfMass(own).distanceTo(ShipHistory.centreOfMass(other)), STALL_GAIN);
        return progress.stalled(STALL_LOOKS);
    }

    /** The ship other than {@code own} with a solid block at {@code point}, in the world, or null. */
    @Nullable
    private static ServerSubLevel solidShipAt(ServerLevel server, ServerSubLevel own, Vec3 point) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (ship == own || ship.isRemoved()) {
                continue;
            }
            BlockPos cell = BlockPos.containing(ship.logicalPose().transformPositionInverse(point));
            // From far away a ship's coordinates run on past its plot, and a block found there is another ship's.
            if (Ships.shipAt(server, cell) == ship && !server.getBlockState(cell).getCollisionShape(server, cell).isEmpty()) {
                return ship;
            }
        }
        return null;
    }

    /**
     * After a load, or once the held ship's chunk is back: holds it again where it is, if it still lies where it was held. If it drifted
     * off while one of them was not loaded, the clamp has lost it; so has a clamp set down in the world, its ship's blocks no ship.
     */
    private void lockAgain(ServerLevel server) {
        ServerSubLevel own = Ships.shipAt(server, worldPosition);
        if (held == null) {
            return;
        }
        if (own == null) {
            if (!Ships.inPlots(server, worldPosition)) {
                // Set down in the world with its ship's blocks (a station's Anchor, Aeronautics' disassembly), which copies its data: it is on
                // no ship and never will be, so it lets the other go, as the Asteroid Tug does, rather than say for good that it holds it.
                letGo(MagClampEvent.LetGo.Reason.LOST);
                set(Status.NOT_ON_SHIP);
            }
            return;
        }
        if (!(SubLevelContainer.getContainer(server).getSubLevel(held) instanceof ServerSubLevel other) || other.isRemoved()) {
            // Not loaded yet, or gone; a ship gone for good is let go by MagClamps.
            return;
        }
        if (!RockJoints.stillAt(server, own, front(), other, anchor)) {
            letGo(MagClampEvent.LetGo.Reason.LOST);
            set(Status.LOST);
            return;
        }
        dropJoint();
        joint = RockJoints.join(server, own, front(), other);
    }

    /** The clamp is being broken: it lets its ship go. */
    void broken() {
        if (isLocked()) {
            letGo(MagClampEvent.LetGo.Reason.BROKEN);
            set(Status.RELEASED);
        }
    }

    /** Lets the held ship go and tells the game bus why ({@link MagClampEvent.LetGo}). */
    private void letGo(MagClampEvent.LetGo.Reason reason) {
        UUID was = held;
        dropJoint();
        held = null;
        anchor = null;
        heldLevel = null;
        setChanged();
        if (was != null) {
            MagClamps.letGo(was, worldPosition);
            if (level instanceof ServerLevel server) {
                ServerSubLevel own = Ships.shipAt(server, worldPosition);
                NeoForge.EVENT_BUS.post(new MagClampEvent.LetGo(server, worldPosition, own == null ? MagClampEvent.NO_SHIP : own.getUniqueId(), was, reason));
            }
        }
    }

    private void dropJoint() {
        RockJoints.drop(joint);
        joint = null;
    }

    /** Whether the held ship is in another level than the clamp: the clamp was carried off without it. */
    private boolean elsewhere() {
        return held != null && heldLevel != null && level != null && !heldLevel.equals(level.dimension());
    }

    /** Loaded holding a ship: said at once, so a ship removed for good before the joint is made again is let go as lost. */
    @Override
    public void onLoad() {
        super.onLoad();
        MagClampPull.add(this);
        if (held != null && level instanceof ServerLevel && !elsewhere()) {
            MagClamps.hold(held, worldPosition);
        }
    }

    /** The clamp is going, unloaded or broken: its joint goes with it, and is made again when it loads. */
    @Override
    public void setRemoved() {
        aim = null;
        MagClampPull.remove(this);
        dropJoint();
        if (held != null && level instanceof ServerLevel) {
            MagClamps.letGo(held, worldPosition);
        }
        super.setRemoved();
    }

    private Status set(Status now) {
        status = now;
        return now;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = tag.hasUUID("held_ship") ? tag.getUUID("held_ship") : null;
        anchor = held == null ? null : RockJoints.loadAnchor(tag, "anchor");
        heldLevel = held == null ? null : RockJoints.loadLevel(tag, "held_level");
        computerOn = tag.getBoolean("computer_on");
        stored = Math.max(0, tag.getInt(ENERGY));
        status = held == null ? Status.IDLE : Status.LOCKED;
        if (tag.contains(SHOWN_STATUS)) {
            status = statusNamed(tag.getString(SHOWN_STATUS), status);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (held != null) {
            tag.putUUID("held_ship", held);
            RockJoints.saveAnchor(tag, "anchor", anchor);
            RockJoints.saveLevel(tag, "held_level", heldLevel);
        }
        tag.putBoolean("computer_on", computerOn);
        tag.putInt(ENERGY, stored);
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = SensorEnergy.accepted(stored, energyCapacity(), maxReceive);
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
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
