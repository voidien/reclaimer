package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.ArtificialMassReadings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * An Artificial Mass block's setting (the owner's answer of 2026-11-10): its mass on one row with a pair of steppers, and under it
 * whether it runs, the gravity where it stands (the goggles' line; the owner's answer of 2026-11-11), its power and what it uses. Laid out as the Gravity Generator's screen is ({@code docs/design/ui.md}). The numbers
 * are the menu's ({@link ArtificialMassReadings}), so a screen opened from afar shows them too. On the machine standard (the UI redo,
 * plan step 4, {@code ui-artificial-mass}), as the Gravity Generator's: Kit 3's thin panel, the status strip under the title with its
 * power bar and the generator's words, then the mass's row and the gravity, power and use lines in one pane.
 */
public class ArtificialMassScreen extends AbstractContainerScreen<ArtificialMassMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    static final int LEFT = 8;
    /** The mass's row: 3 px into the pane. */
    static final int TOP = PANES_TOP + 3;
    static final int ROW = 18;
    static final int BUTTON_HEIGHT = 16;
    private static final int LINE = 11;
    /** The gravity, power and use lines under the mass's row. */
    static final int FIRST_LINE_Y = TOP + ROW + 4;
    static final int LINES = 3;
    static final int PANE_BOTTOM = FIRST_LINE_Y + (LINES - 1) * LINE + 9 + 3;
    static final int HEIGHT = PANE_BOTTOM + 4;
    static final int LESS_X = 88;
    static final int MORE_X = 152;
    static final int STEP_WIDTH = 16;
    private static final String KEY = "screen.void_reclaimer.artificial_mass.";
    /** The width a line has inside the frame. */
    static final int TEXT_ROOM = WIDTH - 2 * LEFT;

    /** For a picture ({@code /vrphoto screen}): the made-up block it shows, which stands in no world. */
    @javax.annotation.Nullable
    private final ArtificialMassBlockEntity picture;

    public ArtificialMassScreen(ArtificialMassMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    /** Private, so that {@code ArtificialMassScreen::new} in the menu registration stays the one constructor it can see. */
    private ArtificialMassScreen(ArtificialMassMenu menu, Inventory inventory, Component title, @javax.annotation.Nullable ArtificialMassBlockEntity picture) {
        super(menu, inventory, title);
        this.picture = picture;
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** A screen that shows {@code picture}, a block that stands in no world, in place of the block at the menu's place. */
    public static ArtificialMassScreen picture(ArtificialMassMenu menu, Inventory inventory, Component title, ArtificialMassBlockEntity picture) {
        return new ArtificialMassScreen(menu, inventory, title, picture);
    }

    /** What the screen shows: the picture's made-up block, or the menu's numbers. */
    private ArtificialMassReadings mass() {
        return picture != null ? picture : menu;
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected void init() {
        super.init();
        Component label = Component.translatable(KEY + "mass");
        Tooltip big = Tooltip.create(Component.translatable(KEY + "step"));
        addRenderableWidget(Button.builder(Component.literal("-"), button -> press(ArtificialMassMenu.button(false, hasShiftDown())))
                .bounds(leftPos + LESS_X, topPos + TOP, STEP_WIDTH, BUTTON_HEIGHT).tooltip(big)
                .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.less", label)).build(KitButton::new));
        addRenderableWidget(Button.builder(Component.literal("+"), button -> press(ArtificialMassMenu.button(true, hasShiftDown())))
                .bounds(leftPos + MORE_X, topPos + TOP, STEP_WIDTH, BUTTON_HEIGHT).tooltip(big)
                .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.more", label)).build(KitButton::new));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.ARTIFICIAL_MASS_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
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

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, LEFT, TITLE_Y, Kit.ACCENT, false);
        ArtificialMassReadings mass = mass();
        StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, GravityGeneratorScreen.stripState(mass.isLit(), mass.isPowered()),
                Component.translatable("screen.void_reclaimer.gravity_generator.strip." + GravityGeneratorScreen.stripWord(mass.isLit(), mass.isPowered())),
                mass.storedEnergy(), mass.energyCapacity());
        graphics.drawString(font, Component.translatable(KEY + "mass"), LEFT, TOP + 4, Kit.DIM, false);
        Component value = Component.translatable("screen.void_reclaimer.gravity_generator.percent", Math.round(mass.mass() * 100));
        int middle = (LESS_X + STEP_WIDTH + MORE_X) / 2;
        graphics.drawString(font, value, middle - font.width(value) / 2, TOP + 4, Kit.TEXT, false);
        int y = FIRST_LINE_Y;
        // Which way it pulls too, as the goggles say it (the owner's answer of 2026-11-11), in shorter words: the frame is 160 px inside.
        net.minecraft.core.Direction face = mass.pullFace();
        Component gravity = face == null ? Component.translatable("goggles.void_reclaimer.artificial_mass.gravity", mass.gravityPercent())
                : Component.translatable(KEY + "gravity_toward", mass.gravityPercent(),
                        Component.translatable("goggles.void_reclaimer.artificial_mass.toward." + face.getSerializedName()));
        graphics.drawString(font, gravity, LEFT, y, Kit.DIM, false);
        // In millions when a big buffer (config massFeBuffer, up to nine digits) would run past the frame.
        Component energy = EnergyText.fitted(font::width, com.voidreclaimer.energy.EnergyLine.KEY, mass.storedEnergy(), mass.energyCapacity(), TEXT_ROOM);
        graphics.drawString(font, energy, LEFT, y + LINE, Kit.DIM, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.gravity_generator.use", mass.energyPerTick()), LEFT, y + 2 * LINE, Kit.DIM, false);
    }
}
