package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.api.hull.MarkingGroup;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingChoice;
import com.voidreclaimer.hull.MarkingItem;
import com.voidreclaimer.network.MarkingPayload;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The marking wheel, on the shape wheel's key (the owner's answer n1225d-marks-pick, 2026-12-25): hold it with a Marking or a Stencil in hand. The inner ring is the
 * kinds of marking, and pointing at one lays its markings out in the outer ring; point at one there and release (or click) to have the next ones go on as
 * it. Moving on out from a kind, and round the outer ring, keeps that kind. Doesn't pause the game.
 */
public final class MarkingWheelScreen extends Screen {
    /** The outer ring; with the cells it fits the smallest window the game gives, 240 high. */
    static final int RADIUS = 102;
    static final int INNER = 38;
    static final int CELL = 24;
    /** The outer ring's cells when it has more than {@link #FEW}: as wide as the 26 letters leave room for. */
    static final int SMALL_CELL = 17;
    static final int FEW = 12;
    static final int INNER_CELL = 22;
    /** Nothing is pointed at within this of the middle. */
    static final int DEAD_ZONE = 14;
    /** Out to here the mouse is on the inner ring, past it on the outer one. */
    static final int SPLIT = 60;
    /** The most the outer ring lays out at once; a kind with more (a datapack's) goes on over a page, turned with the mouse wheel. */
    static final int MOST = 32;

    /** The world's markings by kind; a kind with none is left out. */
    private final Map<MarkingGroup, List<Marking>> markings = byKind();
    private final List<MarkingGroup> kinds = List.copyOf(markings.keySet());
    private int page;

    /** Whether letting go of the key picks and closes; the look at it with no key held ({@code /vrphoto screen marking_wheel}) stays open. */
    private final boolean untilRelease;
    private MarkingGroup open = kinds.contains(MarkingChoice.client().group()) || kinds.isEmpty() ? MarkingChoice.client().group() : kinds.get(0);
    /** The marking pointed at, by its place in {@link #open}; -1 for none. */
    private int hovered = -1;

    public MarkingWheelScreen(boolean untilRelease) {
        super(Component.translatable("screen.void_reclaimer.marking_wheel"));
        this.untilRelease = untilRelease;
    }

    /** Open on {@code group}, for a look at it. */
    public MarkingWheelScreen(MarkingGroup group) {
        this(false);
        open = group;
    }

    /** The kind whose markings are laid out once the mouse is {@code dx}, {@code dy} from the middle, {@code open} until then. */
    static MarkingGroup open(List<MarkingGroup> kinds, MarkingGroup open, double dx, double dy) {
        double far = Math.hypot(dx, dy);
        return far <= DEAD_ZONE || far > SPLIT || kinds.isEmpty() ? open : kinds.get(place(dx, dy, kinds.size()));
    }

    /** How many pages {@code count} markings take. */
    static int pages(int count) {
        return Math.max(1, (count + MOST - 1) / MOST);
    }

    private static Map<MarkingGroup, List<Marking>> byKind() {
        Map<MarkingGroup, List<Marking>> kinds = new EnumMap<>(MarkingGroup.class);
        if (Minecraft.getInstance().level != null) {
            Marking.all(Minecraft.getInstance().level.registryAccess()).forEach(each -> kinds.computeIfAbsent(each.group(), kind -> new ArrayList<>()).add(each));
        }
        return kinds;
    }

    /** The markings laid out in the outer ring: the page of the open kind. */
    private List<Marking> shown() {
        List<Marking> all = markings.getOrDefault(open, List.of());
        return all.subList(Math.min(page * MOST, all.size()), Math.min((page + 1) * MOST, all.size()));
    }

    /** The one of {@code count} markings that the mouse points at, by its way from the middle; -1 within the inner ring, but for a kind of one marking. */
    static int pointed(int count, double dx, double dy) {
        double far = Math.hypot(dx, dy);
        return count > 0 && far > SPLIT || count == 1 && far > DEAD_ZONE ? place(dx, dy, count) : -1;
    }

    /** The one of {@code places}, clockwise from the top, toward {@code dx}, {@code dy}. */
    private static int place(double dx, double dy, int places) {
        double each = Math.PI * 2 / places;
        return Math.floorMod((int) Math.floor((Math.atan2(dy, dx) + Math.PI / 2 + each / 2) / each), places);
    }

    static int cell(int count) {
        return count > FEW ? SMALL_CELL : CELL;
    }

    static int x(int place, int places, int radius) {
        return (int) Math.round(Math.cos(-Math.PI / 2 + place * Math.PI * 2 / places) * radius);
    }

    static int y(int place, int places, int radius) {
        return (int) Math.round(Math.sin(-Math.PI / 2 + place * Math.PI * 2 / places) * radius);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.MARKING_WHEEL_SCREEN_TICK, started);
    }

    private void tickTimed() {
        if (!untilRelease) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !MarkingItem.held(mc.player)) {
            onClose();
            return;
        }
        InputConstants.Key key = ModKeyMappings.SHAPE_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM && !InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
            choose();
            onClose();
        }
    }

    /** The marking pointed at becomes the next one, here and on the server. */
    private void choose() {
        if (hovered >= 0 && hovered < shown().size()) {
            Marking marking = shown().get(hovered);
            MarkingChoice.setClient(marking);
            PacketDistributor.sendToServer(new MarkingPayload(marking.id()));
        }
    }

    /** Turns to the next page of a kind that has more than one, or back. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        page = Math.floorMod(page - (int) Math.signum(scrollY), pages(markings.getOrDefault(open, List.of()).size()));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        choose();
        onClose();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.MARKING_WHEEL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int cy = height / 2;
        MarkingGroup now = open(kinds, open, mouseX - cx, mouseY - cy);
        page = now == open ? page : 0;
        open = now;
        List<Marking> shown = shown();
        hovered = pointed(shown.size(), mouseX - cx, mouseY - cy);
        Marking chosen = MarkingChoice.client();
        for (int i = 0; i < kinds.size(); i++) {
            MarkingGroup kind = kinds.get(i);
            cell(graphics, markings.get(kind).get(0), cx + x(i, kinds.size(), INNER), cy + y(i, kinds.size(), INNER), INNER_CELL, kind == chosen.group(), kind == open);
        }
        for (int i = 0; i < shown.size(); i++) {
            cell(graphics, shown.get(i), cx + x(i, shown.size(), RADIUS), cy + y(i, shown.size(), RADIUS), cell(shown.size()), shown.get(i).equals(chosen), i == hovered);
        }
        int pages = pages(markings.getOrDefault(open, List.of()).size());
        if (pages > 1) {
            Component which = Component.translatable("screen.void_reclaimer.marking_wheel.page", page + 1, pages);
            Kit.label(graphics, font, which, cx - font.width(which) / 2, cy - font.lineHeight / 2, Kit.TEXT);
        }
        // Between the rings: the kind over the middle, the marking pointed at, or the one picked, under it.
        Component kind = Component.translatable(open.nameKey());
        Kit.label(graphics, font, kind, cx - font.width(kind) / 2, cy - INNER - INNER_CELL / 2 - 6 - font.lineHeight, Kit.TEXT);
        Component name = hovered >= 0 ? shown.get(hovered).title() : chosen.title();
        Kit.label(graphics, font, name, cx - font.width(name) / 2, cy + INNER + INNER_CELL / 2 + 8, hovered >= 0 ? Kit.ACCENT : Kit.TEXT);
    }

    private static void cell(GuiGraphics graphics, Marking marking, int x, int y, int cell, boolean active, boolean hovered) {
        int left = x - cell / 2;
        int top = y - cell / 2;
        Kit.thin(graphics, left, top, left + cell, top + cell, ModuleWheelScreen.cellLook(active, hovered), ClientConfig.SCREEN_OPACITY.get());
        // The textures are 16 across: at one, or in a small cell a little under it.
        int size = cell == SMALL_CELL ? 13 : 16;
        int tint = marking.dyed() ? marking.plain().getTextureDiffuseColor() : 0xFFFFFF;
        graphics.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1);
        graphics.blit(marking.texture(1).withPath(path -> "textures/" + path + ".png"), left + (cell - size) / 2, top + (cell - size) / 2, size, size, 0, 0, 16, 16, 16, 16);
        graphics.setColor(1, 1, 1, 1);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible; no blur or dimming.
    }
}
