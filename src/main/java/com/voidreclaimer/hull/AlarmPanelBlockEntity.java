package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An Alarm Panel at work: one that was set off keeps calling its vessel's alarm until a hand on any panel aboard silences it, and every panel shows
 * and signals whether the alarm sounds. Saved: whether it is set off, so an alarm goes on after a restart.
 */
public class AlarmPanelBlockEntity extends BlockEntity {
    /** Ticks between two looks at the alarm. */
    public static final int EVERY = 5;
    private static final String CALLED = "called_at";
    private static final long NEVER = -1;

    /** The game time a hand set it off at, or {@link #NEVER} while it is not. */
    private long calledAt = NEVER;

    public AlarmPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ALARM_PANEL.get(), pos, state);
    }

    /** A hand on it: silences an alarm that sounds, else sets it off. What to tell the player. */
    public Component press() {
        boolean sound = !isSounding();
        sound(sound);
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, sound ? 0.7f : 0.5f);
        }
        return Component.translatable("message.void_reclaimer.alarm_panel." + (!sound ? "off" : alarm() == null ? "no_vessel" : "on"));
    }

    /** Sets the alarm off, or silences it: aboard, for the whole vessel and every panel on it. */
    public void sound(boolean sound) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long now = server.getGameTime();
        AlarmTimes alarm = alarm();
        if (alarm != null && sound) {
            alarm.start(now);
        } else if (alarm != null) {
            alarm.silence(now);
        }
        calledAt = sound ? now : NEVER;
        setChanged();
        show();
    }

    /** Whether the alarm sounds now; off a vessel, whether this panel is set off. */
    public boolean isSounding() {
        return reason() != null;
    }

    /** Why it sounds: {@code "called"} or {@code "damage"}; null while it is quiet. */
    @Nullable
    public String reason() {
        AlarmTimes alarm = alarm();
        return alarm != null && level != null ? alarm.reason(level.getGameTime()) : calledAt != NEVER ? "called" : null;
    }

    @Nullable
    private AlarmTimes alarm() {
        return level instanceof ServerLevel server ? ShipAlarms.aboard(server, worldPosition) : null;
    }

    void tick() {
        if (level == null || Math.floorMod(level.getGameTime() + worldPosition.asLong(), EVERY) != 0) {
            return;
        }
        AlarmTimes alarm = calledAt == NEVER ? null : alarm();
        if (alarm != null && alarm.silencedSince(calledAt)) {
            calledAt = NEVER;
            setChanged();
        } else if (alarm != null) {
            alarm.call(level.getGameTime());
        }
        show();
    }

    private void show() {
        BlockState state = getBlockState();
        boolean sounding = isSounding();
        if (level != null && state.getValue(AlarmPanelBlock.SOUNDING) != sounding) {
            level.setBlock(worldPosition, state.setValue(AlarmPanelBlock.SOUNDING, sounding), Block.UPDATE_CLIENTS);
            AlarmPanelBlock.tellNeighbours(level, worldPosition, state);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (calledAt != NEVER) {
            tag.putLong(CALLED, calledAt);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        calledAt = tag.contains(CALLED) ? tag.getLong(CALLED) : NEVER;
    }
}
