package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the answer to a {@link ControlSettingPayload} for the setting {@code setting} of the block at {@code place}
 * (control-setting-write). {@code applied}: {@code text} is the value the block's setter set, as its row shows it (built on the server as a
 * translatable component, so the client reads its own language). Not applied: {@code text} says why, and nothing was changed. An open
 * Control tab shows it ({@code ControlScreen#answer}, control-tab-settings).
 */
public record ControlSettingAnswerPayload(GlobalPos place, ResourceLocation setting, boolean applied, Component text) implements CustomPacketPayload {
    public static final Type<ControlSettingAnswerPayload> TYPE = new Type<>(VoidReclaimer.id("control_setting_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ControlSettingAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, ControlSettingAnswerPayload::place,
            ResourceLocation.STREAM_CODEC, ControlSettingAnswerPayload::setting,
            ByteBufCodecs.BOOL, ControlSettingAnswerPayload::applied,
            ComponentSerialization.TRUSTED_STREAM_CODEC, ControlSettingAnswerPayload::text,
            ControlSettingAnswerPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<ControlSettingAnswerPayload> clientHandler = payload -> {};

    /** The answer that {@code payload} was refused, saying {@code why}. */
    static ControlSettingAnswerPayload refused(ControlSettingPayload payload, Component why) {
        return new ControlSettingAnswerPayload(payload.place(), payload.setting(), false, why);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ControlSettingAnswerPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
