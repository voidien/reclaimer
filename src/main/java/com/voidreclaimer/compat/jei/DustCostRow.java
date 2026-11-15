package com.voidreclaimer.compat.jei;

import com.voidreclaimer.client.hud.DustIcons;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.function.IntUnaryOperator;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The dust costs across the top of a JEI recipe, shared by the Replicator's and the Fabricator's categories: each kind's own icon and its
 * number, {@link #STEP} apart, and over one of them the kind's name, how much the job needs and where that dust is found.
 */
final class DustCostRow {
    /** The numbers' text line; the icons sit a pixel higher. */
    static final int Y = 4;
    /** One cost: its icon, a gap, its number; then the gap to the next. */
    static final int STEP = 30;
    private static final int TEXT = 0xFF404040;

    private DustCostRow() {}

    /** The kinds the cost takes, in dust kind order, leaving out any of zero. */
    static List<ResourceLocation> kinds(RegistryAccess access, DustCost cost) {
        return DustKinds.ordered(access, cost.amounts().keySet()).stream().filter(kind -> cost.get(kind) > 0f).toList();
    }

    static void draw(GuiGraphics graphics, RegistryAccess access, Font font, DustCost cost) {
        draw(graphics, access, font, cost, 0, Y);
    }

    /** As above, from {@code left} on a text line at {@code top}: a second price goes under the first. */
    static void draw(GuiGraphics graphics, RegistryAccess access, Font font, DustCost cost, int left, int top) {
        int x = left;
        for (ResourceLocation kind : kinds(access, cost)) {
            DustIcons.draw(graphics, access, kind, x, top - 1, 1f);
            graphics.drawString(font, Integer.toString(Mth.ceil(cost.get(kind))), x + DustIcons.SIZE + 1, top, TEXT, false);
            x += STEP;
        }
    }

    /**
     * Which cost the mouse is on, or -1: only over an icon and its number, as in the Replicator, not the gap before the next cost.
     *
     * @param numberWidth the drawn width of the number of the cost at an index
     */
    static int costAt(double mouseX, double mouseY, int count, IntUnaryOperator numberWidth) {
        return costAt(mouseX, mouseY, count, numberWidth, Y);
    }

    /** As above, for a row whose text line is at {@code top}, with {@code mouseX} counted from the row's first icon. */
    static int costAt(double mouseX, double mouseY, int count, IntUnaryOperator numberWidth, int top) {
        if (mouseY < top - 2 || mouseY >= top + DustIcons.SIZE + 1 || mouseX < 0) {
            return -1;
        }
        int index = (int) (mouseX / STEP);
        if (index >= count || mouseX - index * STEP >= DustIcons.SIZE + 1 + numberWidth.applyAsInt(index)) {
            return -1;
        }
        return index;
    }

    /**
     * Over a cost: the kind's name and how much the job needs, then where that dust is found (the owner's answers of 2026-11-07). JEI is
     * for reading up, so it leaves out what you hold, which the screen shows where you make the thing.
     */
    static void tooltip(ITooltipBuilder tooltip, DustCost cost, double mouseX, double mouseY) {
        tooltip(tooltip, cost, mouseX, mouseY, Y);
    }

    /** As above, for a row whose text line is at {@code top}, with {@code mouseX} counted from the row's first icon. */
    static void tooltip(ITooltipBuilder tooltip, DustCost cost, double mouseX, double mouseY, int top) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        RegistryAccess access = player.registryAccess();
        List<ResourceLocation> kinds = kinds(access, cost);
        Font font = Minecraft.getInstance().font;
        int index = costAt(mouseX, mouseY, kinds.size(), i -> font.width(Integer.toString(Mth.ceil(cost.get(kinds.get(i))))), top);
        if (index < 0) {
            return;
        }
        ResourceLocation kind = kinds.get(index);
        Component name = DustKinds.name(access, kind);
        tooltip.add(Component.translatable("jei.void_reclaimer.cost_tooltip", name, Mth.ceil(cost.get(kind))));
        int oneIn = DustKinds.oneCloudIn(DustKinds.all(access), kind);
        tooltip.add((oneIn == 0 ? Component.translatable("jei.void_reclaimer.cost_found.none")
                : oneIn == 1 ? Component.translatable("jei.void_reclaimer.cost_found.most", name)
                : Component.translatable("jei.void_reclaimer.cost_found", name, oneIn)).withStyle(ChatFormatting.GRAY));
    }
}
