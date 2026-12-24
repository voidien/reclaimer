package com.voidreclaimer.ship.identity;

import com.voidreclaimer.network.VesselLogPayload;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** A block entity that stands for its vessel in the register: it carries the vessel's number, and its log opens and is written from it. */
public interface VesselBlock {
    /** How far past their own reach a player may be to write in the log, by {@code Player.canInteractWithBlock}. */
    double REACH = 4.0;
    String NONE = "message.void_reclaimer.vessel_log.none";

    /** Its vessel's entry in the register, docked or not, or null before it has one and on a station. */
    @Nullable
    VesselRegister.Entry vesselEntry();

    /** The number it carries, as saved with it: its vessel's as it last looked, 0 before it has one. For the readout and tests. */
    int carriedNumber();

    /** Names its vessel, docked or not; "" takes the name away. False when it is on no vessel in the register. */
    boolean renameVessel(String name);

    /** Opens the log of the vessel of the block at {@code pos} for {@code player}, or tells them it is on none. Server only. */
    static void open(ServerPlayer player, BlockPos pos) {
        VesselRegister.Entry entry = player.level().getBlockEntity(pos) instanceof VesselBlock block ? block.vesselEntry() : null;
        if (entry == null) {
            player.displayClientMessage(Component.translatable(NONE), true);
        } else {
            PacketDistributor.sendToPlayer(player, VesselLogPayload.of(pos, entry));
        }
    }

    /** The vessel block at {@code pos} that {@code player} can reach, or null. It loads nothing. */
    @Nullable
    static VesselBlock within(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        return !player.isSpectator() && level.isLoaded(pos) && player.canInteractWithBlock(pos, REACH)
                && level.getBlockEntity(pos) instanceof VesselBlock block ? block : null;
    }
}
