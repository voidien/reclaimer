package com.voidreclaimer.client.screen;

import com.voidreclaimer.network.NoticePayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * The toast for a notice from the server ({@link NoticePayload}): whose it is, then what happened and what to do, on the kit's card
 * like the milestone toast (docs/design/ui.md). It goes after {@link #DISPLAY_MS} times the Notification Time option.
 */
public final class NoticeToast implements Toast {
    private static final int TEXT_X = 8;
    private static final int TEXT_WIDTH = MilestoneToast.WIDTH - TEXT_X - 6;
    private static final int LINE = 10;
    private static final int TOP = 6;
    private static final long DISPLAY_MS = 10_000L;

    private final List<FormattedCharSequence> title;
    private final List<FormattedCharSequence> body;
    private final boolean warning;
    private final int height;

    public NoticeToast(NoticePayload notice) {
        Font font = Minecraft.getInstance().font;
        this.title = font.split(notice.title(), TEXT_WIDTH);
        this.body = font.split(notice.body(), TEXT_WIDTH);
        this.warning = notice.warning();
        this.height = MilestoneToast.height(title.size(), body.size());
    }

    /** Installed as {@link NoticePayload#clientHandler}. */
    public static void onNotice(NoticePayload notice) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.getToasts().addToast(new NoticeToast(notice)));
    }

    @Override
    public int width() {
        return MilestoneToast.WIDTH;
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
            graphics.drawString(font, line, TEXT_X, y, warning ? Kit.CAUTION : Kit.ACCENT, false);
            y += LINE;
        }
        y += 2;
        for (FormattedCharSequence line : body) {
            graphics.drawString(font, line, TEXT_X, y, Kit.TEXT, false);
            y += LINE;
        }
        return timeSinceLastVisible >= DISPLAY_MS * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }
}
