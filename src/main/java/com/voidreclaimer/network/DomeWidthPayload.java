package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.DomeBuilderItem;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server, from the builder's wheel: how wide the domes of the Dome Builder in the player's hand are from now on. */
public record DomeWidthPayload(int width) implements CustomPacketPayload {
    public static final Type<DomeWidthPayload> TYPE = new Type<>(VoidReclaimer.id("dome_width"));
    public static final StreamCodec<FriendlyByteBuf, DomeWidthPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DomeWidthPayload::width, DomeWidthPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(DomeWidthPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            take(player, payload);
        }
    }

    /** Sets the width of the builder {@code player} holds, if they hold one and a dome can be that wide. Public for tests. */
    public static void take(ServerPlayer player, DomeWidthPayload payload) {
        ItemStack builder = DomeBuilderItem.held(player);
        if (!builder.isEmpty() && !player.isSpectator() && DomeShape.fits(payload.width())) {
            builder.set(ModDataComponents.DOME_WIDTH.get(), payload.width());
        }
    }
}
