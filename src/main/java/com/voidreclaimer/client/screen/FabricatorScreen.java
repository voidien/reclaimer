package com.voidreclaimer.client.screen;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.debug.GuiLayout;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.fabricator.StorageRefusal;
import com.voidreclaimer.fabricator.StorageView;
import com.voidreclaimer.fabricator.TreeRecipes;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.network.FabricatorStorageActionPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A Fabricator (the owner's answers of 2026-11-04): a list of what the body can make, click to queue one and shift-click to fill the
 * queue, like the Replicator; the queue, with the job in front's progress, where a click cancels a job; and the output. What the body
 * can't afford stays in the list, greyed, with what it's missing. The server checks everything again ({@link FabricatorActionPayload}).
 */
public class FabricatorScreen extends AbstractContainerScreen<FabricatorMenu> implements Kit.Framed, com.voidreclaimer.client.debug.GuiDebug.Regions {
    private static final int WIDTH = 248;
    /** 236 tall: a 720p window at GUI scale 3 is 240 (the strip took 12 px, the panel grew from 224). */
    static final int HEIGHT = 236;
    /** The title row: the name, the view toggle and the search box (UI redo step 4, the machine standard). */
    static final int TITLE_Y = 5;
    static final int TOP_ROW_Y = 2;
    static final int TOP_ROW_HEIGHT = 12;
    /** The status strip under the title row: what the Fabricator is doing, the front job's progress as its bar. */
    static final int STRIP_Y = 16;
    private static final int LIST_X = 8;
    /** The panes' tops: the view's on the left, the queue's on the right. */
    static final int PANES_TOP = 30;
    static final int LIST_Y = PANES_TOP + 4;
    private static final int LIST_WIDTH = 168;
    private static final int ROW = 18;
    private static final int ROWS = 5;
    // The two switches, in the band the list's sixth row left: where the Fabricator pays from, and where what it makes goes.
    private static final int SWITCH_Y = LIST_Y + ROWS * ROW + 4;
    private static final int SWITCH_HEIGHT = 14;
    private static final int SWITCH_WIDTH = (LIST_WIDTH - 4) / 2;
    private static final int SCROLL_WIDTH = 4;
    private static final int QUEUE_X = FabricatorMenu.OUTPUT_X;
    /** The queue's pane: its header ("QUEUE 3/9" and a bar), the cells under it, the powered line under them. */
    static final int QUEUE_HEADER_Y = PANES_TOP + 3;
    static final int QUEUE_Y = QUEUE_HEADER_Y + PaneHeader.HEIGHT + 2;
    private static final int QUEUE_COLUMNS = 3;
    /** The most jobs the screen draws, whatever the config lets the queue hold: three rows of {@link #QUEUE_COLUMNS}. */
    public static final int QUEUE_CELLS = 3 * QUEUE_COLUMNS;
    /** The powered line ("4x faster"), under the queue: the status that stood there went into the strip. */
    static final int POWERED_Y = QUEUE_Y + 3 * FabricatorMenu.STEP + 4;
    /** The view's pane on the left, round the list (or the Grid, Storage, Patterns or Orders) and the two switches under it. */
    static final int VIEW_LEFT = LIST_X - 4;
    static final int VIEW_RIGHT = FabricatorMenu.OUTPUT_X - 4;
    static final int VIEW_BOTTOM = SWITCH_Y + SWITCH_HEIGHT + 3;
    /** The right column's two panes: the queue's, then OUTPUT round the nine output slots with a header counting the filled ones. */
    static final int RIGHT_LEFT = FabricatorMenu.OUTPUT_X - 3;
    static final int RIGHT_RIGHT = WIDTH - 4;
    /** Where the two headers run: 2 px inside the pane each side, so "OUTPUT 9/9" fits its 59 px (it lost its count at 3 px, 57). */
    static final int HEADER_LEFT = RIGHT_LEFT + 2;
    static final int HEADER_RIGHT = RIGHT_RIGHT - 2;
    static final int OUTPUT_TOP = FabricatorMenu.INVENTORY_Y - 2 - PaneHeader.HEIGHT - 3;
    static final int OUTPUT_HEADER_Y = OUTPUT_TOP + 3;
    static final int OUTPUT_BOTTOM = FabricatorMenu.INVENTORY_Y + 3 * FabricatorMenu.STEP + 1;
    static final int QUEUE_BOTTOM = OUTPUT_TOP - 2;
    private static final int TOGGLE_X = 66;
    /** Wide enough for the longest label the toggle shows ("Patterns", 43 px) with a button's two pixels of margin a side: a wider label is clipped, and scrolls. */
    private static final int TOGGLE_WIDTH = 50;
    private static final int SEARCH_X = TOGGLE_X + TOGGLE_WIDTH + 4;
    // The Grid, in the list's place: a 3 x 3 of ghost cells, what they lay out, and its buttons.
    private static final int GRID_X = LIST_X + 10;
    private static final int GRID_Y = LIST_Y + 8;
    private static final int RESULT_X = GRID_X + 3 * ROW + 20;
    private static final int RESULT_Y = GRID_Y + ROW;
    private static final int BUTTON_X = RESULT_X + 26;
    private static final int BUTTON_WIDTH = LIST_X + LIST_WIDTH - 6 - BUTTON_X;
    private static final int NAME_Y = GRID_Y + 3 * ROW + 8;
    private static final int SEARCH_WIDTH = LIST_X + LIST_WIDTH - SEARCH_X;
    /** How often the list looks again at what the body carries, in ticks: the recipe book's count over every recipe is not free. */
    private static final int RECOUNT_TICKS = 10;

    private EditBox search;
    private List<RecipeHolder<?>> all = List.of();
    private List<RecipeHolder<?>> shown = List.of();
    private java.util.Set<RecipeHolder<?>> affordable = java.util.Set.of();
    /** Each recipe's result name, lower-cased, worked out once: a sort over thousands of recipes would build them again on every comparison. */
    private final java.util.Map<RecipeHolder<?>, String> names = new java.util.HashMap<>();
    private int scroll;
    /** The visible rows as widgets, for the keyboard and the narrator; the screen still draws them and takes their clicks (UI 4.4c). */
    private final List<FabricatorRow> rows = new ArrayList<>();
    private int carried = Integer.MIN_VALUE;
    /** The block's queue, read once a frame. */
    private List<FabricatorJob> frameJobs = List.of();
    /** Whether the Grid shows in the list's place. Kept while the game runs, so the screen opens as it was left. */
    private static boolean grid;
    /** Whether this screen shows the Grid: what the last one left ({@link #grid}), unless a picture says otherwise. */
    private boolean gridOn = grid;
    /** For {@link #picture}: the pattern and the queue to show in place of the block's. Null on a real screen. */
    @javax.annotation.Nullable
    private List<ItemStack> shownPattern;
    @javax.annotation.Nullable
    private List<FabricatorJob> shownJobs;
    // The Storage tab, in the list's place: every item the storage holds, nine to a row, with its count.
    private static final int STORAGE_COLUMNS = 9;
    /** Whether the Storage tab shows in the list's place. Never together with the Grid. */
    private boolean storageOn;
    /** Whether the Patterns tab shows: the list, with only the recipes this Fabricator has saved a pattern for. Never with the Grid or the Storage tab. */
    private boolean patternsOn;
    /** Whether the Orders tab shows: the list, with only the recipes this Fabricator holds a standing order for. Never with the Grid, the Storage tab or the Patterns tab. */
    private boolean ordersOn;
    /** The orders the menu last said the block holds, by recipe: made again when the server sends another list. */
    private List<StockOrders.Standing> ordersSeen = List.of();
    private java.util.Map<net.minecraft.resources.ResourceLocation, StockOrders.Standing> orderOf = java.util.Map.of();
    /** The width at a row's right end of what an order holds and keeps, in the Orders tab: "12/64". */
    private static final int ORDER_WIDTH = 46;
    /** The width of the star at a list row's right end, which saves the recipe as a pattern or forgets it: a click on it, not on the rest of the row. */
    private static final int STAR_WIDTH = 12;
    /** The patterns the menu last said the block holds, and the ids of them: made again when the server sends another list. */
    private List<net.minecraft.resources.ResourceLocation> patternsSeen = List.of();
    private java.util.Set<net.minecraft.resources.ResourceLocation> savedIds = java.util.Set.of();
    /** The storage's kinds the search lets through, with the count each is drawn with, made again when the server sends another view or the search changes. */
    private List<StorageView.Entry> storageShown = List.of();
    private String[] storageCounts = new String[0];
    private StorageView.View storageSeen = StorageView.View.EMPTY;
    private String storageSearch = "";
    private int storageScroll;
    private KitButton toggle;
    private KitButton make;
    private KitButton clear;
    private KitButton paySwitch;
    private KitButton outputSwitch;
    // The Keep panel, in the list's place: the standing order for one recipe (keep so many of what it makes in the storage) before it is given.
    /** Whether the Keep panel shows: opened by the Grid's Keep button, closed by its Back button or by the toggle. It covers the Grid or the list, whichever is up. */
    private boolean keepOn;
    @javax.annotation.Nullable
    private net.minecraft.resources.ResourceLocation keepRecipe;
    private ItemStack keepIcon = ItemStack.EMPTY;
    /** How many the panel asks to keep: 0 while the box is empty, never past {@link StockOrder#MAX_KEEP}. */
    private int keepCount = 1;
    /** One more or one fewer with the buttons; with Shift ten, with Ctrl a stack of what the recipe makes. */
    private int keepStack = 64;
    private static final int KEEP_LESS_X = 44;
    private static final int KEEP_BOX_X = 60;
    private static final int KEEP_BOX_WIDTH = 56;
    private static final int KEEP_MORE_X = 120;
    private EditBox keepBox;
    private KitButton keepButton;
    private KitButton keepLess;
    private KitButton keepMore;
    private KitButton keepSet;
    private KitButton keepStop;
    private KitButton keepBack;
    // The tree panel, in the list's place: what asking for an item would take and make, planned from the saved patterns, before it is queued.
    /** Whether the tree panel shows: opened by a right-click on a row, closed by its Back button or by the toggle. Never with the Grid or the Storage tab. */
    private boolean treeOn;
    @javax.annotation.Nullable
    private net.minecraft.resources.ResourceLocation treeItem;
    private ItemStack treeIcon = ItemStack.EMPTY;
    private int treeCount = 1;
    /** The most of an item the panel asks for; the planner refuses what is past what one job could be. */
    private static final int TREE_MOST = 100_000;
    /** Where the count's two buttons stand in the panel, and so where its number is drawn between them. */
    private static final int TREE_LESS_X = 108;
    private static final int TREE_MORE_X = 148;
    /** How wide, in GUI pixels, the tooltip of a cut line of the panel wraps. */
    private static final int TREE_TIP_WIDTH = 200;
    /** The tree the panel shows, made again when the count, the patterns or what is held changes. */
    @javax.annotation.Nullable
    private TreeRecipes.Quote treeQuote;
    /** The ids of the recipes the list has, so the panel plans only from patterns the player could queue. */
    private java.util.Set<net.minecraft.resources.ResourceLocation> allIds = java.util.Set.of();
    /** The ids of the items the list's recipes make, for the line of a tree short of an item none makes. */
    private java.util.Set<String> allMade = java.util.Set.of();
    /** How each item no listed recipe makes is made elsewhere ({@link com.voidreclaimer.fabricator.MadeBy#route}), read once per list. */
    private final java.util.Map<String, java.util.Optional<String>> routes = new java.util.HashMap<>();
    private KitButton treeLess;
    private KitButton treeMore;
    private KitButton treeQueue;
    private KitButton treeBack;
    /** What the two switches' words and tooltips were last made for: they are made again only when the block says another. */
    @javax.annotation.Nullable
    private com.voidreclaimer.fabricator.PayFrom shownPay;
    @javax.annotation.Nullable
    private com.voidreclaimer.fabricator.OutputTo shownOutput;
    /** The pattern last read from the block, and the recipe it lays out: looked up again only when the pattern changes. */
    private List<ItemStack> laid = List.of();
    @javax.annotation.Nullable
    private RecipeHolder<CraftingRecipe> laidRecipe;

    public FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = FabricatorMenu.INVENTORY_Y - 10;
    }

    /**
     * A screen for {@code /vrphoto screen} ({@link com.voidreclaimer.client.debug.DebugScreens}): it shows {@code pattern} and {@code jobs} in place of
     * the block's, which is not there, and the Grid or the list as asked, without changing which one the next real screen opens as.
     */
    public static FabricatorScreen picture(FabricatorMenu menu, Inventory inventory, Component title, List<ItemStack> pattern, List<FabricatorJob> jobs,
                                           boolean showGrid) {
        FabricatorScreen screen = new FabricatorScreen(menu, inventory, title);
        screen.shownPattern = pattern;
        screen.shownJobs = jobs;
        screen.gridOn = showGrid;
        return screen;
    }

    @Override
    protected void init() {
        super.init();
        String typed = search == null ? "" : search.getValue();
        search = new KitTextBox(font, leftPos + SEARCH_X, topPos + TOP_ROW_Y, SEARCH_WIDTH, TOP_ROW_HEIGHT, Component.translatable("screen.void_reclaimer.fabricator.search"));
        search.setHint(Component.translatable("screen.void_reclaimer.fabricator.search").withColor(Kit.DIM));
        search.setValue(typed);
        search.setResponder(text -> sort());
        addRenderableWidget(search);
        // Next in the Tab order, the visible rows of the list (UI 4.4c): type, then Tab to what was found.
        rows.clear();
        for (int slot = 0; slot < ROWS; slot++) {
            rows.add(addRenderableWidget(new FabricatorRow(slot, leftPos + LIST_X, topPos + LIST_Y + slot * ROW)));
        }
        toggle = addRenderableWidget(KitButton.of(Component.empty(), button -> cycleView(), leftPos + TOGGLE_X, topPos + TOP_ROW_Y, TOGGLE_WIDTH, TOP_ROW_HEIGHT));
        make = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.make"), button -> makePattern(),
                leftPos + BUTTON_X, topPos + RESULT_Y - 18, BUTTON_WIDTH, 14));
        keepButton = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.keep"), button -> openKeepForGrid(),
                leftPos + BUTTON_X, topPos + RESULT_Y, BUTTON_WIDTH, 14));
        keepButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.void_reclaimer.fabricator.keep.tip")));
        clear = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.clear"),
                button -> PacketDistributor.sendToServer(com.voidreclaimer.network.FabricatorPatternPayload.clearAll(menu.pos())),
                leftPos + BUTTON_X, topPos + RESULT_Y + 18, BUTTON_WIDTH, 14));
        paySwitch = addRenderableWidget(KitButton.of(Component.empty(),
                button -> PacketDistributor.sendToServer(FabricatorActionPayload.pay(menu.pos(), pay().next())),
                leftPos + LIST_X, topPos + SWITCH_Y, SWITCH_WIDTH, SWITCH_HEIGHT));
        outputSwitch = addRenderableWidget(KitButton.of(Component.empty(),
                button -> PacketDistributor.sendToServer(FabricatorActionPayload.output(menu.pos(), outputTo().next())),
                leftPos + LIST_X + SWITCH_WIDTH + 4, topPos + SWITCH_Y, SWITCH_WIDTH, SWITCH_HEIGHT));
        // The tree panel's buttons: the count (Shift for ten), the queue, and the way back to the list.
        treeLess = addRenderableWidget(KitButton.of(Component.literal("-"), button -> changeTreeCount(-1), leftPos + LIST_X + TREE_LESS_X, topPos + LIST_Y + 4, 14, 12));
        treeMore = addRenderableWidget(KitButton.of(Component.literal("+"), button -> changeTreeCount(1), leftPos + LIST_X + TREE_MORE_X, topPos + LIST_Y + 4, 14, 12));
        treeQueue = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.tree.queue"), button -> queueTree(),
                leftPos + LIST_X + 4, topPos + LIST_Y + ROWS * ROW - 18, 76, 14));
        treeBack = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.tree.back"), button -> closeTree(),
                leftPos + LIST_X + 84, topPos + LIST_Y + ROWS * ROW - 18, 76, 14));
        // The Keep panel's widgets: how many (typed, or by the buttons), give the order, take it away, and the way back.
        keepLess = addRenderableWidget(KitButton.of(Component.literal("-"), button -> changeKeepCount(-1), leftPos + LIST_X + KEEP_LESS_X, topPos + LIST_Y + 22, 14, 14));
        keepBox = addRenderableWidget(new KitTextBox(font, leftPos + LIST_X + KEEP_BOX_X, topPos + LIST_Y + 22, KEEP_BOX_WIDTH, 14,
                Component.translatable("screen.void_reclaimer.fabricator.keep.label")));
        keepBox.setMaxLength(7);
        keepBox.setFilter(text -> text.matches("\\d*"));
        keepBox.setValue(keepCount > 0 ? Integer.toString(keepCount) : "");
        keepBox.setResponder(this::keepTyped);
        keepMore = addRenderableWidget(KitButton.of(Component.literal("+"), button -> changeKeepCount(1), leftPos + LIST_X + KEEP_MORE_X, topPos + LIST_Y + 22, 14, 14));
        keepSet = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.keep"), button -> giveKeep(),
                leftPos + LIST_X + 4, topPos + LIST_Y + ROWS * ROW - 18, 50, 14));
        keepStop = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.keep.stop"), button -> stopKeeping(),
                leftPos + LIST_X + 58, topPos + LIST_Y + ROWS * ROW - 18, 50, 14));
        keepBack = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.fabricator.tree.back"), button -> closeKeep(),
                leftPos + LIST_X + 112, topPos + LIST_Y + ROWS * ROW - 18, 50, 14));
        shownPay = null;
        shownOutput = null;
        showSwitches();
        showMode();
        // Crafting recipes, then our own the player has opened (a locked one appears once its milestone is reached).
        List<RecipeHolder<?>> list = new ArrayList<>(Fabricator.recipes(minecraft.level));
        for (var own : Fabricator.ownRecipes(minecraft.level)) {
            if (Fabricator.unlocked(minecraft.player, own.value())) {
                list.add(own);
            }
        }
        all = list;
        allIds = all.stream().map(RecipeHolder::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
        allMade = Fabricator.madeHere(minecraft.level, minecraft.player);
        routes.clear();
        names.clear();
        for (RecipeHolder<?> holder : all) {
            names.put(holder, holder.value().getResultItem(minecraft.level.registryAccess()).getHoverName().getString().toLowerCase(Locale.ROOT));
        }
        recount(true);
    }

    /** The list, then the Grid, then the Storage tab, then the Patterns tab, then the Orders tab, then the list again. */
    private void cycleView() {
        if (gridOn) {
            setView(false, true, false, false);
        } else if (storageOn) {
            setView(false, false, true, false);
        } else if (patternsOn) {
            setView(false, false, false, true);
        } else {
            setView(!ordersOn, false, false, false);
        }
    }

    /**
     * Shows the Grid, the Storage tab, the Patterns tab or the list, and the widgets that go with each. The next Fabricator screen opens
     * on the list or the Grid as this one is left. The server sends the storage's contents only while its tab is open.
     */
    private void setView(boolean showGrid, boolean showStorage, boolean showPatterns, boolean showOrders) {
        treeOn = false;
        keepOn = false;
        grid = showGrid;
        gridOn = showGrid;
        if (storageOn != showStorage) {
            storageOn = showStorage;
            PacketDistributor.sendToServer(showStorage ? FabricatorStorageActionPayload.open(menu.pos()) : FabricatorStorageActionPayload.close(menu.pos()));
        }
        if (patternsOn != showPatterns || ordersOn != showOrders) {
            patternsOn = showPatterns;
            ordersOn = showOrders;
            scroll = 0;
            sort();
        }
        showMode();
    }

    /** The widgets that go with the list, the Grid or the Storage tab, whichever this screen shows. */
    private void showMode() {
        boolean on = gridOn;
        // The button says where it goes next: the list goes to the Grid, the Grid to Storage, Storage to Patterns, Patterns to the list.
        toggle.setMessage(Component.translatable(on ? "screen.void_reclaimer.fabricator.storage" : storageOn ? "screen.void_reclaimer.fabricator.patterns"
                : patternsOn ? "screen.void_reclaimer.fabricator.orders" : ordersOn ? "screen.void_reclaimer.fabricator.list" : "screen.void_reclaimer.fabricator.grid"));
        search.visible = !on && !treeOn && !keepOn;
        if ((on || treeOn || keepOn) && search.isFocused()) {
            search.setFocused(false);
            setFocused(null);
        }
        make.visible = on && !keepOn;
        clear.visible = on && !keepOn;
        keepButton.visible = on && !keepOn;
        keepLess.visible = keepOn;
        keepBox.visible = keepOn;
        keepMore.visible = keepOn;
        keepSet.visible = keepOn;
        keepStop.visible = keepOn;
        keepBack.visible = keepOn;
        if (!keepOn && keepBox.isFocused()) {
            keepBox.setFocused(false);
            setFocused(null);
        }
        treeLess.visible = treeOn;
        treeMore.visible = treeOn;
        treeQueue.visible = treeOn;
        treeBack.visible = treeOn;
        showRows();
    }

    /** The row widgets over the rows the list shows, and none while the Grid or the tree panel is up. */
    private void showRows() {
        for (FabricatorRow row : rows) {
            row.visible = !gridOn && !storageOn && !treeOn && !keepOn && scroll + row.slot < shown.size();
        }
    }

    /** The Grid's Keep button: the panel for the recipe the pattern lays out. */
    private void openKeepForGrid() {
        RecipeHolder<CraftingRecipe> recipe = laidRecipe();
        if (recipe != null) {
            openKeep(recipe.id(), recipe.value().getResultItem(minecraft.level.registryAccess()));
        }
    }

    /**
     * Opens the Keep panel for the recipe {@code id}, which makes {@code result}: with the amount of the order it already has, or one stack
     * of what it makes to begin with.
     */
    private void openKeep(net.minecraft.resources.ResourceLocation id, ItemStack result) {
        if (result.isEmpty()) {
            return;
        }
        keepRecipe = id;
        keepIcon = result.copyWithCount(1);
        keepStack = Math.max(1, result.getMaxStackSize());
        StockOrders.Standing held = keepOrder();
        keepCount = held != null ? held.order().keep() : Math.min(keepStack, StockOrder.MAX_KEEP);
        keepBox.setValue(Integer.toString(keepCount));
        keepOn = true;
        showMode();
    }

    private void closeKeep() {
        keepOn = false;
        showMode();
    }

    /** The standing order the Fabricator holds for the panel's recipe, as the server last said, or null. */
    @javax.annotation.Nullable
    private StockOrders.Standing keepOrder() {
        if (keepRecipe == null) {
            return null;
        }
        for (StockOrders.Standing standing : menu.orders()) {
            if (standing.order().recipe().equals(keepRecipe)) {
                return standing;
            }
        }
        return null;
    }

    /** What was typed in the box: the number it says (0 while it is empty), kept within what an order may ask. */
    private void keepTyped(String text) {
        long typed = text.isEmpty() ? 0 : Long.parseLong(text);
        keepCount = (int) Math.min(typed, StockOrder.MAX_KEEP);
        if (typed > StockOrder.MAX_KEEP) {
            keepBox.setValue(Integer.toString(StockOrder.MAX_KEEP));
        }
    }

    /** One more or one fewer, ten with Shift, a stack with Ctrl; never below one. */
    private void changeKeepCount(int direction) {
        int step = Screen.hasControlDown() ? keepStack : Screen.hasShiftDown() ? 10 : 1;
        keepBox.setValue(Integer.toString(Mth.clamp(keepCount + direction * step, 1, StockOrder.MAX_KEEP)));
    }

    /** Asks the server to keep that many; it checks it all again, and the panel reads what it is sent back. */
    private void giveKeep() {
        if (keepRecipe != null && keepCount >= 1) {
            PacketDistributor.sendToServer(FabricatorActionPayload.setStock(menu.pos(), keepRecipe, keepCount));
        }
    }

    private void stopKeeping() {
        if (keepRecipe != null) {
            PacketDistributor.sendToServer(FabricatorActionPayload.clearStock(menu.pos(), keepRecipe));
        }
    }

    /** Opens the tree panel for what {@code holder} makes: one of it to begin with, planned from the saved patterns. */
    private void openTree(RecipeHolder<?> holder) {
        ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
        if (result.isEmpty()) {
            return;
        }
        treeItem = net.minecraft.resources.ResourceLocation.parse(TreeRecipes.idOf(result));
        treeIcon = result.copyWithCount(1);
        treeCount = 1;
        treeOn = true;
        requote();
        showMode();
    }

    private void closeTree() {
        treeOn = false;
        treeQuote = null;
        showMode();
    }

    /** One more or one fewer of what the panel asks for, ten with Shift held; never below one. */
    private void changeTreeCount(int direction) {
        treeCount = Mth.clamp(treeCount + direction * (Screen.hasShiftDown() ? 10 : 1), 1, TREE_MOST);
        requote();
    }

    /** Asks the server for the tree as one job; it checks it all again, and tells the player what came of it. */
    private void queueTree() {
        if (treeItem != null && treeQuote instanceof TreeRecipes.Quote.Ready) {
            PacketDistributor.sendToServer(FabricatorActionPayload.queueTree(menu.pos(), treeItem, treeCount));
        }
    }

    /** Plans the tree the panel asks for again, over what the body and the storage hold now. */
    private void requote() {
        if (!treeOn || treeItem == null || minecraft == null || minecraft.level == null) {
            treeQuote = null;
            return;
        }
        treeQuote = TreeRecipes.quote(minecraft.level, menu.patterns(), allIds::contains,
                paying(pay()), treeItem, treeCount);
        treeQueue.active = treeQuote instanceof TreeRecipes.Quote.Ready;
    }

    /** The block's pattern, and the recipe it lays out, kept up to date with the block. */
    @javax.annotation.Nullable
    private RecipeHolder<CraftingRecipe> laidRecipe() {
        // A cell the block keeps unread (a mod gone) makes the pattern run nothing, as on the server.
        if (shownPattern == null && block() != null && block().keepsPatternCells()) {
            return null;
        }
        List<ItemStack> now = pattern();
        boolean same = now.size() == laid.size();
        for (int i = 0; same && i < now.size(); i++) {
            same = ItemStack.matches(now.get(i), laid.get(i));
        }
        if (!same) {
            laid = now;
            laidRecipe = FabricatorBlockEntity.patternRecipe(minecraft.level, now);
        }
        return laidRecipe;
    }

    /** Queues what the pattern lays out: one, or with shift as many as the queue holds. Paid from the body like any job. */
    private void makePattern() {
        RecipeHolder<CraftingRecipe> recipe = laidRecipe();
        if (recipe != null) {
            int count = Screen.hasShiftDown() ? Config.FABRICATOR_QUEUE.get() : 1;
            PacketDistributor.sendToServer(FabricatorActionPayload.queue(menu.pos(), recipe.id(), count));
        }
    }

    /**
     * The block, from its last update: the client's own at the block; from afar the stand-in its menu was sent
     * ({@link FabricatorMenu#farBlock}), never the client level's, which may hold another Fabricator at that place in its own dimension.
     * Null until known.
     */
    @javax.annotation.Nullable
    private FabricatorBlockEntity block() {
        if (menu.far() != null) {
            return menu.farBlock();
        }
        return minecraft.level.getBlockEntity(menu.pos()) instanceof FabricatorBlockEntity fabricator ? fabricator : null;
    }

    /**
     * The row a job is counted over, of what {@code pay} lets the block pay from: the storage and then the body; from afar only the
     * storage, as a job queued from afar is paid like a computer's ({@link com.voidreclaimer.fabricator.StorageCrafting}).
     */
    private List<ItemStack> paying(com.voidreclaimer.fabricator.PayFrom pay) {
        if (menu.far() != null) {
            return pay.usesStorage() ? menu.storage() : List.of();
        }
        return Fabricator.slots(minecraft.player.getInventory(), menu.storage(), pay);
    }

    /** The dust a job is counted against: the body's; from afar what the dust sources around the block hold, which pay a far job. */
    private com.voidreclaimer.dust.DustData dust() {
        return menu.far() != null ? menu.farDust() : minecraft.player.getData(com.voidreclaimer.registry.ModAttachments.DUST);
    }

    /** The jobs the block has, from its last update. */
    private List<FabricatorJob> jobs() {
        if (shownJobs != null) {
            return shownJobs;
        }
        FabricatorBlockEntity fabricator = block();
        return fabricator != null ? fabricator.jobs() : List.of();
    }

    /** Where the block puts what it makes, from its last update: the output slots until it is known. */
    private com.voidreclaimer.fabricator.OutputTo outputTo() {
        FabricatorBlockEntity fabricator = block();
        return fabricator != null ? fabricator.outputTo() : com.voidreclaimer.fabricator.OutputTo.SLOTS;
    }

    /** The two switches say what the block is set to now, and their tooltips what a click does: made again only when that changes. */
    private void showSwitches() {
        com.voidreclaimer.fabricator.PayFrom pay = pay();
        if (pay != shownPay) {
            shownPay = pay;
            paySwitch.setMessage(Component.translatable("screen.void_reclaimer.fabricator.pay." + pay.getSerializedName()));
            paySwitch.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.void_reclaimer.fabricator.pay.tip." + pay.getSerializedName())));
        }
        com.voidreclaimer.fabricator.OutputTo output = outputTo();
        if (output != shownOutput) {
            shownOutput = output;
            outputSwitch.setMessage(Component.translatable("screen.void_reclaimer.fabricator.output." + output.getSerializedName()));
            outputSwitch.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.void_reclaimer.fabricator.output.tip." + output.getSerializedName())));
        }
    }

    /** What the block pays its jobs from, from its last update: both until it is known. */
    private com.voidreclaimer.fabricator.PayFrom pay() {
        FabricatorBlockEntity fabricator = block();
        return fabricator != null ? fabricator.pay() : com.voidreclaimer.fabricator.PayFrom.BOTH;
    }

    /** How many stacks at the start of the row {@link Fabricator#slots} makes are the storage's, for what the Fabricator pays from. */
    private int storageSlots(com.voidreclaimer.fabricator.PayFrom pay) {
        return pay.usesStorage() ? menu.storage().size() : 0;
    }

    /** The pattern the block has, from its last update. */
    private List<ItemStack> pattern() {
        if (shownPattern != null) {
            return shownPattern;
        }
        FabricatorBlockEntity fabricator = block();
        return fabricator != null ? fabricator.pattern() : List.of();
    }

    /**
     * Counts again what the body and the storage touching the Fabricator can afford, when what they hold has changed (or {@code force}),
     * and sorts the list again.
     */
    private void recount(boolean force) {
        List<ItemStack> inventory = paying(pay());
        int storageSlots = storageSlots(pay());
        com.voidreclaimer.dust.DustData dust = dust();
        int now = dust.hashCode();
        for (ItemStack stack : inventory) {
            now = 31 * now + (stack.isEmpty() ? 0 : ItemStack.hashItemAndComponents(stack) * 131 + stack.getCount());
        }
        if (!force && now == carried) {
            return;
        }
        carried = now;
        StackedContents contents = Fabricator.contents(inventory);
        java.util.Set<RecipeHolder<?>> can = new java.util.HashSet<>();
        for (RecipeHolder<?> holder : all) {
            boolean ok = holder.value() instanceof com.voidreclaimer.fabricator.FabricatingRecipe own ? Fabricator.ownAffordable(inventory, storageSlots, dust, own)
                    : holder.value() instanceof CraftingRecipe crafting && Fabricator.affordable(contents, crafting);
            if (ok) {
                can.add(holder);
            }
        }
        affordable = can;
        sort();
    }

    /**
     * The list as the search box filters it: the name that is the typed text first, then names starting with it, then names with it as a
     * whole word ({@link RecipeRows#searchRank}), then what
     * the body can make, then by name. A row the keyboard is on keeps its recipe: when
     * a job queued from it changes what the body can afford, the list scrolls and the focus moves with that recipe, so a second Enter
     * makes the same thing again.
     */
    private void sort() {
        FabricatorRow focusedRow = getFocused() instanceof FabricatorRow row ? row : null;
        RecipeHolder<?> kept = focusedRow == null ? null : focusedRow.recipe();
        String typed = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        List<RecipeHolder<?>> list = new ArrayList<>();
        for (RecipeHolder<?> holder : all) {
            // The Patterns tab is the list with only the recipes this Fabricator has a pattern for.
            if (patternsOn && !savedIds.contains(holder.id())) {
                continue;
            }
            // The Orders tab is the list with only the recipes this Fabricator holds a standing order for.
            if (ordersOn && !orderOf.containsKey(holder.id())) {
                continue;
            }
            if (typed.isEmpty() || names.get(holder).contains(typed)) {
                list.add(holder);
            }
        }
        list.sort(Comparator.<RecipeHolder<?>>comparingInt(holder -> RecipeRows.searchRank(names.get(holder), typed))
                .thenComparing(holder -> !affordable.contains(holder))
                .thenComparing(names::get)
                .thenComparing(holder -> holder.id().toString()));
        shown = list;
        scroll = Mth.clamp(scroll, 0, Math.max(0, shown.size() - ROWS));
        int index = kept == null ? -1 : shown.indexOf(kept);
        if (index >= 0) {
            RecipeRows.Place place = RecipeRows.follow(index, focusedRow.slot, ROWS, shown.size());
            scroll = place.scroll();
            if (rows.get(place.slot()) != focusedRow) {
                setFocused(rows.get(place.slot()));
            }
        }
        showRows();
    }

    @Override
    protected void containerTick() {
        long started = FrameCost.start();
        containerTickTimed();
        FrameCost.end(FrameCost.FABRICATOR_SCREEN_TICK, started);
    }

    private void containerTickTimed() {
        super.containerTick();
        menu.tickRefused();
        if (menu.patterns() != patternsSeen) {
            // The server sent another list of saved patterns: the stars, and the Patterns tab's rows, follow it.
            patternsSeen = menu.patterns();
            savedIds = java.util.Set.copyOf(patternsSeen);
            sort();
            requote();
        }
        if (menu.orders() != ordersSeen) {
            // The server sent another list of standing orders (or how they stand): the Orders tab's rows and their numbers follow it.
            ordersSeen = menu.orders();
            java.util.Map<net.minecraft.resources.ResourceLocation, StockOrders.Standing> byRecipe = new java.util.HashMap<>();
            for (StockOrders.Standing standing : ordersSeen) {
                byRecipe.put(standing.order().recipe(), standing);
            }
            orderOf = byRecipe;
            sort();
        }
        if (minecraft.player.tickCount % RECOUNT_TICKS == 0) {
            recount(false);
            requote();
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
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.pane(graphics, leftPos + VIEW_LEFT, topPos + PANES_TOP, leftPos + VIEW_RIGHT, topPos + VIEW_BOTTOM);
        Kit.pane(graphics, leftPos + RIGHT_LEFT, topPos + PANES_TOP, leftPos + RIGHT_RIGHT, topPos + QUEUE_BOTTOM);
        Kit.pane(graphics, leftPos + RIGHT_LEFT, topPos + OUTPUT_TOP, leftPos + RIGHT_RIGHT, topPos + OUTPUT_BOTTOM);
        Kit.inset(graphics, leftPos + LIST_X - 1, topPos + LIST_Y - 1, leftPos + LIST_X + LIST_WIDTH + 1, topPos + LIST_Y + ROWS * ROW + 1);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
        boolean working = !frameJobs.isEmpty();
        for (int cell = 0; cell < Config.FABRICATOR_QUEUE.get() && cell < QUEUE_CELLS; cell++) {
            Kit.slot(graphics, leftPos + QUEUE_X + (cell % QUEUE_COLUMNS) * FabricatorMenu.STEP - 1, topPos + QUEUE_Y + (cell / QUEUE_COLUMNS) * FabricatorMenu.STEP - 1,
                    cell == 0 && working);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.FABRICATOR_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        frameJobs = jobs();
        showSwitches();
        super.render(graphics, mouseX, mouseY, partialTick);
        if (keepOn) {
            renderKeep(graphics, mouseX, mouseY);
        } else if (gridOn) {
            renderGrid(graphics, mouseX, mouseY);
        } else if (storageOn) {
            renderStorage(graphics, mouseX, mouseY);
        } else if (treeOn) {
            renderTree(graphics, mouseX, mouseY);
        } else {
            renderList(graphics, mouseX, mouseY);
        }
        renderQueue(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
        if ((stripCut || stripLeft.says()) && mouseX >= leftPos + 6 && mouseX < leftPos + WIDTH - 6 && mouseY >= topPos + STRIP_Y && mouseY < topPos + STRIP_Y + StatusStrip.HEIGHT) {
            if (stripLeft.says()) {
                graphics.renderComponentTooltip(font, List.of(stripWord, Component.translatable(stripLeft.why().tipKey()).withColor(Kit.DIM)), mouseX, mouseY);
            } else {
                graphics.renderTooltip(font, stripWord, mouseX, mouseY);
            }
        }
    }

    /** {@code text} cut to {@code width}, with an ellipsis where it was cut (as the Replicator's lists do). */
    private String cut(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    /** What the tree takes from the shelf: each item with how many, as one line of words. */
    private static String words(java.util.Map<String, Long> counts) {
        List<String> parts = new ArrayList<>();
        counts.forEach((item, count) -> parts.add(count + " " + Fabricator.itemName(item).getString()));
        return String.join(", ", parts);
    }

    /**
     * The tree panel: the item and how many are asked for, then what asking would do, as the server will do it: the runs of each pattern,
     * what it takes, what it makes (the surplus with it), and what it costs; or why it can't be done. A tree that can be made is four
     * lines, one each: the room above the buttons is four lines, and a wrapped "Runs" line pushed "Makes" and "Costs" out of it, which are
     * what a player reads before queueing. A line that is longer is cut with an ellipsis and shown whole in a tooltip under the mouse.
     */
    private void renderTree(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + LIST_X + 4;
        int y = topPos + LIST_Y + 4;
        graphics.renderItem(treeIcon, x, y);
        graphics.drawString(font, cut(treeIcon.getHoverName().getString(), TREE_LESS_X - 28), x + 20, y + 4, Kit.TEXT, false);
        graphics.drawCenteredString(font, Integer.toString(treeCount), leftPos + LIST_X + (TREE_LESS_X + 14 + TREE_MORE_X) / 2, y + 4, Kit.TEXT);
        int textWidth = LIST_WIDTH - 12;
        List<Component> lines = new ArrayList<>();
        int colour = Kit.DIM;
        if (treeQuote instanceof TreeRecipes.Quote.Ready ready) {
            List<String> steps = new ArrayList<>();
            for (TreeRecipes.Used used : ready.steps()) {
                steps.add(used.runs() + " x " + Fabricator.itemName(used.known().pattern().item()).getString());
            }
            List<String> makes = new ArrayList<>();
            for (ItemStack made : ready.results()) {
                makes.add(made.getCount() + " " + made.getHoverName().getString());
            }
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.tree.runs", String.join(", ", steps)));
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.tree.takes", ready.plan().take().isEmpty() ? "-" : words(ready.plan().take())));
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.tree.makes", String.join(", ", makes)));
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.tree.cost", formatEnergy(ready.energy()), Mth.ceil(ready.dust().total()),
                    formatSeconds(ready.ticks() / 20.0)));
            colour = Kit.TEXT;
        } else if (treeQuote instanceof TreeRecipes.Quote.Cannot cannot) {
            lines.add(Fabricator.cannotText(cannot.why(), menu.far() != null, pay(), allMade::contains,
                    item -> routes.computeIfAbsent(item, id -> com.voidreclaimer.fabricator.MadeBy.route(minecraft.level, id))));
            colour = Kit.CAUTION;
        } else if (treeQuote instanceof TreeRecipes.Quote.NoRoom) {
            lines.add(Component.translatable("message.void_reclaimer.fabricator.tree.no_room"));
            colour = Kit.CAUTION;
        } else if (treeQuote instanceof TreeRecipes.Quote.Short) {
            lines.add(Component.translatable(Fabricator.refusalKey(com.voidreclaimer.fabricator.FabricatorRules.Result.MISSING_ITEMS, menu.far() != null, pay())));
            colour = Kit.CAUTION;
        }
        int lineY = y + 22;
        int bottom = topPos + LIST_Y + ROWS * ROW - 20;
        boolean ready = treeQuote instanceof TreeRecipes.Quote.Ready;
        List<net.minecraft.util.FormattedCharSequence> whole = null;
        for (Component line : lines) {
            if (ready) {
                String text = line.getString();
                if (lineY + 9 <= bottom) {
                    graphics.drawString(font, cut(text, textWidth), x, lineY, colour, false);
                    if (font.width(text) > textWidth && inside(mouseX, mouseY, x, lineY, textWidth, 9)) {
                        whole = font.split(line, TREE_TIP_WIDTH);
                    }
                }
                lineY += 10;
                continue;
            }
            for (net.minecraft.util.FormattedCharSequence part : font.split(line, textWidth)) {
                if (lineY + 9 <= bottom) {
                    graphics.drawString(font, part, x, lineY, colour, false);
                }
                lineY += 10;
            }
        }
        if (whole != null) {
            graphics.renderTooltip(font, whole, mouseX, mouseY);
        }
    }

    /** How an order stands, in words: stocked, making more, ready to queue a job at the next check, or short and why. */
    private static Component keepState(StockOrders.Standing order) {
        return switch (order.state()) {
            case STOCKED -> Component.translatable("screen.void_reclaimer.fabricator.keep.stocked");
            case MAKING -> Component.translatable("screen.void_reclaimer.fabricator.keep.making");
            case SHORT -> order.result() == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED
                    ? Component.translatable("screen.void_reclaimer.fabricator.keep.ready")
                    : Component.translatable("screen.void_reclaimer.fabricator.keep.why." + order.result().name().toLowerCase(Locale.ROOT));
        };
    }

    /**
     * The Keep panel: the recipe's result and how many it is asked to keep, then how the order stands as the server last said (or that
     * there is none, or why one can't be given), in the room above the buttons.
     */
    private void renderKeep(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + LIST_X + 4;
        int y = topPos + LIST_Y + 4;
        graphics.renderItem(keepIcon, x, y);
        graphics.drawString(font, cut(keepIcon.getHoverName().getString(), LIST_WIDTH - 32), x + 20, y + 4, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.fabricator.keep.label"), x, y + 22 + 3, Kit.DIM, false);
        StockOrders.Standing order = keepOrder();
        int most = Config.FABRICATOR_STOCK_ORDERS.get();
        boolean full = order == null && menu.orders().size() + menu.unreadOrders() >= most;
        List<Component> lines = new ArrayList<>();
        int colour = Kit.DIM;
        if (most <= 0) {
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.keep.off"));
            colour = Kit.CAUTION;
        } else if (order == null) {
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.keep.none"));
            if (full) {
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.keep.full", menu.orders().size() + menu.unreadOrders(), most));
                colour = Kit.CAUTION;
            }
        } else {
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.keep.holds", order.held(), order.order().keep()));
            lines.add(keepState(order));
            colour = order.state() == StockOrders.State.SHORT && order.result() != com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED ? Kit.CAUTION : Kit.TEXT;
        }
        int lineY = y + 44;
        int bottom = topPos + LIST_Y + ROWS * ROW - 20;
        for (Component line : lines) {
            for (net.minecraft.util.FormattedCharSequence part : font.split(line, LIST_WIDTH - 12)) {
                if (lineY + 9 <= bottom) {
                    graphics.drawString(font, part, x, lineY, colour, false);
                }
                lineY += 10;
            }
        }
        keepSet.active = keepCount >= 1 && most > 0 && !full && (order == null || order.order().keep() != keepCount);
        keepStop.active = order != null;
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        if (shown.isEmpty()) {
            // The Patterns tab with nothing typed says how to save one; otherwise nothing is there, or nothing matches the search.
            boolean nothingSaved = patternsOn && savedIds.isEmpty() && (search == null || search.getValue().isBlank());
            boolean noOrders = ordersOn && orderOf.isEmpty() && (search == null || search.getValue().isBlank());
            // Wrapped to the list's width: a sentence on one line ran out over the queue.
            graphics.drawWordWrap(font, Component.translatable(nothingSaved ? "screen.void_reclaimer.fabricator.patterns.empty"
                            : noOrders ? "screen.void_reclaimer.fabricator.orders.empty"
                            : all.isEmpty() ? "screen.void_reclaimer.fabricator.no_recipes" : "screen.void_reclaimer.fabricator.no_match"),
                    x + 6, y + 6, LIST_WIDTH - 12, Kit.DIM);
        }
        List<Component> hover = null;
        int rowWidth = LIST_WIDTH - SCROLL_WIDTH - 2;
        for (int i = scroll; i < Math.min(shown.size(), scroll + ROWS); i++) {
            RecipeHolder<?> holder = shown.get(i);
            int rowY = y + (i - scroll) * ROW;
            boolean can = affordable.contains(holder);
            boolean over = inside(mouseX, mouseY, x, rowY, rowWidth, ROW);
            boolean saved = savedIds.contains(holder.id());
            boolean overStar = over && !ordersOn && mouseX >= x + rowWidth - STAR_WIDTH;
            StockOrders.Standing standing = ordersOn ? orderOf.get(holder.id()) : null;
            if (over) {
                graphics.fill(x, rowY, x + rowWidth, rowY + ROW, Kit.ROW);
            }
            if (i - scroll < rows.size() && rows.get(i - scroll).ringed()) {
                // Reached by Tab or the arrows: the AI's cyan round the row, as in the Replicator.
                graphics.renderOutline(x, rowY, rowWidth, ROW, Kit.ACCENT);
            }
            ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
            graphics.renderItem(result, x + 1, rowY + 1);
            graphics.renderItemDecorations(font, result, x + 1, rowY + 1);
            if (!can) {
                // Greyed: a dark veil over the icon, and the name dimmed.
                graphics.fill(x + 1, rowY + 1, x + 17, rowY + 17, 0x9A1E182F);
            }
            // Cut with "..." as the Replicator's rows are, so a long name ("Heavy Weighted Pressure Plate") never stops mid-word unmarked;
            // the row's tooltip has it whole.
            String name = CutLines.fit(font::width, result.getHoverName().getString(), rowWidth - 24 - (standing != null ? ORDER_WIDTH : STAR_WIDTH));
            graphics.drawString(font, name, x + 21, rowY + 5, can ? Kit.TEXT : Kit.DIM, false);
            if (standing != null) {
                // What it holds of what it keeps, coloured by how it stands: cyan when stocked, plain when it is making more, caution when it can't.
                String count = standing.held() + "/" + standing.order().keep();
                graphics.drawString(font, count, x + rowWidth - 3 - font.width(count), rowY + 5, orderColour(standing), false);
            } else if (saved || over) {
                // The star saves the recipe as a pattern, or forgets it: filled when it is saved, hollow when the mouse is on the row.
                graphics.drawString(font, saved ? "★" : "☆", x + rowWidth - STAR_WIDTH + 3, rowY + 5, saved ? Kit.ACCENT : overStar ? Kit.TEXT : Kit.DIM, false);
            }
            if (over) {
                hover = standing != null ? orderTooltip(holder, standing) : overStar ? starTooltip(saved) : tooltip(holder, can);
            }
        }
        if (shown.size() > ROWS) {
            int track = ROWS * ROW;
            int thumb = Math.max(8, track * ROWS / shown.size());
            int top = y + (track - thumb) * scroll / Math.max(1, shown.size() - ROWS);
            int sx = x + LIST_WIDTH - SCROLL_WIDTH;
            graphics.fill(sx, y, sx + SCROLL_WIDTH, y + track, Kit.OUTLINE);
            graphics.fill(sx, top, sx + SCROLL_WIDTH, top + thumb, Kit.RIM);
        }
        if (hover != null) {
            graphics.renderComponentTooltip(font, hover, mouseX, mouseY);
        }
    }

    /** The kinds of the storage the search lets through, worked out again only when the server sent another view or the search changed. */
    private void refreshStorage() {
        StorageView.View now = menu.view();
        String raw = search == null ? "" : search.getValue();
        if (now == storageSeen && raw.equals(storageSearch)) {
            return;
        }
        storageSeen = now;
        storageSearch = raw;
        String typed = raw.trim().toLowerCase(Locale.ROOT);
        List<StorageView.Entry> list = new ArrayList<>();
        for (StorageView.Entry entry : now.entries()) {
            if (typed.isEmpty() || entry.stack().getHoverName().getString().toLowerCase(Locale.ROOT).contains(typed)
                    || net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.stack().getItem()).getPath().contains(typed)) {
                list.add(entry);
            }
        }
        storageShown = list;
        storageCounts = new String[list.size()];
        for (int i = 0; i < storageCounts.length; i++) {
            storageCounts[i] = StorageView.countText(list.get(i).count());
        }
        storageScroll = Mth.clamp(storageScroll, 0, storageMaxScroll());
    }

    private int storageMaxScroll() {
        return Math.max(0, (storageShown.size() + STORAGE_COLUMNS - 1) / STORAGE_COLUMNS - ROWS);
    }

    /** Which of the Storage tab's kinds is under the mouse, or -1. */
    private int storageIndexAt(double mouseX, double mouseY) {
        double dx = mouseX - (leftPos + LIST_X + 1);
        double dy = mouseY - (topPos + LIST_Y);
        if (dx < 0 || dy < 0) {
            return -1;
        }
        int col = (int) (dx / ROW);
        int row = (int) (dy / ROW);
        if (col >= STORAGE_COLUMNS || row >= ROWS) {
            return -1;
        }
        int index = (storageScroll + row) * STORAGE_COLUMNS + col;
        return index < storageShown.size() ? index : -1;
    }

    /** The Storage tab: every item the storage holds, most first, with what it holds of each; a tooltip says what the clicks do. */
    private void renderStorage(GuiGraphics graphics, int mouseX, int mouseY) {
        refreshStorage();
        int x0 = leftPos + LIST_X + 1;
        int y0 = topPos + LIST_Y;
        if (storageShown.isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable(storageSeen.kinds() == 0 ? "screen.void_reclaimer.fabricator.storage.empty" : "screen.void_reclaimer.fabricator.no_match"),
                    x0 + 5, y0 + 6, LIST_WIDTH - 12, Kit.DIM);
        }
        int hovered = storageIndexAt(mouseX, mouseY);
        for (int cell = 0; cell < ROWS * STORAGE_COLUMNS; cell++) {
            int index = storageScroll * STORAGE_COLUMNS + cell;
            if (index >= storageShown.size()) {
                break;
            }
            ItemStack stack = storageShown.get(index).stack();
            int cx = x0 + (cell % STORAGE_COLUMNS) * ROW;
            int cy = y0 + (cell / STORAGE_COLUMNS) * ROW;
            if (index == hovered) {
                graphics.fill(cx, cy, cx + ROW, cy + ROW, Kit.ROW);
            }
            graphics.renderItem(stack, cx + 1, cy + 1);
            graphics.renderItemDecorations(font, stack, cx + 1, cy + 1, storageCounts[index]);
        }
        int kinds = (storageShown.size() + STORAGE_COLUMNS - 1) / STORAGE_COLUMNS;
        if (kinds > ROWS) {
            int track = ROWS * ROW;
            int thumb = Math.max(8, track * ROWS / kinds);
            int top = y0 + (track - thumb) * storageScroll / Math.max(1, kinds - ROWS);
            int sx = leftPos + LIST_X + LIST_WIDTH - SCROLL_WIDTH;
            graphics.fill(sx, y0, sx + SCROLL_WIDTH, y0 + track, Kit.OUTLINE);
            graphics.fill(sx, top, sx + SCROLL_WIDTH, top + thumb, Kit.RIM);
        }
        if (hovered >= 0) {
            StorageView.Entry entry = storageShown.get(hovered);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, entry.stack()));
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.count", String.format(Locale.ROOT, "%,d", entry.count())).withColor(Kit.ACCENT));
            if (menu.far() != null) {
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.far").withColor(Kit.DIM));
            } else {
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.take").withColor(Kit.DIM));
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.take_one").withColor(Kit.DIM));
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.take_quick").withColor(Kit.DIM));
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.storage.put").withColor(Kit.DIM));
            }
            if (storageSeen.truncated()) {
                int more = storageSeen.kinds() - storageSeen.entries().size();
                lines.add(Component.translatable(more == 1 ? "screen.void_reclaimer.fabricator.storage.more_one" : "screen.void_reclaimer.fabricator.storage.more", more).withColor(Kit.CAUTION));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** The Grid: the ghost cells, what they lay out, and its name or how to begin. */
    private void renderGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        List<ItemStack> pattern = pattern();
        RecipeHolder<CraftingRecipe> recipe = laidRecipe();
        List<Component> hover = null;
        for (int cell = 0; cell < FabricatorBlockEntity.PATTERN_SLOTS; cell++) {
            int cx = leftPos + GRID_X + (cell % 3) * ROW;
            int cy = topPos + GRID_Y + (cell / 3) * ROW;
            Kit.slot(graphics, cx - 1, cy - 1, false);
            ItemStack ghost = cell < pattern.size() ? pattern.get(cell) : ItemStack.EMPTY;
            if (!ghost.isEmpty()) {
                graphics.renderItem(ghost, cx, cy);
                // A ghost: veiled, as it is no item.
                graphics.fill(cx, cy, cx + 16, cy + 16, 0x701E182F);
                if (inside(mouseX, mouseY, cx - 1, cy - 1, ROW, ROW)) {
                    hover = List.of(ghost.getHoverName(), Component.translatable("screen.void_reclaimer.fabricator.ghost").withColor(Kit.DIM));
                }
            }
        }
        graphics.drawString(font, "\u2192", leftPos + RESULT_X - 13, topPos + RESULT_Y + 4, Kit.DIM, false);
        int rx = leftPos + RESULT_X;
        int ry = topPos + RESULT_Y;
        Kit.slot(graphics, rx - 1, ry - 1, recipe != null);
        Component line;
        int color;
        if (recipe != null) {
            ItemStack result = recipe.value().getResultItem(minecraft.level.registryAccess());
            graphics.renderItem(result, rx, ry);
            graphics.renderItemDecorations(font, result, rx, ry);
            boolean can = affordable.contains(recipe);
            if (inside(mouseX, mouseY, rx - 1, ry - 1, ROW, ROW)) {
                hover = tooltip(recipe, can);
            }
            line = result.getHoverName();
            color = can ? Kit.TEXT : Kit.DIM;
        } else {
            line = Component.translatable(pattern.stream().allMatch(ItemStack::isEmpty) ? "screen.void_reclaimer.fabricator.lay_out" : "screen.void_reclaimer.fabricator.no_recipe");
            color = Kit.DIM;
        }
        make.active = recipe != null;
        graphics.drawWordWrap(font, line, leftPos + GRID_X, topPos + NAME_Y, LIST_WIDTH - 20, color);
        if (hover != null) {
            graphics.renderComponentTooltip(font, hover, mouseX, mouseY);
        }
    }

    /** The colour of an order's count in the Orders tab. */
    private static int orderColour(StockOrders.Standing standing) {
        return switch (standing.state()) {
            case STOCKED -> Kit.ACCENT;
            case MAKING -> Kit.TEXT;
            case SHORT -> standing.result() == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED ? Kit.TEXT : Kit.CAUTION;
        };
    }

    /** An Orders tab row's tooltip: what it makes, what it holds of what it keeps and how that stands, and what a click does. */
    private List<Component> orderTooltip(RecipeHolder<?> holder, StockOrders.Standing standing) {
        List<Component> lines = new ArrayList<>();
        lines.add(holder.value().getResultItem(minecraft.level.registryAccess()).getHoverName());
        lines.add(Component.translatable("screen.void_reclaimer.fabricator.keep.holds", standing.held(), standing.order().keep()).withColor(Kit.DIM));
        lines.add(keepState(standing).copy().withColor(orderColour(standing)));
        lines.add(Component.translatable("screen.void_reclaimer.fabricator.orders.hint").withColor(Kit.DIM));
        return lines;
    }

    /** "Brass Sheet" for an input of one, "1 Plate, 2 Brass Sheet" for more. */
    private static Component takesWhich(List<ItemStack> taken, int needed) {
        net.minecraft.network.chat.MutableComponent names = Component.empty();
        for (int i = 0; i < taken.size(); i++) {
            if (i > 0) {
                names.append(", ");
            }
            ItemStack stack = taken.get(i);
            names.append(needed == 1 ? stack.getHoverName() : Component.translatable("screen.void_reclaimer.fabricator.takes_which.some", stack.getCount(), stack.getHoverName()));
        }
        return names;
    }

    /** A row's tooltip: what it makes and takes, what's missing, and what a click does. */
    private List<Component> tooltip(RecipeHolder<?> holder, boolean can) {
        List<Component> lines = new ArrayList<>();
        ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
        lines.add(result.getCount() > 1 ? Component.translatable("screen.void_reclaimer.fabricator.makes", result.getHoverName(), result.getCount()) : result.getHoverName());
        com.voidreclaimer.fabricator.PayFrom pay = pay();
        List<ItemStack> inventory = paying(pay);
        int storageSlots = storageSlots(pay);
        com.voidreclaimer.fabricator.FabricatingRecipe own = holder.value() instanceof com.voidreclaimer.fabricator.FabricatingRecipe fabricating ? fabricating : null;
        List<Fabricator.Need> needs = own != null ? Fabricator.ownNeeds(inventory, storageSlots, own)
                : holder.value() instanceof CraftingRecipe crafting ? Fabricator.needs(inventory, storageSlots, crafting) : List.of();
        List<List<ItemStack>> takes = own != null ? Fabricator.ownTakes(inventory, storageSlots, own) : List.of();
        for (int at = 0; at < needs.size(); at++) {
            Fabricator.Need need = needs.get(at);
            ItemStack[] items = need.ingredient().getItems();
            Component what = items.length == 0 ? Component.literal("?") : items[0].getHoverName();
            // What the body holds, and what the storage does beside it: "3 (+12 in storage)".
            // From afar the row is the storage's alone: just its count.
            Component have = need.inStorage() > 0 && menu.far() == null
                    ? Component.translatable("screen.void_reclaimer.fabricator.in_storage", need.inBody(), need.inStorage())
                    : Component.literal(Integer.toString(need.held()));
            // An input a tag pays reads as the tag's first item: say which items it will really take when any is another.
            List<ItemStack> standIns = at < takes.size() ? Fabricator.standIns(need.ingredient(), takes.get(at)) : List.of();
            Component line = standIns.isEmpty() ? Component.translatable("screen.void_reclaimer.fabricator.takes", need.needed(), what, have)
                    : Component.translatable("screen.void_reclaimer.fabricator.takes_which", need.needed(), what, takesWhich(standIns, need.needed()), have);
            lines.add(line.copy().withColor(need.missing() > 0 ? Kit.CAUTION : Kit.DIM));
        }
        if (own != null) {
            var access = minecraft.level.registryAccess();
            var dust = dust();
            for (var kind : com.voidreclaimer.dust.DustKinds.ordered(access, own.cost().amounts().keySet())) {
                float amount = own.cost().get(kind);
                if (amount > 0f) {
                    float held = dust.amounts().getOrDefault(kind, 0f);
                    lines.add(Component.translatable("screen.void_reclaimer.fabricator.dust", Mth.ceil(amount), com.voidreclaimer.dust.DustKinds.name(access, kind), Mth.floor(held))
                            .withColor(held + 1e-4f < amount ? Kit.CAUTION : Kit.DIM));
                }
            }
        }
        lines.add(Component.translatable("screen.void_reclaimer.fabricator.job",
                formatEnergy(own != null ? own.energy() : Config.FABRICATOR_ENERGY.get()),
                formatSeconds((own != null ? own.ticks() : Config.FABRICATOR_CRAFT_TICKS.get()) / 20.0)).withColor(Kit.DIM));
        lines.add(Component.translatable("screen.void_reclaimer.fabricator.tree.hint").withColor(Kit.DIM));
        lines.add(Component.translatable(can ? "screen.void_reclaimer.fabricator.click" : "screen.void_reclaimer.fabricator.missing").withColor(can ? Kit.ACCENT : Kit.CAUTION));
        return lines;
    }

    /**
     * What a click on a row's star does: forgets the pattern, or saves one; or why it can't, which the server would refuse (patterns off,
     * or as many as the most, those that can't be read counted too).
     */
    private List<Component> starTooltip(boolean saved) {
        if (saved) {
            return List.of(Component.translatable("screen.void_reclaimer.fabricator.pattern.forget").withColor(Kit.ACCENT));
        }
        int most = Config.FABRICATOR_PATTERNS.get();
        int held = menu.patterns().size() + menu.unreadPatterns();
        if (most == 0) {
            return List.of(Component.translatable("screen.void_reclaimer.fabricator.pattern.off").withColor(Kit.CAUTION));
        }
        if (held >= most) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.pattern.full", held, most).withColor(Kit.CAUTION));
            if (menu.unreadPatterns() > 0) {
                lines.add(Component.translatable("screen.void_reclaimer.fabricator.pattern.unread", menu.unreadPatterns()).withColor(Kit.DIM));
            }
            return lines;
        }
        return List.of(Component.translatable("screen.void_reclaimer.fabricator.pattern.save").withColor(Kit.ACCENT));
    }

    /** Saves the recipe as a pattern, or forgets its pattern: the server checks it again and the star follows what it says. */
    private void togglePattern(RecipeHolder<?> holder) {
        PacketDistributor.sendToServer(savedIds.contains(holder.id()) ? FabricatorActionPayload.forgetPattern(menu.pos(), holder.id())
                : FabricatorActionPayload.savePattern(menu.pos(), holder.id()));
    }

    private void renderQueue(GuiGraphics graphics, int mouseX, int mouseY) {
        List<FabricatorJob> jobs = frameJobs;
        Component hover = null;
        for (int i = 0; i < jobs.size() && i < QUEUE_CELLS; i++) {
            int cx = leftPos + QUEUE_X + (i % QUEUE_COLUMNS) * FabricatorMenu.STEP;
            int cy = topPos + QUEUE_Y + (i / QUEUE_COLUMNS) * FabricatorMenu.STEP;
            ItemStack result = jobs.get(i).result();
            graphics.renderItem(result, cx, cy);
            graphics.renderItemDecorations(font, result, cx, cy);
            if (i == 0) {
                int total = Math.max(1, menu.value(FabricatorMenu.TOTAL));
                int done = Mth.clamp(menu.value(FabricatorMenu.PROGRESS), 0, total);
                boolean waiting = menu.value(FabricatorMenu.WAITING) != 0;
                graphics.fill(cx, cy + 15, cx + 16, cy + 17, Kit.OUTLINE);
                graphics.fill(cx, cy + 15, cx + 16 * done / total, cy + 17, waiting ? Kit.CAUTION : Kit.CYAN);
            }
            if (inside(mouseX, mouseY, cx - 1, cy - 1, FabricatorMenu.STEP, FabricatorMenu.STEP)) {
                hover = Component.translatable("screen.void_reclaimer.fabricator.cancel", result.getHoverName());
            }
        }
        if (hover != null) {
            graphics.renderTooltip(font, hover, mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // On plates: where the screen is tight, the frame's circuit band reaches in under the labels.
        Kit.label(graphics, font, title, LIST_X, TITLE_Y, Kit.ACCENT);
        // The panes' headers: the queue's count and the output's filled slots, each with its bar. The "Inventory" label is gone, as on the
        // other machines on the standard.
        PaneHeader.draw(graphics, font, HEADER_LEFT, QUEUE_HEADER_Y, HEADER_RIGHT, Component.translatable("screen.void_reclaimer.pane.queue"),
                frameJobs.size(), Config.FABRICATOR_QUEUE.get());
        int filled = 0;
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            if (menu.getSlot(slot).hasItem()) {
                filled++;
            }
        }
        PaneHeader.draw(graphics, font, HEADER_LEFT, OUTPUT_HEADER_Y, HEADER_RIGHT, Component.translatable("screen.void_reclaimer.pane.output"),
                filled, FabricatorBlockEntity.OUTPUT_SLOTS);
        List<FabricatorJob> jobs = frameJobs;
        int kept = jobs.isEmpty() && menu.far() == null ? firstKeptOut(FabricatorBlockEntity.OUTPUT_SLOTS, slot -> menu.getSlot(slot).hasItem(),
                slot -> com.voidreclaimer.body.PackFull.takes(minecraft.player.getInventory(), menu.getSlot(slot).getItem())) : -1;
        // Finished work the pack has no room for: "Idle" said nothing of it, and a shift-click did nothing (replay finding 66).
        boolean packFull = kept >= 0;
        boolean waiting = menu.value(FabricatorMenu.WAITING) != 0;
        int total = jobs.isEmpty() ? 1 : Math.max(1, menu.value(FabricatorMenu.TOTAL));
        int progress = jobs.isEmpty() ? 0 : Math.min(menu.value(FabricatorMenu.PROGRESS), total);
        // What the storage would not take, just now from the player's hand or since from the output, says more than idle, full or working.
        FabricatorBlockEntity block = block();
        stripLeft = leftOver(storageOn ? menu.refused() : StorageRefusal.Left.NOTHING, block == null ? StorageRefusal.Left.NOTHING : block.keptOut());
        stripWord = stripLeft.says() ? stripLeft.line() : Component.translatable(stripKey(packFull, jobs.isEmpty(), waiting));
        stripCut = StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, stripState(packFull || stripLeft.says(), jobs.isEmpty(), waiting), stripWord, progress, total,
                waiting ? Kit.CAUTION : Kit.CYAN);
        if (menu.value(FabricatorMenu.POWERED) != 0) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.fabricator.powered", Config.FABRICATOR_FE_SPEED.get()), QUEUE_X, POWERED_Y, Kit.CYAN, false);
        }
    }

    /** The strip's word, cut or whole, and whether it was cut: read whole under the mouse in another language's longer words. */
    private Component stripWord = Component.empty();
    private boolean stripCut;
    /** What the strip says the storage left over, if that is what it says; the tooltip then adds what to do about it. */
    private StorageRefusal.Left stripLeft = StorageRefusal.Left.NOTHING;

    /** Which of the two the strip says: what the player's own put left over ({@code put}), while that is fresh, else what waits in the output. Pure. */
    static StorageRefusal.Left leftOver(StorageRefusal.Left put, StorageRefusal.Left output) {
        return put.says() ? put : output;
    }

    /**
     * The strip's mark: ▲ while finished work waits (the pack or the output full), a dim ■ while idle (nothing queued, nothing wrong), ✓ while
     * working. Pure.
     */
    static StatusStrip.State stripState(boolean packFull, boolean idle, boolean waiting) {
        if (packFull) {
            return StatusStrip.WARNING;
        }
        if (idle) {
            return StatusStrip.OFF;
        }
        return waiting ? StatusStrip.WARNING : StatusStrip.RUNNING;
    }

    /** The strip's word key, in the order {@link #stripState} reads them: the pack full first, then idle, the output full, working. Pure. */
    static String stripKey(boolean packFull, boolean idle, boolean waiting) {
        if (packFull) {
            return "screen.void_reclaimer.fabricator.pack_full";
        }
        if (idle) {
            return "goggles.void_reclaimer.fabricator.idle";
        }
        return waiting ? "screen.void_reclaimer.fabricator.full" : "screen.void_reclaimer.fabricator.strip.working";
    }

    /**
     * The first output slot whose stack the body's pack has no room for, or -1: what the status names while no job runs (the owner's
     * answer of 2026-11-26, row n1126b-fabricator-pack-full-word). Pure.
     */
    static int firstKeptOut(int slots, java.util.function.IntPredicate holds, java.util.function.IntPredicate packTakes) {
        for (int slot = 0; slot < slots; slot++) {
            if (holds.test(slot) && !packTakes.test(slot)) {
                return slot;
            }
        }
        return -1;
    }

    private static String formatSeconds(double seconds) {
        return seconds == Math.rint(seconds) ? Long.toString(Math.round(seconds)) : String.format(Locale.ROOT, "%.1f", seconds);
    }

    private static String formatEnergy(double energy) {
        return energy == Math.rint(energy) ? Long.toString(Math.round(energy)) : String.format(Locale.ROOT, "%.1f", energy);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // A click anywhere but the search box ends typing, so JEI's keys and the inventory key work again.
        if (search.isFocused() && !search.isMouseOver(mouseX, mouseY)) {
            search.setFocused(false);
            setFocused(null);
        }
        if (keepBox.isFocused() && !keepBox.isMouseOver(mouseX, mouseY)) {
            keepBox.setFocused(false);
            setFocused(null);
        }
        if (gridOn && !keepOn) {
            for (int cell = 0; cell < FabricatorBlockEntity.PATTERN_SLOTS; cell++) {
                if (inside(mouseX, mouseY, leftPos + GRID_X + (cell % 3) * ROW - 1, topPos + GRID_Y + (cell / 3) * ROW - 1, ROW, ROW)) {
                    // What the cursor holds lays its ghost; an empty cursor, or a right-click, empties the cell. Nothing leaves the cursor.
                    ItemStack held = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? ItemStack.EMPTY : menu.getCarried();
                    PacketDistributor.sendToServer(new com.voidreclaimer.network.FabricatorPatternPayload(menu.pos(), cell, held.copyWithCount(Math.min(1, held.getCount()))));
                    return true;
                }
            }
        }
        if (storageOn && !keepOn && inside(mouseX, mouseY, leftPos + LIST_X, topPos + LIST_Y, LIST_WIDTH, ROWS * ROW)) {
            refreshStorage();
            // From afar the storage is shown, never taken from or put into: the server refuses both.
            if (menu.far() != null) {
                return true;
            }
            if (!menu.getCarried().isEmpty()) {
                // An item on the cursor goes into the storage, wherever in the tab it is dropped.
                PacketDistributor.sendToServer(FabricatorStorageActionPayload.put(menu.pos()));
                return true;
            }
            int index = storageIndexAt(mouseX, mouseY);
            if (index >= 0) {
                ItemStack kind = storageShown.get(index).stack();
                int amount = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? 1 : kind.getMaxStackSize();
                PacketDistributor.sendToServer(FabricatorStorageActionPayload.take(menu.pos(), kind, amount, Screen.hasShiftDown()));
                return true;
            }
        }
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        int rowWidth = LIST_WIDTH - SCROLL_WIDTH - 2;
        for (int i = scroll; !gridOn && !storageOn && !treeOn && !keepOn && i < Math.min(shown.size(), scroll + ROWS); i++) {
            if (inside(mouseX, mouseY, x, y + (i - scroll) * ROW, rowWidth, ROW)) {
                if (!ordersOn && mouseX >= x + rowWidth - STAR_WIDTH) {
                    togglePattern(shown.get(i));
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    // A right-click asks for a whole tree of what the row makes, shown before it is queued.
                    openTree(shown.get(i));
                } else if (ordersOn) {
                    // In the Orders tab a click changes or stops the order, as the Grid's Keep button does for the recipe laid out.
                    openKeep(shown.get(i).id(), shown.get(i).value().getResultItem(minecraft.level.registryAccess()));
                } else {
                    queue(shown.get(i));
                }
                return true;
            }
        }
        if (!gridOn && !storageOn && !treeOn && !keepOn && shown.size() > ROWS && inside(mouseX, mouseY, x + LIST_WIDTH - SCROLL_WIDTH, y, SCROLL_WIDTH, ROWS * ROW)) {
            scroll = Mth.clamp((int) Math.round((mouseY - y) / (ROWS * ROW) * (shown.size() - ROWS)), 0, shown.size() - ROWS);
            return true;
        }
        List<FabricatorJob> jobs = jobs();
        for (int i = 0; i < jobs.size() && i < QUEUE_CELLS; i++) {
            int cx = leftPos + QUEUE_X + (i % QUEUE_COLUMNS) * FabricatorMenu.STEP;
            int cy = topPos + QUEUE_Y + (i / QUEUE_COLUMNS) * FabricatorMenu.STEP;
            if (inside(mouseX, mouseY, cx - 1, cy - 1, FabricatorMenu.STEP, FabricatorMenu.STEP)) {
                PacketDistributor.sendToServer(FabricatorActionPayload.cancel(menu.pos(), i, jobs.get(i).recipe()));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (storageOn && !keepOn && inside(mouseX, mouseY, leftPos + LIST_X, topPos + LIST_Y, LIST_WIDTH, ROWS * ROW)) {
            storageScroll = Mth.clamp(storageScroll - (int) Math.signum(scrollY), 0, storageMaxScroll());
            return true;
        }
        if (!gridOn && !treeOn && !keepOn && inside(mouseX, mouseY, leftPos + LIST_X, topPos + LIST_Y, LIST_WIDTH, ROWS * ROW)) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, shown.size() - ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** One of {@code holder}'s jobs, or with Shift held as many as the queue takes; the server checks it again. */
    private void queue(RecipeHolder<?> holder) {
        int count = Screen.hasShiftDown() ? Config.FABRICATOR_QUEUE.get() : 1;
        PacketDistributor.sendToServer(FabricatorActionPayload.queue(menu.pos(), holder.id(), count));
    }

    /**
     * While the search box is in use, a key is for the box: a letter must not move the hotbar, nor E close the screen. Tab still leaves
     * it, for the rows (UI 4.4c).
     */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB && search.isFocused()) {
            return search.keyPressed(key, scan, modifiers) || search.canConsumeInput();
        }
        if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB && keepBox.isFocused()) {
            return keepBox.keyPressed(key, scan, modifiers) || keepBox.canConsumeInput();
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /**
     * A visible row of the list as a widget (UI 4.4c): Tab and the arrows reach it, Enter makes one and Shift+Enter fills the queue, as a
     * click and a shift-click do, and the narrator reads what the row's tooltip shows ({@link RecipeRows#fabricator}). It draws nothing
     * itself: the screen draws the row, the ring when the keyboard reached it, and takes the mouse's clicks.
     */
    private final class FabricatorRow extends AbstractButton {
        private final int slot;

        FabricatorRow(int slot, int x, int y) {
            super(x, y, LIST_WIDTH - SCROLL_WIDTH - 2, ROW, Component.empty());
            this.slot = slot;
        }

        @javax.annotation.Nullable
        private RecipeHolder<?> recipe() {
            return scroll + slot < shown.size() ? shown.get(scroll + slot) : null;
        }

        /** Whether the keyboard reached this row, for the ring the screen draws round it. */
        boolean ringed() {
            return visible && isFocused() && minecraft.getLastInputType().isKeyboard();
        }

        @Override
        public void onPress() {
            RecipeHolder<?> holder = recipe();
            if (holder != null && ordersOn) {
                openKeep(holder.id(), holder.value().getResultItem(minecraft.level.registryAccess()));
            } else if (holder != null) {
                queue(holder);
            }
        }

        /** Silent, as a click on a row is. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        /** Down from the last visible row scrolls the list on, and up from the first back; elsewhere the arrows move the focus. */
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (visible && (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP)) {
                int next = RecipeRows.scrollAfter(slot, scroll, ROWS, shown.size(), key == GLFW.GLFW_KEY_DOWN);
                if (next != scroll) {
                    scroll = next;
                    return true;
                }
                return false;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            RecipeHolder<?> holder = recipe();
            if (holder == null || minecraft.player == null || minecraft.level == null) {
                return;
            }
            boolean can = affordable.contains(holder);
            List<Component> lines = tooltip(holder, can);
            // The tooltip's last line says what a click does; the narrator says how to use a focused row instead.
            output.add(NarratedElementType.TITLE, RecipeRows.fabricator(scroll + slot, shown.size(), lines.subList(0, lines.size() - 1), can));
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    /**
     * The item under the mouse, for JEI's recipe and uses keys (UI 4.6c): a list row's result, a ghost cell or the Grid's result, or a
     * queued job. Null over anything else.
     */
    @javax.annotation.Nullable
    public ReplicatorScreen.ItemHit itemAt(double mouseX, double mouseY) {
        if (minecraft == null || minecraft.level == null) {
            return null;
        }
        if (keepOn) {
            if (inside(mouseX, mouseY, leftPos + LIST_X + 3, topPos + LIST_Y + 3, 18, 18)) {
                return new ReplicatorScreen.ItemHit(keepIcon, leftPos + LIST_X + 4, topPos + LIST_Y + 4, 16, 16);
            }
        } else if (gridOn) {
            List<ItemStack> pattern = pattern();
            for (int cell = 0; cell < Math.min(pattern.size(), FabricatorBlockEntity.PATTERN_SLOTS); cell++) {
                int cx = leftPos + GRID_X + (cell % 3) * ROW;
                int cy = topPos + GRID_Y + (cell / 3) * ROW;
                if (!pattern.get(cell).isEmpty() && inside(mouseX, mouseY, cx - 1, cy - 1, ROW, ROW)) {
                    return new ReplicatorScreen.ItemHit(pattern.get(cell), cx, cy, 16, 16);
                }
            }
            RecipeHolder<CraftingRecipe> recipe = laidRecipe();
            int rx = leftPos + RESULT_X;
            int ry = topPos + RESULT_Y;
            if (recipe != null && inside(mouseX, mouseY, rx - 1, ry - 1, ROW, ROW)) {
                return new ReplicatorScreen.ItemHit(recipe.value().getResultItem(minecraft.level.registryAccess()), rx, ry, 16, 16);
            }
        } else if (storageOn) {
            int index = storageIndexAt(mouseX, mouseY);
            if (index >= 0) {
                int cell = index - storageScroll * STORAGE_COLUMNS;
                return new ReplicatorScreen.ItemHit(storageShown.get(index).stack(), leftPos + LIST_X + 2 + (cell % STORAGE_COLUMNS) * ROW,
                        topPos + LIST_Y + 1 + (cell / STORAGE_COLUMNS) * ROW, 16, 16);
            }
        } else {
            int x = leftPos + LIST_X;
            int y = topPos + LIST_Y;
            for (int i = scroll; i < Math.min(shown.size(), scroll + ROWS); i++) {
                int rowY = y + (i - scroll) * ROW;
                if (inside(mouseX, mouseY, x, rowY, LIST_WIDTH - SCROLL_WIDTH - 2, ROW)) {
                    return new ReplicatorScreen.ItemHit(shown.get(i).value().getResultItem(minecraft.level.registryAccess()), x + 1, rowY + 1, 16, 16);
                }
            }
        }
        for (int i = 0; i < frameJobs.size() && i < QUEUE_CELLS; i++) {
            int cx = leftPos + QUEUE_X + (i % QUEUE_COLUMNS) * FabricatorMenu.STEP;
            int cy = topPos + QUEUE_Y + (i / QUEUE_COLUMNS) * FabricatorMenu.STEP;
            if (inside(mouseX, mouseY, cx - 1, cy - 1, FabricatorMenu.STEP, FabricatorMenu.STEP)) {
                return new ReplicatorScreen.ItemHit(frameJobs.get(i).result(), cx, cy, 16, 16);
            }
        }
        return null;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /**
     * The click regions that are not widgets, for the GUI layout check (F6): the scroll bar and the queue's cells. The list's rows are
     * widgets since UI 4.4c ({@link FabricatorRow}), so the check lists them as such.
     */
    @Override
    public List<GuiLayout.Rect> debugRegions() {
        List<GuiLayout.Rect> rects = new ArrayList<>();
        if (gridOn && !keepOn) {
            for (int cell = 0; cell < FabricatorBlockEntity.PATTERN_SLOTS; cell++) {
                rects.add(new GuiLayout.Rect("ghost " + cell, leftPos + GRID_X + (cell % 3) * ROW - 1, topPos + GRID_Y + (cell / 3) * ROW - 1, ROW, ROW));
            }
            rects.add(new GuiLayout.Rect("result", leftPos + RESULT_X - 1, topPos + RESULT_Y - 1, ROW, ROW));
        }
        if (storageOn && !keepOn) {
            rects.add(new GuiLayout.Rect("storage cells", leftPos + LIST_X + 1, topPos + LIST_Y, STORAGE_COLUMNS * ROW, ROWS * ROW));
        }
        if (!gridOn && !keepOn) {
            rects.add(new GuiLayout.Rect("scroll", leftPos + LIST_X + LIST_WIDTH - SCROLL_WIDTH, topPos + LIST_Y, SCROLL_WIDTH, ROWS * ROW));
        }
        for (int cell = 0; cell < Config.FABRICATOR_QUEUE.get() && cell < QUEUE_CELLS; cell++) {
            rects.add(new GuiLayout.Rect("job " + cell, leftPos + QUEUE_X + (cell % QUEUE_COLUMNS) * FabricatorMenu.STEP - 1,
                    topPos + QUEUE_Y + (cell / QUEUE_COLUMNS) * FabricatorMenu.STEP - 1, FabricatorMenu.STEP, FabricatorMenu.STEP));
        }
        return rects;
    }

    /**
     * The clicks inside the list (gui-slots-stars): each shown row's star, on when the recipe is a saved pattern, with the row's name; and
     * in the Storage tab each shown cell with what it holds, which a click takes from.
     */
    @Override
    public List<GuiLayout.Rect> debugSpots() {
        List<GuiLayout.Rect> spots = new ArrayList<>();
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        if (!gridOn && !storageOn && !treeOn && !keepOn && !ordersOn && minecraft != null && minecraft.level != null) {
            int rowWidth = LIST_WIDTH - SCROLL_WIDTH - 2;
            for (int i = scroll; i < Math.min(shown.size(), scroll + ROWS); i++) {
                RecipeHolder<?> holder = shown.get(i);
                String name = holder.value().getResultItem(minecraft.level.registryAccess()).getHoverName().getString();
                spots.add(new GuiLayout.Rect(com.voidreclaimer.debug.GuiSlots.star(savedIds.contains(holder.id()), name),
                        x + rowWidth - STAR_WIDTH, y + (i - scroll) * ROW, STAR_WIDTH, ROW));
            }
        }
        if (storageOn && !keepOn) {
            for (int cell = 0; cell < ROWS * STORAGE_COLUMNS; cell++) {
                int index = storageScroll * STORAGE_COLUMNS + cell;
                if (index >= storageShown.size()) {
                    break;
                }
                StorageView.Entry entry = storageShown.get(index);
                spots.add(new GuiLayout.Rect("storage " + index + ": " + com.voidreclaimer.debug.GuiSlots.contents(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.stack().getItem()).toString(), (int) Math.min(Integer.MAX_VALUE, entry.count())),
                        x + 1 + (cell % STORAGE_COLUMNS) * ROW, y + (cell / STORAGE_COLUMNS) * ROW, ROW, ROW));
            }
        }
        return spots;
    }

    /** The block's slots are its output; the body's are the player inventory. */
    @Override
    public String debugSlotGroup(Slot slot) {
        return slot.index < FabricatorBlockEntity.OUTPUT_SLOTS ? "output" : null;
    }
}
