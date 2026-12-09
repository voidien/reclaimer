package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The ring-stop warning in the stack right of the hotbar, over the gravity felt (IDEA-003; docs/design/ui.md, "Ring-stop warning"):
 * while a spinning ship's pull holds the body and that pull is falling toward the point where the hold lets go ({@link RingStopWarning}),
 * an amber "▲ SPIN FALLING: X FOR MAG BOOTS" (the key as bound), so there is time to switch the thrusters off and stand on Mag Boots,
 * which keep a magnetic deck when the spin goes (`SpinGravityGameTests.aStoppingRingLetsTheUnbootedGoAndTheBootedKeepTheDeck`). A body
 * with no boots is told it will float free.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RingStopHudLine {
    private static final int COLOR = Kit.CAUTION & 0xFFFFFF;
    private static final RingStopWarning WARNING = new RingStopWarning();
    /** Whether it shows this tick. */
    private static boolean shows;

    static {
        ClientResets.register("ring-stop warning", WARNING::held, () -> {
            WARNING.reset();
            shows = false;
        });
    }

    private RingStopHudLine() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.RING_STOP_HUD_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        Hold hold = Holds.of(mc.player);
        boolean bySpin = hold != null && hold.spin && !hold.boots;
        shows = WARNING.tick(bySpin, bySpin ? hold.pull : 0.0, releaseAt());
    }

    /** The pull under which a spinning ship's hold lets a body go, blocks per tick squared: its keep of the least that takes one ({@code HoldRule.spinHolds}). */
    static double releaseAt() {
        return com.voidreclaimer.Config.SPIN_HOLD_SHARE.get() * GravityField.NORMAL * HoldRule.SPIN_KEEP;
    }

    static void piece(Player player, int room, List<HudPiece> out) {
        if (!shows || player != Minecraft.getInstance().player) {
            return;
        }
        if (ThrusterFlight.hasBoots(player)) {
            String key = ModKeyMappings.TOGGLE_THRUSTERS.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            out.add(HudPiece.fitted(room, COLOR, false, warned(Component.translatable("hud.void_reclaimer.ring_stop.boots", key)),
                    warned(Component.translatable("hud.void_reclaimer.ring_stop.boots.short", key)),
                    warned(Component.translatable("hud.void_reclaimer.ring_stop.short"))));
        } else {
            out.add(HudPiece.fitted(room, COLOR, false, warned(Component.translatable("hud.void_reclaimer.ring_stop.free")),
                    warned(Component.translatable("hud.void_reclaimer.ring_stop.short"))));
        }
    }

    private static Component warned(Component text) {
        return Component.literal("▲ ").append(text);
    }
}
