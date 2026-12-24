package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.ChooseJumpPayload;
import com.voidreclaimer.network.JumpListPayload;
import com.voidreclaimer.network.MarkJumpPayload;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.ship.jump.JumpList;
import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The jump list (jump drive PR 5b; the Jump Drive page, "a list with distance, cost and safety"): the player's places, marks first, then
 * the places they have been near, then their own Backup Cores, each with how far it is and what a jump there costs, or why a jump there
 * could not start now. Above them the vessel's drives and their pooled charge, and its spool with a Cancel button. A ready row is a lit
 * button that starts the jump ({@link ChooseJumpPayload}), or is asked about first, when it would take a station or break a joint: the list
 * comes again and the same row answers; the server checks it all again. Opened from the server's answer
 * ({@link JumpListPayload}), as it was then: it is not read again while open, except that a mark made or forgotten here ("Mark here", the
 * name box at the foot, and the small button by each mark; {@link MarkJumpPayload}) sends it again. Laid out as the far screens list is.
 */
public final class JumpListScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW_HEIGHT = 22;
    /** The most rows on a page; past them a More button pages on. Fewer fit a short window: a 240-pixel-high GUI (720p at scale 3) shows six, under the Mark row. */
    static final int MOST_ON_A_PAGE = 8;
    /** The title, the vessel's line and the spool's line above the rows. */
    private static final int TOP_MARGIN = 44;
    /** The name box with Mark here, then More, Cancel and Done, below the rows. */
    private static final int BOTTOM_MARGIN = 52;
    /** The forget button beside a mark's row. */
    private static final int FORGET_WIDTH = 20;
    private static final int EMPTY_HEIGHT = 2 * ROW_HEIGHT;
    static final String KEY = "screen.void_reclaimer.jump_list.";

    private final JumpListPayload list;
    private int page;
    /** Rows on a page in this window. */
    private int onAPage = MOST_ON_A_PAGE;
    /** The mark's name as typed, kept when the screen is laid out again (a page, a resize). */
    private String typed = "";
    private EditBox nameBox;
    private Button markButton;
    private int left;
    private int top;
    private int panelHeight;

    public JumpListScreen(JumpListPayload list) {
        super(Component.translatable(KEY + "title"));
        this.list = list;
    }

    private int shown() {
        return Math.min(onAPage, list.rows().size() - page * onAPage);
    }

    @Override
    protected void init() {
        clearWidgets();
        onAPage = Math.max(1, Math.min(MOST_ON_A_PAGE, (height - TOP_MARGIN - BOTTOM_MARGIN - 8) / ROW_HEIGHT));
        if (page * onAPage >= list.rows().size()) {
            page = 0;
        }
        int count = shown();
        panelHeight = TOP_MARGIN + (list.rows().isEmpty() ? EMPTY_HEIGHT : count * ROW_HEIGHT) + BOTTOM_MARGIN;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        for (int i = 0; i < count; i++) {
            JumpList.Row row = list.rows().get(page * onAPage + i);
            int y = top + TOP_MARGIN + i * ROW_HEIGHT;
            boolean mark = JumpList.MARK.equals(row.kind());
            Button button = Button.builder(label(row), b -> choose(row)).bounds(left + 10, y, WIDTH - 20 - (mark ? FORGET_WIDTH + 4 : 0), 20)
                    .tooltip(Tooltip.create(tooltip(row))).build(KitButton::new);
            button.active = row.open();
            addRenderableWidget(button);
            if (mark) {
                addRenderableWidget(Button.builder(Component.literal("x"), b -> forget(row)).bounds(left + WIDTH - 10 - FORGET_WIDTH, y, FORGET_WIDTH, 20)
                        .tooltip(Tooltip.create(Component.translatable(KEY + "forget", row.name()))).build(KitButton::new));
            }
        }
        int markY = top + panelHeight - BOTTOM_MARGIN + 4;
        nameBox = addRenderableWidget(new KitTextBox(font, left + 11, markY + 2, WIDTH - 20 - 90, 16, Component.translatable(KEY + "mark_name")));
        nameBox.setMaxLength(JumpPlaces.LONGEST_NAME);
        nameBox.setHint(Component.translatable(KEY + "mark_name"));
        nameBox.setValue(typed);
        nameBox.setResponder(value -> {
            typed = value;
            markButton.active = !value.isBlank();
        });
        markButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "mark"), b -> mark()).bounds(left + WIDTH - 10 - 84, markY, 84, 20)
                .tooltip(Tooltip.create(Component.translatable(KEY + "mark.tooltip"))).build(KitButton::new));
        markButton.active = !typed.isBlank();
        int bottom = markY + 24;
        if (list.rows().size() > onAPage) {
            addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.uplink.next"), b -> nextPage())
                    .bounds(left + 10, bottom, 60, 20).build(KitButton::new));
        }
        if (!list.spool().isEmpty()) {
            addRenderableWidget(Button.builder(Component.translatable(KEY + "cancel"), b -> cancel())
                    .bounds(left + WIDTH / 2 - 40, bottom, 80, 20).build(KitButton::new));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + WIDTH - 70, bottom, 60, 20).build(KitButton::new));
    }

    /** "Dock: 1,240 blocks, 124,000 FE", or "Beyond: 100,000,000 blocks, out of range"; off a vessel only the name and why. */
    static Component label(JumpList.Row row) {
        MutableComponent out = Component.literal(row.name()).append(": ");
        if (Double.isNaN(row.distance())) {
            return out.append(reason(row.reason()));
        }
        out.append(Component.translatable(KEY + "blocks", number(Math.round(row.distance()))));
        if (row.ready()) {
            return out.append(", ").append(Component.translatable(KEY + "fe", number(row.cost())));
        }
        return out.append(", ").append(reason(row.reason()));
    }

    /** What the row's kind is, and the whole reason as the action bar would say it. */
    private static Component tooltip(JumpList.Row row) {
        MutableComponent out = Component.translatable(KEY + "kind", kind(row.kind()));
        if (row.open() && !row.ready()) {
            out.append("\n").append(Component.translatable(KEY + "fe", number(row.cost())));
        }
        if (!row.ready()) {
            // A row that asks tells how, the same before and after its question; the others why not, as the action bar would.
            out.append("\n").append(row.open() ? reason(row.reason().replace(JumpList.Row.AGAIN, "") + ".tooltip")
                    : Component.translatable("message.void_reclaimer.jump." + row.reason()));
        }
        return out;
    }

    /** A refusal's short name for a row, as {@code JumpRefusal#key()} names it. */
    static Component reason(String key) {
        return Component.translatable(KEY + "reason." + key);
    }

    /** "Mark", "Backup Core", or a known place's kind by its own name, or its id when it has none. */
    private static Component kind(String kind) {
        String key = KEY + "kind." + kind.replace(':', '.');
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(kind);
    }

    private static String number(long value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
    }

    private void choose(JumpList.Row row) {
        PacketDistributor.sendToServer(new ChooseJumpPayload(row.name(), false));
        // The spool, or why not, is said on the action bar, which shows once this screen is gone.
        onClose();
    }

    private void mark() {
        if (!typed.isBlank()) {
            // The server sends the list again with the mark, which opens in this one's place.
            PacketDistributor.sendToServer(new MarkJumpPayload(typed, false, list.drive()));
        }
    }

    private void forget(JumpList.Row row) {
        PacketDistributor.sendToServer(new MarkJumpPayload(row.name(), true, list.drive()));
    }

    private void cancel() {
        PacketDistributor.sendToServer(new ChooseJumpPayload("", true));
        onClose();
    }

    private void nextPage() {
        page = (page + 1) * onAPage < list.rows().size() ? page + 1 : 0;
        init();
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
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, left, top, WIDTH, panelHeight, Kit.thinMargin(WIDTH, panelHeight, width, height));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.JUMP_LIST_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Kit.label(graphics, font, title, left + 10, top + 8, Kit.ACCENT);
        Component vessel = list.aboard()
                ? Component.translatable(KEY + "vessel", list.pool().drives(), number(list.pool().stored()), number(list.pool().capacity()))
                : Component.translatable(KEY + "no_vessel");
        Kit.label(graphics, font, vessel, left + 10, top + 20, Kit.DIM);
        if (!list.spool().isEmpty()) {
            Kit.label(graphics, font, Component.translatable(KEY + "spooling", list.spool(), (int) Math.ceil(list.spoolTicks() / 20.0)),
                    left + 10, top + 31, Kit.ACCENT);
        }
        if (list.rows().isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable(KEY + "empty"), left + 10, top + TOP_MARGIN + 4, WIDTH - 20, Kit.DIM);
        }
    }

    /** Enter in the name box marks, as the button does. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (nameBox != null && nameBox.isFocused() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            mark();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
