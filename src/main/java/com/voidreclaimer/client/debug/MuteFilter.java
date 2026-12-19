package com.voidreclaimer.client.debug;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ServerboundChatAckPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;

/**
 * What {@code /vrclient mute} ({@link Mute}) lets through: the keepalive and pong, so the connection stays up, and chat and commands, so a
 * test can still run a server command while the client is quiet. Everything else a playing client sends (its moves, a vehicle's, its
 * input, our payloads) is dropped, as from a client that hung or lost its link with the socket still open.
 */
public final class MuteFilter {
    private MuteFilter() {}

    /** Whether {@code packet} still goes out while the client is muted. */
    public static boolean passes(Packet<?> packet) {
        return packet instanceof ServerboundKeepAlivePacket || packet instanceof ServerboundPongPacket
                || packet instanceof ServerboundChatPacket || packet instanceof ServerboundChatCommandPacket
                || packet instanceof ServerboundChatCommandSignedPacket || packet instanceof ServerboundChatAckPacket
                || packet instanceof ServerboundChatSessionUpdatePacket || packet instanceof ServerboundCommandSuggestionPacket;
    }
}
