package com.voidreclaimer.client.screen;

import com.voidreclaimer.network.ProbeAimPayload;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A Probe Launcher: its payload, casings and coils, how far they take it, and where it is aimed. */
public class ProbeScreen extends AbstractContainerScreen<ProbeMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 194;
    private static final int PANEL = 0xE0101820;
    private static final int BORDER = 0xFF3A6A80;
    private static final int SLOT = 0xFF1C2A36;
    private static final int TEXT = 0xCFE8FF;
    private static final int ACCENT = 0xB9A2FF;
    private static final int READY = 0x8FE3B0;
    private static final int STATS_X = 50;
    private static final int BOX_WIDTH = 38;
    private static final int BOX_STEP = 40;
    private static final int BOX_X = 8;
    private static final int ROW_HEIGHT = 14;
    private static final int BUTTON_X = 130;
    private static final int BUTTON_WIDTH = 38;
    private static final int LONGEST_NUMBER = 9;
    private static final int STATUS_INSET = 3;
    private static final int AXES = 3;
    private static final int BLIND_Y = 4;
    private static final int STATUS_WIDTH = BUTTON_X - BOX_X - 4;

    private final List<EditBox> boxes = new ArrayList<>();
    private Button aimButton;
    @Nullable
    private ProbeChartView chart;

    public ProbeScreen(ProbeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        List<String> typed = boxes.stream().map(EditBox::getValue).toList();
        boxes.clear();
        BlockPos target = minecraft.level.getBlockEntity(menu.pos()) instanceof ProbeLauncherBlockEntity launcher ? launcher.target() : null;
        int[] aimed = target == null ? null : new int[] {target.getX(), target.getY(), target.getZ()};
        for (int axis = 0; axis < AXES; axis++) {
            EditBox box = new EditBox(font, leftPos + BOX_X + axis * BOX_STEP, topPos + ProbeMenu.AIM_Y, BOX_WIDTH, ROW_HEIGHT,
                    Component.translatable("screen.void_reclaimer.probe.axis." + axis));
            box.setMaxLength(LONGEST_NUMBER);
            box.setFilter(text -> text.matches("-?\\d*"));
            box.setValue(typed.size() == AXES ? typed.get(axis) : aimed == null ? "" : Integer.toString(aimed[axis]));
            boxes.add(addRenderableWidget(box));
        }
        aimButton = addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.probe.aim"), button -> aim())
                .bounds(leftPos + BUTTON_X, topPos + ProbeMenu.AIM_Y, BUTTON_WIDTH, ROW_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.probe.map"), button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProbeMenu.MAP))
                .bounds(leftPos + BUTTON_X, topPos + ProbeMenu.COILS_Y, BUTTON_WIDTH, ROW_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.probe.blind"), button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProbeMenu.TOGGLE_BLIND))
                .bounds(leftPos + BUTTON_X, topPos + BLIND_Y, BUTTON_WIDTH, ROW_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.probe.fire"), button -> fire())
                .bounds(leftPos + BUTTON_X, topPos + ProbeMenu.STATUS_Y, BUTTON_WIDTH, ROW_HEIGHT).build());
    }

    @Nullable
    private BlockPos typed() {
        try {
            return new BlockPos(Integer.parseInt(boxes.get(0).getValue()), Integer.parseInt(boxes.get(1).getValue()), Integer.parseInt(boxes.get(2).getValue()));
        } catch (NumberFormatException notYet) {
            return null;
        }
    }

    /** Installed as {@link ProbeChartPayload#clientHandler}: opens the map over whichever launcher's screen is up. */
    public static void showChart(ProbeChartPayload chart) {
        Minecraft game = Minecraft.getInstance();
        game.execute(() -> {
            if (game.screen instanceof ProbeScreen screen) {
                screen.chart = new ProbeChartView(chart, screen.menu.value(ProbeMenu.RANGE), screen.width, screen.height);
            }
        });
    }

    private void pick(BlockPos spot) {
        chart = null;
        boxes.get(0).setValue(Integer.toString(spot.getX()));
        if (boxes.get(1).getValue().isEmpty()) {
            boxes.get(1).setValue(Integer.toString(spot.getY()));
        }
        boxes.get(2).setValue(Integer.toString(spot.getZ()));
        aim();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (chart == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        BlockPos spot = chart.pick(mouseX, mouseY);
        if (spot != null) {
            pick(spot);
        } else {
            chart = null;
        }
        return true;
    }

    private boolean blind() {
        return menu.value(ProbeMenu.BLIND) != 0;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean typing = !blind();
        boxes.forEach(box -> box.visible = typing);
        aimButton.visible = typing;
    }

    private void aim() {
        BlockPos target = typed();
        if (target != null) {
            PacketDistributor.sendToServer(new ProbeAimPayload(menu.pos(), target));
        }
    }

    /** Aims first, so what the boxes say is what it fires at. */
    private void fire() {
        if (!blind()) {
            aim();
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProbeMenu.FIRE);
    }

    /** While a box is in use, a key is for the box: a number must not move the hotbar, nor E close the screen. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (chart != null) {
            chart = null;
            return true;
        }
        if (key != GLFW.GLFW_KEY_ESCAPE && getFocused() instanceof EditBox box && box.isFocused()) {
            return box.keyPressed(key, scan, modifiers) || box.canConsumeInput();
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (chart != null) {
            chart.render(graphics, font, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, BORDER);
        for (Slot slot : menu.slots) {
            graphics.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, ACCENT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.stats", menu.value(ProbeMenu.RANGE), menu.value(ProbeMenu.SPEED), menu.value(ProbeMenu.ENERGY_PERCENT)),
                STATS_X, ProbeMenu.PAYLOAD_Y + 4, TEXT, false);
        if (blind()) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.heading", menu.value(ProbeMenu.COMPASS), menu.value(ProbeMenu.ELEVATION)),
                    BOX_X, ProbeMenu.AIM_Y + STATUS_INSET, TEXT, false);
        }
        int status = menu.value(ProbeMenu.STATUS);
        Component line = status == 0 ? Component.translatable("screen.void_reclaimer.probe.ready", menu.value(ProbeMenu.FLIGHT_SECONDS))
                : Component.translatable("screen.void_reclaimer.probe." + ProbeLauncherBlockEntity.WHY_NOT.get(status - 1));
        graphics.drawWordWrap(font, line, BOX_X, ProbeMenu.STATUS_Y + STATUS_INSET, STATUS_WIDTH, status == 0 ? READY : TEXT);
    }
}
