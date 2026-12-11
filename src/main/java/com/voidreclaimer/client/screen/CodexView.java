package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.client.input.KeyClashes;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.codex.Codex;
import com.voidreclaimer.replicator.ReplicatorData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.settings.KeyModifier;

/**
 * The Codex tab's Systems and Controls pages (UI 4.2b; docs/design/ui.md, "The Codex"); its Journal is the Replicator screen's own log
 * view. Systems lists the pages the player has (the synced {@code void_reclaimer:codex} registry and milestones, through {@link Codex}) on
 * the left and the chosen one on the right: its icon and title, its text, then its keys with the keys the player has bound. Controls is one
 * table of keys: the movement keys, then every key the open pages list under each page's title, then every other key under "Other keys".
 * Both scroll with the wheel and a bar.
 */
final class CodexView {
    /** The Codex's three chips, in order: Systems first (the owner's answer of 2026-11-07); a log's toast still opens the Journal. */
    enum Page {
        SYSTEMS("replicator.void_reclaimer.codex.systems"),
        JOURNAL("replicator.void_reclaimer.codex.journal"),
        CONTROLS("replicator.void_reclaimer.codex.controls");

        final String key;

        Page(String key) {
            this.key = key;
        }
    }

    /** Systems' page list: its width, and its rows (a category's heading, or a page's icon and title). */
    static final int LIST_WIDTH = 110;
    static final int ROW = 17;
    static final int ROWS = 10;
    /** A line of a page (its text and its keys), and a row of the Controls table. */
    static final int LINE = 10;
    static final int KEY_ROW = 11;
    /** The chosen page's header: its icon and title, which stay put while the text under it scrolls. */
    static final int HEADER = 20;
    /** The movement keys, first in Controls under our own names: vanilla's ("Jump", "Sneak") read wrong in space. */
    static final List<String> MOVEMENT = List.of("key.forward", "key.back", "key.left", "key.right", "key.jump", "key.sneak");

    /** What the tab opened on last, for the rest of the session. */
    private static Page lastPage = Page.SYSTEMS;
    @Nullable
    private static ResourceLocation lastChosen;

    private final Font font;
    /** The content's box, from the tab row down to the button row. */
    private int left;
    private int top;
    private int right;
    private int bottom;
    private int listScroll;
    private int textScroll;
    private int controlsScroll;
    /** The bar being dragged, or none; and where on its thumb it was taken. */
    private Bar dragging = Bar.NONE;
    private double grab;

    private enum Bar { NONE, LIST, TEXT, CONTROLS }

    /** One line of the chosen page's text or of the Controls table: text, or a heading, or an action with its key and its mapping. */
    private record Line(@Nullable FormattedCharSequence text, @Nullable Component label, @Nullable Component key, boolean heading,
            @Nullable KeyMapping mapping) {
        static Line text(FormattedCharSequence text) {
            return new Line(text, null, null, false, null);
        }

        static Line heading(Component title) {
            return new Line(null, title, null, true, null);
        }

        static Line key(Component label, KeyMapping mapping) {
            return new Line(null, label, bound(mapping), false, mapping);
        }

        static Line gap() {
            return new Line(null, null, null, false, null);
        }
    }

    /** The key mapping being changed on Controls, waiting for a key (the owner's answer of 2026-11-07); null for none. */
    @Nullable
    private KeyMapping editing;
    /** Which keys fire together, by name, as of the last frame Controls was drawn ({@link KeyClashes}). */
    private Map<String, List<String>> clashes = Map.of();
    /** What the keys pressed while {@link #editing} waits make of it: the modifier held so far. */
    private final KeyCapture capture = new KeyCapture();

    CodexView(Font font) {
        this.font = font;
    }

    static Page lastPage() {
        return lastPage;
    }

    static void open(Page page) {
        lastPage = page;
    }

    /** Where the content goes: the box from {@code left, top} to {@code right, bottom}, inside the panel. */
    void layout(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    /** The panes under the content of the page open: kit 3's wells (the UI redo, `codex-kit3`), as the Production's and the Journal's. */
    void renderBackground(GuiGraphics graphics, Page page) {
        if (page == Page.SYSTEMS) {
            Kit.pane(graphics, left, top, left + LIST_WIDTH, bottom);
            Kit.pane(graphics, textLeft(), top, right, bottom);
        } else if (page == Page.CONTROLS) {
            Kit.pane(graphics, left, top, right, bottom);
        }
    }

    /**
     * Where a heading's {@link PaneHeader#title} goes in a row {@code height} px tall from {@code rowY}: low enough that its rule (10 px
     * under the name) is the row's last line, so it never runs into the row under it, whatever the row's height.
     */
    static int headingY(int rowY, int height) {
        return rowY + height - 1 - 10;
    }

    /** A heading in kit 3's look, its name cut with "..." to the width; returns whether it was cut, for a tooltip. */
    private boolean heading(GuiGraphics graphics, Component title, int x0, int rowY, int height, int x1) {
        String whole = title.getString().toUpperCase(java.util.Locale.ROOT);
        String shown = PaneHeader.name(font::width, whole, x1 - x0);
        PaneHeader.title(graphics, font, x0, headingY(rowY, height), x1, Component.literal(shown));
        return !shown.equals(whole);
    }

    void render(GuiGraphics graphics, Page page, ReplicatorData data, int mouseX, int mouseY) {
        if (page == Page.SYSTEMS) {
            renderSystems(graphics, data, mouseX, mouseY);
        } else if (page == Page.CONTROLS) {
            renderControls(graphics, data, mouseX, mouseY);
        }
    }

    // ---- Systems ----------------------------------------------------------------------------------------------

    /**
     * A row of Systems' list: a category's heading (not clickable), or a page under it.
     *
     * @param heading the heading's title, for a heading
     * @param page    the page, for a page
     */
    record Row<P>(@Nullable Component heading, @Nullable P page) {}

    /** Systems' list: each category's heading, then its pages, in order (the owner's answer of 2026-11-07, "Add categories"). */
    static <P> List<Row<P>> rows(List<Map.Entry<Component, List<P>>> sections) {
        List<Row<P>> rows = new ArrayList<>();
        for (Map.Entry<Component, List<P>> section : sections) {
            rows.add(new Row<>(section.getKey(), null));
            section.getValue().forEach(page -> rows.add(new Row<>(null, page)));
        }
        return rows;
    }

    private List<Row<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>>> rows(ReplicatorData data) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return List.of();
        }
        var access = minecraft.level.registryAccess();
        return rows(Codex.sections(access, Codex.visible(access, data::isUnlocked)).stream()
                .map(section -> Map.entry(section.title(), section.pages())).toList());
    }

    /** The open pages in the list's order: by category, then by page order. */
    private List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages(ReplicatorData data) {
        return pages(rows(data));
    }

    private static <P> List<P> pages(List<Row<P>> rows) {
        return rows.stream().map(Row::page).filter(Objects::nonNull).toList();
    }

    private static int chosen(List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages) {
        return chosen(pages.stream().map(page -> page.getKey().location()).toList(), lastChosen);
    }

    /** The chosen page's place in {@code pages}: the one chosen last, else the first (also when that one isn't open, or is gone). */
    static int chosen(List<ResourceLocation> pages, @Nullable ResourceLocation last) {
        // Not indexOf(null): an immutable list throws on it, and nothing is chosen until the first click.
        return last == null ? 0 : Math.max(pages.indexOf(last), 0);
    }

    private void renderSystems(GuiGraphics graphics, ReplicatorData data, int mouseX, int mouseY) {
        var rows = rows(data);
        var pages = pages(rows);
        if (pages.isEmpty()) {
            graphics.drawString(font, Component.translatable("replicator.void_reclaimer.codex.no_pages"), left + 6, top + 6, Kit.DIM, false);
            return;
        }
        var chosenPage = pages.get(chosen(pages));
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, rows.size() - ROWS));
        Component hover = null;
        for (int i = listScroll; i < Math.min(rows.size(), listScroll + ROWS); i++) {
            int rowY = top + (i - listScroll) * ROW;
            Component heading = rows.get(i).heading();
            if (heading != null) {
                // A pane header, like the Controls table's headings, at the foot of its row, over the pages under it.
                boolean cut = heading(graphics, heading, left + 4, rowY, ROW, left + LIST_WIDTH - 4);
                if (inside(mouseX, mouseY, left, rowY, LIST_WIDTH, ROW) && cut) {
                    hover = heading;
                }
                continue;
            }
            var page = rows.get(i).page();
            ResourceLocation id = page.getKey().location();
            boolean over = inside(mouseX, mouseY, left, rowY, LIST_WIDTH, ROW);
            if (page.getKey().equals(chosenPage.getKey())) {
                graphics.fill(left + 1, rowY + 1, left + LIST_WIDTH - 1, rowY + ROW - 1, Kit.ROW_SELECTED);
            } else if (over) {
                graphics.fill(left + 1, rowY + 1, left + LIST_WIDTH - 1, rowY + ROW - 1, Kit.ROW);
            }
            drawIcon(graphics, sprite(page.getValue()), icon(page.getValue()), left + 2, rowY + 1);
            Component title = page.getValue().title(id);
            String shown = cut(title.getString(), LIST_WIDTH - 24);
            graphics.drawString(font, shown, left + 20, rowY + 5, Kit.TEXT, false);
            if (over && !shown.equals(title.getString())) {
                hover = title;
            }
        }
        Kit.scrollBar(graphics, listBarX(), listBar(rows.size()), listScroll, dragging == Bar.LIST);

        var page = chosenPage;
        ResourceLocation id = page.getKey().location();
        int x = textLeft() + 4;
        Optional<ResourceLocation> sprite = sprite(page.getValue());
        Optional<ItemStack> icon = sprite.isPresent() ? Optional.empty() : icon(page.getValue());
        drawIcon(graphics, sprite, icon, x, top + 2);
        int titleX = sprite.isPresent() || icon.isPresent() ? x + 20 : x;
        graphics.drawString(font, cut(page.getValue().title(id).getString(), right - 4 - titleX), titleX, top + 6, Kit.ACCENT, false);
        // The header's andesite rule, as under a pane header, between the title that stays put and the text that scrolls.
        graphics.fill(x, top + HEADER - 1, right - 4, top + HEADER, Kit.ANDESITE);
        if (icon.isPresent() && inside(mouseX, mouseY, x, top + 2, 16, 16)) {
            hover = icon.get().getHoverName();
        }
        List<Line> lines = pageLines(page.getValue(), id);
        textScroll = Mth.clamp(textScroll, 0, Math.max(0, lines.size() - textRows()));
        drawLines(graphics, lines, textScroll, textRows(), x, top + HEADER + 2, textWidth(), LINE);
        Kit.scrollBar(graphics, right - 2 - Kit.SCROLL_BAR, textBar(lines.size()), textScroll, dragging == Bar.TEXT);
        if (hover != null) {
            graphics.renderTooltip(font, font.split(hover, 180), mouseX, mouseY);
        }
    }

    /** The chosen page under its header: its text, then its keys. */
    private List<Line> pageLines(CodexEntry page, ResourceLocation id) {
        List<Line> lines = new ArrayList<>();
        for (FormattedCharSequence line : font.split(page.text(id), textWidth())) {
            lines.add(Line.text(line));
        }
        List<Line> keys = keyLines(page.keys());
        if (!keys.isEmpty()) {
            lines.add(Line.gap());
            lines.add(Line.heading(Component.translatable("replicator.void_reclaimer.codex.keys")));
            lines.addAll(keys);
        }
        return lines;
    }

    private int textLeft() {
        return left + LIST_WIDTH + 8;
    }

    private int textWidth() {
        return textWidth(right - left);
    }

    /** The text's width in a content box {@code boxWidth} wide: the box less the list, the gap, the page's padding and its bar. */
    static int textWidth(int boxWidth) {
        return boxWidth - LIST_WIDTH - 8 - 8 - Kit.SCROLL_BAR - 2;
    }

    private int textRows() {
        return Math.max(1, (bottom - top - HEADER - 4) / LINE);
    }

    // ---- Controls ---------------------------------------------------------------------------------------------

    /**
     * Movement first, then each open page's keys under its title (a page with none isn't listed), then "Other keys": every other key, so
     * the table lists them all (the owner's answer of 2026-11-07).
     */
    private List<Line> controlLines(ReplicatorData data) {
        List<Line> lines = new ArrayList<>();
        lines.add(Line.heading(Component.translatable("replicator.void_reclaimer.codex.movement")));
        for (String name : MOVEMENT) {
            KeyMapping mapping = mapping(name);
            if (mapping != null) {
                lines.add(Line.key(Component.translatable("replicator.void_reclaimer.codex." + name), mapping));
            }
        }
        List<List<String>> open = new ArrayList<>();
        List<List<String>> closed = new ArrayList<>();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            for (var page : Codex.ordered(minecraft.level.registryAccess())) {
                if (Codex.open(page.getValue(), data::isUnlocked)) {
                    open.add(page.getValue().keys());
                    List<Line> keys = keyLines(page.getValue().keys());
                    if (!keys.isEmpty()) {
                        lines.add(Line.heading(page.getValue().title(page.getKey().location())));
                        lines.addAll(keys);
                    }
                } else {
                    closed.add(page.getValue().keys());
                }
            }
        }
        List<String> ours = new ArrayList<>();
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            if (ModKeyMappings.CATEGORY.equals(mapping.getCategory())) {
                ours.add(mapping.getName());
            }
        }
        List<Line> other = keyLines(otherKeys(open, closed, ours));
        if (!other.isEmpty()) {
            lines.add(Line.heading(Component.translatable("replicator.void_reclaimer.codex.other_keys")));
            lines.addAll(other);
        }
        return lines;
    }

    /**
     * The keys under "Other keys", once each in this order: those of the pages not open yet, by page, then our own key mappings that no
     * page lists; none that an open page already lists. The pages not open yet stay unnamed, as Systems doesn't list them either.
     */
    static List<String> otherKeys(List<List<String>> open, List<List<String>> closed, List<String> ours) {
        Set<String> shown = new HashSet<>();
        open.forEach(shown::addAll);
        LinkedHashSet<String> other = new LinkedHashSet<>();
        closed.forEach(other::addAll);
        other.addAll(ours);
        other.removeAll(shown);
        return List.copyOf(other);
    }

    private void renderControls(GuiGraphics graphics, ReplicatorData data, int mouseX, int mouseY) {
        List<Line> lines = controlLines(data);
        clashes = clashes();
        int rows = controlRows();
        controlsScroll = Mth.clamp(controlsScroll, 0, Math.max(0, lines.size() - rows));
        int width = right - left - 12 - Kit.SCROLL_BAR - 2;
        int over = mouseX >= left + 2 && mouseX < left + 6 + width ? rowAt(top + 4, controlsScroll, Math.min(rows, lines.size() - controlsScroll), mouseY) : -1;
        boolean overKey = over >= 0 && lines.get(over).mapping() != null;
        for (int i = controlsScroll; i < Math.min(lines.size(), controlsScroll + rows); i++) {
            KeyMapping mapping = lines.get(i).mapping();
            if (mapping != null && (mapping == editing || i == over)) {
                int rowY = top + 4 + (i - controlsScroll) * KEY_ROW;
                graphics.fill(left + 2, rowY - 1, left + 6 + width + 2, rowY + KEY_ROW - 1, mapping == editing ? Kit.ROW_SELECTED : Kit.ROW);
            }
        }
        drawLines(graphics, lines, controlsScroll, rows, left + 6, top + 4, width, KEY_ROW);
        Kit.scrollBar(graphics, right - 2 - Kit.SCROLL_BAR, controlsBar(lines.size()), controlsScroll, dragging == Bar.CONTROLS);
        if (overKey && editing == null) {
            graphics.renderComponentTooltip(font, keyTooltip(lines.get(over).mapping()), mouseX, mouseY);
        }
    }

    /**
     * A key row's tooltip: how to change it; where it acts, when only at a Helm or only away from one; what else one press of it fires;
     * and how to put it back, when it is not on its default.
     */
    private List<Component> keyTooltip(KeyMapping mapping) {
        List<Component> lines = new ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(Component.translatable("replicator.void_reclaimer.codex.change_key_hint"), 180, Style.EMPTY)) {
            lines.add(Component.literal(line.getString()));
        }
        String where = KeyClashes.where(mapping.getKeyConflictContext());
        if (!where.isEmpty()) {
            // Each key in full, so TranslationKeysTest sees it.
            lines.add(Component.translatable(where.equals("helm") ? "replicator.void_reclaimer.codex.where.helm.hint"
                    : "replicator.void_reclaimer.codex.where.body.hint").withColor(Kit.ACCENT));
        }
        List<String> others = clashes.getOrDefault(mapping.getName(), List.of());
        if (!others.isEmpty()) {
            Component names = Component.literal(String.join(", ", others.stream().map(name -> Component.translatable(name).getString()).toList()));
            lines.add(Component.translatable("replicator.void_reclaimer.codex.clash", names).withColor(Kit.CAUTION));
        }
        if (!mapping.isDefault()) {
            lines.add(Component.translatable("replicator.void_reclaimer.codex.reset_hint", mapping.getDefaultKeyModifier()
                    .getCombinedName(mapping.getDefaultKey(), () -> mapping.getDefaultKey().getDisplayName())).withColor(Kit.DIM));
        }
        return lines;
    }

    /** Every key bound now, from vanilla's list of them, and which fire together ({@link KeyClashes}). */
    private static Map<String, List<String>> clashes() {
        List<KeyClashes.Bound> bound = new ArrayList<>();
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            boolean vetted = ModKeyMappings.CATEGORY.equals(mapping.getCategory()) || KeyClashes.VANILLA_CATEGORIES.contains(mapping.getCategory());
            bound.add(new KeyClashes.Bound(mapping.getName(), mapping.getKeyConflictContext(), mapping.getKeyModifier(),
                    mapping.isUnbound() ? null : mapping.getKey(), mapping.isDefault(), vetted));
        }
        return KeyClashes.of(bound);
    }

    /**
     * The table's line under {@code mouseY}: rows {@code height} apart from {@code y}, the first showing line {@code from}, {@code shown}
     * of them on screen; -1 off them.
     */
    static int rowAt(int y, int from, int shown, double mouseY) {
        if (mouseY < y) {
            return -1;
        }
        int row = (int) ((mouseY - y) / KEY_ROW);
        return row < shown ? from + row : -1;
    }

    /** Stops waiting for a key, as when the view changes. */
    void stopEditing() {
        editing = null;
    }

    /** Whether Controls is waiting for a key: then it takes every key and mouse button before anything else on the screen. */
    boolean waiting(Page page) {
        return page == Page.CONTROLS && editing != null;
    }

    /** A key going down while Controls waits for one ({@link KeyCapture}); false when not waiting. */
    boolean keyPressed(Page page, int keyCode, int scanCode) {
        if (!waiting(page)) {
            return false;
        }
        finish(capture.press(keyCode, scanCode, KeyModifier.isKeyCodeModifier(InputConstants.getKey(keyCode, scanCode))));
        return true;
    }

    /** A key coming up while Controls waits for one: a modifier let go alone becomes the key; false when not waiting. */
    boolean keyReleased(Page page, int keyCode) {
        if (!waiting(page)) {
            return false;
        }
        finish(capture.release(keyCode));
        return true;
    }

    /** A mouse button while Controls waits for a key: any button, left and right too, becomes the key; false when not waiting. */
    boolean mouseBinds(Page page, int button) {
        if (!waiting(page)) {
            return false;
        }
        finish(capture.button(button));
        return true;
    }

    /** Ends waiting with {@code bound}, binding it unless Esc gave up; null keeps waiting. */
    private void finish(@Nullable KeyCapture.Bound bound) {
        if (bound == null || editing == null) {
            return;
        }
        if (!bound.givenUp()) {
            KeyModifier modifier = bound.modifier() == KeyCapture.NONE ? KeyModifier.NONE
                    : KeyModifier.getKeyModifier(InputConstants.Type.KEYSYM.getOrCreate(bound.modifier()));
            InputConstants.Key key = bound.mouse() ? InputConstants.Type.MOUSE.getOrCreate(bound.code())
                    : InputConstants.getKey(bound.code(), bound.scanCode());
            bind(editing, modifier, key);
        }
        editing = null;
    }

    /** Binds {@code mapping} to {@code key} with {@code modifier} held, saves the options and rebuilds the key lookup. */
    private static void bind(KeyMapping mapping, KeyModifier modifier, InputConstants.Key key) {
        Minecraft minecraft = Minecraft.getInstance();
        mapping.setKeyModifierAndCode(modifier, key);
        minecraft.options.setKey(mapping, key);
        KeyMapping.resetMapping();
    }

    private int controlRows() {
        return Math.max(1, (bottom - top - 6) / KEY_ROW);
    }

    // ---- keys -------------------------------------------------------------------------------------------------

    /** Each named key mapping as a row: its name, and the key the player has bound; a name no key mapping has is left out. */
    private List<Line> keyLines(List<String> names) {
        List<Line> lines = new ArrayList<>();
        for (String name : names) {
            KeyMapping mapping = mapping(name);
            if (mapping != null) {
                lines.add(Line.key(Component.translatable(mapping.getName()), mapping));
            }
        }
        return lines;
    }

    @Nullable
    private static KeyMapping mapping(String name) {
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getName().equals(name)) {
                return mapping;
            }
        }
        return null;
    }

    private static Component bound(KeyMapping mapping) {
        return mapping.isUnbound() ? Component.translatable("replicator.void_reclaimer.codex.unbound").withColor(Kit.DIM)
                : mapping.getTranslatedKeyMessage().copy().withColor(Kit.TEXT);
    }

    // ---- drawing ----------------------------------------------------------------------------------------------

    /**
     * {@code rows} lines from {@code from}, at {@code x, y}, {@code width} wide and {@code height} apart: a key row's name on the left, its
     * key on the right.
     */
    private void drawLines(GuiGraphics graphics, List<Line> lines, int from, int rows, int x, int y, int width, int height) {
        for (int i = from; i < Math.min(lines.size(), from + rows); i++) {
            Line line = lines.get(i);
            int lineY = y + (i - from) * height;
            if (line.text() != null) {
                graphics.drawString(font, line.text(), x, lineY, Kit.TEXT, false);
            } else if (line.heading()) {
                heading(graphics, line.label(), x, lineY, height, x + width);
            } else if (line.key() != null) {
                Component shownKey = line.mapping() != null && line.mapping() == editing
                        ? Component.translatable("replicator.void_reclaimer.codex.press_key").withColor(Kit.ACCENT) : line.key();
                String key = cut(shownKey.getString(), width / 2);
                int keyWidth = font.width(key);
                // Where it acts, as a short tag left of the key: Q rolls the ship at a Helm and the body away from it.
                String where = line.mapping() == null ? "" : KeyClashes.where(line.mapping().getKeyConflictContext());
                Component tag = where.isEmpty() ? null : Component.translatable(where.equals("helm") ? "replicator.void_reclaimer.codex.where.helm"
                        : "replicator.void_reclaimer.codex.where.body");
                int tagWidth = tag == null ? 0 : font.width(tag) + 4;
                graphics.drawString(font, cut(line.label().getString(), width - keyWidth - tagWidth - 6), x + 4, lineY + 1, Kit.DIM, false);
                if (tag != null) {
                    graphics.drawString(font, tag, x + width - keyWidth - tagWidth, lineY + 1, Kit.CYAN, false);
                }
                boolean clashing = line.mapping() != null && line.mapping() != editing && clashes.containsKey(line.mapping().getName());
                Component keyText = clashing ? Component.literal(key).withColor(Kit.CAUTION) : Component.literal(key).withStyle(shownKey.getStyle());
                graphics.drawString(font, keyText, x + width - keyWidth, lineY + 1, Kit.TEXT, false);
            }
        }
    }

    /** The page chosen on Systems, if any page is open. */
    Optional<CodexEntry> chosenPage(ReplicatorData data) {
        var pages = pages(data);
        return pages.isEmpty() ? Optional.empty() : Optional.of(pages.get(chosen(pages)).getValue());
    }

    /** The item whose Ponder scenes {@code page} opens, when Ponder has scenes for it (UI 4.2c). */
    static Optional<ItemStack> ponder(CodexEntry page) {
        return page.ponder().filter(id -> net.createmod.ponder.foundation.PonderIndex.getSceneAccess().doScenesExistForId(id))
                .flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new);
    }

    /**
     * The item whose recipes {@code page} opens, when there is a recipe viewer (JEI) to open them in (UI 4.2c) and it shows one now: not
     * while the item's only recipes are the Replicator's locked ones (UI 4.6b).
     */
    static Optional<ItemStack> recipes(CodexEntry page) {
        return RecipeViewer.present() ? page.recipes().flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new).filter(RecipeViewer::hasRecipes)
                : Optional.empty();
    }

    /**
     * The item whose uses {@code page} opens: its {@code uses} item, else its {@code recipes} item, when the recipe viewer shows a recipe
     * that uses it now (UI 4.2g).
     */
    static Optional<ItemStack> uses(CodexEntry page) {
        return RecipeViewer.present() ? page.usesItem().flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new).filter(RecipeViewer::hasUses)
                : Optional.empty();
    }

    /** Opens {@code stack}'s Ponder scenes; Ponder's back button and Esc come back here. */
    static void openPonder(ItemStack stack) {
        net.createmod.catnip.gui.ScreenOpener.transitionTo(net.createmod.ponder.foundation.ui.PonderUI.of(stack));
    }

    private Optional<ItemStack> icon(CodexEntry page) {
        return page.icon().flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new);
    }

    /** {@code page}'s sprite, when a resource pack has it: a page whose sprite no pack has shows its icon's item instead. */
    private static Optional<ResourceLocation> sprite(CodexEntry page) {
        return page.sprite().filter(id -> !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
                .equals(MissingTextureAtlasSprite.getLocation()));
    }

    /** The page's sprite at {@code x}, {@code y}, 16 by 16, or else its icon's item. */
    private static void drawIcon(GuiGraphics graphics, Optional<ResourceLocation> sprite, Optional<ItemStack> icon, int x, int y) {
        if (sprite.isPresent()) {
            Kit.sprite(graphics, sprite.get(), x, y, 16, 16);
        } else {
            icon.ifPresent(stack -> graphics.renderItem(stack, x, y));
        }
    }

    /** {@code text} cut to {@code width}, with an ellipsis where it was cut. */
    private String cut(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
    }

    // ---- input ------------------------------------------------------------------------------------------------

    private ScrollBar listBar(int rows) {
        return new ScrollBar(top, ROWS * ROW, ROWS, rows);
    }

    private ScrollBar textBar(int lines) {
        return new ScrollBar(top + HEADER + 2, textRows() * LINE, textRows(), lines);
    }

    private ScrollBar controlsBar(int lines) {
        return new ScrollBar(top + 4, controlRows() * KEY_ROW, controlRows(), lines);
    }

    /** The list's bar, in the middle of the 8 px gap between the two boxes. */
    private int listBarX() {
        return left + LIST_WIDTH + (8 - Kit.SCROLL_BAR) / 2;
    }

    boolean mouseClicked(Page page, ReplicatorData data, double mouseX, double mouseY, int button) {
        if (mouseBinds(page, button)) {
            return true;
        }
        if (page == Page.SYSTEMS) {
            var rows = rows(data);
            var pages = pages(rows);
            if (press(Bar.LIST, listBar(rows.size()), listBarX(), listScroll, mouseX, mouseY)) {
                return true;
            }
            if (!pages.isEmpty() && press(Bar.TEXT, textBar(pageLines(pages.get(chosen(pages)).getValue(),
                    pages.get(chosen(pages)).getKey().location()).size()), right - 2 - Kit.SCROLL_BAR, textScroll, mouseX, mouseY)) {
                return true;
            }
            for (int i = listScroll; i < Math.min(rows.size(), listScroll + ROWS); i++) {
                var row = rows.get(i).page();
                if (row != null && inside(mouseX, mouseY, left, top + (i - listScroll) * ROW, LIST_WIDTH, ROW)) {
                    lastChosen = row.getKey().location();
                    textScroll = 0;
                    return true;
                }
            }
        } else if (page == Page.CONTROLS) {
            List<Line> lines = controlLines(data);
            if (press(Bar.CONTROLS, controlsBar(lines.size()), right - 2 - Kit.SCROLL_BAR, controlsScroll, mouseX, mouseY)) {
                return true;
            }
            // A key row waits for a key; once it waits, every press is the new key (mouseBinds, above).
            int row = mouseX >= left && mouseX < right - 2 - Kit.SCROLL_BAR
                    ? rowAt(top + 4, controlsScroll, Math.min(controlRows(), lines.size() - controlsScroll), mouseY) : -1;
            KeyMapping mapping = row >= 0 ? lines.get(row).mapping() : null;
            if (mapping != null && button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                // A right-click puts the key back on its default, as vanilla's Reset does.
                bind(mapping, mapping.getDefaultKeyModifier(), mapping.getDefaultKey());
                editing = null;
                return true;
            }
            editing = mapping;
            capture.reset();
            return mapping != null;
        }
        return false;
    }

    /** A press on a bar: on the thumb it holds the thumb where pressed; on the track the thumb's middle jumps there. */
    private boolean press(Bar which, ScrollBar bar, int x, int offset, double mouseX, double mouseY) {
        if (!bar.needed() || !inside(mouseX, mouseY, x - 2, bar.top(), Kit.SCROLL_BAR + 4, bar.height())) {
            return false;
        }
        grab = bar.onThumb(mouseY, offset) ? mouseY - bar.thumbTop(offset) : bar.thumbHeight() / 2.0;
        dragging = which;
        mouseDragged(which == Bar.CONTROLS ? Page.CONTROLS : Page.SYSTEMS, null, mouseY);
        return true;
    }

    boolean dragging() {
        return dragging != Bar.NONE;
    }

    /** Moves the bar being dragged; {@code data} null uses the player's own. */
    boolean mouseDragged(Page page, @Nullable ReplicatorData data, double mouseY) {
        if (dragging == Bar.NONE) {
            return false;
        }
        ReplicatorData shown = data != null ? data : playerData();
        if (shown == null) {
            return false;
        }
        switch (dragging) {
            case LIST -> listScroll = listBar(rows(shown).size()).offsetAt(mouseY, grab);
            case TEXT -> {
                var pages = pages(shown);
                if (!pages.isEmpty()) {
                    var chosen = pages.get(chosen(pages));
                    textScroll = textBar(pageLines(chosen.getValue(), chosen.getKey().location()).size()).offsetAt(mouseY, grab);
                }
            }
            case CONTROLS -> controlsScroll = controlsBar(controlLines(shown).size()).offsetAt(mouseY, grab);
            default -> {}
        }
        return true;
    }

    boolean mouseReleased() {
        boolean was = dragging != Bar.NONE;
        dragging = Bar.NONE;
        return was;
    }

    /** The wheel: over Systems' list it moves the list, elsewhere on Systems the text; on Controls the table. */
    boolean mouseScrolled(Page page, ReplicatorData data, double mouseX, double mouseY, double scrollY) {
        int step = (int) Math.signum(scrollY);
        if (page == Page.SYSTEMS) {
            if (mouseX < left + LIST_WIDTH + 8) {
                listScroll = Mth.clamp(listScroll - step, 0, Math.max(0, rows(data).size() - ROWS));
            } else {
                textScroll = Math.max(0, textScroll - step);
            }
            return true;
        }
        if (page == Page.CONTROLS) {
            controlsScroll = Mth.clamp(controlsScroll - step, 0, Math.max(0, controlLines(data).size() - controlRows()));
            return true;
        }
        return false;
    }

    @Nullable
    private static ReplicatorData playerData() {
        var player = Minecraft.getInstance().player;
        return player == null ? null : player.getData(com.voidreclaimer.registry.ModAttachments.REPLICATOR);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
