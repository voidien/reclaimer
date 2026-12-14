package com.voidreclaimer.client.screen;

import com.voidreclaimer.network.StationSharePayload;
import com.voidreclaimer.network.StationSharesPayload;
import com.voidreclaimer.station.PagedChestMenu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The "Shared with" panel left of a Station Core's or Station Anchor's screen (station-mark sharing, the owner's answers of 2026-12-14):
 * every other player online, a tick box each, ticked for those the station's HUD marker is shared with; then any player on the list who
 * is offline, ticked and greyed. A click ticks or unticks through {@link StationSharePayload}, and the box follows once the server says
 * so. Shown only to a player who may edit the list, its builder or an operator ({@link PagedChestMenu#shares}).
 */
public final class SharePanel {
    public static final int WIDTH = 104;
    /** From the panel's right edge to the screen's main panel: room for both frames. */
    static final int GAP = 4;
    static final int TEXT_X = 6;
    static final int TITLE_Y = 5;
    /** The hint's lines, under the title: at most this many. */
    static final int HINT_LINES = 3;
    static final int HINT_Y = TITLE_Y + 11;
    /** The first row, under the hint's last line. */
    static final int ROWS_TOP = HINT_Y + HINT_LINES * 9 + 3;
    static final int ROW = 12;
    static final int BOX = 8;
    static final String KEY = "screen.void_reclaimer.station_share.";

    /** One row: a player, whether they are on the list, and whether they are offline (on the list, then). */
    public record Row(UUID id, String name, boolean ticked, boolean offline) {}

    private final PagedChestMenu menu;
    private int offset;

    public SharePanel(PagedChestMenu menu) {
        this.menu = menu;
    }

    /** Whether it shows: only to a player who may edit the list. */
    public boolean shown() {
        return menu.shares().mayEdit();
    }

    /**
     * The rows, pure: the players online but {@code self} and the builder, by name, ticked when on the list; then the players on the list
     * who are offline, in the order they were added.
     */
    public static List<Row> rows(List<StationSharesPayload.Named> online, UUID self, Optional<UUID> builder, List<StationSharesPayload.Named> shared) {
        Set<UUID> on = new HashSet<>();
        shared.forEach(named -> on.add(named.id()));
        Set<UUID> here = new HashSet<>();
        List<Row> rows = new ArrayList<>();
        online.stream().sorted(Comparator.comparing(named -> named.name().toLowerCase(java.util.Locale.ROOT))).forEach(named -> {
            if (here.add(named.id()) && !named.id().equals(self) && !builder.equals(Optional.of(named.id()))) {
                rows.add(new Row(named.id(), named.name(), on.contains(named.id()), false));
            }
        });
        for (StationSharesPayload.Named named : shared) {
            if (!here.contains(named.id())) {
                rows.add(new Row(named.id(), named.name(), true, true));
            }
        }
        return rows;
    }

    private List<Row> rows(Minecraft minecraft) {
        List<StationSharesPayload.Named> online = new ArrayList<>();
        if (minecraft.getConnection() != null) {
            minecraft.getConnection().getOnlinePlayers()
                    .forEach(info -> online.add(new StationSharesPayload.Named(info.getProfile().getId(), info.getProfile().getName())));
        }
        UUID self = minecraft.player == null ? new UUID(0, 0) : minecraft.player.getUUID();
        StationSharesPayload shares = menu.shares();
        return rows(online, self, shares.builder(), shares.shared());
    }

    /** The panel's left edge, for a screen whose main panel starts at {@code leftPos} with a frame of {@code margin}. */
    public static int left(int leftPos, int margin) {
        return leftPos - 2 * margin - GAP - WIDTH;
    }

    /** How many rows fit in a panel {@code height} tall. */
    static int visible(int height) {
        return Math.max(1, (height - ROWS_TOP - 4) / ROW);
    }

    /** The area its frame covers, for a recipe viewer to keep clear of. */
    public Rect2i area(int leftPos, int topPos, int height, int margin) {
        return Kit.area(left(leftPos, margin), topPos, WIDTH, height, margin);
    }

    public void render(GuiGraphics graphics, Font font, int leftPos, int topPos, int height, int margin, int mouseX, int mouseY) {
        int x = left(leftPos, margin);
        Kit.panel(graphics, x, topPos, WIDTH, height, margin);
        graphics.drawString(font, Component.translatable(KEY + "title"), x + TEXT_X, topPos + TITLE_Y, Kit.ACCENT, false);
        List<net.minecraft.util.FormattedCharSequence> hint = font.split(Component.translatable(KEY + "hint"), WIDTH - 2 * TEXT_X);
        for (int line = 0; line < Math.min(HINT_LINES, hint.size()); line++) {
            graphics.drawString(font, hint.get(line), x + TEXT_X, topPos + HINT_Y + line * 9, Kit.DIM, false);
        }
        List<Row> rows = rows(Minecraft.getInstance());
        int visible = visible(height);
        ScrollBar bar = new ScrollBar(topPos + ROWS_TOP, visible * ROW, visible, rows.size());
        offset = Math.max(0, Math.min(offset, bar.furthest()));
        if (rows.isEmpty()) {
            for (var line : font.split(Component.translatable(KEY + "none"), WIDTH - 2 * TEXT_X)) {
                graphics.drawString(font, line, x + TEXT_X, topPos + ROWS_TOP + 2, Kit.DIM, false);
                break;
            }
            return;
        }
        int nameRoom = WIDTH - 2 * TEXT_X - BOX - 4 - (bar.needed() ? Kit.SCROLL_BAR + 2 : 0);
        for (int i = 0; i < visible && offset + i < rows.size(); i++) {
            Row row = rows.get(offset + i);
            int rowY = topPos + ROWS_TOP + i * ROW;
            boolean over = mouseX >= x + TEXT_X - 2 && mouseX < x + WIDTH - TEXT_X && mouseY >= rowY && mouseY < rowY + ROW;
            if (over) {
                graphics.fill(x + TEXT_X - 2, rowY, x + WIDTH - TEXT_X + 2 - (bar.needed() ? Kit.SCROLL_BAR + 2 : 0), rowY + ROW, Kit.ROW);
            }
            int boxX = x + TEXT_X;
            int boxY = rowY + (ROW - BOX) / 2;
            graphics.fill(boxX, boxY, boxX + BOX, boxY + BOX, Kit.RIM);
            graphics.fill(boxX + 1, boxY + 1, boxX + BOX - 1, boxY + BOX - 1, Kit.OUTLINE);
            if (row.ticked()) {
                graphics.fill(boxX + 2, boxY + 2, boxX + BOX - 2, boxY + BOX - 2, row.offline() ? Kit.CYAN_DIM : Kit.CYAN);
            }
            String name = row.offline() ? Component.translatable(KEY + "offline", row.name()).getString() : row.name();
            graphics.drawString(font, StationAnchorScreen.fit(font, name, nameRoom), boxX + BOX + 4, rowY + 2, row.offline() ? Kit.DIM : Kit.TEXT, false);
        }
        Kit.scrollBar(graphics, x + WIDTH - TEXT_X - Kit.SCROLL_BAR + 2, bar, offset, false);
    }

    /** A click on a row ticks or unticks that player. Returns whether it was on a row. */
    public boolean click(double mouseX, double mouseY, int leftPos, int topPos, int height, int margin) {
        int x = left(leftPos, margin);
        if (mouseX < x + TEXT_X - 2 || mouseX >= x + WIDTH - TEXT_X || mouseY < topPos + ROWS_TOP) {
            return false;
        }
        int index = (int) ((mouseY - topPos - ROWS_TOP) / ROW);
        List<Row> rows = rows(Minecraft.getInstance());
        if (index >= visible(height) || offset + index >= rows.size()) {
            return false;
        }
        Row row = rows.get(offset + index);
        PacketDistributor.sendToServer(new StationSharePayload(menu.pos(), row.id(), !row.ticked()));
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
        return true;
    }

    /** The wheel over the panel scrolls its rows. Returns whether it was over the panel. */
    public boolean scroll(double mouseX, double mouseY, double amount, int leftPos, int topPos, int height, int margin) {
        int x = left(leftPos, margin);
        if (mouseX < x || mouseX >= x + WIDTH || mouseY < topPos || mouseY >= topPos + height) {
            return false;
        }
        offset = Math.max(0, offset - (int) Math.signum(amount));
        return true;
    }
}
