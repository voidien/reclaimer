package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.mojang.blaze3d.platform.InputConstants;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.BodyActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Radial module wheel: hold the wheel key, point the mouse at a tool slot, release to make it the active tool (or
 * click). Doesn't pause the game.
 */
public final class ModuleWheelScreen extends Screen {
    private static final int RADIUS = 52;
    private static final int DEAD_ZONE = 14;

    private int hovered = -1;

    public ModuleWheelScreen() {
        super(Component.translatable("screen.void_reclaimer.module_wheel"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static int slots(LocalPlayer player) {
        return Bodies.view(player).toolMounts().size();
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.MODULE_WHEEL_SCREEN_TICK, started);
    }

    private void tickTimed() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || slots(player) == 0) {
            onClose();
            return;
        }
        InputConstants.Key key = ModKeyMappings.MODULE_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM
                && !InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key.getValue())) {
            select();
        }
    }

    private void select() {
        if (hovered >= 0) {
            PacketDistributor.sendToServer(BodyActionPayload.selectTool(hovered));
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        select();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.MODULE_WHEEL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        BodyView view = Bodies.view(player);
        java.util.List<BodyData.Mount> tools = view.toolMounts();
        int count = tools.size();
        int cx = width / 2;
        int cy = height / 2;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        hovered = -1;
        if (count > 0 && dx * dx + dy * dy > DEAD_ZONE * DEAD_ZONE) {
            double angle = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / count;
            hovered = Math.floorMod((int) Math.floor(angle / (Mth.TWO_PI / count)), count);
        }
        // Over the world, so the words sit on the kit's plates.
        Kit.label(graphics, font, title, cx - font.width(title) / 2, cy - RADIUS - 30, Kit.ACCENT);
        for (int i = 0; i < count; i++) {
            double a = -Math.PI / 2 + i * Mth.TWO_PI / count;
            int ix = cx + (int) Math.round(Math.cos(a) * RADIUS);
            int iy = cy + (int) Math.round(Math.sin(a) * RADIUS);
            boolean active = i == view.data().activeTool();
            // A kit 3 cell (the UI redo's small screens): the thin look a button has, the active tool chosen (cyan), the one under the
            // mouse lit, as see-through as the screens' opacity says.
            Kit.thin(graphics, ix - 14, iy - 14, ix + 14, iy + 14, cellLook(active, i == hovered), ClientConfig.SCREEN_OPACITY.get());
            ItemStack tool = view.data().module(tools.get(i));
            if (!tool.isEmpty()) {
                graphics.renderItem(tool, ix - 8, iy - 8);
            }
            if (i == hovered) {
                Component name = tool.isEmpty() ? Component.translatable("body.void_reclaimer.empty_mount", BodyPanel.socketName(tools.get(i).socket())) : tool.getHoverName();
                Kit.label(graphics, font, name, cx - font.width(name) / 2, cy + RADIUS + 22, Kit.TEXT);
            }
        }
        graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
    }

    /** A cell's look: the active tool chosen, the one under the mouse lit, the rest at rest. */
    static ThinLook cellLook(boolean active, boolean hovered) {
        return ThinLook.of(true, active, hovered);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible; no blur or dimming.
    }
}
