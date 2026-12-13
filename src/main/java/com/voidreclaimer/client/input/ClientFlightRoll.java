package com.voidreclaimer.client.input;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyHeading;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.CraftTurn;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.CrossingRoll;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.CrewTurnPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Quaterniond;

/**
 * Rolling in flight, Space Engineers style (held bodies, plan step 2.10). While thrusters are on, the Roll Left and Roll Right keys (Q and E)
 * roll the body about its view at the config's roll rate ({@link ThrusterFlight#rollPerTick}); the roll is the player's
 * {@link ModAttachments#FLIGHT_ROLL}, which thrust follows ({@link ThrusterFlight#attitude}; a big body's thrust and boxes follow it at its turn rate), the camera draws
 * ({@code client/camera/FlightCamera}) and the mouse turns by ({@link #turn}). Vanilla's drop and inventory keys step aside in flight where
 * they share a key with a roll key, as at the Helm, and the Inventory key opens the inventory. Adrift with the thrusters switched off in
 * zero-G ({@link ThrusterFlight#adrift}; the owner's ask of 2026-12-13) the roll is kept and the mouse still turns about the rolled axes,
 * though the roll keys do nothing; anywhere else off thrusters (held, seated, gravity) the roll is let go at once, and the camera eases
 * from it ({@code client/camera/CameraSettle}). Stepping out of a vessel's field adrift keeps the frame's up, as a take-off does. Taking off from a vessel's field, the body keeps the frame's up as its
 * own, rolled to match it ({@link FlightAttitude#rollToward}, plan step 2.11), so neither the view nor the thrust jumps.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientFlightRoll {
    /** The roll as the tick began, so the camera can draw between ticks. */
    private static float lastRoll;
    /** Whether the player kept its own attitude last tick: on thrusters or adrift ({@link ThrusterFlight#keepsAttitude}). */
    private static boolean wasFlying;
    /** The frame's up in the world last tick, while held; null when not held. */
    private static Vec3 heldUp;
    /** When the mouse last turned a big body, by {@link System#nanoTime}; 0 before the first turn. */
    private static long lastCraftTurn;
    /** How far the roll keys turn the view this tick, in degrees; 0 with them up. A big body's mouse gets what is left ({@link CraftTurn#mouseRate}). */
    private static double rollingPerTick;
    /**
     * A portal crossing's told turns, kept here, not on the player, so they outlive the new player a crossing into another dimension
     * makes, whose roll starts at 0 ({@link CrossingRoll}, {@link #onCrewTurn}, {@link #serverMoved}).
     */
    private static final CrossingRoll CROSSING = new CrossingRoll();
    /** The roll and its rate as numbers, for the debug facts ({@code client/camera/PhotoDebug}). */
    private static final RollReadout READOUT = new RollReadout();

    static {
        // i102, 2026-11-12: a tick with no player already forgot the roll; leaving a world now does too, and the last turn's time with it.
        com.voidreclaimer.client.ClientResets.register("flight roll", () -> (wasFlying ? 1 : 0) + (heldUp == null ? 0 : 1) + (CROSSING.waiting() ? 1 : 0), () -> {
            lastRoll = 0f;
            wasFlying = false;
            heldUp = null;
            CROSSING.reset();
            lastCraftTurn = 0;
            rollingPerTick = 0.0;
            READOUT.stop();
        });
    }

    private ClientFlightRoll() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Pre event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.FLIGHT_ROLL_TICK_START, started);
    }

    private static void clientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            lastRoll = 0f;
            wasFlying = false;
            heldUp = null;
            READOUT.stop();
            return;
        }
        CROSSING.tick();
        rollingPerTick = 0.0;
        boolean craft = ClientConfig.CRAFT_MOUSE_TURN.get();
        if (player.getData(ModAttachments.DIRECT_TURN) != craft) {
            player.setData(ModAttachments.DIRECT_TURN, craft);
        }
        float roll = player.getData(ModAttachments.FLIGHT_ROLL);
        boolean flying = ThrusterFlight.isActive(player);
        boolean kept = flying || ThrusterFlight.adrift(player);
        if (kept && !wasFlying && heldUp != null && ClientConfig.SHIP_VIEW_ROLL.get()) {
            // Taken off from a frame whose floor the view was level with: keep it level, and thrust along it.
            roll = FlightAttitude.rollToward(player.getYRot(), player.getXRot(), heldUp, 0f);
            player.setData(ModAttachments.FLIGHT_ROLL, roll);
        }
        wasFlying = kept;
        heldUp = Holds.worldUp(player);
        lastRoll = roll;
        if (!kept) {
            if (roll != 0f) {
                player.setData(ModAttachments.FLIGHT_ROLL, 0f);
            }
            lastRoll = 0f;
            READOUT.stop();
            return;
        }
        // Read at the tick's start, so the turn it gives is the whole of the last tick's: the keys' and the mouse's.
        READOUT.tick(roll);
        // Adrift, the roll is kept but nothing turns it: the roll keys need the thrusters.
        if (!flying || mc.screen != null) {
            return;
        }
        for (KeyMapping vanilla : List.of(mc.options.keyDrop, mc.options.keyInventory)) {
            if (vanilla.same(ModKeyMappings.FLY_ROLL_LEFT) || vanilla.same(ModKeyMappings.FLY_ROLL_RIGHT)) {
                while (vanilla.consumeClick()) {
                    // drained: this press was a roll
                }
            }
        }
        int axis = (ModKeyMappings.FLY_ROLL_RIGHT.isDown() ? 1 : 0) - (ModKeyMappings.FLY_ROLL_LEFT.isDown() ? 1 : 0);
        if (axis != 0) {
            rollingPerTick = ThrusterFlight.rollPerTick(player);
            float next = new FlightAttitude(0f, 0f, roll).roll(axis * rollingPerTick).roll();
            player.setData(ModAttachments.FLIGHT_ROLL, next);
        }
    }

    /**
     * The thrusters fire in the player's own tick, after {@link #onClientTick}: a take-off from a frame gets its roll here, in the same
     * tick, or the frames drawn before the next tick would show the view unrolled, a flicker on any floor that isn't the world's.
     */
    @SubscribeEvent
    static void afterClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        afterClientTickWork(event);
        FrameCost.end(FrameCost.FLIGHT_ROLL_TICK, started);
    }

    private static void afterClientTickWork(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || wasFlying || heldUp == null || !ClientConfig.SHIP_VIEW_ROLL.get() || !ThrusterFlight.keepsAttitude(player)) {
            return;
        }
        float roll = FlightAttitude.rollToward(player.getYRot(), player.getXRot(), heldUp, 0f);
        player.setData(ModAttachments.FLIGHT_ROLL, roll);
        lastRoll = roll;
        wasFlying = true;
    }

    /**
     * Installed as {@link CrewTurnPayload#clientHandler}: the server's next teleport turns this player's view by the payload's turn (its
     * ship's hull turned under it at a portal crossing). A flyer on thrusters, or one that was a tick ago (a crossing into another dimension
     * makes a new player, not yet seen flying), that nothing seats or holds notes where the turn takes the top of its screen
     * ({@link CrossingRoll#told}), so its roll goes with it once the teleport has turned its look ({@link #serverMoved}); a later turn of
     * a crossing only if it took that crossing's first, its flying asked again then. Anyone else does nothing: vanilla's view has no roll.
     */
    public static void onCrewTurn(CrewTurnPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        FlightAttitude now = new FlightAttitude(player.getYRot(), player.getXRot(), player.getData(ModAttachments.FLIGHT_ROLL));
        CROSSING.told(new Quaterniond(payload.turn()), payload.first(), now, wasFlying || ThrusterFlight.keepsAttitude(player), player.isPassenger() || Holds.isHeld(player));
    }

    /**
     * The server moved the local player ({@code ClientServerMovedMixin}, after vanilla's teleport has set its look): a turn told just
     * before ({@link #onCrewTurn}) rolls the view about its new look so the top of its screen goes where the turn took it; looking
     * straight down or up it keeps the roll it had as the crossing began and turns its yaw instead ({@link CrossingRoll#moved}).
     */
    public static void serverMoved(LocalPlayer player) {
        FlightAttitude view = CROSSING.moved(player.getYRot(), player.getXRot());
        if (view == null) {
            return;
        }
        // Looking straight down or up, the yaw takes the turn the kept roll does not (the client tells the server its look as it flies).
        float turnYaw = view.yaw() - player.getYRot();
        player.setYRot(view.yaw());
        player.yRotO += turnYaw;
        player.setData(ModAttachments.FLIGHT_ROLL, view.roll());
        // Drawn from here on: the view jumped with the teleport, so the camera does not swing the roll round between ticks.
        lastRoll = view.roll();
    }

    /** The roll, how fast it turns and the fastest it has turned lately, as a line for the debug facts ({@link RollReadout#line}). */
    public static String readoutLine() {
        return READOUT.line();
    }

    /** The local player's roll as drawn {@code partial} of the way through this tick, in degrees. */
    public static float roll(LocalPlayer player, float partial) {
        float now = player.getData(ModAttachments.FLIGHT_ROLL);
        return lastRoll + Mth.wrapDegrees(now - lastRoll) * partial;
    }

    /**
     * Turns a flyer's view by the mouse's movement, in degrees, the way its rolled screen shows ({@link FlightAttitude#mouseTurn}: about
     * the body's own axes, or with {@code camera.freeFlightTurn} off about the world's up), as vanilla's {@code Entity.turn} would have:
     * the last tick's angles and roll move with it, so nothing jumps between ticks, even where a loop over the top turns the yaw and
     * roll half round. False, with nothing done, when the player keeps no attitude of its own (neither on thrusters nor adrift), or isn't rolled with the level turn: vanilla's turn
     * is then the same. A big body's view turns no faster than the body can ({@link #craftScale}).
     */
    public static boolean turn(LocalPlayer player, double yaw, double pitch) {
        if (!ThrusterFlight.keepsAttitude(player)) {
            return false;
        }
        float roll = player.getData(ModAttachments.FLIGHT_ROLL);
        boolean free = ClientConfig.FREE_FLIGHT_TURN.get();
        double scale = craftScale(player, roll, free, yaw, pitch);
        if (roll == 0f && !free && scale == 1.0) {
            return false;
        }
        FlightAttitude next = new FlightAttitude(player.getYRot(), player.getXRot(), roll).mouseTurn(free, yaw * scale, pitch * scale);
        float turnYaw = next.yaw() - player.getYRot();
        float turnPitch = next.pitch() - player.getXRot();
        player.setYRot(next.yaw());
        player.setXRot(next.pitch());
        player.yRotO += turnYaw;
        player.xRotO = Mth.clamp(player.xRotO + turnPitch, -90f, 90f);
        if (next.roll() != roll) {
            // The free turn rolls the view while yawing at a pitch: the camera draws from the last tick's roll moved the same way.
            lastRoll += Mth.wrapDegrees(next.roll() - roll);
            player.setData(ModAttachments.FLIGHT_ROLL, next.roll());
        }
        return true;
    }

    /**
     * How much of the mouse's movement turns a big body's view, 0 to 1 (client config {@code camera.craftMouseTurn}, Space Engineers'
     * way: the mouse turns the craft, and the view is fixed to it). The view gets the body's turn rate for the time since the mouse last
     * turned it, less what the roll keys take this tick ({@link CraftTurn#mouseRate}), and the rest is dropped, and it never gets further
     * ahead of a body that something holds back ({@link CraftTurn}). 1 for a body that turns with its view, and with the option off.
     */
    private static double craftScale(LocalPlayer player, float roll, boolean free, double yaw, double pitch) {
        double rate = BodyTurning.degreesPerTick(player);
        if (!ClientConfig.CRAFT_MOUSE_TURN.get() || Double.isInfinite(rate)) {
            lastCraftTurn = 0L;
            return 1.0;
        }
        long now = System.nanoTime();
        double share = CraftTurn.mouseRate(rate, rollingPerTick);
        double scale = CraftTurn.scale(yaw, pitch, CraftTurn.allowed(share, lastCraftTurn == 0L ? CraftTurn.NANOS_PER_TICK : now - lastCraftTurn));
        lastCraftTurn = now;
        BodyHeading heading = BodyTurning.of(player);
        FlightAttitude from = new FlightAttitude(player.getYRot(), player.getXRot(), roll);
        FlightAttitude to = from.mouseTurn(free, yaw * scale, pitch * scale);
        double before = heading.degreesTo(new BodyHeading(from.yaw(), from.pitch(), from.roll()));
        double after = heading.degreesTo(new BodyHeading(to.yaw(), to.pitch(), to.roll()));
        return CraftTurn.tooFarAhead(before, after, rate) ? 0.0 : scale;
    }
}
