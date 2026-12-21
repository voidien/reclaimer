package com.voidreclaimer.client.hud;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.hint.Hint;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.hint.Hints;
import com.voidreclaimer.network.HintPayload;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * The hint card (docs/design/ui.md, "Hints"): a kit card centred above the hotbar, or right of the crosshair where centred it would
 * reach it ({@link HintCardLayout#place}), with the hint's title and text, which names the bound keys. The server says when to show it and when the player has done what it teaches; it goes by itself after the hint's seconds times
 * the player's Notification Time. One at a time: a new hint replaces the card on show. It keeps over the hotbar while the stacks beside it
 * reach its height, as at a Helm ({@link HintCardLayout#width}), and over a long action bar line wrapped onto rows that would meet it
 * ({@link ActionBarClearance#drawn}). A card whose time runs out before its {@code until} is met folds into one line under the pinned
 * objective ({@link #foldedLine}, {@link HintFolds}) until the server says it is met.
 */
public final class HintCardLayer {
    public static final ResourceLocation ID = com.voidreclaimer.VoidReclaimer.id("hint");
    private static final int TEXT = 0xFFF4F6F7;

    @Nullable
    private static ResourceLocation showing;
    /** The connection it came on: a card from another world never shows in this one. */
    @Nullable
    private static ClientPacketListener connection;
    private static long shownAt;
    /** The hints folded under the pinned objective, and the connection they came on (sat-card-fold, 2026-12-20). */
    private static final HintFolds FOLDS = new HintFolds();
    @Nullable
    private static ClientPacketListener foldsConnection;
    /** The last frame the card was looked at, and how long it has waited behind the docking readout: that time doesn't count. */
    private static long lastFrameAt;
    private static long heldMs;
    private static List<FormattedCharSequence> title = List.of();
    private static List<FormattedCharSequence> text = List.of();
    /** The card width the lines were split for, or -1 to split them again. */
    private static int splitFor = -1;
    /** Where the card goes, worked out once for a hint, a GUI size and whether the stacks beside the hotbar reach it. */
    @Nullable
    private static HintCardLayout.Place place;
    private static long placedFor = Long.MIN_VALUE;
    /** The action bar line the card was placed clear of. */
    @Nullable
    private static HintCardLayout.Line placedBy;

    static {
        // i102, 2026-11-12: leaving a world ends the card. The connection check in render already kept it out of the next world, but
        // until the next hint the card held the old connection, and with it the old level.
        com.voidreclaimer.client.ClientResets.register("hint card", () -> (showing == null && connection == null ? 0 : 1) + FOLDS.size(), () -> {
            showing = null;
            connection = null;
            FOLDS.clear();
            foldsConnection = null;
            title = List.of();
            text = List.of();
            splitFor = -1;
            place = null;
            placedFor = Long.MIN_VALUE;
            placedBy = null;
        });
    }

    private HintCardLayer() {}

    /** Installed as {@link HintPayload#clientHandler}. */
    public static void onHint(HintPayload payload) {
        if (payload.show()) {
            // A card still up here whose time the server counted out first (a Notification Time over 1) folds as the server folded it.
            foldIfItFolds(Minecraft.getInstance());
            FOLDS.drop(payload.id());
            showing = payload.id();
            connection = Minecraft.getInstance().getConnection();
            shownAt = Util.getMillis();
            lastFrameAt = shownAt;
            heldMs = 0;
            splitFor = -1;
            place = null;
            placedFor = Long.MIN_VALUE;
        } else {
            FOLDS.drop(payload.id());
            if (payload.id().equals(showing)) {
                showing = null;
                connection = null;
            }
        }
    }

    /** The card on show goes into the folds when its hint folds ({@link Hints#folds}): the server then says when it is done. */
    private static void foldIfItFolds(Minecraft mc) {
        Hint hint = shownHint(mc);
        if (hint != null && Hints.folds(hint)) {
            if (foldsConnection != connection) {
                FOLDS.clear();
                foldsConnection = connection;
            }
            FOLDS.fold(showing);
        }
    }

    @Nullable
    private static Hint shownHint(Minecraft mc) {
        return showing == null || mc.level == null || mc.getConnection() != connection ? null
                : mc.level.registryAccess().registry(VoidReclaimerRegistries.HINT).map(hints -> hints.get(showing)).orElse(null);
    }

    /**
     * The folded hint's line for the pinned objective to draw under itself, its title, or null for none: none folded, the HUD mode
     * leaves hints out, or they came on another connection.
     */
    @Nullable
    public static Component foldedLine() {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation id = FOLDS.newest();
        if (id == null || mc.level == null || mc.getConnection() != foldsConnection || HiddenLayers.hides(ID)) {
            return null;
        }
        Hint hint = mc.level.registryAccess().registry(VoidReclaimerRegistries.HINT).map(hints -> hints.get(id)).orElse(null);
        return hint == null ? null : hint.title(id);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (showing == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Hint hint = shownHint(mc);
        long now = Util.getMillis();
        long frameMs = now - lastFrameAt;
        lastFrameAt = now;
        if (hint == null || !HintCardLayout.up(now - shownAt, heldMs, hint.seconds(), mc.options.notificationDisplayTime().get())) {
            // Its time is up: one whose until is still to meet folds into a line under the pinned objective (the owner's answer of
            // 2026-12-20: "What one satellite needs" stood over the view until the first launch).
            foldIfItFolds(mc);
            showing = null;
            connection = null;
            return;
        }
        if (mc.options.hideGui || mc.screen instanceof ChatScreen) {
            return;
        }
        Font font = mc.font;
        ResourceLocation id = showing;
        int besideTop = besideTop(mc, graphics.guiHeight());
        long key = ((long) graphics.guiWidth() << 32) | ((long) graphics.guiHeight() << 1) | (besideTop < graphics.guiHeight() - HintCardLayout.ABOVE ? 1 : 0);
        // The action bar line drawn earlier this frame: while one shows that would meet the card, the card stands over it.
        HintCardLayout.Line bar = ActionBarClearance.drawn();
        if (place == null || key != placedFor || !java.util.Objects.equals(bar, placedBy)) {
            place = HintCardLayout.place(graphics.guiWidth(), graphics.guiHeight(), besideTop, bar,
                    w -> HintCardLayout.height(font.split(hint.title(id), HintCardLayout.textWidth(w)).size(),
                            font.split(hint.text(id), HintCardLayout.textWidth(w)).size()));
            placedFor = key;
            placedBy = bar;
        }
        int width = place.width();
        if (width != splitFor) {
            int textWidth = HintCardLayout.textWidth(width);
            title = font.split(hint.title(showing), textWidth);
            text = font.split(hint.text(showing), textWidth);
            splitFor = width;
        }
        int height = HintCardLayout.height(title.size(), text.size());
        int y = place.bottom() - height;
        if (HintCardLayout.waits(graphics.guiHeight(), y, DockingLayer.shows(mc))) {
            // The docking readout matters more on the way in, and the action bar line says what just happened: the card waits behind
            // them, its time held, and shows once it has room.
            heldMs += frameMs;
            return;
        }
        int x = place.x();
        Kit.card(graphics, x, y, width, height);
        int lineY = y + HintCardLayout.TOP;
        for (FormattedCharSequence line : title) {
            graphics.drawString(font, line, x + HintCardLayout.TEXT_X, lineY, Kit.CYAN, false);
            lineY += HintCardLayout.LINE;
        }
        lineY += 2;
        for (FormattedCharSequence line : text) {
            graphics.drawString(font, line, x + HintCardLayout.TEXT_X, lineY, TEXT, false);
            lineY += HintCardLayout.LINE;
        }
    }

    /**
     * The highest top of what stands beside the hotbar: the stack right of it, drawn just before the card this frame, and at a Helm the
     * attitude box left of it with its rows.
     */
    private static int besideTop(Minecraft mc, int guiHeight) {
        int top = RightOfHotbarLayer.top();
        if (mc.player != null && com.voidreclaimer.client.input.ClientPilotController.isPiloting(mc.player)) {
            top = Math.min(top, HudSlots.attitudeTop(guiHeight, com.voidreclaimer.client.input.ClientPilotController.readout().onShip()));
        }
        return top;
    }
}
