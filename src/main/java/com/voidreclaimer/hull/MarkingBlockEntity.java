package com.voidreclaimer.hull;

import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * What a {@link MarkingBlock} shows, its colour, and its place in a landing circle. A marking saved under a name no datapack has now is kept as it
 * was saved and looks like a line.
 */
public final class MarkingBlockEntity extends BlockEntity implements PartialSafeNBT {
    /** What it shows, for the model. */
    public record Look(Marking marking, MarkRing ring) {}

    public static final ModelProperty<Look> LOOK = new ModelProperty<>();
    private static final String MARKING = "marking";
    private static final String COLOR = "color";
    private static final String WIDE = "ring_wide";
    private static final String ACROSS = "ring_across";
    private static final String DOWN = "ring_down";

    private Marking marking = Marking.LINE;
    /** The name it was saved under when there is no such marking. */
    @Nullable
    private String unknown;
    private DyeColor color = DyeColor.WHITE;
    private MarkRing ring = MarkRing.ALONE;

    public MarkingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MARKING.get(), pos, state);
    }

    public Marking marking() {
        return marking;
    }

    /** The name it is saved under. */
    public String savedName() {
        return unknown == null ? marking.name() : unknown;
    }

    public DyeColor color() {
        return color;
    }

    /** Its place in its landing circle; {@link MarkRing#ALONE} for anything else. */
    public MarkRing ring() {
        return ring;
    }

    /** Shows {@code to}, in the colour it had, or that marking's own if it was never dyed. A landing circle's joins those round it. */
    public void show(Marking to) {
        color = colorAs(to);
        marking = to;
        unknown = null;
        ring = MarkRing.ALONE;
        changed();
        if (to.circle() && level != null && !level.isClientSide) {
            joinRing();
        }
    }

    /** The colour it has once it shows {@code to}: the one it was dyed, or that marking's own. */
    DyeColor colorAs(Marking to) {
        return color == marking.plain() || !marking.dyed() ? to.plain() : color;
    }

    /** Dyes it, and all of the landing circle it is in. */
    public void dye(DyeColor to) {
        eachOfRing(each -> {
            if (each.color != to) {
                each.color = to;
                each.changed();
            }
        });
    }

    /** The marking {@code across} to the right of this one and {@code down} from it as this one lies, if it is a landing circle's on the same side and lies the same way. */
    @Nullable
    private MarkingBlockEntity beside(int across, int down) {
        return level == null ? null : beside(level, worldPosition, getBlockState(), across, down, marking);
    }

    @Nullable
    private static MarkingBlockEntity beside(Level level, BlockPos pos, BlockState state, int across, int down, Marking like) {
        BlockPos at = pos.relative(MarkingBlock.right(state), across).relative(MarkingBlock.side(state, 2), down);
        return level.isLoaded(at) && level.getBlockState(at) == state && level.getBlockEntity(at) instanceof MarkingBlockEntity there
                && like.circle() && there.marking.equals(like) ? there : null;
    }

    /** The place a landing circle's marking put at {@code pos} as {@code state} would take in the circle it makes there; null when it makes none. */
    @Nullable
    static MarkRing wouldJoin(Level level, BlockPos pos, BlockState state, Marking marking) {
        return MarkRing.square((across, down) -> {
            MarkingBlockEntity there = across == 0 && down == 0 ? null : beside(level, pos, state, across, down, marking);
            return across == 0 && down == 0 ? MarkRing.ALONE : there == null ? null : there.ring;
        });
    }

    private void joinRing() {
        MarkRing place = wouldJoin(level, worldPosition, getBlockState(), marking);
        if (place == null) {
            return;
        }
        for (int down = 0; down < place.wide(); down++) {
            for (int across = 0; across < place.wide(); across++) {
                MarkingBlockEntity there = beside(across - place.across(), down - place.down());
                if (there != null) {
                    there.ring = new MarkRing(place.wide(), across, down);
                    there.changed();
                }
            }
        }
    }

    private void eachOfRing(java.util.function.Consumer<MarkingBlockEntity> each) {
        MarkRing own = ring;
        for (int down = 0; down < own.wide(); down++) {
            for (int across = 0; across < own.wide(); across++) {
                boolean self = across == own.across() && down == own.down();
                MarkingBlockEntity there = self ? this : beside(across - own.across(), down - own.down());
                if (there != null && there.ring.equals(new MarkRing(own.wide(), across, down))) {
                    each.accept(there);
                }
            }
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            if (level.isClientSide) {
                requestModelDataUpdate();
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSafe(tag, registries);
    }

    /** All of it: a schematic keeps the look, and it costs the one item whatever that is. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString(MARKING, savedName());
        tag.putString(COLOR, color.getName());
        if (ring.wide() > 1) {
            tag.putInt(WIDE, ring.wide());
            tag.putInt(ACROSS, ring.across());
            tag.putInt(DOWN, ring.down());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String name = tag.getString(MARKING);
        Marking known = Marking.of(registries, name);
        marking = known == null ? Marking.plainLine(registries) : known;
        unknown = known == null && !name.isEmpty() ? name : null;
        color = DyeColor.byName(tag.getString(COLOR), marking.plain());
        ring = marking.circle() ? MarkRing.of(tag.getInt(WIDE), tag.getInt(ACROSS), tag.getInt(DOWN)) : MarkRing.ALONE;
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
        return ModelData.builder().with(LOOK, new Look(marking, ring)).build();
    }
}
