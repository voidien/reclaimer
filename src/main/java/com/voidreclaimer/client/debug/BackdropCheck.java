package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient backdrop space|sky|sun|off}: a stand-in scene drawn behind our screens in place of the world, to see how a
 * see-through screen reads over the darkest and the brightest things it can stand over (the UI redo, docs/design/ui.md,
 * "Redo (2026-12)", step 2), without flying to Earth or toward a sun. Read only: it draws and changes nothing in the game. Off
 * when the game starts, and kept across worlds until turned off, as F6's outlines are.
 */
public final class BackdropCheck {
    /** The stand-ins by name, each a top and a bottom colour drawn as a gradient: space, Earth's day sky, and looking into a sun. */
    public static final Map<String, int[]> SCENES = scenes();
    /** The scene drawn now, or null for none. */
    private static String scene;

    private BackdropCheck() {}

    private static Map<String, int[]> scenes() {
        Map<String, int[]> scenes = new LinkedHashMap<>();
        scenes.put("space", new int[] {0xFF000000, 0xFF06080E});
        scenes.put("sky", new int[] {0xFF78A7FF, 0xFFC4DBFF});
        scenes.put("sun", new int[] {0xFFFFFFFF, 0xFFFFF1C4});
        return Map.copyOf(scenes);
    }

    /** Draws the chosen stand-in over the whole screen, or nothing when none is chosen. */
    public static void draw(GuiGraphics graphics, int width, int height) {
        String now = scene;
        if (now == null) {
            return;
        }
        int[] colours = SCENES.get(now);
        graphics.fillGradient(0, 0, width, height, colours[0], colours[1]);
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("backdrop");
        root.then(Commands.literal("off").executes(c -> {
            scene = null;
            c.getSource().sendSuccess(() -> Component.literal("Backdrop check off: the world shows behind our screens again."), false);
            return 1;
        }));
        for (String name : new String[] {"space", "sky", "sun"}) {
            root.then(Commands.literal(name).executes(c -> {
                scene = name;
                c.getSource().sendSuccess(() -> Component.literal("Backdrop check: our screens now stand over a stand-in " + name
                        + " (/vrclient backdrop off to stop)."), false);
                return 1;
            }));
        }
        return root;
    }
}
