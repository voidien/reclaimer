package com.voidreclaimer.machine;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The lines a machine adds to Create's goggle tooltip, under what the goggles already say of its speed and stress, and to Jade's
 * ({@code compat/jade}). A machine gives plain lines through {@link Readout}; whoever shows them sets them in.
 */
public final class MachineGoggles {
    private static final String INDENT = "    ";

    private MachineGoggles() {}

    /** A block of ours that tells its state in lines: what only it can say of itself, with no title. */
    public interface Readout {
        void addMachineLines(List<Component> lines);
    }

    /**
     * Create's goggles for a readout: its lines set in under what Create said ({@code createSaid}), or under the block's name when
     * Create said nothing, as of a generator giving nothing. Returns true, as Create's tooltip wants when lines were added.
     */
    public static boolean goggles(List<Component> tooltip, boolean createSaid, Component name, Readout readout) {
        if (!createSaid) {
            tooltip.add(indent(name));
        }
        List<Component> lines = new java.util.ArrayList<>();
        readout.addMachineLines(lines);
        lines.forEach(line -> tooltip.add(indent(line)));
        return true;
    }

    /** Lines Jade draws itself, from a block's energy, fluid and item capabilities, which every machine giving one of these has. */
    private static final java.util.Set<String> JADE_DRAWS = java.util.Set.of(com.voidreclaimer.energy.EnergyLine.KEY, "goggles.void_reclaimer.tank", "goggles.void_reclaimer.items");

    /** A readout's lines for Jade: all but those Jade already draws (energy, tanks and items), so nothing shows twice. */
    public static List<Component> forJade(Readout readout) {
        List<Component> lines = new java.util.ArrayList<>();
        readout.addMachineLines(lines);
        lines.removeIf(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && JADE_DRAWS.contains(t.getKey()));
        return lines;
    }

    /** A line set in under Create's goggle icon. */
    public static Component indent(Component line) {
        return Component.literal(INDENT).append(line);
    }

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

    /** A line of a machine's own, {@code goggles.void_reclaimer.<key>}. */
    public static void say(List<Component> tooltip, ChatFormatting style, String key, Object... args) {
        tooltip.add(Component.translatable("goggles.void_reclaimer." + key, args).withStyle(style));
    }

    /**
     * Why a kinetic machine stands still, in gold, when {@code key} says so ({@code goggles.void_reclaimer.<key>}); nothing for null, a
     * machine at work. Every such line may read the slowest speed the machines run at.
     */
    static void stopped(List<Component> tooltip, @javax.annotation.Nullable String key) {
        if (key != null) {
            say(tooltip, ChatFormatting.GOLD, key, com.voidreclaimer.Config.MACHINE_MIN_RPM.get());
        }
    }

    /** How far through its work a machine is, {@code share} from 0 to 1. */
    static void progress(List<Component> tooltip, float share) {
        line(tooltip, "progress", Math.round(share * 100f));
    }

    public static void tank(List<Component> tooltip, Component name, FluidStack fluid, int capacity) {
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
