package com.voidreclaimer.machine;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** The lines a machine adds to Create's goggle tooltip, under what the goggles already say of its speed and stress. */
public final class MachineGoggles {
    private static final String INDENT = "    ";

    private MachineGoggles() {}

    /**
     * What a machine's goggles would say now, as a number to tell it from what they said before. A client only hears a machine's state for
     * the goggles, so a machine sends when this has changed: an idle factory says nothing.
     */
    public static int shown(java.util.function.Consumer<List<Component>> lines) {
        List<Component> tooltip = new java.util.ArrayList<>();
        lines.accept(tooltip);
        return tooltip.hashCode();
    }

    private static void line(List<Component> tooltip, String key, Object... args) {
        say(tooltip, ChatFormatting.GRAY, key, args);
    }

    /** A line of a machine's own, {@code goggles.void_reclaimer.<key>}, set in under Create's. */
    public static void say(List<Component> tooltip, ChatFormatting style, String key, Object... args) {
        add(tooltip, Component.translatable("goggles.void_reclaimer." + key, args).withStyle(style));
    }

    /** The first line, beside the goggles' icon, for a machine Create has nothing to say of: a generator giving nothing, say. */
    public static void title(List<Component> tooltip, Component name) {
        tooltip.add(Component.literal(INDENT).append(name));
    }

    /** Any line, set in under Create's. */
    public static void add(List<Component> tooltip, Component line) {
        tooltip.add(Component.literal(INDENT).append(line));
    }

    /** How far through its work a machine is, {@code share} from 0 to 1. */
    static void progress(List<Component> tooltip, float share) {
        line(tooltip, "progress", Math.round(share * 100f));
    }

    static void tank(List<Component> tooltip, Component name, FluidStack fluid, int capacity) {
        line(tooltip, "tank", name, fluid.getAmount(), capacity);
    }

    static void items(List<Component> tooltip, ItemStack stack) {
        if (!stack.isEmpty()) {
            line(tooltip, "items", stack.getHoverName(), stack.getCount());
        }
    }

    /** {@code share} of a cloud's full density, from 0 to 1. */
    static void density(List<Component> tooltip, double share) {
        line(tooltip, "density", Math.round(share * 100.0));
    }

    public static void energy(List<Component> tooltip, int stored, int capacity) {
        line(tooltip, "energy", stored, capacity);
    }
}
