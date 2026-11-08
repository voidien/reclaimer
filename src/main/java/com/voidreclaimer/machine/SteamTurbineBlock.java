package com.voidreclaimer.machine;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The Steam Turbine's block: a machine with a shaft, and a hand can put ice or fuel into it as a funnel does. */
public class SteamTurbineBlock extends MachineBlock<SteamTurbineBlockEntity> {
    public SteamTurbineBlock(Properties properties) {
        super(properties, SteamTurbineBlockEntity.class, ModBlockEntities.STEAM_TURBINE::get);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.isEmpty() || player.isSpectator() || !(level.getBlockEntity(pos) instanceof SteamTurbineBlockEntity turbine)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        int slot = SteamTurbineBlockEntity.waterOf(stack) > 0 ? SteamTurbineBlockEntity.ICE
                : HeaterBlockEntity.isFuel(stack) ? SteamTurbineBlockEntity.FUEL : -1;
        if (slot < 0) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide) {
            ItemStack left = turbine.inventory().insertItem(slot, stack.copy(), false);
            if (!player.getAbilities().instabuild) {
                player.setItemInHand(hand, left);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
