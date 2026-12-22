package com.voidreclaimer.body.part;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.registry.DescribedItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A body section (hull, torso, limb, wing, ...). Does nothing in the hand: install it in a socket from the Body tab.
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

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.describe(this, tooltip);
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
