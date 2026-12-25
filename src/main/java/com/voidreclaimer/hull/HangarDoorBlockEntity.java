package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * A Hangar Door's place in its door's motion, as a Sliding Hatch's, with the hull paint it wears and whether its two halves have room in
 * front ({@link HangarDoorBlock}). A paint this version doesn't know is kept as saved and shown as plain Hull Plate.
 */
public class HangarDoorBlockEntity extends SlidingHatchBlockEntity {
    /** What its model reads: the name of its paint's {@link HullGrade}. */
    public static final ModelProperty<String> PAINT = new ModelProperty<>();
    private static final String SAVED_PAINT = "paint";
    private static final String SAVED_CROWDED = "crowded";

    private String paint = HullGrade.STANDARD.name();
    private boolean crowded;
    @Nullable
    private AABB foldBox;
    private int foldBoxTravel;
    /** Client: what its renderer last worked out, for as long as nothing of it changes. */
    @Nullable
    private Object drawn;

    public HangarDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HANGAR_DOOR.get(), pos, state);
    }

    /** The name of the {@link HullGrade} it is painted as. */
    public String paint() {
        return paint;
    }

    void paint(String paint) {
        if (!this.paint.equals(paint)) {
            this.paint = paint;
            changed();
        }
    }

    /** Whether something stood in the way of its two halves when it set off, so that it folds in a zigzag this time. */
    public boolean crowded() {
        return crowded;
    }

    void crowded(boolean crowded) {
        if (this.crowded != crowded) {
            this.crowded = crowded;
            changed();
        }
    }

    /** How it folds as it now stands: what a wrench set, or the zigzag while there is no room for halves. */
    public DoorFold fold() {
        return crowded ? DoorFold.ZIGZAG : getBlockState().getValue(HangarDoorBlock.FOLD);
    }

    @Nullable
    public Object drawn() {
        return drawn;
    }

    public void drawn(@Nullable Object drawn) {
        this.drawn = drawn;
    }

    @Override
    public ModelData getModelData() {
        return super.getModelData().derive().with(PAINT, paint).build();
    }

    /** As a Sliding Hatch's, and as far out of the door and past its frame as its halves can reach. */
    @Override
    public AABB renderBox() {
        AABB plain = super.renderBox();
        if (mesh().meshed()) {
            return plain;
        }
        if (foldBox == null || foldBoxTravel != travel()) {
            foldBox = new AABB(worldPosition).inflate(travel() + 1);
            foldBoxTravel = travel();
        }
        return foldBox;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(SAVED_PAINT, paint);
        if (crowded) {
            tag.putBoolean(SAVED_CROWDED, true);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        String was = paint;
        paint = tag.contains(SAVED_PAINT) ? tag.getString(SAVED_PAINT) : HullGrade.STANDARD.name();
        crowded = tag.getBoolean(SAVED_CROWDED);
        super.loadAdditional(tag, registries);
        // Painted while shut: the chunk mesh draws it, so its section is built again.
        if (level != null && level.isClientSide() && !was.equals(paint) && mesh().meshed()) {
            meshChanged();
        }
    }
}
