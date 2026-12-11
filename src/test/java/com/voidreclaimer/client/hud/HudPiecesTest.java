package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HudPiecesTest {
    private static final ResourceLocation ROCKS = VoidReclaimer.id("rock_markers");
    private static final ResourceLocation HEALTH = ResourceLocation.withDefaultNamespace("player_health");

    @Test
    void theScreenListsEveryLayerTheOptionNames() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String config = Files.readString(root.resolve("src/main/java/com/voidreclaimer/ClientConfig.java"));
        Matcher comment = Pattern.compile("a bare name is ours: (.*?)\\. Others by full id", Pattern.DOTALL).matcher(config);
        assertTrue(comment.find(), "the hiddenLayers comment lists our ids");
        Set<String> named = new TreeSet<>();
        for (String part : comment.group(1).replaceAll("\"\\s*\\+\\s*\"", "").split(",")) {
            named.add(part.trim());
        }
        assertEquals(named, new TreeSet<>(HudPieces.OURS), "the HUD screen and the option's comment name the same layers");
        assertEquals(HudPieces.OURS.size(), Set.copyOf(HudPieces.OURS).size(), "no piece twice");
        assertEquals(HudPieces.OURS.size() + HudPieces.VANILLA_SLOTS.size(), HudPieces.ALL.size());
        assertTrue(HudPieces.ALL.containsAll(HudPieces.VANILLA_SLOTS), "the health bar, the energy cells and the capacity bar are listed by vanilla's slots");
    }

    @Test
    void hidingAddsOursByItsBareNameAndVanillasByItsFullId() {
        assertEquals(List.of("hint", "rock_markers"), HudPieces.toggled(List.of("hint"), ROCKS));
        assertEquals(List.of("minecraft:player_health"), HudPieces.toggled(List.of(), HEALTH));
        assertTrue(HudPieces.listed(HudPieces.toggled(List.of(), ROCKS), ROCKS));
    }

    @Test
    void showingTakesOutEveryWayOfWritingItAndKeepsTheRest() {
        List<String> written = Arrays.asList("othermod:panel", "rock_markers", "not an id!", " void_reclaimer:rock_markers ", "hint");
        assertTrue(HudPieces.listed(written, ROCKS));
        List<String> shown = HudPieces.toggled(written, ROCKS);
        assertEquals(List.of("othermod:panel", "not an id!", "hint"), shown);
        assertFalse(HudPieces.listed(shown, ROCKS));
    }

    @Test
    void aPiecesNameIsItsPathUnderTheLayerKeys() {
        assertEquals("hud.void_reclaimer.layer.rock_markers", HudPieces.nameKey(ROCKS));
        assertEquals("hud.void_reclaimer.layer.player_health", HudPieces.nameKey(HEALTH));
    }
}
