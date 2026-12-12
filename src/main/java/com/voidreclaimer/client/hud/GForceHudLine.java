package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.GForceStatePayload;
import com.voidreclaimer.registry.ModSounds;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The G-force meter in the warning band over the body's cluster at the bottom left (G-force, step 4; the UI redo's warning band,
 * {@link BodyClusterLayer}; docs/design/ui.md, "G-force meter"), flying or at a Helm, so it never takes another row's place: from 5 g, "G-FORCE 7.4 g" (short "G 7.4 g"), the reading the server last told, held two seconds after a peak, and under it a bar of the held
 * load against the held limit. Nothing under 5 g, so flying a body alone never shows it. When it shows is {@link GForceShown}'s.
 * Near a limit ({@link GForceWarning}, step 4c) it turns amber with a ▲, then red with a ■ at the limit, the screen's edge shows
 * ({@link GForceEdgeLayer}) and a tone sounds; it then shows under 5 g too, for a server whose limits are set low.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GForceHudLine {
    private static final int COLOR = Kit.TEXT & 0xFFFFFF;
    /** The HUD's caution and warning colours, as the pilot's rows have them ({@link PilotHudLayer}). */
    static final int CAUTION_COLOR = Kit.CAUTION & 0xFFFFFF;
    static final int CRITICAL_COLOR = Kit.CRITICAL & 0xFFFFFF;
    /** The tone's pitch near a limit and at it. */
    private static final float CAUTION_PITCH = 1.0f;
    private static final float CRITICAL_PITCH = 1.4f;
    private static final float TONE_VOLUME = 0.6f;
    /** The load bar's length at most, and its height. */
    static final int BAR_WIDTH = 48;
    static final int BAR_HEIGHT = 3;
    /** The text's row, then the bar and a pixel under it: the meter's height in the stack. */
    public static final int HEIGHT = HudPiece.ROW + BAR_HEIGHT + 1;
    private static final GForceShown SHOWN = new GForceShown();
    private static final GForceWarning WARNING = new GForceWarning();
    /** The share of the nearer limit this tick ({@link GForceWarning#share}). */
    private static double share;

    static {
        ClientResets.register("g-force meter", () -> SHOWN.shows() ? 1 : 0, SHOWN::reset);
        ClientResets.register("g-force warning", () -> WARNING.sounded(), () -> {
            WARNING.reset();
            share = 0.0;
        });
    }

    private GForceHudLine() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.G_FORCE_HUD_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        GForceStatePayload last = ClientGForceState.get();
        SHOWN.tick(ClientGForceState.takeHighest(), last.load());
        share = GForceWarning.share(SHOWN.load(), last.heldLimit(), SHOWN.reading(), last.instantLimit());
        // With the HUD hidden too: the tone is the warning that is left.
        int tone = WARNING.note(share);
        if (tone != GForceWarning.NONE) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.G_FORCE_WARNING.get(),
                    tone == GForceWarning.CRITICAL ? CRITICAL_PITCH : CAUTION_PITCH, TONE_VOLUME));
        }
    }

    /** Whether the meter shows this tick. */
    static boolean shows() {
        return SHOWN.shows() || level() != GForceWarning.NONE;
    }

    /** The share of the nearer limit this tick, for the screen's edge. */
    static double share() {
        return share;
    }

    /** The meter's shown reading this tick, in g; also the play-test recorder's ({@code client/debug/PlaytestRecorder}). */
    public static double reading() {
        return SHOWN.reading();
    }

    /** The warning's level this tick ({@link GForceWarning#NONE}, {@code CAUTION} or {@code CRITICAL}); also the play-test recorder's. */
    public static int level() {
        return GForceWarning.level(share);
    }

    /** The meter's and the edge's colour at {@code level}, without alpha. */
    static int colour(int level) {
        return level == GForceWarning.CRITICAL ? CRITICAL_COLOR : level == GForceWarning.CAUTION ? CAUTION_COLOR : COLOR;
    }

    /** The style guide's shape for a state, so it reads without its colour: ▲ caution, ■ critical. */
    static Component marked(int level, MutableComponent text) {
        return switch (level) {
            case GForceWarning.CRITICAL -> Component.literal("■ ").append(text);
            case GForceWarning.CAUTION -> Component.literal("▲ ").append(text);
            default -> text;
        };
    }

    static void piece(int room, List<HudPiece> out) {
        if (!shows()) {
            return;
        }
        int level = level();
        int colour = colour(level);
        String g = String.format(Locale.ROOT, "%.1f", SHOWN.reading());
        HudPiece text = HudPiece.fitted(room, colour, false, marked(level, Component.translatable("hud.void_reclaimer.g_force", g)),
                marked(level, Component.translatable("hud.void_reclaimer.g_force.short", g)));
        GForceStatePayload last = ClientGForceState.get();
        double fill = GForceShown.fill(SHOWN.load(), last.heldLimit());
        out.add(new HudPiece(Math.max(text.width(), BAR_WIDTH), text.height() + BAR_HEIGHT + 1, (graphics, x, y, slotRoom) -> {
            text.drawer().draw(graphics, x, y, slotRoom);
            int barY = y + text.height();
            int width = Math.min(BAR_WIDTH, slotRoom);
            graphics.fill(x, barY, x + width, barY + BAR_HEIGHT, DustMeterLayer.TRACK);
            int filled = (int) Math.round(width * fill);
            if (filled > 0) {
                graphics.fill(x, barY, x + filled, barY + BAR_HEIGHT, 0xFF000000 | colour);
            }
        }));
    }
}
