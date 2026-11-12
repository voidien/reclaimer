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
    /** Keeps a sync back to hand over later, and says so; a first sync it is only told of. */
    @FunctionalInterface
    public interface ClientDelay {
        boolean hold(IAttachmentHolder holder, ReplicatorData data, boolean initialSync);
    }

    /**
     * Client debug hook (i187, 2026-11-12): the client entrypoint installs the debug lag ({@code /vrphoto synclag}); common code never
     * references client classes. What it holds, it later sets on the holder itself and passes to {@link ReplicatorData#clientSyncListener}.
     */
    public static volatile ClientDelay clientDelay = (holder, data, initialSync) -> false;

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
        // With nothing to keep showing meanwhile, it counts as a first sync: never held.
        if (clientDelay.hold(holder, data, initialSync || previous == null)) {
            return previous;
        }
        ReplicatorData.clientSyncListener.accept(initialSync ? null : previous, data);
        return data;
    }
}
