package com.voidreclaimer.client.screen;

import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.RelayGrids;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.network.ControlRowsPayload;
import com.voidreclaimer.network.ControlSettingPayload;
import com.voidreclaimer.network.GridDronesPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Where the Control tab ({@link ControlScreen}) puts things, for a panel whose top left corner is at {@code left, top} on the screen: the
 * one tab bar on top, a pane under it with the server's sections ({@link ControlRowsPayload}) as one scrolled list of {@link Line}s, each
 * section a header and its rows (the grid the player is on first, then REMOTE, the far screens list), a scroll bar on the pane's right.
 * Pure, so {@code ControlLayoutTest} checks what fits, the scroll, which line the mouse is on, the lines a set of sections makes, the rows'
 * order and which line an unread answer or a spectator's shows. While a row is picked the list stands over a detail pane holding the
 * row's name, its place and up to {@link ControlRowsPayload#MOST_LINES} state lines, with the open button on its title line, so the list
 * shows fewer lines ({@link #rowsThatFit(boolean)}).
 */
public record ControlLayout(int left, int top) {
    /** The panel's size: the Inventory's ({@link BodyInventoryScreen}), so the tab bar stays put when the tab changes. */
    public static final int WIDTH = BodyInventoryScreen.WIDTH;
    public static final int HEIGHT = BodyInventoryScreen.HEIGHT;
    /**
     * How often an open tab asks for its rows and the far list again, in client ticks: every 2 s (the owner's answer {@code cp-live-rows};
     * n1205f-idea-control-tab-live), so a row's state and the picked row's detail pane follow the machine, and a row that left reach dims.
     */
    public static final int ASK_AGAIN_TICKS = 40;

    /** Whether a tab open {@code ticks} client ticks (counted from 1) asks again on this tick. */
    public static boolean asksAgain(int ticks) {
        return ticks > 0 && ticks % ASK_AGAIN_TICKS == 0;
    }
    /** The pane round the list: 4 px under the tab bar, 6 px inside the panel's other edges, as the Inventory's panes. */
    static final int PANE_LEFT = 6;
    static final int PANE_TOP = AiTabs.TOP + AiTabs.HEIGHT + 4;
    static final int PANE_RIGHT = WIDTH - 6;
    static final int PANE_BOTTOM = HEIGHT - 6;
    /** What the pane holds starts this far inside its edge. */
    static final int INSIDE = 3;
    /** The list's top: its headers scroll with its rows, so it starts right inside the pane. */
    static final int ROWS_TOP = PANE_TOP + INSIDE;
    static final int ROWS_BOTTOM = PANE_BOTTOM - INSIDE;
    /** A line of the list, a header, a row or a note: a row is a 16 px icon with 2 px round it, and one line of text beside it. */
    static final int ROW_HEIGHT = 20;
    static final int ROW_LEFT = PANE_LEFT + INSIDE;
    /** The scroll bar's left edge, inside the pane's right; the rows end 2 px before it, so they keep one width with or without it. */
    static final int BAR_X = PANE_RIGHT - INSIDE - Kit.SCROLL_BAR;
    static final int ROW_RIGHT = BAR_X - 2;
    static final int ICON_X = ROW_LEFT + 2;
    static final int TEXT_X = ICON_X + 16 + 4;
    /** The text's room in a row, from {@link #TEXT_X} to 3 px before the row ends. */
    static final int TEXT_ROOM = ROW_RIGHT - 3 - TEXT_X;

    /** The panel centred on a screen {@code screenWidth} by {@code screenHeight} GUI px, as the Inventory's is. */
    public static ControlLayout centred(int screenWidth, int screenHeight) {
        return new ControlLayout((screenWidth - WIDTH) / 2, (screenHeight - HEIGHT) / 2);
    }

    /** Where a header's {@link PaneHeader} stands in its line: its middle. */
    static final int HEADER_IN_LINE = (ROW_HEIGHT - PaneHeader.HEIGHT) / 2;

    /** A line of the detail pane's text: the place and each state line. */
    static final int DETAIL_LINE = 10;
    /** The detail pane's title line: the row's name, and the open button at its right. */
    static final int TITLE_HEIGHT = 14;
    static final int OPEN_WIDTH = 72;
    /** The detail pane's "Show on HUD" line at its foot (control-tab-pin-switch): the switch, then how many blocks show of the cap. */
    static final int PIN_LINE = 10;
    /**
     * The detail pane while a row is picked: the title line, the place and up to 8 state lines, then the pin line, 3 px inside its edges.
     * The pin line takes what was left over the list's last row, so the list still shows {@link #rowsThatFit(boolean) 4} rows over it.
     */
    static final int DETAIL_HEIGHT = INSIDE + TITLE_HEIGHT + DETAIL_LINE * (1 + ControlRowsPayload.MOST_LINES) + PIN_LINE + INSIDE;
    static final int DETAIL_TOP = PANE_BOTTOM - DETAIL_HEIGHT;
    /** The list's pane ends this far above the detail pane, as the Inventory's panes stand apart. */
    static final int PANE_GAP = 4;
    static final int DETAIL_TEXT_X = PANE_LEFT + INSIDE + 2;
    static final int OPEN_X = PANE_RIGHT - INSIDE - OPEN_WIDTH;
    static final int OPEN_Y = DETAIL_TOP + INSIDE;
    /** The name's room on the title line, before the open button. */
    static final int NAME_ROOM = OPEN_X - 4 - DETAIL_TEXT_X;
    /** The detail text's room, the pane's width inside. */
    static final int DETAIL_ROOM = PANE_RIGHT - INSIDE - 2 - DETAIL_TEXT_X;

    /**
     * The name box on the detail pane's title line (control-tab-rename): it starts at the pane's inside edge, so its text, 4 px in, stands
     * where the place line's does, and ends 4 px before the open button, or at the pane's inside edge when there is none.
     */
    static final int NAME_BOX_X = PANE_LEFT + INSIDE;
    static final int NAME_BOX_Y = OPEN_Y;

    /** The name box's width on a row that opens ({@code opens}, the open button beside it) or one that does not. */
    static int nameBoxWidth(boolean opens) {
        return (opens ? OPEN_X - 4 : PANE_RIGHT - INSIDE) - NAME_BOX_X;
    }

    /**
     * Whether the picked row may be renamed from the tab, so the name box shows: a block row ({@link GridRow#BLOCK}, other mods' blocks
     * included; an addon's own row is never written to) whose block is known and loaded, since the server reads and writes the name on the
     * block entity there. A row out of reach keeps its box: the server says why it refuses.
     */
    public static boolean renamable(Item item) {
        return item.kind().equals(GridRow.BLOCK) && item.row().kind().isPresent() && !item.row().status().equals(FarScreenRow.NOT_LOADED);
    }

    /**
     * The name a typed {@code value} sends for a row now named {@code current} (empty: the block's own), or empty when it would change
     * nothing: the name is stripped as the server strips it, and an empty one clears it.
     */
    public static Optional<String> renameTo(String value, Optional<String> current) {
        String name = value.strip();
        return name.equals(current.orElse("")) ? Optional.empty() : Optional.of(name);
    }

    /*
     * The settings column (control-tab-settings): a picked row whose block has settings shows them on the detail pane's right, one line
     * each under the title line, its name at the left and its control at the right: a toggle's or a choice's button holding its value, or
     * a number's - and + with its value between; the place and state lines keep the pane's left, cut shorter. A column longer than fits
     * scrolls under the mouse wheel, with a scroll bar where the list's stands.
     */
    /** A setting's line, and its controls' height inside it. */
    static final int SETTING_LINE = 11;
    static final int SETTING_BUTTON = SETTING_LINE - 1;
    /** A number's - and + button's width. */
    static final int STEP_WIDTH = 12;
    /** The controls' column: they end where the list's rows end, the scroll bar beside them. */
    static final int CONTROL_WIDTH = 84;
    static final int CONTROL_X = ROW_RIGHT - CONTROL_WIDTH;
    /** A setting's name's room, before its control. */
    static final int SETTING_NAME_ROOM = 62;
    static final int SETTINGS_X = CONTROL_X - 3 - SETTING_NAME_ROOM;
    /** The settings' top, right under the title line, beside the place line. */
    static final int SETTINGS_TOP = OPEN_Y + TITLE_HEIGHT;
    static final int SETTINGS_BOTTOM = PANE_BOTTOM - INSIDE - PIN_LINE;
    /** The place and state lines' room on a row with settings, before the settings column. */
    static final int STATE_ROOM = SETTINGS_X - 6 - DETAIL_TEXT_X;

    /*
     * The pin line (control-tab-pin-switch): the "Show on HUD" switch at the pane's inside edge, lit while the synced list
     * (`marks/HudMarks`, the hud_marks attachment) holds the row's block; then "n / 16 on HUD", or, after a click the list's cap refuses,
     * the server's refusal words in caution. A pinned row in the list has a cyan mark at its right end.
     */
    static final int PIN_Y = PANE_BOTTOM - INSIDE - PIN_LINE;
    static final int PIN_X = PANE_LEFT + INSIDE;
    static final int PIN_WIDTH = 88;
    /** The count's or the refusal's start, and its room up to where the rows end. */
    static final int PIN_TEXT_X = PIN_X + PIN_WIDTH + 6;
    static final int PIN_TEXT_ROOM = ROW_RIGHT - PIN_TEXT_X;
    /** The mark on a pinned row, {@link Kit#DOT} px across, at the row's right end; the row's words give up its room. */
    static final int PIN_MARK_X = ROW_RIGHT - 3 - Kit.DOT;
    /** What the switch says. */
    public static final String SHOW_ON_HUD = "screen.void_reclaimer.control.show_on_hud";
    /** How many blocks show on the HUD, of the cap: "%s / %s on HUD". */
    public static final String ON_HUD = "screen.void_reclaimer.control.on_hud";

    /**
     * Whether the picked row has the switch: a block row ({@link GridRow#BLOCK}) whose block is known, as the server pins one (its block
     * id is the payload's), loaded or not (a pin of an unloaded block is refused by the server, which says why); and any row the list holds
     * already, so a pin can always be taken off.
     */
    public static boolean pinnable(Item item, HudMarks marks) {
        return item.kind().equals(GridRow.BLOCK) && item.row().kind().isPresent() || pinned(item, marks);
    }

    /** The pin the row names: its place and, when its row carries one, its block's stable id, as the server's list matches a block. */
    public static HudMarks.Pin pinOf(Item item) {
        return new HudMarks.Pin(item.row().place(), item.id(), Optional.empty(), item.row().kind());
    }

    /** Whether the synced list shows the row's block on the HUD ({@link HudMarks#has}: by its id when both have one, else its place). */
    public static boolean pinned(Item item, HudMarks marks) {
        return marks.has(pinOf(item));
    }

    /** Whether the list's cap refuses pinning the row's block now: {@link HudMarks#MOST_PINS} show and this is none of them. */
    public static boolean capRefuses(Item item, HudMarks marks) {
        return marks.with(pinOf(item)).isEmpty();
    }

    /** "n / 16 on HUD": the pins the synced list shows, of {@link HudMarks#MOST_PINS}. */
    public static Component onHud(HudMarks marks) {
        return Component.translatable(ON_HUD, Math.min(marks.pins().size(), HudMarks.MOST_PINS), HudMarks.MOST_PINS);
    }

    /** What the cap's refusal says, as the server says it ({@code marks/HudPins#FULL}). */
    public static Component pinsFull() {
        return Component.translatable(HudPins.FULL, HudMarks.MOST_PINS);
    }

    /** A list row's words' room: less on a pinned row, whose mark stands at its right end. */
    static int textRoom(boolean pinned) {
        return pinned ? PIN_MARK_X - 3 - TEXT_X : TEXT_ROOM;
    }

    /** The place and state lines' room: the pane's width inside, or up to the settings column on a row that has {@code settings}. */
    static int detailRoom(boolean settings) {
        return settings ? STATE_ROOM : DETAIL_ROOM;
    }

    /** How many settings the column shows at once. */
    public static int settingsThatFit() {
        return (SETTINGS_BOTTOM - SETTINGS_TOP) / SETTING_LINE;
    }

    /** {@code scroll} held between the first setting and the furthest offset that still fills the column, for {@code total} settings. */
    public static int clampSettingScroll(int scroll, int total) {
        return Mth.clamp(scroll, 0, Math.max(0, total - settingsThatFit()));
    }

    /** The top of the {@code shown}th setting line in view, on the screen. */
    public int settingY(int shown) {
        return top + SETTINGS_TOP + shown * SETTING_LINE;
    }

    /** The settings column's scroll bar, for {@code total} settings. */
    public ScrollBar settingBar(int total) {
        return new ScrollBar(top + SETTINGS_TOP, settingsThatFit() * SETTING_LINE, settingsThatFit(), total);
    }

    /** Whether the mouse is over the settings column, its scroll bar included. */
    public boolean onSettings(double mouseX, double mouseY) {
        return mouseX >= left + SETTINGS_X && mouseX < left + BAR_X + Kit.SCROLL_BAR && mouseY >= top + SETTINGS_TOP
                && mouseY < top + SETTINGS_TOP + settingsThatFit() * SETTING_LINE;
    }

    /**
     * A setting's name: the lang key {@code control_setting.<namespace>.<path>}, a {@code /} in the path a {@code .}
     * ({@code api/control/ControlSetting}); an addon's setting with none shows the path's last part.
     */
    public static Component settingName(ResourceLocation id) {
        String path = id.getPath();
        return Component.translatableWithFallback("control_setting." + id.getNamespace() + "." + path.replace('/', '.'),
                path.substring(path.lastIndexOf('/') + 1).replace('_', ' '));
    }

    /**
     * What one click on {@code setting}'s control asks the server for, or empty when it asks nothing (a setting not active): a toggle the
     * other of what it is now; a choice the next option, Shift ({@code shift}) the one before; a number a step down ({@code less}) or
     * up, Shift a big step, as the machine screens' - and + step. A step is taken by the server from what the block holds then, so a
     * click never sends a value read a while ago.
     */
    public static Optional<ControlSettingPayload.Value> press(ControlRowsPayload.Setting setting, boolean less, boolean shift) {
        if (!setting.active()) {
            return Optional.empty();
        }
        return Optional.of(switch (setting.kind()) {
            case ControlRowsPayload.Kind.Toggle toggle -> new ControlSettingPayload.Value.On(!toggle.on());
            case ControlRowsPayload.Kind.Choice choice -> new ControlSettingPayload.Value.Step((byte) (shift ? -1 : 1), false);
            case ControlRowsPayload.Kind.Slider slider -> new ControlSettingPayload.Value.Step((byte) (less ? -1 : 1), shift);
        });
    }

    /** The list's pane's bottom: the panel's pane, or above the detail pane while a row is picked. */
    static int listBottom(boolean picked) {
        return picked ? DETAIL_TOP - PANE_GAP : PANE_BOTTOM;
    }

    /** The top of the detail pane's {@code line}th text line: 0 the place, 1 to 8 the state lines. */
    static int detailLineY(int line) {
        return OPEN_Y + TITLE_HEIGHT + line * DETAIL_LINE + 1;
    }

    /** How many lines the pane shows at once with nothing picked. */
    public static int rowsThatFit() {
        return rowsThatFit(false);
    }

    /** How many lines the list shows at once, fewer while a row is {@code picked} and the detail pane takes the bottom. */
    public static int rowsThatFit(boolean picked) {
        return (listBottom(picked) - INSIDE - ROWS_TOP) / ROW_HEIGHT;
    }

    /** {@code scroll} held between the top and the furthest offset that still fills the pane, for a list of {@code total} rows. */
    public static int clampScroll(int scroll, int total) {
        return clampScroll(scroll, total, false);
    }

    /** {@link #clampScroll(int, int)} for the list as tall as it is while a row is {@code picked} or not. */
    public static int clampScroll(int scroll, int total, boolean picked) {
        return Mth.clamp(scroll, 0, Math.max(0, total - rowsThatFit(picked)));
    }

    /** The scroll that shows line {@code index}: {@code scroll} if it is in view already, else the least move that brings it in. */
    public static int scrollToShow(int scroll, int index, int total, boolean picked) {
        int fit = rowsThatFit(picked);
        int moved = index < scroll ? index : index >= scroll + fit ? index - fit + 1 : scroll;
        return clampScroll(moved, total, picked);
    }

    /** The top of the {@code shown}th row in view, on the screen. */
    public int rowY(int shown) {
        return top + ROWS_TOP + shown * ROW_HEIGHT;
    }

    /** The scroll bar for a list of {@code total} rows: the rows' column is its track. */
    public ScrollBar bar(int total) {
        return bar(total, false);
    }

    /** {@link #bar(int)} for the list as tall as it is while a row is {@code picked} or not. */
    public ScrollBar bar(int total, boolean picked) {
        return new ScrollBar(top + ROWS_TOP, rowsThatFit(picked) * ROW_HEIGHT, rowsThatFit(picked), total);
    }

    /** Whether the mouse is on the scroll bar's track. */
    public boolean onBar(double mouseX, double mouseY) {
        return onBar(mouseX, mouseY, false);
    }

    /** {@link #onBar(double, double)} for the list as tall as it is while a row is {@code picked} or not. */
    public boolean onBar(double mouseX, double mouseY, boolean picked) {
        int x = left + BAR_X;
        return mouseX >= x && mouseX < x + Kit.SCROLL_BAR && mouseY >= top + ROWS_TOP
                && mouseY < top + ROWS_TOP + rowsThatFit(picked) * ROW_HEIGHT;
    }

    /** The index in the list of the row under the mouse, scrolled by {@code scroll}, or -1 off every row (a row past the list's end too). */
    public int rowAt(double mouseX, double mouseY, int scroll, int total) {
        return rowAt(mouseX, mouseY, scroll, total, false);
    }

    /** {@link #rowAt(double, double, int, int)} for the list as tall as it is while a row is {@code picked} or not. */
    public int rowAt(double mouseX, double mouseY, int scroll, int total, boolean picked) {
        if (mouseX < left + ROW_LEFT || mouseX >= left + ROW_RIGHT || mouseY < top + ROWS_TOP) {
            return -1;
        }
        int shown = (int) Math.floor((mouseY - top - ROWS_TOP) / ROW_HEIGHT);
        if (shown >= rowsThatFit(picked)) {
            return -1;
        }
        int index = clampScroll(scroll, total, picked) + shown;
        return index < total ? index : -1;
    }

    /** The index of the first row at {@code place} in {@code lines}, or -1 when none is there (or nothing is picked): a pick stays on its place. */
    public static int find(List<Line> lines, @Nullable GlobalPos place) {
        if (place != null) {
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i) instanceof Item item && item.row().place().equals(place)) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * The index of the row that is {@code anchor}'s block in {@code lines}, or -1 when none is (or {@code anchor} is null). With an id: the
     * row with that id at its place, else the only row with that id (a block that went aboard a ship); two rows can carry one id (a
     * {@code /clone} copies it), and then neither away from the place is taken. Else, or with no id: the first row at its place that
     * carries no other id.
     */
    public static int findBlock(List<Line> lines, @Nullable Anchor anchor) {
        if (anchor == null) {
            return -1;
        }
        int same = -1;
        int carrying = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (anchor.id().isPresent() && lines.get(i) instanceof Item item && item.id().equals(anchor.id())) {
                if (item.row().place().equals(anchor.place())) {
                    return i;
                }
                same = i;
                carrying++;
            }
        }
        if (carrying == 1) {
            return same;
        }
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i) instanceof Item item && item.row().place().equals(anchor.place())
                    && (item.id().isEmpty() || anchor.id().isEmpty() || item.id().equals(anchor.id()))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The scroll for {@code after}, a new answer, that keeps the view on the same blocks as {@code scroll} did in {@code before}: the
     * row nearest the top of the view that is still listed ({@link #findBlock}; the top line first, then one line further each way, the
     * one below first) stays on the same line of the view. When none is still listed the scroll stays as it was; either way held in the
     * list as tall as it is while a row is {@code picked} or not.
     */
    public static int keepScroll(List<Line> before, int scroll, List<Line> after, boolean picked) {
        if (scroll >= 0 && scroll < before.size()) {
            for (int step = 0; step < before.size(); step++) {
                for (int index : step == 0 ? new int[] {scroll} : new int[] {scroll + step, scroll - step}) {
                    if (index >= 0 && index < before.size() && before.get(index) instanceof Item item) {
                        int found = findBlock(after, Anchor.of(item));
                        if (found >= 0) {
                            return clampScroll(found - (index - scroll), after.size(), picked);
                        }
                    }
                }
            }
        }
        return clampScroll(scroll, after.size(), picked);
    }

    /** A row's name: the one a player gave the block, else {@code blockName}, else the far list's "A machine" ({@link FarRowText#name}). */
    public static Component name(Item item, Optional<? extends Component> blockName) {
        return item.name().<Component>map(Component::literal).orElseGet(() -> FarRowText.name(item.row(), blockName));
    }

    /**
     * What the detail pane says under the place: the row's state lines, at most {@link ControlRowsPayload#MOST_LINES}; with none, the far
     * list's "not loaded" for a row whose block is not loaded (the server reads nothing there), else "no readout".
     */
    public static List<Component> state(Item item) {
        if (!item.state().isEmpty()) {
            return item.state().stream().limit(ControlRowsPayload.MOST_LINES).<Component>map(Component::literal).toList();
        }
        if (item.row().status().equals(FarScreenRow.NOT_LOADED)) {
            return List.of(FarRowText.status(item.row()));
        }
        return List.of(Component.translatable("screen.void_reclaimer.control.no_readout"));
    }

    /**
     * The rows in the order the tab lists them: the ones that open now first, then the nearest; rows in another dimension or not loaded,
     * which have no distance, after the ones here. Rows equal by both keep the server's order.
     */
    public static List<FarScreenRow> order(List<FarScreenRow> rows) {
        return order(rows, row -> row);
    }

    /** {@code rows} in {@link #order(List)}'s order, each read as a far list row by {@code read}. */
    static <T> List<T> order(List<T> rows, Function<T, FarScreenRow> read) {
        List<T> sorted = new ArrayList<>(rows);
        // List.sort is stable: equal rows keep the order they came in.
        sorted.sort(Comparator.comparing((T row) -> !read.apply(row).ready()).thenComparing(row -> !read.apply(row).sameDimension())
                .thenComparingDouble(row -> read.apply(row).sameDimension() ? read.apply(row).distance() : 0));
        return sorted;
    }

    /** The line the pane shows in place of the list: "Reading your network..." before the answer, a spectator's line for no section, else none. */
    @Nullable
    public static Component message(@Nullable List<ControlRowsPayload.Section> sections) {
        if (sections == null) {
            return Component.translatable("screen.void_reclaimer.control.reading");
        }
        return sections.isEmpty() ? Component.translatable("screen.void_reclaimer.control.spectator") : null;
    }

    /** One line of the tab's list: a section's {@link Header}, one of its {@link Item}s, a helper drone's {@link DroneLine}, or a {@link Note}. */
    public sealed interface Line {}

    /**
     * A section's header: its title, and how many rows it holds against its cap.
     *
     * @param title what the section is, and its name when it has one ({@link #title})
     * @param count the rows the section holds
     * @param most  its cap: the far list's for REMOTE, a grid's for the others
     */
    public record Header(Component title, int count, int most) implements Line {}

    /**
     * A row: the block, read as the far list reads its rows, and whether a click opens its screen.
     *
     * @param row      the block, where it is and whether the network reaches it
     * @param kind     the row's kind ({@code api/control/GridRow}'s)
     * @param openable whether its open button opens its screen from afar: a block row of ours ({@link GridRow#BLOCK}; an addon's row is
     *                 shown only), ready, and on the far screens list's ready rows or, in a grid's section, of a block in
     *                 {@code #void_reclaimer:far_screens} (far-open-grid: the server opens a block row of the player's grid too)
     * @param name     the name a player gave the block, if any
     * @param state    its state lines as the server read them; empty for a block with no readout or not loaded
     * @param id       the block's stable id when its row carries one (control-rows-ids): a pick and the scroll follow it (control-live-rows)
     * @param settings the settings its block shows now, in row order ({@code control-setting-rows}); the detail pane's controls
     */
    public record Item(FarScreenRow row, ResourceLocation kind, boolean openable, Optional<String> name, List<String> state, Optional<UUID> id,
            List<ControlRowsPayload.Setting> settings) implements Line {
        public Item {
            settings = List.copyOf(settings);
        }

        /** A row with no settings. */
        public Item(FarScreenRow row, ResourceLocation kind, boolean openable, Optional<String> name, List<String> state, Optional<UUID> id) {
            this(row, kind, openable, name, state, id, List.of());
        }

        /** A row with no id and no settings. */
        public Item(FarScreenRow row, ResourceLocation kind, boolean openable, Optional<String> name, List<String> state) {
            this(row, kind, openable, name, state, Optional.empty());
        }
    }

    /**
     * Which block a row is, kept across answers (control-live-rows): its stable id when the row has one, so a block that went aboard a
     * ship keeps the pick, else its place.
     */
    public record Anchor(Optional<UUID> id, GlobalPos place) {
        public static Anchor of(Item item) {
            return new Anchor(item.id(), item.row().place());
        }
    }

    /**
     * A helper drone linked to the grid (control-tab-drones): shown, never picked; its place under the mouse.
     *
     * @param drone the drone as the server sent it
     * @param text  its row's words ({@link #droneLabel})
     */
    public record DroneLine(GridDronesPayload.Drone drone, Component text) implements Line {}

    /** A dim line of words in the list: no grid, an empty far list, or how many rows a cap cut. */
    public record Note(Component text) implements Line {}

    /**
     * The list {@code sections} make: when none is a grid, the "not aboard" note first; then each section's header, its rows in {@link
     * #order}, the far list's empty line under an empty REMOTE, and a cut line when a cap cut rows from it. A block row opens when it is
     * ready and its place is one of {@code openable}, the far screens list's ready places, or it stands in a grid's section and its block
     * passes {@code farScreen} (the {@code far_screens} tag, on the client).
     */
    public static List<Line> lines(List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable) {
        return lines(sections, openable, block -> false);
    }

    /** {@link #lines(List, Set)}, where a grid's block passing {@code farScreen} opens too, listed or not. */
    public static List<Line> lines(List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, Predicate<ResourceLocation> farScreen) {
        return lines(sections, openable, farScreen, GridDronesPayload.NONE, Optional.empty(), link -> Component.empty());
    }

    /**
     * {@link #lines(List, Set, Predicate)} with the grid's helper drones (control-tab-drones; {@link GridDronesPayload}): a HELPER DRONES
     * header after the grid's sections and before REMOTE, then one {@link DroneLine} a drone in the server's order (loaded ones first),
     * and a cut line when the cap cut some. Listed only on a grid that has any; each drone's words by {@link #droneLabel}, {@code self}
     * the player's own name and {@code linkName} the name of the block a link names.
     */
    public static List<Line> lines(List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, Predicate<ResourceLocation> farScreen,
            GridDronesPayload drones, Optional<String> self, Function<GridDronesPayload.Link, Component> linkName) {
        List<Line> lines = new ArrayList<>();
        // Not aboard: no section is the player's own grid (a far grid a relay reaches is not one).
        boolean onGrid = !sections.stream().allMatch(section -> section.kind().equals(ControlRowsPayload.REMOTE) || farGrid(section.kind()));
        if (!onGrid) {
            lines.add(new Note(Component.translatable("screen.void_reclaimer.control.no_grid")));
        }
        boolean dronesListed = !onGrid || drones.drones().isEmpty() && drones.cut() == 0;
        for (ControlRowsPayload.Section section : sections) {
            boolean remote = section.kind().equals(ControlRowsPayload.REMOTE);
            boolean far = farGrid(section.kind());
            // The grid's drones come right after its own blocks, before the far grids and Remote.
            if ((remote || far) && !dronesListed) {
                addDrones(lines, drones, self, linkName);
                dronesListed = true;
            }
            lines.add(new Header(title(section.kind(), section.name()), section.rows().size(),
                    remote ? FarScreens.MOST : far ? RelayGrids.MOST_ROWS : GridRows.CAP));
            if (section.kind().equals(ControlRowsPayload.RELAY_GRID_UNLOADED)) {
                lines.add(new Note(Component.translatable("screen.void_reclaimer.control.relay_grid.not_loaded")));
            }
            List<ControlRowsPayload.Row> rows = section.rows();
            for (ControlRowsPayload.Row sent : order(rows, ControlLayout::farRow)) {
                FarScreenRow row = farRow(sent);
                // A far grid's row opens only from the far screens list: a far open reads the player's own grid, never a relay's.
                boolean opens = openable.contains(row.place()) || !remote && !far && sent.block().filter(farScreen).isPresent();
                lines.add(new Item(row, sent.kind(), sent.kind().equals(GridRow.BLOCK) && row.ready() && opens, sent.name(), sent.lines(),
                        sent.id(), sent.settings()));
            }
            if (remote && rows.isEmpty()) {
                lines.add(new Note(FarRowText.empty()));
            }
            if (section.cut() > 0) {
                lines.add(new Note(Component.translatable("screen.void_reclaimer.control.cut", section.cut())));
            }
        }
        if (!dronesListed) {
            addDrones(lines, drones, self, linkName);
        }
        return lines;
    }

    private static void addDrones(List<Line> lines, GridDronesPayload drones, Optional<String> self, Function<GridDronesPayload.Link, Component> linkName) {
        lines.add(new Header(Component.translatable("screen.void_reclaimer.control.drones"), drones.drones().size(), GridDronesPayload.MOST));
        for (GridDronesPayload.Drone drone : drones.drones()) {
            lines.add(new DroneLine(drone, droneLabel(drone, self, linkName)));
        }
        if (drones.cut() > 0) {
            lines.add(new Note(Component.translatable("screen.void_reclaimer.control.cut", drones.cut())));
        }
    }

    /** The link kinds a drone's route starts at, in the order one is taken: a ferry's source, a miner's rock, a collect point, a pad. */
    private static final List<String> ROUTE_FROM = List.of("source", "mine", "collect", "repair", "watch");
    private static final String ROUTE_TO = "destination";

    /**
     * A drone's row: who it is, its route and its mark, "Helper Drone, Chest to Furnace: Working". Who: "Helper Drone" for the player's
     * own (or one with no owner), else "Name's drone" (a LAN guest's). The route: its start ({@link #ROUTE_FROM}, the first it has) "to"
     * its destination, or the one of them it has, or nothing for a drone with no links; each named by {@code linkName}.
     */
    public static Component droneLabel(GridDronesPayload.Drone drone, Optional<String> self, Function<GridDronesPayload.Link, Component> linkName) {
        Component who = drone.owner().filter(owner -> !self.equals(Optional.of(owner)))
                .<Component>map(owner -> Component.translatable("screen.void_reclaimer.control.drone.owner", owner))
                .orElseGet(() -> Component.translatable("entity.void_reclaimer.helper_drone"));
        Component status = droneStatus(drone.status());
        return droneRoute(drone, linkName)
                .map(route -> Component.translatable("screen.void_reclaimer.control.drone.line", who, route, status))
                .orElseGet(() -> Component.translatable("screen.void_reclaimer.control.named", who, status));
    }

    /** A drone's route, "Chest to Furnace", as {@link #droneLabel} says it; empty for a drone with neither end. */
    static Optional<Component> droneRoute(GridDronesPayload.Drone drone, Function<GridDronesPayload.Link, Component> linkName) {
        Optional<GridDronesPayload.Link> from = ROUTE_FROM.stream()
                .flatMap(kind -> drone.links().stream().filter(link -> link.kind().equals(kind))).findFirst();
        Optional<GridDronesPayload.Link> to = drone.links().stream().filter(link -> link.kind().equals(ROUTE_TO)).findFirst();
        if (from.isPresent() && to.isPresent()) {
            return Optional.of(Component.translatable("screen.void_reclaimer.control.drone.route", linkName.apply(from.get()), linkName.apply(to.get())));
        }
        return from.or(() -> to).map(linkName);
    }

    /**
     * A drone's status word (the payload's contract, {@link GridDronesPayload.Drone#status}): the far list's "not loaded" for one not
     * loaded, else the word its mark says over it ({@code helper/HelperStatus#key}); a word this client does not know, spaced out.
     */
    public static Component droneStatus(String status) {
        if (status.equals(GridDronesPayload.NOT_LOADED)) {
            return Component.translatable(FarRowText.KEY + FarScreenRow.NOT_LOADED);
        }
        return Component.translatableWithFallback("hud.void_reclaimer.helper.mark." + status, status.replace('_', ' '));
    }

    /**
     * A section's title: REMOTE for the far list; a far grid's "VIA RELAY" (its kind's words, either kind) with its ship's name or its
     * relay's place after them; else the kind's own words ({@code screen.<namespace>.control.<path>}, an addon's kind
     * its path in capitals when it has none), with the grid's name after them when it has one.
     */
    public static Component title(ResourceLocation kind, Optional<String> name) {
        if (kind.equals(ControlRowsPayload.REMOTE)) {
            return Component.translatable("screen.void_reclaimer.control.remote");
        }
        Component what = Component.translatableWithFallback("screen." + kind.getNamespace() + ".control." + kind.getPath(),
                kind.getPath().replace('_', ' ').toUpperCase(Locale.ROOT));
        return name.<Component>map(named -> Component.translatable("screen.void_reclaimer.control.named", what, named)).orElse(what);
    }

    /** Whether {@code kind} is a far grid's section, one of the player's relays reaches, loaded or not (grid-relays). */
    static boolean farGrid(ResourceLocation kind) {
        return kind.equals(ControlRowsPayload.RELAY_GRID) || kind.equals(ControlRowsPayload.RELAY_GRID_UNLOADED);
    }

    /** A Control row read as a far list row, for {@link #order} and the far list's words ({@link FarRowText}). */
    public static FarScreenRow farRow(ControlRowsPayload.Row row) {
        return new FarScreenRow(row.place(), row.block(), row.distance(), row.status(), row.strength());
    }
}
