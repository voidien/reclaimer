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
 * server side: a {@link Pre} before the block's setter, a {@link Post} after it. Fired for every setting, an addon's included, and for any
 * block entity the setting is for. The player, when there is one, need not be at the block: a write from the Control Panel comes from
 * wherever the network reaches it, perhaps another dimension; read the block through {@link #getLevel()} and the place.
 *
 * <p>Each kind has its own pair, whose value is typed (the owner's answer n1206c-csa-q1): {@link TogglePre} and {@link TogglePost} carry a
 * {@code boolean}, {@link ChoicePre} and {@link ChoicePost} an option id, {@link SliderPre} and {@link SliderPost} a {@code double}. Listen
 * to the ones you want: the bus takes no listener on the abstract {@link Pre}, {@link Post} or this class.
 */
public abstract class ControlSettingEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockEntity blockEntity;
    private final ResourceLocation id;
    @Nullable
    private final ServerPlayer player;

    protected ControlSettingEvent(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, @Nullable ServerPlayer player) {
        this.level = level;
        this.pos = pos;
        this.blockEntity = blockEntity;
        this.id = id;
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

    /** The setting written: each kind's events give it as that kind. */
    public abstract ControlSetting<?> getSetting();

    /** The player writing it, or null when no player does (an addon). */
    @Nullable
    public ServerPlayer getPlayer() {
        return player;
    }

    /**
     * About to write the value, which has passed the checks (an option offered; a finite number snapped to the step and kept in the
     * range). Cancel it and nothing is written. Change the value and the new one is checked the same way: an option not offered or a
     * number that is not finite is then refused, and nothing is written; a number is snapped and kept in range again.
     */
    public abstract static class Pre extends ControlSettingEvent implements ICancellableEvent {
        protected Pre(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, @Nullable ServerPlayer player) {
            super(level, pos, blockEntity, id, player);
        }
    }

    /** The block's setter has run; the value is what it set, which may not be what was asked. Not cancellable. */
    public abstract static class Post extends ControlSettingEvent {
        protected Post(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, @Nullable ServerPlayer player) {
            super(level, pos, blockEntity, id, player);
        }
    }

    /** A {@link ControlSetting.Toggle} is about to be set on or off. */
    public static final class TogglePre extends Pre {
        private final ControlSetting.Toggle<?> setting;
        private boolean value;

        public TogglePre(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Toggle<?> setting,
                @Nullable ServerPlayer player, boolean value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = value;
        }

        @Override
        public ControlSetting.Toggle<?> getSetting() {
            return setting;
        }

        /** On or off, to write. */
        public boolean getValue() {
            return value;
        }

        public void setValue(boolean value) {
            this.value = value;
        }
    }

    /** A {@link ControlSetting.Toggle} was set. */
    public static final class TogglePost extends Post {
        private final ControlSetting.Toggle<?> setting;
        private final boolean value;

        public TogglePost(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Toggle<?> setting,
                @Nullable ServerPlayer player, boolean value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = value;
        }

        @Override
        public ControlSetting.Toggle<?> getSetting() {
            return setting;
        }

        /** What the setter set. */
        public boolean getValue() {
            return value;
        }
    }

    /** A {@link ControlSetting.Choice} is about to be set to an option. */
    public static final class ChoicePre extends Pre {
        private final ControlSetting.Choice<?> setting;
        private String value;

        public ChoicePre(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Choice<?> setting,
                @Nullable ServerPlayer player, String value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = Objects.requireNonNull(value, "value");
        }

        @Override
        public ControlSetting.Choice<?> getSetting() {
            return setting;
        }

        /** The option id to write, one the choice offers. */
        public String getValue() {
            return value;
        }

        /** An option id; one the choice does not offer is refused. */
        public void setValue(String value) {
            this.value = Objects.requireNonNull(value, "value");
        }
    }

    /** A {@link ControlSetting.Choice} was set. */
    public static final class ChoicePost extends Post {
        private final ControlSetting.Choice<?> setting;
        private final String value;

        public ChoicePost(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Choice<?> setting,
                @Nullable ServerPlayer player, String value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = Objects.requireNonNull(value, "value");
        }

        @Override
        public ControlSetting.Choice<?> getSetting() {
            return setting;
        }

        /** The option the setter set. */
        public String getValue() {
            return value;
        }
    }

    /** A {@link ControlSetting.Slider} is about to be set to a number. */
    public static final class SliderPre extends Pre {
        private final ControlSetting.Slider<?> setting;
        private double value;

        public SliderPre(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Slider<?> setting,
                @Nullable ServerPlayer player, double value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = value;
        }

        @Override
        public ControlSetting.Slider<?> getSetting() {
            return setting;
        }

        /** The number to write, on the step and in the range. */
        public double getValue() {
            return value;
        }

        /** A number; it is snapped and kept in range again, and NaN or infinity is refused. */
        public void setValue(double value) {
            this.value = value;
        }
    }

    /** A {@link ControlSetting.Slider} was set. */
    public static final class SliderPost extends Post {
        private final ControlSetting.Slider<?> setting;
        private final double value;

        public SliderPost(ServerLevel level, BlockPos pos, BlockEntity blockEntity, ResourceLocation id, ControlSetting.Slider<?> setting,
                @Nullable ServerPlayer player, double value) {
            super(level, pos, blockEntity, id, player);
            this.setting = setting;
            this.value = value;
        }

        @Override
        public ControlSetting.Slider<?> getSetting() {
            return setting;
        }

        /** What the setter set. */
        public double getValue() {
            return value;
        }
    }
}
