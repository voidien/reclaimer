package com.voidreclaimer.client.hold;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A held body that stays where it is while its movement keys are pressed is told how to get away (the owner's answer of 2026-11-24,
 * Running page row n1124d-mech-wedged-on-rock): "Held by the rock: tap Space, then fly off" on the action bar. It said "Space lets
 * go" until 2026-12-20: Space held down only hovers, and the rock takes the body back. In the replay of 2026-11-24 a Mech wedged in a slot of an asteroid stood still under W, A, S and D with nothing on screen to say why; the jump key lifted it off.
 *
 * <p>The watch is pure ({@link #step}): the feet in the frame's own coordinates, so a body carried by a moving ship counts as still.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HeldStuck {
    public static final String ROCK = "message.void_reclaimer.held.stuck_rock";
    public static final String SHIP = "message.void_reclaimer.held.stuck_vessel";
    /** The same lines with the thruster switch off: Space does not let go then, the switch's key does (row n1125c-space-no-lift, 2026-11-25). */
    public static final String ROCK_OFF = "message.void_reclaimer.held.stuck_rock.off";
    public static final String SHIP_OFF = "message.void_reclaimer.held.stuck_vessel.off";
    /** Ticks of pressed keys without a move before the line shows: three seconds. */
    static final int AFTER = 60;
    /** Ticks between showings while it goes on: the action bar keeps a line for three seconds, so it stays up without a gap. */
    static final int AGAIN = 40;
    /** Blocks from where the watch began within which the body has not moved: a walk covers it in a tick or two, a wedged body trembles by thousandths. */
    static final double STILL = 0.05;

    /** Where the body was when its keys went down or it last moved, and the ticks since. */
    record Watch(Vec3 from, int ticks) {}

    @Nullable
    private static Watch watch;
    /** Whether the body flew on its thrusters on the last tick, to see the tick a hold takes it. */
    private static boolean flew;

    private HeldStuck() {}

    /**
     * The watch after one more tick: none while no movement key is pressed or the body is not held ({@code feet} null), begun again
     * from {@code feet} once the body is over {@link #STILL} from where the watch began, a tick older otherwise.
     */
    @Nullable
    static Watch step(@Nullable Watch watch, boolean pressed, @Nullable Vec3 feet) {
        if (!pressed || feet == null) {
            return null;
        }
        if (watch == null || watch.from().distanceToSqr(feet) > STILL * STILL) {
            return new Watch(feet, 0);
        }
        return new Watch(watch.from(), watch.ticks() + 1);
    }

    /** Whether the line is put up this tick: at {@link #AFTER} ticks and every {@link #AGAIN} after. */
    static boolean says(@Nullable Watch watch) {
        return watch != null && watch.ticks() >= AFTER && (watch.ticks() - AFTER) % AGAIN == 0;
    }

    /**
     * Whether a hold has just taken a flying body (the owner's answer of 2026-11-25, row n1125b-stranded-dark-side): it flew on its thrusters a
     * tick ago and is held now, so the line comes at once, not after three seconds of keys that do nothing. Pure.
     */
    static boolean takesFlying(boolean flewLastTick, boolean heldNow) {
        return flewLastTick && heldNow;
    }

    /** The line's key: the world's own frame is a rock's, any other a vessel's (a block ship is a vessel in what the player reads). */
    static String key(Hold hold, boolean thrustersOff) {
        return key(Holds.WORLD.equals(hold.ship), thrustersOff);
    }

    /** The line's key for a rock ({@code rock}) or a vessel, with the thruster switch on or off. */
    static String key(boolean rock, boolean thrustersOff) {
        return rock ? (thrustersOff ? ROCK_OFF : ROCK) : (thrustersOff ? SHIP_OFF : SHIP);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.HELD_STUCK_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        LocalPlayer player = mc.player;
        Hold hold = player == null || player.isPassenger() || player.isSpectator() ? null : Holds.of(player);
        boolean pressed = player != null && !player.input.jumping
                && (player.input.forwardImpulse != 0 || player.input.leftImpulse != 0);
        watch = step(watch, pressed, hold == null ? null : hold.feet);
        boolean taken = takesFlying(flew, hold != null);
        flew = player != null && ThrusterFlight.isActive(player);
        if (hold != null && (taken || says(watch))) {
            boolean off = ThrusterFlight.switchedOff(player);
            mc.gui.setOverlayMessage(Component.translatable(key(hold, off),
                    (off ? ModKeyMappings.TOGGLE_THRUSTERS : mc.options.keyJump).getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY), false);
        }
    }
}
