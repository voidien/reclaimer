package com.voidreclaimer.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Writes one player's file now, and no other's: for {@code link.Links.saveNow(ServerPlayer)}. */
@Mixin(PlayerList.class)
public interface PlayerListSaveInvoker {
    @Invoker("save")
    void void_reclaimer$save(ServerPlayer player);
}
