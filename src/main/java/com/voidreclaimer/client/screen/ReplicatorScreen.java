package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.hud.DustIcons;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.ReplicatorActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.replicator.ReplicatorCategory;
import com.voidreclaimer.registry.OrderedRegistry;
import com.voidreclaimer.replicator.ReplicatorCategories;
import com.voidreclaimer.replicator.Milestones;
import net.minecraft.resources.ResourceKey;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The AI's built-in Replicator. Left: recipes of the selected tab (locked ones show as "???" with a milestone hint).
 * Right: the job queue with progress and cancel buttons, and the output buffer. Two more tabs show the AI's log and
 * its body ({@link BodyPanel}).
 * Drawn entirely with {@link GuiGraphics} fills and text (no textures). Doesn't pause the game, so jobs keep
 * running while it is open.
 */
public final class ReplicatorScreen extends Screen implements com.voidreclaimer.client.debug.GuiDebug.Regions {
    /** The panel's width: {@link ProductionLayout#panelWidth}, 420 in the three-zone layout, else 320. */
    private int panelW = ProductionLayout.NARROW_WIDTH;
    /** Where the recipe view puts things (the UI redo, step 6): three zones in a window wide enough, the two columns else. */
    private ProductionLayout zones = ProductionLayout.twoColumns();
    /** Where the Codex's Journal puts things: its own two zones in the wide panel, the two columns it always had in the narrow. */
    private JournalLayout journal = JournalLayout.twoColumns(ProductionLayout.NARROW_WIDTH);
    /** The kind the wide Journal's list shows, and whether the player chose it with its chip. */
    private JournalKind journalKind = JournalKind.LOGS;
    private boolean journalKindPicked;
    private final List<KitButton> kindChips = new ArrayList<>();
    private final SidePreview preview = new SidePreview();
    /** At most 240 so the panel fits a 720p window at GUI scale 3 (the owner's usual test size). */
    private static final int HEIGHT = 236;
    private static final int ROW = 22;
    /** The most a recipe's name may take in its row: from the right of its icon to the list's edge, less a margin. */
    /** The description box under the recipe list. */
    private static final int DETAIL_TOP = 38 + 5 * 22 + 4;
    private static final int DETAIL_LINES = 5;
    /** A recipe that takes items keeps the bottom of the detail box for them. */
    private static final int INPUT_DETAIL_LINES = 3;
    /** The most lines the reason a design can't be queued takes at the top of the detail box. */
    private static final int WHY_LINES = 2;
    /** The most lines the "comes from your core" line takes (mk2-recipe-core): its point, the HUD going off, is in its second half. */
    private static final int FROM_CORE_LINES = 5;
    private static final int INPUT_ROW_TOP = 33;
    private static final int INPUT_WIDTH = 44;
    private static final int COST_GAP = 5;
    private static final int TIGHT_COST_GAP = 2;
    /** The search box, in the bottom row's gap between Replicate (90 wide from 6) and Collect (from the list's width and 14). */

    /** Tabs: the registered recipe categories, then the log, then the body. Set in {@link #init()}. */
    private List<OrderedRegistry.Entry<ReplicatorCategory>> categories = List.of();
    private int categoryTabs;
    private int logsTab;
    private int bodyTab;
    private int tab;
    private BodyPanel bodyPanel;
    private int scroll;
    @Nullable
    private RecipeHolder<ReplicatorRecipe> selected;
    /** The search over the open category's designs ({@link DesignSearch}); between Replicate and Collect, shown on the recipe tabs. */
    private net.minecraft.client.gui.components.EditBox search;
    /** What the search finds in each category, the typed text it was counted for and the Replicator's state then ({@link #elsewhere}). */
    @Nullable
    private int[] elsewhereCounts;
    @Nullable
    private String countedFor;
    @Nullable
    private ReplicatorData countedData;
    /** The log being read, or -1 until the tab first opens on the newest. */
    private int selectedLog = -1;
    private int logScroll;
    /** How far the open log's text is scrolled, in lines, and which log that is for: choosing another starts it at the top. */
    private int logTextScroll;
    private int logTextOf = -1;
    /** The open log's text bar is held, grabbed {@link #grab} below its thumb's top. */
    private boolean draggingLogText;
    /** The open list's scroll bar is held, grabbed so far below its thumb's top (docs/design/ui.md, "Scroll bars"). */
    private boolean draggingBar;
    private double grab;
    private Start start = Start.RECIPES;
    /** Queue position the drag began at (never 0, the running job), or -1. Where the job is now is looked up by {@link #dragJob}. */
    private int dragFrom = -1;
    /** The dragged job, noted as the drag starts, so a queue that moves on during the drag still moves that job, or nothing. */
    @Nullable
    private ReplicatorJob dragJob;
    /** When this screen last sent a cancel ({@link RecipeRows#cancelTooSoon}), in {@code Util.getMillis()}. */
    private long cancelledAt = RecipeRows.NO_CANCEL;
    /**
     * The last keyboard move, until the server's queue comes back: the queue it was made on ({@code movedOn}, replaced by each sync),
     * where the job went and which job it is. The focus follows the job at once, so a second Shift with an arrow before the sync names the
     * job it carries, not the one the old queue has there.
     */
    @Nullable
    private ReplicatorData movedOn;
    private int movedTo = -1;
    @Nullable
    private ReplicatorJob movedJob;
    private int left;
    private int top;
    /** How far kit 3's thin frame reaches out round the panel on this screen ({@link Kit#thinMargin}). */
    private int margin;
    /** Where each category chip starts, and their width, for the new-design dots. */
    private int[] tabLefts = new int[0];
    private int tabWidth;
    /** Where the one tab bar's tabs sit (AiTabs), set in init: the Replicator tab's dot goes on its corner. */
    private AiTabs.Bar tabBar;
    /** The category chips under the one tab bar (AiTabs), shown on the Replicator tab only. */
    private final List<KitButton> chips = new ArrayList<>();
    /** The visible recipe rows as widgets, for the keyboard and the narrator; the screen still draws the rows (UI 4.4a). */
    private final List<RecipeRow> rows = new ArrayList<>();
    /** The Journal's visible log rows, the same way (UI 4.4b). */
    private final List<JournalRow> journalRows = new ArrayList<>();
    /** The queue's jobs, one widget per place, the same way (UI 4.4d). */
    private final List<JobRow> jobRows = new ArrayList<>();
    private final List<KitButton> codexChips = new ArrayList<>();
    private CodexView codex;
    private CodexView.Page codexPage = CodexView.Page.SYSTEMS;
    private KitButton keysButton;
    /** Under the chosen Systems page: its Ponder scenes, and its recipes and uses in JEI (UI 4.2c, 4.2g), each shown only when the page has one. */
    private KitButton ponderButton;
    private KitButton recipesButton;
    private KitButton usesButton;
    /** The category the Replicator tab of the bar goes back to. */
    private int lastRecipeTab;
    /** Laid out once already: a resize keeps the open tab. */
    private boolean laidOut;
    /** The category tabs that hold a new design, worked out each tick. */
    private final java.util.Set<Integer> tabsWithNew = new java.util.HashSet<>();
    /** New designs whose rows this screen has shown: they lose their dot once the tab changes or the screen closes. */
    private final java.util.Set<ResourceLocation> shownNew = new java.util.LinkedHashSet<>();
    private Button replicateButton;
    private Button collectButton;
    private Button assemblyButton;
    /** The Dust only switch beside Replicate, and whether it is on (each time the screen opens, off). */
    private KitButton dustButton;
    private boolean dustSwitch;

    @Override
    public List<com.voidreclaimer.debug.GuiLayout.Rect> debugRegions() {
        return tab == bodyTab ? bodyPanel.debugRegions() : List.of();
    }

    /**
     * The clicks the Replicator draws itself on its recipe tabs (gui-slots-stars): each job's cancel "x" with what the job makes, and
     * under a search the lines naming another category with matches, which open it.
     */
    @Override
    public List<com.voidreclaimer.debug.GuiLayout.Rect> debugSpots() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || tab >= categoryTabs) {
            return List.of();
        }
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        List<com.voidreclaimer.debug.GuiLayout.Rect> spots = new ArrayList<>();
        int x = left + zones.listX();
        int y = top + zones.listTop();
        List<SearchElsewhere.Line> elsewhere = elsewhere(data, recipesForTab(data).size());
        int[] widths = elsewhereWidths(elsewhere);
        for (int i = 0; i < elsewhere.size(); i++) {
            spots.add(new com.voidreclaimer.debug.GuiLayout.Rect(elsewhereText(elsewhere.get(i)).getString(), x + 6, y + elsewhere.get(i).y(), widths[i],
                    SearchElsewhere.LINE + 1));
        }
        int queueX = left + zones.rightX() + 4;
        int width = zones.rightWidth() - 8;
        for (int i = 0; i < data.jobs().size(); i++) {
            ItemStack result = data.jobs().get(i).result();
            String made = result.isEmpty() ? "?" : result.getCount() + " " + result.getHoverName().getString();
            spots.add(new com.voidreclaimer.debug.GuiLayout.Rect("cancel job " + i + ": " + made, queueX + width - 10, top + 54 + i * 18 + 2, 10, 12));
        }
        return spots;
    }

    /** Which tab the screen opens on: the first recipe tab, the Codex at its Journal, the Codex where it was last, or the Body tab. */
    public enum Start { RECIPES, JOURNAL, CODEX, BODY }

    public ReplicatorScreen() {
        this(Start.RECIPES);
    }

    public ReplicatorScreen(Start start) {
        super(Component.translatable("replicator.void_reclaimer.title"));
        this.start = start;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        zones = ProductionLayout.of(width, height);
        JournalLayout nextJournal = JournalLayout.of(zones);
        if (nextJournal.wide() != journal.wide()) {
            // The wide list shows one kind and the narrow all three: an index into the one is not one into the other.
            selectedLog = -1;
            logScroll = 0;
        }
        journal = nextJournal;
        panelW = zones.panelWidth();
        left = (width - panelW) / 2;
        top = (height - HEIGHT) / 2;
        margin = Kit.thinMargin(panelW, HEIGHT, width, height);
        categories = ReplicatorCategories.all(minecraft.level.registryAccess());
        categoryTabs = categories.size();
        logsTab = categoryTabs;
        bodyTab = categoryTabs + 1;
        // The one tab bar of the AI's screens, then the Replicator tab's own row: its categories as chips. Five fit at their widest;
        // datapacks may add more, which then share the row.
        tabBar = AiTabs.add(this::addRenderableWidget, font::width, left, top, panelW, this::aiTab, this::openAiTab);
        chips.clear();
        tabWidth = AiTabs.chipWidth(categoryTabs, panelW - 12);
        tabLefts = new int[categoryTabs];
        int chipX = left + 6;
        for (int i = 0; i < categoryTabs; i++) {
            int index = i;
            tabLefts[i] = chipX;
            chips.add(addRenderableWidget(new KitButton(chipX, top + AiTabs.ROW_TOP, tabWidth, AiTabs.ROW_HEIGHT,
                    ReplicatorCategories.title(categories.get(i)), b -> selectTab(index), () -> tab == index)));
            chipX += tabWidth + 2;
        }
        // Next in the Tab order, the visible recipe rows (UI 4.4a).
        rows.clear();
        for (int slot = 0; slot < zones.rows(); slot++) {
            rows.add(addRenderableWidget(new RecipeRow(slot, left + zones.listX(), top + zones.listTop() + slot * ROW)));
        }
        // Next in the Tab order, the search over the rows (idea n1121b-replicator-search). What was typed is kept when the screen is laid out again.
        String typed = search == null ? "" : search.getValue();
        search = new KitTextBox(font, left + zones.searchX(), top + zones.searchY(), zones.searchWidth(), 12,
                Component.translatable("replicator.void_reclaimer.search"));
        search.setHint(Component.translatable("replicator.void_reclaimer.search").withColor(Kit.DIM));
        search.setMaxLength(32);
        search.setValue(typed);
        search.setResponder(text -> searched());
        addRenderableWidget(search);
        // The Codex's own row: its three pages as chips (UI 4.2b).
        codex = new CodexView(font);
        codex.layout(left + 6, top + 38, left + panelW - 6, top + HEIGHT - 28);
        codexChips.clear();
        int codexChip = AiTabs.chipWidth(CodexView.Page.values().length, panelW - 12);
        for (CodexView.Page page : CodexView.Page.values()) {
            codexChips.add(addRenderableWidget(new KitButton(left + 6 + page.ordinal() * (codexChip + AiTabs.GAP), top + AiTabs.ROW_TOP,
                    codexChip, AiTabs.ROW_HEIGHT, Component.translatable(page.key), b -> openCodex(page), () -> codexPage == page)));
        }
        // The wide Journal's kind chips, each with its count (the UI redo, plan step 3), then its visible log rows (UI 4.4b).
        kindChips.clear();
        // The three share the row: at the tab bar's widest (56) "Systems (12)" was squeezed.
        int kindChip = JournalLayout.chipWidth(journal.chipsWidth(), JournalKind.ALL.size());
        for (JournalKind kind : JournalKind.ALL) {
            kindChips.add(addRenderableWidget(new KitButton(left + journal.chipsX() + kind.index * (kindChip + AiTabs.GAP), top + journal.chipsY(),
                    kindChip, JournalLayout.CHIP, Component.translatable(kind.chip, 0), b -> selectKind(kind), () -> journalKind == kind)));
        }
        journalRows.clear();
        for (int slot = 0; slot < journal.rows(); slot++) {
            journalRows.add(addRenderableWidget(new JournalRow(slot, left + journal.listX(), top + journal.listTop() + slot * JournalLayout.ROW)));
        }
        if (start == Start.JOURNAL) {
            // Opened to read a new log: the Journal, kept when the screen is laid out again (a resize, back from Change Keys).
            CodexView.open(CodexView.Page.JOURNAL);
        }
        codexPage = CodexView.lastPage();
        if (start == Start.JOURNAL || start == Start.CODEX) {
            tab = logsTab;
        } else if (start == Start.BODY) {
            tab = bodyTab;
        } else if (!laidOut && minecraft.player != null) {
            // Opened to the recipes: on the first category with a new design when the first has none. A new player's first look
            // was the Tools tab, every row locked, with the four new designs under other tabs (2026-11-21).
            java.util.Set<Integer> fresh = newDesignTabs(minecraft.player, minecraft.player.getData(ModAttachments.REPLICATOR));
            if (!fresh.isEmpty() && !fresh.contains(tab)) {
                tab = fresh.iterator().next();
                lastRecipeTab = tab;
            }
        }
        laidOut = true;
        start = Start.RECIPES;
        BodyPanel lastPanel = bodyPanel;
        bodyPanel = new BodyPanel(font, left + 6, top + 38, panelW - 12);
        bodyPanel.keepPlace(lastPanel);
        assemblyButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.assembly"),
                b -> minecraft.setScreen(new AssemblyScreen()), left + panelW - 6 - 56, top + AiTabs.ROW_TOP, 56, AiTabs.ROW_HEIGHT));
        // The Body tab's socket tree and part places (UI 4.4e, f), right after its Assembly button in the Tab order.
        bodyPanel.widgets().forEach(this::addRenderableWidget);
        replicateButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.replicate"), b -> replicate(),
                left + zones.replicateX(), top + HEIGHT - 24, zones.replicateWidth(), 18));
        // It names the key that does the same from a design in the list, as bound (the owner's call n1118g-ctrl-enter, 2026-11-19).
        replicateButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("replicator.void_reclaimer.replicate.tooltip",
                Component.keybind(ModKeyMappings.REPLICATE.getName()))));
        // Pay with dust alone, as a held Shift does, but kept on (the UI redo, row n1202k-ui-production).
        dustButton = addRenderableWidget(new KitButton(left + zones.dustX(), top + HEIGHT - 24, zones.dustWidth(), 18,
                Component.translatable(zones.wide() ? "replicator.void_reclaimer.dust_only" : "replicator.void_reclaimer.dust_only.short"),
                b -> dustSwitch = !dustSwitch, () -> dustSwitch));
        dustButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("replicator.void_reclaimer.dust_only.tooltip")));
        // Next in the Tab order, the queued jobs (UI 4.4d), then Collect under them.
        jobRows.clear();
        for (int i = 0; i < ReplicatorData.MAX_JOBS; i++) {
            jobRows.add(addRenderableWidget(new JobRow(i, left + zones.rightX() + 2, top + 53 + i * 18, zones.rightWidth() - 6)));
        }
        int collectLeft = left + zones.rightX();
        collectButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.collect"),
                b -> PacketDistributor.sendToServer(ReplicatorActionPayload.collect()), collectLeft, top + HEIGHT - 24, zones.rightWidth(), 18));
        keysButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.codex.change_keys"),
                b -> minecraft.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, minecraft.options)),
                left + 6, top + HEIGHT - 24, 90, 18));
        // Left of Collect, which keeps its place on every view (the owner's answer of 2026-11-07): a third of the row before it each.
        int linksLeft = left + 6;
        int linkWidth = (collectLeft - 2 - linksLeft - 4) / 3;
        ponderButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.codex.ponder"),
                b -> codexLink(CodexView::ponder).ifPresent(CodexView::openPonder), linksLeft, top + HEIGHT - 24, linkWidth, 18));
        recipesButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.codex.recipes"),
                b -> codexLink(CodexView::recipes).ifPresent(RecipeViewer::showRecipes), linksLeft + linkWidth + 2, top + HEIGHT - 24, linkWidth, 18));
        usesButton = addRenderableWidget(KitButton.of(Component.translatable("replicator.void_reclaimer.codex.uses"),
                b -> codexLink(CodexView::uses).ifPresent(RecipeViewer::showUses), linksLeft + 2 * (linkWidth + 2), top + HEIGHT - 24, linkWidth, 18));
        // Which buttons show, before the first frame rather than a tick later: else every one of them flashes up on opening.
        tick();
    }

    /** The chosen Systems page's link that {@code link} picks, while Systems is open. */
    private java.util.Optional<net.minecraft.world.item.ItemStack> codexLink(
            java.util.function.Function<com.voidreclaimer.api.codex.CodexEntry, java.util.Optional<net.minecraft.world.item.ItemStack>> link) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !codexView() || codexPage != CodexView.Page.SYSTEMS) {
            return java.util.Optional.empty();
        }
        return codex.chosenPage(player.getData(ModAttachments.REPLICATOR)).flatMap(link);
    }

    /** The Codex's page {@code page}, remembered for the next time the tab opens. */
    private void openCodex(CodexView.Page page) {
        codex.stopEditing();
        codexPage = page;
        CodexView.open(page);
    }

    /** Whether the Codex is open on Systems or Controls, which {@link CodexView} draws, rather than the Journal. */
    private boolean codexView() {
        return tab == logsTab && codexPage != CodexView.Page.JOURNAL;
    }

    // ---- for JEI (see compat.jei): the screen's bounds and the item under the mouse --------------------------

    /** An item drawn on the screen and where, so a recipe viewer can look it up. */
    public record ItemHit(ItemStack stack, int x, int y, int width, int height) {}

    public int guiLeft() {
        return left - margin;
    }

    public int guiTop() {
        return top - margin;
    }

    public int guiWidth() {
        return panelW + 2 * margin;
    }

    public int guiHeight() {
        return HEIGHT + 2 * margin;
    }

    /**
     * The recipe result, queued job or output item under the mouse, or on the Body tab a part (UI 4.6c), or null. Locked recipes show no
     * item.
     */
    @Nullable
    public ItemHit itemAt(double mouseX, double mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && tab == bodyTab) {
            return bodyPanel.itemAt(mouseX, mouseY);
        }
        if (player == null || tab == logsTab) {
            // The Codex draws no queue or output: their places hold its own text.
            return null;
        }
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        if (tab < categoryTabs) {
            List<RecipeHolder<ReplicatorRecipe>> recipes = recipesForTab(data);
            for (int i = scroll; i < Math.min(recipes.size(), scroll + zones.rows()); i++) {
                ReplicatorRecipe recipe = recipes.get(i).value();
                int itemX = left + zones.listX() + 3;
                int itemY = top + zones.listTop() + (i - scroll) * ROW + 3;
                if (data.isUnlocked(recipe.milestone()) && inside(mouseX, mouseY, itemX, itemY, 16, 16)) {
                    return new ItemHit(recipe.result(), itemX, itemY, 16, 16);
                }
            }
        }
        int queueX = left + zones.rightX() + 4;
        if (selected != null && tab < categoryTabs && data.isUnlocked(selected.value().milestone())) {
            List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = selected.value().inputs();
            for (int i = 0; i < inputs.size(); i++) {
                int inputX = inputX(i);
                int inputY = inputY(i);
                ItemStack[] shown = inputs.get(i).getItems();
                if (shown.length > 0 && inside(mouseX, mouseY, inputX, inputY, 16, 16)) {
                    return new ItemHit(shown[0], inputX, inputY, 16, 16);
                }
            }
        }
        for (int i = 0; i < data.jobs().size(); i++) {
            int itemY = top + 54 + i * 18;
            if (inside(mouseX, mouseY, queueX, itemY, 16, 16)) {
                return new ItemHit(data.jobs().get(i).result(), queueX, itemY, 16, 16);
            }
        }
        for (int i = 0; i < Math.min(data.buffer().size(), ReplicatorData.BUFFER_SLOTS); i++) {
            int slotX = queueX + (i % 5) * 18;
            int slotY = outputSlotY(i);
            if (inside(mouseX, mouseY, slotX, slotY, 16, 16)) {
                return new ItemHit(data.buffer().get(i), slotX, slotY, 16, 16);
            }
        }
        return null;
    }

    /** The category tabs that hold a new design the player has not looked at yet. */
    private java.util.Set<Integer> newDesignTabs(LocalPlayer player, ReplicatorData data) {
        java.util.Set<Integer> tabs = new java.util.TreeSet<>();
        com.voidreclaimer.replicator.NewDesigns fresh = player.getData(ModAttachments.NEW_DESIGNS);
        if (!fresh.recipes().isEmpty() && minecraft.level != null) {
            for (RecipeHolder<ReplicatorRecipe> holder : minecraft.level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get())) {
                if (fresh.has(holder.id()) && data.isUnlocked(holder.value().milestone())) {
                    for (int i = 0; i < categoryTabs; i++) {
                        if (categories.get(i).key().equals(holder.value().category())) {
                            tabs.add(i);
                        }
                    }
                }
            }
        }
        return tabs;
    }

    /** Which tab of the one bar is open. */
    private int aiTab() {
        return tab == bodyTab ? AiTabs.BODY : tab == logsTab ? AiTabs.CODEX : AiTabs.REPLICATOR;
    }

    private void openAiTab(int index) {
        switch (AiTabs.route(index)) {
            // As the keys open it: the body's inventory from the server in survival, vanilla's creative one in creative (row n1203s-creative-inventory-tab).
            case INVENTORY -> com.voidreclaimer.client.input.ClientInventoryController.open(minecraft);
            case REPLICATOR -> selectTab(categoryTabs == 0 ? logsTab : Math.min(lastRecipeTab, categoryTabs - 1));
            case BODY -> selectTab(bodyTab);
            case CODEX -> selectTab(logsTab);
            case CONTROL -> minecraft.setScreen(new ControlScreen());
        }
    }

    private void selectTab(int index) {
        if (index < categoryTabs) {
            lastRecipeTab = index;
        }
        draggingBar = false;
        draggingLogText = false;
        sendSeen();
        tab = index;
        scroll = 0;
        selected = null;
    }

    /** Tells the server which new designs' rows were shown (docs/design/ui.md, "New designs"). */
    private void sendSeen() {
        if (shownNew.isEmpty() || minecraft == null || minecraft.getConnection() == null) {
            shownNew.clear();
            return;
        }
        List<ResourceLocation> seen = new ArrayList<>(shownNew);
        shownNew.clear();
        for (int from = 0; from < seen.size(); from += com.voidreclaimer.replicator.NewDesigns.MAX_SEEN) {
            PacketDistributor.sendToServer(new com.voidreclaimer.network.DesignsSeenPayload(
                    seen.subList(from, Math.min(seen.size(), from + com.voidreclaimer.replicator.NewDesigns.MAX_SEEN))));
        }
    }

    @Override
    public void removed() {
        sendSeen();
        AiTabs.closedOn(aiTab());
        super.removed();
    }

    private void replicate() {
        if (selected != null) {
            // A held Shift pays a recipe with two prices in dust alone, and keeps the parts it could have paid with (the owner's answer of 2026-11-16).
            PacketDistributor.sendToServer(paysDustAlone() ? ReplicatorActionPayload.queueDustOnly(selected.id()) : ReplicatorActionPayload.queue(selected.id()));
        }
    }

    /** Whether Replicate pays the dust alone now: a held Shift or the Dust only switch ({@link ProductionLayout#paysDustAlone}). */
    private boolean paysDustAlone() {
        return ProductionLayout.paysDustAlone(hasShiftDown(), dustSwitch);
    }

    private long spendableTick = Long.MIN_VALUE;
    private DustData spendable = DustData.EMPTY;

    /**
     * What the Replicator can pay from, as the server reads it: the body's store and the dust stores within {@code replicator.tankRange}
     * (row n1221b-tank-to-replicator), read once a tick from what the client was sent of them.
     */
    private DustData spendable(LocalPlayer player) {
        long now = player.level().getGameTime();
        if (now != spendableTick) {
            spendableTick = now;
            spendable = com.voidreclaimer.replicator.TankShares.pooled(player.getData(ModAttachments.DUST),
                    com.voidreclaimer.replicator.NearbyDust.around(player.level(), player.position()).stream().map(store -> store.source().held()).toList());
        }
        return spendable;
    }

    /** Whether the chosen design can be queued now: what the Replicate button and the Replicate key both ask. */
    private boolean canReplicate(LocalPlayer player, ReplicatorData data) {
        if (selected == null || !data.isUnlocked(selected.value().milestone()) || data.queueFull()) {
            return false;
        }
        com.voidreclaimer.replicator.ReplicatorPrices.Chosen price = pricing(selected.value(), player);
        return price.recipe().cost().canAfford(spendable(player)) && price.plan() != null;
    }

    /**
     * The price the Replicator would take for {@code recipe} from {@code player} now (the owner's answer of 2026-11-15, "One row with two
     * prices"): the cheaper of its two prices the body can pay, as the server decides it from the same dust and inventory.
     */
    private com.voidreclaimer.replicator.ReplicatorPrices.Chosen pricing(ReplicatorRecipe recipe, LocalPlayer player) {
        // A held Shift, or the Dust only switch, is the price Replicate will pay: the dust alone, for a recipe that has it.
        if (paysDustAlone()) {
            com.voidreclaimer.replicator.ReplicatorPrices.Chosen alone = com.voidreclaimer.replicator.ReplicatorPrices.dustAlone(recipe);
            if (alone != null) {
                return alone;
            }
        }
        com.voidreclaimer.replicator.CoreLinkPay.Row row = payRow(player);
        return com.voidreclaimer.replicator.ReplicatorPrices.choose(recipe, spendable(player), row.stacks(), row.inventory());
    }

    /** What the Replicator pays from, as the server reads it: the inventory, then the HUD Link a working core carries ({@code CoreLinkPay}). */
    private static com.voidreclaimer.replicator.CoreLinkPay.Row payRow(LocalPlayer player) {
        return com.voidreclaimer.replicator.CoreLinkPay.row(com.voidreclaimer.replicator.RecipeInputs.slots(player.getInventory()),
                com.voidreclaimer.body.HudLinks.working(com.voidreclaimer.body.Bodies.data(player)));
    }

    /** The line saying {@code recipe} takes the HUD Link from the core, or null when the price paid now does not. */
    @Nullable
    private String fromCoreLine(ReplicatorRecipe recipe) {
        var chosen = pricing(recipe, minecraft.player);
        boolean makesLink = recipe.results().stream().anyMatch(com.voidreclaimer.api.body.HudLink::isLink);
        return com.voidreclaimer.replicator.CoreLinkPay.lineKey(payRow(minecraft.player).takesCore(chosen.plan()), makesLink);
    }

    /** {@code recipe} as it would be paid now: its dust-only price as a recipe of its own when that is the price the body pays. */
    private ReplicatorRecipe priced(ReplicatorRecipe recipe) {
        return pricing(recipe, minecraft.player).recipe();
    }

    /**
     * Whether Collect would move nothing: there is output, no open slot is empty and none holds the same item with room. The inventory's own
     * two questions, which the body's locked rows already answer ({@code InventoryLockMixin}), so this agrees with what the server's add will do.
     */
    static boolean noRoomFor(net.minecraft.world.entity.player.Inventory inventory, List<ItemStack> output) {
        if (output.isEmpty() || inventory.getFreeSlot() != -1) {
            return false;
        }
        for (ItemStack stack : output) {
            if (inventory.getSlotWithRemainingSpace(stack) != -1) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.REPLICATOR_SCREEN_TICK, started);
    }

    private void tickTimed() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            onClose();
            return;
        }
        listed = null;
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        boolean recipeTab = tab < categoryTabs;
        replicateButton.visible = recipeTab;
        dustButton.visible = recipeTab;
        collectButton.visible = tab != bodyTab;
        keysButton.visible = tab == logsTab && codexPage == CodexView.Page.CONTROLS;
        ponderButton.visible = codexLink(CodexView::ponder).isPresent();
        recipesButton.visible = codexLink(CodexView::recipes).isPresent();
        usesButton.visible = codexLink(CodexView::uses).isPresent();
        assemblyButton.visible = tab == bodyTab;
        bodyPanel.show(tab == bodyTab);
        replicateButton.active = recipeTab && canReplicate(player, data);
        // A design with one price has nothing to switch.
        dustButton.active = recipeTab && selected != null && selected.value().dustOnly().isPresent();
        // With no room for any of it the button says so, where a press would do nothing and say nothing (n1122b-collect-full-says-so).
        boolean full = noRoomFor(player.getInventory(), data.buffer());
        collectButton.active = !data.buffer().isEmpty() && !full;
        collectButton.setMessage(Component.translatable(full ? "replicator.void_reclaimer.collect.full" : "replicator.void_reclaimer.collect"));
        for (KitButton chip : chips) {
            chip.visible = recipeTab;
        }
        search.visible = recipeTab;
        if (!recipeTab && search.isFocused()) {
            search.setFocused(false);
            setFocused(null);
        }
        int recipeCount = recipesForTab(data).size();
        for (RecipeRow row : rows) {
            row.visible = recipeTab && scroll + row.slot < recipeCount;
        }
        for (KitButton chip : codexChips) {
            chip.visible = tab == logsTab;
        }
        boolean onJournal = tab == logsTab && !codexView();
        List<LogRow> allLogs = onJournal ? logRows(data) : List.of();
        for (int i = 0; i < kindChips.size(); i++) {
            KitButton chip = kindChips.get(i);
            chip.visible = onJournal && journal.wide();
            if (chip.visible) {
                JournalKind kind = JournalKind.ALL.get(i);
                chip.setMessage(Component.translatable(kind.chip, JournalKind.count(allLogs, LogRow::kind, kind)));
            }
        }
        int logCount = onJournal ? JournalKind.shown(allLogs, LogRow::kind, journalKind, journal.wide()).size() : 0;
        for (JournalRow row : journalRows) {
            row.visible = onJournal && logScroll + row.slot < logCount;
        }
        int jobCount = recipeTab ? data.jobs().size() : 0;
        for (JobRow row : jobRows) {
            row.visible = row.index < jobCount;
        }
        if (getFocused() instanceof JobRow job && !job.visible) {
            // The last job was cancelled or made: the focus goes to the one above it, so the next Enter still has a job.
            setFocused(jobCount > 0 ? jobRows.get(Math.min(job.index, jobCount) - 1) : null);
        }
        tabsWithNew.clear();
        tabsWithNew.addAll(newDesignTabs(player, data));
    }

    // ---- rendering ----------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.REPLICATOR_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        if (tab < categoryTabs) {
            for (int i : tabsWithNew) {
                if (i < tabLefts.length) {
                    Kit.newDot(graphics, AiTabs.dotX(tabLefts[i], tabWidth), AiTabs.dotY(top + AiTabs.ROW_TOP));
                }
            }
        } else if (!tabsWithNew.isEmpty()) {
            // Away from the recipes, the bar's Replicator tab carries the dot.
            Kit.newDot(graphics, AiTabs.dotX(left + tabBar.x(AiTabs.REPLICATOR), tabBar.width(AiTabs.REPLICATOR)), AiTabs.dotY(top + AiTabs.TOP));
        }
        if (tab == bodyTab) {
            bodyPanel.render(graphics, player, mouseX, mouseY);
            preview.render(graphics, player, left - margin, top - margin, top + HEIGHT + margin);
            return;
        }
        if (tab < categoryTabs) {
            renderRecipes(graphics, player, data, mouseX, mouseY);
            renderQueue(graphics, data, mouseX, mouseY);
        } else if (codexView()) {
            codex.render(graphics, codexPage, data, mouseX, mouseY);
        } else {
            renderObjectives(graphics, mouseX, mouseY);
            renderLogs(graphics, data);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Vanilla's background call, inside the screen's render row: no blur, Kit's backdrop (timed apart below), then every mod's
        // ScreenEvent.BackgroundRendered listener (JEI draws its ingredient list there). The frame and boxes below are ours.
        long started = FrameCost.start();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.REPLICATOR_BACKGROUND, started);
        Kit.panel(graphics, left, top, panelW, HEIGHT, margin);
        if (tab == bodyTab) {
            // The tree column gets a pane too.
            Kit.pane(graphics, left + 4, top + 36, left + 6 + BodyPanel.TREE_WIDTH + 2, top + HEIGHT - 6);
            Kit.pane(graphics, left + 6 + BodyPanel.TREE_WIDTH + 4, top + 38, left + panelW - 6, top + HEIGHT - 6);
            return;
        }
        if (codexView()) {
            codex.renderBackground(graphics, codexPage);
            return;
        }
        if (tab == logsTab) {
            // The Journal's own panes: in the wide panel they were the Production's three, which its text did not line up with.
            for (int[] pane : journal.panes(panelW)) {
                Kit.pane(graphics, left + pane[0], top + pane[1], left + pane[2], top + pane[3]);
            }
            return;
        }
        Kit.pane(graphics, left + zones.listX(), top + zones.listTop(), left + zones.listX() + zones.listWidth(), top + zones.listBottom());
        Kit.pane(graphics, left + zones.detailX(), top + zones.detailTop(), left + zones.detailX() + zones.detailWidth(), top + zones.detailBottom());
        Kit.pane(graphics, left + zones.rightX(), top + 38, left + panelW - 6, top + HEIGHT - 28);
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // No blur behind our screens (the UI redo, row n1202k-ui-backdrop): the world shows through Kit's light tint. Vanilla's blur was
        // 12.8 of the Replicator's 15.0 ms a frame in the test client (perf row n1202i-replicator-skip-blur).
    }

    @Override
    protected void renderMenuBackground(GuiGraphics graphics) {
        // Kit's backdrop in place of vanilla's dark menu texture, timed alone inside the background row.
        long started = FrameCost.start();
        Kit.backdrop(graphics, width, height);
        FrameCost.end(FrameCost.REPLICATOR_BACKDROP, started);
    }

    private void renderRecipes(GuiGraphics graphics, LocalPlayer player, ReplicatorData data, int mouseX, int mouseY) {
        List<RecipeHolder<ReplicatorRecipe>> recipes = recipesForTab(data);
        DustData dust = spendable(player);
        int x = left + zones.listX();
        int y = top + zones.listTop();
        if (recipes.isEmpty()) {
            // Wrapped to the list's width: on one line it ran out over the next pane, as the Fabricator's did.
            graphics.drawWordWrap(font, emptyText(), x + 6, y + SearchElsewhere.NO_MATCH_TOP, zones.listWidth() - 12, Kit.DIM);
        }
        // The search looks through the open category only: under the rows, each other category with a match, and a click opens it.
        List<SearchElsewhere.Line> elsewhere = elsewhere(data, recipes.size());
        SearchElsewhere.Line pointed = SearchElsewhere.at(elsewhere, elsewhereWidths(elsewhere), mouseX - (x + 6), mouseY - y);
        for (SearchElsewhere.Line line : elsewhere) {
            graphics.drawString(font, elsewhereText(line).copy().withStyle(style -> style.withUnderlined(line == pointed)), x + 6, y + line.y(), Kit.ACCENT, false);
        }
        List<Component> costHover = null;
        Component rowHover = null;
        Component nameHover = null;
        com.voidreclaimer.replicator.NewDesigns fresh = player.getData(ModAttachments.NEW_DESIGNS);
        for (int i = scroll; i < Math.min(recipes.size(), scroll + zones.rows()); i++) {
            RecipeHolder<ReplicatorRecipe> holder = recipes.get(i);
            ReplicatorRecipe recipe = holder.value();
            int rowY = y + (i - scroll) * ROW;
            boolean unlocked = data.isUnlocked(recipe.milestone());
            if (holder.equals(selected)) {
                graphics.fill(x + 1, rowY + 1, x + zones.listWidth() - 1, rowY + ROW - 1, Kit.ROW_SELECTED);
            } else if (inside(mouseX, mouseY, x, rowY, zones.listWidth(), ROW)) {
                graphics.fill(x + 1, rowY + 1, x + zones.listWidth() - 1, rowY + ROW - 1, Kit.ROW);
            }
            Kit.slot(graphics, x + 2, rowY + 2, holder.equals(selected));
            if (i - scroll < rows.size() && rows.get(i - scroll).ringed()) {
                // Reached by Tab or the arrows: the AI's cyan round the row, as a kit button lights up.
                graphics.renderOutline(x, rowY, zones.listWidth(), ROW, Kit.ACCENT);
            }
            if (unlocked) {
                // A name wider than its row is cut with an ellipsis, its "+N" kept, and read whole in the tooltip.
                Component name = recipe.displayName();
                Component more = recipe.results().size() > 1 ? Component.literal(" +" + (recipe.results().size() - 1)).withColor(Kit.DIM) : null;
                int moreWidth = more == null ? 0 : font.width(more);
                boolean cutName = font.width(name) + moreWidth > zones.nameWidth();
                if (inside(mouseX, mouseY, x, rowY, zones.listWidth(), ROW)) {
                    rowHover = description(holder);
                    if (cutName) {
                        nameHover = more == null ? name : name.copy().append(more);
                    }
                }
                graphics.renderItem(recipe.result(), x + 3, rowY + 3);
                graphics.renderItemDecorations(font, recipe.result(), x + 3, rowY + 3);
                if (fresh.has(holder.id())) {
                    // Kept while the player looks; the server is told once the tab changes or the screen closes.
                    Kit.newDot(graphics, x + 1, rowY + 1);
                    shownNew.add(holder.id());
                }
                FormattedCharSequence shownName = fit(name, zones.nameWidth() - moreWidth);
                graphics.drawString(font, shownName, x + 24, rowY + 2, Kit.TEXT, false);
                if (more != null) {
                    graphics.drawString(font, more, x + 24 + font.width(shownName), rowY + 2, Kit.TEXT, false);
                }
                List<Component> hover = drawCost(graphics, priced(recipe), dust, x + 24, rowY + 12, mouseX, mouseY, zones.listWidth() - 28);
                if (hover != null) {
                    costHover = hover;
                }
            } else {
                graphics.drawString(font, "???", x + 11 - font.width("???") / 2, rowY + 7, Kit.DIM, false);
                // Two lines at most, where a name and its cost go; a longer hint ends in an ellipsis, is read in full in a tooltip, and
                // in the box under the list once the row is chosen.
                Component goal = Milestones.hint(minecraft.level.registryAccess(), recipe.milestone());
                List<FormattedText> hint = font.getSplitter().splitLines(goal, zones.listWidth() - 28, Style.EMPTY);
                for (int line = 0; line < Math.min(hint.size(), 2); line++) {
                    FormattedCharSequence text = line == 1 && hint.size() > 2
                            ? FormattedCharSequence.forward(withEllipsis(hint.get(line).getString(), zones.listWidth() - 28), Style.EMPTY)
                            : Language.getInstance().getVisualOrder(hint.get(line));
                    graphics.drawString(font, text, x + 24, (hint.size() > 1 ? rowY + 2 : rowY + 7) + line * 10, Kit.DIM, false);
                }
                if (hint.size() > 2 && inside(mouseX, mouseY, x, rowY, zones.listWidth(), ROW)) {
                    rowHover = goal;
                }
            }
        }
        Component detailHover = renderDetail(graphics, mouseX, mouseY);
        if (costHover != null) {
            graphics.renderComponentTooltip(font, costHover, mouseX, mouseY);
        } else if (rowHover != null || nameHover != null) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            if (nameHover != null) {
                tip.addAll(font.split(nameHover, 180));
            }
            if (rowHover != null) {
                tip.addAll(font.split(rowHover, 180));
            }
            graphics.renderTooltip(font, tip, mouseX, mouseY);
        } else if (detailHover != null) {
            graphics.renderTooltip(font, font.split(detailHover, 180), mouseX, mouseY);
        }
        Kit.scrollBar(graphics, barX(), designBar(recipes.size()), scroll, draggingBar);
    }

    /** A recipe's description: its own text, else the built-in line for it, else null. */
    @Nullable
    private Component description(RecipeHolder<ReplicatorRecipe> holder) {
        if (holder.value().description().isPresent()) {
            return holder.value().description().get();
        }
        String key = ReplicatorRecipe.descriptionKey(holder.id());
        return net.minecraft.client.resources.language.I18n.exists(key) ? Component.translatable(key) : null;
    }

    /**
     * The line saying what one placed block is, for a recipe whose first result is a block item of a namespace that has one
     * ({@link com.voidreclaimer.replicator.WhatItIs#key}), else null. Lang only; a recipe's own {@code description} is not touched.
     */
    @Nullable
    private Component whatItIs(RecipeHolder<ReplicatorRecipe> holder) {
        ItemStack result = holder.value().result();
        if (!(result.getItem() instanceof net.minecraft.world.item.BlockItem)) {
            return null;
        }
        String key = com.voidreclaimer.replicator.WhatItIs.key(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result.getItem()));
        return net.minecraft.client.resources.language.I18n.exists(key) ? Component.translatable(key) : null;
    }

    /** How many lines {@code text} wraps to in the detail box. */
    private int lineCount(Component text) {
        return font.getSplitter().splitLines(text, zones.detailWidth() - 12, Style.EMPTY).size();
    }

    /**
     * The selected recipe's name and description in the box under the list. A text longer than its lines ends in an ellipsis
     * ({@link CutLines}); returns the whole of the cut text under the mouse, for the tooltip, or null.
     */
    @Nullable
    /** An input's width under REQUIRED in the three-zone layout: three to a row. */
    private static final int WIDE_INPUT_WIDTH = 42;
    /** The dust price's line under REQUIRED. */
    private static final int COST_LINE = 13;

    /** Where the chosen design's input {@code i} is drawn: in one row low in the detail pane, or under REQUIRED, three to a row. */
    private int inputX(int i) {
        return zones.wide() ? left + zones.detailX() + 4 + (i % 3) * WIDE_INPUT_WIDTH : left + 10 + i * INPUT_WIDTH;
    }

    private int inputY(int i) {
        return zones.wide() ? top + zones.detailTop() + 3 + PaneHeader.HEIGHT + COST_LINE + (i / 3) * 18 : top + DETAIL_TOP + INPUT_ROW_TOP;
    }

    /** The detail pane's lines of text from {@code y} down to its bottom, or the two columns' fixed count. */
    private int detailLines(int y) {
        return zones.wide() ? Math.max(1, (top + zones.detailBottom() - 3 - y) / 9) : DETAIL_LINES;
    }

    private Component renderDetail(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + zones.detailX() + 4;
        int y = top + zones.detailTop() + 3;
        if (selected == null) {
            // Wrapped to the pane: in the three zones it ran on over the queue's header.
            for (FormattedCharSequence line : font.split(Component.translatable("replicator.void_reclaimer.select_hint"), zones.detailWidth() - 8)) {
                graphics.drawString(font, line, x, y, Kit.DIM, false);
                y += 9;
            }
            return null;
        }
        ReplicatorData data = minecraft.player.getData(ModAttachments.REPLICATOR);
        if (!data.isUnlocked(selected.value().milestone())) {
            Component hint = Milestones.hint(minecraft.level.registryAccess(), selected.value().milestone());
            return over(drawCut(graphics, hint, x, y, detailLines(y), Kit.DIM), x, y, mouseX, mouseY) ? hint : null;
        }
        Component hover = null;
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = selected.value().inputs();
        if (zones.wide()) {
            // REQUIRED first, as SE's Production does: the dust the body pays now, a short amount amber, then the parts with held/needed.
            int right = left + zones.detailX() + zones.detailWidth() - 4;
            PaneHeader.title(graphics, font, x, y, right, Component.translatable("replicator.void_reclaimer.required"));
            List<Component> cost = drawCost(graphics, priced(selected.value()), spendable(minecraft.player), x, y + PaneHeader.HEIGHT + 2,
                    mouseX, mouseY, right - x);
            if (cost != null && !cost.isEmpty()) {
                hover = cost.get(0);
            }
            y += PaneHeader.HEIGHT + COST_LINE + (inputs.isEmpty() ? 0 : ((inputs.size() + 2) / 3) * 18) + 3;
        }
        int room = zones.wide() ? detailLines(y) : inputs.isEmpty() ? DETAIL_LINES : INPUT_DETAIL_LINES;
        // Why it can't be queued, first and in caution amber (docs/design/ui.md, "Why not"); the description has the lines left.
        boolean plain = pricing(selected.value(), minecraft.player).dustOnly();
        Component why = whyNot(priced(selected.value()), data);
        if (plain) {
            // The recipe has components that would make it cheaper, and the body pays the dust alone: say so, and show them dim.
            // Wrapped to the pane: the three-zone layout's middle is narrower than the two columns' detail.
            int shown = drawCut(graphics, Component.translatable("replicator.void_reclaimer.two_prices"), x, y, 2, Kit.DIM).shown();
            y += shown * 9;
            room -= shown;
        } else if (selected.value().dustOnly().isPresent()) {
            // The body pays with the components: say how to pay the dust alone and keep them.
            int shown = drawCut(graphics, Component.translatable("replicator.void_reclaimer.shift_dust"), x, y, 2, Kit.DIM).shown();
            y += shown * 9;
            room -= shown;
        }
        String fromCore = plain ? null : fromCoreLine(selected.value());
        if (fromCore != null) {
            // The price takes the HUD Link fitted in the core (n1215l-idea-mk2-recipe-core): say so, as the HUD goes off with it.
            // Up to four lines, and the whole on hover: its point (the HUD goes off) is in its second half.
            Component line = Component.translatable(fromCore);
            CutLines cut = drawCut(graphics, line, x, y, FROM_CORE_LINES, Kit.DIM);
            if (over(cut, x, y, mouseX, mouseY)) {
                hover = line;
            }
            y += cut.shown() * 9;
            room -= cut.shown();
        }
        if (why != null) {
            CutLines cut = drawCut(graphics, why, x, y, WHY_LINES, Kit.CAUTION);
            if (over(cut, x, y, mouseX, mouseY)) {
                hover = why;
            }
            y += cut.shown() * 9;
            room -= cut.shown();
        }
        Component text = description(selected);
        Component what = whatItIs(selected);
        if (what != null && text != null) {
            // Under the line saying what the block is, the description leaves out the opening it repeats of it (n1219b-idea-detail-box-repeat);
            // the design row's tooltip keeps it whole.
            String whole = text.getString();
            String cut = com.voidreclaimer.replicator.WhatItIs.unrepeated(what.getString(), whole);
            text = cut.isEmpty() ? null : cut.equals(whole) ? text : Component.literal(cut);
        }
        int colour = Kit.TEXT;
        if (what != null) {
            // A block: the line saying what one placed block is comes first and takes the lines it needs; the description (what a craft
            // makes, the design row's tooltip too) is dim under it, and only when two lines or more are left (CutLines.share).
            CutLines.Share share = CutLines.share(room, lineCount(what), text == null ? 0 : lineCount(text));
            if (share.first() > 0) {
                CutLines cut = drawCut(graphics, what, x, y, share.first(), Kit.TEXT);
                if (over(cut, x, y, mouseX, mouseY)) {
                    hover = what;
                }
                y += cut.shown() * 9;
                room -= cut.shown();
                colour = Kit.DIM;
                if (share.second() == 0) {
                    text = null;
                }
            }
        }
        if (text != null && over(drawCut(graphics, text, x, y, room, colour), x, y, mouseX, mouseY)) {
            hover = text;
        }
        // What the job takes from the inventory, with how many are held: red when short.
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack[] shown = inputs.get(i).getItems();
            if (shown.length == 0) {
                continue;
            }
            int inputX = inputX(i);
            int inputY = inputY(i);
            int needed = inputs.get(i).count();
            // A HUD Link fitted in a working core counts as held: the Replicator takes it from there when the inventory has none.
            int held = com.voidreclaimer.replicator.RecipeInputs.held(payRow(minecraft.player).stacks(), inputs.get(i));
            Kit.slot(graphics, inputX - 1, inputY - 1, false);
            graphics.renderItem(shown[0], inputX, inputY);
            graphics.drawString(font, held + "/" + needed, inputX + 18, inputY + 4, plain ? Kit.DIM : held >= needed ? Kit.TEXT : Kit.CAUTION, false);
        }
        return hover;
    }

    /**
     * Draws {@code text} wrapped to the detail box in at most {@code room} lines from (x, y), the last line shown ending in an ellipsis
     * when the text is longer.
     */
    private CutLines drawCut(GuiGraphics graphics, Component text, int x, int y, int room, int colour) {
        int width = zones.detailWidth() - 12;
        List<FormattedText> lines = font.getSplitter().splitLines(text, width, Style.EMPTY);
        CutLines cut = CutLines.of(lines.size(), room);
        for (int i = 0; i < cut.shown(); i++) {
            FormattedCharSequence line = cut.cut() && i == cut.shown() - 1
                    ? FormattedCharSequence.forward(withEllipsis(lines.get(i).getString(), width), Style.EMPTY)
                    : Language.getInstance().getVisualOrder(lines.get(i));
            graphics.drawString(font, line, x, y + i * 9, colour, false);
        }
        return cut;
    }

    /** Whether the mouse is over the lines of a cut text drawn at (x, y), so its tooltip shows it whole. */
    private boolean over(CutLines cut, int x, int y, int mouseX, int mouseY) {
        return cut.cut() && cut.shown() > 0 && inside(mouseX, mouseY, x, y, zones.detailWidth() - 12, cut.shown() * 9);
    }

    /** Why {@code recipe} can't be queued now, or null when it can ({@link com.voidreclaimer.replicator.WhyNot}). */
    @Nullable
    private Component whyNot(ReplicatorRecipe recipe, ReplicatorData data) {
        var access = minecraft.level.registryAccess();
        var slots = payRow(minecraft.player).stacks();
        List<com.voidreclaimer.replicator.WhyNot.ItemShort> items = new ArrayList<>();
        for (var input : recipe.inputs()) {
            ItemStack[] shown = input.getItems();
            int missing = input.count() - com.voidreclaimer.replicator.RecipeInputs.held(slots, input);
            if (missing > 0 && shown.length > 0) {
                items.add(new com.voidreclaimer.replicator.WhyNot.ItemShort(shown[0].getHoverName(), missing));
            }
        }
        return com.voidreclaimer.replicator.WhyNot.of(data.queueFull(), recipe.cost(), DustKinds.ordered(access, recipe.cost().amounts().keySet()),
                spendable(minecraft.player), DustData.capacity(minecraft.player), kind -> DustKinds.name(access, kind), items).orElse(null);
    }

    /**
     * Draws a recipe's price as an icon and an amount per dust kind, red when not affordable, then the time ("[icon]10 [icon]15 · 20s").
     * Returns the tooltip (name, held and needed) for the icon under the mouse, or null.
     */
    @Nullable
    private List<Component> drawCost(GuiGraphics graphics, ReplicatorRecipe recipe, DustData dust, int x, int y, int mouseX, int mouseY, int room) {
        var access = minecraft.level.registryAccess();
        List<Component> hover = null;
        int cx = x;
        // A big price tightens up to stay in its row.
        int wide = font.width(costTime(recipe, true));
        for (ResourceLocation kind : recipe.cost().amounts().keySet()) {
            wide += DustIcons.SIZE + 1 + font.width(Integer.toString(Mth.ceil(recipe.cost().get(kind)))) + COST_GAP;
        }
        boolean tight = wide > room;
        for (ResourceLocation kind : DustKinds.ordered(access, recipe.cost().amounts().keySet())) {
            float amount = recipe.cost().get(kind);
            boolean affordable = dust.get(kind) + 1.0E-4f >= amount;
            String number = Integer.toString(Mth.ceil(amount));
            int width = DustIcons.SIZE + 1 + font.width(number);
            DustIcons.draw(graphics, access, kind, cx, y, 1f);
            graphics.drawString(font, number, cx + DustIcons.SIZE + 1, y + 1, affordable ? Kit.TEXT : Kit.CAUTION, false);
            if (inside(mouseX, mouseY, cx, y - 1, width, DustIcons.SIZE + 2)) {
                hover = List.of(Component.translatable("replicator.void_reclaimer.cost_tooltip", DustKinds.name(access, kind),
                        Mth.floor(dust.get(kind)), Mth.ceil(amount)));
            }
            cx += width + (tight ? TIGHT_COST_GAP : COST_GAP);
        }
        graphics.drawString(font, Component.literal(costTime(recipe, !tight)).withColor(Kit.DIM),
                cx, y + 1, Kit.TEXT, false);
        return hover;
    }

    private static String costTime(ReplicatorRecipe recipe, boolean dot) {
        return (dot ? "· " : "") + Mth.ceil(recipe.ticks() / 20f) + "s";
    }

    /**
     * The Objectives, at the top of the Codex's Journal (the owner's answers of 2026-11-04): the next three milestones, each with its title and
     * numbers, its hint (whole in a tooltip), and a bar. The server works them out and sends them ({@link ClientObjectives}).
     */
    private void renderObjectives(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + journal.objectivesX();
        int y = top + journal.objectivesTop();
        int width = journal.objectivesWidth();
        if (journal.headerY() >= 0) {
            PaneHeader.title(graphics, font, x, top + journal.headerY(), x + width, Component.translatable("replicator.void_reclaimer.journal.objectives"));
        }
        var objectives = ClientObjectives.current();
        if (objectives.isEmpty()) {
            // Wrapped to the box: one line ran on into the details beside it.
            List<FormattedCharSequence> lines = font.split(Component.translatable("replicator.void_reclaimer.no_objectives"), width - 2);
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(font, lines.get(i), x + 2, y + 2 + i * 10, Kit.DIM, false);
            }
            return;
        }
        List<FormattedCharSequence> tooltip = null;
        ObjectiveRows rows = ObjectiveRows.of(objectives.size(), 1, journal.wide());
        for (int i = 0; i < objectives.size(); i++) {
            var objective = objectives.get(i);
            // The first objective, the one being worked on, has its hint on two lines where one cuts it (the owner's answer of
            // 2026-11-24, n1124d-journal-hint-cut); the box is no taller, so the last row then gives up its hint (ObjectiveRows).
            List<FormattedText> firstHint = i == 0 ? font.getSplitter().splitLines(objective.hint(), width, Style.EMPTY) : List.of();
            if (i == 0) {
                rows = ObjectiveRows.of(objectives.size(), firstHint.size(), journal.wide());
            }
            int rowY = y + rows.top(i);
            String percent = Math.round(Mth.clamp(objective.share(), 0f, 1f) * 100f) + "%";
            graphics.drawString(font, font.plainSubstrByWidth(objective.title().getString(), width - font.width(percent) - 6), x, rowY, Kit.ACCENT, false);
            graphics.drawString(font, percent, x + width - font.width(percent), rowY, Kit.DIM, false);
            graphics.drawString(font, cut(objective.line().getString(), width), x, rowY + 10, Kit.TEXT, false);
            for (int line = 0; line < rows.hintLines(i); line++) {
                String text = i == 0 && rows.hintLines(0) == 2
                        ? (line == 1 && firstHint.size() > 2 ? withEllipsis(firstHint.get(1).getString(), width) : firstHint.get(line).getString())
                        : cut(objective.hint().getString(), width);
                graphics.drawString(font, text, x, rowY + 20 + line * ObjectiveRows.LINE, Kit.DIM, false);
            }
            int barY = rowY + rows.bar(i);
            graphics.fill(x, barY, x + width, barY + 3, Kit.OUTLINE);
            graphics.fill(x, barY, x + Math.round(width * Mth.clamp(objective.share(), 0f, 1f)), barY + 3, Kit.CYAN);
            if (inside(mouseX, mouseY, x, rowY, width, rows.bar(i) + 1)) {
                tooltip = new java.util.ArrayList<>();
                tooltip.add(objective.title().getVisualOrderText());
                tooltip.addAll(font.split(objective.hint(), 200));
                tooltip.add(Component.literal(objective.line().getString() + "  (" + Math.round(objective.share() * 100f) + "%)").withColor(Kit.TEXT).getVisualOrderText());
            }
        }
        if (tooltip != null) {
            graphics.renderTooltip(font, tooltip, mouseX, mouseY);
        }
    }

    /** {@code text} cut to {@code width}, with an ellipsis where it was cut. */
    private String cut(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    /** {@code name} within {@code width}: itself, or its start with an ellipsis where it was cut, its style kept. */
    private FormattedCharSequence fit(Component name, int width) {
        if (font.width(name) <= width) {
            return name.getVisualOrderText();
        }
        FormattedText head = font.substrByWidth(name, Math.max(0, width - font.width("...")));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, FormattedText.of("...")));
    }

    /** {@code text} and an ellipsis after it, its end cut to leave the ellipsis room within {@code width}. */
    private String withEllipsis(String text, int width) {
        int dots = font.width("...");
        return (font.width(text) + dots <= width ? text : font.plainSubstrByWidth(text, width - dots)) + "...";
    }

    /**
     * A row of the Logs list: a milestone's log, a hint the player has seen (docs/design/ui.md, "Hints"), or a system that came online
     * ("Systems online"), kept to read again. Its {@code title} says which ("Hint: ..."), for the reader and the narrow list of all three;
     * its {@code name} is the bare name, for the wide list, whose chip already says the kind.
     */
    private record LogRow(Component title, Component name, Component text, JournalKind kind) {}

    /** The log text's width: its column less the text's scroll bar and a gap, so a bar showing never rewraps it. */
    private int logTextWidth() {
        return journal.textWidth();
    }

    /** The open log's text bar: from under its title to the text's foot, a line every 10 px. */
    private ScrollBar logTextBar(LogRow log, int lines) {
        int textTop = top + journal.textTop() + font.split(log.title(), logTextWidth()).size() * 10 + 3;
        int rows = Math.max(1, (top + journal.textBottom() - 10 - textTop) / 10 + 1);
        return new ScrollBar(textTop, rows * 10, rows, lines);
    }

    private int logTextBarX() {
        return left + journal.textBarX();
    }

    /** The rows the Journal's list shows: one kind in the wide panel, all of them in the narrow one. */
    private List<LogRow> shownLogs(ReplicatorData data) {
        return JournalKind.shown(logRows(data), LogRow::kind, journalKind, journal.wide());
    }

    /** A kind chip pressed: its rows, the newest open. */
    private void selectKind(JournalKind kind) {
        journalKind = kind;
        journalKindPicked = true;
        selectedLog = -1;
        logScroll = 0;
        logTextOf = -1;
    }

    /** The open log and its text's bar, or null with no log open. */
    @Nullable
    private ScrollBar openLogTextBar(ReplicatorData data) {
        List<LogRow> logs = shownLogs(data);
        if (selectedLog < 0 || selectedLog >= logs.size()) {
            return null;
        }
        LogRow log = logs.get(selectedLog);
        return logTextBar(log, font.split(log.text(), logTextWidth()).size());
    }

    /**
     * The milestones' logs in the order they were reached, then the hints seen and the systems that came online as one timeline
     * ({@link JournalOrder}): those from before times were saved first, hints then systems, as it always read.
     */
    private List<LogRow> logRows(ReplicatorData data) {
        var access = minecraft.level.registryAccess();
        List<LogRow> rows = new ArrayList<>();
        for (ResourceKey<Milestone> log : data.unlocked()) {
            Component title = Milestones.logTitle(access, log);
            rows.add(new LogRow(title, title, Milestones.logText(access, log), JournalKind.LOGS));
        }
        record Timed(long time, LogRow row) {}
        List<Timed> timed = new ArrayList<>();
        var hints = access.registry(com.voidreclaimer.api.VoidReclaimerRegistries.HINT).orElse(null);
        if (hints != null && minecraft.player != null) {
            com.voidreclaimer.hint.HintData seen = minecraft.player.getData(ModAttachments.HINTS);
            for (ResourceLocation id : seen.seen()) {
                com.voidreclaimer.api.hint.Hint hint = hints.get(id);
                if (hint != null) {
                    timed.add(new Timed(seen.time(id), new LogRow(Component.translatable("replicator.void_reclaimer.hint_log", hint.title(id)), hint.title(id),
                            hint.text(id), JournalKind.HINTS)));
                }
            }
        }
        if (minecraft.player != null) {
            for (com.voidreclaimer.body.OnlineSystems.Entry entry : minecraft.player.getData(ModAttachments.ONLINE_SYSTEMS).online()) {
                com.voidreclaimer.client.hud.BootLayer.Row online = com.voidreclaimer.client.hud.BootLayer.row(access, entry);
                if (online != null) {
                    timed.add(new Timed(entry.time(), new LogRow(Component.translatable("replicator.void_reclaimer.online_log", online.name()), online.name(),
                            online.text(), JournalKind.SYSTEMS)));
                }
            }
        }
        for (Timed row : JournalOrder.byTime(timed, Timed::time)) {
            rows.add(row.row());
        }
        return rows;
    }

    /** The logs reached so far and the hints seen, in the lower box, and the chosen one's text in the right column. */
    private void renderLogs(GuiGraphics graphics, ReplicatorData data) {
        int x = left + journal.listX();
        int y = top + journal.listTop();
        int rowsShown = journal.rows();
        int rowWidth = journal.listWidth();
        if (selectedLog < 0 && journal.wide()) {
            // Opened on a kind with nothing yet (a new player has hints before any log): the first kind that has entries.
            journalKind = JournalKind.opening(logRows(data), LogRow::kind, journalKind, journalKindPicked);
        }
        List<LogRow> logs = shownLogs(data);
        if (logs.isEmpty()) {
            String empty = journal.wide() ? journalKind.empty : "replicator.void_reclaimer.no_logs";
            List<FormattedCharSequence> lines = font.split(Component.translatable(empty), rowWidth - 12);
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(font, lines.get(i), x + 6, y + 3 + i * 10, Kit.DIM, false);
            }
            return;
        }
        int furthest = Math.max(0, logs.size() - rowsShown);
        if (selectedLog < 0) {
            // The newest milestone's log, which a toast sends the player to read; in the narrow list the hints seen are below it. Each
            // wide list is one kind, its newest last.
            selectedLog = journal.wide() || data.unlocked().isEmpty() ? logs.size() - 1 : data.unlocked().size() - 1;
            logScroll = selectedLog - rowsShown + 1;
        }
        selectedLog = Mth.clamp(selectedLog, 0, logs.size() - 1);
        logScroll = Mth.clamp(logScroll, 0, furthest);
        for (int i = logScroll; i < Math.min(logs.size(), logScroll + rowsShown); i++) {
            int rowY = y + (i - logScroll) * JournalLayout.ROW;
            if (i - logScroll < journalRows.size() && journalRows.get(i - logScroll).ringed()) {
                // Reached by Tab or the arrows, as a recipe row is.
                graphics.renderOutline(x, rowY, rowWidth, JournalLayout.ROW, Kit.ACCENT);
            }
            // The wide list is one kind, named on its chip, so its rows drop the "Hint:" and "Online:" the narrow list needs.
            Component label = journal.wide() ? logs.get(i).name() : logs.get(i).title();
            graphics.drawString(font, cut(label.getString(), rowWidth - 8), x + 4, rowY + 2, i == selectedLog ? Kit.ACCENT : Kit.TEXT, false);
        }
        Kit.scrollBar(graphics, barX(), logBar(logs.size()), logScroll, draggingBar);
        LogRow log = logs.get(selectedLog);
        if (logTextOf != selectedLog) {
            logTextOf = selectedLog;
            logTextScroll = 0;
        }
        int textX = left + journal.textX();
        int textY = top + journal.textTop();
        for (FormattedCharSequence line : font.split(log.title(), logTextWidth())) {
            graphics.drawString(font, line, textX, textY, Kit.ACCENT, false);
            textY += 10;
        }
        // The title stays put and the text under it scrolls, with the wheel or its bar: the first log was cut off mid-sentence.
        List<FormattedCharSequence> lines = font.split(log.text(), logTextWidth());
        ScrollBar bar = logTextBar(log, lines.size());
        logTextScroll = Mth.clamp(logTextScroll, 0, bar.furthest());
        for (int i = logTextScroll; i < Math.min(lines.size(), logTextScroll + bar.visible()); i++) {
            graphics.drawString(font, lines.get(i), textX, bar.top() + (i - logTextScroll) * 10, Kit.TEXT, false);
        }
        Kit.scrollBar(graphics, logTextBarX(), bar, logTextScroll, draggingLogText);
    }

    /** The output pane's header row: two rows of slots under it fill the pane to its bottom. */
    private int outputTop() {
        return top + HEIGHT - 28 - 49;
    }

    /** Where output slot {@code i}'s item is drawn, under the header: five to a row. */
    private int outputSlotY(int i) {
        return outputTop() + PaneHeader.HEIGHT + 1 + (i / 5) * 18;
    }

    private void renderQueue(GuiGraphics graphics, ReplicatorData data, int mouseX, int mouseY) {
        int x = left + zones.rightX() + 4;
        int y = top + 42;
        int width = zones.rightWidth() - 8;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !Energy.canPowerSystems(player)) {
            // The queue is what low power pauses, so its header says so, red, in place of its name (row n1203j-da-room-paused); a
            // translation too long for the header is cut with "..." and read whole under the mouse.
            Component paused = Component.translatable("replicator.void_reclaimer.paused");
            boolean cut = PaneHeader.draw(graphics, font, x, y, x + width, paused, Kit.CRITICAL, data.jobs().size(), ReplicatorData.MAX_JOBS);
            if (cut && inside(mouseX, mouseY, x, y, width, PaneHeader.HEIGHT)) {
                setTooltipForNextRenderPass(font.split(paused, 180));
            }
        } else {
            PaneHeader.draw(graphics, font, x, y, x + width, Component.translatable("replicator.void_reclaimer.queue"), data.jobs().size(),
                    ReplicatorData.MAX_JOBS);
        }
        y += PaneHeader.HEIGHT;
        // The dragged job where it is now, by its id: a queue that moved on during the drag shades and lifts that job, not the next one.
        int dragAt = dragFrom >= 0 && dragJob != null ? ReplicatorLogic.named(data.jobs(), dragFrom, dragJob.recipe(), dragJob.id()) : -1;
        if (dragAt < 0) {
            dragFrom = -1;
            dragJob = null;
        }
        int dropAt = dragAt >= 0 ? dropIndex(mouseY, data.jobs().size()) : -1;
        for (int i = 0; i < data.jobs().size(); i++) {
            ReplicatorJob job = data.jobs().get(i);
            if (i == dragAt) {
                graphics.fill(x - 2, y - 1, x + width, y + 16, 0x66000000);
            }
            if (dropAt == i && dropAt != dragAt) {
                int lineY = dropAt > dragAt ? y + 17 : y - 1;
                graphics.fill(x - 2, lineY, x + width, lineY + 1, Kit.ACCENT);
            }
            boolean ringed = i < jobRows.size() && jobRows.get(i).ringed();
            if (ringed) {
                // Reached by Tab or the arrows, as a recipe row is; its "x" lights, as Enter cancels it.
                graphics.renderOutline(x - 2, y - 1, width + 2, 18, Kit.ACCENT);
            }
            Kit.slot(graphics, x - 1, y - 1, i == 0);
            int barX = x + 20;
            int barWidth = width - 32;
            if (job.unreadable()) {
                // Nothing it makes could be read back: it waits behind the others for its mod (i146), or, making nothing at all, is given back.
                graphics.drawString(font, "?", x + 5, y + 4, Kit.CRITICAL, false);
                // Kept clear of the cancel "x": on two lines when it is too wide for one, cut only past that.
                List<FormattedCharSequence> lines = font.split(Component.translatable("replicator.void_reclaimer.unreadable"), barWidth - 2);
                if (lines.size() == 1) {
                    graphics.drawString(font, lines.get(0), barX, y + 4, Kit.CRITICAL, false);
                } else {
                    graphics.drawString(font, lines.get(0), barX, y, Kit.CRITICAL, false);
                    graphics.drawString(font, lines.get(1), barX, y + 9, Kit.CRITICAL, false);
                }
            } else {
                graphics.renderItem(job.result(), x, y);
                graphics.renderItemDecorations(font, job.result(), x, y);
                graphics.fill(barX, y + 6, barX + barWidth, y + 10, Kit.OUTLINE);
                graphics.fill(barX, y + 6, barX + Math.round(barWidth * job.fraction()), y + 10, i == 0 ? Kit.CYAN : Kit.CYAN_DIM);
            }
            int cancelX = x + width - 10;
            boolean hover = inside(mouseX, mouseY, cancelX, y + 2, 10, 12);
            graphics.drawString(font, "x", cancelX + 2, y + 4, hover || ringed ? Kit.CAUTION : Kit.DIM, false);
            y += 18;
        }
        if (dragAt >= 0) {
            graphics.renderItem(data.jobs().get(dragAt).result(), mouseX - 8, mouseY - 8);
        } else if (data.jobs().size() > 2) {
            // Under the last job: beside the title it ran out of the panel. Five jobs still leave a line above the output.
            graphics.drawString(font, cut(Component.translatable("replicator.void_reclaimer.drag_hint").getString(), width), x, y + 1, Kit.DIM, false);
        }
        List<ItemStack> buffer = data.buffer();
        // A cancel with a full inventory can go past the slots: the count then reads past the capacity, in red. Collect still takes them all.
        PaneHeader.draw(graphics, font, x, outputTop(), x + width, Component.translatable("replicator.void_reclaimer.output"), buffer.size(),
                ReplicatorData.BUFFER_SLOTS);
        for (int i = 0; i < ReplicatorData.BUFFER_SLOTS; i++) {
            int slotX = x + (i % 5) * 18;
            int slotY = outputSlotY(i);
            Kit.slot(graphics, slotX - 1, slotY - 1, false);
            if (i < buffer.size()) {
                graphics.renderItem(buffer.get(i), slotX, slotY);
                graphics.renderItemDecorations(font, buffer.get(i), slotX, slotY);
            }
        }
    }

    // ---- input --------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Controls waiting for a key takes every mouse button first, over the tabs and buttons too, as vanilla's key binds screen does.
        if (codexView() && codex.mouseBinds(codexPage, button)) {
            return true;
        }
        // A click anywhere but the search box ends typing, so R and the inventory key work again.
        if (search.isFocused() && !search.isMouseOver(mouseX, mouseY)) {
            search.setFocused(false);
            setFocused(null);
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        if (tab == bodyTab) {
            return preview.press(left - margin, top - margin, top + HEIGHT + margin, mouseX, mouseY) || bodyPanel.mouseClicked(player, mouseX, mouseY);
        }
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        if (codexView()) {
            return codex.mouseClicked(codexPage, data, mouseX, mouseY, button);
        }
        int x = left + zones.listX();
        int y = top + zones.listTop();
        if (pressBar(mouseX, mouseY, data)) {
            return true;
        }
        if (tab < categoryTabs) {
            List<RecipeHolder<ReplicatorRecipe>> recipes = recipesForTab(data);
            List<SearchElsewhere.Line> elsewhere = elsewhere(data, recipes.size());
            SearchElsewhere.Line line = SearchElsewhere.at(elsewhere, elsewhereWidths(elsewhere), mouseX - (x + 6), mouseY - y);
            if (line != null) {
                // The search stays typed, so the category opens on what it found there.
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                selectTab(line.tab());
                return true;
            }
            for (int i = scroll; i < Math.min(recipes.size(), scroll + zones.rows()); i++) {
                if (inside(mouseX, mouseY, x, y + (i - scroll) * ROW, zones.listWidth(), ROW)) {
                    selected = recipes.get(i);
                    return true;
                }
            }
        } else {
            ScrollBar textBar = tab == logsTab ? openLogTextBar(data) : null;
            if (textBar != null && textBar.needed() && inside(mouseX, mouseY, logTextBarX() - 2, textBar.top(), Kit.SCROLL_BAR + 4, textBar.height())) {
                grab = textBar.onThumb(mouseY, logTextScroll) ? mouseY - textBar.thumbTop(logTextScroll) : textBar.thumbHeight() / 2.0;
                draggingLogText = true;
                logTextScroll = textBar.offsetAt(mouseY, grab);
                return true;
            }
            for (int i = logScroll; i < Math.min(shownLogs(data).size(), logScroll + journal.rows()); i++) {
                if (inside(mouseX, mouseY, left + journal.listX(), top + journal.listTop() + (i - logScroll) * JournalLayout.ROW, journal.listWidth(),
                        JournalLayout.ROW)) {
                    selectedLog = i;
                    return true;
                }
            }
            // The Codex shows no queue, so nothing there cancels or moves a job.
            return false;
        }
        int queueX = left + zones.rightX() + 4;
        int width = zones.rightWidth() - 8;
        int rowY = top + 54;
        for (int i = 0; i < data.jobs().size(); i++) {
            if (inside(mouseX, mouseY, queueX + width - 10, rowY + 2, 10, 12)) {
                sendCancel(i, data.jobs().get(i));
                return true;
            }
            rowY += 18;
        }
        // Waiting jobs can be dragged to a new place; the running job (0) stays put.
        rowY = top + 54;
        for (int i = 0; i < data.jobs().size(); i++) {
            if (i >= 1 && inside(mouseX, mouseY, queueX, rowY, width - 12, 16)) {
                dragFrom = i;
                dragJob = data.jobs().get(i);
                return true;
            }
            rowY += 18;
        }
        return false;
    }

    // ---- scroll bars: the design list's and the log list's, in the gap right of the list (docs/design/ui.md, "Scroll bars") ----

    private ScrollBar designBar(int rows) {
        return new ScrollBar(top + zones.listTop(), zones.rows() * ROW, zones.rows(), rows);
    }

    private ScrollBar logBar(int rows) {
        return new ScrollBar(top + journal.listTop(), journal.rows() * JournalLayout.ROW, journal.rows(), rows);
    }

    /** The bar's left edge, in the middle of the gap right of the open list (8 px, or 6 in the three-zone layout's design list). */
    private int barX() {
        return barGapLeft() + (barGap() - Kit.SCROLL_BAR) / 2;
    }

    /** Where the gap right of the open list starts: the Journal's list as its own layout puts it, else the design list. */
    private int barGapLeft() {
        return tab == logsTab ? left + journal.listX() + journal.listWidth() : left + zones.listX() + zones.listWidth();
    }

    private int barGap() {
        return tab == logsTab ? journal.barGap() : zones.barGap();
    }

    /** A press in the gap beside the open list: on the thumb it holds the thumb where pressed; on the track the thumb's middle jumps there. */
    private boolean pressBar(double mouseX, double mouseY, ReplicatorData data) {
        if (tab != logsTab && tab >= categoryTabs) {
            return false;
        }
        boolean logs = tab == logsTab;
        ScrollBar bar = logs ? logBar(shownLogs(data).size()) : designBar(recipesForTab(data).size());
        if (!bar.needed() || !inside(mouseX, mouseY, barGapLeft(), bar.top(), barGap(), bar.height())) {
            return false;
        }
        int offset = logs ? logScroll : scroll;
        grab = bar.onThumb(mouseY, offset) ? mouseY - bar.thumbTop(offset) : bar.thumbHeight() / 2.0;
        draggingBar = true;
        dragBar(mouseY, data);
        return true;
    }

    private void dragBar(double mouseY, ReplicatorData data) {
        if (tab == logsTab) {
            logScroll = logBar(shownLogs(data).size()).offsetAt(mouseY, grab);
        } else {
            scroll = designBar(recipesForTab(data).size()).offsetAt(mouseY, grab);
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (draggingBar && player != null) {
            dragBar(mouseY, player.getData(ModAttachments.REPLICATOR));
            return true;
        }
        if (draggingLogText && player != null) {
            ScrollBar textBar = openLogTextBar(player.getData(ModAttachments.REPLICATOR));
            if (textBar != null) {
                logTextScroll = textBar.offsetAt(mouseY, grab);
            }
            return true;
        }
        if (codex.dragging() && player != null) {
            return codex.mouseDragged(codexPage, player.getData(ModAttachments.REPLICATOR), mouseY);
        }
        return preview.drag(dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        preview.release();
        if (codex.mouseReleased()) {
            return true;
        }
        if (draggingBar || draggingLogText) {
            draggingBar = false;
            draggingLogText = false;
            return true;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (dragFrom >= 0 && player != null) {
            List<ReplicatorJob> jobs = player.getData(ModAttachments.REPLICATOR).jobs();
            int target = dropIndex(mouseY, jobs.size());
            // Sent from where the job is now in this queue, not where the drag began, so the server counts a queue that moved on once.
            int from = dragJob == null ? -1 : ReplicatorLogic.dragged(jobs, dragFrom, dragJob, target);
            if (from >= 0) {
                PacketDistributor.sendToServer(ReplicatorActionPayload.move(from, target, dragJob));
            }
            dragFrom = -1;
            dragJob = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** The queue place under a mouse height, never in front of the running job. */
    private int dropIndex(double mouseY, int size) {
        return Mth.clamp((int) Math.floor((mouseY - (top + 54)) / 18.0), 1, Math.max(1, size - 1));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && tab == bodyTab) {
            return preview.scroll(left - margin, top - margin, top + HEIGHT + margin, mouseX, mouseY, scrollY) || bodyPanel.mouseScrolled(player, scrollY);
        }
        if (player != null && tab < categoryTabs) {
            int max = Math.max(0, recipesForTab(player.getData(ModAttachments.REPLICATOR)).size() - zones.rows());
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        if (player != null && codexView()) {
            return codex.mouseScrolled(codexPage, player.getData(ModAttachments.REPLICATOR), mouseX, mouseY, scrollY);
        }
        if (player != null && tab == logsTab && journal.overText(mouseX - left, mouseY - top)) {
            // Over the open log's text: right of the list, or under it in the wide panel.
            ScrollBar textBar = openLogTextBar(player.getData(ModAttachments.REPLICATOR));
            if (textBar != null) {
                logTextScroll = Mth.clamp(logTextScroll - (int) Math.signum(scrollY), 0, textBar.furthest());
            }
            return true;
        }
        if (player != null && tab == logsTab) {
            int max = Math.max(0, shownLogs(player.getData(ModAttachments.REPLICATOR)).size() - journal.rows());
            logScroll = Mth.clamp(logScroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Controls waiting for a key takes every key first, Esc and R included (Esc gives up waiting rather than closing).
        if (codexView() && codex.keyPressed(codexPage, keyCode, scanCode)) {
            return true;
        }
        // While the search box is in use, a key is for the box: R must not close the screen, nor E open the Inventory. Tab still leaves it.
        if (search.isFocused() && keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
            return search.keyPressed(keyCode, scanCode, modifiers) || search.canConsumeInput();
        }
        // R opens the Replicator tab from the bar's other tabs and closes from its own; E opens the Inventory (AiTabs).
        // K closes from any tab; the Body, Codex and Control tabs' keys open their tabs, or close from their own (AiTabs.closes).
        if (ModKeyMappings.TERMINAL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        int keyTab = ModKeyMappings.REPLICATOR.matches(keyCode, scanCode) ? AiTabs.REPLICATOR
                : ModKeyMappings.BODY_TAB.matches(keyCode, scanCode) ? AiTabs.BODY
                : ModKeyMappings.CODEX_TAB.matches(keyCode, scanCode) ? AiTabs.CODEX
                : ModKeyMappings.CONTROL_TAB.matches(keyCode, scanCode) ? AiTabs.CONTROL : -1;
        if (keyTab >= 0) {
            if (AiTabs.closes(keyTab, aiTab())) {
                onClose();
            } else {
                openAiTab(keyTab);
            }
            return true;
        }
        if (minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            openAiTab(AiTabs.INVENTORY);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        // A modifier let go alone while Controls waits becomes the key (KeyCapture).
        if (codexView() && codex.keyReleased(codexPage, keyCode)) {
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    /**
     * A visible row of one of the screen's lists as a widget (UI 4.4): Tab and the arrows reach it, Enter or a click chooses what it
     * shows, and the narrator reads it ({@link RecipeRows}). It draws nothing itself: the screen draws the row, and the ring when the
     * keyboard reached it.
     */
    private abstract class ListRow extends AbstractButton {
        final int slot;
        private final int shown;

        ListRow(int slot, int x, int y, int width, int height, int shown) {
            super(x, y, width, height, Component.empty());
            this.slot = slot;
            this.shown = shown;
        }

        /** The list's scroll. */
        abstract int scroll();

        abstract void scrollTo(int scroll);

        /** The list's length, or -1 when the player is gone. */
        abstract int count();

        /** Whether the keyboard reached this row, for the ring the screen draws round it. */
        boolean ringed() {
            return visible && isFocused() && minecraft.getLastInputType().isKeyboard();
        }

        /** Silent, as a row was before it was a widget. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        /** Down from the last visible row scrolls the list on, and up from the first back; elsewhere the arrows move the focus. */
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (visible && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP)) {
                int count = count();
                if (count < 0) {
                    return false;
                }
                int next = RecipeRows.scrollAfter(slot, scroll(), shown, count, key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN);
                if (next != scroll()) {
                    scrollTo(next);
                    return true;
                }
                return false;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}
    }

    /** A visible recipe row (UI 4.4a): Enter or a click chooses its design. */
    private final class RecipeRow extends ListRow {
        RecipeRow(int slot, int x, int y) {
            super(slot, x, y, zones.listWidth(), ROW, zones.rows());
        }

        @Override
        int scroll() {
            return scroll;
        }

        @Override
        void scrollTo(int next) {
            scroll = next;
        }

        @Override
        int count() {
            LocalPlayer player = Minecraft.getInstance().player;
            return player == null ? -1 : recipesForTab(player.getData(ModAttachments.REPLICATOR)).size();
        }

        @Nullable
        private RecipeHolder<ReplicatorRecipe> recipe(List<RecipeHolder<ReplicatorRecipe>> recipes) {
            return scroll + slot < recipes.size() ? recipes.get(scroll + slot) : null;
        }

        @Override
        public void onPress() {
            LocalPlayer player = Minecraft.getInstance().player;
            RecipeHolder<ReplicatorRecipe> holder = player == null ? null : recipe(recipesForTab(player.getData(ModAttachments.REPLICATOR)));
            if (holder != null) {
                selected = holder;
            }
        }

        /**
         * The Replicate key (Ctrl+Enter at first, {@link ModKeyMappings#REPLICATE}) chooses this row's design and queues it, as Enter and
         * then the Replicate button do (i173, 2026-11-12). A design that can't be queued is still chosen, so the detail box says why.
         */
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (visible && active && RecipeRows.replicateKey(ModKeyMappings.REPLICATE.isActiveAndMatches(com.mojang.blaze3d.platform.InputConstants.getKey(key, scan)),
                    ModKeyMappings.REPLICATE.isDefault(), key, Screen.hasControlDown())) {
                onPress();
                LocalPlayer player = Minecraft.getInstance().player;
                if (player != null && canReplicate(player, player.getData(ModAttachments.REPLICATOR))) {
                    replicateButton.playDownSound(minecraft.getSoundManager());
                    replicate();
                }
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || minecraft.level == null) {
                return;
            }
            ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
            List<RecipeHolder<ReplicatorRecipe>> recipes = recipesForTab(data);
            RecipeHolder<ReplicatorRecipe> holder = recipe(recipes);
            if (holder == null) {
                return;
            }
            ReplicatorRecipe recipe = holder.value();
            var access = minecraft.level.registryAccess();
            Component line;
            if (!data.isUnlocked(recipe.milestone())) {
                line = RecipeRows.narration(scroll + slot, recipes.size(), null, false, List.of(), 0, Milestones.hint(access, recipe.milestone()));
            } else {
                List<Component> cost = new ArrayList<>();
                ReplicatorRecipe price = priced(recipe);
                for (ResourceLocation kind : DustKinds.ordered(access, price.cost().amounts().keySet())) {
                    cost.add(Component.translatable(RecipeRows.COST, Mth.ceil(price.cost().get(kind)), DustKinds.name(access, kind)));
                }
                Component name = recipe.results().size() > 1
                        ? recipe.displayName().copy().append(" +" + (recipe.results().size() - 1)) : recipe.displayName();
                line = RecipeRows.narration(scroll + slot, recipes.size(), name, player.getData(ModAttachments.NEW_DESIGNS).has(holder.id()),
                        cost, Mth.ceil(recipe.ticks() / 20f), Component.empty());
            }
            output.add(NarratedElementType.TITLE, line);
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    /**
     * A visible row of the Journal's log list (UI 4.4b): Enter or a click opens its log in the right column. The narrator reads its title
     * and where it is, and the open log's text as the hint, so choosing a log reads it out.
     */
    private final class JournalRow extends ListRow {
        JournalRow(int slot, int x, int y) {
            super(slot, x, y, journal.listWidth(), JournalLayout.ROW, journal.rows());
        }

        @Override
        int scroll() {
            return logScroll;
        }

        @Override
        void scrollTo(int next) {
            logScroll = next;
        }

        @Override
        int count() {
            LocalPlayer player = Minecraft.getInstance().player;
            return player == null ? -1 : shownLogs(player.getData(ModAttachments.REPLICATOR)).size();
        }

        @Override
        public void onPress() {
            int count = count();
            if (logScroll + slot < count) {
                selectedLog = logScroll + slot;
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || minecraft.level == null) {
                return;
            }
            List<LogRow> logs = shownLogs(player.getData(ModAttachments.REPLICATOR));
            int index = logScroll + slot;
            if (index >= logs.size()) {
                return;
            }
            LogRow log = logs.get(index);
            output.add(NarratedElementType.TITLE, RecipeRows.journal(index, logs.size(), log.title()));
            if (index == selectedLog) {
                output.add(NarratedElementType.HINT, log.text());
            }
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    /**
     * Sends a cancel of {@code job}, shown at {@code index}, unless this screen sent one too lately (a double-click: the second click, after
     * the sync, would land on the job that moved up under the "x", and name it rightly).
     */
    private void sendCancel(int index, ReplicatorJob job) {
        long now = net.minecraft.Util.getMillis();
        if (!RecipeRows.cancelTooSoon(cancelledAt, now)) {
            cancelledAt = now;
            PacketDistributor.sendToServer(ReplicatorActionPayload.cancel(index, job));
        }
    }

    /**
     * A place in the queue (UI 4.4d): Tab and the arrows reach its job, Enter cancels it as its "x" does, and Shift with Up or Down moves
     * a waiting job one place as a drag does, the focus going with it. The mouse keeps the screen's own handling (the "x" cancels, the
     * row drags), so a click never reaches this widget.
     */
    private final class JobRow extends AbstractButton {
        final int index;

        JobRow(int index, int x, int y, int width) {
            super(x, y, width, 17, Component.empty());
            this.index = index;
        }

        /** Whether the keyboard reached this job, for the ring the screen draws round it. */
        boolean ringed() {
            return visible && isFocused() && minecraft.getLastInputType().isKeyboard();
        }

        private List<ReplicatorJob> jobs() {
            return queue().jobs();
        }

        private ReplicatorData queue() {
            LocalPlayer player = Minecraft.getInstance().player;
            return player == null ? ReplicatorData.EMPTY : player.getData(ModAttachments.REPLICATOR);
        }

        /** What the job at {@code index} makes as the player sees it: the job a keyboard move just carried here, until the sync. */
        private ReplicatorJob jobAt(int index) {
            ReplicatorData queue = queue();
            return queue == movedOn && index == movedTo && movedJob != null ? movedJob : queue.jobs().get(index);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        /** Silent, as the "x" is. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        /** Enter does nothing on a job: Delete or Backspace cancels it ({@link RecipeRows#cancels}). */
        @Override
        public void onPress() {}

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (visible && RecipeRows.cancels(key)) {
                if (index < jobs().size()) {
                    sendCancel(index, jobAt(index));
                }
                return true;
            }
            if (visible && Screen.hasShiftDown() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP)) {
                int target = RecipeRows.moveTo(index, jobs().size(), key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN);
                if (target >= 0) {
                    ReplicatorJob job = jobAt(index);
                    PacketDistributor.sendToServer(ReplicatorActionPayload.move(index, target, job));
                    movedOn = queue();
                    movedTo = target;
                    movedJob = job;
                    ReplicatorScreen.this.setFocused(jobRows.get(target));
                }
                // Taken either way: Shift with an arrow moves a job or nothing, never only the focus.
                return true;
            }
            // Not Enter or Space: a button's press, which a job doesn't have.
            return false;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            List<ReplicatorJob> jobs = jobs();
            if (index >= jobs.size()) {
                return;
            }
            ReplicatorJob job = jobs.get(index);
            Component name;
            if (job.unreadable()) {
                name = Component.translatable("replicator.void_reclaimer.unreadable");
            } else {
                ItemStack result = job.result();
                name = result.getCount() > 1 ? Component.literal(result.getCount() + " ").append(result.getHoverName()) : result.getHoverName();
            }
            // No usage line: vanilla's says Enter, which does nothing on a job.
            output.add(NarratedElementType.TITLE, RecipeRows.job(index, jobs.size(), name, job.fraction()));
        }
    }

    /** {@link #recipesForTab}'s list as last sorted, or null to sort it anew, and what it was sorted for. */
    private List<RecipeHolder<ReplicatorRecipe>> listed;
    private int listedTab;
    private ReplicatorData listedData;
    private String listedFor = "";

    /** Whether something is typed in the search box. */
    private boolean searching() {
        return search != null && !search.getValue().isBlank();
    }

    /** The search changed: the list starts from its top, and a chosen design the search no longer shows is let go. */
    private void searched() {
        scroll = 0;
        LocalPlayer player = Minecraft.getInstance().player;
        if (selected != null && player != null && !recipesForTab(player.getData(ModAttachments.REPLICATOR)).contains(selected)) {
            selected = null;
        }
    }

    /**
     * The "N more in <category>" lines under a list of {@code listed} designs ({@link SearchElsewhere}); none unless something is typed.
     * What the search finds in each category is counted once for a typed text and a state of the Replicator, not every frame.
     */
    private List<SearchElsewhere.Line> elsewhere(ReplicatorData data, int listed) {
        if (!searching() || tab >= categoryTabs) {
            return List.of();
        }
        String typed = search.getValue();
        if (elsewhereCounts == null || elsewhereCounts.length != categoryTabs || data != countedData || !typed.equals(countedFor)) {
            elsewhereCounts = new int[categoryTabs];
            for (int other = 0; other < categoryTabs; other++) {
                elsewhereCounts[other] = recipesFor(data, other).size();
            }
            countedData = data;
            countedFor = typed;
        }
        return SearchElsewhere.lines(Math.max(0, Math.min(listed - scroll, zones.rows())), ROW, zones.rows(), elsewhereCounts, tab,
                font.split(emptyText(), zones.listWidth() - 12).size());
    }

    /** What an empty list says: nothing matches the search, or the category has no designs yet. */
    private Component emptyText() {
        return Component.translatable(searching() ? "replicator.void_reclaimer.no_match" : "replicator.void_reclaimer.empty_tab");
    }

    /** One line's words: "1 more in Parts", cut to the list's width. */
    private Component elsewhereText(SearchElsewhere.Line line) {
        return Component.literal(cut(Component.translatable("replicator.void_reclaimer.more_in", line.count(),
                ReplicatorCategories.title(categories.get(line.tab()))).getString(), zones.listWidth() - 12));
    }

    /** How wide each line is drawn, which is as far as a click on it reaches. */
    private int[] elsewhereWidths(List<SearchElsewhere.Line> lines) {
        return lines.stream().mapToInt(line -> font.width(elsewhereText(line))).toArray();
    }

    /**
     * The open tab's list, asked for several times a frame and by every row: sorted once a tick, or sooner when the tab, the typed text or
     * the Replicator's state changes. A tick is as long as it is kept, so recipes reloaded by the server show at once. Never changed by a caller.
     */
    private List<RecipeHolder<ReplicatorRecipe>> recipesForTab(ReplicatorData data) {
        String typed = searching() ? search.getValue() : "";
        if (listed == null || listedTab != tab || listedData != data || !typed.equals(listedFor)) {
            listed = List.copyOf(recipesFor(data, tab));
            listedTab = tab;
            listedData = data;
            listedFor = typed;
        }
        return listed;
    }

    /** The designs of the category under chip {@code tab}, as the search box filters and ranks them ({@link DesignSearch#rank}); none for the bar's other tabs. */
    private List<RecipeHolder<ReplicatorRecipe>> recipesFor(ReplicatorData data, int tab) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || tab >= categoryTabs) {
            return List.of();
        }
        ResourceKey<ReplicatorCategory> category = categories.get(tab).key();
        List<RecipeHolder<ReplicatorRecipe>> list = new ArrayList<>(mc.level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()));
        list.removeIf(h -> !h.value().category().equals(category));
        if (searching()) {
            String typed = search.getValue();
            list.removeIf(h -> !DesignSearch.shows(typed, data.isUnlocked(h.value().milestone()), h.value().displayName().getString()));
        }
        String typed = searching() ? search.getValue() : "";
        list.sort(Comparator.<RecipeHolder<ReplicatorRecipe>, Boolean>comparing(h -> !data.isUnlocked(h.value().milestone()))
                .thenComparingInt(h -> DesignSearch.rank(typed, h.value().displayName().getString()))
                .thenComparing(h -> h.value().ticks())
                .thenComparing(h -> h.id().toString()));
        return list;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
