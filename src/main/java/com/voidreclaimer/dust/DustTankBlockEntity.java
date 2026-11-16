package com.voidreclaimer.dust;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A Dust Tank: dust held outside any body, up to {@code dust.tankCapacity} of each kind. A body stores its dust here and takes it back
 * by hand ({@link DustTankBlock}), and a Fabricator pays a job nobody is there for from it, through {@link #dustSource()}, the block
 * capability {@code void_reclaimer:dust_source}. Broken, it lets its dust out where it stood, a puff a body gathers ({@link DustSpills}).
 *
 * <p>A {@link Clearable}, so {@code /setblock} and {@code /fill}, which empty one before replacing it, spill nothing. A Sable ship that
 * takes the tank aboard spills nothing either, without that ({@code DustTankGameTests.aTankAboardAShipSpillsWhereTheShipIs}).
 */
public class DustTankBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout,
        Clearable {
    /** Its own key: a chunk's save writes "id", "x", "y", "z" and "components" over a block entity's data. */
    private static final String HELD = "held_dust";

    private DustData held = DustData.EMPTY;
    /** What its last spill let out, all kinds together, until the player who broke it is told ({@link #tellSpilled}); never saved. */
    private float spilled;
    private final Source source = new Source();

    public DustTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DUST_TANK.get(), pos, state);
    }

    /** What it holds now. */
    public DustData held() {
        return held;
    }

    /** The most of each kind it holds. */
    public static float capacity() {
        return Config.DUST_TANK_CAPACITY.get().floatValue();
    }

    /** What it offers a Fabricator, and anything else that asks for {@code void_reclaimer:dust_source}. */
    public DustSource dustSource() {
        return source;
    }

    /** Stores all of the body's dust that fits; tells the player how much, or why none. Returns how much it stored. */
    public float storeFrom(ServerPlayer player) {
        DustData body = player.getData(ModAttachments.DUST);
        Map<ResourceLocation, Float> moved = DustTransfer.whatFits(body, held, capacity());
        if (moved.isEmpty()) {
            tell(player, body.total() <= 0f ? "no_dust" : "full");
            return 0f;
        }
        player.setData(ModAttachments.DUST, DustTransfer.minus(body, moved));
        player.syncData(ModAttachments.DUST);
        set(DustTransfer.plus(held, moved, capacity()));
        float total = DustTransfer.total(moved);
        tell(player, "stored", DustTransfer.shown(total));
        return total;
    }

    /**
     * Gives the body all of the tank's dust that fits in its reserve; tells the player how much, or why none. Returns how much it gave.
     * Dust taken back was gathered once already, so it counts toward no milestone ({@code DustLedger}).
     */
    public float giveTo(ServerPlayer player) {
        DustData body = player.getData(ModAttachments.DUST);
        float reserve = DustData.capacity(player);
        Map<ResourceLocation, Float> moved = DustTransfer.whatFits(held, body, reserve);
        if (moved.isEmpty()) {
            tell(player, held.total() <= 0f ? "empty" : "reserve_full");
            return 0f;
        }
        set(DustTransfer.minus(held, moved));
        player.setData(ModAttachments.DUST, DustTransfer.plus(body, moved, reserve));
        player.syncData(ModAttachments.DUST);
        float total = DustTransfer.total(moved);
        tell(player, "took", DustTransfer.shown(total));
        return total;
    }

    /**
     * Broken: lets all it holds out where it stood, as a puff ({@link DustSpills#spill}), aboard a ship at its place in the world. In the
     * plot of a ship that is gone (taken whole through a portal, which carries the tank's dust with it, or into a black hole, or removed),
     * it has no place in the world, and nothing spills.
     */
    public void spill(ServerLevel level) {
        spilled = 0f;
        if (held.amounts().isEmpty()) {
            return;
        }
        Vec3 at = Ships.worldCentre(level, worldPosition);
        if (at == null && Ships.inPlots(level, worldPosition)) {
            VoidReclaimer.LOGGER.debug("A Dust Tank at {} went with a ship that is gone, and spilled nothing", worldPosition);
            return;
        }
        DustData out = held;
        held = DustData.EMPTY;
        setChanged();
        spilled = DustSpills.spill(level, worldPosition, at != null ? at : Vec3.atCenterOf(worldPosition), out);
    }

    /**
     * Tells {@code player}, who broke it, in the action bar how much dust it spilled, so dust broken out by accident is known to be there
     * still (the owner, 2026-11-16, {@code n1115d-spill-shows}). Nothing when it spilled none: empty, or a listener stopped it.
     */
    void tellSpilled(ServerPlayer player) {
        if (spilled > 0f) {
            tell(player, "spilled", DustTransfer.shown(spilled));
        }
        spilled = 0f;
    }

    /** Emptied without a spill: replaced by {@code /setblock} or {@code /fill}. */
    @Override
    public void clearContent() {
        set(DustData.EMPTY);
    }

    private static void tell(ServerPlayer player, String what, Object... args) {
        player.displayClientMessage(Component.translatable("message.void_reclaimer.dust_tank." + what, args), true);
    }

    private void set(DustData now) {
        if (now.equals(held)) {
            return;
        }
        held = now;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        if (held.total() <= 0f) {
            lines.add(Component.translatable("goggles.void_reclaimer.dust_tank.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        String most = DustTransfer.shown(capacity());
        var access = level == null ? null : level.registryAccess();
        held.amounts().forEach((kind, amount) -> lines.add(Component.translatable("goggles.void_reclaimer.dust_tank.kind",
                access == null ? Component.literal(kind.toString()) : DustKinds.name(access, kind), DustTransfer.shown(amount), most)
                .withStyle(ChatFormatting.GRAY)));
    }

    /** A creative pick keeps the dust. Its loot does not: broken, the tank spills it ({@link #spill}). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (held.total() > 0f) {
            components.set(ModDataComponents.HELD_DUST.get(), held);
        }
    }

    /** Placed from an item that kept its dust (a creative pick, or one broken before tanks spilled), it holds it again. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        DustData kept = input.get(ModDataComponents.HELD_DUST.get());
        if (kept != null) {
            held = kept;
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(HELD);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        if (!tag.contains(HELD)) {
            // An emptied tank saves nothing, and a client skips an empty update (IBlockEntityExtension.onDataPacket), so it would keep
            // showing the dust it had (the reviewer's point, 2026-11-14).
            DustData.CODEC.encodeStart(NbtOps.INSTANCE, DustData.EMPTY).ifSuccess(empty -> tag.put(HELD, empty));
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
        if (!held.amounts().isEmpty()) {
            DustData.CODEC.encodeStart(NbtOps.INSTANCE, held).ifSuccess(saved -> tag.put(HELD, saved))
                    .ifError(error -> VoidReclaimer.LOGGER.error("A Dust Tank at {} could not save its dust: {}", worldPosition, error.message()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = !tag.contains(HELD) ? DustData.EMPTY : DustData.CODEC.parse(NbtOps.INSTANCE, tag.get(HELD))
                .resultOrPartial(error -> VoidReclaimer.LOGGER.error("A Dust Tank at {} could not read its dust: {}", worldPosition, error))
                .orElse(DustData.EMPTY);
    }

    /** Its dust for a Fabricator: all or nothing each way, and a simulation changes nothing. */
    private final class Source implements DustSource {
        @Override
        public DustView held() {
            return held;
        }

        @Override
        public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
            if (!DustTransfer.valid(amounts) || !DustTransfer.covers(held, amounts)) {
                return false;
            }
            if (!simulate) {
                set(DustTransfer.minus(held, amounts));
            }
            return true;
        }

        @Override
        public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
            if (!DustTransfer.valid(amounts) || !DustTransfer.fits(held, amounts, capacity())) {
                return false;
            }
            if (!simulate) {
                set(DustTransfer.plus(held, amounts, capacity()));
            }
            return true;
        }
    }
}
