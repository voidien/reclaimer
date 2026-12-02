package com.voidreclaimer.client.screen;

import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.body.assembly.AssemblyCamera;
import com.voidreclaimer.body.assembly.StatDelta;
import com.voidreclaimer.client.render.body.BodyBounds;
import com.voidreclaimer.client.render.body.BodyRenderer;
import com.voidreclaimer.client.render.body.BoneProbe;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The full-window assembly view: the body's model in the centre, turned by dragging and zoomed by scrolling, with the Body
 * tab's socket tree on the left and its details and parts on the right ({@link BodyPanel}). Like the Replicator, it does not
 * pause the game. Closing it goes back to the Body tab.
 */
public final class AssemblyScreen extends Screen implements com.voidreclaimer.client.debug.GuiDebug.Regions {
    private static final int GUTTER = 6;
    private static final int TOP = 20;
    private static final int TREE_WIDTH = 112;
    private static final int DETAILS_WIDTH = 150;
    /** Room under the tree for its "n empty" line. */
    private static final int TREE_FOOTER = 56;
    /** The smallest screen the frame reaches in from: 1280x720 at GUI scale 3, where the frame's band shows only in the gutters. */
    private static final int TIGHT_WIDTH = 427;
    private static final int TIGHT_HEIGHT = 240;
    private static final int VIEW = 0xFF0A1420;
    /** The blueprint grid, in the AI cyan's mid tone. */
    /** The blueprint grid's steel blue (the owner kept it over the AI cyan, 2026-11-07). */
    private static final int GRID = 0x224C7FA8;
    private static final int GRID_MAJOR = 0x554C7FA8;
    /** Grid lines stay at least this far apart, in GUI pixels. */
    private static final int GRID_MIN_PIXELS = 12;
    private static final int GRID_MAJOR_EVERY = 4;
    /** How much of the view the body fills at zoom 1. */
    private static final float FIT = 0.42f;
    static final float START_YAW = 35f;
    /** {@code renderEntityInInventory} draws the body this far up the GUI's depth. */
    private static final float Z_BASE = 50f;
    /** How far behind the body's middle a marker still shows, as a share of its radius. */
    private static final float FAR_SHARE = 0.15f;
    private static final double PICK_RADIUS = 6.0;
    private static final int MARKER_SOCKET = Kit.CYAN;
    private static final int MARKER_MOUNT = 0xFFFFC857;
    /** The ring round a frame's core mount while a body is docked in it. */
    private static final int MARKER_DOCKED = Kit.OK;
    private static final String WORSE_ARROW = "\u2193";
    static final float START_PITCH = -18f;

    private Button explode;
    private final AssemblyCamera camera = new AssemblyCamera(START_YAW, START_PITCH);
    private BodyPanel panel;
    /** How far in the kit's frame puts everything: up to {@link Kit#MARGIN} where the screen has room, none at 1280x720 and GUI 3. */
    private int edge;
    private int viewLeft;
    private int viewRight;
    private int viewTop;
    private int viewBottom;
    private boolean dragging;
    /** The mouse travelled since the press: a drag, not a click on a marker. */
    private boolean moved;
    private List<BoneProbe.Point> markers = List.of();
    /** How the body was drawn this frame, to turn a point on it back into the body's own space. */
    private float drawnScale = 1f;
    private final Quaternionf drawnPose = new Quaternionf();
    private final Vector3f drawnShift = new Vector3f();
    private long lastFrame;

    public AssemblyScreen() {
        super(Component.translatable("assembly.void_reclaimer.title"));
    }

    /** The 3D view's width on a GUI {@code width} by {@code height}: what the tree, the details and the gutters leave. */
    static int viewWidth(int width, int height) {
        int edge = Kit.margin(TIGHT_WIDTH, TIGHT_HEIGHT, width, height);
        return width - 2 * edge - 4 * GUTTER - TREE_WIDTH - DETAILS_WIDTH;
    }

    @Override
    protected void init() {
        edge = Kit.margin(TIGHT_WIDTH, TIGHT_HEIGHT, width, height);
        int rightX = width - edge - GUTTER - DETAILS_WIDTH;
        viewLeft = edge + GUTTER * 2 + TREE_WIDTH;
        viewRight = viewLeft + viewWidth(width, height);
        viewTop = edge + TOP;
        viewBottom = height - edge - GUTTER;
        int rows = Math.max(BodyPanel.TREE_ROWS, (height - 2 * edge - TOP - TREE_FOOTER) / BodyPanel.treeRowHeight());
        BodyPanel lastPanel = panel;
        panel = new BodyPanel(font, edge + GUTTER, edge + TOP, new BodyPanel.Layout(TREE_WIDTH, rows, rightX, DETAILS_WIDTH, viewBottom));
        panel.keepPlace(lastPanel);
        // The socket tree and its part places first in the Tab order (UI 4.4e, f): they are what the screen is for.
        panel.widgets().forEach(this::addRenderableWidget);
        addRenderableWidget(Button.builder(Component.translatable("assembly.void_reclaimer.back"), b -> onClose())
                .bounds(width - edge - GUTTER - 50, edge + 3, 50, 14).build(KitButton::new));
        explode = addRenderableWidget(Button.builder(Component.translatable("assembly.void_reclaimer.explode"), b -> camera.toggleExploded())
                .bounds(viewLeft + 3, viewTop + 3, 52, 13).build(KitButton::new));
        BoneProbe.capture(true);
    }

    @Override
    public void removed() {
        BoneProbe.capture(false);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The kit's frame round the whole screen; the tree and the details sit on insets that cover its band where it reaches in.
        Kit.frame(graphics, edge, edge, width - 2 * edge, height - 2 * edge, edge);
        Kit.inset(graphics, edge + GUTTER - 2, viewTop - 2, edge + GUTTER + TREE_WIDTH + 2, viewBottom);
        Kit.inset(graphics, viewRight + GUTTER - 2, viewTop - 2, width - edge - GUTTER + 2, viewBottom);
        graphics.fill(viewLeft, viewTop, viewRight, viewBottom, VIEW);
        graphics.renderOutline(viewLeft - 1, viewTop - 1, viewRight - viewLeft + 2, viewBottom - viewTop + 2, Kit.RIM);
        LocalPlayer player = minecraft.player;
        if (player != null) {
            renderGrid(graphics, pixelsPerBlock(player));
        }
    }

    /** The blueprint grid: squares of a whole number of blocks round the view's centre, every fourth line stronger. */
    private void renderGrid(GuiGraphics graphics, float pixelsPerBlock) {
        int step = AssemblyCamera.gridStep(pixelsPerBlock, GRID_MIN_PIXELS);
        float spacing = step * pixelsPerBlock;
        int cx = (viewLeft + viewRight) / 2;
        int cy = (viewTop + viewBottom) / 2;
        int columns = (int) ((viewRight - viewLeft) / 2 / spacing) + 1;
        int rows = (int) ((viewBottom - viewTop) / 2 / spacing) + 1;
        for (int i = -columns; i <= columns; i++) {
            int x = cx + Math.round(i * spacing);
            if (x >= viewLeft && x < viewRight) {
                graphics.fill(x, viewTop, x + 1, viewBottom, i % GRID_MAJOR_EVERY == 0 ? GRID_MAJOR : GRID);
            }
        }
        for (int i = -rows; i <= rows; i++) {
            int y = cy + Math.round(i * spacing);
            if (y >= viewTop && y < viewBottom) {
                graphics.fill(viewLeft, y, viewRight, y + 1, i % GRID_MAJOR_EVERY == 0 ? GRID_MAJOR : GRID);
            }
        }
        graphics.drawString(font, Component.translatable(step == 1 ? "assembly.void_reclaimer.grid_one" : "assembly.void_reclaimer.grid", step), viewLeft + 3, viewBottom - 11, Kit.DIM, false);
    }

    @Override
    public java.util.List<com.voidreclaimer.debug.GuiLayout.Rect> debugRegions() {
        return panel.debugRegions();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.ASSEMBLY_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        long now = Util.getMillis();
        camera.advance(lastFrame == 0L ? 0f : (now - lastFrame) / 1000f);
        lastFrame = now;
        Kit.label(graphics, font, title, edge + GUTTER, edge + 6, Kit.ACCENT);
        // What the panel drew under the mouse last frame; the panel comes after the model, over it.
        BodyView current = Bodies.view(player);
        BodyPanel.Preview hovered = panel.preview();
        BodyView preview = hovered == null ? null : previewOf(current, hovered, player);
        BodyRenderer.setPreview(preview, hovered == null ? null : hovered.socket(), hovered == null ? null : hovered.mount());
        BodyRenderer.setShowWear(true);
        renderBody(graphics, player);
        BodyRenderer.setShowWear(false);
        // Again over the model: a big body at close range would hide it.
        explode.render(graphics, mouseX, mouseY, partialTick);
        BodyRenderer.setPreview(null, null, null);
        renderMarkers(graphics, player, mouseX, mouseY);
        if (preview != null) {
            renderChanges(graphics, hovered.stack().getHoverName(), StatDelta.between(current.stats(), preview.stats(), com.voidreclaimer.body.BodyTurning.limits()));
        }
        panel.render(graphics, player, mouseX, mouseY);
    }

    private static BodyView previewOf(BodyView view, BodyPanel.Preview part, LocalPlayer player) {
        return part.mount() != null ? Bodies.withModule(view, part.mount(), part.stack(), player.registryAccess())
                : Bodies.withSection(view, part.socket(), part.stack(), player.registryAccess());
    }

    /**
     * The stats a hovered part would change, in the view's bottom right, on a kit inset: green is better, dim with a down arrow worse.
     * Where a value beside its label would make the box wider than the view, each value goes under its label ({@link ChangeBoxLayout}).
     */
    private void renderChanges(GuiGraphics graphics, Component part, List<StatDelta.Row> rows) {
        List<Component> labels = new ArrayList<>();
        List<String> values = new ArrayList<>();
        int labelWidth = 0;
        int valueWidth = 0;
        for (StatDelta.Row row : rows) {
            Component label = Component.translatable("assembly.void_reclaimer.stat." + row.key());
            // A worse stat is a trade, not a fault: no colour, an arrow (the owner's answer of 2026-11-07).
            String value = row.better() ? StatDelta.text(row) : StatDelta.text(row) + " " + WORSE_ARROW;
            labels.add(label);
            values.add(value);
            labelWidth = Math.max(labelWidth, font.width(label));
            valueWidth = Math.max(valueWidth, font.width(value));
        }
        int margin = ChangeBoxLayout.PAD;
        ChangeBoxLayout box = ChangeBoxLayout.of(labelWidth, valueWidth, font.width(part), rows.size(),
                viewRight - viewLeft - 2 * margin, viewBottom - viewTop - 2 * margin);
        int x = viewRight - margin - box.width();
        int y = viewBottom - margin - box.height();
        Kit.inset(graphics, x, y, viewRight - margin, viewBottom - margin);
        graphics.drawString(font, part, x + ChangeBoxLayout.PAD, y + ChangeBoxLayout.PAD, Kit.ACCENT, false);
        for (int i = 0; i < rows.size(); i++) {
            graphics.drawString(font, labels.get(i), x + ChangeBoxLayout.PAD, y + box.labelY(i), Kit.TEXT, false);
            graphics.drawString(font, values.get(i), x + box.valueX(labelWidth), y + box.valueY(i), rows.get(i).better() ? Kit.OK : Kit.DIM, false);
        }
    }

    /** Where a marker counts as on the far side: just behind the body's middle, so the edges of a thin body stay reachable. */
    private float farLimit(LocalPlayer player) {
        return Z_BASE - FAR_SHARE * BodyBounds.radius(Bodies.view(player)) * player.getScale() * drawnScale;
    }

    private void renderMarkers(GuiGraphics graphics, LocalPlayer player, int mouseX, int mouseY) {
        String area = panel.area();
        var view = Bodies.view(player);
        var chassis = view.chassis();
        BodyData docked = view.data().docked();
        markers = AssemblyMarkers.visible(BoneProbe.latest(), panel.selectedSocket(), socket -> {
            var found = chassis.socket(socket);
            return area == null || (found != null && found.area().equals(area));
        }, farLimit(player), docked != null);
        var blueprint = BodyPanel.heldBlueprint(player);
        java.util.Set<String> wanted = blueprint == null ? java.util.Set.of() : blueprint.differsFrom(view.data());
        BoneProbe.Point over = overView(mouseX, mouseY) ? AssemblyMarkers.pick(markers, mouseX, mouseY, PICK_RADIUS).orElse(null) : null;
        long now = Util.getMillis();
        graphics.enableScissor(viewLeft, viewTop, viewRight, viewBottom);
        for (BoneProbe.Point point : markers) {
            int x = Math.round(point.at().x());
            int y = Math.round(point.at().y());
            boolean selected = point.mount() == null ? point.socket().equals(panel.selectedSocket()) && panel.selectedMount() == null
                    : point.mount().equals(panel.selectedMount());
            int colour = markerColour(view, point);
            graphics.renderOutline(x - 3, y - 3, 7, 7, selected || point == over ? 0xFFFFFFFF : colour);
            if (point.kind() == BoneProbe.Kind.SOCKET && wanted.contains(point.socket())) {
                // A held Blueprint wants something else here: a pulsing ring round the marker, which keeps its own colour.
                graphics.renderOutline(x - 5, y - 5, 11, 11, AssemblyMarkers.pulse(colour, now));
            }
            if (docked != null && AssemblyMarkers.coreMount(point)) {
                // A body docked here as the frame's core: a steady ring round the mount, its own core idle under it.
                graphics.renderOutline(x - 5, y - 5, 11, 11, MARKER_DOCKED);
            }
            if (point.filled()) {
                graphics.fill(x - 1, y - 1, x + 2, y + 2, colour);
            }
        }
        graphics.disableScissor();
        if (over != null) {
            Component name = over.mount() == null ? BodyPanel.socketName(over.socket())
                    : BodyPanel.socketName(over.socket()).copy().append(" / ").append(over.mount().kind().displayName());
            if (docked != null && AssemblyMarkers.coreMount(over)) {
                graphics.renderComponentTooltip(font, List.of(name, Component.translatable("assembly.void_reclaimer.docked",
                        dockedSize(docked, player)).withColor(MARKER_DOCKED)), mouseX, mouseY);
            } else {
                graphics.renderTooltip(font, name, mouseX, mouseY);
            }
        }
    }

    /** The size class of the body docked in this frame, by name: "Drone"; the bare id for one no pack has any more. */
    private static Component dockedSize(BodyData docked, LocalPlayer player) {
        BodyView inner = Bodies.preview(docked, player.registryAccess());
        ResourceKey<SizeClass> key = inner.stats().size();
        SizeClass size = inner.sizes().apply(key);
        return size == null ? Component.literal(key.location().getPath()) : size.displayName(key.location());
    }

    /** A worn section's or module's own colour; otherwise by kind. A held Blueprint's wanted sockets keep theirs and pulse instead. */
    private static int markerColour(BodyView view, BoneProbe.Point point) {
        if (point.kind() == BoneProbe.Kind.SOCKET) {
            var section = view.data().sections().getOrDefault(point.socket(), net.minecraft.world.item.ItemStack.EMPTY);
            float condition = section.isEmpty() ? 1f : Wear.condition(section);
            return condition < 1f ? Wear.tint(condition) : MARKER_SOCKET;
        }
        if (point.mount() != null) {
            float condition = Wear.condition(view.data().modules().getOrDefault(point.mount(), net.minecraft.world.item.ItemStack.EMPTY));
            if (condition < 1f) {
                return Wear.tint(condition);
            }
        }
        return MARKER_MOUNT;
    }

    /** Selects a marker's socket or mount and eases the view to it. */
    private void choose(LocalPlayer player, BoneProbe.Point point) {
        panel.select(point.socket(), point.mount());
        // Undo the draw: scale, the shift to the view's centre, then the turn, leaving the point in the body's own space.
        Vector3f local = new Vector3f((point.at().x() - (viewLeft + viewRight) / 2f) / drawnScale,
                (point.at().y() - (viewTop + viewBottom) / 2f) / drawnScale, -(point.at().z() - Z_BASE) / drawnScale)
                .sub(drawnShift);
        drawnPose.transformInverse(local);
        camera.focusOn(local.x(), local.y() - player.getBbHeight() / 2f, local.z());
    }

    /** Pixels per block at the current zoom, so the body fills the view at zoom 1 whatever its size. */
    private float pixelsPerBlock(LocalPlayer player) {
        float radius = Math.max(0.1f, BodyBounds.radius(Bodies.view(player)) * player.getScale());
        return Math.min(viewRight - viewLeft, viewBottom - viewTop) * FIT / radius * camera.zoom();
    }

    /** Draws the body facing the camera, with the camera's angles and focus, clipped to the view. */
    private void renderBody(GuiGraphics graphics, LocalPlayer player) {
        drawnScale = pixelsPerBlock(player);
        BodyStage.Drawn drawn = BodyStage.draw(graphics, player, camera, viewLeft, viewTop, viewRight, viewBottom, drawnScale);
        drawnPose.set(drawn.pose());
        drawnShift.set(drawn.shift());
    }

    private boolean overView(double mouseX, double mouseY) {
        return mouseX >= viewLeft && mouseX < viewRight && mouseY >= viewTop && mouseY < viewBottom;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && overView(mouseX, mouseY)) {
            dragging = true;
            moved = false;
            return true;
        }
        LocalPlayer player = minecraft.player;
        return button == 0 && player != null && panel.mouseClicked(player, mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        LocalPlayer player = minecraft.player;
        if (dragging && !moved && player != null) {
            var picked = AssemblyMarkers.pick(markers, mouseX, mouseY, PICK_RADIUS);
            if (picked.isPresent()) {
                choose(player, picked.get());
            } else {
                panel.clearSelection();
                camera.focusCentre();
            }
        }
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            camera.drag(dragX, dragY);
            moved |= Math.abs(dragX) + Math.abs(dragY) > 0.5;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overView(mouseX, mouseY)) {
            camera.scroll(scrollY);
            return true;
        }
        LocalPlayer player = minecraft.player;
        return player != null && mouseX < viewLeft && panel.mouseScrolled(player, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(new ReplicatorScreen(ReplicatorScreen.Start.BODY));
    }
}
