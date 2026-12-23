package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hull plate in the hand: it places the whole block, or the shape its holder picked on the wheel ({@link PlateShapeChoice}), and every
 * shape costs the one plate (the owner's answer n1222b-q-pick of 2026-12-22). The shaped block's item is this one, so it gives a plate back.
 */
public final class PlateItem extends BlockItem {
    private final ModBlocks.HullSet plate;

    public PlateItem(ModBlocks.HullSet plate, Properties properties) {
        super(plate.block().get(), properties);
        this.plate = plate;
    }

    public ModBlocks.HullSet plate() {
        return plate;
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        Player player = context.getPlayer();
        PlateShape shape = player == null ? null : PlateShapeChoice.of(player);
        if (shape == null) {
            return super.getPlacementState(context);
        }
        BlockState state = plate.shaped().get().placed(context, shape);
        return canPlace(context, state) ? state : null;
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        super.registerBlocks(map, item);
        map.put(plate.shaped().get(), item);
    }
}
