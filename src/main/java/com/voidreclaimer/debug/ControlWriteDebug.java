package com.voidreclaimer.debug;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.network.ControlSettingAnswerPayload;
import com.voidreclaimer.network.ControlSettingPayload;
import com.voidreclaimer.registry.ModRegistries;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Two debug writes of a Control Panel setting (the owner's answers {@code n1209n-idea-debug-settings-set} and
 * {@code n1209n-idea-debug-control-write}):
 * <ul>
 * <li>{@code /void_reclaimer debug settings set <pos> <setting> <value>}: writes the setting on the block at {@code pos} through
 * {@link Controls#apply}, as the block's own screen does (no gate of a write from afar), and says what was set or the refusal's name.</li>
 * <li>{@code /void_reclaimer debug control write <pos> <setting> <value>}: the write a Control Panel row sends, as you: every gate of
 * {@link ControlReach#check} in order, naming the one that stopped it, then {@link ControlSettingPayload#write} and its answer.</li>
 * </ul>
 * The value is read by the setting's kind: on or off (also true, false, 1, 0) for a toggle, a number for a slider, an option id for a
 * choice. These change the block, as a player's write does, and fire {@code ControlSettingEvent}.
 */
public final class ControlWriteDebug {
    private ControlWriteDebug() {}

    /** {@code text} read for {@code setting}'s kind: a Boolean, a Double or the text itself; null when it is not of that kind. */
    @Nullable
    static Object value(@Nullable ControlSetting<?> setting, String text) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        return switch (setting) {
            case null -> text;
            case ControlSetting.Toggle<?> toggle -> switch (t) {
                case "on", "true", "1" -> Boolean.TRUE;
                case "off", "false", "0" -> Boolean.FALSE;
                default -> null;
            };
            case ControlSetting.Slider<?> slider -> {
                try {
                    yield Double.parseDouble(t);
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            case ControlSetting.Choice<?> choice -> text;
        };
    }

    /** What a write from afar's answer is, told in one line: the gate it stopped at, else the answer's words. */
    static String gateLine(int stoppedAt, String gate) {
        return stoppedAt < ControlReach.GATES.size()
                ? "stopped at gate " + (stoppedAt + 1) + " of " + ControlReach.GATES.size() + ": " + gate
                : "every gate of " + ControlReach.GATES.size() + " passed";
    }

    /** The {@code payload} wire kind of {@code value}, for a write from afar. */
    static ControlSettingPayload.Value wire(Object value) {
        return switch (value) {
            case Boolean on -> new ControlSettingPayload.Value.On(on);
            case Double number -> new ControlSettingPayload.Value.Number(number);
            default -> new ControlSettingPayload.Value.Option(value.toString());
        };
    }

    public static int set(CommandSourceStack source, BlockPos pos, ResourceLocation id, String text) {
        BlockEntity blockEntity = source.getLevel().getBlockEntity(pos);
        if (blockEntity == null) {
            source.sendFailure(Component.literal("No block entity at " + pos.toShortString()));
            return 0;
        }
        Object value = value(ModRegistries.CONTROL_SETTINGS.get(id), text);
        if (value == null) {
            source.sendFailure(Component.literal("'" + text + "' is not a value of " + id + "'s kind"));
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        Controls.Result result = Controls.apply(blockEntity, id, value, player);
        if (!result.applied()) {
            source.sendFailure(Component.literal("Refused: " + result.refusal().name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Set " + id + " to " + result.value()), false);
        return 1;
    }

    public static int write(CommandSourceStack source, ServerPlayer player, BlockPos pos, ResourceLocation id, String text) {
        ServerLevel level = source.getLevel();
        Object value = value(ModRegistries.CONTROL_SETTINGS.get(id), text);
        if (value == null) {
            source.sendFailure(Component.literal("'" + text + "' is not a value of " + id + "'s kind"));
            return 0;
        }
        GlobalPos place = GlobalPos.of(level.dimension(), pos);
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        ControlReach.Reached reached = ControlReach.check(player, place, block);
        source.sendSuccess(() -> Component.literal(gateLine(reached.stoppedAt(), reached.gate())), false);
        if (!reached.reached()) {
            return 0;
        }
        ControlSettingAnswerPayload answer = ControlSettingPayload.write(player, new ControlSettingPayload(place, block, id, wire(value)));
        source.sendSuccess(() -> Component.literal(answer.applied() ? "Written: " : "Refused: ").append(answer.text()), false);
        return answer.applied() ? 1 : 0;
    }
}
