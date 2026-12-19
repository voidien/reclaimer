package com.voidreclaimer.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Where the server waits for a player to confirm a teleport. Tests read it to see a move pulled back (the server teleports the player and
 * waits) and clear it, as a client's confirmation would, before sending the next move; and how long it lets a player float before kicking
 * it for flying; and how many moves its client has sent.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGamePacketListenerImplAccessor {
    @Accessor("awaitingPositionFromClient")
    Vec3 void_reclaimer$awaitingPosition();

    @Accessor("awaitingPositionFromClient")
    void void_reclaimer$setAwaitingPosition(Vec3 position);

    /** The id of the teleport the server waits for the client to accept. */
    @Accessor("awaitingTeleport")
    int void_reclaimer$awaitingTeleport();

    /**
     * How many move packets the player's client has sent since its login, counted as the server reads each: one that has not grown since
     * the last look means its client said nothing new meanwhile (the crew-away ledger's last report, rejoin-disarm).
     */
    @Accessor("receivedMovePacketCount")
    int void_reclaimer$receivedMoves();

    /** How many ticks {@code entity} may float over nothing before a server without {@code allow-flight} kicks it. */
    @Invoker("getMaximumFlyingTicks")
    int void_reclaimer$maxFlyingTicks(Entity entity);
}
