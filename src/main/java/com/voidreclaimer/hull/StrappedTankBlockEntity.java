package com.voidreclaimer.hull;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * One piece of a Strapped Fuel Tank and its share of what is in it. The pieces of a row hold one fluid together, spread evenly, up to {@code
 * shipBlocks.strappedTankCapacity} a piece; each saves its own share, so there is no piece that matters more than another and a tank cut in
 * two has in each half what was there. Pieces with another fluid in them are another tank, though they touch, until one of the two is empty.
 *
 * <p>A {@link Clearable}: a Sable vessel copies a block, empties it and only then takes it away, so nothing is handed on as it is lifted.
 */
public class StrappedTankBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, Clearable,
        com.voidreclaimer.machine.SharedTank {
    /** Its own key: a chunk's save writes "id", "x", "y", "z" and "components" over a block entity's data. */
    private static final String HELD = "held_fluid";
    /** Ticks from a change to when clients and comparators hear of it: fluid that flows changes a tank every tick. */
    static final int TELL = 8;
    /** The most pieces of one tank, either way from the one asked. */
    private static final int LONGEST = 256;

    private FluidStack share = FluidStack.EMPTY;
    /** A fluid of a mod that is gone, kept as it was saved; the piece holds nothing else meanwhile and is part of no row. */
    @Nullable
    private Tag unread;
    private final IFluidHandler handler = new Handler();

    public StrappedTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STRAPPED_FUEL_TANK.get(), pos, state);
    }

    /** Millibuckets a piece holds. */
    public static int capacity() {
        return Config.STRAPPED_TANK_CAPACITY.get();
    }

    /** The tank this piece is part of, for anything that fills or empties one, whichever side it asks. */
    public IFluidHandler handler() {
        return handler;
    }

    @Override
    public List<BlockPos> tankBlocks() {
        return row().pieces().stream().map(BlockEntity::getBlockPos).toList();
    }

    /** What this piece itself holds. */
    public FluidStack share() {
        return share;
    }

    /** One tank as it is now: its pieces from the low end to the high, what is in it, and how much. */
    public record Row(List<StrappedTankBlockEntity> pieces, FluidStack fluid, int total) {
        public int capacity() {
            return (int) Math.min(Integer.MAX_VALUE, (long) pieces.size() * StrappedTankBlockEntity.capacity());
        }

        /** The most it has room for, which is nothing when the config was lowered under what it holds. */
        int room() {
            return Math.max(0, capacity() - total);
        }

        /** Sets how much of {@code fluid} is in it, spread over its pieces. */
        void set(FluidStack fluid, int total) {
            int[] shares = TankShares.even(total, pieces.size());
            for (int i = 0; i < shares.length; i++) {
                pieces.get(i).hold(shares[i] == 0 ? FluidStack.EMPTY : fluid.copyWithAmount(shares[i]));
            }
        }
    }

    /** The tank this piece is part of, looked up each time: pieces come and go. */
    public Row row() {
        return row(FluidStack.EMPTY);
    }

    /** The same for {@code wanted}: an empty piece between two fluids is part of the tank with that one, and not of the one at its low end. */
    private Row row(FluidStack wanted) {
        Deque<StrappedTankBlockEntity> pieces = new ArrayDeque<>();
        pieces.add(this);
        FluidStack fluid = share.isEmpty() ? wanted : share;
        if (level != null && unread == null && getBlockState().hasProperty(StrappedTankBlock.AXIS)) {
            Direction.Axis axis = getBlockState().getValue(StrappedTankBlock.AXIS);
            for (int way = -1; way <= 1; way += 2) {
                for (int i = 1; i < LONGEST; i++) {
                    BlockPos at = worldPosition.relative(axis, way * i);
                    StrappedTankBlockEntity piece = piece(level, at, axis);
                    if (piece == null || piece.unread != null
                            || !piece.share.isEmpty() && !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(piece.share, fluid)) {
                        break;
                    }
                    fluid = fluid.isEmpty() ? piece.share : fluid;
                    if (way < 0) {
                        pieces.addFirst(piece);
                    } else {
                        pieces.addLast(piece);
                    }
                }
            }
        }
        int total = 0;
        for (StrappedTankBlockEntity piece : pieces) {
            total += piece.share.getAmount();
        }
        return new Row(new ArrayList<>(pieces), fluid, total);
    }

    /** Broken out of its row along {@code axis}: the pieces on either side take what they have room for ({@link TankShares#handOver}). */
    void handOver(ServerLevel level, Direction.Axis axis) {
        if (share.isEmpty()) {
            return;
        }
        FluidStack left = share;
        share = FluidStack.EMPTY;
        Row low = beside(level, axis, -1, left), high = beside(level, axis, 1, left);
        int[] shares = TankShares.handOver(left.getAmount(), low == null ? 0 : low.room(), high == null ? 0 : high.room());
        if (shares[0] > 0) {
            low.set(left, low.total() + shares[0]);
        }
        if (shares[1] > 0) {
            high.set(left, high.total() + shares[1]);
        }
    }

    /** The tank on one side that takes {@code fluid}, or null for none. */
    @Nullable
    private Row beside(ServerLevel level, Direction.Axis axis, int way, FluidStack fluid) {
        StrappedTankBlockEntity piece = piece(level, worldPosition.relative(axis, way), axis);
        if (piece == null || piece.unread != null || !piece.share.isEmpty() && !FluidStack.isSameFluidSameComponents(piece.share, fluid)) {
            return null;
        }
        return piece.row(fluid);
    }

    /** The piece at {@code at} of a tank along {@code axis}. One that is being broken has its block entity a moment longer than its block, and is none. */
    @Nullable
    private static StrappedTankBlockEntity piece(net.minecraft.world.level.Level level, BlockPos at, Direction.Axis axis) {
        return level.isLoaded(at) && StrappedTankBlock.goesOn(level.getBlockState(at), axis) && level.getBlockEntity(at) instanceof StrappedTankBlockEntity piece ? piece : null;
    }

    /** Whether the piece beside this one is another tank: it holds another fluid, or either holds one that can't be read. An empty piece joins both. */
    boolean apartFrom(StrappedTankBlockEntity other) {
        return unread != null || other.unread != null
                || !share.isEmpty() && !other.share.isEmpty() && !FluidStack.isSameFluidSameComponents(share, other.share);
    }

    private void hold(FluidStack now) {
        if (FluidStack.matches(share, now)) {
            return;
        }
        share = now;
        changed();
    }

    private void changed() {
        setChanged();
        lookSoon();
    }

    /** Has the block's own tick look at its ends and tell clients and comparators, {@link #TELL} ticks from now. */
    private void lookSoon() {
        if (level instanceof ServerLevel server && !server.getBlockTicks().hasScheduledTick(worldPosition, getBlockState().getBlock())) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), TELL);
        }
    }

    /**
     * Its ends are looked at again soon after it is set or loaded. Sable moves a vessel's blocks without {@code onPlace}, so a tank that
     * leaves a station's behind would stay open where that one was.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        lookSoon();
    }

    @Override
    public void clearContent() {
        share = FluidStack.EMPTY;
        unread = null;
        changed();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        Row row = row();
        if (row.total() == 0) {
            lines.add(Component.translatable("goggles.void_reclaimer.strapped_fuel_tank.empty", row.capacity()).withStyle(ChatFormatting.GRAY));
        } else {
            MachineGoggles.tank(lines, row.fluid().getHoverName(), row.fluid().copyWithAmount(row.total()), row.capacity());
        }
        if (row.pieces().size() > 1) {
            lines.add(Component.translatable("goggles.void_reclaimer.strapped_fuel_tank.pieces", row.pieces().size()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        if (!tag.contains(HELD)) {
            // A client skips an update with nothing in it, and would keep showing what the piece held.
            tag.put(HELD, new CompoundTag());
        }
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (unread != null) {
            tag.put(HELD, unread.copy());
        } else if (!share.isEmpty()) {
            tag.put(HELD, share.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag saved = tag.getCompound(HELD);
        share = saved.isEmpty() ? FluidStack.EMPTY : FluidStack.parse(registries, saved).orElse(FluidStack.EMPTY);
        unread = saved.isEmpty() || !share.isEmpty() ? null : saved.copy();
    }

    /** The whole row as one tank. */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            Row row = row();
            return row.total() == 0 ? FluidStack.EMPTY : row.fluid().copyWithAmount(row.total());
        }

        @Override
        public int getTankCapacity(int tank) {
            return row().capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || unread != null) {
                return 0;
            }
            Row row = row();
            if (row.total() > 0 && !FluidStack.isSameFluidSameComponents(row.fluid(), resource)) {
                return 0;
            }
            int moved = Math.min(resource.getAmount(), row.room());
            if (moved > 0 && action.execute()) {
                row.set(resource, row.total() + moved);
            }
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            Row row = row();
            return resource.isEmpty() || !FluidStack.isSameFluidSameComponents(row.fluid(), resource) ? FluidStack.EMPTY : drain(row, resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int most, FluidAction action) {
            return drain(row(), most, action);
        }

        private FluidStack drain(Row row, int most, FluidAction action) {
            int moved = Math.min(most, row.total());
            if (moved <= 0) {
                return FluidStack.EMPTY;
            }
            FluidStack out = row.fluid().copyWithAmount(moved);
            if (action.execute()) {
                row.set(out, row.total() - moved);
            }
            return out;
        }
    }
}
