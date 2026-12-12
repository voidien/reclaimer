package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.registry.ModRegistries;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: change the setting {@code setting} of the block at {@code place}, which the player's Control tab row named as
 * {@code block} (control-setting-write, the Control Panel plan's PR 41). The value is one of {@link Value}'s kinds: a step down or up
 * (a Shift-click's big step for a number), the way the machine screens' - and + work, so a row never sends back a number it read a while
 * ago over a change made since by a computer or the block's own screen (the owner's answer {@code cp-setting-writes}: steps, the server
 * snapping); or a value of the setting's own kind, on or off, an option id, a number. A client can send anything, so the server checks,
 * in order: the player's write budget ({@link AskLimit.Budget}, {@link #WRITES_PER_TICK} a tick, shared with renames and pins ({@link #spend}); a
 * write past it is dropped unanswered),
 * every gate of {@link ControlReach#check} (loading nothing), then {@link Controls#apply}: the setting exists, is for this block, is shown
 * and active, the value is of its kind, finite and offered, a number snapped and kept in the range read now. Anyone the block is listed
 * for may write (the owner's answer {@code cp-who-writes}). Each write that is checked is answered with a
 * {@link ControlSettingAnswerPayload}: the value the block's setter set, as its row shows it, or why nothing changed.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record ControlSettingPayload(GlobalPos place, ResourceLocation block, ResourceLocation setting, Value value) implements CustomPacketPayload {
    public static final Type<ControlSettingPayload> TYPE = new Type<>(VoidReclaimer.id("control_setting"));
    /** The longest option id the codec reads; an option longer is not one any setting offers. */
    public static final int OPTION_CHARS = 64;
    /** How many writes one player may make in one server tick: far above a hand's clicks, far below a flood. */
    public static final int WRITES_PER_TICK = 4;
    /** What a write to a setting that does nothing now is told: one hidden or greyed, unknown, for another block, or refused by an addon. */
    public static final String INACTIVE = "message.void_reclaimer.control.setting_inactive";
    /** What a value the setting cannot take is told: of another kind, not a number, not offered, or a step that is not one. */
    public static final String BAD_VALUE = "message.void_reclaimer.control.bad_value";
    /** What a write to a block gone since is told (the reach gate's own words). */
    public static final String GONE = "message.void_reclaimer.control.gone";

    public static final StreamCodec<ByteBuf, ControlSettingPayload> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, ControlSettingPayload::place,
            ResourceLocation.STREAM_CODEC, ControlSettingPayload::block,
            ResourceLocation.STREAM_CODEC, ControlSettingPayload::setting,
            Value.STREAM_CODEC, ControlSettingPayload::value,
            ControlSettingPayload::new);

    private static final AskLimit.Budget BUDGET = new AskLimit.Budget(WRITES_PER_TICK);

    /** What a write asks for: a step, or a value of one of the setting kinds. */
    public sealed interface Value {
        byte STEP = 0;
        byte ON = 1;
        byte OPTION = 2;
        byte NUMBER = 3;

        StreamCodec<ByteBuf, Value> STREAM_CODEC = StreamCodec.of((buf, value) -> {
            switch (value) {
                case Step step -> {
                    buf.writeByte(STEP);
                    buf.writeByte(step.direction());
                    buf.writeBoolean(step.big());
                }
                case On on -> {
                    buf.writeByte(ON);
                    buf.writeBoolean(on.on());
                }
                case Option option -> {
                    buf.writeByte(OPTION);
                    ByteBufCodecs.stringUtf8(OPTION_CHARS).encode(buf, option.option());
                }
                case Number number -> {
                    buf.writeByte(NUMBER);
                    buf.writeDouble(number.number());
                }
            }
        }, buf -> {
            byte kind = buf.readByte();
            return switch (kind) {
                case STEP -> new Step(buf.readByte(), buf.readBoolean());
                case ON -> new On(buf.readBoolean());
                case OPTION -> new Option(ByteBufCodecs.stringUtf8(OPTION_CHARS).decode(buf));
                case NUMBER -> new Number(buf.readDouble());
                default -> throw new DecoderException("a control setting value of kind " + kind + ", which is none");
            };
        });

        /**
         * One step from the value the block holds now: {@code direction} -1 down or +1 up (anything else is refused), a number by its
         * setting's step or, {@code big}, its Shift-click step; a choice to the option before or after, round the list, {@code big} unused.
         * A toggle takes no step: it is set on or off.
         */
        record Step(byte direction, boolean big) implements Value {}

        /** A toggle, on or off. */
        record On(boolean on) implements Value {}

        /** A choice's option id. */
        record Option(String option) implements Value {}

        /** A number's value, snapped and kept in range by the server. */
        record Number(double number) implements Value {}
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ControlSettingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ControlSettingAnswerPayload answer = receive(player, payload);
            if (answer != null) {
                PacketDistributor.sendToPlayer(player, answer);
            }
        }
    }

    /**
     * The write as {@link #handle} takes it: against {@code player}'s budget for this tick, then {@link #write}. Null for a write past the
     * budget, which is dropped unanswered, so a flood makes the server neither check nor send. Server thread only.
     */
    @Nullable
    public static ControlSettingAnswerPayload receive(ServerPlayer player, ControlSettingPayload payload) {
        if (!spend(player)) {
            return null;
        }
        return write(player, payload);
    }

    /**
     * Takes one write from {@code player}'s budget for this tick ({@link #WRITES_PER_TICK}), shared by every Control Panel write: a
     * setting, a rename ({@link RenameBlockPayload#receive}) and a pin ({@link PinBlockPayload#receive}). False when it is spent: the
     * write is then dropped unanswered, before any gate runs. Server thread only.
     */
    public static boolean spend(ServerPlayer player) {
        return BUDGET.take(player.getUUID(), player.server.getTickCount());
    }

    /**
     * Checks and writes {@code payload} for {@code player}, budget aside: every gate of {@link ControlReach#check}, then the step made a
     * value from what the block holds now, then {@link Controls#apply}. Answers with what was set or why nothing was. Server thread only.
     */
    public static ControlSettingAnswerPayload write(ServerPlayer player, ControlSettingPayload payload) {
        ControlReach.Reached reached = ControlReach.check(player, payload.place(), payload.block());
        if (reached.refusal() != null) {
            return ControlSettingAnswerPayload.refused(payload, reached.refusal());
        }
        BlockEntity target = reached.block();
        ControlSetting<?> setting = ModRegistries.CONTROL_SETTINGS.get(payload.setting());
        if (setting == null || !setting.isFor(target)) {
            return ControlSettingAnswerPayload.refused(payload, Component.translatable(INACTIVE));
        }
        Object asked = asked(setting, target, payload.value());
        if (asked == null) {
            return ControlSettingAnswerPayload.refused(payload, Component.translatable(BAD_VALUE));
        }
        Controls.Result result = Controls.apply(target, payload.setting(), asked, player);
        if (!result.applied()) {
            return ControlSettingAnswerPayload.refused(payload, Component.translatable(words(result.refusal())));
        }
        return new ControlSettingAnswerPayload(payload.place(), payload.setting(), true, display(setting, target));
    }

    /** The lang key a refusal of {@link Controls#apply} is told by. */
    static String words(Controls.Refusal refusal) {
        return switch (refusal) {
            case GONE -> GONE;
            case UNKNOWN, WRONG_BLOCK, HIDDEN, INACTIVE, CANCELLED -> INACTIVE;
            case WRONG_KIND, NOT_FINITE, NO_RANGE, NOT_OFFERED -> BAD_VALUE;
        };
    }

    /**
     * The value {@code value} asks {@code setting} of {@code target} for: a step taken from what it holds now, else the value as sent (its
     * kind is checked by {@link Controls#apply}). Null for a step that is not one: a direction other than -1 or +1, or a step of a toggle.
     */
    @Nullable
    private static <T extends BlockEntity> Object asked(ControlSetting<T> setting, BlockEntity blockEntity, Value value) {
        return switch (value) {
            case Value.On on -> on.on();
            case Value.Option option -> option.option();
            case Value.Number number -> number.number();
            case Value.Step step -> {
                if (step.direction() != 1 && step.direction() != -1) {
                    yield null;
                }
                T target = setting.target().cast(blockEntity);
                yield switch (setting) {
                    case ControlSetting.Toggle<T> toggle -> null;
                    case ControlSetting.Choice<T> choice -> {
                        yield nextOption(choice.options(), choice.read(target), step.direction());
                    }
                    case ControlSetting.Slider<T> slider -> slider.read(target) + step.direction() * (step.big() ? slider.bigStep() : slider.step());
                };
            }
        };
    }

    /**
     * The option a step of {@code direction} (-1 or +1) takes {@code options} to from {@code current}, round the list. A current that is
     * null (a block that has none) or not in the list steps to the first option forward and to the last back. {@code options} is not empty.
     */
    static <O> O nextOption(List<O> options, @Nullable O current, int direction) {
        int size = options.size();
        int at = current == null ? -1 : options.indexOf(current);
        int next = at < 0 ? (direction > 0 ? 0 : size - 1) : Math.floorMod(at + direction, size);
        return options.get(next);
    }

    /** What {@code setting}'s row shows for {@code blockEntity} now. */
    private static <T extends BlockEntity> Component display(ControlSetting<T> setting, BlockEntity blockEntity) {
        return setting.display(setting.target().cast(blockEntity));
    }

    /** Whether the budget holds anything for {@code player} (a write this tick). */
    public static boolean held(UUID player) {
        return BUDGET.holds(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        BUDGET.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BUDGET.clear();
    }
}
