package com.voidreclaimer.hull;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.ModuleSet;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The set of modules on a {@link SuitRackBlock}, each with the mount it was worn on, so that it goes back where it was ({@link ModuleSet}). The
 * lower half has it. Hands only: no hopper or funnel reaches a set.
 */
public class SuitRackBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, KeepsUnread, Clearable, DropsWhole {
    private static final String SET = "set";
    private static final String MOUNT = "mount";
    private static final String ITEM = "item";
    /** How many kinds of module its goggles name before "and N more". */
    private static final int NAMED = 8;

    private List<ModuleSet.Piece> set = List.of();
    /** Entries it was saved with and can't read whole (a gone mod's module), kept as saved, never dropped (extensibility rule 9). Never sent to a client. */
    private List<CompoundTag> kept = List.of();

    public SuitRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUIT_RACK.get(), pos, state);
    }

    /** What hangs on it. Not to be changed. */
    public List<ModuleSet.Piece> set() {
        return set;
    }

    /** Hangs {@code pieces} on it in the place of what is there. */
    public void hang(List<ModuleSet.Piece> pieces) {
        set = List.copyOf(pieces);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** As it breaks: drops the set, and what it kept as saved that can be read now; the rest goes with its item. */
    void drop(Level level) {
        List<ModuleSet.Piece> hung = set;
        set = List.of();
        for (ModuleSet.Piece piece : hung) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), piece.item().copy());
        }
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry.getCompound(ITEM), "A Suit Rack");
    }

    /** What {@link #drop} leaves in the world, handed over where Create drops the block itself: Create carries none of it as storage. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        set.forEach(piece -> drops.accept(piece.item().copy()));
        if (level != null) {
            SavedStacks.readable(kept, entry -> entry.getCompound(ITEM), level.registryAccess()).forEach(drops);
        }
    }

    /** Empties it without dropping anything: Sable has copied the block into a ship, or out of one, and removes this one next. */
    @Override
    public void clearContent() {
        set = List.of();
        kept = List.of();
        setChanged();
    }

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(SET, entry -> entry.getCompound(ITEM), () -> kept, list -> kept = list));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SavedStacks.keepCarried(input.get(ModDataComponents.KEPT_UNREAD.get()), this);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        if (set.isEmpty()) {
            lines.add(Component.translatable("goggles.void_reclaimer.suit_rack.empty"));
            return;
        }
        lines.add(Component.translatable("goggles.void_reclaimer.suit_rack.set", set.size()));
        List<Component> names = BodyRules.namesGrouped(set.stream().map(piece -> piece.item().getHoverName()).toList());
        lines.addAll(names.subList(0, Math.min(names.size(), NAMED)));
        if (names.size() > NAMED) {
            lines.add(Component.translatable("goggles.void_reclaimer.suit_rack.more", names.size() - NAMED));
        }
    }

    private ListTag saveSet(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ModuleSet.Piece piece : set) {
            CompoundTag entry = new CompoundTag();
            entry.put(MOUNT, BodyData.Mount.CODEC.encodeStart(NbtOps.INSTANCE, piece.mount()).getOrThrow());
            entry.put(ITEM, piece.item().save(registries));
            list.add(entry);
        }
        return list;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.put(SET, saveSet(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = saveSet(registries);
        kept.forEach(entry -> list.add(entry.copy()));
        tag.put(SET, list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        List<ModuleSet.Piece> read = new ArrayList<>();
        List<CompoundTag> unread = new ArrayList<>();
        for (CompoundTag entry : SavedStacks.entries(tag.getList(SET, Tag.TAG_COMPOUND))) {
            Optional<BodyData.Mount> mount = BodyData.Mount.CODEC.parse(NbtOps.INSTANCE, entry.getCompound(MOUNT)).result();
            Optional<ItemStack> item = SavedStacks.readWhole(registries, entry.getCompound(ITEM));
            if (mount.isPresent() && item.isPresent()) {
                read.add(new ModuleSet.Piece(mount.get(), item.get()));
            } else {
                unread.add(entry.copy());
            }
        }
        set = List.copyOf(read);
        kept = List.copyOf(unread);
    }
}
