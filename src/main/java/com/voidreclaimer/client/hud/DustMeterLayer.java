package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The dust meter: for each dust kind its icon, a bar and the amount, and the names beside them while a screen is open and there is room.
 * Since the UI redo it is the top of the body's cluster at the bottom left ({@link BodyClusterLayer}; row n1202k-ui-hud-layout, where
 * Space Engineers keeps the suit's bars), not a layer of its own at the top left: its bars narrow to the room left of the hotbar. Its id
 * {@code dust_meter} still hides it alone ({@link HiddenLayers}), and {@code bottom_left} hides it with the cluster. Its bars, icons and
 * amounts stay solid (the owner's n1202k-ui-hud-opacity: only the plate under them is dimmed; until 2026-12-11 the meter faded to 35% after
 * 10 s without a change). The body's inventory draws the same rows ({@link #drawRows}); the cluster leaves the meter out
 * while it is open.
 */
public final class DustMeterLayer {
    /** Its id in {@code hud.hiddenLayers}; no layer of that name is registered since it joined the body's cluster. */
    public static final ResourceLocation ID = VoidReclaimer.id("dust_meter");
    /** A row: the icon and two pixels. */
    public static final int ROW = 11;
    /** The bar's width where there is room. */
    public static final int BAR_WIDTH = 50;
    /** The narrowest a bar gets, on the smallest GUI. */
    public static final int MIN_BAR = 12;
    /** Between the icon and the bar, and between the bar and the amount. */
    private static final int ICON_GAP = 3;
    private static final int AMOUNT_GAP = 4;
    /** Between the amount and the name. */
    private static final int NAME_GAP = 5;
    /**
     * The bar's box in its row: a {@link Kit#RIM} rim of 1 px from {@link #BAR_TOP} px down, round a 3 px bar (the UI audit: "bars 3 px with a
     * 1 px track rim so dark kinds such as Carbon show"; the bar was 4 px with no rim, and an empty or dark bar was lost on the plate).
     */
    static final int BAR_TOP = 1;
    static final int BAR_BOX = 5;
    /** The bars' empty tracks, as the inventory screen draws them; the HUD's at the background opacity. */
    public static final int TRACK = 0x90202028;

    /** The kinds in order, sorted once a tick rather than for each row of each frame. */
    private static final PerTick<List<DustKinds.Entry>> KINDS = new PerTick<>();

    private DustMeterLayer() {}

    /** The dust kinds, one row each, in display order: a kind no generated cloud has only while some is held ({@link DustKinds#shown}). */
    private static List<DustKinds.Entry> kinds(Player player) {
        return DustKinds.shown(KINDS.get(player.registryAccess(), () -> DustKinds.all(player.registryAccess())), player.getData(ModAttachments.DUST));
    }

    /** Whether the meter shows for {@code player}: in deep space, or anywhere while they carry dust. */
    static boolean shown(Player player) {
        return ModDimensions.isDeepSpace(player.level()) || !player.getData(ModAttachments.DUST).equals(DustData.EMPTY);
    }

    /** The meter's height with {@code kinds} rows. */
    static int height(int kinds) {
        return kinds * ROW;
    }

    /** The bar's width in {@code room} px with amounts {@code amountWidth} px wide at most: up to {@link #BAR_WIDTH}, never under {@link #MIN_BAR}. */
    static int barWidth(int room, int amountWidth) {
        return Mth.clamp(room - DustIcons.SIZE - ICON_GAP - AMOUNT_GAP - amountWidth, MIN_BAR, BAR_WIDTH);
    }

    /** How many of a bar's {@code inner} px (inside its rim) {@code share} of the capacity fills. */
    static int filled(float share, int inner) {
        return Mth.clamp(Math.round(share * inner), 0, inner);
    }

    /** The meter's width with bars {@code barWidth} wide and amounts {@code amountWidth} px wide at most, without the names. */
    static int width(int barWidth, int amountWidth) {
        return DustIcons.SIZE + ICON_GAP + barWidth + AMOUNT_GAP + amountWidth;
    }

    /**
     * The meter as a piece of the body's cluster, at most {@code room} px wide where its bars can narrow that far, or null when it doesn't
     * show: off deep space with no dust, or with the body's inventory open (it draws the same rows itself). Made once a tick
     * ({@link BodyClusterLayer}).
     */
    @Nullable
    static HudPiece piece(Minecraft mc, Player player, int room) {
        if (mc.screen instanceof com.voidreclaimer.client.screen.BodyInventoryScreen || !shown(player)) {
            return null;
        }
        List<DustKinds.Entry> kinds = kinds(player);
        if (kinds.isEmpty()) {
            return null;
        }
        Font font = mc.font;
        DustData dust = player.getData(ModAttachments.DUST);
        int amountWidth = 0;
        int namedWidth = 0;
        for (DustKinds.Entry entry : kinds) {
            float amount = dust.get(entry.id());
            int number = font.width(DustMeterAmount.text(amount));
            amountWidth = Math.max(amountWidth, number);
            namedWidth = Math.max(namedWidth, number + NAME_GAP + font.width(entry.kind().displayName(entry.id())));
        }
        int bar = barWidth(room, amountWidth);
        int width = width(bar, amountWidth);
        int withNames = width - amountWidth + namedWidth;
        boolean names = mc.screen != null && withNames <= room;
        return new HudPiece(names ? withNames : width, height(kinds.size()),
                (graphics, x, y, slotRoom) -> drawRows(graphics, mc, player, x, y, 1f, names, TRACK, bar));
    }

    /**
     * The bars' width for rows drawn with their names in {@code room} px: {@link #BAR_WIDTH}, narrowed so the longest amount and name still
     * end inside it (Comet Dust's name is longer than the cloud kinds'), never under {@link #MIN_BAR}.
     */
    public static int namedBarWidth(Font font, Player player, int room) {
        DustData dust = player.getData(ModAttachments.DUST);
        int named = 0;
        for (DustKinds.Entry entry : kinds(player)) {
            named = Math.max(named, font.width(DustMeterAmount.text(dust.get(entry.id()))) + NAME_GAP + font.width(entry.kind().displayName(entry.id())));
        }
        return barWidth(room, named);
    }

    /** {@link #drawRows(GuiGraphics, Minecraft, Player, int, int, float, boolean, int, int)} with bars {@link #BAR_WIDTH} wide. */
    public static void drawRows(GuiGraphics graphics, Minecraft mc, Player player, int x, int y, float alpha, boolean names, int track) {
        drawRows(graphics, mc, player, x, y, alpha, names, track, BAR_WIDTH);
    }

    /**
     * The dust rows (icon, bar, amount and optionally the name) with the first row at {@code x, y}, the bars {@code barWidth} wide and their
     * empty tracks in {@code track} (its alpha times {@code alpha}); the HUD meter and the inventory screen share it.
     */
    public static void drawRows(GuiGraphics graphics, Minecraft mc, Player player, int x, int y, float alpha, boolean names, int track, int barWidth) {
        DustData dust = player.getData(ModAttachments.DUST);
        int alphaBits = Math.round(alpha * 255) << 24;
        float capacity = DustData.capacity(player);
        for (DustKinds.Entry entry : kinds(player)) {
            float amount = dust.get(entry.id());
            int color = alphaBits | (entry.kind().color() & 0xFFFFFF);
            DustIcons.draw(graphics, player.registryAccess(), entry.id(), x, y, alpha);
            int barX = x + DustIcons.SIZE + ICON_GAP;
            graphics.renderOutline(barX, y + BAR_TOP, barWidth, BAR_BOX, alphaBits | Kit.RIM & 0xFFFFFF);
            int inner = barWidth - 2;
            graphics.fill(barX + 1, y + BAR_TOP + 1, barX + 1 + inner, y + BAR_TOP + BAR_BOX - 1,
                    ((int) (alpha * (track >>> 24)) << 24) | track & 0xFFFFFF);
            int filled = filled(amount / capacity, inner);
            if (filled > 0) {
                graphics.fill(barX + 1, y + BAR_TOP + 1, barX + 1 + filled, y + BAR_TOP + BAR_BOX - 1, color);
            }
            int textX = barX + barWidth + AMOUNT_GAP;
            String number = DustMeterAmount.text(amount);
            graphics.drawString(mc.font, number, textX, y, alphaBits | Kit.TEXT & 0xFFFFFF);
            if (names) {
                Component name = entry.kind().displayName(entry.id());
                graphics.drawString(mc.font, name, textX + mc.font.width(number) + NAME_GAP, y, alphaBits | Kit.DIM & 0xFFFFFF);
            }
            y += ROW;
        }
    }
}
