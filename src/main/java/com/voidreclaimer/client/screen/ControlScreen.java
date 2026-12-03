package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.input.ClientInventoryController;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.network.AskFarScreensPayload;
import com.voidreclaimer.network.OpenFarScreenPayload;
import com.voidreclaimer.network.OpenInventoryPayload;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The terminal's Control tab (the Control Panel's first PR, docs/design/ui.md, "The Control Panel"): under the one tab bar, a REMOTE pane
 * with the far screens list's rows, the ones that open now first and then the nearest, scrolled with a scroll bar. A lit row opens its
 * machine's screen from afar ({@link OpenFarScreenPayload}), as the far screens list's buttons do; the server reads it all again before it
 * opens anything. The rows are asked for as the tab opens ({@link AskFarScreensPayload}) and come back through the client's answer handler
 * ({@link #rows}); they are read once, not again while it is open. Each row's words come from {@link FarRowText}, shared with the far screens
 * list. Holds no items, so JEI keeps away from it.
 */
public final class ControlScreen extends Screen {
    /** Whether the open tab's ask still waits for its answer: one that comes after the tab closed is dropped, not opened as the far list. */
    private static boolean owed;

    /** Whether this tab asks the server for its rows: {@code /vrphoto screen control} shows made-up ones and asks nothing. */
    private final boolean asks;
    private boolean asked;
    /** The rows as the tab lists them, or null until the answer comes. */
    @Nullable
    private List<FarScreenRow> rows;
    private ControlLayout layout = ControlLayout.centred(0, 0);
    private int margin;
    private int scroll;
    private boolean draggingBar;
    private double grab;

    /** The tab as the bar and the keys open it: it asks for its rows. */
    public ControlScreen() {
        this(null, true);
    }

    /** The tab showing {@code rows} and asking nothing ({@code /vrphoto screen control}); null shows it still reading. */
    public ControlScreen(@Nullable List<FarScreenRow> rows) {
        this(rows, false);
    }

    private ControlScreen(@Nullable List<FarScreenRow> rows, boolean asks) {
        super(Component.translatable("replicator.void_reclaimer.tab.control"));
        this.asks = asks;
        this.rows = rows == null ? null : ControlLayout.order(rows);
    }

    /** Whether a Control tab's ask waits for its answer ({@link ControlLayout#answer}). */
    public static boolean owed() {
        return owed;
    }

    /** An answer was dropped: whatever a closed tab was owed came, or was never owed. */
    public static void settle() {
        owed = false;
    }

    /** The server's answer: the rows, as they are now. A tab that asked nothing keeps its own. */
    public void rows(List<FarScreenRow> answer) {
        owed = false;
        if (asks) {
            rows = ControlLayout.order(answer);
            scroll = ControlLayout.clampScroll(scroll, rows.size());
        }
    }

    @Override
    protected void init() {
        layout = ControlLayout.centred(width, height);
        margin = Kit.margin(ControlLayout.WIDTH, ControlLayout.HEIGHT, width, height);
        AiTabs.add(this::addRenderableWidget, font::width, layout.left(), layout.top(), ControlLayout.WIDTH, () -> AiTabs.CONTROL, this::openTab);
        // Once per tab, not on every resize.
        if (asks && !asked) {
            asked = true;
            owed = true;
            PacketDistributor.sendToServer(new AskFarScreensPayload());
        }
    }

    /** Another tab of the bar: the Inventory from the server, as the Replicator's tab click asks for it; the others' own screens. */
    private void openTab(int index) {
        AiTabs.Target target = AiTabs.route(index);
        if (target == AiTabs.Target.INVENTORY) {
            PacketDistributor.sendToServer(OpenInventoryPayload.INSTANCE);
        } else if (target != AiTabs.Target.CONTROL) {
            minecraft.setScreen(AiTabs.screen(target));
        }
    }

    private int total() {
        return rows == null ? 0 : rows.size();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        ScrollBar bar = layout.bar(total());
        if (bar.needed() && layout.onBar(mouseX, mouseY)) {
            // On the thumb it is held where it was grabbed; on the track the thumb's middle jumps there.
            grab = bar.onThumb(mouseY, scroll) ? mouseY - bar.thumbTop(scroll) : bar.thumbHeight() / 2.0;
            scroll = bar.offsetAt(mouseY, grab);
            draggingBar = true;
            return true;
        }
        int index = layout.rowAt(mouseX, mouseY, scroll, total());
        if (index >= 0 && rows.get(index).ready()) {
            open(rows.get(index));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingBar) {
            scroll = layout.bar(total()).offsetAt(mouseY, grab);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingBar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            scroll = ControlLayout.clampScroll(scroll - (int) Math.signum(scrollY), total());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void open(FarScreenRow row) {
        // Esc in the machine's screen comes back here (ControlReturn); a refusal ends that.
        ControlReturn.asked();
        PacketDistributor.sendToServer(new OpenFarScreenPayload(row.place()));
        // The machine's screen takes this one's place when the server opens it; a refusal is said on the action bar, which shows once this
        // screen is gone.
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // K and Control's own key close it; R, the Body's and the Codex's keys open their tabs, and I or E the Inventory (AiTabs).
        if (ModKeyMappings.TERMINAL.matches(keyCode, scanCode) || ModKeyMappings.CONTROL_TAB.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        int keyTab = ModKeyMappings.REPLICATOR.matches(keyCode, scanCode) ? AiTabs.REPLICATOR
                : ModKeyMappings.BODY_TAB.matches(keyCode, scanCode) ? AiTabs.BODY
                : ModKeyMappings.CODEX_TAB.matches(keyCode, scanCode) ? AiTabs.CODEX : -1;
        if (keyTab >= 0) {
            minecraft.setScreen(AiTabs.screen(AiTabs.route(keyTab)));
            return true;
        }
        if (ModKeyMappings.INVENTORY.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            ClientInventoryController.open(minecraft);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, layout.left(), layout.top(), ControlLayout.WIDTH, ControlLayout.HEIGHT, margin);
        Kit.pane(graphics, layout.left() + ControlLayout.PANE_LEFT, layout.top() + ControlLayout.PANE_TOP, layout.left() + ControlLayout.PANE_RIGHT,
                layout.top() + ControlLayout.PANE_BOTTOM);
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // No blur behind our screens (the UI redo, row n1202k-ui-backdrop): the world shows through Kit's light tint.
    }

    @Override
    protected void renderMenuBackground(GuiGraphics graphics) {
        Kit.backdrop(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.CONTROL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x0 = layout.left() + ControlLayout.ROW_LEFT;
        int x1 = layout.left() + ControlLayout.PANE_RIGHT - ControlLayout.INSIDE;
        int headerY = layout.top() + ControlLayout.HEADER_Y;
        Component remote = Component.translatable("screen.void_reclaimer.control.remote");
        Component message = ControlLayout.message(rows);
        if (rows == null) {
            PaneHeader.title(graphics, font, x0, headerY, x1, remote);
        } else {
            PaneHeader.draw(graphics, font, x0, headerY, x1, remote, rows.size(), FarScreens.MOST);
        }
        if (message != null) {
            graphics.drawWordWrap(font, message, x0 + 2, layout.rowY(0) + 4, x1 - x0 - 4, Kit.DIM);
            return;
        }
        int total = rows.size();
        scroll = ControlLayout.clampScroll(scroll, total);
        int hovered = layout.rowAt(mouseX, mouseY, scroll, total);
        int shown = Math.min(ControlLayout.rowsThatFit(), total - scroll);
        List<Component> tooltip = new ArrayList<>();
        for (int i = 0; i < shown; i++) {
            int index = scroll + i;
            FarScreenRow row = rows.get(index);
            int y = layout.rowY(i);
            boolean lit = index == hovered && row.ready();
            graphics.fill(x0, y + 1, layout.left() + ControlLayout.ROW_RIGHT, y + ControlLayout.ROW_HEIGHT - 1, lit ? Kit.ROW_SELECTED : Kit.ROW);
            ItemStack icon = FarRowText.block(row).map(found -> new ItemStack(found.asItem())).orElse(ItemStack.EMPTY);
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, layout.left() + ControlLayout.ICON_X, y + 2);
            }
            String whole = FarRowText.label(row).getString();
            String shownText = CutLines.fit(font::width, whole, ControlLayout.TEXT_ROOM);
            graphics.drawString(font, shownText, layout.left() + ControlLayout.TEXT_X, y + 6, row.ready() ? Kit.TEXT : Kit.DIM, false);
            if (index == hovered) {
                // A cut label is read whole under the mouse; the place tells two machines of one kind apart.
                if (!shownText.equals(whole)) {
                    tooltip.add(Component.literal(whole));
                }
                tooltip.add(FarRowText.where(row));
            }
        }
        Kit.scrollBar(graphics, layout.left() + ControlLayout.BAR_X, layout.bar(total), scroll, draggingBar);
        if (!tooltip.isEmpty()) {
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        }
    }

    @Override
    public void removed() {
        AiTabs.closedOn(AiTabs.CONTROL);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
