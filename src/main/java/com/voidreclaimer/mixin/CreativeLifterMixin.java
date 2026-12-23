package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidreclaimer.body.lifter.LifterHand;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A creative client says what a slot has from its own copy, which lacks what a Lifter's block holds: {@link LifterHand} puts that back. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeLifterMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyExpressionValue(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;itemStack()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack void_reclaimer$wholeLoad(ItemStack said, @Local(argsOnly = true) ServerboundSetCreativeModeSlotPacket packet) {
        return LifterHand.whole(player, packet.slotNum(), said);
    }
}
