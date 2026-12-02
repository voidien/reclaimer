package com.voidreclaimer.client.screen;

import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.blackhole.MatterExtractorMenu;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * What a Matter Extractor shows (black holes Phase 6, step 9b): the goggles' lines of what it reads (its power, whether it works or what
 * stops it, its dust store kind by kind, what waits for room), read from the block entity this client already has, wrapped to the panel;
 * under them its output, three by three, which a hand takes from; then the inventory. A reading too long for its rows shows its first
 * rows and "...", and the whole of it under the mouse.
 */
public class MatterExtractorScreen extends AbstractContainerScreen<MatterExtractorMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it, with the frame's band inside when there is no room round it. */
    static final int HEIGHT = 230;
    static final int TEXT_X = 8;
    static final int TEXT_Y = 18;
    static final int LINE = 10;
    /** The rows of text between the title and the output's grid. */
    static final int ROWS = (MatterExtractorMenu.GRID_Y - 2 - TEXT_Y) / LINE;
    static final int ROOM = WIDTH - 2 * TEXT_X;
    /**
     * The box behind the title and the text, inside the panel: where the screen is tight (a 720p window at GUI scale 3), the frame's
     * circuit band reaches in under the text's first and last letters, so they get the kit's plain plum to sit on.
     */
    static final int BOX_LEFT = 4;
    static final int BOX_TOP = 3;
    static final int BOX_RIGHT = WIDTH - 4;
    static final int BOX_BOTTOM = MatterExtractorMenu.GRID_Y - 3;

    /** For a picture ({@code /vrphoto screen matter_extractor}): the made-up extractor it shows, which stands at no real place. */
    @javax.annotation.Nullable
    private final MatterExtractorBlockEntity picture;

    public MatterExtractorScreen(MatterExtractorMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    private MatterExtractorScreen(MatterExtractorMenu menu, Inventory inventory, Component title, @javax.annotation.Nullable MatterExtractorBlockEntity picture) {
        super(menu, inventory, title);
        this.picture = picture;
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** A screen that shows {@code picture}, a made-up extractor, in place of the block at the menu's place. */
    public static MatterExtractorScreen picture(MatterExtractorMenu menu, Inventory inventory, Component title, MatterExtractorBlockEntity picture) {
        return new MatterExtractorScreen(menu, inventory, title, picture);
    }

    /** The goggles' lines of the extractor this screen shows, or none while its block entity is not here. */
    private List<Component> lines() {
        List<Component> lines = new ArrayList<>();
        if (picture != null) {
            picture.addMachineLines(lines);
        } else if (minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(menu.pos()) instanceof MatterExtractorBlockEntity extractor) {
            extractor.addMachineLines(lines);
        }
        return lines;
    }

    private List<FormattedCharSequence> rows(List<Component> lines) {
        List<FormattedCharSequence> rows = new ArrayList<>();
        for (Component line : lines) {
            rows.addAll(font.split(line, ROOM));
        }
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.MATTER_EXTRACTOR_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        List<Component> lines = lines();
        boolean overText = mouseX >= leftPos + TEXT_X && mouseX < leftPos + TEXT_X + ROOM && mouseY >= topPos + TEXT_Y && mouseY < topPos + TEXT_Y + ROWS * LINE;
        if (overText && rows(lines).size() > ROWS) {
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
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
        Kit.inset(graphics, leftPos + BOX_LEFT, topPos + BOX_TOP, leftPos + BOX_RIGHT, topPos + BOX_BOTTOM);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, TEXT_X, 6, Kit.ACCENT, false);
        List<FormattedCharSequence> rows = rows(lines());
        boolean cut = rows.size() > ROWS;
        int shown = cut ? ROWS - 1 : rows.size();
        for (int row = 0; row < shown; row++) {
            graphics.drawString(font, rows.get(row), TEXT_X, TEXT_Y + row * LINE, Kit.TEXT, false);
        }
        if (cut) {
            graphics.drawString(font, "...", TEXT_X, TEXT_Y + shown * LINE, Kit.DIM, false);
        }
    }
}
