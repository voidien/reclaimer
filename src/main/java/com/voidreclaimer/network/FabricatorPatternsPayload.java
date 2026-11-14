package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the patterns a Fabricator has saved (the recipes' ids, in the order saved) and how many more it keeps that can't be
 * read, for the screen's Patterns tab. Not part of the block's updates, which are sent about once a second while the block works and
 * could hold hundreds: the screen's menu sends this when the screen opens and again when the list changes. It acts only on the player's
 * open Fabricator menu for that very block, so a late or stray one changes nothing.
 *
 * @param unread how many saved patterns the server keeps that can't be read; they count against the most patterns, so a screen can say why
 *               it is full with fewer than that many shown
 */
public record FabricatorPatternsPayload(BlockPos pos, List<ResourceLocation> recipes, int unread) implements CustomPacketPayload {
    public static final Type<FabricatorPatternsPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_patterns"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorPatternsPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorPatternsPayload::pos,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), FabricatorPatternsPayload::recipes,
            ByteBufCodecs.VAR_INT, FabricatorPatternsPayload::unread,
            FabricatorPatternsPayload::new);

    public FabricatorPatternsPayload {
        recipes = List.copyOf(recipes);
        unread = Math.max(0, unread);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorPatternsPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the patterns to the Fabricator menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(net.minecraft.world.entity.player.Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setPatterns(recipes, unread);
        return true;
    }
}
