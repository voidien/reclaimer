package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.GForceStatePayload;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The G-force meter in the stack right of the hotbar, above the gravity felt (G-force, step 4; docs/design/ui.md, "G-force meter"): from
 * 5 g, "G-FORCE 7.4 g" (short "G 7.4 g"), the reading the server last told, held two seconds after a peak, and under it a bar of the held
 * load against the held limit. Nothing under 5 g, so flying a body alone never shows it. When it shows is {@link GForceShown}'s.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GForceHudLine {
    private static final int COLOR = 0x9FE8FF;
    private static final int FILL = 0xFF000000 | COLOR;
    /** The load bar's length at most, and its height. */
    static final int BAR_WIDTH = 48;
    static final int BAR_HEIGHT = 2;
    /** The text's row, then the bar and a pixel under it: the meter's height in the stack. */
    public static final int HEIGHT = HudPiece.ROW + BAR_HEIGHT + 1;
    private static final GForceShown SHOWN = new GForceShown();

    static {
        ClientResets.register("g-force meter", () -> SHOWN.shows() ? 1 : 0, SHOWN::reset);
    }

    private GForceHudLine() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        SHOWN.tick(ClientGForceState.takeHighest(), ClientGForceState.get().load());
    }

    /** Whether the meter shows this tick; at a Helm it then takes the Leave Seat line's place ({@link PilotHudLayer#pieces}). */
    static boolean shows() {
        return SHOWN.shows();
    }

    static void piece(int room, List<HudPiece> out) {
        if (!SHOWN.shows()) {
            return;
        }
        String g = String.format(Locale.ROOT, "%.1f", SHOWN.reading());
        HudPiece text = HudPiece.fitted(room, COLOR, false, Component.translatable("hud.void_reclaimer.g_force", g),
                Component.translatable("hud.void_reclaimer.g_force.short", g));
        GForceStatePayload last = ClientGForceState.get();
        double fill = GForceShown.fill(SHOWN.load(), last.heldLimit());
        out.add(new HudPiece(Math.max(text.width(), BAR_WIDTH), text.height() + BAR_HEIGHT + 1, (graphics, x, y, slotRoom) -> {
            text.drawer().draw(graphics, x, y, slotRoom);
            int barY = y + text.height();
            int width = Math.min(BAR_WIDTH, slotRoom);
            graphics.fill(x, barY, x + width, barY + BAR_HEIGHT, HudBackground.of(DustMeterLayer.TRACK));
            int filled = (int) Math.round(width * fill);
            if (filled > 0) {
                graphics.fill(x, barY, x + filled, barY + BAR_HEIGHT, FILL);
            }
        }));
    }
}
