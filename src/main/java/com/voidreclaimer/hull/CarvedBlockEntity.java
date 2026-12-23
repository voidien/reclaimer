package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * The pieces of a {@link CarvedBlock}. They leave it only in its own item, which carries them whole ({@link ModDataComponents#CARVING}), so it
 * drops nothing of itself; pieces it can't read go into the item as they were saved. A schematic keeps them and asks for the blocks they are cut from, a block for every 128 pieces or part of them.
 */
public final class CarvedBlockEntity extends BlockEntity implements PartialSafeNBT, SpecialBlockEntityItemRequirement, TransformableBlockEntity, DropsWhole, KeepsUnread {
    /** The pieces, for the model. */
    public static final ModelProperty<Carving> CARVING = new ModelProperty<>();
    static final String SAVED = "carving";

    @Nullable
    private Carving carving;
    /** A saved carving it can't read at all, to save again as it was. */
    @Nullable
    private Tag unread;
    @Nullable
    private VoxelShape shape;
    @Nullable
    private Direction shapeFacing;

    public CarvedBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARVED_BLOCK.get(), pos, state);
    }

    /** Its pieces, as they stand facing north; null until they are known, as a client's block is for a moment. */
    @Nullable
    public Carving carving() {
        return carving;
    }

    /** Has these pieces now, facing as the block does; none at all takes the block away. */
    public void carve(Carving now) {
        if (level == null || level.isClientSide) {
            return;
        }
        if (now.count() == 0) {
            level.removeBlock(worldPosition, false);
            return;
        }
        stand(getBlockState().getValue(CarvedBlock.FACING), now);
    }

    /** Has these pieces and faces this way, in one step: a schematic's level does not tell a block entity of the state it was given. */
    private void stand(Direction facing, Carving now) {
        set(now);
        setChanged();
        BlockState state = CarvedBlock.of(getBlockState().setValue(CarvedBlock.FACING, facing), now);
        if (state != level.getBlockState(worldPosition)) {
            level.setBlock(worldPosition, state, Block.UPDATE_ALL);
        }
        light();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
    }

    private void set(@Nullable Carving now) {
        carving = now;
        unread = null;
        shape = null;
    }

    /** The outline of its pieces, turned as the block is; null while they are not known. */
    @Nullable
    VoxelShape outline(Direction facing) {
        if (carving == null) {
            return null;
        }
        VoxelShape made = shape;
        if (made == null || shapeFacing != facing) {
            made = Turns.turn(carving.shape(), Turns.to(facing));
            shape = made;
            shapeFacing = facing;
        }
        return made;
    }

    /** Gives the chunk the light of its brightest pieces to keep; one that needs power has none here. */
    private void light() {
        KeptLight.set(level, worldPosition, carving == null ? 0
                : carving.materials().stream().mapToInt(m -> m.state() == null ? 0 : m.state().getLightEmission()).max().orElse(0));
    }

    /** Also as a ship sets it down in another chunk, whose own list of lights has none here yet. */
    @Override
    public void onLoad() {
        super.onLoad();
        light();
    }

    private void write(CompoundTag tag) {
        if (carving != null) {
            tag.put(SAVED, Carving.CODEC.encodeStart(NbtOps.INSTANCE, carving).getOrThrow());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
        if (unread != null) {
            tag.put(SAVED, unread.copy());
        }
    }

    private void read(@Nullable Tag saved) {
        // One with no pieces, from an edited file, is kept as saved too: it would stand with nothing to see or to aim at.
        set(saved == null ? null : Carving.CODEC.parse(NbtOps.INSTANCE, saved).result().filter(read -> read.count() > 0).orElse(null));
        unread = saved != null && carving == null ? saved.copy() : null;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Carving was = carving;
        read(tag.get(SAVED));
        if (level != null) {
            light();
            if (level.isClientSide && !java.util.Objects.equals(was, carving)) {
                requestModelDataUpdate();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // A client skips an update with nothing in it, and would go on showing the pieces that went.
        tag.putBoolean("empty", carving == null);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What a schematic keeps: the pieces, which hold no more than blocks and their ways round. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag);
    }

    /** The blocks its pieces are cut from; one of a mod that is gone can't be printed. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        if (carving == null) {
            return ItemRequirement.INVALID;
        }
        Map<Item, Integer> pieces = new LinkedHashMap<>();
        for (Map.Entry<Carving.Material, Integer> each : carving.counts().entrySet()) {
            Item item = each.getKey().state() == null ? Items.AIR : each.getKey().state().getBlock().asItem();
            if (item == Items.AIR) {
                return ItemRequirement.INVALID;
            }
            pieces.merge(item, each.getValue(), Integer::sum);
        }
        List<ItemStack> stacks = new ArrayList<>();
        pieces.forEach((item, count) -> stacks.add(new ItemStack(item, Math.ceilDiv(count, Carving.PIECES))));
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, stacks);
    }

    /**
     * A contraption that stops tipped over has tipped its pieces with it, and a print can mirror them. A turn about the vertical is in the
     * block's state already ({@link CarvedBlock#transform}).
     */
    @Override
    public void transform(BlockEntity self, StructureTransform transform) {
        boolean mirrored = transform.mirror != null && transform.mirror != Mirror.NONE;
        boolean flat = transform.rotationAxis == null || transform.rotationAxis == Direction.Axis.Y;
        if (carving == null || flat && !mirrored || level == null) {
            return;
        }
        Direction was = getBlockState().getValue(CarvedBlock.FACING);
        if (transform.rotationAxis == Direction.Axis.Y) {
            was = Rotation.values()[(4 - transform.rotation.ordinal()) % 4].rotate(was); // the way it faced before the turn
        }
        // Which way the pieces are thin now, in the world; a turn that ends thin east and west is one that is thin north and south, turned.
        Vec3 through = Turns.turn(Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, carving.thin()).getNormal()).add(0.5, 0.5, 0.5), Turns.to(was)).subtract(0.5, 0.5, 0.5);
        Direction.Axis thin = Direction.getNearest(transform.applyWithoutOffsetUncentered(through)).getAxis();
        Direction facing = thin == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
        Carving from = carving;
        Carving.Material[] by = new Carving.Material[Carving.PIECES];
        Vec3 middle = new Vec3(0.5, 0.5, 0.5);
        // Each old piece's middle, taken to where it is now.
        Carving to = Carving.empty(thin == Direction.Axis.Y ? Direction.Axis.Y : Direction.Axis.Z);
        for (int piece = 0; piece < Carving.PIECES; piece++) {
            Carving.Material material = from.at(piece);
            Vec3 world = Turns.turn(from.middle(piece), Turns.to(was)).subtract(middle);
            Vec3 now = Turns.turn(transform.applyWithoutOffsetUncentered(world).add(middle), Turns.back(facing));
            by[to.pieceAt(now.x, now.y, now.z)] = material == null || material.state() == null ? material
                    : Carving.Material.of(transform.apply(material.state().rotate(Turns.to(was))).rotate(Turns.back(facing)));
        }
        stand(facing, Carving.of(to.thin(), by));
    }

    @Override
    public ModelData getModelData() {
        return carving == null ? ModelData.EMPTY : ModelData.builder().with(CARVING, carving).build();
    }

    /** The look of most of it: what it sounds as. */
    public Optional<BlockState> most() {
        return carving == null ? Optional.empty() : carving.counts().entrySet().stream().filter(e -> e.getKey().state() != null)
                .max(Map.Entry.comparingByValue()).map(e -> e.getKey().state());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModDataComponents.CARVING.get(), carving);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** The carving it can't read, for its item to carry; read again when it is set down, for its mod may be back. */
    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(SAVED, entry -> entry, () -> unread instanceof CompoundTag tag ? List.of(tag) : List.of(), kept -> {
            if (carving == null && !kept.isEmpty()) {
                read(kept.get(0));
            }
        }));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Carving from = input.get(ModDataComponents.CARVING.get());
        if (from != null) {
            set(from);
        }
        SavedStacks.keepCarried(input.get(ModDataComponents.KEPT_UNREAD.get()), this);
        if (level != null) {
            light();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SAVED);
    }
}
