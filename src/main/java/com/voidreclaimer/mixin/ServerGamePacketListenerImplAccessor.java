package com.voidreclaimer.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Where the server waits for a player to confirm a teleport. Tests read it to see a move pulled back (the server teleports the player and
 * waits) and clear it, as a client's confirmation would, before sending the next move.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGamePacketListenerImplAccessor {
    @Accessor("awaitingPositionFromClient")
    Vec3 void_reclaimer$awaitingPosition();

    @Accessor("awaitingPositionFromClient")
    void void_reclaimer$setAwaitingPosition(Vec3 position);
}
