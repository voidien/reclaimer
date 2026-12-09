package com.voidreclaimer.railgun;

import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Carries a Catcher to its railgun: used on a Catcher it reads it, and used on a Cargo Railgun it gives it that Catcher. The card keeps it, for the next railgun. */
public class SensorCardItem extends Item {
    public SensorCardItem(Properties properties) {
        super(properties);
    }

    /** First, or the block's own right-click would open its slots. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof RailgunEnd end)) {
            return InteractionResult.PASS;
        }
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(use(level, stack, end, context.getPlayer().getUUID()), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    /** What the card does on {@code end}, and what to tell the player. */
    public static Component use(ServerLevel level, ItemStack card, RailgunEnd end) {
        return use(level, card, end, null);
    }

    /** The same, for {@code by}: a crate from a railgun they link and nothing catches is theirs to fetch. */
    public static Component use(ServerLevel level, ItemStack card, RailgunEnd end, @javax.annotation.Nullable java.util.UUID by) {
        if (end instanceof CargoRailgunBlockEntity gun) {
            return link(level, card, gun, by);
        }
        Vec3 place = Ships.worldCentre(level, end.getBlockPos());
        if (place == null) {
            return Component.translatable("message.void_reclaimer.sensor_card.no_ship").withStyle(ChatFormatting.RED);
        }
        card.set(ModDataComponents.SENSOR_LINK.get(), new SensorLink(GlobalPos.of(level.dimension(), end.getBlockPos()), place));
        return Component.translatable("message.void_reclaimer.sensor_card.read").withStyle(ChatFormatting.AQUA);
    }

    private static Component link(ServerLevel level, ItemStack card, CargoRailgunBlockEntity gun, @javax.annotation.Nullable java.util.UUID by) {
        SensorLink link = card.get(ModDataComponents.SENSOR_LINK.get());
        if (link == null) {
            return Component.translatable("message.void_reclaimer.sensor_card.empty").withStyle(ChatFormatting.GRAY);
        }
        if (!link.catcher().dimension().equals(level.dimension())) {
            // Another world's Catcher links only through a live relay launched for this pair, and then how far it is doesn't matter.
            var relay = CargoRelays.linking(level.getServer(), GlobalPos.of(level.dimension(), gun.getBlockPos()), link.catcher());
            if (relay.isEmpty()) {
                return Component.translatable("message.void_reclaimer.sensor_card.other_world").withStyle(ChatFormatting.RED);
            }
            gun.setTarget(link, by);
            return Component.translatable("message.void_reclaimer.sensor_card.relayed").withStyle(ChatFormatting.AQUA);
        }
        double distance = gun.distanceTo(link);
        if (distance < 0.0 || distance > gun.range()) {
            return Component.translatable("message.void_reclaimer.sensor_card.too_far", Math.round(distance), Math.round(gun.range())).withStyle(ChatFormatting.RED);
        }
        gun.setTarget(link, by);
        return Component.translatable("message.void_reclaimer.sensor_card.linked", Math.round(distance)).withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        SensorLink link = stack.get(ModDataComponents.SENSOR_LINK.get());
        tooltip.add(link == null ? Component.translatable("tooltip.void_reclaimer.sensor_card.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.void_reclaimer.sensor_card.read", Math.round(link.place().x), Math.round(link.place().y), Math.round(link.place().z)).withStyle(ChatFormatting.GRAY));
    }
}
