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

/** Client to server: the separation key was pressed. It docks and undocks too (the modular body). */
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
     * takes it docks ({@link Docks#byKey}); otherwise a body comes apart or joins its half. A body that does none of these hears nothing: the
     * key does nothing for it.
     */
    public static Links.Result apply(ServerPlayer player) {
        Optional<Links.Result> docking = Docks.byKey(player);
        if (docking.isPresent()) {
            Links.Result result = docking.get();
            Component message = switch (result) {
                case DOCKED -> Component.translatable("message.void_reclaimer.separate.docked");
                case UNDOCKED -> Component.translatable("message.void_reclaimer.separate.undocked");
                default -> Component.translatable("message.void_reclaimer.separate.dock_refused", result.text());
            };
            player.displayClientMessage(message, true);
            return result;
        }
        Links.Result result = Links.separate(player);
        String message = switch (result) {
            case NO_HALF -> null;
            case SEPARATED -> "separated";
            case REJOINED -> "rejoined";
            case NO_HALF_NEAR -> "no_half_near";
            case PARTS_IN_THE_WAY -> "parts_in_the_way";
            case NO_ROOM -> "no_room";
            default -> "refused";
        };
        if (message != null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.separate." + message), true);
        }
        return result;
    }
}
