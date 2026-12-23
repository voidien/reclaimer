package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.CarveBrush;
import com.voidreclaimer.hull.CarvePattern;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.network.CarveBrushPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Plate Carver's wheel, on the shape wheel's key: hold it with the carver in hand, point at how much a click shall cut and release (or
 * click). Each is shown as the pieces it takes out of a block; the last two copy a carved block and stamp the copy. Doesn't pause the game.
 */
public final class CarveWheelScreen extends Screen {
    static final int RADIUS = 70;
    static final int CELL = 34;
    private static final CarveBrush[] BRUSHES = CarveBrush.values();

    /** Whether letting go of the key picks and closes; the look at it with no key held ({@code /vrphoto screen carve_wheel}) stays open. */
    private final boolean untilRelease;
    /** The pieces each brush takes, as an item to draw. */
    private final Map<CarveBrush, ItemStack> pictures = new EnumMap<>(CarveBrush.class);
    /** The remembered block {@link #pictures} shows for the stamp. */
    private CarvePattern copied;
    private int hovered = -1;

    public CarveWheelScreen(boolean untilRelease) {
        super(Component.translatable("screen.void_reclaimer.carve_wheel"));
        this.untilRelease = untilRelease;
        var plate = ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get().defaultBlockState();
        Carving grid = Carving.empty(Direction.Axis.Y);
        // Round the piece at the top, nearest the eye.
        int nearest = grid.index(Carving.WIDE - 1, Carving.DEEP - 1, 0);
        for (CarveBrush brush : BRUSHES) {
            if (brush == CarveBrush.COPY || brush == CarveBrush.STAMP) {
                continue;
            }
            ItemStack picture = new ItemStack(ModItems.CARVED_BLOCK.get());
            picture.set(ModDataComponents.CARVING.get(), grid.with(brush.round(grid, nearest, brush == CarveBrush.LAYER ? Direction.Axis.Y : Direction.Axis.Z, Direction.Axis.X)::get, plate));
            pictures.put(brush, picture);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.CARVE_WHEEL_SCREEN_TICK, started);
    }

    private void tickTimed() {
        if (!untilRelease) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || PlateCarverItem.held(mc.player).isEmpty()) {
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
            PacketDistributor.sendToServer(new CarveBrushPayload(BRUSHES[hovered]));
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
        FrameCost.end(FrameCost.CARVE_WHEEL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        int cx = width / 2;
        int cy = height / 2;
        hovered = ShapeWheelScreen.placeAt(mouseX - cx, mouseY - cy, BRUSHES.length);
        ItemStack held = mc.player == null ? ItemStack.EMPTY : PlateCarverItem.held(mc.player);
        CarveBrush chosen = PlateCarverItem.brush(held);
        for (int i = 0; i < BRUSHES.length; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / BRUSHES.length;
            int x = cx + (int) Math.round(Math.cos(a) * RADIUS);
            int y = cy + (int) Math.round(Math.sin(a) * RADIUS);
            Kit.thin(graphics, x - CELL / 2, y - CELL / 2, x + CELL / 2, y + CELL / 2, ModuleWheelScreen.cellLook(BRUSHES[i] == chosen, i == hovered),
                    ClientConfig.SCREEN_OPACITY.get());
            if (BRUSHES[i] == CarveBrush.COPY) {
                copyMark(graphics, x, y, i == hovered ? Kit.ACCENT : Kit.TEXT);
            } else if (BRUSHES[i] == CarveBrush.STAMP && copied(held).isEmpty()) {
                graphics.renderOutline(x - 8, y - 8, 16, 16, Kit.DIM);
            } else {
                draw(graphics, BRUSHES[i] == CarveBrush.STAMP ? copied(held) : pictures.get(BRUSHES[i]), x, y, 26);
            }
        }
        CarveBrush shown = hovered >= 0 ? BRUSHES[hovered] : chosen;
        Component name = Component.translatable(shown.nameKey());
        Kit.label(graphics, font, name, cx - font.width(name) / 2, cy - font.lineHeight / 2, hovered >= 0 ? Kit.ACCENT : Kit.TEXT);
    }

    /** Two sheets, one over the other. */
    private static void copyMark(GuiGraphics graphics, int x, int y, int colour) {
        graphics.renderOutline(x - 7, y - 8, 11, 13, colour);
        graphics.fill(x - 3, y - 4, x + 8, y + 9, colour);
    }

    /** The block the carver remembers, turned as it stood to the player who copied it; no item for none. */
    private ItemStack copied(ItemStack carver) {
        CarvePattern pattern = carver.get(ModDataComponents.CARVE_PATTERN.get());
        if (pattern == null) {
            return ItemStack.EMPTY;
        }
        if (pattern != copied) {
            copied = pattern;
            ItemStack picture = new ItemStack(ModItems.CARVED_BLOCK.get());
            picture.set(ModDataComponents.CARVING.get(), pattern.carving());
            pictures.put(CarveBrush.STAMP, picture);
        }
        return pictures.get(CarveBrush.STAMP);
    }

    /** The pieces of {@code picture}, {@code size} pixels to a block, seen as an item's picture of a block is. */
    private static void draw(GuiGraphics graphics, ItemStack picture, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack poses = graphics.pose();
        poses.pushPose();
        poses.translate(x, y, 100);
        poses.scale(size, -size, size);
        poses.mulPose(Axis.XP.rotationDegrees(30));
        poses.mulPose(Axis.YP.rotationDegrees(225));
        poses.scale(0.625f, 0.625f, 0.625f);
        Lighting.setupFor3DItems();
        mc.getItemRenderer().renderStatic(picture, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poses, graphics.bufferSource(), mc.level, 0);
        graphics.flush();
        poses.popPose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible; no blur or dimming.
    }
}
