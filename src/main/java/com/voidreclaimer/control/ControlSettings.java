package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import com.voidreclaimer.station.MassRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own block settings, in the code registry {@code void_reclaimer:control_setting} ({@link ControlSetting}); written through
 * {@link Controls#apply}. Each is registered here as {@code SETTINGS.register("<block>/<setting>", () -> ...)}, a {@link ControlSetting.Choice}'s
 * options as {@code List.of("...")} inside that call: {@code ControlSettingLangTest} reads both from this file and wants each named in the
 * lang ({@code control_setting.void_reclaimer.<block>.<setting>} and {@code ...<setting>.<option>}). Each write goes through the same server
 * code as the block's own screen button, so a row and the screen never differ. A place the block's far screen is refused at (a removed
 * ship's lingering plot) is refused before a write by {@code ControlReach.check}, the one gate list: never by a setting of its own.
 */
public final class ControlSettings {
    public static final DeferredRegister<ControlSetting<?>> SETTINGS = DeferredRegister.create(VoidReclaimerRegistries.CONTROL_SETTING, VoidReclaimer.MOD_ID);

    private ControlSettings() {}

    // The Artificial Mass's mass and the Station Anchor's hold (control-settings-mass-hold).

    /**
     * The Artificial Mass's mass, 0 to 1 in twentieths, a Shift-click's step {@link ArtificialMassMenu#BIG} of them, as its screen's - and +
     * step it; written as the screen's button writes it ({@link ArtificialMassMenu#massAfter}, then {@link ArtificialMassBlockEntity#setMass}),
     * and shown as the screen shows it, in percent.
     */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> ARTIFICIAL_MASS_MASS = SETTINGS.register("artificial_mass/mass",
            () -> new ControlSetting.Slider<>(ArtificialMassBlockEntity.class, 0, mass -> MassRules.MIN, mass -> MassRules.MAX,
                    1.0 / ArtificialMassMenu.TWENTIETHS, (double) ArtificialMassMenu.BIG / ArtificialMassMenu.TWENTIETHS,
                    ArtificialMassBlockEntity::mass, (mass, asked) -> mass.setMass(ArtificialMassMenu.massAfter(asked, 0)),
                    mass -> Component.translatable("screen.void_reclaimer.gravity_generator.percent", Math.round(mass.mass() * 100))));

    /**
     * The Station Anchor's hold switch, set as its screen's Hold button sets it ({@link StationAnchorBlockEntity#setHoldSwitch}); a row
     * sets it on or off rather than turning it, and shows On or Off.
     */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> STATION_ANCHOR_HOLD = SETTINGS.register("station_anchor/hold",
            () -> new ControlSetting.Toggle<>(StationAnchorBlockEntity.class, 0, StationAnchorBlockEntity::holdSwitch, (anchor, hold) -> {
                anchor.setHoldSwitch(hold);
                return anchor.holdSwitch();
            }, anchor -> Component.translatable("screen.void_reclaimer.gravity_generator.switch_" + (anchor.holdSwitch() ? "on" : "off"))));

    // The Gravity Generator's switch, mode, shape, radius, strength and box sides (control-settings-gravity; the owner's answers
    // cp-generator-onoff and cp-settings-shown: the switch first). Each write goes through the setter its screen's button calls, so it
    // works the fields out again and tells clients as the button does (GravityGeneratorBlockEntity#changed). A size's range is read from
    // GRAVITY_MAX_RADIUS at each call, never kept.

    /** Words for {@code blocks} blocks, as the generator's screen shows a size. */
    private static Component blocks(int blocks) {
        return Component.translatable("screen.void_reclaimer.gravity_generator.blocks", blocks);
    }

    /** The largest a generator's sizes may be now: the config's, read at each call. */
    private static double largest(GravityGeneratorBlockEntity generator) {
        return GravityGeneratorBlockEntity.maxRadius();
    }

    /** The generator's own switch, set as its screen's switch sets it ({@link GravityGeneratorBlockEntity#setOn}); a redstone signal still keeps it dark. */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_ON = SETTINGS.register("gravity_generator/on",
            () -> new ControlSetting.Toggle<>(GravityGeneratorBlockEntity.class, 0, GravityGeneratorBlockEntity::isOn, (generator, on) -> {
                generator.setOn(on);
                return generator.isOn();
            }, generator -> Component.translatable("screen.void_reclaimer.gravity_generator.switch_" + (generator.isOn() ? "on" : "off"))));

    /** Whether it pulls to itself or onto its face, set as the screen's mode button sets it ({@link GravityGeneratorBlockEntity#setMode}). */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_MODE = SETTINGS.register("gravity_generator/mode",
            () -> new ControlSetting.Choice<>(GravityGeneratorBlockEntity.class, 1, List.of("point", "plane"), generator -> generator.mode().id(),
                    (generator, mode) -> {
                        generator.setMode(GravityMode.of(mode));
                        return generator.mode().id();
                    }, generator -> Component.translatable("control_setting.void_reclaimer.gravity_generator.mode." + generator.mode().id())));

    /**
     * A sphere or a box, set as the screen's shape button sets it ({@link GravityGeneratorBlockEntity#setBoxShape}); greyed in point mode,
     * whose field is always a sphere, as the screen's button is. The row says what the field is now, as the screen does.
     */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_SHAPE = SETTINGS.register("gravity_generator/shape",
            () -> new ControlSetting.Choice<>(GravityGeneratorBlockEntity.class, 2, List.of("sphere", "box"),
                    generator -> generator.boxShape() ? "box" : "sphere", (generator, shape) -> {
                        generator.setBoxShape(shape.equals("box"));
                        return generator.boxShape() ? "box" : "sphere";
                    }, generator -> true, generator -> generator.mode() == GravityMode.PLANE,
                    generator -> Component.translatable("screen.void_reclaimer.gravity_generator.shape." + (generator.isBox() ? "box" : "sphere"))));

    /** The sphere's radius, 1 to the configured largest, stepped as the screen's - and + step it (a Shift-click by {@link GravityGeneratorMenu#BIG_SIZE}). */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_RADIUS = SETTINGS.register("gravity_generator/radius",
            () -> new ControlSetting.Slider<>(GravityGeneratorBlockEntity.class, 3, generator -> 1, ControlSettings::largest, 1, GravityGeneratorMenu.BIG_SIZE,
                    GravityGeneratorBlockEntity::radius, (generator, radius) -> (double) generator.setRadius((int) Math.round(radius)),
                    generator -> blocks(generator.radius())));

    /**
     * The strength, -1 to 1 in tenths (a Shift-click {@link GravityGeneratorMenu#BIG_STRENGTH} of them), written on the tenths as the screen's
     * button writes it ({@link GravityGeneratorMenu#strengthAfter}) and shown in percent; under 0 it pushes away.
     */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_STRENGTH = SETTINGS.register("gravity_generator/strength",
            () -> new ControlSetting.Slider<>(GravityGeneratorBlockEntity.class, 4, generator -> -1, generator -> 1, 0.1, GravityGeneratorMenu.BIG_STRENGTH / 10.0,
                    GravityGeneratorBlockEntity::strength, (generator, strength) -> generator.setStrength(GravityGeneratorMenu.strengthAfter(strength, 0)),
                    generator -> Component.translatable("screen.void_reclaimer.gravity_generator.percent", Math.round(generator.strength() * 100))));

    /** The box's width, shown only while the field is a box ({@link GravityGeneratorBlockEntity#isBox}), as the screen shows it. */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_WIDTH = SETTINGS.register("gravity_generator/width",
            () -> new ControlSetting.Slider<>(GravityGeneratorBlockEntity.class, 5, generator -> 1, ControlSettings::largest, 1, GravityGeneratorMenu.BIG_SIZE,
                    GravityGeneratorBlockEntity::width, (generator, width) -> {
                        generator.setBox((int) Math.round(width), generator.height(), generator.depth());
                        return (double) generator.width();
                    }, GravityGeneratorBlockEntity::isBox, generator -> true, generator -> blocks(generator.width())));

    /** The box's height out of the face it stands on, shown only while the field is a box. */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_HEIGHT = SETTINGS.register("gravity_generator/height",
            () -> new ControlSetting.Slider<>(GravityGeneratorBlockEntity.class, 6, generator -> 1, ControlSettings::largest, 1, GravityGeneratorMenu.BIG_SIZE,
                    GravityGeneratorBlockEntity::height, (generator, height) -> {
                        generator.setBox(generator.width(), (int) Math.round(height), generator.depth());
                        return (double) generator.height();
                    }, GravityGeneratorBlockEntity::isBox, generator -> true, generator -> blocks(generator.height())));

    /** The box's depth, shown only while the field is a box. */
    public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> GRAVITY_GENERATOR_DEPTH = SETTINGS.register("gravity_generator/depth",
            () -> new ControlSetting.Slider<>(GravityGeneratorBlockEntity.class, 7, generator -> 1, ControlSettings::largest, 1, GravityGeneratorMenu.BIG_SIZE,
                    GravityGeneratorBlockEntity::depth, (generator, depth) -> {
                        generator.setBox(generator.width(), generator.height(), (int) Math.round(depth));
                        return (double) generator.depth();
                    }, GravityGeneratorBlockEntity::isBox, generator -> true, generator -> blocks(generator.depth())));
}
