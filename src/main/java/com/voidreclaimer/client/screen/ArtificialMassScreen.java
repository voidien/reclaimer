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
 * are the menu's ({@link ArtificialMassReadings}), so a screen opened from afar shows them too.
 */
public class ArtificialMassScreen extends AbstractContainerScreen<ArtificialMassMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 95;
    private static final int LEFT = 8;
    private static final int TOP = 22;
    private static final int ROW = 18;
    private static final int BUTTON_HEIGHT = 16;
    private static final int LESS_X = 88;
    private static final int MORE_X = 152;
    private static final int STEP_WIDTH = 16;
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
        return Kit.margin(imageWidth, imageHeight, width, height);
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.frame(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, LEFT, 6, Kit.ACCENT, false);
        ArtificialMassReadings mass = mass();
        graphics.drawString(font, Component.translatable(KEY + "mass"), LEFT, TOP + 4, Kit.DIM, false);
        Component value = Component.translatable("screen.void_reclaimer.gravity_generator.percent", Math.round(mass.mass() * 100));
        int middle = (LESS_X + STEP_WIDTH + MORE_X) / 2;
        graphics.drawString(font, value, middle - font.width(value) / 2, TOP + 4, Kit.TEXT, false);
        int y = TOP + ROW + 6;
        String state = mass.isLit() ? "on" : mass.isPowered() ? "switched_off" : "dark";
        graphics.drawString(font, Component.translatable("goggles.void_reclaimer.gravity_generator." + state), LEFT, y, mass.isLit() ? Kit.OK : Kit.CAUTION, false);
        // Which way it pulls too, as the goggles say it (the owner's answer of 2026-11-11), in shorter words: the frame is 160 px inside.
        net.minecraft.core.Direction face = mass.pullFace();
        Component gravity = face == null ? Component.translatable("goggles.void_reclaimer.artificial_mass.gravity", mass.gravityPercent())
                : Component.translatable(KEY + "gravity_toward", mass.gravityPercent(),
                        Component.translatable("goggles.void_reclaimer.artificial_mass.toward." + face.getSerializedName()));
        graphics.drawString(font, gravity, LEFT, y + 11, Kit.DIM, false);
        // In millions when a big buffer (config massFeBuffer, up to nine digits) would run past the frame.
        Component energy = EnergyText.fitted(font::width, com.voidreclaimer.energy.EnergyLine.KEY, mass.storedEnergy(), mass.energyCapacity(), TEXT_ROOM);
        graphics.drawString(font, energy, LEFT, y + 22, Kit.DIM, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.gravity_generator.use", mass.energyPerTick()), LEFT, y + 33, Kit.DIM, false);
    }
}
