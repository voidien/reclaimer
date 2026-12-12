package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: rename the block at {@code place}, which the player's Control tab row named as {@code block}, to {@code name}
 * (control-rename-payload, the Control Panel plan's PR 22); an empty name clears it. A client can send anything: a name longer than
 * {@link BlockNames#MAX_LENGTH} once stripped is refused, then every gate of {@link ControlReach#check} (loading nothing), a Backup Core's owner, then
 * {@link BlockNames#rename} (its tag, {@code #void_reclaimer:control_panel_no_rename}, and {@code BlockRenameEvent}). A refusal goes to the
 * player's action bar. The codec refuses a name past {@link #WIRE_LENGTH} characters outright, so no client can make the server read a long
 * one; ours never sends more than {@link BlockNames#MAX_LENGTH}. Renames share the setting writes' budget per tick ({@link #receive}).
 */
public record RenameBlockPayload(GlobalPos place, ResourceLocation block, String name) implements CustomPacketPayload {
    public static final Type<RenameBlockPayload> TYPE = new Type<>(VoidReclaimer.id("rename_block"));
    /** The longest name the codec reads: room past the cap, so a long name is refused with words, not by a dropped connection. */
    public static final int WIRE_LENGTH = 4 * BlockNames.MAX_LENGTH;
    public static final StreamCodec<ByteBuf, RenameBlockPayload> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, RenameBlockPayload::place,
            ResourceLocation.STREAM_CODEC, RenameBlockPayload::block,
            ByteBufCodecs.stringUtf8(WIRE_LENGTH), RenameBlockPayload::name,
            RenameBlockPayload::new);
    /** What a name past the cap is told: the cap is its argument. */
    public static final String TOO_LONG = "message.void_reclaimer.control.name_too_long";
    /** What a player renaming another's Backup Core is told (the core's own words). */
    public static final String NOT_OWNER = "message.void_reclaimer.core.not_owner";
    /** What a rename a {@code BlockRenameEvent} listener cancelled is told. */
    public static final String REFUSED = "message.void_reclaimer.control.rename_refused";

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RenameBlockPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            receive(player, payload);
        }
    }

    /**
     * The rename as {@link #handle} takes it: against {@code player}'s write budget for this tick, shared with setting writes and pins
     * ({@link ControlSettingPayload#spend}), then {@link #rename}, a refusal going to the action bar. False for a rename past the budget,
     * dropped unanswered before any gate runs, so a flood costs the server nothing. Server thread only.
     */
    public static boolean receive(ServerPlayer player, RenameBlockPayload payload) {
        if (!ControlSettingPayload.spend(player)) {
            return false;
        }
        Component refusal = rename(player, payload);
        if (refusal != null) {
            player.displayClientMessage(refusal, true);
        }
        return true;
    }

    /** Renames as {@link #handle} does, saying why not, or null when renamed. Server thread only ({@link ControlReach#check}). */
    @Nullable
    public static Component rename(ServerPlayer player, RenameBlockPayload payload) {
        if (payload.name().strip().length() > BlockNames.MAX_LENGTH) {
            return Component.translatable(TOO_LONG, BlockNames.MAX_LENGTH);
        }
        ControlReach.Reached reached = ControlReach.check(player, payload.place(), payload.block());
        if (reached.refusal() != null) {
            return reached.refusal();
        }
        // Only its owner renames a Backup Core (the owner's answer n1205d-block-names-api-q5, for a computer; a LAN guest the core is
        // listed for is held to it too): it names a row on that owner's respawn list.
        if (reached.block() instanceof BackupCoreBlockEntity core && !core.isOwnedBy(player.getUUID())) {
            return Component.translatable(NOT_OWNER);
        }
        Component guarded = BlockNames.refusal(reached.block());
        if (guarded != null) {
            return guarded;
        }
        return BlockNames.rename(reached.block(), payload.name(), player) ? null : Component.translatable(REFUSED);
    }
}
