package com.voidreclaimer.display;

import com.voidreclaimer.machine.MachineGoggles;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What the goggles say of a Holo Projector: what it shows, and that a sneak-use moves it on to the next readout. A client has the
 * whole display already (the projector's update tag), so both sides read it the same way.
 */
public final class HoloGoggles {
    private HoloGoggles() {}

    public static void lines(HoloDisplay display, List<Component> lines) {
        switch (display.mode()) {
            case TEXT -> {
                if (display.lines().isEmpty()) {
                    MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.empty");
                } else if (display.lines().size() == 1) {
                    MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.text_one");
                } else {
                    MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.text", display.lines().size());
                }
            }
            case READOUT -> MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.readout", sourceName(display.source()));
            case MODEL -> MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.model", display.subject());
            case BODY -> MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.body");
            case GLOBE -> {
                if (HoloGlobes.EARTH.equals(display.subject())) {
                    MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe_earth");
                } else if (HoloGlobes.DYSON.equals(display.subject())) {
                    MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe_dyson");
                } else {
                    MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe", display.subject());
                }
            }
            case SHIP -> MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.ship");
            case MAP -> MachineGoggles.say(lines, ChatFormatting.AQUA, display.showsNetwork() ? "holo.network" : "holo.map");
        }
        MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.next");
    }

    /** A readout kind's name: {@code holo_readout.<namespace>.<path>} in the lang file, its id without one. */
    public static Component sourceName(ResourceLocation source) {
        return Component.translatableWithFallback("holo_readout." + source.getNamespace() + "." + source.getPath(), source.toString());
    }
}
