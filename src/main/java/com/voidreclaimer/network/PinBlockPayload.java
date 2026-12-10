package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.HudPins;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: show ({@code shown}) or stop showing on the HUD the block at {@code place}, which the player's Control tab row named
 * as {@code block} (hud-pins-payload, the Control Panel plan's PR 48). A pin passes every gate of
 * {@link com.voidreclaimer.control.ControlReach#check} (loading nothing) and the cap of 16; an unpin touches only the player's own list
 * ({@link HudPins#toggle}). A refusal goes to the player's action bar.
 */
public record PinBlockPayload(GlobalPos place, ResourceLocation block, boolean shown) implements CustomPacketPayload {
    public static final Type<PinBlockPayload> TYPE = new Type<>(VoidReclaimer.id("pin_block"));
    public static final StreamCodec<ByteBuf, PinBlockPayload> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, PinBlockPayload::place,
            ResourceLocation.STREAM_CODEC, PinBlockPayload::block,
            ByteBufCodecs.BOOL, PinBlockPayload::shown,
            PinBlockPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(PinBlockPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Component refusal = HudPins.toggle(player, payload.place(), payload.block(), payload.shown());
            if (refusal != null) {
                player.displayClientMessage(refusal, true);
            }
        }
    }
}
