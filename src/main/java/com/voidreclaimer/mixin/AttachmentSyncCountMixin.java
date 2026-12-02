package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.voidreclaimer.debug.SyncCount;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Counts NeoForge's syncs of one attachment ({@code AttachmentSync.syncUpdate}, which every {@code setData} and {@code removeData} of a
 * synced attachment comes through) for {@code /void_reclaimer debug syncs} ({@link SyncCount}): each encoding, once it has players to go
 * to, and each packet sent to a player, with the bytes NeoForge already encoded. It hands those bytes over as they are and changes nothing
 * sent; with no window open, each hook reads one field and returns.
 */
@Mixin(AttachmentSync.class)
abstract class AttachmentSyncCountMixin {
    @Inject(method = "syncUpdate", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/network/payload/SyncAttachmentsPayload;toVanillaClientbound()Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;"))
    private static void void_reclaimer$countSync(AttachmentHolder holder, AttachmentType<?> type, List<ServerPlayer> players, CallbackInfo ci) {
        SyncCount.synced(type);
    }

    @Inject(method = "syncUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private static void void_reclaimer$countSend(AttachmentHolder holder, AttachmentType<?> type, List<ServerPlayer> players, CallbackInfo ci,
            @Local byte[] data) {
        SyncCount.sent(type, data);
    }
}
