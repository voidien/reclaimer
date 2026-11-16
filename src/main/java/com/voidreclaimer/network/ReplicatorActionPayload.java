package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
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
 *               makes as the screen saw it; a cancel or move without one does nothing
 * @param job    for {@link Action#CANCEL} and {@link Action#MOVE}, the id of the job the screen showed at {@code index} ({@link ReplicatorJob#id}):
 *               the server acts on that job wherever it is now, so a click on a queue that has moved on since (a double-click, a job that
 *               just finished) never acts on the job behind it, even one of the same recipe. A job saved before ids is named by
 *               {@code index} and {@code recipe} ({@link com.voidreclaimer.replicator.ReplicatorLogic#named})
 */
public record ReplicatorActionPayload(Action action, Optional<ResourceLocation> recipe, int index, int to, int job) implements CustomPacketPayload {
    public static final Type<ReplicatorActionPayload> TYPE = new Type<>(VoidReclaimer.id("replicator_action"));

    public enum Action {
        /** {@code QUEUE_DUST_ONLY} is last, so the ids of the others stay: a recipe with two prices paid in dust alone (a held Shift on Replicate). */
        QUEUE, CANCEL, COLLECT, MOVE, QUEUE_DUST_ONLY;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
    }

    public static final StreamCodec<ByteBuf, ReplicatorActionPayload> STREAM_CODEC = StreamCodec.composite(
            Action.STREAM_CODEC, ReplicatorActionPayload::action,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), ReplicatorActionPayload::recipe,
            ByteBufCodecs.VAR_INT, ReplicatorActionPayload::index,
            ByteBufCodecs.VAR_INT, ReplicatorActionPayload::to,
            ByteBufCodecs.INT, ReplicatorActionPayload::job,
            ReplicatorActionPayload::new);

    public static ReplicatorActionPayload queue(ResourceLocation recipe) {
        return new ReplicatorActionPayload(Action.QUEUE, Optional.of(recipe), 0, 0, ReplicatorJob.NO_ID);
    }

    /** Queues {@code recipe} paid in dust alone when it has two prices (a held Shift on Replicate); one price, as {@link #queue}. */
    public static ReplicatorActionPayload queueDustOnly(ResourceLocation recipe) {
        return new ReplicatorActionPayload(Action.QUEUE_DUST_ONLY, Optional.of(recipe), 0, 0, ReplicatorJob.NO_ID);
    }

    /** Cancels {@code job}, which the screen showed at {@code index}. */
    public static ReplicatorActionPayload cancel(int index, ReplicatorJob job) {
        return new ReplicatorActionPayload(Action.CANCEL, Optional.of(job.recipe()), index, 0, job.id());
    }

    /** Moves queued {@code job}, which the screen showed at {@code from}, to position {@code to}; the job being worked on (index 0) never moves. */
    public static ReplicatorActionPayload move(int from, int to, ReplicatorJob job) {
        return new ReplicatorActionPayload(Action.MOVE, Optional.of(job.recipe()), from, to, job.id());
    }

    public static ReplicatorActionPayload collect() {
        return new ReplicatorActionPayload(Action.COLLECT, Optional.empty(), 0, 0, ReplicatorJob.NO_ID);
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
            case QUEUE_DUST_ONLY -> recipe.ifPresent(id -> Replicator.queueDustAlone(player, id));
            case CANCEL -> {
                return recipe.map(id -> Replicator.cancel(player, index, id, job)).orElse(false);
            }
            case COLLECT -> Replicator.collect(player);
            case MOVE -> {
                // A screen only sends places inside the queue; anything else is a broken or forged packet.
                if (index < 0 || index >= ReplicatorData.MAX_JOBS || to < 0 || to >= ReplicatorData.MAX_JOBS) {
                    return false;
                }
                return recipe.map(id -> Replicator.move(player, index, to, id, job)).orElse(false);
            }
        }
        return false;
    }
}
