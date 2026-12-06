package com.voidreclaimer.api.event;

import com.voidreclaimer.api.control.ControlSetting;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A {@link ControlSetting} of a block is written through the mod's checked apply ({@code control.Controls.apply}), on the game bus and the
 * server side: {@link Pre} before the block's setter, {@link Post} after it. Fired for every setting, an addon's included, and for any
 * block entity the setting is for. The player, when there is one, need not be at the block: a write from the Control Panel comes from
 * wherever the network reaches it, perhaps another dimension; read the block through {@link #getLevel()} and the place.
 *
 * <p>A value is a {@link Boolean} for a {@link ControlSetting.Toggle}, an option id ({@link String}) for a {@link ControlSetting.Choice}
 * and a {@link Double} for a {@link ControlSetting.Number}.
 */
public abstract class ControlSettingEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockEntity blockEntity;
    private final ResourceLocation id;
    private final ControlSetting<?> setting;
    @Nullable
    private final ServerPlayer player;

    protected ControlSettingEvent(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting<?> setting,
            @Nullable ServerPlayer player) {
        this.level = level;
        this.pos = pos;
        this.blockEntity = blockEntity;
        this.id = id;
        this.setting = setting;
        this.player = player;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block; on a vessel, in the vessel's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** The block entity written to: an instance of the setting's target class. */
    public BlockEntity getBlockEntity() {
        return blockEntity;
    }

    /** The setting's id in {@code void_reclaimer:control_setting}. */
    public ResourceLocation getId() {
        return id;
    }

    public ControlSetting<?> getSetting() {
        return setting;
    }

    /** The player writing it, or null when no player does (an addon). */
    @Nullable
    public ServerPlayer getPlayer() {
        return player;
    }

    /**
     * About to write {@link #getValue()}, which has passed the checks (its kind, a finite number snapped to the step and kept in the
     * range, an option offered). Cancel it and nothing is written. Change the value and the new one is checked the same way and
     * written; a value of the wrong kind, a number that is not finite or an option not offered is then refused, and nothing is written.
     */
    public static final class Pre extends ControlSettingEvent implements ICancellableEvent {
        private Object value;

        public Pre(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting<?> setting,
                @Nullable ServerPlayer player, Object value) {
            super(level, pos, blockEntity, id, setting, player);
            this.value = Objects.requireNonNull(value, "value");
        }

        /** The value to write. */
        public Object getValue() {
            return value;
        }

        public void setValue(Object value) {
            this.value = Objects.requireNonNull(value, "value");
        }
    }

    /** The block's setter has run; {@link #getValue()} is what it set, which may not be what was asked. Not cancellable. */
    public static final class Post extends ControlSettingEvent {
        private final Object value;

        public Post(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting<?> setting,
                @Nullable ServerPlayer player, Object value) {
            super(level, pos, blockEntity, id, setting, player);
            this.value = Objects.requireNonNull(value, "value");
        }

        /** What the setter set. */
        public Object getValue() {
            return value;
        }
    }
}
