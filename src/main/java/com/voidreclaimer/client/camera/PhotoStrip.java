package com.voidreclaimer.client.camera;

import com.mojang.blaze3d.platform.InputConstants;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.client.screen.ScreenOpacity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Photo mode's key strip (the UI redo's small screens, the 12-02 audit's "Photo mode overlays": "a one-line key strip in the panel style
 * for 3 s on entering"): photo mode's controls along the bottom of the screen in a kit 3 pane, each key's name in white and what it does
 * dim, for {@link #TICKS} ticks after the photo mode key opens it. A script's entry ({@code /vrphoto}, {@code quick.sh photo}) shows none,
 * so no scripted shot has it. Its keys are named from their GLFW keys at run time, in the player's language; the strip wraps onto more
 * lines where one does not fit ({@link #wrap}).
 */
final class PhotoStrip {
    /** How long the strip shows: three seconds. */
    static final int TICKS = 60;
    /** The room between two entries, and the pane's inside margin. */
    static final int GAP = 10;
    private static final int PAD = 4;
    private static final int LINE = 10;
    /** How far the pane stands off the screen's bottom edge. */
    private static final int BOTTOM = 8;
    static final String KEY = "screen.void_reclaimer.photo_mode.strip.";

    private PhotoStrip() {}

    /** One control: its key or keys, and what it does. */
    record Entry(Component keys, Component does) {}

    private static Component key(int glfw) {
        return InputConstants.Type.KEYSYM.getOrCreate(glfw).getDisplayName();
    }

    private static Component keys(int... glfw) {
        List<String> names = new ArrayList<>();
        for (int k : glfw) {
            names.add(key(k).getString());
        }
        return Component.literal(String.join(" ", names));
    }

    /** The controls, in the order the screen's comment lists them: look, move, up and down, zoom, roll, photo, leave. */
    static List<Entry> entries() {
        return List.of(
                new Entry(Component.translatable(KEY + "drag"), Component.translatable(KEY + "look")),
                new Entry(keys(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D), Component.translatable(KEY + "move")),
                new Entry(keys(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_LEFT_SHIFT), Component.translatable(KEY + "up_down")),
                new Entry(Component.translatable(KEY + "scroll"), Component.translatable(KEY + "zoom")),
                new Entry(keys(GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_E), Component.translatable(KEY + "roll")),
                new Entry(key(GLFW.GLFW_KEY_ENTER), Component.translatable(KEY + "photo")),
                new Entry(ModKeyMappings.PHOTO_MODE.getTranslatedKeyMessage(), Component.translatable(KEY + "leave")));
    }

    /**
     * The entries of each line, by index: as many as fit {@code room} px each, {@link #GAP} between them; an entry wider than the room
     * alone gets a line of its own. Pure, so {@code PhotoStripTest} checks it at any width.
     */
    static List<List<Integer>> wrap(int[] widths, int room) {
        List<List<Integer>> lines = new ArrayList<>();
        List<Integer> line = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < widths.length; i++) {
            int need = line.isEmpty() ? widths[i] : used + GAP + widths[i];
            if (!line.isEmpty() && need > room) {
                lines.add(line);
                line = new ArrayList<>();
                need = widths[i];
            }
            line.add(i);
            used = need;
        }
        if (!line.isEmpty()) {
            lines.add(line);
        }
        return lines;
    }

    /** Draws the strip centred at the bottom of a {@code width} x {@code height} screen. */
    static void draw(GuiGraphics graphics, Font font, int width, int height) {
        List<Entry> entries = entries();
        int[] widths = new int[entries.size()];
        List<Component> texts = new ArrayList<>();
        for (int i = 0; i < widths.length; i++) {
            Entry entry = entries.get(i);
            Component keys = entry.keys().copy().append(": ");
            texts.add(keys);
            widths[i] = font.width(keys) + font.width(entry.does());
        }
        List<List<Integer>> lines = wrap(widths, width - 2 * (GAP + PAD));
        int widest = 0;
        for (List<Integer> line : lines) {
            widest = Math.max(widest, lineWidth(line, widths));
        }
        int y1 = height - BOTTOM;
        int y0 = y1 - lines.size() * LINE - 2 * PAD + 2;
        int x0 = (width - widest) / 2 - PAD;
        graphics.fill(x0, y0, x0 + widest + 2 * PAD, y1, ScreenOpacity.of(Kit.HUD_GROUND, ClientConfig.SCREEN_OPACITY.get()));
        graphics.renderOutline(x0, y0, widest + 2 * PAD, y1 - y0, Kit.ANDESITE);
        int y = y0 + PAD;
        for (List<Integer> line : lines) {
            int x = (width - lineWidth(line, widths)) / 2;
            for (int i : line) {
                x = graphics.drawString(font, texts.get(i), x, y, Kit.TEXT, false);
                graphics.drawString(font, entries.get(i).does(), x, y, Kit.DIM, false);
                x += font.width(entries.get(i).does()) + GAP;
            }
            y += LINE;
        }
    }

    private static int lineWidth(List<Integer> line, int[] widths) {
        int total = (line.size() - 1) * GAP;
        for (int i : line) {
            total += widths[i];
        }
        return total;
    }
}
