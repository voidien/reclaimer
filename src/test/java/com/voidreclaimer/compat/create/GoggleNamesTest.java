package com.voidreclaimer.compat.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class GoggleNamesTest {
    @Test
    void aNamedBlockGetsOneLineCarryingItsName() {
        Optional<Component> line = GoggleNames.line(Optional.of("North Pump"));
        assertTrue(line.isPresent(), "a named block gets its line");
        String text = line.get().getString();
        assertTrue(text.startsWith("    "), "the line is set in under the goggle icon, as the machine lines are: " + text);
        TranslatableContents name = (TranslatableContents) line.get().getSiblings().get(0).getContents();
        assertEquals(GoggleNames.KEY, name.getKey());
        assertEquals("North Pump", ((Component) name.getArgs()[0]).getString(), "the line carries the block's own name");
    }

    @Test
    void anUnnamedBlockGetsNoLine() {
        assertTrue(GoggleNames.line(Optional.empty()).isEmpty(), "no name, no line");
        assertTrue(GoggleNames.line(Optional.of(" ")).isEmpty(), "a blank name says nothing, so no line");
    }
}
