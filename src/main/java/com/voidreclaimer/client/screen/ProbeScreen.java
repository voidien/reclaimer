package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.ProbeAimPayload;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.registry.ModTags;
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
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A Probe Launcher: its payload, casings and coils, how far they take it, and where it is aimed. On the UI redo's machine standard (plan
 * step 4, row n1202k-ui-machine-standard): a status strip on top (✓ ready and the flight's length, or ■ and why it can't fire; the drive's
 * power), INPUT at the left with each empty slot showing what it takes ({@link SlotGhost}), Map, Aim and Fire beside it, the stats and the
 * aim under them, the inventory below.
 */
public class ProbeScreen extends AbstractContainerScreen<ProbeMenu> implements Kit.Framed {
    /** 6 px wider than a chest's panel, so the X and Z boxes show a coordinate at the world border whole (L146). */
    static final int WIDTH = 182;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it. */
    static final int HEIGHT = ProbeMenu.HOTBAR_Y + 22;
    static final int TITLE_Y = 5;
    /** The status strip under the title: ✓ and how long the flight takes, or ■ and why it can't fire; the drive's power. */
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    /** INPUT, at the left: the payload and the casing, the coils under them (the menu's slots). */
    static final int INPUT_LEFT = 4;
    static final int INPUT_RIGHT = ProbeMenu.SLOT_X + ProbeMenu.COIL_COLUMNS * ProbeMenu.STEP + 3;
    static final int INPUT_BOTTOM = ProbeMenu.COILS_Y + ProbeMenu.COIL_ROWS * ProbeMenu.STEP + 3;
    /** The button column right of INPUT: Map, Aim and Fire. */
    static final int BUTTONS_LEFT = INPUT_RIGHT + 3;
    static final int RIGHT = WIDTH - 4;
    /** The aim pane under them both: the stats, then the X, Y and Z boxes under their labels. */
    static final int AIM_TOP = INPUT_BOTTOM + 3;
    static final int AIM_BOTTOM = ProbeMenu.INVENTORY_Y - 6;
    static final int STATS_X = 8;
    static final int STATS_Y = AIM_TOP + 3;
    /** The stats' two lines, from {@link #STATS_X} to the panel's inner edge. */
    static final int STATS_ROOM = WIDTH - 8 - STATS_X;
    private static final int STATS_STEP = 10;
    /**
     * The X and Z boxes' width: a box draws its text 4 px in from each side, so this shows nine characters whole, "-29999999", the world
     * border; at 59 px it showed eight, and a coordinate past 9,999,999 either way lost its sign.
     */
    static final int WIDE_BOX = 62;
    /** The Y box's width: five characters, "-2032", deep space's floor. */
    static final int NARROW_BOX = 38;
    private static final int BOX_GAP = 2;
    static final int BOX_X = 8;
    private static final int ROW_HEIGHT = 14;
    static final int BUTTON_WIDTH = 38;
    /** The column's buttons, in its middle. */
    static final int BUTTON_X = (BUTTONS_LEFT + RIGHT - BUTTON_WIDTH) / 2;
    /** Blind, a switch of how it aims rather than an order, stands in the title row at the right. */
    static final int BLIND_X = WIDTH - 8 - BUTTON_WIDTH;
    static final int BLIND_Y = 2;
    static final int BLIND_HEIGHT = 12;
    private static final int LONGEST_NUMBER = 9;
    private static final int STATUS_INSET = 3;
    private static final int AXES = 3;
    /** Each box's label, the axis and the way it counts up, just above it. */
    static final int LABEL_Y = ProbeMenu.AIM_Y - 10;
    static final String AXIS = "screen.void_reclaimer.probe.axis.";
    static final String RANGE = "screen.void_reclaimer.probe.range";
    static final String DRIVE = "screen.void_reclaimer.probe.drive";

    /** Map beside the payload; Aim beside the coils' first row, so the three boxes have the whole row; Fire beside their second. */
    static final int MAP_Y = ProbeMenu.PAYLOAD_Y;
    static final int AIM_BUTTON_Y = ProbeMenu.COILS_Y;
    static final int FIRE_Y = ProbeMenu.COILS_Y + ProbeMenu.STEP;

    /** What the strip says, and whether it had to cut it, as last drawn: the whole of it shows under the mouse. */
    private Component stripWord = Component.empty();
    private boolean stripCut;

    private final List<EditBox> boxes = new ArrayList<>();
    private Button aimButton;
    @Nullable
    private ProbeChartView chart;
    /** A made-up aim to show in the boxes in place of the launcher's own (the picture of {@code /vrphoto screen}), or null for the real screen. */
    @Nullable
    private BlockPos shownAim;
    /** A made-up answer to the Map button, opened with the screen and then let go, or null. */
    @Nullable
    private ProbeChartPayload shownChart;

    public ProbeScreen(ProbeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** The slot group a menu slot belongs to, for the ghost of what it takes: 0 the payload, 1 the casing, 2 a coil, -1 none (the inventory). */
    static int group(int index) {
        if (index == ProbeMenu.PAYLOAD_SLOT) {
            return 0;
        }
        if (index == ProbeMenu.CASING_SLOT) {
            return 1;
        }
        return index >= ProbeMenu.COILS_START && index < ProbeMenu.COILS_START + ProbeLauncherBlockEntity.COIL_SLOTS ? 2 : -1;
    }

    /** The tag of what slot {@code index} takes, from the tags its block entity already checks; null for the inventory's. */
    @Nullable
    private static TagKey<Item> accepts(int index) {
        return switch (group(index)) {
            case 0 -> ModTags.PROBE_PAYLOADS;
            case 1 -> ModTags.PROBE_CASINGS;
            case 2 -> ModTags.LAUNCHER_COILS;
            default -> null;
        };
    }

    /**
     * The screen over a launcher that stands in no world, as {@code /vrphoto screen probe} shows it (i072): the boxes hold {@code aimed}, and
     * the map is open at once when {@code chart} is given, as the server's answer to the Map button would open it. The buttons still send their
     * orders, for a launcher that does not exist; the server turns them down.
     */
    public static ProbeScreen picture(ProbeMenu menu, Inventory inventory, Component title, BlockPos aimed, @Nullable ProbeChartPayload chart) {
        ProbeScreen screen = new ProbeScreen(menu, inventory, title);
        screen.shownAim = aimed;
        screen.shownChart = chart;
        return screen;
    }

    @Override
    protected void init() {
        super.init();
        List<String> typed = boxes.stream().map(EditBox::getValue).toList();
        boxes.clear();
        BlockPos target = shownAim != null ? shownAim
                : minecraft.level.getBlockEntity(menu.pos()) instanceof ProbeLauncherBlockEntity launcher ? launcher.target() : null;
        int[] aimed = target == null ? null : new int[] {target.getX(), target.getY(), target.getZ()};
        for (int axis = 0; axis < AXES; axis++) {
            EditBox box = new KitTextBox(font, leftPos + boxX(axis), topPos + ProbeMenu.AIM_Y, boxWidth(axis), ROW_HEIGHT,
                    Component.translatable(AXIS + axis));
            box.setMaxLength(LONGEST_NUMBER);
            box.setFilter(text -> text.matches("-?\\d*"));
            box.setValue(typed.size() == AXES ? typed.get(axis) : aimed == null ? "" : Integer.toString(aimed[axis]));
            boxes.add(addRenderableWidget(box));
        }
        addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.probe.map"), button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProbeMenu.MAP), leftPos + BUTTON_X, topPos + MAP_Y, BUTTON_WIDTH, ROW_HEIGHT));
        aimButton = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.probe.aim"), button -> aim(), leftPos + BUTTON_X, topPos + AIM_BUTTON_Y, BUTTON_WIDTH, ROW_HEIGHT));
        addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.probe.fire"), button -> fire(), leftPos + BUTTON_X, topPos + FIRE_Y, BUTTON_WIDTH, ROW_HEIGHT));
        addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.probe.blind"), button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProbeMenu.TOGGLE_BLIND), leftPos + BLIND_X, topPos + BLIND_Y, BUTTON_WIDTH, BLIND_HEIGHT));
        if (shownChart != null) {
            chart = new ProbeChartView(shownChart, menu.value(ProbeMenu.RANGE), width, height);
            shownChart = null;
        }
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

    /** The box for {@code axis} (0 X, 1 Y, 2 Z): X and Z wide, Y narrow, side by side from {@link #BOX_X} to the panel's inner edge. */
    static int boxWidth(int axis) {
        return axis == 1 ? NARROW_BOX : WIDE_BOX;
    }

    static int boxX(int axis) {
        int x = BOX_X;
        for (int before = 0; before < axis; before++) {
            x += boxWidth(before) + BOX_GAP;
        }
        return x;
    }

    private boolean blind() {
        return menu.value(ProbeMenu.BLIND) != 0;
    }

    @Override
    protected void containerTick() {
        long started = FrameCost.start();
        containerTickTimed();
        FrameCost.end(FrameCost.PROBE_SCREEN_TICK, started);
    }

    private void containerTickTimed() {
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
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.PROBE_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (chart != null) {
            chart.render(graphics, font, mouseX, mouseY);
            return;
        }
        renderTooltip(graphics, mouseX, mouseY);
        TagKey<Item> accepts = hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty() ? null : accepts(hoveredSlot.index);
        ItemStack ghost = accepts == null ? ItemStack.EMPTY : SlotGhost.now(accepts);
        if (!ghost.isEmpty()) {
            // An empty slot says what it takes: the item whose turn it is, and that it is only a ghost.
            graphics.renderComponentTooltip(font, List.of(ghost.getHoverName(), Component.translatable("screen.void_reclaimer.slot.ghost").withColor(Kit.DIM)),
                    mouseX, mouseY);
        } else if (stripCut && mouseX >= leftPos + 6 && mouseX < leftPos + WIDTH - 6 && mouseY >= topPos + STRIP_Y && mouseY < topPos + STRIP_Y + StatusStrip.HEIGHT) {
            graphics.renderTooltip(font, stripWord, mouseX, mouseY);
        }
    }

    private int margin() {
        return Kit.thinMargin(imageWidth, imageHeight, width, height);
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // The machine standard (the UI redo, plan step 4): Kit 3's see-through panel, INPUT and the button column side by side, the aim
        // pane under them, the inventory below.
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.pane(graphics, leftPos + INPUT_LEFT, topPos + PANES_TOP, leftPos + INPUT_RIGHT, topPos + INPUT_BOTTOM);
        Kit.pane(graphics, leftPos + BUTTONS_LEFT, topPos + PANES_TOP, leftPos + RIGHT, topPos + INPUT_BOTTOM);
        Kit.pane(graphics, leftPos + INPUT_LEFT, topPos + AIM_TOP, leftPos + RIGHT, topPos + AIM_BOTTOM);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            TagKey<Item> accepts = slot.hasItem() ? null : accepts(slot.index);
            if (accepts != null) {
                SlotGhost.draw(graphics, leftPos + slot.x, topPos + slot.y, SlotGhost.now(accepts));
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, TITLE_Y, Kit.ACCENT, false);
        int status = menu.value(ProbeMenu.STATUS);
        stripWord = status == 0 ? Component.translatable("screen.void_reclaimer.probe.ready", menu.value(ProbeMenu.FLIGHT_SECONDS))
                : Component.translatable("screen.void_reclaimer.probe." + ProbeLauncherBlockEntity.WHY_NOT.get(status - 1));
        stripCut = StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, status == 0 ? StatusStrip.RUNNING : StatusStrip.STOPPED, stripWord,
                menu.value(ProbeMenu.ENERGY_PERCENT), 100);
        graphics.drawString(font, Component.translatable(RANGE, menu.value(ProbeMenu.RANGE)), STATS_X, STATS_Y, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(DRIVE, menu.value(ProbeMenu.SPEED), menu.value(ProbeMenu.ENERGY_PERCENT)),
                STATS_X, STATS_Y + STATS_STEP, Kit.TEXT, false);
        if (blind()) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.heading", menu.value(ProbeMenu.COMPASS), menu.value(ProbeMenu.ELEVATION)),
                    BOX_X, ProbeMenu.AIM_Y + STATUS_INSET, Kit.TEXT, false);
        } else {
            for (int axis = 0; axis < AXES; axis++) {
                graphics.drawString(font, Component.translatable(AXIS + axis), boxX(axis), LABEL_Y, Kit.DIM, false);
            }
        }
    }
}
