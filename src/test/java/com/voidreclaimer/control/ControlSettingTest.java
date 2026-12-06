package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.api.control.ControlSetting;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.Test;

/**
 * The checks of {@link Controls#apply} that need no world: a number snapped and kept in range as the machine screens step it, NaN and
 * infinity refused, a choice's options, the kinds, and a block's settings in row order. The settings here ignore their block entity, so
 * none is made (that needs the game); the GameTests write through real ones.
 */
class ControlSettingTest {
    /** A block entity class a setting can be for; never made. */
    private abstract static class Lamp extends BlockEntity {
        private Lamp() {
            super(null, null, null);
        }
    }

    /** A subclass: a setting for {@link Lamp} is for it too. */
    private abstract static class BigLamp extends Lamp {}

    private static ControlSetting.Slider<BlockEntity> number(double step, double min, double max) {
        return number(step, () -> min, () -> max);
    }

    private static ControlSetting.Slider<BlockEntity> number(double step, java.util.function.DoubleSupplier min, java.util.function.DoubleSupplier max) {
        return new ControlSetting.Slider<>(BlockEntity.class, 0, be -> min.getAsDouble(), be -> max.getAsDouble(), step, step * 5, be -> 0,
                (be, value) -> value, be -> true, be -> true, be -> Component.empty());
    }

    private static ControlSetting.Slider<BlockEntity> number(double step, double bigStep) {
        return new ControlSetting.Slider<>(BlockEntity.class, 0, be -> 0, be -> 1, step, bigStep, be -> 0, (be, value) -> value, be -> true,
                be -> true, be -> Component.empty());
    }

    private static ControlSetting.Choice<BlockEntity> choice(String... options) {
        return new ControlSetting.Choice<>(BlockEntity.class, 0, List.of(options), be -> options[0], (be, option) -> option, be -> true,
                be -> true, be -> Component.empty());
    }

    private static <T extends BlockEntity> ControlSetting.Toggle<T> toggle(Class<T> target, int order) {
        return new ControlSetting.Toggle<>(target, order, be -> false, (be, on) -> on, be -> true, be -> true, be -> Component.empty());
    }

    private static Controls.Checked check(ControlSetting<BlockEntity> setting, Object value) {
        return Controls.check(setting, null, value);
    }

    @Test
    void aStrengthSnapsToTheTenthsTheGravityScreenStepsTo() {
        // GravityGeneratorMenu.strengthAfter: (Math.round(strength * 10) + tenths) / 10.0, kept to -1 up to 1.
        for (int at = -10; at <= 10; at++) {
            for (int tenths = -12; tenths <= 12; tenths++) {
                double strength = at / 10.0;
                double screen = Math.max(-1, Math.min(1, (Math.round(strength * 10.0) + tenths) / 10.0));
                assertEquals(screen, Controls.snap(strength + tenths * 0.1, 0.1, -1, 1), 0.0, "strength " + strength + " stepped " + tenths);
            }
        }
        assertEquals(0.3, Controls.snap(0.1 + 0.1 + 0.1, 0.1, -1, 1), 0.0);
        assertEquals(0.3, Controls.snap(0.27, 0.1, -1, 1), 0.0);
        assertEquals(0.0, Controls.snap(-0.04, 0.1, -1, 1), 0.0);
    }

    @Test
    void aMassSnapsToTheTwentiethsItsScreenStepsTo() {
        // ArtificialMassMenu: (Math.round(mass * 20) + twentieths) / 20.0.
        for (int at = 0; at <= 40; at++) {
            for (int twentieths = -3; twentieths <= 3; twentieths++) {
                double mass = at / 20.0;
                double screen = Math.max(0, Math.min(2, (Math.round(mass * 20.0) + twentieths) / 20.0));
                assertEquals(screen, Controls.snap(mass + twentieths * 0.05, 0.05, 0, 2), 0.0, "mass " + mass + " stepped " + twentieths);
            }
        }
        assertEquals(0.35, Controls.snap(0.36, 0.05, 0, 2), 0.0);
    }

    @Test
    void aSlidersNumberIsKeptInItsRangeAndOnItsStep() {
        assertEquals(1.0, Controls.snap(-5, 1, 1, 64), 0.0);
        assertEquals(64.0, Controls.snap(900, 1, 1, 64), 0.0);
        assertEquals(15.0, Controls.snap(13, 5, 0, 100), 0.0);
        assertEquals(1.5, Controls.snap(1.4, 0.5, 0, 2), 0.0);
        // A range bound that is not on the step is reached, never passed.
        assertEquals(0.25, Controls.snap(0.3, 0.1, 0, 0.25), 0.0);
        assertEquals(12.0, ((Double) check(number(1, 1, 64), 12.4f).value()), 0.0, "a float is a number too");
        assertEquals(7.0, ((Double) check(number(1, 1, 64), 7).value()), 0.0, "an int is a number too");
    }

    @Test
    void nanAndInfinityAreRefusedAndSoIsABrokenRange() {
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertEquals(Controls.Refusal.NOT_FINITE, check(number(0.1, -1, 1), bad).refusal(), "the value " + bad);
            assertEquals(Controls.Refusal.NO_RANGE, check(number(0.1, -1, bad), 0.5).refusal(), "the most " + bad);
            assertEquals(Controls.Refusal.NO_RANGE, check(number(0.1, bad, 1), 0.5).refusal(), "the least " + bad);
        }
        assertEquals(Controls.Refusal.NO_RANGE, check(number(1, 5, 4), 4.5).refusal(), "a least above the most");
    }

    @Test
    void aRangeBoundToAConfigValueIsReadAtEachCheck() {
        AtomicReference<Double> configured = new AtomicReference<>(32.0);
        var radius = number(1, () -> 1, configured::get);
        assertEquals(32.0, (Double) check(radius, 100).value(), 0.0);
        configured.set(48.0);
        assertEquals(48.0, (Double) check(radius, 100).value(), 0.0, "the range was kept from an earlier check");
        configured.set(8.0);
        assertEquals(8.0, (Double) check(radius, 20).value(), 0.0);
    }

    @Test
    void aChoiceTakesOnlyAnOptionItOffers() {
        var mode = choice("point", "plane");
        assertEquals("plane", check(mode, "plane").value());
        assertEquals(Controls.Refusal.NOT_OFFERED, check(mode, "box").refusal());
        assertEquals(Controls.Refusal.NOT_OFFERED, check(mode, "").refusal());
        assertEquals(Controls.Refusal.WRONG_KIND, check(mode, 1).refusal());
        assertThrows(IllegalArgumentException.class, () -> choice());
        assertThrows(IllegalArgumentException.class, () -> choice("point", "point"));
        assertThrows(IllegalArgumentException.class, () -> choice("point", " "));
    }

    @Test
    void eachKindTakesOnlyItsOwnKindOfValue() {
        ControlSetting<BlockEntity> on = toggle(BlockEntity.class, 0);
        assertEquals(Boolean.TRUE, check(on, true).value());
        assertEquals(Controls.Refusal.WRONG_KIND, check(on, "true").refusal());
        assertEquals(Controls.Refusal.WRONG_KIND, check(on, 1).refusal());
        assertEquals(Controls.Refusal.WRONG_KIND, check(number(1, 0, 9), true).refusal());
        assertEquals(Controls.Refusal.WRONG_KIND, check(number(1, 0, 9), "3").refusal());
    }

    @Test
    void aSlidersStepsMustBeAboveZeroAndFinite() {
        for (double bad : new double[] {0, -0.1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> number(bad, 1), "a step of " + bad);
            assertThrows(IllegalArgumentException.class, () -> number(0.1, bad), "a big step of " + bad);
        }
        assertEquals(0.5, number(0.1, 0.5).bigStep(), 0.0);
    }

    @Test
    void aBlocksSettingsStandByOrderThenIdAndOnlyForItsClass() {
        var lampLate = new Controls.Entry(ResourceLocation.fromNamespaceAndPath("a", "late"), toggle(Lamp.class, 20));
        var lampB = new Controls.Entry(ResourceLocation.fromNamespaceAndPath("b", "same"), toggle(Lamp.class, 10));
        var lampA = new Controls.Entry(ResourceLocation.fromNamespaceAndPath("a", "same"), toggle(Lamp.class, 10));
        var bigOnly = new Controls.Entry(ResourceLocation.fromNamespaceAndPath("a", "big"), toggle(BigLamp.class, 0));
        var any = new Controls.Entry(ResourceLocation.fromNamespaceAndPath("z", "any"), toggle(BlockEntity.class, 15));
        List<Controls.Entry> all = List.of(lampLate, bigOnly, any, lampB, lampA);
        assertEquals(List.of(lampA, lampB, any, lampLate), Controls.settingsFor(Lamp.class, all));
        assertEquals(List.of(bigOnly, lampA, lampB, any, lampLate), Controls.settingsFor(BigLamp.class, all), "a subclass has its parent's settings");
        assertEquals(List.of(any), Controls.settingsFor(BlockEntity.class, all));
    }

    @Test
    void aShortConstructorMakesASettingAlwaysShownAndActive() {
        var toggle = new ControlSetting.Toggle<BlockEntity>(BlockEntity.class, 3, be -> true, (be, on) -> on, be -> Component.empty());
        var choice = new ControlSetting.Choice<BlockEntity>(BlockEntity.class, 4, List.of("a"), be -> "a", (be, option) -> option, be -> Component.empty());
        var slider = new ControlSetting.Slider<BlockEntity>(BlockEntity.class, 5, be -> 0, be -> 1, 0.1, 0.5, be -> 0, (be, value) -> value,
                be -> Component.empty());
        for (ControlSetting<BlockEntity> setting : List.<ControlSetting<BlockEntity>>of(toggle, choice, slider)) {
            assertEquals(true, setting.shown(null), setting + " is hidden");
            assertEquals(true, setting.active(null), setting + " is greyed");
        }
        assertEquals(3, toggle.order());
        assertEquals(0.5, slider.bigStep(), 0.0);
    }

    @Test
    void aSetterThatGivesBackNullIsReadInsteadAndNothingThrows() {
        AtomicBoolean lit = new AtomicBoolean();
        var toggle = new ControlSetting.Toggle<BlockEntity>(BlockEntity.class, 0, be -> lit.get(), (be, on) -> {
            lit.set(false);
            return null;
        }, be -> Component.empty());
        assertEquals(false, toggle.write(null, true), "a toggle's null setter is read: the block stayed off");
        AtomicReference<Double> level = new AtomicReference<>(0.0);
        var slider = new ControlSetting.Slider<BlockEntity>(BlockEntity.class, 0, be -> 0, be -> 10, 1, 2, be -> level.get(), (be, value) -> {
            level.set(Math.floor(value / 2) * 2);
            return null;
        }, be -> Component.empty());
        assertEquals(4.0, slider.write(null, 5.0), 0.0, "a slider's null setter is read: what the block took, not what was asked");
        AtomicReference<String> mode = new AtomicReference<>("a");
        var choice = new ControlSetting.Choice<BlockEntity>(BlockEntity.class, 0, List.of("a", "b"), be -> mode.get(), (be, option) -> {
            mode.set("a");
            return null;
        }, be -> Component.empty());
        assertEquals("a", choice.write(null, "b"), "a choice's null setter is read: the block kept its option");
        var blind = new ControlSetting.Choice<BlockEntity>(BlockEntity.class, 0, List.of("a", "b"), be -> null, (be, option) -> null,
                be -> Component.empty());
        assertEquals("b", blind.write(null, "b"), "a choice that reads null too takes the option asked as set");
    }
}
