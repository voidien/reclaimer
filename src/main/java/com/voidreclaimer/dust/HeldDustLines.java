package com.voidreclaimer.dust;

import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The tooltip lines of an item that kept a Dust Tank's dust ({@code void_reclaimer:held_dust}): one per kind, such as "120 Metallic",
 * by id. Any item with the component shows them, so an addon's block that keeps its dust the same way gets them too.
 * {@code client/TankTooltips} adds them.
 */
public final class HeldDustLines {
    public static final String KEY = "tooltip.void_reclaimer.held_dust";

    private HeldDustLines() {}

    public static List<Component> of(ItemStack stack, RegistryAccess access) {
        DustData held = stack.get(ModDataComponents.HELD_DUST.get());
        if (held == null) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        held.amounts().forEach((kind, amount) -> lines.add(Component.translatable(KEY, DustTransfer.shown(amount), DustKinds.name(access, kind))
                .withStyle(ChatFormatting.GRAY)));
        return lines;
    }
}
