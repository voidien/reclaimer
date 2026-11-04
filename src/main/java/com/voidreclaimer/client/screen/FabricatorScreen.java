package com.voidreclaimer.client.screen;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.GuiLayout;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.network.FabricatorActionPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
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
    private static final int HEIGHT = 224;
    private static final int ACCENT = 0xFF7FD4FF;
    private static final int TEXT = 0xFFDDE6EE;
    private static final int DIM = 0xFF7A8794;
    private static final int WARN = 0xFFE8A06A;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 20;
    private static final int LIST_WIDTH = 168;
    private static final int ROW = 18;
    private static final int ROWS = 6;
    private static final int SCROLL_WIDTH = 4;
    private static final int QUEUE_X = FabricatorMenu.OUTPUT_X;
    private static final int QUEUE_Y = 30;
    private static final int QUEUE_COLUMNS = 3;
    private static final int STATUS_Y = QUEUE_Y + 3 * FabricatorMenu.STEP + 4;
    private static final int COLUMN_WIDTH = 3 * FabricatorMenu.STEP;
    private static final int SEARCH_X = 70;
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
    private int carried = Integer.MIN_VALUE;
    /** The block's queue, read once a frame. */
    private List<FabricatorJob> frameJobs = List.of();

    public FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = FabricatorMenu.INVENTORY_Y - 10;
    }

    @Override
    protected void init() {
        super.init();
        String typed = search == null ? "" : search.getValue();
        search = new EditBox(font, leftPos + SEARCH_X, topPos + 4, SEARCH_WIDTH, 12, Component.translatable("screen.void_reclaimer.fabricator.search"));
        search.setHint(Component.translatable("screen.void_reclaimer.fabricator.search").withColor(DIM));
        search.setValue(typed);
        search.setResponder(text -> sort());
        addRenderableWidget(search);
        // Crafting recipes, then our own the player has opened (a locked one appears once its milestone is reached).
        List<RecipeHolder<?>> list = new ArrayList<>(Fabricator.recipes(minecraft.level));
        for (var own : Fabricator.ownRecipes(minecraft.level)) {
            if (Fabricator.unlocked(minecraft.player, own.value())) {
                list.add(own);
            }
        }
        all = list;
        names.clear();
        for (RecipeHolder<?> holder : all) {
            names.put(holder, holder.value().getResultItem(minecraft.level.registryAccess()).getHoverName().getString().toLowerCase(Locale.ROOT));
        }
        recount(true);
    }

    /** The jobs the block has, from its last update. */
    private List<FabricatorJob> jobs() {
        return minecraft.level.getBlockEntity(menu.pos()) instanceof FabricatorBlockEntity fabricator ? fabricator.jobs() : List.of();
    }

    /** Counts again what the body can afford, when what it carries has changed (or {@code force}), and sorts the list again. */
    private void recount(boolean force) {
        List<ItemStack> inventory = Fabricator.slots(minecraft.player.getInventory());
        com.voidreclaimer.dust.DustData dust = minecraft.player.getData(com.voidreclaimer.registry.ModAttachments.DUST);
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
            boolean ok = holder.value() instanceof com.voidreclaimer.fabricator.FabricatingRecipe own ? Fabricator.ownAffordable(inventory, dust, own)
                    : holder.value() instanceof CraftingRecipe crafting && Fabricator.affordable(contents, crafting);
            if (ok) {
                can.add(holder);
            }
        }
        affordable = can;
        sort();
    }

    /** The list as the search box filters it: what the body can make first, then by name. */
    private void sort() {
        String typed = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        List<RecipeHolder<?>> list = new ArrayList<>();
        for (RecipeHolder<?> holder : all) {
            if (typed.isEmpty() || names.get(holder).contains(typed)) {
                list.add(holder);
            }
        }
        list.sort(Comparator.<RecipeHolder<?>, Boolean>comparing(holder -> !affordable.contains(holder))
                .thenComparing(names::get)
                .thenComparing(holder -> holder.id().toString()));
        shown = list;
        scroll = Mth.clamp(scroll, 0, Math.max(0, shown.size() - ROWS));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (minecraft.player.tickCount % RECOUNT_TICKS == 0) {
            recount(false);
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
        Kit.frame(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.inset(graphics, leftPos + LIST_X - 1, topPos + LIST_Y - 1, leftPos + LIST_X + LIST_WIDTH + 1, topPos + LIST_Y + ROWS * ROW + 1);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
        boolean working = !frameJobs.isEmpty();
        for (int cell = 0; cell < Config.FABRICATOR_QUEUE.get() && cell < 9; cell++) {
            Kit.slot(graphics, leftPos + QUEUE_X + (cell % QUEUE_COLUMNS) * FabricatorMenu.STEP - 1, topPos + QUEUE_Y + (cell / QUEUE_COLUMNS) * FabricatorMenu.STEP - 1,
                    cell == 0 && working);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        frameJobs = jobs();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderList(graphics, mouseX, mouseY);
        renderQueue(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        if (shown.isEmpty()) {
            graphics.drawString(font, Component.translatable(all.isEmpty() ? "screen.void_reclaimer.fabricator.no_recipes" : "screen.void_reclaimer.fabricator.no_match"),
                    x + 6, y + 6, DIM, false);
        }
        List<Component> hover = null;
        int rowWidth = LIST_WIDTH - SCROLL_WIDTH - 2;
        for (int i = scroll; i < Math.min(shown.size(), scroll + ROWS); i++) {
            RecipeHolder<?> holder = shown.get(i);
            int rowY = y + (i - scroll) * ROW;
            boolean can = affordable.contains(holder);
            boolean over = inside(mouseX, mouseY, x, rowY, rowWidth, ROW);
            if (over) {
                graphics.fill(x, rowY, x + rowWidth, rowY + ROW, Kit.ROW);
            }
            ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
            graphics.renderItem(result, x + 1, rowY + 1);
            graphics.renderItemDecorations(font, result, x + 1, rowY + 1);
            if (!can) {
                // Greyed: a dark veil over the icon, and the name dimmed.
                graphics.fill(x + 1, rowY + 1, x + 17, rowY + 17, 0x9A1E182F);
            }
            String name = font.plainSubstrByWidth(result.getHoverName().getString(), rowWidth - 24);
            graphics.drawString(font, name, x + 21, rowY + 5, can ? TEXT : DIM, false);
            if (over) {
                hover = tooltip(holder, can);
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

    /** A row's tooltip: what it makes and takes, what's missing, and what a click does. */
    private List<Component> tooltip(RecipeHolder<?> holder, boolean can) {
        List<Component> lines = new ArrayList<>();
        ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
        lines.add(result.getCount() > 1 ? Component.translatable("screen.void_reclaimer.fabricator.makes", result.getHoverName(), result.getCount()) : result.getHoverName());
        List<ItemStack> inventory = Fabricator.slots(minecraft.player.getInventory());
        com.voidreclaimer.fabricator.FabricatingRecipe own = holder.value() instanceof com.voidreclaimer.fabricator.FabricatingRecipe fabricating ? fabricating : null;
        List<Fabricator.Need> needs = own != null ? Fabricator.ownNeeds(inventory, own)
                : holder.value() instanceof CraftingRecipe crafting ? Fabricator.needs(inventory, crafting) : List.of();
        for (Fabricator.Need need : needs) {
            ItemStack[] items = need.ingredient().getItems();
            Component what = items.length == 0 ? Component.literal("?") : items[0].getHoverName();
            lines.add(Component.translatable("screen.void_reclaimer.fabricator.takes", need.needed(), what, need.held()).withColor(need.missing() > 0 ? WARN : DIM));
        }
        if (own != null) {
            var access = minecraft.level.registryAccess();
            var dust = minecraft.player.getData(com.voidreclaimer.registry.ModAttachments.DUST);
            for (var kind : com.voidreclaimer.dust.DustKinds.ordered(access, own.cost().amounts().keySet())) {
                float amount = own.cost().get(kind);
                if (amount > 0f) {
                    float held = dust.amounts().getOrDefault(kind, 0f);
                    lines.add(Component.translatable("screen.void_reclaimer.fabricator.dust", Mth.ceil(amount), com.voidreclaimer.dust.DustKinds.name(access, kind), Mth.floor(held))
                            .withColor(held + 1e-4f < amount ? WARN : DIM));
                }
            }
        }
        lines.add(Component.translatable("screen.void_reclaimer.fabricator.job",
                formatEnergy(own != null ? own.energy() : Config.FABRICATOR_ENERGY.get()),
                formatSeconds((own != null ? own.ticks() : Config.FABRICATOR_CRAFT_TICKS.get()) / 20.0)).withColor(DIM));
        lines.add(Component.translatable(can ? "screen.void_reclaimer.fabricator.click" : "screen.void_reclaimer.fabricator.missing").withColor(can ? ACCENT : WARN));
        return lines;
    }

    private void renderQueue(GuiGraphics graphics, int mouseX, int mouseY) {
        List<FabricatorJob> jobs = frameJobs;
        Component hover = null;
        for (int i = 0; i < jobs.size() && i < 9; i++) {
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
                graphics.fill(cx, cy + 15, cx + 16 * done / total, cy + 17, waiting ? WARN : Kit.CYAN);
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
        Kit.label(graphics, font, title, LIST_X, 6, ACCENT);
        Kit.label(graphics, font, Component.translatable("screen.void_reclaimer.fabricator.queue", frameJobs.size(), Config.FABRICATOR_QUEUE.get()), QUEUE_X, QUEUE_Y - 10, TEXT);
        Kit.label(graphics, font, playerInventoryTitle, FabricatorMenu.INVENTORY_X, inventoryLabelY, TEXT);
        Kit.label(graphics, font, Component.translatable("screen.void_reclaimer.fabricator.output"), FabricatorMenu.OUTPUT_X, inventoryLabelY, TEXT);
        List<FabricatorJob> jobs = frameJobs;
        Component status;
        int color;
        if (jobs.isEmpty()) {
            status = Component.translatable("goggles.void_reclaimer.fabricator.idle");
            color = DIM;
        } else if (menu.value(FabricatorMenu.WAITING) != 0) {
            status = Component.translatable("screen.void_reclaimer.fabricator.full");
            color = WARN;
        } else {
            int total = Math.max(1, menu.value(FabricatorMenu.TOTAL));
            status = Component.translatable("screen.void_reclaimer.fabricator.working", Math.round(100f * menu.value(FabricatorMenu.PROGRESS) / total));
            color = Kit.CYAN;
        }
        graphics.drawWordWrap(font, status, QUEUE_X, STATUS_Y, COLUMN_WIDTH + 4, color);
        if (menu.value(FabricatorMenu.POWERED) != 0) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.fabricator.powered", Config.FABRICATOR_FE_SPEED.get()), QUEUE_X, STATUS_Y + 22, Kit.CYAN, false);
        }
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
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        int rowWidth = LIST_WIDTH - SCROLL_WIDTH - 2;
        for (int i = scroll; i < Math.min(shown.size(), scroll + ROWS); i++) {
            if (inside(mouseX, mouseY, x, y + (i - scroll) * ROW, rowWidth, ROW)) {
                int count = Screen.hasShiftDown() ? Config.FABRICATOR_QUEUE.get() : 1;
                PacketDistributor.sendToServer(FabricatorActionPayload.queue(menu.pos(), shown.get(i).id(), count));
                return true;
            }
        }
        if (shown.size() > ROWS && inside(mouseX, mouseY, x + LIST_WIDTH - SCROLL_WIDTH, y, SCROLL_WIDTH, ROWS * ROW)) {
            scroll = Mth.clamp((int) Math.round((mouseY - y) / (ROWS * ROW) * (shown.size() - ROWS)), 0, shown.size() - ROWS);
            return true;
        }
        List<FabricatorJob> jobs = jobs();
        for (int i = 0; i < jobs.size() && i < 9; i++) {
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
        if (inside(mouseX, mouseY, leftPos + LIST_X, topPos + LIST_Y, LIST_WIDTH, ROWS * ROW)) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, shown.size() - ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** While the search box is in use, a key is for the box: a letter must not move the hotbar, nor E close the screen. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key != GLFW.GLFW_KEY_ESCAPE && search.isFocused()) {
            return search.keyPressed(key, scan, modifiers) || search.canConsumeInput();
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /** The click regions that are not widgets, for the GUI layout check (F6): the rows, the scroll bar and the queue's cells. */
    @Override
    public List<GuiLayout.Rect> debugRegions() {
        List<GuiLayout.Rect> rects = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            rects.add(new GuiLayout.Rect("recipe " + row, leftPos + LIST_X, topPos + LIST_Y + row * ROW, LIST_WIDTH - SCROLL_WIDTH - 2, ROW));
        }
        rects.add(new GuiLayout.Rect("scroll", leftPos + LIST_X + LIST_WIDTH - SCROLL_WIDTH, topPos + LIST_Y, SCROLL_WIDTH, ROWS * ROW));
        for (int cell = 0; cell < Config.FABRICATOR_QUEUE.get() && cell < 9; cell++) {
            rects.add(new GuiLayout.Rect("job " + cell, leftPos + QUEUE_X + (cell % QUEUE_COLUMNS) * FabricatorMenu.STEP - 1,
                    topPos + QUEUE_Y + (cell / QUEUE_COLUMNS) * FabricatorMenu.STEP - 1, FabricatorMenu.STEP, FabricatorMenu.STEP));
        }
        return rects;
    }
}
