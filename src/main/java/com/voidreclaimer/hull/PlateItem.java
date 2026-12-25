package com.voidreclaimer.hull;

import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A hull plate, wired plate, lamp or window in the hand: it places the whole block, or the shape its holder picked on the wheel
 * ({@link PlateShapeChoice}) if it comes in it, and every shape costs the one item (the owner's answer n1222b-q-pick of 2026-12-22). The shaped
 * block's item is this one, so it gives the same back; stairs are the grade's own stairs block and come back as that. A slab is the grade's own too,
 * half a plate: its placer gets the other half back as a second slab ({@link PlateSplit}).
 */
public final class PlateItem extends BlockItem {
    private final PlateFamily family;

    public PlateItem(PlateFamily family, Properties properties) {
        super(family.block().get(), properties);
        this.family = family;
    }

    public PlateFamily family() {
        return family;
    }

    /** The plate {@code player} holds, in the main hand before the other; null for none. */
    @Nullable
    public static PlateItem held(Player player) {
        return player.getMainHandItem().getItem() instanceof PlateItem main ? main : player.getOffhandItem().getItem() instanceof PlateItem off ? off : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.void_reclaimer.plate_shapes", Component.keybind("key.void_reclaimer.shape_wheel")).withStyle(ChatFormatting.GRAY));
        if (family.stairs() != null) {
            lines.add(Component.translatable("tooltip.void_reclaimer.plate_stairs").withStyle(ChatFormatting.GRAY));
        }
        if (family.slab() != null) {
            lines.add(Component.translatable("tooltip.void_reclaimer.plate_slab").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result.consumesAction() && context.getPlayer() instanceof ServerPlayer player) {
            BlockPos pos = context.getClickedPos();
            // One slab stands there, not two, whatever state the item carried.
            if (family.half(context.getLevel().getBlockState(pos))) {
                PlateSplit.placed(player, pos, family);
            }
        }
        return result;
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        Player player = context.getPlayer();
        PlateShape shape = player == null ? null : family.next(PlateShapeChoice.of(player));
        // A Deployer has its owner's pick, but the second slab would lie in it as overflow and stop it: it sets a whole plate.
        if (shape == null || family.half(shape) && player instanceof FakePlayer) {
            return super.getPlacementState(context);
        }
        BlockState state = family.placed(context, shape);
        return state != null && canPlace(context, state) ? state : null;
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        super.registerBlocks(map, item);
        map.put(family.shaped().get(), item);
        if (family.stenciled() != null) {
            map.put(family.stenciled().get(), item);
        }
    }
}
