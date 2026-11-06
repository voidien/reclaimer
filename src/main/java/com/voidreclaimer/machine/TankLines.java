package com.voidreclaimer.machine;

import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The tooltip lines of an item that kept a machine's tanks ({@code void_reclaimer:tanks}): one per fluid it holds, such as
 * "700 mB Water", in the machine's own order, with empty tanks left out. Any item with the component shows them, so an
 * addon's machine that keeps its tanks the same way gets them too. {@code client/TankTooltips} adds them.
 */
public final class TankLines {
    public static final String KEY = "tooltip.void_reclaimer.tank";

    private TankLines() {}

    public static List<Component> of(ItemStack stack) {
        List<FluidStack> tanks = stack.get(ModDataComponents.TANKS.get());
        if (tanks == null) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        for (FluidStack fluid : tanks) {
            if (!fluid.isEmpty()) {
                lines.add(Component.translatable(KEY, fluid.getAmount(), fluid.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }
}
