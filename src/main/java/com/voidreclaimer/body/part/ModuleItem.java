package com.voidreclaimer.body.part;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.registry.DescribedItem;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A body module (core, thruster, storage, sensor, tool, cosmetic). Does nothing in the hand: mount it on a section in
 * the Body tab of the Replicator. Its stats live in the {@code module} component, shown in the tooltip along with an
 * optional description ({@code item.void_reclaimer.<name>.tooltip}).
 */
public class ModuleItem extends Item {
    public ModuleItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return com.voidreclaimer.relic.Artifacts.named(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.describe(this, tooltip);
        com.voidreclaimer.relic.Artifacts.describe(stack, tooltip);
        if (com.voidreclaimer.api.body.HudLink.carries(stack)) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.hud_link_fitted").withStyle(ChatFormatting.AQUA));
        }
        ModuleStats stats = Parts.module(stack);
        if (stats == null) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.void_reclaimer.module", stats.kind().displayName(), stats.tier(), fmt(stats.mass()))
                .withStyle(ChatFormatting.DARK_AQUA));
        stats.core().ifPresent(c -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.core", fmt(c.energyCapacity()),
                fmt(c.solarRate())).withStyle(ChatFormatting.GRAY)));
        stats.core().filter(c -> c.dysonSolar() > 0f).ifPresent(c -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.dyson_solar", fmt(c.dysonSolar() * 100f))
                .withStyle(ChatFormatting.GRAY)));
        stats.thruster().ifPresent(t -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.thruster",
                String.format(Locale.ROOT, "%.3f", t.thrust()), fmt(t.topSpeed())).withStyle(ChatFormatting.GRAY)));
        stats.thruster().filter(t -> t.sideBrake() > 0f || t.sideThrust() > 0f).ifPresent(t -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.side_jets",
                String.format(Locale.ROOT, "%.3f", t.sideBrake()), String.format(Locale.ROOT, "%.3f", t.sideThrust())).withStyle(ChatFormatting.GRAY)));
        stats.storage().ifPresent(s -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.storage", s.rows(),
                fmt(s.dustCapacity())).withStyle(ChatFormatting.GRAY)));
        stats.plating().ifPresent(p -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.plating", fmt(p.health()))
                .withStyle(ChatFormatting.GRAY)));
        stats.afterburner().ifPresent(a -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.afterburner", fmt(a.speedFactor()), fmt(a.burnSeconds()),
                fmt(a.cooldownSeconds()), fmt(a.energyPerSecond())).withStyle(ChatFormatting.GRAY)));
        stats.lander().ifPresent(l -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.lander", fmt(l.brakeHeight()), fmt(l.touchdownSpeed()))
                .withStyle(ChatFormatting.GRAY)));
        stats.magBoots().ifPresent(m -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.mag_boots").withStyle(ChatFormatting.GRAY)));
        stats.deflector().ifPresent(d -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.deflector", fmt(d.energyPerRock()))
                .withStyle(ChatFormatting.GRAY)));
        stats.stabiliser().ifPresent(s -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.stabiliser", fmt(s.turnRate()))
                .withStyle(ChatFormatting.GRAY)));
        stats.stabiliser().filter(s -> s.rollSpeed() > 0f).ifPresent(s -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.stabiliser_roll",
                fmt(s.rollSpeed())).withStyle(ChatFormatting.GRAY)));
        stats.ionShield().ifPresent(s -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.ion_shield", fmt(s.share() * 100f))
                .withStyle(ChatFormatting.GRAY)));
        stats.airFilter().ifPresent(f -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.air_filter", f.secondsPerItem() / 60)
                .withStyle(ChatFormatting.GRAY)));
        stats.minSize().ifPresent(size -> tooltip.add(Component.translatable("tooltip.void_reclaimer.module.min_size",
                Component.translatable("body." + size.location().getNamespace() + ".size." + size.location().getPath()))
                .withStyle(ChatFormatting.GOLD)));
    }

    public static String fmt(float value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.format(Locale.ROOT, "%.2f", value);
    }
}
