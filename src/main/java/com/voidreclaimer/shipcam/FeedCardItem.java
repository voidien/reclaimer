package com.voidreclaimer.shipcam;

import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The Feed Card (ship cameras PR 3, {@code cam-feed-card}): used on a Hull Camera it keeps that camera's id ({@link CameraLink}), so it
 * still names the camera after the camera's ship moves or is reassembled; used on another camera it is linked to that one instead, and
 * used in the air while sneaking it forgets its camera. A Video Screen takes the camera from it in PR 4.
 */
public class FeedCardItem extends Item {
    public FeedCardItem(Properties properties) {
        super(properties);
    }

    /** First, so the camera's own right-click (its readout) does not take the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HullCameraBlockEntity camera)) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide()) {
            Component said = link(stack, camera);
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(said, true);
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    /** Sneaking, in the air: forgets its camera. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // FlightSneakUse, not isSecondaryUseActive: in thruster flight Shift is the down thruster and vanilla never sees a sneak.
        if (!com.voidreclaimer.flight.FlightSneakUse.sneaking(player) || !stack.has(ModDataComponents.CAMERA_LINK.get())) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) {
            clear(stack);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.feed_card.cleared").withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Links {@code card} to {@code camera} (server side: reading the id gives the camera one if it has none yet), and what to tell the player. */
    public static Component link(ItemStack card, HullCameraBlockEntity camera) {
        int id = camera.id();
        CameraLink had = card.get(ModDataComponents.CAMERA_LINK.get());
        String outcome = CameraRules.cardLink(had == null || !had.linked() ? CameraRules.NO_ID : had.camera(), id);
        card.set(ModDataComponents.CAMERA_LINK.get(), new CameraLink(id, Optional.ofNullable(BlockNames.name(camera))));
        return (outcome.equals(CameraRules.RELINKED)
                ? Component.translatable("message.void_reclaimer.feed_card.relinked", id, had.camera())
                : Component.translatable("message.void_reclaimer.feed_card." + outcome, id)).withStyle(ChatFormatting.AQUA);
    }

    /** Forgets the card's camera; false when it had none. */
    public static boolean clear(ItemStack card) {
        return card.remove(ModDataComponents.CAMERA_LINK.get()) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CameraLink link = stack.get(ModDataComponents.CAMERA_LINK.get());
        if (link == null || !link.linked()) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.feed_card.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(link.label().isPresent()
                ? Component.translatable("tooltip.void_reclaimer.feed_card.linked_named", link.camera(), link.label().get()).withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.void_reclaimer.feed_card.linked", link.camera()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.void_reclaimer.feed_card.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
