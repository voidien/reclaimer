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
 * used in the air while sneaking it forgets its camera. Used on a Video Screen it gives the screen a copy of its camera as the feed
 * ({@link #show}; PR 4, {@code cam-screen}). Used on another block's face by a player with a HUD Link Mk II it pins its camera's feed
 * there, private to that player; sneaking it takes such a panel down ({@link #useOn}; PR 10, {@code cam-card-wall}).
 */
public class FeedCardItem extends Item {
    public FeedCardItem(Properties properties) {
        super(properties);
    }

    /** First, so the camera's or the screen's own right-click (its readout) does not take the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var target = context.getLevel().getBlockEntity(context.getClickedPos());
        if (!(target instanceof HullCameraBlockEntity) && !(target instanceof VideoScreenBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide()) {
            Component said = target instanceof HullCameraBlockEntity camera ? link(stack, camera) : show(stack, (VideoScreenBlockEntity) target);
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(said, true);
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    /**
     * On any other block's face, once the block's own use has passed ({@code cam-card-wall}, PR 10; {@link WallPinning}): with a HUD Link
     * Mk II it pins its camera's feed there as a private panel; sneaking on a face with a pin it takes that pin down. Sneaking where there
     * is no pin passes, so the card is cleared as in the air.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        WallPinning.Use use = WallPinning.use(player, context.getItemInHand(), context.getLevel(), context.getClickedPos(), context.getClickedFace());
        if (use == WallPinning.Use.PASS) {
            return InteractionResult.PASS;
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer server && context.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            WallPinning.act(use, server, context.getItemInHand(), level, context.getClickedPos(), context.getClickedFace());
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

    /**
     * Gives the Video Screen {@code screen} (its whole joined screen) a copy of the card's camera as its feed, and what to tell the player;
     * the card keeps its camera, so one card sets up many screens. A card with no camera changes nothing and says how to link it.
     */
    public static Component show(ItemStack card, VideoScreenBlockEntity screen) {
        CameraLink link = card.get(ModDataComponents.CAMERA_LINK.get());
        if (link == null || !link.linked()) {
            return Component.translatable("message.void_reclaimer.feed_card.screen_empty").withStyle(ChatFormatting.GRAY);
        }
        boolean same = screen.feed() == link.camera();
        ScreenJoin.setFeed(screen, link.camera());
        return Component.translatable(same ? "message.void_reclaimer.feed_card.screen_same" : "message.void_reclaimer.feed_card.screen", link.camera())
                .withStyle(ChatFormatting.AQUA);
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
        tooltip.add(Component.translatable("tooltip.void_reclaimer.feed_card.pin").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.void_reclaimer.feed_card.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
