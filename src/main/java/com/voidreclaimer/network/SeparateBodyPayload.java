package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.Links;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the separation key was pressed: it docks and undocks (the modular body). */
public record SeparateBodyPayload() implements CustomPacketPayload {
    public static final Type<SeparateBodyPayload> TYPE = new Type<>(VoidReclaimer.id("separate_body"));
    public static final StreamCodec<ByteBuf, SeparateBodyPayload> STREAM_CODEC = StreamCodec.unit(new SeparateBodyPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SeparateBodyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            apply(player);
        }
    }

    /**
     * What the key does, and what the player is told. A body with a body docked in it undocks, and one near a parked frame of its own that
     * takes it docks ({@link Docks#byKey}). For any other body the key does nothing and says nothing (empty), but in a linked shell it says
     * that it can't: only the main body docks.
     */
    public static Optional<Links.Result> apply(ServerPlayer player) {
        Optional<Links.Result> docking = Docks.byKey(player);
        if (docking.isPresent()) {
            Docks.say(player, docking.get(), Docks.nearest(player).orElse(null));
            return docking;
        }
        if (Links.state(player).linked()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.separate.refused"), true);
            return Optional.of(Links.Result.ALREADY_LINKED);
        }
        return Optional.empty();
    }
}
