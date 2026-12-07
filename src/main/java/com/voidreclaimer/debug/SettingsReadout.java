package com.voidreclaimer.debug;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.Controls;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * {@code /void_reclaimer debug settings <pos>} (the control-setting-api review's idea, built as a read-only debug aid): the block's control
 * settings as {@link Controls#settingsOf} lists them, in their order, each with its id, its kind, what it shows ({@code display}) and
 * whether it is hidden or greyed for this block. Checks a built-in's or an addon's registration and greying without the Control tab.
 * Reads only: it never writes a setting.
 */
public final class SettingsReadout {
    private SettingsReadout() {}

    public static List<String> lines(ServerLevel level, BlockPos pos) {
        String where = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<String> lines = new ArrayList<>();
        if (blockEntity == null) {
            lines.add(where + ": no block entity, so no settings");
            return lines;
        }
        List<Controls.Entry> settings = Controls.settingsOf(blockEntity);
        lines.add(where + ": " + (settings.isEmpty() ? "no settings" : settings.size() == 1 ? "1 setting" : settings.size() + " settings"));
        settings.forEach(entry -> lines.add("  " + line(entry, blockEntity)));
        return lines;
    }

    /** "#order id (kind): shown[, hidden][, greyed]", read through the setting's own target type. */
    static String line(Controls.Entry entry, BlockEntity blockEntity) {
        return describe(entry, entry.setting(), blockEntity);
    }

    private static <T extends BlockEntity> String describe(Controls.Entry entry, ControlSetting<T> setting, BlockEntity blockEntity) {
        T target = setting.target().cast(blockEntity);
        String kind = switch (setting) {
            case ControlSetting.Toggle<T> toggle -> "toggle";
            case ControlSetting.Choice<T> choice -> "choice of " + String.join(", ", choice.options());
            case ControlSetting.Slider<T> slider -> "slider, step " + slider.step();
        };
        return "#" + setting.order() + " " + entry.id() + " (" + kind + "): " + setting.display(target).getString()
                + (setting.shown(target) ? "" : ", hidden") + (setting.active(target) ? "" : ", greyed");
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
