package com.voidreclaimer.display;

import com.voidreclaimer.machine.MachineGoggles;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Vec3i;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What the goggles say of a Holo Projector: what it shows, and that a sneak-use moves it on to the next readout. A client has the
 * whole display already (the projector's update tag), so both sides read it the same way.
 */
public final class HoloGoggles {
    private HoloGoggles() {}

    /** @param pin the offset its readout is pinned to, or null */
    public static void lines(HoloDisplay display, @Nullable Vec3i pin, List<Component> lines) {
        ResourceLocation mode = display.mode();
        if (mode.equals(HoloDisplay.Mode.TEXT)) {
            if (display.lines().isEmpty()) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.empty");
            } else if (display.lines().size() == 1) {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.text_one");
            } else {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.text", display.lines().size());
            }
        } else if (mode.equals(HoloDisplay.Mode.READOUT)) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.readout", sourceName(display.source()));
            if (pin != null) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.pinned", pin.getX(), pin.getY(), pin.getZ());
            }
        } else if (mode.equals(HoloDisplay.Mode.MODEL)) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.model", display.subject());
        } else if (mode.equals(HoloDisplay.Mode.BODY)) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.body");
        } else if (mode.equals(HoloDisplay.Mode.GLOBE)) {
            if (HoloGlobes.EARTH.equals(display.subject())) {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe_earth");
            } else if (HoloGlobes.DYSON.equals(display.subject())) {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe_dyson");
            } else {
                MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.globe", display.subject());
            }
        } else if (mode.equals(HoloDisplay.Mode.SHIP)) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.ship");
        } else if (mode.equals(HoloDisplay.Mode.MAP)) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, display.showsNetwork() ? "holo.network" : display.showsContacts() ? "holo.contacts" : "holo.map");
            if (display.showsContacts() && pin != null) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.pinned", pin.getX(), pin.getY(), pin.getZ());
            }
        } else {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "holo.mode", modeName(mode));
        }
        MachineGoggles.say(lines, ChatFormatting.GRAY, "holo.next");
    }

    /** An addon's mode's name: {@code holo_mode.<namespace>.<path>} in the lang file, its id without one. */
    public static Component modeName(ResourceLocation mode) {
        return Component.translatableWithFallback("holo_mode." + mode.getNamespace() + "." + mode.getPath(), mode.toString());
    }

    /** A readout kind's name: {@code holo_readout.<namespace>.<path>} in the lang file, its id without one. */
    public static Component sourceName(ResourceLocation source) {
        return Component.translatableWithFallback("holo_readout." + source.getNamespace() + "." + source.getPath(), source.toString());
    }
}
