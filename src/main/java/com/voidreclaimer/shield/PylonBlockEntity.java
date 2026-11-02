package com.voidreclaimer.shield;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/** A pylon of the Climate Shield: a ghost until its shape is filled. */
public class PylonBlockEntity extends KineticBlockEntity implements Raised {
    private static final String RAISED = "raised";
    private static final int LOOK_TICKS = 20;

    private boolean raised;

    public PylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHIELD_PYLON.get(), pos, state);
    }

    @Override
    public boolean raised() {
        return raised;
    }

    @Override
    public ResourceKey<MonolithShape> shapeKey() {
        return Pylons.SHAPE;
    }

    /** The sector it stands in. */
    public int sector() {
        return Sectors.at(worldPosition.getX(), worldPosition.getZ());
    }

    /** What a right-click says. */
    public Component readout() {
        if (!raised) {
            return Component.translatable("message.void_reclaimer.pylon.unraised", level == null ? 0 : Monoliths.left(level, worldPosition, Pylons.SHAPE).size(),
                    level == null ? 0 : Monoliths.shape(level, Pylons.SHAPE).cells().size()).withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("message.void_reclaimer.pylon.raised").withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel server && server.getGameTime() % LOOK_TICKS == 0) {
            if (!raised && Monoliths.left(server, worldPosition, Pylons.SHAPE).isEmpty()) {
                raised = true;
                setChanged();
                sendData();
                server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.5f);
            }
            Pylons.note(server, new MonolithList.Entry(worldPosition, false, raised));
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(RAISED, raised);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        raised = tag.getBoolean(RAISED);
    }
}
