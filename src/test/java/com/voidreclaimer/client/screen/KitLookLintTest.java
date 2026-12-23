package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Our screens are built from kit 3's widgets only (the UI redo; the owner, 2026-12-12: "gravity generators and maybe other machines are
 * on the old UI, especially the buttons"): a {@link KitButton}, which draws only the thin look, and a {@link KitTextBox}. This reads the
 * client and mixin source and refuses vanilla's own button, text box, checkbox and cycle button, and the kit 2 bar picture.
 */
class KitLookLintTest {
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** What in this source is not on the kit: each as a short reason, empty when all is. */
    static List<String> offKit(String source) {
        List<String> found = new ArrayList<>();
        int at = source.indexOf("Button.builder(");
        while (at >= 0) {
            String statement = source.substring(at, statementEnd(source, at));
            // A builder handed to KitButton (".build(KitButton::new)" or "new KitButton(Button.builder(...")) is on the kit.
            boolean kit = statement.contains("KitButton::new") || source.substring(Math.max(0, at - 16), at).contains("new KitButton(");
            if (!kit) {
                found.add("vanilla Button.builder");
            }
            at = source.indexOf("Button.builder(", at + 1);
        }
        for (String vanilla : new String[] {"new Button(", "new EditBox(", "Checkbox.builder(", "CycleButton.builder(", "CycleButton.onOffBuilder(",
                "\"kit/button\"", "\"kit/panel\""}) {
            if (source.contains(vanilla)) {
                found.add(vanilla);
            }
        }
        return found;
    }

    /** Where the statement from {@code at} ends: its first ';' outside any bracket opened after {@code at} (a lambda's body has its own). */
    private static int statementEnd(String source, int at) {
        int depth = 0;
        for (int i = at; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '(' || c == '{') {
                depth++;
            } else if (c == ')' || c == '}') {
                depth--;
            } else if (c == ';' && depth <= 0) {
                return i;
            }
        }
        return source.length();
    }

    @Test
    void eachOldLookIsCaught() {
        assertEquals(List.of("vanilla Button.builder"), offKit("add(Button.builder(label, b -> go()).bounds(0, 0, 20, 20).build());"));
        assertEquals(List.of("new EditBox("), offKit("box = new EditBox(font, 0, 0, 80, 16, label);"));
        assertEquals(List.of("Checkbox.builder("), offKit("Checkbox.builder(label, font).build();"));
        assertEquals(List.of("\"kit/button\""), offKit("graphics.blitSprite(VoidReclaimer.id(\"kit/button\"), x, y, w, h);"));
        assertEquals(List.of("\"kit/panel\""), offKit("graphics.blitSprite(VoidReclaimer.id(\"kit/panel\"), x, y, w, h);"));
        assertTrue(offKit("add(Button.builder(label, b -> go())\n    .bounds(0, 0, 20, 20).build(KitButton::new));").isEmpty());
        assertTrue(offKit("add(new KitButton(Button.builder(label, b -> go()).bounds(0, 0, 20, 20)));").isEmpty());
        assertTrue(offKit("add(Button.builder(label, b -> {\n    go();\n}).bounds(0, 0, 20, 20).build(KitButton::new));").isEmpty());
        assertTrue(offKit("box = new KitTextBox(font, 0, 0, 80, 16, label);").isEmpty());
    }

    @Test
    void everyScreenUsesOnlyKitWidgets() throws IOException {
        Path main = root().resolve("src/main/java/com/voidreclaimer");
        List<String> off = new ArrayList<>();
        for (String area : new String[] {"client", "mixin"}) {
            try (Stream<Path> files = Files.walk(main.resolve(area))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    for (String what : offKit(Files.readString(file))) {
                        off.add(main.relativize(file) + ": " + what);
                    }
                }
            }
        }
        assertEquals(List.of(), off, "build these from KitButton / KitTextBox, kit 3's widgets");
    }
}
