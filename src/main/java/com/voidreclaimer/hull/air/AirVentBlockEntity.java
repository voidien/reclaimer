package com.voidreclaimer.hull.air;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.Config;
import com.voidreclaimer.hull.AirlockRoom;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * An Air Vent and its share of the air in its room (room air, PR 2).
 *
 * <p><b>Who holds the gas:</b> each millibucket is held, and saved, by one vent and no other: the one that let it in. A room's air is what the
 * vents in it hold together, added up when it is asked for, and there is no record of the room beside that. So a room that is joined or split,
 * lifted aboard a vessel or half unloaded moves no gas at all. Only two things move a share: a vent that lets gas out takes its own first and
 * then the others', and a vent that is broken hands its share to the nearest one left in its room, or loses it with the last.
 *
 * <p><b>Who looks:</b> which vents share a room is found by {@link AirlockRoom}, by one of them for them all, every {@link #LOOK_EVERY} ticks.
 * Gas goes in and out only of a room that is closed and all loaded; until then each vent keeps what it has.
 *
 * <p>A {@link Clearable}: a Sable vessel copies a block, empties it and only then takes it away, so nothing is handed on as it is lifted. It also
 * takes it away as a moved block, which {@link AirVentBlock} hands nothing on for: either guard alone is enough.
 */
public class AirVentBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, Clearable {
    /** Ticks between two looks at a closed room. */
    public static final int LOOK_EVERY = 100;
    /** The most ticks between two looks at one that isn't closed: each that finds it so doubles the wait up to this. */
    private static final int LOOK_LEAST = 400;
    /** The fewest ticks between two looks others ask for, so two vents that never agree on their room can't have each other look every tick. */
    private static final int LOOK_GAP = 10;
    /** Ticks between two moves of gas from or to a tank it is on. */
    static final int MOVE_EVERY = 5;
    /** Ticks between two times clients are told what its goggles say, if that has changed. */
    private static final int TELL_EVERY = 20;

    /** What it knows of its room, as its goggles and a computer read it. */
    public static final String LOOKING = "looking", CLOSED = "closed", OPEN = "open", UNLOADED = "unloaded";

    private static final String STATUS = "vent_status", SIZE = "room_size", FULL = "room_full", VENTS = "room_vents", HOLE = "room_hole", TOTAL = "room_";
    private static final String[] HELD = {"held_oxygen", "held_carbon_dioxide"};

    /**
     * A room's air as one of its vents tells it.
     *
     * @param size          blocks of room, 0 unless it is closed
     * @param full          the most millibuckets it takes, 0 unless it is closed
     * @param oxygen        millibuckets in the room; of a room that isn't closed, only what this vent keeps
     * @param carbonDioxide the same of carbon dioxide
     * @param vents         the vents that share it, this one too
     * @param hole          where a room that isn't closed lets out, from this vent, if one place does
     */
    public record Air(String status, int size, int full, long oxygen, long carbonDioxide, int vents, @Nullable BlockPos hole) {
        public boolean closed() {
            return status.equals(CLOSED);
        }

        long of(RoomGas gas) {
            return gas == RoomGas.OXYGEN ? oxygen : carbonDioxide;
        }
    }

    private static final Air UNKNOWN = new Air(LOOKING, 0, 0, 0, 0, 1, null);

    /** Millibuckets of each {@link RoomGas} this vent holds. */
    private final int[] held = new int[RoomGas.values().length];
    private final IFluidHandler handler = new Handler();

    private String status = LOOKING;
    private int size;
    /** The vents of its closed room, this one too, as of the last look; empty when it knows of none. */
    private List<BlockPos> room = List.of();
    @Nullable
    private BlockPos hole;
    private int untilLook;
    private int lookWait = LOOK_EVERY;
    /** When it last heard of its room. */
    private long heardAt = -LOOK_GAP;
    /** What it promised to take of each gas in the tick {@link #promisedAt} and has not been brought yet ({@link AirShares#kept}). Never saved: it ends with the tick. */
    private final int[] promised = new int[RoomGas.values().length];
    private long promisedAt = -1;
    private long lookNanos;
    /** What clients were told last; on a client, what it was told. */
    private Air told = UNKNOWN;

    public AirVentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_VENT.get(), pos, state);
    }

    // ---- the room ---------------------------------------------------------------------------------------------------------------

    void tick(ServerLevel level) {
        if (--untilLook <= 0) {
            look(level);
        }
        long at = level.getGameTime() + worldPosition.asLong();
        if (at % MOVE_EVERY == 0) {
            moveTank(level);
        }
        if (at % TELL_EVERY == 0) {
            Air now = air();
            if (!now.equals(told)) {
                told = now;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Looks at its room, for every vent in it. */
    private void look(ServerLevel level) {
        long began = System.nanoTime();
        AirlockRoom.Vented found = AirlockRoom.vented(level, worldPosition, getBlockState());
        lookNanos = System.nanoTime() - began;
        if (!found.closed()) {
            hear(level, found.loaded() ? OPEN : UNLOADED, 0, List.of(), found.hole());
            return;
        }
        List<BlockPos> all = new ArrayList<>(found.vents());
        all.addFirst(worldPosition);
        List<BlockPos> shared = List.copyOf(all);
        for (BlockPos at : shared) {
            if (vent(level, at) instanceof AirVentBlockEntity vent) {
                vent.hear(level, CLOSED, found.size(), shared, null);
            }
        }
    }

    /** Takes what a look found. A vent it shared a room with and does not any more looks for itself soon. */
    private void hear(ServerLevel level, String status, int size, List<BlockPos> room, @Nullable BlockPos hole) {
        List<BlockPos> before = this.room;
        this.status = status;
        this.size = size;
        this.room = room;
        this.hole = hole;
        lookWait = status.equals(CLOSED) ? LOOK_EVERY : Math.min(LOOK_LEAST, lookWait * 2);
        untilLook = lookWait;
        heardAt = level.getGameTime();
        for (BlockPos at : before) {
            if (!room.contains(at) && !at.equals(worldPosition) && vent(level, at) instanceof AirVentBlockEntity left) {
                left.lookSoon();
            }
        }
    }

    /** Has it look at its next tick, or {@link #LOOK_GAP} ticks after it last heard of its room. */
    void lookSoon() {
        if (level != null) {
            untilLook = (int) Math.clamp(heardAt + LOOK_GAP - level.getGameTime(), 0, Math.max(0, untilLook));
        }
    }

    /** The vent at {@code at}, or null; it loads no chunk. One that is being broken has its block entity a moment longer than its block, and is none. */
    @Nullable
    private static AirVentBlockEntity vent(ServerLevel level, BlockPos at) {
        return level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof AirVentBlock && level.getBlockEntity(at) instanceof AirVentBlockEntity vent ? vent : null;
    }

    /** The vents of its closed room, itself first; null while gas can't move: the room isn't closed, or a vent of it isn't loaded. */
    @Nullable
    private List<AirVentBlockEntity> sharers() {
        if (isRemoved() || !status.equals(CLOSED) || !(level instanceof ServerLevel server)) {
            return null;
        }
        List<AirVentBlockEntity> sharers = new ArrayList<>(room.size());
        sharers.add(this);
        for (BlockPos at : room) {
            if (!server.isLoaded(at)) {
                return null;
            }
            if (!at.equals(worldPosition) && vent(server, at) instanceof AirVentBlockEntity vent) {
                sharers.add(vent);
            }
        }
        return sharers;
    }

    private static int[] shares(List<AirVentBlockEntity> sharers, RoomGas gas) {
        return sharers.stream().mapToInt(vent -> vent.held(gas)).toArray();
    }

    private static long total(List<AirVentBlockEntity> sharers) {
        long total = 0;
        for (RoomGas gas : RoomGas.values()) {
            total += AirShares.total(shares(sharers, gas));
        }
        return total;
    }

    private int full() {
        return AirShares.full(size, Config.ROOM_AIR_PER_BLOCK.get());
    }

    /** Its room's air now; on a client, as it was last told. */
    public Air air() {
        if (level == null || level.isClientSide()) {
            return told;
        }
        List<AirVentBlockEntity> sharers = sharers();
        if (sharers == null) {
            String now = status.equals(CLOSED) ? UNLOADED : status;
            return new Air(now, 0, 0, held(RoomGas.OXYGEN), held(RoomGas.CARBON_DIOXIDE), 1, hole == null ? null : hole.subtract(worldPosition));
        }
        return new Air(CLOSED, size, full(), AirShares.total(shares(sharers, RoomGas.OXYGEN)), AirShares.total(shares(sharers, RoomGas.CARBON_DIOXIDE)), sharers.size(), null);
    }

    /** What this vent itself holds of {@code gas}, in millibuckets: a share of its room's. */
    public int held(RoomGas gas) {
        return held[gas.ordinal()];
    }

    /** Whether the vent at {@code at} was in its closed room at the last look; itself too. */
    public boolean sharesWith(BlockPos at) {
        return at.equals(worldPosition) || room.contains(at);
    }

    /** How long its last look at the room took, in nanoseconds; 0 for a vent another one looked for. */
    public long lookNanos() {
        return lookNanos;
    }

    /** Ticks until it looks at its room again, or another vent of it does first. */
    public int untilLook() {
        return Math.max(0, untilLook);
    }

    /** Where the hole a look found is in the world, or null for none. */
    @Nullable
    public Vec3 holeInWorld() {
        BlockPos from = air().hole();
        return from == null || level == null ? null : Ships.worldCentre(level, worldPosition.offset(from));
    }

    public AirVentMode mode() {
        return getBlockState().getValue(AirVentBlock.MODE);
    }

    /** Sets what it does. */
    public void setMode(AirVentMode mode) {
        if (level != null && mode != mode()) {
            level.setBlock(worldPosition, getBlockState().setValue(AirVentBlock.MODE, mode), Block.UPDATE_ALL);
        }
    }

    // ---- gas in and out ---------------------------------------------------------------------------------------------------------

    /** How much of {@code offered} its room takes now. */
    private int room(int offered) {
        List<AirVentBlockEntity> sharers = sharers();
        return sharers == null ? 0 : AirShares.taken(offered, total(sharers), full());
    }

    /** Puts {@code amount} into its own share. */
    private void in(RoomGas gas, int amount) {
        if (amount > 0) {
            held[gas.ordinal()] = AirShares.joined(held(gas), amount);
            setChanged();
        }
    }

    /** What its room has of {@code gas} to let out, up to {@code most}. */
    private int has(RoomGas gas, int most) {
        List<AirVentBlockEntity> sharers = sharers();
        return sharers == null ? 0 : (int) Math.clamp(AirShares.total(shares(sharers, gas)), 0, Math.max(0, most));
    }

    /** Takes {@code amount} out of the shares, its own first. */
    private void out(RoomGas gas, int amount) {
        List<AirVentBlockEntity> sharers = sharers();
        if (sharers == null || amount <= 0) {
            return;
        }
        int[] out = AirShares.out(amount, shares(sharers, gas));
        for (int i = 0; i < out.length; i++) {
            if (out[i] > 0) {
                sharers.get(i).held[gas.ordinal()] -= out[i];
                sharers.get(i).setChanged();
            }
        }
    }

    @Nullable
    private static RoomGas gas(FluidStack stack) {
        for (RoomGas gas : RoomGas.values()) {
            if (!stack.isEmpty() && gas.is(stack)) {
                return gas;
            }
        }
        return null;
    }

    /** A pipe pushes and pulls by itself; a tank right behind the vent does not, so the vent does it, at {@code air.ventRate}. */
    private void moveTank(ServerLevel level) {
        Direction facing = getBlockState().getValue(AirVentBlock.FACING);
        BlockPos behind = worldPosition.relative(facing.getOpposite());
        IFluidHandler tank = level.isLoaded(behind) ? level.getCapability(Capabilities.FluidHandler.BLOCK, behind, facing) : null;
        if (tank == null) {
            return;
        }
        int left = Config.AIR_VENT_RATE.get() * MOVE_EVERY;
        if (mode() == AirVentMode.FILL) {
            for (int i = 0; i < tank.getTanks() && left > 0; i++) {
                FluidStack there = tank.getFluidInTank(i);
                RoomGas gas = gas(there);
                int want = gas == null ? 0 : room(Math.min(left, there.getAmount()));
                if (want > 0) {
                    int got = tank.drain(there.copyWithAmount(want), IFluidHandler.FluidAction.EXECUTE).getAmount();
                    in(gas, got);
                    left -= got;
                }
            }
            return;
        }
        for (RoomGas gas : mode().out()) {
            FluidStack some = gas.stack(has(gas, left));
            if (!some.isEmpty()) {
                int put = Math.min(some.getAmount(), tank.fill(some.copy(), IFluidHandler.FluidAction.EXECUTE));
                out(gas, put);
                left -= put;
            }
        }
    }

    /** What a pipe behind it, or anything else on that side, reaches the room's air through; null on every other side. */
    @Nullable
    public IFluidHandler handler(@Nullable Direction side) {
        return side == null || side == getBlockState().getValue(AirVentBlock.FACING).getOpposite() ? handler : null;
    }

    /** Broken where {@code stood} was: the nearest vent it can reach takes its share. With none left the share is gone, as the room's record is. */
    void handOver(ServerLevel level, BlockState stood) {
        if (held(RoomGas.OXYGEN) > 0 || held(RoomGas.CARBON_DIOXIDE) > 0) {
            for (BlockPos at : AirlockRoom.vented(level, worldPosition, stood).vents()) {
                if (vent(level, at) instanceof AirVentBlockEntity nearest) {
                    for (RoomGas gas : RoomGas.values()) {
                        nearest.in(gas, held(gas));
                    }
                    break;
                }
            }
            clearContent();
        }
        for (BlockPos at : room) {
            // Where it stood may be a hole now, as over a pipe through the wall.
            if (!at.equals(worldPosition) && vent(level, at) instanceof AirVentBlockEntity left) {
                left.lookSoon();
            }
        }
    }

    @Override
    public void clearContent() {
        java.util.Arrays.fill(held, 0);
        setChanged();
    }

    // ---- what it says -----------------------------------------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        Air air = air();
        lines.add(mode().title().copy().withStyle(ChatFormatting.GRAY));
        if (air.closed()) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "air_vent.room", air.size(), air.full());
            for (RoomGas gas : RoomGas.values()) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "air_vent.gas", gas.title(), air.of(gas), air.full() == 0 ? 0 : Math.round(air.of(gas) * 100.0 / air.full()));
            }
            if (air.vents() > 1) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "air_vent.vents", air.vents());
            }
            return;
        }
        Vec3 out = holeInWorld();
        if (air.status().equals(OPEN) && out != null) {
            BlockPos at = BlockPos.containing(out);
            MachineGoggles.say(lines, ChatFormatting.GOLD, "air_vent.hole", at.getX(), at.getY(), at.getZ(), AirlockRoom.MOST);
        } else {
            MachineGoggles.say(lines, air.status().equals(LOOKING) ? ChatFormatting.GRAY : ChatFormatting.GOLD, "air_vent." + air.status(), AirlockRoom.MOST);
        }
        if (air.oxygen() + air.carbonDioxide() > 0) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "air_vent.keeps", air.oxygen(), air.carbonDioxide());
        }
    }

    // ---- saved and sent ---------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (RoomGas gas : RoomGas.values()) {
            if (held(gas) > 0) {
                tag.putInt(HELD[gas.ordinal()], held(gas));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (RoomGas gas : RoomGas.values()) {
            held[gas.ordinal()] = Math.max(0, tag.getInt(HELD[gas.ordinal()]));
        }
        if (tag.contains(STATUS)) {
            told = new Air(tag.getString(STATUS), tag.getInt(SIZE), tag.getInt(FULL), tag.getLong(TOTAL + RoomGas.OXYGEN.id()), tag.getLong(TOTAL + RoomGas.CARBON_DIOXIDE.id()),
                    tag.getInt(VENTS), tag.contains(HOLE) ? BlockPos.of(tag.getLong(HOLE)) : null);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        Air air = air();
        tag.putString(STATUS, air.status());
        tag.putInt(SIZE, air.size());
        tag.putInt(FULL, air.full());
        tag.putInt(VENTS, air.vents());
        for (RoomGas gas : RoomGas.values()) {
            tag.putLong(TOTAL + gas.id(), air.of(gas));
        }
        if (air.hole() != null) {
            tag.putLong(HOLE, air.hole().asLong());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The room's air as two tanks, one a gas: filled only while the vent fills, emptied only of what it is set to let out. */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return RoomGas.values().length;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            RoomGas gas = RoomGas.values()[tank];
            return gas.stack((int) Math.min(Integer.MAX_VALUE, air().of(gas)));
        }

        @Override
        public int getTankCapacity(int tank) {
            return air().full();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return RoomGas.values()[tank].is(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            RoomGas gas = mode() == AirVentMode.FILL ? gas(resource) : null;
            if (gas == null || level == null) {
                return 0;
            }
            if (promisedAt != level.getGameTime()) {
                promisedAt = level.getGameTime();
                java.util.Arrays.fill(promised, 0);
            }
            int free = room(resource.getAmount());
            int owed = promised[gas.ordinal()];
            if (action.simulate()) {
                promised[gas.ordinal()] = Math.max(owed, free);
                return free;
            }
            int taken = AirShares.kept(resource.getAmount(), free, owed);
            promised[gas.ordinal()] = Math.max(0, owed - taken);
            in(gas, taken);
            return taken;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            RoomGas gas = gas(resource);
            // Only the fluid it gives, not another of the gas's tag: what is asked for is what comes out.
            return gas == null || !FluidStack.isSameFluidSameComponents(resource, gas.stack(1)) ? FluidStack.EMPTY : drain(gas, resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int most, FluidAction action) {
            for (RoomGas gas : mode().out()) {
                FluidStack out = drain(gas, most, action);
                if (!out.isEmpty()) {
                    return out;
                }
            }
            return FluidStack.EMPTY;
        }

        private FluidStack drain(RoomGas gas, int most, FluidAction action) {
            FluidStack out = mode().out().contains(gas) ? gas.stack(has(gas, most)) : FluidStack.EMPTY;
            if (action.execute()) {
                out(gas, out.getAmount());
            }
            return out;
        }
    }
}
