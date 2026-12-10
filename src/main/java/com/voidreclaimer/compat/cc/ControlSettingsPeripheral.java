package com.voidreclaimer.compat.cc;

import com.mojang.serialization.JavaOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * A block's Control Panel settings ({@code void_reclaimer:control_setting}) for a CC: Tweaked computer: {@code getSettings} and
 * {@code setSetting}, on every block with a registered setting, other mods' included (the owner's answer {@code n1203g-cp2-cc-settings}). It is
 * bound to {@link SettingsBlock}, which {@link #CAPABILITY} gives only for a block entity that has a setting, never to block entities at large,
 * which would put a peripheral on every block of the game. A write goes through {@link Controls#apply}, the one checked way, with the same
 * refusals and {@code ControlSettingEvent} as a Control Panel row's; a computer writes as no player. Its type is an additional one
 * ({@code peripheral.find("void_reclaimer:control_settings")}), so a block keeps its own peripheral's type.
 */
public final class ControlSettingsPeripheral implements GenericPeripheral {
    /** What CC hands these functions: a block entity that has at least one registered setting. */
    public record SettingsBlock(BlockEntity blockEntity) {}

    /** Gives a {@link SettingsBlock} for a block entity with a registered setting, and nothing for any other. */
    public static final BlockCapability<SettingsBlock, Direction> CAPABILITY = BlockCapability.createSided(VoidReclaimer.id("control_settings"),
            SettingsBlock.class);

    /** What a {@code nil} value is written as: of no setting's kind, so it is refused as {@code wrong_kind} after the checks before it. */
    private static final Object NIL = new Object();

    @Override
    public String id() {
        return VoidReclaimer.id("control_settings").toString();
    }

    @Override
    public PeripheralType getType() {
        return PeripheralType.ofAdditional(id());
    }

    /**
     * Puts {@link #CAPABILITY} on every block entity type: a setting is matched by class, which a type does not name until it makes a block
     * entity, so each one is asked when CC looks, through {@link Controls#settingsOf}'s cache per class.
     */
    static void registerCapability(RegisterCapabilitiesEvent event) {
        for (BlockEntityType<?> type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            event.registerBlockEntity(CAPABILITY, type, (blockEntity, side) -> Controls.settingsOf(blockEntity).isEmpty() ? null : new SettingsBlock(blockEntity));
        }
    }

    /**
     * The block's settings a Control Panel row shows now, in the row's order: each {@code { id, kind, value, display, active }}, with
     * {@code options} for a choice and {@code min}, {@code max} and {@code step} for a slider. A setting hidden now is left out, as the row
     * leaves it off.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getSettings(SettingsBlock block) {
        List<Map<String, Object>> settings = new ArrayList<>();
        for (Controls.Entry entry : Controls.settingsOf(block.blockEntity())) {
            Map<String, Object> table = table(entry.id(), entry.setting(), block.blockEntity());
            if (table != null) {
                settings.add(table);
            }
        }
        return settings;
    }

    /**
     * Sets the setting {@code id} (a bare id is ours) to {@code value}: a boolean for a toggle, an option for a choice, a number for a slider,
     * which is snapped to its step and kept in its range. Returns {@code true} and the value set, or {@code false} and why nothing was
     * written (a {@link Controls.Refusal} in lower case; {@code "gone"} in a removed ship's lingering plot).
     */
    @LuaFunction(mainThread = true)
    public final MethodResult setSetting(SettingsBlock block, IArguments arguments) throws LuaException {
        String asked = arguments.getString(0);
        Object value = arguments.get(1);
        ResourceLocation id = ModCodecs.ID.parse(JavaOps.INSTANCE, asked).result().orElse(null);
        if (id == null) {
            return MethodResult.of(false, reason(Controls.Refusal.UNKNOWN));
        }
        // A removed ship's plot lingers a moment with its block entities in place, but its blocks are nowhere and Sable refuses a change
        // there: a computer's write is refused as the Control Panel's is (the owner, n1209n-q-cc-settings-lingering).
        if (block.blockEntity().getLevel() instanceof ServerLevel level && Ships.lingering(level, block.blockEntity().getBlockPos())) {
            return MethodResult.of(false, reason(Controls.Refusal.GONE));
        }
        Controls.Result result = Controls.apply(block.blockEntity(), id, value == null ? NIL : value, null);
        return result.applied() ? MethodResult.of(true, result.value()) : MethodResult.of(false, reason(result.refusal()));
    }

    /** A refusal as a script reads it: {@code "wrong_kind"}. */
    static String reason(Controls.Refusal refusal) {
        return refusal.name().toLowerCase(Locale.ROOT);
    }

    /** The setting's table for {@code blockEntity}, or null when it is hidden now. */
    @Nullable
    private static <T extends BlockEntity> Map<String, Object> table(ResourceLocation id, ControlSetting<T> setting, BlockEntity blockEntity) {
        T target = setting.target().cast(blockEntity);
        if (!setting.shown(target)) {
            return null;
        }
        Map<String, Object> table = new LinkedHashMap<>();
        table.put("id", id.toString());
        switch (setting) {
            case ControlSetting.Toggle<T> toggle -> {
                table.put("kind", "toggle");
                table.put("value", toggle.read(target));
            }
            case ControlSetting.Choice<T> choice -> {
                table.put("kind", "choice");
                String option = choice.read(target);
                if (option != null) {
                    table.put("value", option);
                }
                table.put("options", choice.options());
            }
            case ControlSetting.Slider<T> slider -> {
                table.put("kind", "slider");
                table.put("value", slider.read(target));
                table.put("min", slider.min(target));
                table.put("max", slider.max(target));
                table.put("step", slider.step());
            }
        }
        table.put("display", setting.display(target).getString());
        table.put("active", setting.active(target));
        return table;
    }
}
