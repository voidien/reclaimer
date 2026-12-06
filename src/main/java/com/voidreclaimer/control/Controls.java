package com.voidreclaimer.control;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.api.event.ControlSettingEvent;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A block's Control Panel settings ({@link ControlSetting}, the registry {@code void_reclaimer:control_setting}) and the one checked way to
 * write one, {@link #apply}. This checks what is written, not who writes or from where: a write from afar passes
 * {@code ControlReach.check} first (see this package's CLAUDE.md).
 */
public final class Controls {
    /** One setting of a block, with its id. */
    public record Entry(ResourceLocation id, ControlSetting<?> setting) {}

    /** Why a write was refused, in the order {@link #apply} checks. */
    public enum Refusal {
        /** The block entity is removed, or not in a server level. */
        GONE,
        /** No setting has that id. */
        UNKNOWN,
        /** The setting is for block entities of another class. */
        WRONG_BLOCK,
        /** The setting is not shown for this block now. */
        HIDDEN,
        /** The setting is shown but cannot be changed now. */
        INACTIVE,
        /** The value is not of the setting's kind (a {@link Boolean}, an option id, a number). */
        WRONG_KIND,
        /** The number is NaN or infinite. */
        NOT_FINITE,
        /** The block's range is not finite, or its least is above its most. */
        NO_RANGE,
        /** The option is not one the choice offers. */
        NOT_OFFERED,
        /** A {@code ControlSettingEvent.Pre} listener cancelled it. */
        CANCELLED
    }

    /** What {@link #apply} did: the value the block's setter set, or why nothing was written. */
    public record Result(@Nullable Object value, @Nullable Refusal refusal) {
        public boolean applied() {
            return refusal == null;
        }

        static Result refused(Refusal refusal) {
            return new Result(null, refusal);
        }
    }

    /** A value checked for a setting: the value to write (snapped and kept in range for a number), or why it is refused. */
    record Checked(@Nullable Object value, @Nullable Refusal refusal) {
        static Checked ok(Object value) {
            return new Checked(value, null);
        }

        static Checked refused(Refusal refusal) {
            return new Checked(null, refusal);
        }
    }

    /** Each block entity class's settings, in row order: the registry is filled once, at start-up, so it never goes stale. */
    private static final Map<Class<?>, List<Entry>> BY_CLASS = new ConcurrentHashMap<>();
    /** Below this a step's inverse counts as whole, so a step of 0.1 snaps as the screens do, on {@code Math.round(x * 10) / 10.0}. */
    private static final double WHOLE = 1e-9;

    private Controls() {}

    /**
     * The settings {@code blockEntity} has, in row order (by order, then id), shown or not: ask {@code shown} and {@code active} for each, as
     * they change with the block. Cached per block entity class, as a setting is matched by {@code instanceof}.
     */
    public static List<Entry> settingsOf(BlockEntity blockEntity) {
        return BY_CLASS.computeIfAbsent(blockEntity.getClass(), type -> settingsFor(type, ModRegistries.CONTROL_SETTINGS.entrySet().stream()
                .map(entry -> new Entry(entry.getKey().location(), entry.getValue())).toList()));
    }

    /** Those of {@code all} for block entities of class {@code type}, by order and then id. */
    static List<Entry> settingsFor(Class<?> type, List<Entry> all) {
        List<Entry> found = new ArrayList<>();
        for (Entry entry : all) {
            if (entry.setting().target().isAssignableFrom(type)) {
                found.add(entry);
            }
        }
        found.sort(Comparator.comparingInt((Entry entry) -> entry.setting().order()).thenComparing(Entry::id));
        return List.copyOf(found);
    }

    /**
     * Writes {@code value} to the setting {@code id} of {@code blockEntity}, on the server: a {@link Boolean} for a toggle, an option id for a
     * choice, a number for a slider. Refused, with nothing written, for a block entity gone, an unknown id, a setting of another
     * class, one hidden or inactive now, a value of the wrong kind, a number that is NaN or infinite, a range that is not one, or an
     * option not offered. A number is snapped to the setting's step and kept in its range, read now. Then the kind's
     * {@code ControlSettingEvent} Pre fires, which may cancel or change the value (a changed one is checked again the same way); the block's
     * own setter writes it, and the kind's Post fires with what it set (a setter that gives back null is read instead).
     *
     * @param player who writes it, or null for none (an addon)
     */
    public static Result apply(BlockEntity blockEntity, ResourceLocation id, Object value, @Nullable ServerPlayer player) {
        if (blockEntity.isRemoved() || !(blockEntity.getLevel() instanceof ServerLevel level)) {
            return Result.refused(Refusal.GONE);
        }
        ControlSetting<?> setting = ModRegistries.CONTROL_SETTINGS.get(id);
        if (setting == null) {
            return Result.refused(Refusal.UNKNOWN);
        }
        return apply(level, blockEntity, id, setting, value, player);
    }

    private static <T extends BlockEntity> Result apply(ServerLevel level, BlockEntity blockEntity, ResourceLocation id, ControlSetting<T> setting,
            Object value, @Nullable ServerPlayer player) {
        if (!setting.isFor(blockEntity)) {
            return Result.refused(Refusal.WRONG_BLOCK);
        }
        T target = setting.target().cast(blockEntity);
        if (!setting.shown(target)) {
            return Result.refused(Refusal.HIDDEN);
        }
        if (!setting.active(target)) {
            return Result.refused(Refusal.INACTIVE);
        }
        Checked asked = check(setting, target, value);
        if (asked.refusal() != null) {
            return Result.refused(asked.refusal());
        }
        BlockPos pos = blockEntity.getBlockPos();
        switch (setting) {
            case ControlSetting.Toggle<T> toggle -> {
                var pre = NeoForge.EVENT_BUS.post(new ControlSettingEvent.TogglePre(level, pos, blockEntity, id, toggle, player, (Boolean) asked.value()));
                if (pre.isCanceled()) {
                    return Result.refused(Refusal.CANCELLED);
                }
                boolean set = toggle.write(target, pre.getValue());
                NeoForge.EVENT_BUS.post(new ControlSettingEvent.TogglePost(level, pos, blockEntity, id, toggle, player, set));
                return new Result(set, null);
            }
            case ControlSetting.Choice<T> choice -> {
                var pre = NeoForge.EVENT_BUS.post(new ControlSettingEvent.ChoicePre(level, pos, blockEntity, id, choice, player, (String) asked.value()));
                if (pre.isCanceled()) {
                    return Result.refused(Refusal.CANCELLED);
                }
                Checked written = check(setting, target, pre.getValue());
                if (written.refusal() != null) {
                    return Result.refused(written.refusal());
                }
                String set = choice.write(target, (String) written.value());
                NeoForge.EVENT_BUS.post(new ControlSettingEvent.ChoicePost(level, pos, blockEntity, id, choice, player, set));
                return new Result(set, null);
            }
            case ControlSetting.Slider<T> slider -> {
                var pre = NeoForge.EVENT_BUS.post(new ControlSettingEvent.SliderPre(level, pos, blockEntity, id, slider, player, (Double) asked.value()));
                if (pre.isCanceled()) {
                    return Result.refused(Refusal.CANCELLED);
                }
                Checked written = check(setting, target, pre.getValue());
                if (written.refusal() != null) {
                    return Result.refused(written.refusal());
                }
                double set = slider.write(target, (Double) written.value());
                NeoForge.EVENT_BUS.post(new ControlSettingEvent.SliderPost(level, pos, blockEntity, id, slider, player, set));
                return new Result(set, null);
            }
        }
    }

    /**
     * {@code value} checked for {@code setting} on {@code blockEntity}: its kind, a number finite, snapped to the step and kept in the range
     * read now, an option offered. Reads the block only through the setting's own range.
     */
    static <T extends BlockEntity> Checked check(ControlSetting<T> setting, T blockEntity, Object value) {
        return switch (setting) {
            case ControlSetting.Toggle<T> toggle -> value instanceof Boolean on ? Checked.ok(on) : Checked.refused(Refusal.WRONG_KIND);
            case ControlSetting.Choice<T> choice -> !(value instanceof String option) ? Checked.refused(Refusal.WRONG_KIND)
                    : choice.options().contains(option) ? Checked.ok(option) : Checked.refused(Refusal.NOT_OFFERED);
            case ControlSetting.Slider<T> slider -> {
                if (!(value instanceof Number asked)) {
                    yield Checked.refused(Refusal.WRONG_KIND);
                }
                double wanted = asked.doubleValue();
                if (!Double.isFinite(wanted)) {
                    yield Checked.refused(Refusal.NOT_FINITE);
                }
                double min = slider.min(blockEntity);
                double max = slider.max(blockEntity);
                if (!Double.isFinite(min) || !Double.isFinite(max) || min > max) {
                    yield Checked.refused(Refusal.NO_RANGE);
                }
                yield Checked.ok(snap(wanted, slider.step(), min, max));
            }
        };
    }

    /**
     * {@code value} on the nearest whole number of {@code step}s from 0, then kept from {@code min} to {@code max}. A step whose inverse is
     * whole (0.1, 0.05, 1) snaps as the machine screens do, {@code Math.round(value * 10) / 10.0} for tenths, so three tenths is 0.3 exactly.
     */
    public static double snap(double value, double step, double min, double max) {
        double inverse = 1.0 / step;
        long whole = Math.round(inverse);
        double snapped = whole > 0 && Math.abs(inverse - whole) < WHOLE ? Math.round(value * whole) / (double) whole : Math.round(value / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }
}
