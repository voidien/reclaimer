package com.voidreclaimer.hull;

import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * What is painted on the sides of a {@link StenciledPlateBlock}, up to one marking a side. They are kept as they lie on the plate as it was made, and
 * the block's state says how that lies in the world, so nothing here changes as a ship or a print turns it.
 */
public final class StenciledPlateBlockEntity extends BlockEntity implements PartialSafeNBT {
    /** One painted side: what it shows, and the face it is on and how it lies there. */
    public record Side(Paint paint, Lying lies) {}

    /** The painted sides by the face each is on, on the plate as it was made, for the model. */
    public static final ModelProperty<Map<Direction, Side>> SIDES = new ModelProperty<>();
    private static final String SAVED = "sides";
    private static final String SIDE = "side";
    private static final String TURN = "turn";
    private static final String FLIPPED = "flipped";

    /** Never changed, only replaced: the chunk's mesh reads it from its own thread. */
    private Map<Direction, Side> sides = Map.of();

    public StenciledPlateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STENCILED_PLATE.get(), pos, state);
    }

    /** The painted sides by the face each is on, on the plate as it was made. */
    public Map<Direction, Side> sides() {
        return sides;
    }

    /** What is painted on the side that faces {@code facing} in the world, as it lies there; null for nothing. */
    @Nullable
    public Side on(Direction facing) {
        Lying block = Lying.of(getBlockState());
        Side side = sides.get(block.local(facing));
        return side == null ? null : new Side(side.paint(), side.lies().within(block));
    }

    /** Paints {@code side}, which lies in the world, over what is on that face. */
    void put(Side side) {
        Lying lies = side.lies().onto(Lying.of(getBlockState()));
        Map<Direction, Side> now = new EnumMap<>(Direction.class);
        now.putAll(sides);
        now.put(lies.facing(), new Side(side.paint(), lies));
        set(now);
    }

    /** Wipes the side that faces {@code facing} in the world; returns whether anything was on it. */
    boolean wipe(Direction facing) {
        Map<Direction, Side> now = new EnumMap<>(Direction.class);
        now.putAll(sides);
        boolean had = now.remove(Lying.of(getBlockState()).local(facing)) != null;
        if (had) {
            set(now);
        }
        return had;
    }

    private void set(Map<Direction, Side> now) {
        sides = Collections.unmodifiableMap(now);
        setChanged();
        if (level != null) {
            if (level.isClientSide) {
                requestModelDataUpdate();
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** The painted sides of plates that face {@code facing}, for {@link PaintedFace}. */
    static PaintedFace.Near near(Level level, Direction facing) {
        return pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate && plate.on(facing) != null ? plate.new Face(facing) : null;
    }

    /** The painted side that faces {@code facing}, while it is painted. */
    private final class Face implements PaintedFace {
        private final Direction facing;

        private Face(Direction facing) {
            this.facing = facing;
        }

        @Override
        public BlockPos place() {
            return worldPosition;
        }

        @Override
        public Lying lies() {
            return on(facing).lies();
        }

        @Override
        public Paint paint() {
            return on(facing).paint();
        }

        @Override
        public void paint(Paint paint) {
            put(new Side(paint, lies()));
        }
    }

    /** Dyes what is painted on the side that faces {@code facing}, and all of the landing circle it is in. */
    public void dye(Direction facing, net.minecraft.world.item.DyeColor to) {
        PaintedFace.Near near = level == null ? pos -> null : near(level, facing);
        PaintedFace.dye(new Face(facing), near, to);
    }

    /** Shows {@code to} on the painted side that faces {@code facing}, lying as it does. A landing circle's joins those round it. */
    public void show(Direction facing, Marking to) {
        Face face = new Face(facing);
        face.paint(face.paint().showing(to));
        if (to == Marking.LANDING_CIRCLE && level != null) {
            PaintedFace.joinRing(face, near(level, facing));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSafe(tag, registries);
    }

    /** All of it: a schematic keeps the paintings, which cost nothing. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        sides.forEach((face, side) -> {
            CompoundTag each = new CompoundTag();
            each.putString(SIDE, face.getName());
            each.putInt(TURN, side.lies().turn());
            each.putBoolean(FLIPPED, side.lies().flipped());
            side.paint().save(each);
            list.add(each);
        });
        tag.put(SAVED, list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Map<Direction, Side> read = new EnumMap<>(Direction.class);
        for (Tag each : tag.getList(SAVED, Tag.TAG_COMPOUND)) {
            CompoundTag side = (CompoundTag) each;
            Direction face = Direction.byName(side.getString(SIDE));
            if (face != null) {
                read.put(face, new Side(Paint.load(side), new Lying(face, side.getInt(TURN) & 3, side.getBoolean(FLIPPED))));
            }
        }
        sides = Collections.unmodifiableMap(read);
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(SIDES, sides).build();
    }
}
