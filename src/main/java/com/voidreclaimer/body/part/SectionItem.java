package com.voidreclaimer.body.part;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.lifter.LifterLoad;
import com.voidreclaimer.body.lifter.Lifters;
import com.voidreclaimer.body.runner.RunnerPacks;
import com.voidreclaimer.registry.DescribedItem;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A body section (hull, torso, limb, wing, ...). Does nothing in the hand, a Runner's link to its home aside: install it in a socket from the
 * Body tab.
 * Its stats live in the {@code section} component; core sections also name their chassis.
 */
public class SectionItem extends Item {
    public SectionItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return com.voidreclaimer.relic.Artifacts.named(stack, super.getName(stack));
    }

    /** A Runner in the hand is linked to its home with a sneak-use on a Fabricator; a Lifter that still holds a block sets it down. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (Lifters.load(context.getItemInHand()) != null) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                Lifters.setDownFromHand(player, context.getItemInHand(), new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        return context.getItemInHand().has(ModDataComponents.RUNNER.get()) ? RunnerPacks.link(context) : super.useOn(context);
    }

    /** What a Runner's bot still carries once the pack is off the body goes to whoever holds the pack. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer player) {
            RunnerPacks.unload(player, stack);
        }
    }

    /** A pack lost to fire, lava or an explosion spills what its bot carries, as a shulker box does. A black hole's edge takes it with all it holds. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        RunnerPacks.spill(entity);
    }

    /** A Lifter that holds a block is not burned or blown up with it: the block would be gone, or be there twice after a crash. */
    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return Lifters.load(stack) == null && super.canBeHurtBy(stack, source);
    }

    /** Nor does it go with time. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Lifters.load(stack) == null ? super.getEntityLifespan(stack, level) : Integer.MAX_VALUE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.describe(this, tooltip);
        RunnerPacks.describe(stack, tooltip);
        LifterLoad load = Lifters.load(stack);
        if (load != null) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.lifter.carries", load.name()).withStyle(ChatFormatting.AQUA));
        }
        com.voidreclaimer.api.body.UplinkStats uplink = stack.get(ModDataComponents.UPLINK.get());
        if (uplink != null) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.uplink.range", ModuleItem.fmt((float) uplink.range())).withStyle(ChatFormatting.DARK_AQUA));
        }
        com.voidreclaimer.body.waker.Wakers.describe(stack, tooltip);
        com.voidreclaimer.relic.Artifacts.describe(stack, tooltip);
        SectionStats stats = Parts.section(stack);
        if (stats == null) {
            return;
        }
        // A datapack's own socket type with no lang line reads as its path in words, not as a raw key.
        Component type = Component.translatableWithFallback("socket." + stats.socketType().getNamespace() + "." + stats.socketType().getPath(),
                stats.socketType().getPath().replace('_', ' '));
        tooltip.add(Component.translatable(stats.isCore() ? "tooltip.void_reclaimer.section.core" : "tooltip.void_reclaimer.section",
                type, stats.tier(), ModuleItem.fmt(stats.mass())).withStyle(ChatFormatting.DARK_AQUA));
        MutableComponent bonuses = Component.empty();
        bonus(bonuses, "budget", stats.massBudget());
        bonus(bonuses, "health", stats.maxHealth());
        bonus(bonuses, "reach", stats.reach());
        bonus(bonuses, "intake", stats.dustIntake());
        bonus(bonuses, stats.baseRows() == 1 ? "rows_one" : "rows", stats.baseRows());
        bonus(bonuses, "stability", stats.stability());
        bonus(bonuses, "turn", stats.turnRate());
        bonus(bonuses, "wear", stats.wearResistance());
        if (!bonuses.getSiblings().isEmpty()) {
            tooltip.add(bonuses.withStyle(ChatFormatting.GRAY));
        }
        if (!stats.mounts().isEmpty()) {
            List<Component> kinds = new ArrayList<>();
            for (ModuleKind kind : ModuleKind.values()) {
                int count = stats.mounts(kind);
                if (count > 0) {
                    kinds.add(Component.translatable("tooltip.void_reclaimer.section.mount", count, kind.displayName()));
                }
            }
            tooltip.add(listed(Component.translatable("tooltip.void_reclaimer.section.mounts"), kinds).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The head, a space, then the items with commas between, as the bonuses line reads: "Mounts: 1 Core, 2 Storage". */
    static MutableComponent listed(MutableComponent head, List<Component> items) {
        for (int i = 0; i < items.size(); i++) {
            head.append(i == 0 ? " " : ", ").append(items.get(i));
        }
        return head;
    }

    private static void bonus(MutableComponent line, String key, float value) {
        if (value != 0f) {
            if (!line.getSiblings().isEmpty()) {
                line.append(", ");
            }
            line.append(Component.translatable("tooltip.void_reclaimer.section." + key, ModuleItem.fmt(value)));
        }
    }
}
