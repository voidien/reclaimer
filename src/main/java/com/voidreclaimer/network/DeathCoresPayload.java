package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreList;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client, while the player lies dead: their Backup Core list after a core changed (a charge gained or spent). The list's own
 * attachment sync finds the player by its entity, which the client has taken out of its level by then, so it never lands; this one is
 * set on the client's player straight, and the death screen's cards follow (the Known Issue Calls row {@code n1118g-death-charges}).
 */
public record DeathCoresPayload(BackupCoreList list) implements CustomPacketPayload {
    public static final Type<DeathCoresPayload> TYPE = new Type<>(VoidReclaimer.id("death_cores"));
    public static final StreamCodec<ByteBuf, DeathCoresPayload> STREAM_CODEC = BackupCoreList.STREAM_CODEC.map(DeathCoresPayload::new, DeathCoresPayload::list);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<DeathCoresPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DeathCoresPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
