package com.voidreclaimer.client.screen;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.client.hud.HudPiece;
import com.voidreclaimer.client.render.body.BodyRigs;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.body.assembly.BodyPairs;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.network.BodyActionPayload;
import com.voidreclaimer.network.ReplicatorActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Replicator's Body tab. Left: area filters, the body's sockets as a tree (indented by joint), and how many are
 * empty. Right: with nothing selected, the body's stats and its looks (casing, trail, accent tint); with a socket
 * selected, its section, the mounts it offers and the matching items from the inventory (click one to install it).
 * Every change goes to the server, which validates it.
 *
 * <p>Clickable areas are recorded while drawing, so clicks always match what is on screen.
 */
final class BodyPanel {
    private static final int SLOT = 16;
    /** The kit's slot is 18 px with its item a pixel in, so slots sit 18 apart (i074, 2026-11-12). */
    private static final int STEP = 18;
    static final int TREE_WIDTH = 150;
    private static final int TREE_ROW = 11;
    static final int TREE_ROWS = 10;
    private static final int MIN_TREE_ROWS = 3;
    /** Part places with a widget: a full inventory of parts that fit, and a section's mounts. */
    private static final int PART_SPOTS = 48;
    /** The most text buttons the details show at once: chips, [Remove], [Repair], and the colour swatches of a section and the body (i001). */
    private static final int TEXT_SPOTS = 48;
    /** Room under the tree for its summary and page lines. */
    private static final int FOOTER = 24;
    /** The least room between the tree's summary line and its page counter beside it. */
    private static final int COUNTER_GAP = 8;
    /** A fitted section's name in its details starts past its icon, this far from the details' text. */
    static final int NAME_INDENT = 18;
    /** The least room between a section's name and its [Remove]: a space. */
    static final int NAME_GAP = 4;
    static final String COLOUR = "narrator.void_reclaimer.body.colour";
    private static final int[] ACCENTS = {0x7FD4FF, 0xF2C14E, 0xFFB347, 0x7CFC8A, 0x5EEAD4, 0xC792EA, 0xFF6B6B, 0xFFFFFF};

    private final Font font;
    private final int x;
    private final int y;
    private final Layout layout;
    /** Area filter; null shows every socket. */
    @Nullable
    private String area;
    @Nullable
    private String selectedSocket;
    @Nullable
    private BodyData.Mount selectedMount;
    /** A section was just opened: its next drawing chooses the mount {@link #firstToFill} names, once. */
    private boolean offerMount;
    private int scroll;
    private final List<Region> regions = new ArrayList<>();
    /** The part the mouse is on and would fit, or null. */
    @Nullable
    private Preview preview;
    /** The item the mouse was on when the panel was last drawn, or null; see {@link #itemAt}. */
    @Nullable
    private ReplicatorScreen.ItemHit lastItem;
    /** One widget per tree row the panel can show, for the keyboard and the narrator (UI 4.4e); the host screen adds them. */
    private final List<TreeRow> treeRows = new ArrayList<>();
    /** One widget per part place the details can show (UI 4.4f): mounts, parts that fit, designs to queue; placed as they are drawn. */
    private final List<PartSpot> partSpots = new ArrayList<>();
    /** One widget per text button the panel can show (i001, 2026-11-12): the area filters, the chips, [Remove] and [Repair]. */
    private final List<TextSpot> textSpots = new ArrayList<>();
    private int textCount;
    /** Part places given out this frame, and how many the last frame had, for "Part N of M". */
    private int partCount;
    private int lastPartCount;
    /** Whether the host shows the panel, so its rows and part places can be reached. */
    private boolean shown = true;
    /** The tree as last drawn: its rows, and how many fit. */
    private List<Row> lastRows = List.of();
    private int lastVisible;

    /** A part that could go in, for the assembly view to show before it is installed. */
    record Preview(String socket, @Nullable BodyData.Mount mount, ItemStack stack) {}

    private record Region(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** A tree row: a socket and its depth in the joint tree. */
    private record Row(Socket socket, int depth) {}

    /**
     * Where the two columns go: the tree of {@code treeWidth} and {@code treeRows} at the panel's x, the details at
     * {@code rightX}, {@code rightWidth} wide. The assembly view leaves its model between them.
     */
    record Layout(int treeWidth, int treeRows, int rightX, int rightWidth, int bottom) {
        /** The Body tab: tree, then the details right beside it. */
        static Layout beside(int x, int width) {
            return new Layout(TREE_WIDTH, TREE_ROWS, x + TREE_WIDTH + 8, width - TREE_WIDTH - 8, Integer.MAX_VALUE);
        }
    }

    BodyPanel(Font font, int x, int y, int width) {
        this(font, x, y, Layout.beside(x, width));
    }

    BodyPanel(Font font, int x, int y, Layout layout) {
        this.font = font;
        this.x = x;
        this.y = y;
        this.layout = layout;
        for (int i = 0; i < layout.treeRows(); i++) {
            treeRows.add(new TreeRow(i));
        }
        for (int i = 0; i < PART_SPOTS; i++) {
            partSpots.add(new PartSpot(i));
        }
        for (int i = 0; i < TEXT_SPOTS; i++) {
            textSpots.add(new TextSpot());
        }
    }

    /**
     * The panel's widgets, the tree's rows, the part places, then the text buttons, for the host screen to add where they belong in its
     * Tab order.
     */
    List<? extends AbstractButton> widgets() {
        List<AbstractButton> widgets = new ArrayList<>(treeRows);
        widgets.addAll(partSpots);
        widgets.addAll(textSpots);
        return widgets;
    }

    /** Whether the host shows the panel now (the Replicator's Body tab): a hidden panel's widgets can't be reached. */
    void show(boolean shown) {
        this.shown = shown;
        if (!shown) {
            treeRows.forEach(row -> row.visible = false);
            partSpots.forEach(spot -> spot.visible = false);
            textSpots.forEach(spot -> spot.visible = false);
        }
    }

    /**
     * A text button at that place (i001): a click there runs {@code action}, and so does Enter once Tab or the arrows reach it; the
     * narrator reads {@code label}. Rings it when the keyboard reached it.
     */
    private void press(GuiGraphics graphics, int bx, int by, int bw, int bh, Component label, Runnable action) {
        regions.add(new Region(bx, by, bw, bh, action));
        if (textCount < textSpots.size()) {
            TextSpot spot = textSpots.get(textCount);
            spot.setRectangle(bw, bh, bx, by);
            spot.setMessage(label);
            spot.action = action;
            spot.visible = shown;
            if (spot.ringed()) {
                graphics.renderOutline(bx - 1, by - 1, bw + 2, bh + 2, Kit.ACCENT);
            }
        }
        textCount++;
    }

    /**
     * Gives the next part place to the slot drawn at ({@code sx}, {@code sy}): Enter there runs {@code action}, as a click on it does,
     * and the narrator reads {@code line} for its index among the places shown. Rings it when the keyboard reached it.
     */
    private void spot(GuiGraphics graphics, int sx, int sy, java.util.function.BiFunction<Integer, Integer, Component> line, Runnable action) {
        if (partCount < partSpots.size()) {
            PartSpot spot = partSpots.get(partCount);
            spot.setRectangle(SLOT, SLOT, sx, sy);
            spot.line = line;
            spot.action = action;
            spot.visible = shown;
            if (spot.ringed()) {
                graphics.renderOutline(sx - 1, sy - 1, SLOT + 2, SLOT + 2, Kit.ACCENT);
            }
        }
        partCount++;
    }

    private int rightX() {
        return layout.rightX();
    }

    private int rightWidth() {
        return layout.rightWidth();
    }

    /** The lines under a details title start this far under its top: the header's height and 2 px, as on the machines. */
    static final int TITLE_STEP = PaneHeader.HEIGHT + 2;

    /**
     * A details title on the machine standard (the UI redo): a pane header's dim capitals over its rule ({@link PaneHeader#title}), in
     * place of the cyan label, across the details' width; a socket name too long for it is cut with "...".
     */
    private void title(GuiGraphics graphics, Component text, int tx, int ty) {
        int x1 = rightX() + rightWidth() - 2;
        String upper = text.getString().toUpperCase(Locale.ROOT);
        PaneHeader.title(graphics, font, tx, ty, x1, Component.literal(cutTitle(upper, font::width, x1 - tx)));
    }

    /** {@code upper} whole when it fits {@code room}, else as much as fits with "..." after it. */
    static String cutTitle(String upper, java.util.function.ToIntFunction<String> width, int room) {
        if (width.applyAsInt(upper) <= room) {
            return upper;
        }
        int keep = upper.length();
        while (keep > 0 && width.applyAsInt(upper.substring(0, keep) + "...") > room) {
            keep--;
        }
        return upper.substring(0, keep) + "...";
    }

    // ---- rendering ----------------------------------------------------------------------------------------

    void render(GuiGraphics graphics, LocalPlayer player, int mouseX, int mouseY) {
        regions.clear();
        partCount = 0;
        textCount = 0;
        preview = null;
        BodyView view = Bodies.view(player);
        if (selectedSocket != null && view.chassis().socket(selectedSocket) == null) {
            selectedSocket = null;
            selectedMount = null;
        }
        Hover hover = new Hover();
        lastItem = null;
        renderTree(graphics, view, mouseX, mouseY);
        if (selectedSocket == null) {
            int under = renderStats(graphics, player, view.stats());
            renderCosmetics(graphics, player, view, under, mouseX, mouseY);
        } else {
            renderSocket(graphics, player, view, mouseX, mouseY, hover);
        }
        for (int i = partCount; i < partSpots.size(); i++) {
            partSpots.get(i).visible = false;
        }
        lastPartCount = partCount;
        for (int i = textCount; i < textSpots.size(); i++) {
            textSpots.get(i).visible = false;
        }
        // The assembly view shows a fitting part on the model, and says so beside it: a tooltip here would cover the ghost.
        boolean shownOnModel = preview != null && layout.bottom() != Integer.MAX_VALUE;
        if (!hover.stack.isEmpty()) {
            lastItem = new ReplicatorScreen.ItemHit(hover.stack, hover.x, hover.y, SLOT, SLOT);
        }
        if (!hover.stack.isEmpty() && !shownOnModel) {
            List<Component> lines = new ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(Minecraft.getInstance(), hover.stack));
            if (hover.line != null) {
                lines.add(hover.line);
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        // An empty mount has no item to speak for it: say what it is and what a click does (it was a bare "Sn" square, 2026-11-23).
        if (hover.stack.isEmpty() && hover.emptyMount != null && !shownOnModel) {
            graphics.renderComponentTooltip(font, hover.emptyMount, mouseX, mouseY);
        }
    }

    private static final class Hover {
        ItemStack stack = ItemStack.EMPTY;
        @Nullable
        Component line;
        /** The tooltip of the empty mount under the mouse, which no item's tooltip covers. */
        @Nullable
        List<Component> emptyMount;
        /** Where {@link #stack} is drawn, for JEI's lookups. */
        int x;
        int y;

        void item(ItemStack stack, int x, int y) {
            this.stack = stack;
            this.x = x;
            this.y = y;
        }
    }

    /**
     * The item under the mouse when the panel was last drawn, for JEI's recipe and uses keys (UI 4.6c): an installed section or module,
     * a part that fits, or a design to queue. Null over anything else, or once the mouse has left it.
     */
    @Nullable
    ReplicatorScreen.ItemHit itemAt(double mouseX, double mouseY) {
        ReplicatorScreen.ItemHit hit = lastItem;
        return hit != null && inside(mouseX, mouseY, hit.x(), hit.y(), hit.width(), hit.height()) ? hit : null;
    }

    private void renderTree(GuiGraphics graphics, BodyView view, int mouseX, int mouseY) {
        // Area filters.
        int fx = x;
        int fy = y;
        Set<String> areas = new LinkedHashSet<>();
        view.chassis().sockets().forEach(s -> areas.add(s.area()));
        List<String> filters = new ArrayList<>();
        filters.add(null);
        filters.addAll(areas);
        for (String filter : filters) {
            Component label = filter == null ? Component.translatable("body.void_reclaimer.area.all") : areaName(filter);
            int w = font.width(label) + 6;
            if (fx + w > x + layout.treeWidth()) {
                fx = x;
                fy += 12;
            }
            boolean active = java.util.Objects.equals(filter, area);
            chip(graphics, fx, fy, w, label, active, mouseX, mouseY);
            press(graphics, fx, fy, w, 11, label, () -> {
                area = filter;
                scroll = 0;
            });
            fx += w + 2;
        }
        int top = fy + 14;
        // A body with many areas has more filter rows, so the tree gets fewer: its footer must stay on screen.
        int visible = layout.bottom() == Integer.MAX_VALUE ? layout.treeRows()
                : Math.min(layout.treeRows(), Math.max(MIN_TREE_ROWS, (layout.bottom() - top - FOOTER) / TREE_ROW));
        List<Row> rows = rows(view);
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - visible));
        lastRows = rows;
        lastVisible = visible;
        for (TreeRow widget : treeRows) {
            widget.setRectangle(layout.treeWidth(), TREE_ROW, x, top + widget.slot * TREE_ROW);
            widget.visible = shown && widget.slot < visible && scroll + widget.slot < rows.size();
        }
        for (int i = scroll; i < Math.min(rows.size(), scroll + visible); i++) {
            Row row = rows.get(i);
            int ry = top + (i - scroll) * TREE_ROW;
            String socketId = row.socket().id();
            boolean selected = socketId.equals(selectedSocket);
            boolean hover = inside(mouseX, mouseY, x, ry, layout.treeWidth(), TREE_ROW);
            if (selected || hover) {
                graphics.fill(x, ry, x + layout.treeWidth(), ry + TREE_ROW, selected ? Kit.ROW_SELECTED : Kit.ROW);
            }
            int indent = x + 2 + 8 * Math.min(row.depth(), 4);
            boolean filled = !view.data().section(socketId).isEmpty();
            graphics.fill(indent, ry + 3, indent + 5, ry + 8, filled ? Kit.ACCENT : Kit.RIM);
            if (!filled) {
                graphics.fill(indent + 1, ry + 4, indent + 4, ry + 7, Kit.OUTLINE);
            }
            Component name = socketName(socketId);
            graphics.drawString(font, font.plainSubstrByWidth(name.getString(), x + layout.treeWidth() - indent - 10), indent + 8, ry + 2,
                    filled ? Kit.TEXT : Kit.DIM, false);
            regions.add(new Region(x, ry, layout.treeWidth(), TREE_ROW, () -> toggle(socketId)));
            if (i - scroll < treeRows.size() && treeRows.get(i - scroll).ringed()) {
                graphics.renderOutline(x, ry, layout.treeWidth(), TREE_ROW, Kit.ACCENT);
            }
        }
        int missing = view.missing().size();
        Component summary = missing == 0 ? Component.translatable("body.void_reclaimer.complete")
                : Component.translatable(missing == 1 ? "body.void_reclaimer.missing_one" : "body.void_reclaimer.missing", missing);
        if (rows.size() > visible) {
            String counter = (scroll + 1) + "-" + Math.min(rows.size(), scroll + visible) + "/" + rows.size();
            // Under the summary line when the two don't fit side by side; else at the tree's right edge.
            boolean below = counterBelow(font.width(summary), font.width(counter), layout.treeWidth());
            graphics.drawString(font, counter, below ? x + 2 : x + layout.treeWidth() - font.width(counter) - 2,
                    top + visible * TREE_ROW + (below ? 12 : 2), Kit.DIM, false);
        }
        graphics.drawString(font, summary, x + 2, top + visible * TREE_ROW + 2, missing == 0 ? Kit.DIM : Kit.CAUTION, false);
    }

    /**
     * Whether the tree's page counter goes under its summary line: when the two, with a gap between them and the tree's 2-pixel margins,
     * are wider than the tree. A longer translation of the summary then moves the counter down rather than over it.
     */
    static boolean counterBelow(int summaryWidth, int counterWidth, int treeWidth) {
        return 2 + summaryWidth + COUNTER_GAP + counterWidth + 2 > treeWidth;
    }

    /**
     * The room for a fitted section's name in details {@code rightWidth} wide: from past its icon to a space short of its [Remove]
     * ({@code removeWidth} wide, drawn 2 px in from the right; 0 when the section can't be removed), or to the right margin. A longer name
     * is cut with "..." there: a section's name of 18 letters ran 6 px under [Remove] in the Body tab's 150 px.
     */
    static int sectionNameRoom(int rightWidth, int removeWidth) {
        int end = removeWidth > 0 ? rightWidth - 2 - removeWidth - NAME_GAP : rightWidth - 2;
        return Math.max(0, end - 2 - NAME_INDENT);
    }

    /** Opens a socket's details, or closes them if they are open: a row's click. */
    private void toggle(String socketId) {
        selectedSocket = socketId.equals(selectedSocket) ? null : socketId;
        selectedMount = null;
        offerMount = selectedSocket != null;
    }

    /**
     * A row's Enter: opens its socket's details and never closes them (the owner's answer of 2026-11-07). On the open socket it does
     * nothing, so its chosen mount stays.
     */
    void open(String socketId) {
        if (!socketId.equals(selectedSocket)) {
            selectedSocket = socketId;
            selectedMount = null;
            offerMount = true;
        }
    }

    /**
     * The mount a section just opened shows chosen: its first empty one the inventory holds a module for, so that module is offered at
     * once (n1123p-mount-says-what-fits; before, a new Dust Sensor in the inventory met "Swap in another section: No other one in your
     * inventory." and an unlabelled square). None when every mount is full or nothing held fits: the section's own swaps show, as before.
     */
    static java.util.Optional<BodyData.Mount> firstToFill(List<BodyData.Mount> mounts, java.util.function.Predicate<BodyData.Mount> empty,
                                                           java.util.function.Predicate<ModuleKind> held) {
        return mounts.stream().filter(mount -> empty.test(mount) && held.test(mount.kind())).findFirst();
    }

    /** Sockets in joint-tree order (children under their parent), filtered by area. */
    private List<Row> rows(BodyView view) {
        List<Row> rows = new ArrayList<>();
        List<Socket> sockets = view.chassis().sockets();
        for (Socket socket : sockets) {
            if (socket.parent().isEmpty()) {
                addRows(rows, sockets, socket, 0);
            }
        }
        if (area != null) {
            rows.removeIf(r -> !r.socket().area().equals(area));
            rows.replaceAll(r -> new Row(r.socket(), 0));
        }
        return rows;
    }

    private static void addRows(List<Row> rows, List<Socket> sockets, Socket socket, int depth) {
        rows.add(new Row(socket, depth));
        for (Socket child : sockets) {
            if (child.parent().isPresent() && child.parent().get().equals(socket.id())) {
                addRows(rows, sockets, child, depth + 1);
            }
        }
    }

    /** The body's stats under its name, one line each; returns the y under them, where the cosmetics start. */
    private int renderStats(GuiGraphics graphics, LocalPlayer player, BodyStats stats) {
        int tx = rightX() + 2;
        int ty = y + 2;
        title(graphics, Component.translatable("body.void_reclaimer.stats"), tx, ty);
        ty += TITLE_STEP;
        Component size = Component.translatable("body." + stats.size().location().getNamespace() + ".size." + stats.size().location().getPath());
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.size", size, fmt(stats.scale())), Kit.TEXT);
        ty += 10;
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.mass", fmt(stats.mass()), fmt(stats.massBudget())),
                stats.overloaded() ? Kit.CAUTION : Kit.TEXT);
        ty += 10;
        // A flown drone's body goes no faster than the drone (drone takeover), so its top speed is the drone's, not its parts'.
        com.voidreclaimer.api.body.FlightStats flight = com.voidreclaimer.flight.Handling.unburned(player);
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.flight",
                String.format(Locale.ROOT, "%.3f", flight.acceleration()), fmt(flight.maxSpeed() * 20)), Kit.TEXT);
        ty += 10;
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.energy", fmt(stats.energyCapacity()),
                fmt(stats.solarRate())), Kit.TEXT);
        ty += 10;
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.health", fmt(stats.maxHealth()),
                fmt(stats.reach())), Kit.TEXT);
        ty += 10;
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.dust", fmt(DustData.capacity(player)),
                fmt(stats.dustIntake())), Kit.TEXT);
        ty += 10;
        // A flown drone's body opens its one slot, whatever its parts would open.
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.inventory", com.voidreclaimer.body.InventoryLock.openSlots(player)), Kit.TEXT);
        ty += 10;
        line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.tier", stats.coreTier()), Kit.TEXT);
        // A body that turns with its weight turns as fast as its weight lets it; a smaller body faces where it looks, so it has no line.
        double turn = com.voidreclaimer.body.BodyTurning.limits().degreesPerSecond(stats);
        if (Double.isFinite(turn)) {
            ty += 10;
            line(graphics, tx, ty, Component.translatable("body.void_reclaimer.stat.turn", fmt(turn)), Kit.TEXT);
        }
        if (stats.overloaded()) {
            ty += 10;
            line(graphics, tx, ty, Component.translatable("body.void_reclaimer.overloaded"), Kit.CAUTION);
            // The warning keeps a little more room under it.
            ty += 2;
        }
        return ty + 10;
    }

    private void renderSocket(GuiGraphics graphics, LocalPlayer player, BodyView view, int mouseX, int mouseY, Hover hover) {
        String socketId = selectedSocket;
        int tx = rightX() + 2;
        int ty = y + 2;
        title(graphics, socketName(socketId), tx, ty);
        ty += TITLE_STEP;
        ItemStack section = view.data().section(socketId);
        if (section.isEmpty()) {
            graphics.drawString(font, Component.translatable("body.void_reclaimer.empty_socket"), tx, ty, Kit.DIM, false);
        } else {
            graphics.renderItem(section, tx, ty - 2);
            if (inside(mouseX, mouseY, tx, ty - 2, SLOT, SLOT)) {
                hover.item(section, tx, ty - 2);
            }
            boolean removable = BodyRules.canRemoveSection(view, socketId) == BodyRules.Check.OK;
            Component remove = Component.translatable("body.void_reclaimer.remove");
            Component name = section.getHoverName();
            int nameRoom = sectionNameRoom(rightWidth(), removable ? font.width(remove) : 0);
            graphics.drawString(font, HudPiece.cut(font, name, nameRoom), tx + NAME_INDENT, ty + 2, Kit.TEXT, false);
            // A cut name is read whole in the part's own tooltip, as over its icon.
            if (font.width(name) > nameRoom && inside(mouseX, mouseY, tx + NAME_INDENT, ty + 1, nameRoom, 10)) {
                hover.item(section, tx + NAME_INDENT, ty - 2);
            }
            if (removable) {
                int rx = rightX() + rightWidth() - font.width(remove) - 2;
                boolean over = inside(mouseX, mouseY, rx, ty + 1, font.width(remove), 10);
                graphics.drawString(font, remove, rx, ty + 2, over ? Kit.CAUTION : Kit.DIM, false);
                press(graphics, rx, ty + 1, font.width(remove), 10, remove,
                        () -> PacketDistributor.sendToServer(BodyActionPayload.removeSection(socketId)));
            }
        }
        ty += 13;
        if (!section.isEmpty()) {
            ty = renderCondition(graphics, player, view.data(), socketId, tx, ty, mouseX, mouseY);
            if (!wholeModel(view)) {
                ty = renderPaint(graphics, player, view.data().cosmetics(), socketId, tx, ty, mouseX, mouseY);
            }
            if (section.has(com.voidreclaimer.registry.ModDataComponents.RUNNER.get())) {
                Component open = Component.translatable("body.void_reclaimer.runner.open");
                chip(graphics, tx, ty, font.width(open) + 6, open, false, mouseX, mouseY);
                press(graphics, tx, ty, font.width(open) + 6, 11, open, () -> PacketDistributor.sendToServer(BodyActionPayload.openRunner(socketId)));
                ty += 13;
            }
        }
        ty += 3;

        // Mounts on the section.
        List<BodyData.Mount> mounts = view.mounts(socketId);
        BodyData.Mount active = view.activeToolMount();
        if (offerMount) {
            offerMount = false;
            selectedMount = firstToFill(mounts, mount -> view.data().module(mount).isEmpty(), kind -> !moduleCandidates(player, kind).isEmpty())
                    .orElse(selectedMount);
        }
        if (!mounts.isEmpty()) {
            int mx = tx + 1;
            for (BodyData.Mount mount : mounts) {
                boolean selected = mount.equals(selectedMount);
                boolean over = inside(mouseX, mouseY, mx, ty, SLOT, SLOT);
                Kit.slot(graphics, mx - 1, ty - 1, selected);
                if (over && !selected) {
                    graphics.fill(mx, ty, mx + SLOT, ty + SLOT, Kit.ROW);
                }
                if (mount.equals(active)) {
                    graphics.renderOutline(mx - 1, ty - 1, SLOT + 2, SLOT + 2, Kit.ACCENT);
                }
                ItemStack module = view.data().module(mount);
                if (module.isEmpty()) {
                    graphics.drawCenteredString(font, kindMark(mount.kind()), mx + 8, ty + 4, Kit.RIM);
                } else {
                    graphics.renderItem(module, mx, ty);
                }
                if (over) {
                    hover.item(module, mx, ty);
                    hover.line = mount.kind().displayName().copy().withColor(Kit.DIM);
                    float worn = Wear.condition(module);
                    if (!module.isEmpty() && worn < 1f) {
                        hover.line = hover.line.copy().append("  ").append(Component.translatable("body.void_reclaimer.condition",
                                Math.round(worn * 100)).withColor(worn >= Wear.FULL_EFFECT ? Kit.CAUTION : Kit.CRITICAL));
                    }
                    if (module.isEmpty()) {
                        hover.stack = ItemStack.EMPTY;
                        hover.emptyMount = List.of(Component.translatable(RecipeRows.MOUNT, mount.kind().displayName(),
                                        Component.translatable(RecipeRows.EMPTY_MOUNT)),
                                Component.translatable(selected ? "body.void_reclaimer.mount_listed" : "body.void_reclaimer.mount_click")
                                        .withColor(Kit.DIM));
                    }
                }
                Runnable choose = () -> selectedMount = mount.equals(selectedMount) ? null : mount;
                regions.add(new Region(mx, ty, SLOT, SLOT, choose));
                boolean chosen = mount.equals(selectedMount);
                spot(graphics, mx, ty, (i, n) -> RecipeRows.mount(i, n, mount.kind().displayName(), module.isEmpty() ? null : module.getHoverName(), chosen),
                        choose);
                mx += STEP;
                if (mx + SLOT > rightX() + rightWidth()) {
                    mx = tx + 1;
                    ty += STEP;
                }
            }
            ty += STEP + 2;
        }
        if (selectedMount != null && !mounts.contains(selectedMount)) {
            selectedMount = null;
        }
        if (selectedMount != null && !view.data().module(selectedMount).isEmpty()
                && BodyRules.canRemoveModule(view, selectedMount) == BodyRules.Check.OK) {
            BodyData.Mount mount = selectedMount;
            Component remove = Component.translatable("body.void_reclaimer.remove_module");
            boolean over = inside(mouseX, mouseY, tx, ty, font.width(remove), 10);
            graphics.drawString(font, remove, tx, ty, over ? Kit.CAUTION : Kit.DIM, false);
            press(graphics, tx, ty, font.width(remove), 10, remove, () -> PacketDistributor.sendToServer(BodyActionPayload.removeModule(mount)));
            ty += 11;
        }

        ty = renderHudLink(graphics, player, view, socketId, tx, ty, mouseX, mouseY, hover);

        // What can go there from the inventory. A section or module put where one already is swaps with it, so a filled socket or mount
        // says so, and offers to queue only the other designs that fit: the one just installed, offered again, read as if it had not
        // gone in (2026-11-21, a mount first, then a socket).
        ItemStack there = selectedMount == null ? view.data().section(socketId) : view.data().module(selectedMount);
        boolean filled = !there.isEmpty();
        Component heading = selectedMount == null
                ? Component.translatable(filled ? "body.void_reclaimer.swap_section" : "body.void_reclaimer.install_section", "")
                : Component.translatable(filled ? "body.void_reclaimer.swap_module" : "body.void_reclaimer.install_module",
                        selectedMount.kind().displayName());
        for (var seq : font.split(heading, rightWidth() - 4)) {
            graphics.drawString(font, seq, tx, ty, Kit.DIM, false);
            ty += 10;
        }
        ty += 1;
        // An empty socket below another empty one can't take a section yet: say which to fit first (first-hour pass, 2026-11-21: a fresh
        // Mech's empty foot offered to queue a foot, which its empty shin and thigh would refuse).
        if (selectedMount == null && !filled) {
            var first = BodyRules.firstEmptyParent(view.chassis(), socketId, id -> !view.data().section(id).isEmpty());
            if (first.isPresent()) {
                String name = socketName(first.get()).getString();
                name = name.isEmpty() ? name : Character.toLowerCase(name.charAt(0)) + name.substring(1);
                for (var seq : font.split(Component.translatable("body.void_reclaimer.parent_first", name), rightWidth() - 4)) {
                    graphics.drawString(font, seq, tx, ty, Kit.CAUTION, false);
                    ty += 10;
                }
                ty += 1;
            }
        }
        List<Integer> candidates = selectedMount == null ? sectionCandidates(player, view, socketId) : moduleCandidates(player, selectedMount.kind());
        if (candidates.isEmpty()) {
            for (var seq : font.split(Component.translatable(filled ? "body.void_reclaimer.no_other_parts" : "body.void_reclaimer.no_parts"),
                    rightWidth() - 4)) {
                graphics.drawString(font, seq, tx, ty, Kit.DIM, false);
                ty += 10;
            }
            renderQueueable(graphics, player, view, socketId, there, tx, ty + 2, mouseX, mouseY, hover);
            return;
        }
        int perRow = Math.max(1, (rightWidth() - 2) / STEP);
        for (int i = 0; i < candidates.size(); i++) {
            int sx = tx + 1 + (i % perRow) * STEP;
            int sy = ty + 1 + (i / perRow) * STEP;
            int slot = candidates.get(i);
            ItemStack stack = player.getInventory().items.get(slot);
            BodyData.Mount mount = selectedMount;
            BodyRules.Check check = mount == null ? BodyRules.canInstallSection(view, socketId, stack)
                    : BodyRules.canInstallModule(view, mount, stack);
            boolean over = inside(mouseX, mouseY, sx, sy, SLOT, SLOT);
            Kit.slot(graphics, sx - 1, sy - 1, false);
            if (over) {
                graphics.fill(sx, sy, sx + SLOT, sy + SLOT, Kit.ROW);
            }
            graphics.renderItem(stack, sx, sy);
            if (check != BodyRules.Check.OK) {
                graphics.fill(sx, sy, sx + SLOT, sy + SLOT, 0xA0101418);
            }
            if (over) {
                hover.item(stack, sx, sy);
                if (check == BodyRules.Check.OK) {
                    preview = new Preview(socketId, mount, stack);
                }
                hover.line = check == BodyRules.Check.OK
                        ? Component.translatable("body.void_reclaimer.click_install").withColor(Kit.ACCENT)
                        : Component.translatable(BodyRules.messageKey(check)).withColor(Kit.CAUTION);
            }
            Runnable fit = () -> install(player, view, socketId, mount, slot, stack);
            regions.add(new Region(sx, sy, SLOT, SLOT, fit));
            Component blocked = check == BodyRules.Check.OK ? null : Component.translatable(BodyRules.messageKey(check));
            spot(graphics, sx, sy, (n, of) -> RecipeRows.install(n, of, stack.getHoverName(), blocked), fit);
        }
        Socket partner = BodyPairs.partner(view.chassis(), socketId);
        if (partner != null) {
            int hintY = ty + (candidates.size() + perRow - 1) / perRow * STEP + 1;
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("body.void_reclaimer.pair_hint").getString(), rightWidth() - 4), tx, hintY, Kit.DIM, false);
        }
    }

    /**
     * The HUD Link socket (docs/design/ui.md, "HUD Link"), under the core's mounts while the core section is open with no other mount
     * chosen, or its core chosen: the fitted Link with a [Remove], or an empty socket with a hint and the Links in the inventory to click.
     * Only on the core a Link goes on ({@link HudLinks#socket}). Gives back where the next line goes.
     */
    private int renderHudLink(GuiGraphics graphics, LocalPlayer player, BodyView view, String socketId, int tx, int ty, int mouseX, int mouseY,
                              Hover hover) {
        BodyData.Mount core = HudLinks.socket(view.data());
        if (core == null || !core.socket().equals(socketId) || (selectedMount != null && !selectedMount.equals(core))) {
            return ty;
        }
        ItemStack link = HudLink.carries(view.data().module(core))
                ? view.data().module(core).get(com.voidreclaimer.registry.ModDataComponents.HUD_LINK.get()).stack() : ItemStack.EMPTY;
        int sx = tx + 1;
        // The words start past the slot and a gap: the slot sits a pixel in, where a section's icon sits flush.
        int indent = NAME_INDENT + 3;
        Kit.slot(graphics, sx - 1, ty - 1, false);
        boolean over = inside(mouseX, mouseY, sx, ty, SLOT, SLOT);
        if (link.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(HUD_LINK_MARK), sx + 8, ty + 4, Kit.RIM);
            if (over) {
                hover.stack = ItemStack.EMPTY;
                hover.emptyMount = List.of(Component.translatable(HUD_LINK_NAME), Component.translatable(HUD_LINK_HINT).withColor(Kit.DIM));
            }
            var hint = font.split(Component.translatable(HUD_LINK_HINT), rightWidth() - indent - 4);
            // One line sits level with the slot's middle, as a fitted Link's name does; two or more start at its top.
            int lineY = hint.size() == 1 ? ty + 4 : ty;
            for (var seq : hint) {
                graphics.drawString(font, seq, tx + indent, lineY, Kit.DIM, false);
                lineY += 10;
            }
            ty = Math.max(ty + STEP, lineY + 1);
            List<Integer> links = hudLinkCandidates(player);
            if (links.isEmpty()) {
                for (var seq : font.split(Component.translatable(HUD_LINK_NONE), rightWidth() - 4)) {
                    graphics.drawString(font, seq, tx, ty, Kit.DIM, false);
                    ty += 10;
                }
                return ty + 3;
            }
            return renderHudLinkCandidates(graphics, player, view, links, HUD_LINK_CLICK, tx, ty, mouseX, mouseY, hover);
        }
        graphics.renderItem(link, sx, ty);
        if (over) {
            hover.item(link, sx, ty);
        }
        Component remove = Component.translatable("body.void_reclaimer.remove");
        Component name = link.getHoverName();
        int nameRoom = sectionNameRoom(rightWidth(), font.width(remove)) - (indent - NAME_INDENT);
        graphics.drawString(font, HudPiece.cut(font, name, nameRoom), tx + indent, ty + 4, Kit.TEXT, false);
        int rx = rightX() + rightWidth() - font.width(remove) - 2;
        boolean onRemove = inside(mouseX, mouseY, rx, ty + 3, font.width(remove), 10);
        graphics.drawString(font, remove, rx, ty + 4, onRemove ? Kit.CAUTION : Kit.DIM, false);
        press(graphics, rx, ty + 3, font.width(remove), 10, Component.translatable(HUD_LINK_REMOVE),
                () -> PacketDistributor.sendToServer(BodyActionPayload.removeHudLink()));
        ty += STEP + 3;
        // A Link that would go on in its place (a Mk II over a Mk I, HudLinks.upgrades): offered under the fitted one, the fitted one coming back.
        List<Integer> upgrades = hudLinkCandidates(player).stream()
                .filter(slot -> HudLinks.upgrades(view.data(), player.getInventory().items.get(slot))).toList();
        return upgrades.isEmpty() ? ty : renderHudLinkCandidates(graphics, player, view, upgrades, HUD_LINK_SWAP, tx, ty, mouseX, mouseY, hover);
    }

    /**
     * The Links in inventory slots {@code links}, one cell each, a click fitting it ({@link HudLinks#fitFromInventory}); one the core would
     * refuse is dimmed and says why. {@code click} is the hover line of one that goes in. Gives back where the next line goes.
     */
    private int renderHudLinkCandidates(GuiGraphics graphics, LocalPlayer player, BodyView view, List<Integer> links, String click, int tx, int ty,
                                        int mouseX, int mouseY, Hover hover) {
        int perRow = Math.max(1, (rightWidth() - 2) / STEP);
        for (int i = 0; i < links.size(); i++) {
            int cx = tx + 1 + (i % perRow) * STEP;
            int cy = ty + 1 + (i / perRow) * STEP;
            int slot = links.get(i);
            ItemStack stack = player.getInventory().items.get(slot);
            HudLinks.Fit check = HudLinks.canFit(view.data(), stack);
            boolean on = inside(mouseX, mouseY, cx, cy, SLOT, SLOT);
            Kit.slot(graphics, cx - 1, cy - 1, false);
            if (on) {
                graphics.fill(cx, cy, cx + SLOT, cy + SLOT, Kit.ROW);
            }
            graphics.renderItem(stack, cx, cy);
            graphics.renderItemDecorations(font, stack, cx, cy);
            if (check != HudLinks.Fit.OK) {
                graphics.fill(cx, cy, cx + SLOT, cy + SLOT, 0xA0101418);
            }
            Component blocked = check == HudLinks.Fit.OK ? null : Component.translatable(HudLinks.messageKey(check));
            if (on) {
                hover.item(stack, cx, cy);
                hover.line = blocked == null ? Component.translatable(click).withColor(Kit.ACCENT) : blocked.copy().withColor(Kit.CAUTION);
            }
            Runnable fit = () -> PacketDistributor.sendToServer(BodyActionPayload.fitHudLink(slot));
            regions.add(new Region(cx, cy, SLOT, SLOT, fit));
            spot(graphics, cx, cy, (n, of) -> RecipeRows.install(n, of, stack.getHoverName(), blocked), fit);
        }
        return ty + (links.size() + perRow - 1) / perRow * STEP + 3;
    }

    static final String HUD_LINK_NAME = "body.void_reclaimer.hud_link.name";
    static final String HUD_LINK_MARK = "body.void_reclaimer.hud_link.mark";
    static final String HUD_LINK_HINT = "body.void_reclaimer.hud_link.hint";
    static final String HUD_LINK_NONE = "body.void_reclaimer.hud_link.none";
    static final String HUD_LINK_CLICK = "body.void_reclaimer.hud_link.click_fit";
    static final String HUD_LINK_SWAP = "body.void_reclaimer.hud_link.click_swap";
    static final String HUD_LINK_REMOVE = "body.void_reclaimer.hud_link.remove";

    /** The inventory slots holding a HUD Link, one per slot, in order. */
    private static List<Integer> hudLinkCandidates(LocalPlayer player) {
        List<Integer> slots = new ArrayList<>();
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            if (HudLink.isLink(items.get(i))) {
                slots.add(i);
            }
        }
        return slots;
    }

    /** Installs a part; with shift held, the same on the other side of the body too, if there is one and a second part to fit. */
    private void install(LocalPlayer player, BodyView view, String socketId, @Nullable BodyData.Mount mount, int slot, ItemStack stack) {
        PacketDistributor.sendToServer(mount == null ? BodyActionPayload.installSection(socketId, slot) : BodyActionPayload.installModule(mount, slot));
        Socket partner = net.minecraft.client.gui.screens.Screen.hasShiftDown() ? BodyPairs.partner(view.chassis(), socketId) : null;
        if (partner == null) {
            return;
        }
        int second = secondSlot(player, slot, stack);
        if (second < 0) {
            return;
        }
        if (mount == null) {
            if (BodyRules.canInstallSection(view, partner.id(), stack) == BodyRules.Check.OK) {
                PacketDistributor.sendToServer(BodyActionPayload.installSection(partner.id(), second));
            }
        } else if (view.section(partner.id()) != null) {
            BodyData.Mount other = new BodyData.Mount(partner.id(), mount.kind(), mount.index());
            if (view.mounts(partner.id()).contains(other) && BodyRules.canInstallModule(view, other, stack) == BodyRules.Check.OK) {
                PacketDistributor.sendToServer(BodyActionPayload.installModule(other, second));
            }
        }
    }

    /** Where a second copy of {@code stack} is: the same slot if it holds two, or else another; -1 for none. */
    private static int secondSlot(LocalPlayer player, int slot, ItemStack stack) {
        var items = player.getInventory().items;
        if (items.get(slot).getCount() >= 2) {
            return slot;
        }
        int sameItem = -1;
        for (int i = 0; i < items.size(); i++) {
            if (i != slot && ItemStack.isSameItemSameComponents(items.get(i), stack)) {
                return i;
            }
            // An issued part and a made one are the same part: either makes the pair. A one-of-a-kind part from a wreck is not, nor is
            // one from an old body, which no longer fits.
            if (i != slot && sameItem < 0 && items.get(i).is(stack.getItem()) && com.voidreclaimer.relic.Artifact.of(items.get(i)) == null
                    && com.voidreclaimer.body.IssuedParts.fits(player, items.get(i))) {
                sameItem = i;
            }
        }
        return sameItem;
    }

    /**
     * With nothing to fit in the inventory: the unlocked Replicator recipes that make a part that would, to queue with a click, but not
     * one that makes the part already {@code there}.
     */
    private void renderQueueable(GuiGraphics graphics, LocalPlayer player, BodyView view, String socketId, ItemStack there, int tx, int ty,
            int mouseX, int mouseY, Hover hover) {
        ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        List<RecipeHolder<ReplicatorRecipe>> recipes = new ArrayList<>();
        for (RecipeHolder<ReplicatorRecipe> holder : player.level().getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get())) {
            if (data.isUnlocked(holder.value().milestone()) && fits(view, socketId, holder.value().result())
                    && !ItemStack.isSameItem(holder.value().result(), there)) {
                recipes.add(holder);
            }
        }
        if (recipes.isEmpty()) {
            return;
        }
        graphics.drawString(font, Component.translatable("body.void_reclaimer.can_queue"), tx, ty, Kit.DIM, false);
        int perRow = Math.max(1, (rightWidth() - 2) / STEP);
        for (int i = 0; i < recipes.size(); i++) {
            int sx = tx + 1 + (i % perRow) * STEP;
            int sy = ty + 12 + (i / perRow) * STEP;
            ReplicatorRecipe recipe = recipes.get(i).value();
            ItemStack result = recipe.result();
            // A kit is drawn as its first part: the narrator and the tooltip's last line name the design, not that part.
            Component design = recipe.displayName();
            boolean over = inside(mouseX, mouseY, sx, sy, SLOT, SLOT);
            Kit.slot(graphics, sx - 1, sy - 1, false);
            if (over) {
                graphics.fill(sx, sy, sx + SLOT, sy + SLOT, Kit.ROW);
            }
            graphics.renderItem(result, sx, sy);
            if (over) {
                hover.item(result, sx, sy);
                hover.line = RecipeRows.queueHint(design, recipe.totalCount()).copy().withColor(Kit.ACCENT);
            }
            var id = recipes.get(i).id();
            Runnable queue = () -> PacketDistributor.sendToServer(ReplicatorActionPayload.queue(id));
            regions.add(new Region(sx, sy, SLOT, SLOT, queue));
            spot(graphics, sx, sy, (n, of) -> RecipeRows.queue(n, of, design), queue);
        }
    }

    /** Whether a recipe's result could go in this socket or on the selected mount. */
    private boolean fits(BodyView view, String socketId, ItemStack result) {
        if (selectedMount != null) {
            return Parts.isModule(result, selectedMount.kind());
        }
        Socket socket = view.chassis().socket(socketId);
        SectionStats section = Parts.section(result);
        if (section == null || socket == null) {
            return false;
        }
        // Not another frame's core section: the body would refuse it (BodyRules.otherFrame).
        return socketId.equals(view.chassis().coreSocket()) ? section.isCore() && !BodyRules.otherFrame(view, section)
                : socket.accepts(section.socketType());
    }

    /** The first Body Blueprint with a saved design in the inventory, or null. */
    @Nullable
    static com.voidreclaimer.body.Blueprint heldBlueprint(LocalPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            var design = stack.get(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
            if (design != null) {
                return design;
            }
        }
        return null;
    }

    /**
     * "Condition 63%  [Repair: M3 S2]" for a worn section, its condition the lowest of the section and the modules on it ({@link Wear#lowest})
     * and its cost what mends them all, as the server charges; nothing when none is worn. Returns the next line's y.
     */
    private int renderCondition(GuiGraphics graphics, LocalPlayer player, BodyData body, String socketId, int tx, int ty,
                                int mouseX, int mouseY) {
        float condition = Wear.lowest(body, socketId);
        if (condition >= 1f) {
            return ty;
        }
        int color = condition >= Wear.FULL_EFFECT ? Kit.CAUTION : Kit.CRITICAL;
        Component label = Component.translatable("body.void_reclaimer.condition", Math.round(condition * 100));
        graphics.drawString(font, label, tx, ty, color, false);
        DustCost cost = repairCost(player.level().getRecipeManager(), body, socketId);
        boolean affordable = cost.canAfford(player.getData(ModAttachments.DUST));
        Component repair = Component.translatable("body.void_reclaimer.repair", costText(player, cost));
        int rx = tx + font.width(label) + 6;
        boolean over = inside(mouseX, mouseY, rx, ty - 1, font.width(repair), 10);
        graphics.drawString(font, repair, rx, ty, !affordable ? Kit.DIM : over ? Kit.ACCENT : Kit.TEXT, false);
        press(graphics, rx, ty - 1, font.width(repair), 10, repair, () -> PacketDistributor.sendToServer(BodyActionPayload.repair(socketId)));
        return ty + 11;
    }

    // The repair cost reads every recipe, so it is worked out again only when the body, the section or the recipes change.
    private BodyData costBody;
    private String costSocket;
    private RecipeManager costRecipes;
    private DustCost cachedCost = DustCost.NONE;

    private DustCost repairCost(RecipeManager recipes, BodyData body, String socketId) {
        if (body != costBody || !socketId.equals(costSocket) || recipes != costRecipes) {
            cachedCost = Wear.repairCost(recipes, body, socketId);
            costBody = body;
            costSocket = socketId;
            costRecipes = recipes;
        }
        return cachedCost;
    }

    private static String costText(LocalPlayer player, DustCost cost) {
        StringBuilder text = new StringBuilder();
        for (var kind : com.voidreclaimer.dust.DustKinds.ordered(player.registryAccess(), cost.amounts().keySet())) {
            String name = com.voidreclaimer.dust.DustKinds.name(player.registryAccess(), kind).getString();
            text.append(text.isEmpty() ? "" : " ").append(name.isEmpty() ? "?" : name.substring(0, 1)).append(Mth.ceil(cost.get(kind)));
        }
        return text.isEmpty() ? "-" : text.toString();
    }

    /** The section's own casing (cycles through Default and the available casings) and accent. Returns the next y. */
    private int renderPaint(GuiGraphics graphics, LocalPlayer player, Cosmetics cosmetics, String socketId, int tx, int ty,
                            int mouseX, int mouseY) {
        RegistryAccess access = player.registryAccess();
        ReplicatorData replicator = player.getData(ModAttachments.REPLICATOR);
        Cosmetics.SectionPaint paint = cosmetics.paint(socketId);
        Component casingName = paint.casing().isPresent()
                ? Cosmetics.name(access, VoidReclaimerRegistries.CASING, paint.casing().get())
                : Component.translatable("body.void_reclaimer.paint.default");
        Component casing = Component.translatable("body.void_reclaimer.paint", casingName);
        int w = font.width(casing) + 6;
        chip(graphics, tx, ty, w, casing, false, mouseX, mouseY);
        press(graphics, tx, ty, w, 11, casing, () -> {
            // Default -> each available casing in order -> Default.
            List<com.voidreclaimer.registry.OrderedRegistry.Entry<Casing>> casings = Cosmetics.casings(access).stream()
                    .filter(e -> Cosmetics.isAvailable(e.value(), replicator::isUnlocked)).toList();
            int index = paint.casing().map(key -> {
                for (int i = 0; i < casings.size(); i++) {
                    if (casings.get(i).key().equals(key)) {
                        return i;
                    }
                }
                return -1;
            }).orElse(-1);
            java.util.Optional<net.minecraft.resources.ResourceKey<Casing>> next = index + 1 < casings.size()
                    ? java.util.Optional.of(casings.get(index + 1).key()) : java.util.Optional.empty();
            PacketDistributor.sendToServer(BodyActionPayload.cosmetics(cosmetics.withPaint(socketId,
                    new Cosmetics.SectionPaint(next, paint.accent()))));
        });
        ty += 13;
        int sx = tx;
        // "Default" swatch, then the palette.
        graphics.renderOutline(sx, ty, 9, 9, paint.accent().isEmpty() ? 0xFFFFFFFF : Kit.RIM);
        graphics.drawString(font, "-", sx + 2, ty, Kit.DIM, false);
        press(graphics, sx, ty, 9, 9, Component.translatable("body.void_reclaimer.accent").append(": ")
                        .append(Component.translatable("body.void_reclaimer.trail.none")),
                () -> PacketDistributor.sendToServer(BodyActionPayload.cosmetics(
                        cosmetics.withPaint(socketId, new Cosmetics.SectionPaint(paint.casing(), java.util.Optional.empty())))));
        sx += 11;
        int place = 0;
        for (int color : ACCENTS) {
            graphics.fill(sx, ty, sx + 9, ty + 9, 0xFF000000 | color);
            if (paint.accent().isPresent() && paint.accent().get() == color) {
                graphics.renderOutline(sx - 1, ty - 1, 11, 11, 0xFFFFFFFF);
            }
            press(graphics, sx, ty, 9, 9, colour("body.void_reclaimer.accent", ++place),
                    () -> PacketDistributor.sendToServer(BodyActionPayload.cosmetics(
                            cosmetics.withPaint(socketId, new Cosmetics.SectionPaint(paint.casing(), java.util.Optional.of(color))))));
            sx += 11;
        }
        return ty + 12;
    }

    /** Save / Apply / Queue missing for the first blueprint in the inventory, if any. */
    private void renderBlueprint(GuiGraphics graphics, LocalPlayer player, int bx, int by, int mouseX, int mouseY) {
        var items = player.getInventory().items;
        int slot = -1;
        for (int i = 0; i < items.size(); i++) {
            if (com.voidreclaimer.body.Blueprints.isBlueprint(items.get(i))) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            return;
        }
        int blueprintSlot = slot;
        boolean saved = items.get(slot).has(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
        graphics.renderItem(items.get(slot), bx, by - 3);
        int x0 = bx + 18;
        for (BodyActionPayload.Action action : List.of(BodyActionPayload.Action.BLUEPRINT_SAVE, BodyActionPayload.Action.BLUEPRINT_APPLY,
                BodyActionPayload.Action.BLUEPRINT_QUEUE)) {
            if (action != BodyActionPayload.Action.BLUEPRINT_SAVE && !saved) {
                continue;
            }
            Component label = Component.translatable("body.void_reclaimer.blueprint." + action.name().substring(10).toLowerCase(Locale.ROOT));
            int w = font.width(label) + 6;
            if (x0 + w > rightX() + rightWidth()) {
                // Long translations wrap under the first chip.
                x0 = bx + 18;
                by += 13;
            }
            int chipY = by;
            chip(graphics, x0, chipY, w, label, false, mouseX, mouseY);
            press(graphics, x0, chipY, w, 11, label, () -> PacketDistributor.sendToServer(BodyActionPayload.blueprint(action, blueprintSlot)));
            x0 += w + 3;
        }
    }

    /**
     * A body drawn as one model has no sections to paint: one colour stands in for casing and accent, on the plates its paint layer
     * covers, or over all of it when it has none. So no control is shown that changes nothing.
     */
    private static boolean wholeModel(BodyView view) {
        return !BodyRigs.of(view).casings();
    }

    private void renderCosmetics(GuiGraphics graphics, LocalPlayer player, BodyView view, int top, int mouseX, int mouseY) {
        Cosmetics cosmetics = view.data().cosmetics();
        boolean whole = wholeModel(view);
        int cx = rightX() + 2;
        // Under the stats, however many lines they took.
        int cy = top;
        RegistryAccess access = player.registryAccess();
        ReplicatorData replicator = player.getData(ModAttachments.REPLICATOR);
        Component casing = Component.translatable("body.void_reclaimer.casing", Cosmetics.name(access, VoidReclaimerRegistries.CASING, cosmetics.casing()));
        Component trail = Component.translatable("body.void_reclaimer.trail", Cosmetics.name(access, VoidReclaimerRegistries.TRAIL, cosmetics.trail()));
        int casingWidth = whole ? -4 : font.width(casing) + 6;
        if (!whole) {
            chip(graphics, cx, cy, casingWidth, casing, false, mouseX, mouseY);
            press(graphics, cx, cy, casingWidth, 11, casing, () -> PacketDistributor.sendToServer(BodyActionPayload.cosmetics(
                    cosmetics.withCasing(Cosmetics.next(access, VoidReclaimerRegistries.CASING, Casing::order, cosmetics.casing(),
                            replicator::isUnlocked)))));
        }
        int trailX = cx + casingWidth + 4;
        int trailY = cy;
        int trailWidth = font.width(trail) + 6;
        if (trailX + trailWidth > rightX() + rightWidth()) {
            // Long names: the trail chip wraps to its own line.
            trailX = cx;
            trailY = cy + 13;
        }
        chip(graphics, trailX, trailY, trailWidth, trail, false, mouseX, mouseY);
        press(graphics, trailX, trailY, trailWidth, 11, trail, () -> PacketDistributor.sendToServer(BodyActionPayload.cosmetics(
                cosmetics.withTrail(Cosmetics.next(access, VoidReclaimerRegistries.TRAIL, Trail::order, cosmetics.trail(),
                        replicator::isUnlocked)))));
        int sy = trailY + 14;
        graphics.drawString(font, Component.translatable(whole ? "body.void_reclaimer.tint" : "body.void_reclaimer.accent"), cx, sy + 1, Kit.DIM, false);
        int sx = cx + 40;
        int place = 0;
        for (int color : ACCENTS) {
            graphics.fill(sx, sy, sx + 10, sy + 10, 0xFF000000 | color);
            if ((whole ? cosmetics.tint() : cosmetics.accent()) == color) {
                graphics.renderOutline(sx - 1, sy - 1, 12, 12, 0xFFFFFFFF);
            }
            press(graphics, sx, sy, 10, 10, colour(whole ? "body.void_reclaimer.tint" : "body.void_reclaimer.accent", ++place),
                    () -> PacketDistributor.sendToServer(BodyActionPayload.cosmetics(whole ? cosmetics.withTint(color) : cosmetics.withAccent(color))));
            sx += 12;
        }
        renderBlueprint(graphics, player, cx, sy + 16, mouseX, mouseY);
    }

    /** What the narrator reads for swatch {@code place} of the palette, counted from 1, in the row named by {@code row}: "Colour 3 of 8", "Accent 3 of 8" (the owner's answer of 2026-11-12). */
    private static Component colour(String row, int place) {
        return Component.translatable(COLOUR, Component.translatable(row), place, ACCENTS.length);
    }

    private void chip(GuiGraphics graphics, int bx, int by, int bw, Component label, boolean active, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, bx, by, bw, 11);
        graphics.fill(bx, by, bx + bw, by + 11, active ? Kit.ROW_SELECTED : hover ? Kit.ROW : Kit.INSET);
        graphics.renderOutline(bx, by, bw, 11, active ? Kit.ACCENT : Kit.RIM);
        graphics.drawString(font, label, bx + 3, by + 2, active ? Kit.ACCENT : Kit.TEXT, false);
    }

    private void line(GuiGraphics graphics, int tx, int ty, Component text, int color) {
        graphics.drawString(font, font.plainSubstrByWidth(text.getString(), rightWidth() - 4), tx, ty, color, false);
    }

    // ---- input --------------------------------------------------------------------------------------------

    /**
     * Where this panel's clicks go right now, for the GUI layout debug. A region is left out where a tree row or part place widget
     * (UI 4.4e, f) already marks the same place: the debug lists widgets itself, and one place listed twice is not an overlap.
     */
    List<com.voidreclaimer.debug.GuiLayout.Rect> debugRegions() {
        List<com.voidreclaimer.debug.GuiLayout.Rect> rects = new ArrayList<>();
        for (int i = 0; i < regions.size(); i++) {
            Region region = regions.get(i);
            if (widgets().stream().anyMatch(row -> row.visible && row.getX() == region.x() && row.getY() == region.y()
                    && row.getWidth() == region.w() && row.getHeight() == region.h())) {
                continue;
            }
            rects.add(new com.voidreclaimer.debug.GuiLayout.Rect("body " + i, region.x(), region.y(), region.w(), region.h()));
        }
        return rects;
    }

    boolean mouseClicked(LocalPlayer player, double mouseX, double mouseY) {
        for (Region region : List.copyOf(regions)) {
            if (region.contains(mouseX, mouseY)) {
                region.action().run();
                return true;
            }
        }
        return false;
    }

    boolean mouseScrolled(LocalPlayer player, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        return true;
    }

    @Nullable
    String selectedSocket() {
        return selectedSocket;
    }

    @Nullable
    BodyData.Mount selectedMount() {
        return selectedMount;
    }

    /** What was last drawn under the mouse, or null. */
    @Nullable
    Preview preview() {
        return preview;
    }

    /** The area filter, or null for every socket. */
    @Nullable
    String area() {
        return area;
    }

    /** Selects a socket, as clicking its row does, and clears a filter that would hide it. */
    void select(String socket, @Nullable BodyData.Mount mount) {
        selectedSocket = socket;
        selectedMount = mount;
        area = null;
    }

    /**
     * Takes over where the last panel was: its chosen socket and mount, its area filter and where the tree was scrolled. A host
     * screen sets itself up again, with a new panel, when JEI hands it back or the window resizes; without this the Body tab came
     * back with nothing chosen. Null, on a screen's first set-up, keeps nothing.
     */
    void keepPlace(@Nullable BodyPanel last) {
        if (last == null) {
            return;
        }
        area = last.area;
        selectedSocket = last.selectedSocket;
        selectedMount = last.selectedMount;
        scroll = last.scroll;
    }

    /** Back to the body's stats. */
    void clearSelection() {
        selectedSocket = null;
        selectedMount = null;
    }

    /** The tree's row height, for screens that size the tree to fit. */
    static int treeRowHeight() {
        return TREE_ROW;
    }

    /**
     * A shown row of the socket tree (UI 4.4e): Tab and the arrows reach it, Enter opens its socket's details (a click also closes them),
     * and the narrator reads the socket, its section and where the row is ({@link RecipeRows#socket}). Down from the last shown row
     * scrolls the tree on, up from the first back. It draws nothing and takes no clicks: the panel draws the row, the ring when the
     * keyboard reached it, and handles the mouse itself.
     */
    private final class TreeRow extends AbstractButton {
        final int slot;

        TreeRow(int slot) {
            super(0, 0, TREE_WIDTH, TREE_ROW, Component.empty());
            this.slot = slot;
            visible = false;
        }

        /** Whether the keyboard reached this row, for the ring the panel draws round it. */
        boolean ringed() {
            return visible && isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        }

        @Nullable
        private Row row() {
            int index = scroll + slot;
            return visible && index < lastRows.size() ? lastRows.get(index) : null;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        /** Silent, as a row was before it was a widget. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        @Override
        public void onPress() {
            Row row = row();
            if (row != null) {
                open(row.socket().id());
            }
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (visible && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP)) {
                int next = RecipeRows.scrollAfter(slot, scroll, lastVisible, lastRows.size(), key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN);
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
            Row row = row();
            LocalPlayer player = Minecraft.getInstance().player;
            if (row == null || player == null) {
                return;
            }
            String socketId = row.socket().id();
            ItemStack section = Bodies.view(player).data().section(socketId);
            Component part = section.isEmpty() ? Component.translatable("body.void_reclaimer.empty_socket") : section.getHoverName();
            output.add(NarratedElementType.TITLE,
                    RecipeRows.socket(scroll + slot, lastRows.size(), socketName(socketId), part, socketId.equals(selectedSocket)));
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    /**
     * A part's place in the details (UI 4.4f): a mount on the open section, a part in the inventory that fits, or a design to queue. Tab
     * and the arrows reach it, Enter does what a click on it does (choose the mount, install the part, with Shift its pair too, or queue
     * the design), and the narrator reads what Enter would do and "Part N of M" ({@link RecipeRows#mount}, {@link RecipeRows#install},
     * {@link RecipeRows#queue}). The panel gives the places out as it draws them ({@link #spot}); like a tree row, it draws nothing and
     * takes no clicks.
     */
    private final class PartSpot extends AbstractButton {
        final int index;
        java.util.function.BiFunction<Integer, Integer, Component> line = (i, n) -> Component.empty();
        Runnable action = () -> {};

        PartSpot(int index) {
            super(0, 0, SLOT, SLOT, Component.empty());
            this.index = index;
            visible = false;
        }

        boolean ringed() {
            return visible && isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        /** Silent, as a slot was before it was a widget. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        @Override
        public void onPress() {
            if (visible) {
                action.run();
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            if (!visible || index >= lastPartCount) {
                return;
            }
            output.add(NarratedElementType.TITLE, line.apply(index, lastPartCount));
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    /** A text button the keyboard can reach (i001): placed as it is drawn, it draws nothing but its ring, and a click goes to its region. */
    private final class TextSpot extends AbstractButton {
        Runnable action = () -> {};

        TextSpot() {
            super(0, 0, 0, 0, Component.empty());
            visible = false;
        }

        boolean ringed() {
            return visible && isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        /** Silent, as the text was before it was a widget. */
        @Override
        public void playDownSound(SoundManager sounds) {}

        @Override
        public void onPress() {
            if (visible) {
                action.run();
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            if (!visible) {
                return;
            }
            output.add(NarratedElementType.TITLE, getMessage());
            if (isFocused()) {
                output.add(NarratedElementType.USAGE, Component.translatable(RecipeRows.USAGE));
            }
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    /** Inventory slots holding sections that could go in {@code socketId}. */
    private static List<Integer> sectionCandidates(LocalPlayer player, BodyView view, String socketId) {
        Socket socket = view.chassis().socket(socketId);
        boolean core = socketId.equals(view.chassis().coreSocket());
        List<Integer> slots = new ArrayList<>();
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            SectionStats section = Parts.section(items.get(i));
            // A starter part that doesn't fit this body (an old one, or any in a shell) isn't offered, so the Replicator's list shows instead.
            if (section != null && socket != null && (core ? section.isCore() : socket.accepts(section.socketType()))
                    && com.voidreclaimer.body.IssuedParts.fits(player, items.get(i))) {
                slots.add(i);
            }
        }
        return slots;
    }

    /** Inventory slots holding modules of {@code kind}. */
    private static List<Integer> moduleCandidates(LocalPlayer player, ModuleKind kind) {
        List<Integer> slots = new ArrayList<>();
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            if (Parts.isModule(items.get(i), kind) && com.voidreclaimer.body.IssuedParts.fits(player, items.get(i))) {
                slots.add(i);
            }
        }
        return slots;
    }

    /** {@code body.void_reclaimer.socket.<id>}, or the id made readable. */
    static Component socketName(String socketId) {
        String key = "body.void_reclaimer.socket." + socketId;
        return Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(readable(socketId));
    }

    private static Component areaName(String area) {
        String key = "body.void_reclaimer.area." + area;
        return Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(readable(area));
    }

    private static String readable(String id) {
        String text = id.replace('_', ' ');
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /**
     * The mark in an empty mount: two letters from the lang file, its own for each kind. The first letter alone made Core and Cosmetic
     * both "C" and Storage and Sensor both "S" (the owner's Build it of 2026-11-22, n1121f-mount-letters; {@code MountMarksTest}).
     */
    static Component kindMark(ModuleKind kind) {
        return Component.translatable(markKey(kind));
    }

    static String markKey(ModuleKind kind) {
        return "body.void_reclaimer.kind." + kind.getSerializedName() + ".mark";
    }

    private static String fmt(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
