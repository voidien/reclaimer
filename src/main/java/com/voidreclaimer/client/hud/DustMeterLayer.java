package com.voidreclaimer.client.hud;

import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Dust meter in the top-left corner: for each dust kind its icon, a bar and the amount. The names appear beside the bars while a
 * screen is open. It dims after a while without any change (see {@link DustMeterFade}).
 */
public final class DustMeterLayer {
    private static final int X = 4;
    private static final int Y = 4;
    private static final int ROW = 11;
    private static final int BAR_WIDTH = 50;
    /** Between the icon and the bar, and between the bar and the amount. */
    private static final int ICON_GAP = 3;
    private static final int AMOUNT_GAP = 4;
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
    /** Where the meter ends on the right, measured once a tick. */
    private static final PerTick<Integer> RIGHT = new PerTick<>();

    private DustMeterLayer() {}

    /** The dust kinds, one row each, in display order. */
    private static List<DustKinds.Entry> kinds(Player player) {
        return KINDS.get(player.registryAccess(), () -> DustKinds.all(player.registryAccess()));
    }

    /** Whether the meter shows for {@code player}: in deep space, or anywhere while they carry dust. */
    static boolean shown(Player player) {
        return ModDimensions.isDeepSpace(player.level()) || !player.getData(ModAttachments.DUST).equals(DustData.EMPTY);
    }

    /** Where the meter ends at the top left, one row per dust kind, or 0 when it isn't shown; the pinned objective goes under it. */
    static int bottom(Player player) {
        return shown(player) ? bottom(kinds(player).size()) : 0;
    }

    /** The meter's rows: one for each dust kind, a datapack's included. */
    static int rows(Player player) {
        return kinds(player).size();
    }

    /** Where the meter ends with {@code kinds} rows. */
    static int bottom(int kinds) {
        return Y + kinds * ROW;
    }

    /** Where the meter ends on the right this frame, past its longest amount, or 0 when it isn't shown; the top centre keeps clear of it. */
    static int right(Font font, Player player) {
        return RIGHT.get(player, () -> {
            if (!shown(player)) {
                return 0;
            }
            DustData dust = player.getData(ModAttachments.DUST);
            int widest = 0;
            for (DustKinds.Entry entry : kinds(player)) {
                widest = Math.max(widest, font.width(Integer.toString(Mth.floor(dust.get(entry.id())))));
            }
            return right(widest);
        });
    }

    /** Where the meter ends on the right with amounts {@code amountWidth} px wide at most. */
    static int right(int amountWidth) {
        return X + DustIcons.SIZE + ICON_GAP + BAR_WIDTH + AMOUNT_GAP + amountWidth;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        // The inventory screen draws the same rows itself.
        if (mc.screen instanceof com.voidreclaimer.client.screen.BodyInventoryScreen) {
            return;
        }
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        DustData dust = player.getData(ModAttachments.DUST);
        if (!shown(player)) {
            return;
        }
        long now = player.level().getGameTime();
        boolean changed = false;
        for (DustKinds.Entry entry : kinds(player)) {
            int shown = Mth.floor(dust.get(entry.id()));
            Integer before = SHOWN.put(entry.id(), shown);
            changed |= before != null && before != shown;
        }
        if (changed || lastChange == 0 || lastChange > now) {
            lastChange = now;
        }
        boolean inCloud = IN_CLOUD.get(player, () -> {
            DustField field = DustField.of(player.level());
            return field != null && field.sample(player.getBoundingBox().getCenter()).inCloud();
        });
        float alpha = DustMeterFade.alpha(now - lastChange, inCloud || mc.screen != null);
        drawRows(graphics, mc, player, X, Y, alpha, mc.screen != null, HudBackground.of(TRACK));
        HudKeepOut.claim("dust_meter", graphics, 0, 0, right(mc.font, player), bottom(player));
    }

    /**
     * The dust rows (icon, bar, amount and optionally the name) with the first row at {@code x, y}, the bars' empty tracks in {@code track}
     * (its alpha times {@code alpha}); the HUD meter and the inventory screen share it.
     */
    public static void drawRows(GuiGraphics graphics, Minecraft mc, Player player, int x, int y, float alpha, boolean names, int track) {
        DustData dust = player.getData(ModAttachments.DUST);
        int alphaBits = Math.round(alpha * 255) << 24;
        float capacity = DustData.capacity(player);
        for (DustKinds.Entry entry : kinds(player)) {
            float amount = dust.get(entry.id());
            int color = alphaBits | (entry.kind().color() & 0xFFFFFF);
            DustIcons.draw(graphics, player.registryAccess(), entry.id(), x, y, alpha);
            int barX = x + DustIcons.SIZE + ICON_GAP;
            graphics.fill(barX, y + 2, barX + BAR_WIDTH, y + 6, ((int) (alpha * (track >>> 24)) << 24) | track & 0xFFFFFF);
            int filled = Mth.clamp(Math.round(amount / capacity * BAR_WIDTH), 0, BAR_WIDTH);
            if (filled > 0) {
                graphics.fill(barX, y + 2, barX + filled, y + 6, color);
            }
            int textX = barX + BAR_WIDTH + AMOUNT_GAP;
            String number = Integer.toString(Mth.floor(amount));
            graphics.drawString(mc.font, number, textX, y, alphaBits | 0xDDDDDD);
            if (names) {
                graphics.drawString(mc.font, entry.kind().displayName(entry.id()), textX + mc.font.width(number) + 5, y, alphaBits | 0x99AABB);
            }
            y += ROW;
        }
    }
}
