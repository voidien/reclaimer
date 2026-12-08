package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.MassRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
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
}
