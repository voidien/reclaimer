package com.voidreclaimer.client.screen;

import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.Milestones;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.FormattedCharSequence;

/**
 * The toast for a reached milestone (docs/design/ui.md, step 1.2): its log title, what it brought, and the bound key that opens it, on
 * the kit's card. It goes once the player opens the Replicator after seeing it, or after {@link #DISPLAY_MS}.
 */
public final class MilestoneToast implements Toast {
    /** The token of a toast that brought no designs, only a log: while one waits, the Replicator key opens the Logs. */
    public static final Object LOG_ONLY = new Object();
    static final int WIDTH = 180;
    private static final int TEXT_X = 8;
    private static final int TEXT_WIDTH = WIDTH - TEXT_X - 6;
    private static final int LINE = 10;
    private static final int TOP = 6;
    private static final long DISPLAY_MS = 10_000L;
    /** The fewest milestones reached at once that share one toast (the owner's answer of 2026-11-12: from three). */
    static final int BATCH_FROM = 3;

    private final List<FormattedCharSequence> title;
    private final List<FormattedCharSequence> body;
    private final boolean logOnly;
    private final int height;
    /** Whether it has shown with the Replicator closed, so that opening the Replicator now does what the toast asks. */
    private boolean shownOutside;
    /** Once hidden it stays hidden: a toast that turns back to SHOW slides in again. */
    private boolean hidden;

    public MilestoneToast(ResourceKey<Milestone> milestone) {
        Minecraft mc = Minecraft.getInstance();
        int designs = designs(recipeMilestones(mc), milestone);
        Font font = mc.font;
        this.title = font.split(Milestones.logTitle(mc.level.registryAccess(), milestone), TEXT_WIDTH);
        this.body = font.split(body(designs), TEXT_WIDTH);
        this.logOnly = designs == 0;
        this.height = height(title.size(), body.size());
    }

    /**
     * One toast for a flood of milestones reached at once ({@link #batched}; i172, 2026-11-12): how many logs came, how many designs
     * they brought together, and the same key.
     */
    public MilestoneToast(List<ResourceKey<Milestone>> milestones) {
        Minecraft mc = Minecraft.getInstance();
        Collection<ResourceKey<Milestone>> unlockedBy = recipeMilestones(mc);
        int designs = milestones.stream().mapToInt(milestone -> designs(unlockedBy, milestone)).sum();
        Font font = mc.font;
        this.title = font.split(batchTitle(milestones.size()), TEXT_WIDTH);
        this.body = font.split(batchBody(designs), TEXT_WIDTH);
        this.logOnly = designs == 0;
        this.height = height(title.size(), body.size());
    }

    /** The milestone of each of the client's Replicator designs. */
    private static List<ResourceKey<Milestone>> recipeMilestones(Minecraft mc) {
        return mc.level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .map(holder -> holder.value().milestone()).toList();
    }

    /**
     * Whether so many milestones reached in one sync share one toast: from {@link #BATCH_FROM} on. Fewer keep a toast each, as their
     * log titles are worth reading; a flood (a kit, a command, an addon granting many) would hold the corner for minutes.
     */
    public static boolean batched(int milestones) {
        return milestones >= BATCH_FROM;
    }

    /** The shared toast's title. */
    static Component batchTitle(int milestones) {
        return Component.translatable("toast.void_reclaimer.logs", milestones);
    }

    /** What the shared toast tells the player to do: as {@link #body}, but its logs are many. */
    static Component batchBody(int designs) {
        return designs <= 0 ? Component.translatable("toast.void_reclaimer.read_all", Component.keybind("key.void_reclaimer.replicator"))
                : body(designs);
    }

    /** How many Replicator designs the milestone unlocks, from the milestone of each design. */
    static int designs(Collection<ResourceKey<Milestone>> unlockedBy, ResourceKey<Milestone> milestone) {
        return (int) unlockedBy.stream().filter(milestone::equals).count();
    }

    /** What the toast tells the player to do: open the Replicator for new designs, or read the log of a milestone with none. */
    static Component body(int designs) {
        Component key = Component.keybind("key.void_reclaimer.replicator");
        if (designs <= 0) {
            return Component.translatable("toast.void_reclaimer.read", key);
        }
        return designs == 1 ? Component.translatable("toast.void_reclaimer.design", key)
                : Component.translatable("toast.void_reclaimer.designs", designs, key);
    }

    /** The card's height for so many lines of title and body: one toast slot at least, growing with the text. */
    static int height(int titleLines, int bodyLines) {
        return Math.max(SLOT_HEIGHT, TOP + LINE * titleLines + 2 + LINE * bodyLines + 3);
    }

    @Override
    public Object getToken() {
        return logOnly ? LOG_ONLY : NO_TOKEN;
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long timeSinceLastVisible) {
        Font font = toasts.getMinecraft().font;
        Kit.card(graphics, 0, 0, width(), height());
        com.voidreclaimer.client.hud.HudCorners.noteToast(graphics, height());
        int y = TOP;
        for (FormattedCharSequence line : title) {
            graphics.drawString(font, line, TEXT_X, y, Kit.ACCENT, false);
            y += LINE;
        }
        y += 2;
        for (FormattedCharSequence line : body) {
            graphics.drawString(font, line, TEXT_X, y, Kit.TEXT, false);
            y += LINE;
        }
        if (!(toasts.getMinecraft().screen instanceof ReplicatorScreen)) {
            shownOutside = true;
        } else if (shownOutside) {
            hidden = true;
        }
        if (timeSinceLastVisible >= DISPLAY_MS * toasts.getNotificationDisplayTimeMultiplier()) {
            hidden = true;
        }
        return hidden ? Visibility.HIDE : Visibility.SHOW;
    }
}
