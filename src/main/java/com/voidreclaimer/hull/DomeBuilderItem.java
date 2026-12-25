package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Dome Builder (windows-domes, 2026-12-25; the owner's note on n1225d-windows: "a dome tool to create any sized"): a click puts a glass dome up on
 * the block looked at, on a floor, a wall or a ceiling, as wide as the wheel on the shape wheel's key set it ({@link #width}), of Viewports from the
 * inventory, as many as it has square blocks of glass. A click on a dome fills its holes. What it would put up is drawn first ({@code client/render/DomeGhost}).
 *
 * <p>It acts before the item's plain use, as the {@link PlateCarverItem} does and for the same reason: a change a mod refuses costs nothing.
 */
public final class DomeBuilderItem extends Item {
    /** How wide a new one builds. */
    public static final int WIDTH = 5;

    public DomeBuilderItem(Properties properties) {
        super(properties);
    }

    /** The builder {@code player}'s click uses: the one in the main hand, or in the other while the main one holds no block; empty for none. */
    public static ItemStack held(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack used = main.getItem() instanceof DomeBuilderItem || main.getItem() instanceof BlockItem ? main : player.getOffhandItem();
        return used.getItem() instanceof DomeBuilderItem ? used : ItemStack.EMPTY;
    }

    /** How wide a dome {@code builder} puts up. */
    public static int width(ItemStack builder) {
        int width = builder.getOrDefault(ModDataComponents.DOME_WIDTH.get(), WIDTH);
        return DomeShape.fits(width) ? width : WIDTH;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !MayBuild.at(player, context.getLevel(), context.getClickedPos())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer by) {
            build(by, Dome.at(context.getLevel(), new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()), width(stack)));
        }
        // Never on to the other hand, whose block would go in the dome's place.
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private static void build(ServerPlayer player, Dome dome) {
        Component no = refusal(player, dome);
        if (no != null) {
            player.displayClientMessage(no, true);
        } else if (dome.build(player)) {
            if (!player.hasInfiniteMaterials()) {
                take(player, dome.glassMissing());
            }
            player.level().playSound(null, dome.origin(), SoundType.GLASS.getPlaceSound(), SoundSource.BLOCKS, 1f, 0.8f);
        }
    }

    /** Why a click of {@code player} would not put {@code dome} up, or null when it would: one answer for the click and for what is drawn before it. */
    @Nullable
    public static Component refusal(Player player, Dome dome) {
        if (dome.stopped()) {
            return Component.translatable("message.void_reclaimer.dome_builder.blocked", dome.width(), player.level().getBlockState(dome.blocked().get(0)).getBlock().getName());
        }
        if (dome.missing().isEmpty()) {
            return Component.translatable("message.void_reclaimer.dome_builder.whole");
        }
        if (dome.adrift()) {
            return Component.translatable("message.void_reclaimer.dome_builder.adrift", dome.width());
        }
        if (isShort(player, dome)) {
            return Component.translatable("message.void_reclaimer.dome_builder.short", dome.glassMissing(), count(player));
        }
        return dome.clear(player.level()) ? null : Component.translatable("message.void_reclaimer.dome_builder.in_the_way");
    }

    /** Whether {@code player} has too few Viewports for what {@code dome} lacks. */
    public static boolean isShort(Player player, Dome dome) {
        return !player.hasInfiniteMaterials() && count(player) < dome.glassMissing();
    }

    /** Whether a dome may take of {@code stack}: Viewports as they are made. One with a name is somebody's own. */
    private static boolean isGlass(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(stack, Dome.glass());
    }

    /** How many Viewports {@code player} has for a dome. */
    public static int count(Player player) {
        int count = isGlass(player.getOffhandItem()) ? player.getOffhandItem().getCount() : 0;
        for (ItemStack stack : player.getInventory().items) {
            count += isGlass(stack) ? stack.getCount() : 0;
        }
        return count;
    }

    private static void take(Player player, int count) {
        int left = count;
        if (isGlass(player.getOffhandItem())) {
            left -= player.getOffhandItem().split(left).getCount();
        }
        for (ItemStack stack : player.getInventory().items) {
            if (left > 0 && isGlass(stack)) {
                left -= stack.split(left).getCount();
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        int width = width(stack);
        lines.add(Component.translatable("tooltip.void_reclaimer.dome_builder").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.dome_builder.mend").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.dome_builder.width", Component.literal(Integer.toString(width)).withStyle(ChatFormatting.AQUA),
                Component.literal(Integer.toString(DomeShape.of(width).glass())).withStyle(ChatFormatting.AQUA),
                Component.keybind("key.void_reclaimer.shape_wheel")).withStyle(ChatFormatting.GRAY));
    }
}
