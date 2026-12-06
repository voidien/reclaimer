package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.control.ControlSetting;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own block settings, in the code registry {@code void_reclaimer:control_setting} ({@link ControlSetting}); written through
 * {@link Controls#apply}. Each is registered here as {@code SETTINGS.register("<block>/<setting>", () -> ...)}, a {@link ControlSetting.Choice}'s
 * options as {@code List.of("...")} inside that call: {@code ControlSettingLangTest} reads both from this file and wants each named in the
 * lang ({@code control_setting.void_reclaimer.<block>.<setting>} and {@code ...<setting>.<option>}). None yet: the Gravity Generator's come next.
 */
public final class ControlSettings {
    public static final DeferredRegister<ControlSetting<?>> SETTINGS = DeferredRegister.create(VoidReclaimerRegistries.CONTROL_SETTING, VoidReclaimer.MOD_ID);

    private ControlSettings() {}
}
