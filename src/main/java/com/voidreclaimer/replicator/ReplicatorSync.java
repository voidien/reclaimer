package com.voidreclaimer.replicator;

import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/**
 * Sends a player's {@link ReplicatorData} to that player alone, and tells the client what changed ({@link ReplicatorData#clientSyncListener}:
 * a toast for each milestone newly reached). A first sync, at joining, coming back or changing dimension, tells it nothing: the client may
 * already hold an empty default (anything that read the data before the sync made one), and every milestone reached would toast again.
 */
public final class ReplicatorSync implements AttachmentSyncHandler<ReplicatorData> {
    @Override
    public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
        return holder == to;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buf, ReplicatorData data, boolean initialSync) {
        buf.writeBoolean(initialSync);
        ReplicatorData.STREAM_CODEC.encode(buf, data);
    }

    @Override
    public ReplicatorData read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable ReplicatorData previous) {
        boolean initialSync = buf.readBoolean();
        ReplicatorData data = ReplicatorData.STREAM_CODEC.decode(buf);
        ReplicatorData.clientSyncListener.accept(initialSync ? null : previous, data);
        return data;
    }
}
