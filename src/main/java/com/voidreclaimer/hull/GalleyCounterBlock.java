package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A worktop with a hob and a sink: a right-click opens the game's own crafting grid on it. It keeps nothing ({@link GalleyMenu}). */
public class GalleyCounterBlock extends FloorPieceBlock {
    public static final MapCodec<GalleyCounterBlock> CODEC = simpleCodec(GalleyCounterBlock::new);
    private static final Component TITLE = Component.translatable("container.crafting");

    public GalleyCounterBlock(Properties properties) {
        super(15, 12, properties);
    }

    @Override
    protected MapCodec<GalleyCounterBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new GalleyMenu(id, inventory, ContainerLevelAccess.create(level, pos)), TITLE));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
