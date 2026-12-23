package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.CarveBrush;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server, from the carver's wheel: how much the Plate Carver in the player's hand cuts from now on. */
public record CarveBrushPayload(CarveBrush brush) implements CustomPacketPayload {
    public static final Type<CarveBrushPayload> TYPE = new Type<>(VoidReclaimer.id("carve_brush"));
    public static final StreamCodec<FriendlyByteBuf, CarveBrushPayload> STREAM_CODEC = StreamCodec.composite(
            NeoForgeStreamCodecs.enumCodec(CarveBrush.class), CarveBrushPayload::brush, CarveBrushPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(CarveBrushPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            take(player, payload);
        }
    }

    /** Sets the brush of the carver {@code player} holds, if they hold one. Public for tests. */
    public static void take(ServerPlayer player, CarveBrushPayload payload) {
        ItemStack carver = PlateCarverItem.held(player);
        if (!carver.isEmpty() && !player.isSpectator()) {
            carver.set(ModDataComponents.CARVE_BRUSH.get(), payload.brush());
        }
    }
}
