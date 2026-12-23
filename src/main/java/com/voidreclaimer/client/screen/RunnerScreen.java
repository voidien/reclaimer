package com.voidreclaimer.client.screen;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerMenu;
import com.voidreclaimer.body.runner.RunnerStatus;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.body.runner.Runners;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * A fitted Runner (the Diver's first pack), on the UI redo's machine standard: a status strip with what its bot is at and the body's power,
 * its two filters with what each does, a line saying why the bot stands still or what it carries, and the inventory.
 */
public class RunnerScreen extends AbstractContainerScreen<RunnerMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    static final int HEIGHT = 198;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    static final int PANE_TOP = 30;
    static final int PANE_BOTTOM = RunnerMenu.INVENTORY_Y - 5;
    static final int TEXT_X = RunnerMenu.FILTER_X + 22;
    static final int LINE = 10;
    /** The lines under the filters: what the bot is at, two rows of it. */
    static final int NOTE_Y = RunnerMenu.FILTER_Y + 2 * RunnerMenu.FILTER_STEP + 3;
    static final int NOTE_ROWS = (PANE_BOTTOM - NOTE_Y) / LINE;
    static final int NOTE_ROOM = PANE_RIGHT - 4 - RunnerMenu.FILTER_X;
    static final int TEXT_ROOM = PANE_RIGHT - 4 - TEXT_X;

    public RunnerScreen(RunnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** The strip's mark: a bot under way is running, one with nothing to do or not set up is off, one that can't work is stopped. */
    static StatusStrip.State state(@Nullable RunnerTrip trip, RunnerStatus status) {
        if (trip != null) {
            return trip.flying() ? StatusStrip.RUNNING : StatusStrip.WARNING;
        }
        return status == RunnerStatus.IDLE || status == RunnerStatus.READY ? StatusStrip.RUNNING
                : status == RunnerStatus.NO_FILTERS || status == RunnerStatus.NO_HOME ? StatusStrip.OFF : StatusStrip.STOPPED;
    }

    /** The strip's word, the last part of its lang key. */
    static String word(@Nullable RunnerTrip trip, RunnerStatus status) {
        if (trip != null) {
            return trip.leg() == RunnerTrip.Leg.OUT ? "out" : trip.leg() == RunnerTrip.Leg.BACK ? "back" : "full";
        }
        StatusStrip.State state = state(null, status);
        return state == StatusStrip.RUNNING ? "waiting" : state == StatusStrip.OFF ? "not_set" : "stopped";
    }

    @Nullable
    private RunnerTrip trip() {
        return minecraft == null || minecraft.player == null ? null : Runners.trip(Bodies.data(minecraft.player).section(menu.socket()));
    }

    /** What the bot carries while it does, else what the server last said of it. */
    private Component note() {
        RunnerTrip trip = trip();
        if (trip != null && trip.loaded()) {
            return Component.translatable("tooltip.void_reclaimer.runner.carries", trip.carried().getCount(), trip.carried().getHoverName());
        }
        if (trip != null) {
            return Component.translatable("screen.void_reclaimer.runner.empty_hooks");
        }
        RunnerStatus status = menu.status();
        return Runners.text(status == RunnerStatus.READY ? RunnerStatus.IDLE : status);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderHints(graphics, mouseX, mouseY);
        FrameCost.end(FrameCost.RUNNER_SCREEN, started);
    }

    /** Over an empty filter slot, or its words: what goes in and what it does. */
    private void renderHints(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int slot = 0; slot < RunnerFilters.SLOTS; slot++) {
            int y = topPos + RunnerMenu.FILTER_Y + slot * RunnerMenu.FILTER_STEP;
            boolean overSlot = mouseX >= leftPos + RunnerMenu.FILTER_X && mouseX < leftPos + TEXT_X;
            boolean overWords = mouseX >= leftPos + TEXT_X && mouseX < leftPos + PANE_RIGHT;
            if (mouseY >= y && mouseY < y + 18 && (overWords || overSlot && menu.getSlot(slot).getItem().isEmpty()) && menu.getCarried().isEmpty()) {
                graphics.renderTooltip(font, font.split(Component.translatable("screen.void_reclaimer.runner." + key(slot) + ".hint"), 200), mouseX, mouseY);
            }
        }
    }

    private static String key(int slot) {
        return slot == RunnerFilters.BRING ? "bring" : "send_home";
    }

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
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + PANE_TOP, leftPos + PANE_RIGHT, topPos + PANE_BOTTOM);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        BlockPos home = Runners.links(Bodies.data(menu.player()).section(menu.socket())).destination().orElse(null);
        graphics.drawString(font, title, PANE_LEFT + 2, TITLE_Y, Kit.ACCENT, false);
        if (home != null) {
            Component at = Component.literal(home.getX() + ", " + home.getY() + ", " + home.getZ());
            if (font.width(title) + font.width(at) + 8 <= PANE_RIGHT - PANE_LEFT - 4) {
                graphics.drawString(font, at, PANE_RIGHT - 2 - font.width(at), TITLE_Y, Kit.DIM, false);
            }
        }
        RunnerTrip trip = trip();
        var energy = menu.player().getData(ModAttachments.ENERGY);
        StatusStrip.draw(graphics, font, PANE_LEFT + 2, STRIP_Y, PANE_RIGHT - 2, state(trip, menu.status()),
                Component.translatable("screen.void_reclaimer.runner.state." + word(trip, menu.status())), Math.round(energy.energy()), Math.round(energy.capacity()));
        for (int slot = 0; slot < RunnerFilters.SLOTS; slot++) {
            int y = RunnerMenu.FILTER_Y + slot * RunnerMenu.FILTER_STEP;
            var filter = menu.getSlot(slot).getItem();
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.runner." + key(slot)), TEXT_X, y - 1, Kit.TEXT, false);
            Component what = filter.isEmpty() ? Component.translatable("screen.void_reclaimer.runner.nothing") : filter.getHoverName();
            graphics.drawString(font, com.voidreclaimer.client.hud.HudPiece.cut(font, what, TEXT_ROOM), TEXT_X, y + 9, filter.isEmpty() ? Kit.DIM : Kit.ACCENT, false);
        }
        List<FormattedCharSequence> rows = font.split(note(), NOTE_ROOM);
        for (int row = 0; row < Math.min(NOTE_ROWS, rows.size()); row++) {
            graphics.drawString(font, rows.get(row), RunnerMenu.FILTER_X - 2, NOTE_Y + row * LINE, menu.status().blocked() ? Kit.CAUTION : Kit.TEXT, false);
        }
    }
}
