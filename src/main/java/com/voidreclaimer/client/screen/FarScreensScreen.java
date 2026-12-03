package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.network.OpenFarScreenPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The far screens list (far machine screens, PR 3c; the Antenna page's four rows): every machine on the player's list, its icon and name,
 * how far and how strong the signal there is, or why it can't be reached. A machine the network reaches is a lit button that opens its
 * screen from afar ({@link OpenFarScreenPayload}); the server reads it all again before it opens anything. Opened by the Far Screens key,
 * from the server's answer ({@code network/FarScreenListPayload}), as it was then: it is not read again while open. Each row's words come
 * from {@link FarRowText}, which the Control tab shares.
 */
public final class FarScreensScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW_HEIGHT = 22;
    /** Rows on a page; past it a More button pages on, as the shell picker does. */
    static final int ON_A_PAGE = 8;
    private static final int TOP_MARGIN = 24;
    private static final int BOTTOM_MARGIN = 28;
    private static final int ICON = 16;
    private static final int EMPTY_HEIGHT = 2 * ROW_HEIGHT;

    private final List<FarScreenRow> rows;
    private int page;
    private int left;
    private int top;
    private int panelHeight;

    public FarScreensScreen(List<FarScreenRow> rows) {
        super(Component.translatable(FarRowText.KEY + "title"));
        this.rows = List.copyOf(rows);
    }

    private int shown() {
        return Math.min(ON_A_PAGE, rows.size() - page * ON_A_PAGE);
    }

    @Override
    protected void init() {
        clearWidgets();
        int count = shown();
        panelHeight = TOP_MARGIN + (rows.isEmpty() ? EMPTY_HEIGHT : count * ROW_HEIGHT) + BOTTOM_MARGIN;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        for (int i = 0; i < count; i++) {
            FarScreenRow row = rows.get(page * ON_A_PAGE + i);
            int y = top + TOP_MARGIN + i * ROW_HEIGHT;
            Button button = Button.builder(FarRowText.label(row), b -> open(row)).bounds(left + 10 + ICON + 4, y, WIDTH - 20 - ICON - 4, 20)
                    .tooltip(Tooltip.create(FarRowText.where(row))).build(KitButton::new);
            button.active = row.ready();
            addRenderableWidget(button);
        }
        int bottom = top + panelHeight - BOTTOM_MARGIN + 4;
        if (rows.size() > ON_A_PAGE) {
            addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.uplink.next"), b -> nextPage())
                    .bounds(left + 10, bottom, 60, 20).build(KitButton::new));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + WIDTH - 70, bottom, 60, 20).build(KitButton::new));
    }

    private void open(FarScreenRow row) {
        PacketDistributor.sendToServer(new OpenFarScreenPayload(row.place()));
        // The machine's screen takes this one's place when the server opens it; a refusal is said on the action bar, which shows once this
        // screen is gone.
        onClose();
    }

    private void nextPage() {
        page = (page + 1) * ON_A_PAGE < rows.size() ? page + 1 : 0;
        init();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.frame(graphics, left, top, WIDTH, panelHeight, Kit.margin(WIDTH, panelHeight, width, height));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.FAR_SCREENS_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Kit.label(graphics, font, title, left + 10, top + 8, Kit.ACCENT);
        if (rows.isEmpty()) {
            graphics.drawWordWrap(font, FarRowText.empty(), left + 10, top + TOP_MARGIN + 4, WIDTH - 20, Kit.DIM);
            return;
        }
        int count = shown();
        for (int i = 0; i < count; i++) {
            FarScreenRow row = rows.get(page * ON_A_PAGE + i);
            ItemStack icon = FarRowText.block(row).map(found -> new ItemStack(found.asItem())).orElse(ItemStack.EMPTY);
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, left + 10, top + TOP_MARGIN + i * ROW_HEIGHT + 2);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
