package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.DomeBuilderItem;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.network.DomeWidthPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Dome Builder's wheel, on the shape wheel's key: hold it with the builder in hand, point at how wide the domes shall be and release (or click).
 * Each width is shown as its ribs, all to one scale; the middle says how many Viewports it takes and how many you have. Doesn't pause the game.
 */
public final class DomeWheelScreen extends Screen {
    private static final int RADIUS = 80;
    private static final int CELL = 40;
    private static final int COUNT = (DomeShape.MOST - DomeShape.LEAST) / 2 + 1;

    /** Whether letting go of the key picks and closes; the look at it with no key held ({@code /vrphoto screen dome_wheel}) stays open. */
    private final boolean untilRelease;
    private int hovered = -1;

    public DomeWheelScreen(boolean untilRelease) {
        super(Component.translatable("screen.void_reclaimer.dome_wheel"));
        this.untilRelease = untilRelease;
    }

    private static int width(int cell) {
        return DomeShape.LEAST + 2 * cell;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.DOME_WHEEL_SCREEN_TICK, started);
    }

    private void tickTimed() {
        Minecraft mc = Minecraft.getInstance();
        if (!untilRelease) {
            return;
        }
        if (mc.player == null || DomeBuilderItem.held(mc.player).isEmpty()) {
            onClose();
            return;
        }
        InputConstants.Key key = ModKeyMappings.SHAPE_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM && !InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
            choose();
            onClose();
        }
    }

    private void choose() {
        if (hovered >= 0) {
            PacketDistributor.sendToServer(new DomeWidthPayload(width(hovered)));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        choose();
        onClose();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.DOME_WHEEL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        int cx = width / 2;
        int cy = height / 2;
        ItemStack held = mc.player == null ? ItemStack.EMPTY : DomeBuilderItem.held(mc.player);
        int chosen = DomeBuilderItem.width(held);
        hovered = ShapeWheelScreen.placeAt(mouseX - cx, mouseY - cy, COUNT);
        for (int i = 0; i < COUNT; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / COUNT;
            int x = cx + (int) Math.round(Math.cos(a) * RADIUS);
            int y = cy + (int) Math.round(Math.sin(a) * RADIUS);
            Kit.thin(graphics, x - CELL / 2, y - CELL / 2, x + CELL / 2, y + CELL / 2, ModuleWheelScreen.cellLook(width(i) == chosen, i == hovered),
                    ClientConfig.SCREEN_OPACITY.get());
            picture(graphics, width(i), x, y - 1, i == hovered ? Kit.ACCENT : Kit.TEXT);
            String number = Integer.toString(width(i));
            Kit.label(graphics, font, Component.literal(number), x - font.width(number) / 2, y + CELL / 2 - font.lineHeight - 1, i == hovered ? Kit.ACCENT : Kit.TEXT);
        }
        int shown = hovered >= 0 ? width(hovered) : chosen;
        int need = DomeShape.of(shown).cells().size();
        Component wide = Component.translatable("screen.void_reclaimer.dome_wheel.width", shown);
        Kit.label(graphics, font, wide, cx - font.width(wide) / 2, cy - font.lineHeight - 1, hovered >= 0 ? Kit.ACCENT : Kit.TEXT);
        Component takes = Component.translatable("screen.void_reclaimer.dome_wheel.takes", need);
        Kit.label(graphics, font, takes, cx - font.width(takes) / 2, cy + 1, Kit.TEXT);
        if (mc.player != null && !mc.player.hasInfiniteMaterials()) {
            Component beside = Component.translatable("screen.void_reclaimer.dome_wheel.have", DomeBuilderItem.count(mc.player));
            Kit.label(graphics, font, beside, cx - font.width(beside) / 2, cy + RADIUS + CELL / 2 + 8, Kit.TEXT);
        }
    }

    /** The ribs of a dome, standing on the ground, seen a little from above. */
    private static void picture(GuiGraphics graphics, int wide, int x, int y, int colour) {
        PoseStack poses = graphics.pose();
        poses.pushPose();
        poses.translate(x, y, 200);
        float scale = 34f / DomeShape.MOST;
        poses.scale(scale, -scale, scale);
        poses.mulPose(Axis.XP.rotationDegrees(25));
        PoseStack.Pose last = poses.last();
        VertexConsumer lines = graphics.bufferSource().getBuffer(RenderType.lines());
        float[] ribs = DomeShape.of(wide).ribs();
        for (int i = 0; i < ribs.length; i += 6) {
            float dx = ribs[i + 3] - ribs[i];
            float dy = ribs[i + 4] - ribs[i + 1];
            float dz = ribs[i + 5] - ribs[i + 2];
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            for (int end = 0; end < 6; end += 3) {
                lines.addVertex(last, ribs[i + end], ribs[i + end + 1], ribs[i + end + 2]).setColor(colour | 0xFF000000).setNormal(last, dx / length, dy / length, dz / length);
            }
        }
        graphics.flush();
        poses.popPose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible; no blur or dimming.
    }
}
