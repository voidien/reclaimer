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
 * What a Matter Extractor shows (black holes Phase 6, step 9b), on the UI redo's machine standard (row n1202k-ui-machine-standard): a
 * status strip on top (✓ running, ▲ output full, ■ stopped, and its power); under it PROCESS on the left, the goggles' lines of what it
 * reads (its power, whether it works or what stops it, its dust store kind by kind, what waits for room), read from the block entity this
 * client already has; OUTPUT on the right, three by three, which a hand takes from; the inventory below. Kit 3's see-through panel over the
 * world, no blur. A reading too long for its rows shows its first rows and "...", and the whole of it under the mouse.
 */
public class MatterExtractorScreen extends AbstractContainerScreen<MatterExtractorMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it. */
    static final int HEIGHT = 230;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    /** The two panes' top and bottom: above the inventory's first row (its slots are drawn from one pixel above their place). */
    static final int PANES_TOP = 31;
    static final int PANES_BOTTOM = MatterExtractorMenu.INVENTORY_Y - 6;
    /** PROCESS, on the left. */
    static final int PROCESS_LEFT = 4;
    static final int PROCESS_RIGHT = MatterExtractorMenu.GRID_X - 4;
    /** OUTPUT, on the right, round the menu's grid. */
    static final int OUTPUT_LEFT = MatterExtractorMenu.GRID_X - 3;
    static final int OUTPUT_RIGHT = WIDTH - 4;
    static final int TEXT_X = PROCESS_LEFT + 4;
    static final int TEXT_Y = PANES_TOP + 3 + PaneHeader.HEIGHT + 2;
    static final int LINE = 10;
    /** The rows of text PROCESS holds. */
    static final int ROWS = (PANES_BOTTOM - 2 - TEXT_Y) / LINE;
    static final int ROOM = PROCESS_RIGHT - 4 - TEXT_X;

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

    /**
     * The strip's state: stopped while it is not formed or not working; working with stacks that wait for room, a look is wanted (its
     * output is full); else running.
     */
    static StatusStrip.State state(boolean formed, boolean working, int waiting) {
        if (!formed || !working) {
            return StatusStrip.STOPPED;
        }
        return waiting > 0 ? StatusStrip.WARNING : StatusStrip.RUNNING;
    }

    /** The extractor this screen shows, or null while its block entity is not here. */
    @javax.annotation.Nullable
    private MatterExtractorBlockEntity extractor() {
        if (picture != null) {
            return picture;
        }
        if (minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(menu.pos()) instanceof MatterExtractorBlockEntity extractor) {
            return extractor;
        }
        return null;
    }

    /** The goggles' lines of the extractor this screen shows, or none while its block entity is not here. */
    private List<Component> lines() {
        List<Component> lines = new ArrayList<>();
        MatterExtractorBlockEntity extractor = extractor();
        if (extractor != null) {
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

    /**
     * Kit's light tint behind the panel (the UI redo, row n1202k-ui-backdrop), in place of vanilla's dark gradient: a container screen's
     * {@code renderBackground} draws this and then {@code renderBg}, and never vanilla's blur or menu texture, so this is the one place for it.
     */
    @Override
    public void renderTransparentBackground(GuiGraphics graphics) {
        Kit.backdrop(graphics, width, height);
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
        Kit.pane(graphics, leftPos + PROCESS_LEFT, topPos + PANES_TOP, leftPos + PROCESS_RIGHT, topPos + PANES_BOTTOM);
        Kit.pane(graphics, leftPos + OUTPUT_LEFT, topPos + PANES_TOP, leftPos + OUTPUT_RIGHT, topPos + PANES_BOTTOM);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, PROCESS_LEFT + 2, TITLE_Y, Kit.ACCENT, false);
        MatterExtractorBlockEntity extractor = extractor();
        if (extractor != null) {
            StatusStrip.State state = state(extractor.formed(), extractor.reading().working(), extractor.waitingCount());
            String word = state == StatusStrip.RUNNING ? "running" : state == StatusStrip.WARNING ? "output_full" : "stopped";
            StatusStrip.draw(graphics, font, PROCESS_LEFT + 2, STRIP_Y, OUTPUT_RIGHT - 2, state,
                    Component.translatable("screen.void_reclaimer.status." + word), extractor.stored(), extractor.capacity());
        }
        PaneHeader.title(graphics, font, TEXT_X, PANES_TOP + 3, PROCESS_RIGHT - 4, Component.translatable("screen.void_reclaimer.pane.process"));
        int filled = 0;
        for (int slot = 0; slot < MatterExtractorBlockEntity.OUTPUT_SLOTS; slot++) {
            if (menu.getSlot(slot).hasItem()) {
                filled++;
            }
        }
        PaneHeader.draw(graphics, font, OUTPUT_LEFT + 3, PANES_TOP + 3, OUTPUT_RIGHT - 3, Component.translatable("screen.void_reclaimer.pane.output"),
                filled, MatterExtractorBlockEntity.OUTPUT_SLOTS);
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
