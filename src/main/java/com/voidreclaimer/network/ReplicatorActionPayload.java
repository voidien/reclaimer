package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.replicator.Replicator;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.IntFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a Replicator screen action. The server validates everything (unlock, queue size, dust).
 *
 * @param recipe for {@link Action#QUEUE}, what to make; for {@link Action#CANCEL} and {@link Action#MOVE}, what the job at {@code index}
 *               makes as the screen saw it, so a click on a queue that has moved on since (a double-click, a job that just finished)
 *               does nothing rather than act on the job behind it; a cancel or move without one does nothing
 */
public record ReplicatorActionPayload(Action action, Optional<ResourceLocation> recipe, int index, int to) implements CustomPacketPayload {
    public static final Type<ReplicatorActionPayload> TYPE = new Type<>(VoidReclaimer.id("replicator_action"));

    public enum Action {
        QUEUE, CANCEL, COLLECT, MOVE;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
    }

    public static final StreamCodec<ByteBuf, ReplicatorActionPayload> STREAM_CODEC = StreamCodec.composite(
            Action.STREAM_CODEC, ReplicatorActionPayload::action,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), ReplicatorActionPayload::recipe,
            ByteBufCodecs.VAR_INT, ReplicatorActionPayload::index,
            ByteBufCodecs.VAR_INT, ReplicatorActionPayload::to,
            ReplicatorActionPayload::new);

    public static ReplicatorActionPayload queue(ResourceLocation recipe) {
        return new ReplicatorActionPayload(Action.QUEUE, Optional.of(recipe), 0, 0);
    }

    public static ReplicatorActionPayload cancel(int index, ResourceLocation recipe) {
        return new ReplicatorActionPayload(Action.CANCEL, Optional.of(recipe), index, 0);
    }

    /** Moves queued job {@code from}, which makes {@code recipe}, to position {@code to}; the job being worked on (index 0) never moves. */
    public static ReplicatorActionPayload move(int from, int to, ResourceLocation recipe) {
        return new ReplicatorActionPayload(Action.MOVE, Optional.of(recipe), from, to);
    }

    public static ReplicatorActionPayload collect() {
        return new ReplicatorActionPayload(Action.COLLECT, Optional.empty(), 0, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ReplicatorActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        payload.apply(player);
    }

    /** Does what the screen asked for {@code player}, on the server thread. Returns whether a cancel or move changed the queue (else false). */
    public boolean apply(ServerPlayer player) {
        switch (action) {
            case QUEUE -> recipe.ifPresent(id -> Replicator.queue(player, id));
            case CANCEL -> {
                return recipe.map(id -> Replicator.cancel(player, index, id)).orElse(false);
            }
            case COLLECT -> Replicator.collect(player);
            case MOVE -> {
                return recipe.map(id -> Replicator.move(player, index, to, id)).orElse(false);
            }
        }
        return false;
    }
}
