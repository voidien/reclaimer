package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: open the screen of the machine at {@code place} from afar (far machine screens, {@link FarMenus#open}). A client can
 * send anything: the place must be on the player's list or a far-screens machine's block row of their grid, and the network must reach it, and the rest is checked there too.
 */
public record OpenFarScreenPayload(GlobalPos place) implements CustomPacketPayload {
    public static final Type<OpenFarScreenPayload> TYPE = new Type<>(VoidReclaimer.id("open_far_screen"));
    public static final StreamCodec<ByteBuf, OpenFarScreenPayload> STREAM_CODEC = GlobalPos.STREAM_CODEC.map(OpenFarScreenPayload::new, OpenFarScreenPayload::place);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(OpenFarScreenPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Component refusal = FarMenus.open(player, payload.place());
            if (refusal != null) {
                player.displayClientMessage(refusal, true);
            }
        }
    }
}
