package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.RepairBayMenu;
import com.voidreclaimer.station.RepairBayView;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * A Repair Bay's screen (crash plan PR 11, bay-look), on the machine standard: Kit 3's thin panel, the status strip under the title with
 * its Forge Energy bar (stored of its buffer), then a FRAME pane (its size, or why it is not formed and where the gap is), a VESSEL pane
 * (the one held, by name, its copy's blocks and how to leave; or why none is) and a WORK pane (repairing, or what it waits for and how to
 * give it that, or done; and what it put back and mended). A Let go button at the title's right frees the held vessel (bay-let-go), off
 * while none is held. It carries all the bay's use line said before it had a screen. The lines are
 * chosen in {@link RepairBayLines}.
 */
public class RepairBayScreen extends AbstractContainerScreen<RepairBayMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    static final int LEFT = 8;
    static final int LINE = 11;
    /** The Let go button, at the title row's right, as the Station Anchor's hold switch is. */
    static final int LET_GO_WIDTH = 54;
    static final int LET_GO_HEIGHT = 12;
    static final int LET_GO_X = WIDTH - 6 - LET_GO_WIDTH;
    static final int LET_GO_Y = 2;
    /** Between one pane and the next. */
    static final int PANE_GAP = 3;
    /** The lines of each pane, top to bottom: FRAME, VESSEL and WORK. */
    static final int[] PANE_LINES = {2, 3, 3};
    /** Each pane's header, by the same order. */
    private static final String[] PANE_NAMES = {"frame", "vessel", "work"};
    static final int HEIGHT = height(PANE_LINES);
    /** The width a line has inside its pane. */
    static final int TEXT_ROOM = PANE_RIGHT - 4 - LEFT;

    /** For a picture ({@code /vrphoto screen repair_bay}): what it shows, made up, standing in for the menu's numbers. */
    @Nullable
    private final RepairBayView picture;
    /** Whether the strip's word was cut at the last drawing, so it is read whole under the mouse. */
    private boolean stripCut;
    private Button letGo;

    public RepairBayScreen(RepairBayMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    /** Private, so that {@code RepairBayScreen::new} in the menu registration stays the one constructor it can see. */
    private RepairBayScreen(RepairBayMenu menu, Inventory inventory, Component title, @Nullable RepairBayView picture) {
        super(menu, inventory, title);
        this.picture = picture;
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    /** A screen that shows {@code picture} in place of the bay at the menu's place. */
    public static RepairBayScreen picture(RepairBayMenu menu, Inventory inventory, Component title, RepairBayView picture) {
        return new RepairBayScreen(menu, inventory, title, picture);
    }

    /** The top of pane {@code pane}, 0 the first. */
    static int paneTop(int pane) {
        return paneTop(PANE_LINES, pane);
    }

    /** The y of pane {@code pane}'s header. */
    static int headerY(int pane) {
        return paneTop(pane) + 3;
    }

    /** The y of pane {@code pane}'s first line, under its header. */
    static int firstLineY(int pane) {
        return firstLineY(PANE_LINES, pane);
    }

    /** The bottom of pane {@code pane}: 3 px under its last line. */
    static int paneBottom(int pane) {
        return paneBottom(PANE_LINES, pane);
    }

    /** The top of pane {@code pane} of panes with {@code lines} lines each: the first under the strip, each next {@link #PANE_GAP} under the last. */
    static int paneTop(int[] lines, int pane) {
        return pane == 0 ? PANES_TOP : paneBottom(lines, pane - 1) + PANE_GAP;
    }

    static int firstLineY(int[] lines, int pane) {
        return paneTop(lines, pane) + 3 + PaneHeader.HEIGHT + 2;
    }

    static int paneBottom(int[] lines, int pane) {
        return firstLineY(lines, pane) + (lines[pane] - 1) * LINE + 9 + 3;
    }

    /** The panel's height round panes of {@code lines}. */
    static int height(int[] lines) {
        return paneBottom(lines, lines.length - 1) + 4;
    }

    @Override
    protected void init() {
        super.init();
        letGo = addRenderableWidget(KitButton.of(Component.translatable(RepairBayLines.KEY + "let_go"),
                button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, RepairBayMenu.LET_GO), leftPos + LET_GO_X, topPos + LET_GO_Y,
                LET_GO_WIDTH, LET_GO_HEIGHT));
    }

    /** Whether the Let go button can be pressed: a vessel is held, and the player is no spectator, whose presses the server drops. */
    static boolean canLetGo(RepairBayView view, boolean spectator) {
        return view.holding() && !spectator;
    }

    private RepairBayView view() {
        return picture != null ? picture : menu.view(minecraft == null ? null : minecraft.level);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.REPAIR_BAY_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        letGo.active = canLetGo(view(), minecraft.player != null && minecraft.player.isSpectator());
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        // A word or line cut to its room is read whole under the mouse.
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        RepairBayView view = view();
        if (y >= STRIP_Y && y < STRIP_Y + StatusStrip.HEIGHT && x >= 6 && x < WIDTH - 6 && stripCut) {
            graphics.renderTooltip(font, RepairBayLines.word(view), mouseX, mouseY);
            return;
        }
        for (int pane = 0; pane < PANE_LINES.length; pane++) {
            List<RepairBayLines.Line> lines = lines(pane, view);
            for (int i = 0; i < lines.size(); i++) {
                int lineY = firstLineY(pane) + i * LINE;
                RepairBayLines.Line line = lines.get(i);
                Component whole = line.whole() != null ? line.whole() : font.width(line.text()) > TEXT_ROOM ? line.text() : null;
                if (y >= lineY && y < lineY + 9 && x >= LEFT && x < LEFT + TEXT_ROOM && whole != null) {
                    graphics.renderTooltip(font, whole, mouseX, mouseY);
                    return;
                }
            }
        }
    }

    private List<RepairBayLines.Line> lines(int pane, RepairBayView view) {
        if (pane == 0) {
            return RepairBayLines.frame(view);
        }
        if (pane == 2) {
            return RepairBayLines.work(view, font::width, key -> nameRoom(key), this::name);
        }
        return RepairBayLines.vessel(view, font::width, nameRoom("vessel.held"));
    }

    /** The room a name has in the line of {@code key}: the pane's less the line's own words. */
    private int nameRoom(String key) {
        return TEXT_ROOM - font.width(Component.translatable(RepairBayLines.KEY + key, "").getString());
    }

    /** What the work lacks, by name: a dust kind's from the level's registries, an item's own; its id when not known here. */
    private Component name(com.voidreclaimer.helper.RepairWork.Lack lack) {
        if (lack.dust()) {
            return minecraft == null || minecraft.level == null ? Component.literal(lack.id().toString())
                    : com.voidreclaimer.dust.DustKinds.name(minecraft.level.registryAccess(), lack.id());
        }
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(lack.id());
        return item == net.minecraft.world.item.Items.AIR ? Component.literal(lack.id().toString()) : item.getDescription();
    }

    private int margin() {
        return Kit.thinMargin(imageWidth, imageHeight, width, height);
    }

    @Override
    public Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        for (int pane = 0; pane < PANE_LINES.length; pane++) {
            Kit.pane(graphics, leftPos + PANE_LEFT, topPos + paneTop(pane), leftPos + PANE_RIGHT, topPos + paneBottom(pane));
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, LEFT, TITLE_Y, Kit.ACCENT, false);
        RepairBayView view = view();
        stripCut = StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, RepairBayLines.state(view), RepairBayLines.word(view),
                view.work().feStored(), view.work().feCapacity());
        for (int pane = 0; pane < PANE_LINES.length; pane++) {
            PaneHeader.title(graphics, font, LEFT, headerY(pane), PANE_RIGHT - 4, Component.translatable(RepairBayLines.KEY + "pane." + PANE_NAMES[pane]));
            List<RepairBayLines.Line> lines = lines(pane, view);
            for (int i = 0; i < lines.size() && i < PANE_LINES[pane]; i++) {
                RepairBayLines.Line line = lines.get(i);
                String text = CutLines.fit(font::width, line.text().getString(), TEXT_ROOM);
                graphics.drawString(font, text, LEFT, firstLineY(pane) + i * LINE, line.colour(), false);
            }
        }
    }
}
