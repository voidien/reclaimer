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
import com.voidreclaimer.hull.CarvePatterns;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.network.CarveBrushPayload;
import com.voidreclaimer.network.CarvePatternPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Plate Carver's wheel, on the shape wheel's key: hold it with the carver in hand, point at how much a click shall cut and release (or
 * click). Each is shown as the pieces it takes out of a block, inside that block's outline; the last two copy a carved block and stamp the copy. The
 * patterns the carver remembers are beside it: a click stamps one from now on, a right-click forgets it. Doesn't pause the game.
 */
public final class CarveWheelScreen extends Screen {
    static final int RADIUS = 70;
    static final int CELL = 34;
    /** A pattern's cell, and from one to the next, in rows of {@link #ACROSS} left of the wheel, beside Copy and Stamp. */
    static final int PATTERN = 28;
    static final int STEP = 30;
    static final int ACROSS = 2;
    /** The middle of the first column, from the wheel's. */
    static final int FIRST = -(RADIUS + CELL / 2 + 6 + PATTERN / 2 + (ACROSS - 1) * STEP);
    /** Over a gap between the patterns: neither one of them nor a brush. */
    static final int GAP = -2;
    private static final CarveBrush[] BRUSHES = CarveBrush.values();

    /** Whether letting go of the key picks and closes; the look at it with no key held ({@code /vrphoto screen carve_wheel}) stays open. */
    private final boolean untilRelease;
    /** The pieces each brush takes, as an item to draw. */
    private final Map<CarveBrush, ItemStack> pictures = new EnumMap<>(CarveBrush.class);
    /** The remembered blocks as items to draw, and what they were made of. */
    private final List<ItemStack> copies = new ArrayList<>();
    private CarvePatterns copied = CarvePatterns.NONE;
    private int hovered = -1;
    private int pattern = -1;
    /** Whether a right-click has forgotten one: letting go of the key then picks nothing. */
    private boolean forgot;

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
            if (!forgot) {
                choose();
            }
            onClose();
        }
    }

    /** The middle of the cell of pattern {@code i} of {@code count}, from the wheel's. */
    static int patternX(int i) {
        return FIRST + i % ACROSS * STEP;
    }

    static int patternY(int i, int count) {
        return i / ACROSS * STEP - (Math.ceilDiv(count, ACROSS) - 1) * STEP / 2;
    }

    /** The one of {@code count} patterns under the mouse, by its way from the wheel's middle; {@link #GAP} between them, -1 beside them all. */
    static int patternAt(double dx, double dy, int count) {
        for (int i = 0; i < count; i++) {
            if (Math.abs(dx - patternX(i)) <= PATTERN / 2.0 && Math.abs(dy - patternY(i, count)) <= PATTERN / 2.0) {
                return i;
            }
        }
        boolean among = count > 0 && dx >= FIRST - STEP / 2.0 && dx <= patternX(ACROSS - 1) + STEP / 2.0 && Math.abs(dy) <= Math.ceilDiv(count, ACROSS) * STEP / 2.0;
        return among ? GAP : -1;
    }

    private void choose() {
        if (pattern >= 0) {
            PacketDistributor.sendToServer(new CarvePatternPayload(pattern, copied.size(), false));
        } else if (hovered >= 0) {
            PacketDistributor.sendToServer(new CarveBrushPayload(BRUSHES[hovered]));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT && pattern != -1) {
            if (pattern >= 0) {
                PacketDistributor.sendToServer(new CarvePatternPayload(pattern, copied.size(), true));
                forgot = true;
            }
            return true;
        }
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
        ItemStack held = mc.player == null ? ItemStack.EMPTY : PlateCarverItem.held(mc.player);
        look(PlateCarverItem.patterns(held));
        pattern = patternAt(mouseX - cx, mouseY - cy, copies.size());
        hovered = pattern == -1 ? ShapeWheelScreen.placeAt(mouseX - cx, mouseY - cy, BRUSHES.length) : -1;
        CarveBrush chosen = PlateCarverItem.brush(held);
        for (int i = 0; i < BRUSHES.length; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / BRUSHES.length;
            int x = cx + (int) Math.round(Math.cos(a) * RADIUS);
            int y = cy + (int) Math.round(Math.sin(a) * RADIUS);
            Kit.thin(graphics, x - CELL / 2, y - CELL / 2, x + CELL / 2, y + CELL / 2, ModuleWheelScreen.cellLook(BRUSHES[i] == chosen, i == hovered),
                    ClientConfig.SCREEN_OPACITY.get());
            if (BRUSHES[i] == CarveBrush.COPY) {
                copyMark(graphics, x, y, i == hovered ? Kit.ACCENT : Kit.TEXT);
            } else if (BRUSHES[i] == CarveBrush.STAMP && copies.isEmpty()) {
                graphics.renderOutline(x - 8, y - 8, 16, 16, Kit.DIM);
            } else {
                draw(graphics, BRUSHES[i] == CarveBrush.STAMP ? copies.get(copied.picked()) : pictures.get(BRUSHES[i]), x, y, 26, true);
            }
        }
        for (int i = 0; i < copies.size(); i++) {
            int x = cx + patternX(i);
            int y = cy + patternY(i, copies.size());
            Kit.thin(graphics, x - PATTERN / 2, y - PATTERN / 2, x + PATTERN / 2, y + PATTERN / 2, ModuleWheelScreen.cellLook(i == copied.picked(), i == pattern),
                    ClientConfig.SCREEN_OPACITY.get());
            draw(graphics, copies.get(i), x, y, 21, false);
        }
        CarveBrush shown = hovered >= 0 ? BRUSHES[hovered] : chosen;
        Component name = pattern >= 0 ? Component.translatable("screen.void_reclaimer.carve_wheel.pattern", pattern + 1, copies.size()) : Component.translatable(shown.nameKey());
        Kit.label(graphics, font, name, cx - font.width(name) / 2, cy - font.lineHeight / 2, hovered >= 0 || pattern >= 0 ? Kit.ACCENT : Kit.TEXT);
        if (pattern >= 0) {
            Component hint = Component.translatable("screen.void_reclaimer.carve_wheel.pattern_hint");
            Kit.label(graphics, font, hint, cx - font.width(hint) / 2, cy + RADIUS + CELL / 2 + 8, Kit.TEXT);
        }
    }

    /** Two sheets, one over the other. */
    private static void copyMark(GuiGraphics graphics, int x, int y, int colour) {
        graphics.renderOutline(x - 7, y - 8, 11, 13, colour);
        graphics.fill(x - 3, y - 4, x + 8, y + 9, colour);
    }

    /** Makes {@link #copies} the blocks the carver remembers now, when they changed. */
    private void look(CarvePatterns patterns) {
        if (patterns == copied) {
            return;
        }
        copied = patterns;
        copies.clear();
        for (CarvePattern each : patterns.patterns()) {
            ItemStack picture = new ItemStack(ModItems.CARVED_BLOCK.get());
            picture.set(ModDataComponents.CARVING.get(), each.carving());
            copies.add(picture);
        }
    }

    /** The pieces of {@code picture}, {@code size} pixels to a block, seen as an item's picture of a block is; {@code framed} in the whole block's edges. */
    private static void draw(GuiGraphics graphics, ItemStack picture, int x, int y, int size, boolean framed) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack poses = graphics.pose();
        poses.pushPose();
        poses.translate(x, y, 100);
        poses.scale(size, -size, size);
        poses.mulPose(Axis.XP.rotationDegrees(30));
        poses.mulPose(Axis.YP.rotationDegrees(225));
        poses.scale(0.625f, 0.625f, 0.625f);
        if (framed) {
            // A hair outside the block, so that a piece at its edge doesn't fight the line.
            LevelRenderer.renderLineBox(poses, graphics.bufferSource().getBuffer(RenderType.lines()), -0.51, -0.51, -0.51, 0.51, 0.51, 0.51, 0.65f, 0.7f, 0.75f, 0.6f);
            graphics.flush();
        }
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
