package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.space.GravityAt;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The gravity overlay ({@code /vrclient gravity}, row {@code n1207a-gravity-readout}; debug only, read only): at the top right, the total
 * pull on the body ({@link GravityAt#on}, as this client knows it) as an arrow seen from the camera with its value, each source with its
 * own value, and a graph of the total over the last ten seconds ({@link GravityGraph}). Off until asked; it stays on across worlds until
 * {@code /vrclient gravity off}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GravityOverlay {
    public static final ResourceLocation ID = VoidReclaimer.id("gravity_overlay");
    private static final GravityGraph GRAPH = new GravityGraph();
    private static boolean on;
    private static GravityAt.Reading last = GravityAt.Reading.NONE;
    /** The panel's width and the arrow's dial's radius, GUI pixels. */
    private static final int WIDTH = GravityGraph.TICKS + 8;
    private static final int DIAL = 18;
    private static final int GRAPH_HEIGHT = 32;
    private static final int TEXT = 0xFFE0E0E0;
    private static final int DIM = 0xFFA0A0A0;
    private static final int ARROW = 0xFF60D0FF;
    private static final int BACK = 0x90000000;

    static {
        ClientResets.register("gravity overlay graph", GRAPH::size, () -> {
            GRAPH.clear();
            last = GravityAt.Reading.NONE;
        });
    }

    private GravityOverlay() {}

    /** {@code /vrclient gravity [on|off]}: with no word, turns it the other way. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("gravity").executes(c -> set(c.getSource(), !on))
                .then(Commands.literal("on").executes(c -> set(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> set(c.getSource(), false)));
    }

    private static int set(CommandSourceStack source, boolean value) {
        on = value;
        GRAPH.clear();
        source.sendSuccess(() -> Component.literal("Gravity overlay " + (value ? "on" : "off")), false);
        return 1;
    }

    /** Whether it shows. */
    public static boolean on() {
        return on;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        Minecraft mc = Minecraft.getInstance();
        if (on && mc.player != null && !mc.isPaused()) {
            last = GravityAt.on(mc.player);
            GRAPH.add(last.share());
        }
        FrameCost.end(FrameCost.GRAVITY_OVERLAY_TICK, started);
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.player == null || mc.options.hideGui) {
            return;
        }
        Font font = mc.font;
        GravityAt.Reading reading = last;
        int lines = 2 + Math.max(1, reading.sources().size());
        int height = 4 + Math.max(2 * DIAL, lines * 10) + 4 + GRAPH_HEIGHT + 4;
        int x = graphics.guiWidth() - WIDTH - 4;
        int y = 4;
        graphics.fill(x, y, x + WIDTH, y + height, BACK);
        // The dial: the pull seen from the camera, its tip a square; a ring round the tip when it points away from the camera.
        int cx = x + 4 + DIAL;
        int cy = y + 4 + DIAL;
        outline(graphics, cx - DIAL, cy - DIAL, cx + DIAL, cy + DIAL, DIM);
        Vec3 total = reading.total();
        double length = total.length();
        if (length > 1.0E-9) {
            Camera camera = mc.gameRenderer.getMainCamera();
            double[] screen = GravityGraph.onScreen(total.scale(1.0 / length), camera.getLeftVector(), camera.getUpVector(), camera.getLookVector());
            int tx = cx + (int) Math.round(screen[0] * (DIAL - 2));
            int ty = cy + (int) Math.round(screen[1] * (DIAL - 2));
            line(graphics, cx, cy, tx, ty, ARROW);
            graphics.fill(tx - 1, ty - 1, tx + 2, ty + 2, ARROW);
            if (screen[2] > 0.0) {
                outline(graphics, tx - 3, ty - 3, tx + 4, ty + 4, ARROW);
            }
        }
        int tx = cx + DIAL + 6;
        int ty = y + 4;
        graphics.drawString(font, String.format(Locale.ROOT, "GRAVITY %.2f g", reading.share()), tx, ty, TEXT);
        graphics.drawString(font, String.format(Locale.ROOT, "x %.2f  y %.2f  z %.2f", total.x / g(), total.y / g(), total.z / g()), tx, ty + 10, DIM);
        int row = ty + 20;
        if (reading.sources().isEmpty()) {
            graphics.drawString(font, "no source", tx, row, DIM);
        }
        for (GravityAt.Source source : reading.sources()) {
            String from = source.from().isEmpty() ? "" : " " + source.from().substring(0, Math.min(8, source.from().length()));
            graphics.drawString(font, String.format(Locale.ROOT, "%s %.2f g%s", source.kind(), source.share(), from), tx, row, TEXT);
            row += 10;
        }
        // The graph: one column a tick, oldest at the left, its top the highest kept or one g.
        int gy = y + height - 4 - GRAPH_HEIGHT;
        int gx = x + 4;
        outline(graphics, gx - 1, gy - 1, gx + GravityGraph.TICKS + 1, gy + GRAPH_HEIGHT + 1, DIM);
        double top = GRAPH.top(1.0);
        for (int i = 0; i < GRAPH.size(); i++) {
            int bar = (int) Math.round(GRAPH.get(i) / top * GRAPH_HEIGHT);
            if (bar > 0) {
                graphics.fill(gx + i, gy + GRAPH_HEIGHT - bar, gx + i + 1, gy + GRAPH_HEIGHT, ARROW);
            }
        }
        graphics.drawString(font, String.format(Locale.ROOT, "%.2f g", top), gx + 2, gy + 1, DIM);
    }

    private static double g() {
        return com.voidreclaimer.space.GravityField.NORMAL;
    }

    private static void outline(GuiGraphics graphics, int x1, int y1, int x2, int y2, int colour) {
        graphics.fill(x1, y1, x2, y1 + 1, colour);
        graphics.fill(x1, y2 - 1, x2, y2, colour);
        graphics.fill(x1, y1, x1 + 1, y2, colour);
        graphics.fill(x2 - 1, y1, x2, y2, colour);
    }

    private static void line(GuiGraphics graphics, int x1, int y1, int x2, int y2, int colour) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= steps; i++) {
            int px = x1 + (steps == 0 ? 0 : Math.round((x2 - x1) * (float) i / steps));
            int py = y1 + (steps == 0 ? 0 : Math.round((y2 - y1) * (float) i / steps));
            graphics.fill(px, py, px + 1, py + 1, colour);
        }
    }
}
