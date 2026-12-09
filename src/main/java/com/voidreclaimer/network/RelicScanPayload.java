package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.relic.RelicScanner;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the Relic Scanner's key was pressed. The server decides whether it pings. */
public record RelicScanPayload() implements CustomPacketPayload {
    public static final Type<RelicScanPayload> TYPE = new Type<>(VoidReclaimer.id("relic_scan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RelicScanPayload> STREAM_CODEC = StreamCodec.unit(new RelicScanPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RelicScanPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            RelicScanner.ping(player);
        }
    }

    /** Server to client: what a ping found. */
    public record Result(List<RelicScanner.Mark> marks) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(VoidReclaimer.id("relic_scan_result"));
        private static final StreamCodec<RegistryFriendlyByteBuf, RelicScanner.Mark> MARK = StreamCodec.composite(
                BlockPos.STREAM_CODEC, RelicScanner.Mark::at,
                ByteBufCodecs.VAR_INT, RelicScanner.Mark::size,
                net.minecraft.resources.ResourceLocation.STREAM_CODEC, RelicScanner.Mark::signal,
                RelicScanner.Mark::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = MARK.apply(ByteBufCodecs.list()).map(Result::new, Result::marks);

        /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
        public static volatile Consumer<Result> clientHandler = result -> {};

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Result result, IPayloadContext context) {
            clientHandler.accept(result);
        }
    }
}
