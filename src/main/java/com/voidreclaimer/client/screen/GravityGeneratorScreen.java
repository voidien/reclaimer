package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.render.GravityPreviewRenderer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import com.voidreclaimer.station.GravityGeneratorSettings;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * A Gravity Generator's settings (the owner's answer of 2026-11-10): which way it pulls, its shape, a sphere's radius or a box's three
 * sides, and its strength, each on a row with a button or a pair of steppers; under them, what it uses and whether it runs, and a button that
 * shows the field in the world as phantom blocks ({@link GravityPreviewRenderer}). The numbers are the menu's
 * ({@link GravityGeneratorSettings}), so a screen opened from afar shows them too; the field button needs the client's own copy of
 * the block, so it shows only at the block. On the machine standard (the UI redo, plan step 4, {@code ui-gravity-generator}): Kit 3's
 * thin panel, the status strip under the title (✓ running, ■ dark in red, a dim ■ switched off by redstone or by its own switch) with its
 * power bar, and the rows in one settings pane, what it uses beside the field button at its foot. Its own on/off switch stands at the right
 * of the title row ({@code generator-switch-screen}), saying "On" or "Off", lit while on.
 */
public class GravityGeneratorScreen extends AbstractContainerScreen<GravityGeneratorMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    static final int LEFT = 8;
    /** The first row's top: 3 px into the settings pane. */
    static final int TOP = PANES_TOP + 3;
    static final int ROW = 18;
    static final int BUTTON_HEIGHT = 16;
    /** The settings rows (mode, shape, three sides, strength), then the row of what it uses and the field button. */
    static final int ROWS = 7;
    static final int PANE_BOTTOM = TOP + (ROWS - 1) * ROW + BUTTON_HEIGHT + 3;
    static final int HEIGHT = PANE_BOTTOM + 4;
    /** A stepper's two buttons, and the choice buttons of the first two rows, which span both. */
    static final int LESS_X = 88;
    static final int MORE_X = 152;
    static final int STEP_WIDTH = 16;
    /** The field preview's button, right of the line that says what the generator uses. */
    static final int PREVIEW_X = 104;
    static final int PREVIEW_Y = TOP + (ROWS - 1) * ROW;
    /** The on/off switch, at the right of the title row and above the strip. */
    static final int SWITCH_WIDTH = 30;
    static final int SWITCH_HEIGHT = 12;
    static final int SWITCH_X = PANE_RIGHT - SWITCH_WIDTH;
    static final int SWITCH_Y = 3;
    private static final String KEY = "screen.void_reclaimer.gravity_generator.";

    private Button mode;
    private Button onOff;
    private Button shape;
    private Tooltip pointIsRound;
    private Button preview;
    private final Button[][] steppers = new Button[GravityGeneratorMenu.STRENGTH + 1][];

    /** For a picture ({@code /vrphoto screen}): the made-up generator it shows, which stands in no world. */
    @javax.annotation.Nullable
    private final GravityGeneratorBlockEntity picture;

    public GravityGeneratorScreen(GravityGeneratorMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    /** Private, so that {@code GravityGeneratorScreen::new} in the menu registration stays the one constructor it can see. */
    private GravityGeneratorScreen(GravityGeneratorMenu menu, Inventory inventory, Component title, @javax.annotation.Nullable GravityGeneratorBlockEntity picture) {
        super(menu, inventory, title);
        this.picture = picture;
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** A screen that shows {@code picture}, a generator that stands in no world, in place of the generator at the menu's place. */
    public static GravityGeneratorScreen picture(GravityGeneratorMenu menu, Inventory inventory, Component title, GravityGeneratorBlockEntity picture) {
        return new GravityGeneratorScreen(menu, inventory, title, picture);
    }

    /** The client's own copy of the generator, for the field preview: none for a screen opened from afar, which may be in another dimension. */
    @javax.annotation.Nullable
    private GravityGeneratorBlockEntity generator() {
        if (picture != null) {
            return picture;
        }
        if (menu.far() != null) {
            return null;
        }
        return minecraft.level != null && minecraft.level.getBlockEntity(menu.pos()) instanceof GravityGeneratorBlockEntity found ? found : null;
    }

    /** What the screen shows: the picture's made-up generator, or the menu's numbers. */
    private GravityGeneratorSettings settings() {
        return picture != null ? picture : menu;
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** The row a setting's steppers stand on: a sphere's radius where a box's width is. */
    private static int row(int setting) {
        return switch (setting) {
            case GravityGeneratorMenu.RADIUS, GravityGeneratorMenu.WIDTH -> 2;
            case GravityGeneratorMenu.HEIGHT -> 3;
            case GravityGeneratorMenu.DEPTH -> 4;
            default -> 5;
        };
    }

    private static String name(int setting) {
        return switch (setting) {
            case GravityGeneratorMenu.RADIUS -> "radius";
            case GravityGeneratorMenu.WIDTH -> "width";
            case GravityGeneratorMenu.HEIGHT -> "height";
            case GravityGeneratorMenu.DEPTH -> "depth";
            default -> "strength";
        };
    }

    @Override
    protected void init() {
        super.init();
        int wide = MORE_X + STEP_WIDTH - LESS_X;
        mode = addRenderableWidget(KitButton.of(Component.empty(), button -> press(GravityGeneratorMenu.MODE), leftPos + LESS_X, topPos + TOP, wide, BUTTON_HEIGHT));
        shape = addRenderableWidget(KitButton.of(Component.empty(), button -> press(GravityGeneratorMenu.SHAPE), leftPos + LESS_X, topPos + TOP + ROW, wide, BUTTON_HEIGHT));
        pointIsRound = Tooltip.create(Component.translatable(KEY + "shape.point"));
        onOff = addRenderableWidget(new KitButton(leftPos + SWITCH_X, topPos + SWITCH_Y, SWITCH_WIDTH, SWITCH_HEIGHT, Component.empty(),
                button -> press(GravityGeneratorMenu.SWITCH), () -> settings().isOn()));
        onOff.setTooltip(Tooltip.create(Component.translatable(KEY + "switch.tooltip")));
        // Client-only: which generators' fields this client draws in the world is nothing the server knows.
        preview = addRenderableWidget(Button.builder(Component.empty(), button -> {
            GravityGeneratorBlockEntity generator = generator();
            if (generator != null) {
                GravityPreviewRenderer.toggle(generator);
            }
        }).bounds(leftPos + PREVIEW_X, topPos + PREVIEW_Y, imageWidth - LEFT - PREVIEW_X, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable(KEY + "preview.tooltip"))).build(KitButton::new));
        for (int setting = GravityGeneratorMenu.RADIUS; setting <= GravityGeneratorMenu.STRENGTH; setting++) {
            int which = setting;
            int y = topPos + TOP + row(setting) * ROW;
            Component label = Component.translatable(KEY + name(setting));
            Tooltip big = Tooltip.create(Component.translatable(KEY + (setting == GravityGeneratorMenu.STRENGTH ? "step.strength" : "step.size")));
            Button less = addRenderableWidget(Button.builder(Component.literal("-"), button -> press(GravityGeneratorMenu.button(which, false, hasShiftDown())))
                    .bounds(leftPos + LESS_X, y, STEP_WIDTH, BUTTON_HEIGHT).tooltip(big)
                    .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.less", label)).build(KitButton::new));
            Button more = addRenderableWidget(Button.builder(Component.literal("+"), button -> press(GravityGeneratorMenu.button(which, true, hasShiftDown())))
                    .bounds(leftPos + MORE_X, y, STEP_WIDTH, BUTTON_HEIGHT).tooltip(big)
                    .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.more", label)).build(KitButton::new));
            steppers[setting] = new Button[] {less, more};
        }
    }

    /** Whether a setting's row shows for the field as it is now: a radius for a sphere, three sides for a box. */
    private static boolean shows(int setting, boolean box) {
        return setting == GravityGeneratorMenu.STRENGTH || (setting == GravityGeneratorMenu.RADIUS) != box;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.GRAVITY_GENERATOR_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GravityGeneratorSettings settings = settings();
        boolean point = settings.mode() == GravityMode.POINT;
        mode.setMessage(Component.translatable(KEY + "mode." + settings.mode().id()));
        onOff.setMessage(Component.translatable(KEY + (settings.isOn() ? "switch_on" : "switch_off")));
        shape.setMessage(Component.translatable(KEY + "shape." + (settings.isBox() ? "box" : "sphere")));
        shape.active = !point;
        shape.setTooltip(point ? pointIsRound : null);
        GravityGeneratorBlockEntity generator = generator();
        preview.visible = generator != null;
        if (generator != null) {
            preview.setMessage(Component.translatable(KEY + (GravityPreviewRenderer.shown(generator) ? "preview.hide" : "preview.show")));
        }
        for (int setting = GravityGeneratorMenu.RADIUS; setting <= GravityGeneratorMenu.STRENGTH; setting++) {
            for (Button button : steppers[setting]) {
                button.visible = shows(setting, settings.isBox());
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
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
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + PANES_TOP, leftPos + PANE_RIGHT, topPos + PANE_BOTTOM);
    }

    /** The strip's mark for a block with no switch of its own (the Artificial Mass), which shares the generator's words. */
    static StatusStrip.State stripState(boolean lit, boolean powered) {
        return stripState(lit, powered, true);
    }

    /** The strip's word key for a block with no switch of its own. */
    static String stripWord(boolean lit, boolean powered) {
        return stripWord(lit, powered, true);
    }

    /**
     * The strip's mark: ✓ while it runs, ■ red when dark for want of power, a dim ■ when redstone or its own switch switched it off (the
     * player's choice).
     */
    static StatusStrip.State stripState(boolean lit, boolean powered, boolean on) {
        return lit ? StatusStrip.RUNNING : powered || !on ? StatusStrip.OFF : StatusStrip.STOPPED;
    }

    /**
     * The strip's word key, after {@code screen.void_reclaimer.gravity_generator.strip.}: "on", "switched_off" (by redstone, named first as
     * it would keep it dark even switched on), "switched_off_by_switch" or "dark", as the goggles' lines are named.
     */
    static String stripWord(boolean lit, boolean powered, boolean on) {
        return lit ? "on" : powered ? "switched_off" : !on ? "switched_off_by_switch" : "dark";
    }

    private void row(GuiGraphics graphics, int row, String key) {
        graphics.drawString(font, Component.translatable(KEY + key), LEFT, TOP + row * ROW + 4, Kit.DIM, false);
    }

    private void value(GuiGraphics graphics, int setting, Component value) {
        int middle = (LESS_X + STEP_WIDTH + MORE_X) / 2;
        graphics.drawString(font, value, middle - font.width(value) / 2, TOP + row(setting) * ROW + 4, Kit.TEXT, false);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Only a guard for a long translation of the block's name (a generator has no custom name): cut short of the switch rather than run under it.
        int room = SWITCH_X - 4 - LEFT;
        if (font.width(title) <= room) {
            graphics.drawString(font, title, LEFT, TITLE_Y, Kit.ACCENT, false);
        } else {
            net.minecraft.network.chat.FormattedText cut = net.minecraft.network.chat.FormattedText.composite(
                    font.substrByWidth(title, room - font.width(net.minecraft.network.chat.CommonComponents.ELLIPSIS)), net.minecraft.network.chat.CommonComponents.ELLIPSIS);
            graphics.drawString(font, net.minecraft.locale.Language.getInstance().getVisualOrder(cut), LEFT, TITLE_Y, Kit.ACCENT, false);
        }
        GravityGeneratorSettings generator = settings();
        boolean lit = generator.isLit();
        boolean powered = generator.isPowered();
        boolean on = generator.isOn();
        StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, stripState(lit, powered, on),
                Component.translatable(KEY + "strip." + stripWord(lit, powered, on)), generator.storedEnergy(), generator.energyCapacity());
        row(graphics, 0, "mode");
        row(graphics, 1, "shape");
        IntSupplier[] sizes = {generator::radius, generator::width, generator::height, generator::depth};
        for (int setting = GravityGeneratorMenu.RADIUS; setting < GravityGeneratorMenu.STRENGTH; setting++) {
            if (shows(setting, generator.isBox())) {
                row(graphics, row(setting), name(setting));
                value(graphics, setting, Component.translatable(KEY + "blocks", sizes[setting].getAsInt()));
            }
        }
        row(graphics, row(GravityGeneratorMenu.STRENGTH), "strength");
        value(graphics, GravityGeneratorMenu.STRENGTH, Component.translatable(KEY + "percent", Math.round(generator.strength() * 100)));
        // "FE/t", not the goggles' "FE a tick": the line stands left of the field button, and four digits of use ran under it.
        Component use = Component.translatable(KEY + "use", generator.energyPerTick());
        graphics.drawString(font, use, LEFT, PREVIEW_Y + 4, Kit.DIM, false);
    }
}
