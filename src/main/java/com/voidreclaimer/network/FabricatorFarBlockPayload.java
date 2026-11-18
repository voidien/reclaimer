package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.fabricator.FabricatorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: a Fabricator as its screen opened from afar ({@link com.voidreclaimer.link.FarMenus}) shows it. The block's update tag
 * (its queue, pattern, output and switches), which a client otherwise has only of the blocks loaded around it, and what the dust sources
 * a job there is paid from hold ({@link com.voidreclaimer.fabricator.DustLinks#around}): a far job is paid as a computer's is. Sent while
 * a far screen is open, when either changes. It acts only on the player's open Fabricator menu for that very block, opened from afar, so a
 * late or stray one changes nothing.
 */
public record FabricatorFarBlockPayload(BlockPos pos, CompoundTag tag, DustData dust) implements CustomPacketPayload {
    public static final Type<FabricatorFarBlockPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_far_block"));
    // The server's own update tag, as the block entity data packet sends it: trusted, so no size cap.
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorFarBlockPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorFarBlockPayload::pos,
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, FabricatorFarBlockPayload::tag,
            DustData.STREAM_CODEC, FabricatorFarBlockPayload::dust,
            FabricatorFarBlockPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorFarBlockPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the block and the dust to the Fabricator menu the player has open from afar on {@code pos}. Returns whether there was one. */
    public boolean apply(Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos) || menu.far() == null) {
            return false;
        }
        menu.setFarBlock(tag, dust, player.registryAccess());
        return true;
    }
}
