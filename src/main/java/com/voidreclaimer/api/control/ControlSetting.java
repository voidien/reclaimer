package com.voidreclaimer.api.control;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * One setting a Control Panel row can change on a block, registered in {@code void_reclaimer:control_setting} (a code registry). A
 * setting is for every block entity that is an instance of its {@link #target()} class, other mods' included, and reads and writes it
 * through the block entity's own methods: a write goes through the block's own setter, which keeps the value to its own rules and gives
 * back what it set. Every write from the Control Panel goes through the mod's checked apply ({@code control.Controls.apply}), which
 * checks the value's kind, refuses NaN and infinite numbers and a choice not offered, snaps a number to its step and keeps it between its
 * minimum and maximum, then fires {@code ControlSettingEvent}; never call {@code write} yourself for a player.
 *
 * <p>The kinds are fixed by design: a {@link Toggle} (on or off), a {@link Choice} (one of a list of option ids) and a {@link Slider} (a number).
 * The lang key {@code control_setting.<namespace>.<path>} names a setting (a {@code /} in the path is a {@code .}), and
 * {@code control_setting.<namespace>.<path>.<option>} each option of a {@link Choice}. A row lists a block's settings by {@link #order()},
 * then by id; one that is not {@link #shown} is left off, and one that is not {@link #active} is shown but greyed and never written.
 * Every function here is called on the server thread, with the block entity loaded; none may load a chunk.
 *
 * @param <T> the block entities it is for
 */
public sealed interface ControlSetting<T extends BlockEntity> {
    /** The class of the block entities this setting is for (a class, not an interface), matched by {@code instanceof}: a subclass's block entities have it too. */
    Class<T> target();

    /** Where it stands on a block's row: lower first; settings with the same order stand by id. */
    int order();

    /** Whether a row shows it for this block now (a box's sides, shown only while it is a box). */
    boolean shown(T blockEntity);

    /** Whether it can be changed now; a setting shown but not active is greyed and refused (a shape, in a mode with none). */
    boolean active(T blockEntity);

    /** What the row shows as its value now, built on the server (a translatable component, so each client reads its own language). */
    Component display(T blockEntity);

    /** A test that is always true: a setting always shown, or always active. */
    private static <T> Predicate<T> always() {
        return any -> true;
    }

    /** Whether this setting is for {@code blockEntity}: an instance of {@link #target()}. */
    default boolean isFor(BlockEntity blockEntity) {
        return target().isInstance(blockEntity);
    }

    /**
     * A setting that is on or off.
     *
     * @param read whether it is on now
     * @param write sets it through the block's own setter and gives back what it set
     */
    record Toggle<T extends BlockEntity>(Class<T> target, int order, Predicate<T> read, BiFunction<T, Boolean, Boolean> write,
            Predicate<T> shown, Predicate<T> active, Function<T, Component> display) implements ControlSetting<T> {
        public Toggle {
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(read, "read");
            Objects.requireNonNull(write, "write");
            Objects.requireNonNull(shown, "shown");
            Objects.requireNonNull(active, "active");
            Objects.requireNonNull(display, "display");
        }

        /** A toggle always shown and always active. */
        public Toggle(Class<T> target, int order, Predicate<T> read, BiFunction<T, Boolean, Boolean> write, Function<T, Component> display) {
            this(target, order, read, write, always(), always(), display);
        }

        public boolean read(T blockEntity) {
            return read.test(blockEntity);
        }

        /**
         * Sets it through the block's own setter; what it set, which may not be what was asked. A setter that gives back null is read
         * afterwards instead.
         */
        public boolean write(T blockEntity, boolean value) {
            Boolean set = write.apply(blockEntity, value);
            return set != null ? set : read(blockEntity);
        }

        @Override
        public boolean shown(T blockEntity) {
            return shown.test(blockEntity);
        }

        @Override
        public boolean active(T blockEntity) {
            return active.test(blockEntity);
        }

        @Override
        public Component display(T blockEntity) {
            return display.apply(blockEntity);
        }
    }

    /**
     * A setting that is one of a list of options, each an id ({@code point}, {@code plane}) the lang names.
     *
     * @param options the option ids, in the order a row steps through them: none blank, none twice, at least one
     * @param read the option it is now
     * @param write sets it through the block's own setter and gives back the option it set
     */
    record Choice<T extends BlockEntity>(Class<T> target, int order, List<String> options, Function<T, String> read,
            BiFunction<T, String, String> write, Predicate<T> shown, Predicate<T> active, Function<T, Component> display)
            implements ControlSetting<T> {
        public Choice {
            Objects.requireNonNull(target, "target");
            options = List.copyOf(options);
            if (options.isEmpty()) {
                throw new IllegalArgumentException("a choice needs at least one option");
            }
            if (new HashSet<>(options).size() != options.size() || options.stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("a choice's options are blank or named twice: " + options);
            }
            Objects.requireNonNull(read, "read");
            Objects.requireNonNull(write, "write");
            Objects.requireNonNull(shown, "shown");
            Objects.requireNonNull(active, "active");
            Objects.requireNonNull(display, "display");
        }

        /** A choice always shown and always active. */
        public Choice(Class<T> target, int order, List<String> options, Function<T, String> read, BiFunction<T, String, String> write,
                Function<T, Component> display) {
            this(target, order, options, read, write, always(), always(), display);
        }

        /** The option it is now; may be null for a block that has none, which a row shows as its {@link #display}. */
        public String read(T blockEntity) {
            return read.apply(blockEntity);
        }

        /**
         * Sets it through the block's own setter; the option it set, which may not be the one asked. A setter that gives back null is read
         * afterwards instead, and when that is null too, the option asked is taken as set: never null.
         */
        public String write(T blockEntity, String option) {
            String set = write.apply(blockEntity, option);
            if (set == null) {
                set = read(blockEntity);
            }
            return set != null ? set : option;
        }

        @Override
        public boolean shown(T blockEntity) {
            return shown.test(blockEntity);
        }

        @Override
        public boolean active(T blockEntity) {
            return active.test(blockEntity);
        }

        @Override
        public Component display(T blockEntity) {
            return display.apply(blockEntity);
        }
    }

    /**
     * A number setting (a slider), stepped as the machine screens step it: a click by {@code step}, a Shift-click by {@code bigStep}. The checked
     * apply snaps a value to the nearest whole number of steps (tenths for a step of 0.1, twentieths for 0.05) and keeps it between
     * {@code min} and {@code max}, which are read from the block entity at each call, so a range bound to a config value follows it.
     *
     * @param min the least it may be for this block now
     * @param max the most it may be for this block now
     * @param step the step of a click, above 0
     * @param bigStep the step of a Shift-click, above 0
     * @param read what it is now
     * @param write sets it through the block's own setter and gives back what it set
     */
    record Slider<T extends BlockEntity>(Class<T> target, int order, ToDoubleFunction<T> min, ToDoubleFunction<T> max, double step,
            double bigStep, ToDoubleFunction<T> read, BiFunction<T, Double, Double> write, Predicate<T> shown, Predicate<T> active,
            Function<T, Component> display) implements ControlSetting<T> {
        public Slider {
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(min, "min");
            Objects.requireNonNull(max, "max");
            if (!(step > 0 && Double.isFinite(step)) || !(bigStep > 0 && Double.isFinite(bigStep))) {
                throw new IllegalArgumentException("a number's steps must be above 0 and finite: " + step + ", " + bigStep);
            }
            Objects.requireNonNull(read, "read");
            Objects.requireNonNull(write, "write");
            Objects.requireNonNull(shown, "shown");
            Objects.requireNonNull(active, "active");
            Objects.requireNonNull(display, "display");
        }

        public double min(T blockEntity) {
            return min.applyAsDouble(blockEntity);
        }

        public double max(T blockEntity) {
            return max.applyAsDouble(blockEntity);
        }

        /** A slider always shown and always active. */
        public Slider(Class<T> target, int order, ToDoubleFunction<T> min, ToDoubleFunction<T> max, double step, double bigStep,
                ToDoubleFunction<T> read, BiFunction<T, Double, Double> write, Function<T, Component> display) {
            this(target, order, min, max, step, bigStep, read, write, always(), always(), display);
        }

        public double read(T blockEntity) {
            return read.applyAsDouble(blockEntity);
        }

        /**
         * Sets it through the block's own setter; what it set, which may not be what was asked. A setter that gives back null is read
         * afterwards instead.
         */
        public double write(T blockEntity, double value) {
            Double set = write.apply(blockEntity, value);
            return set != null ? set : read(blockEntity);
        }

        @Override
        public boolean shown(T blockEntity) {
            return shown.test(blockEntity);
        }

        @Override
        public boolean active(T blockEntity) {
            return active.test(blockEntity);
        }

        @Override
        public Component display(T blockEntity) {
            return display.apply(blockEntity);
        }
    }
}
