package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * {@code dust_meter} still hides it alone ({@link HiddenLayers}), and {@code bottom_left} hides it with the cluster. It dims after a while
 * without any change ({@link DustMeterFade}). The body's inventory draws the same rows ({@link #drawRows}); the cluster leaves the meter out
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
    /** The bars' empty tracks, as the inventory screen draws them; the HUD's at the background opacity. */
    public static final int TRACK = 0x90202028;

    private static final Map<ResourceLocation, Integer> SHOWN = new HashMap<>();

    static {
        com.voidreclaimer.client.ClientResets.register("dust meter amounts", SHOWN::size, () -> {
            SHOWN.clear();
            lastChange = 0;
        });
    }

    private static long lastChange;
    /** The kinds in order, sorted once a tick rather than for each row of each frame. */
    private static final PerTick<List<DustKinds.Entry>> KINDS = new PerTick<>();
    /** Whether the body is in a cloud, sampled once a tick. */
    private static final PerTick<Boolean> IN_CLOUD = new PerTick<>();

    private DustMeterLayer() {}

    /** The dust kinds, one row each, in display order. */
    private static List<DustKinds.Entry> kinds(Player player) {
        return KINDS.get(player.registryAccess(), () -> DustKinds.all(player.registryAccess()));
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

    /** The meter's width with bars {@code barWidth} wide and amounts {@code amountWidth} px wide at most, without the names. */
    static int width(int barWidth, int amountWidth) {
        return DustIcons.SIZE + ICON_GAP + barWidth + AMOUNT_GAP + amountWidth;
    }

    /**
     * The meter as a piece of the body's cluster, at most {@code room} px wide where its bars can narrow that far, or null when it doesn't
     * show: off deep space with no dust, or with the body's inventory open (it draws the same rows itself). Made once a tick
     * ({@link BodyClusterLayer}), when the fade is worked out too.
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
        long now = player.level().getGameTime();
        boolean changed = false;
        int amountWidth = 0;
        int namedWidth = 0;
        for (DustKinds.Entry entry : kinds) {
            float amount = dust.get(entry.id());
            int shown = DustMeterAmount.step(amount);
            Integer before = SHOWN.put(entry.id(), shown);
            changed |= before != null && before != shown;
            int number = font.width(DustMeterAmount.text(amount));
            amountWidth = Math.max(amountWidth, number);
            namedWidth = Math.max(namedWidth, number + NAME_GAP + font.width(entry.kind().displayName(entry.id())));
        }
        if (changed || lastChange == 0 || lastChange > now) {
            lastChange = now;
        }
        boolean inCloud = IN_CLOUD.get(player, () -> {
            DustField field = DustField.of(player.level());
            return field != null && field.sample(player.getBoundingBox().getCenter()).inCloud();
        });
        float alpha = DustMeterFade.alpha(now - lastChange, inCloud || mc.screen != null);
        int bar = barWidth(room, amountWidth);
        int width = width(bar, amountWidth);
        int withNames = width - amountWidth + namedWidth;
        boolean names = mc.screen != null && withNames <= room;
        return new HudPiece(names ? withNames : width, height(kinds.size()),
                (graphics, x, y, slotRoom) -> drawRows(graphics, mc, player, x, y, alpha, names, TRACK, bar));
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
            graphics.fill(barX, y + 2, barX + barWidth, y + 6, ((int) (alpha * (track >>> 24)) << 24) | track & 0xFFFFFF);
            int filled = Mth.clamp(Math.round(amount / capacity * barWidth), 0, barWidth);
            if (filled > 0) {
                graphics.fill(barX, y + 2, barX + filled, y + 6, color);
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
