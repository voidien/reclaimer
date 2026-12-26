package com.voidreclaimer.gametest;

import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.CrewControlsPayload;
import com.voidreclaimer.network.PilotInputPayload;
import com.voidreclaimer.network.ThrustInputPayload;
import com.voidreclaimer.ship.CrewStationBlock;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PilotInput;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;

/**
 * The movement keys of a test player, held as a real client holds them: say which are down with {@link #press} and {@link #release}, and each
 * tick the server's own packet and payload handlers get what a client with those keys would send in its state.
 *
 * <p>Use this, not {@code setPlayerInput} or {@code setData(PILOT_INPUT, ...)}, for what a key does as a player sits down or gets up. A client
 * hears of its seat, and of who has a vessel's controls, only {@link #ROUND_TRIP} ticks after the server settled it (the way there and the
 * answer's way back, counted as one). Until then it sends nothing new, or the keys of the state it still believes in, so a key held through a
 * click first reaches the server some ticks after the click, already down. A Bunk's test that set its keys sooner passed on a Bunk that threw
 * people out.
 *
 * <p>What a client sends, from {@code LocalPlayer.tick}, {@code ClientFlightController} and {@code ClientPilotController}:
 * <ul>
 *   <li>Flying: a {@link ThrustInputPayload} when the keys change. Walking: that input let go, and Shift as it goes down and up.</li>
 *   <li>Riding anything, a Bunk too: vanilla's rider input every tick, with the keys as they are.</li>
 *   <li>In a vessel's chair: the same every tick with no key in it, and, for the one who flies, a {@link PilotInputPayload} when the keys
 *       change. Shift is heave-down there; {@link #leaveSeat} gets up.</li>
 * </ul>
 *
 * <p>Left out: the mouse; open screens, which let every key go; Shift+key bindings and Shift as an item's sneak; Shift getting one who does not
 * fly out of a chair, or a pilot whose Leave Seat key is unbound; the roll, pitch and yaw keys; sprinting on foot; and the body's own moves (a test
 * player stays where it is put). A player who logs in again needs a new one.
 */
public final class HeldKeys {
    /** A movement key. Shift is thrust down or sneak, Sprint the boost. */
    public record Key(String name) {}

    public static final Key FORWARD = new Key("forward");
    public static final Key BACK = new Key("back");
    public static final Key LEFT = new Key("left");
    public static final Key RIGHT = new Key("right");
    public static final Key JUMP = new Key("jump");
    public static final Key SHIFT = new Key("shift");
    public static final Key SPRINT = new Key("sprint");

    /** Ticks from a change on the server to the first packet of a client that knows of it. */
    public static final int ROUND_TRIP = 2;
    /** Ticks Leave Seat holds the sneak ({@code ClientPilotController.LEAVE_TICKS}). */
    private static final int LEAVE_TICKS = 10;
    /** What a living thing's own step leaves of a pushed key by the time the rider's input is sent. */
    private static final float DAMPED = 0.98f;

    private record Word(long due, Runnable heard) {}

    private final ServerPlayer player;
    private final Set<Key> down = new HashSet<>();
    private final Queue<Word> onTheWay = new ArrayDeque<>();
    private long now;
    /** The seat the server has the player in, as last looked at. */
    private Entity seated;
    /** The client's own state: its seat, who flies, and what it last sent. */
    private Entity riding;
    private CrewControlsPayload controls;
    private boolean flying;
    private FlightInput thrust = FlightInput.NONE;
    private PilotInput pilot = PilotInput.NONE;
    private boolean sneaking;
    /** Shift was held in a seat: no thrust until it is let go. */
    private boolean shiftSpent;
    private boolean leavePressed;
    private int leaving;

    private HeldKeys(ServerPlayer player) {
        this.player = player;
        this.seated = player.getVehicle();
        this.riding = seated;
    }

    /** {@code player}'s keys, none down, sent every tick from the next one until the test ends or the player leaves. May be called from a running step. */
    public static HeldKeys of(GameTestHelper helper, ServerPlayer player) {
        HeldKeys keys = new HeldKeys(player);
        TestPlayers.onPayload(player, keys::sent);
        keys.next(helper);
        return keys;
    }

    /** These keys go down, and stay down until {@link #release}. */
    public HeldKeys press(Key... keys) {
        down.addAll(List.of(keys));
        return this;
    }

    /** These keys are let go. */
    public HeldKeys release(Key... keys) {
        down.removeAll(List.of(keys));
        return this;
    }

    /** One press of the Leave Seat key. Out of a vessel's chair it does nothing. */
    public void leaveSeat() {
        leavePressed = true;
    }

    /** A new lambda each time: a test's tasks are keyed by the object, and one scheduled again from inside itself is lost. */
    private void next(GameTestHelper helper) {
        helper.runAfterDelay(1, () -> {
            if (player.getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
                tick();
                next(helper);
            }
        });
    }

    private void sent(CustomPacketPayload payload) {
        if (payload instanceof CrewControlsPayload told) {
            onTheWay.add(new Word(now + ROUND_TRIP, () -> {
                if (controls == null || controls.flies() != told.flies()) {
                    pilot = PilotInput.NONE;
                }
                controls = told;
            }));
        }
    }

    private void tick() {
        now++;
        TestPlayers.clientTick(player);
        Entity vehicle = player.getVehicle();
        if (vehicle != seated) {
            seated = vehicle;
            onTheWay.add(new Word(now + ROUND_TRIP, () -> riding = vehicle));
        }
        while (!onTheWay.isEmpty() && onTheWay.peek().due() <= now) {
            onTheWay.remove().heard().run();
        }
        boolean chair = riding instanceof HelmSeat seat && !seat.inBunk();
        pilotKeys(chair);
        thrustKeys();
        if (riding != null) {
            player.connection.handlePlayerInput(chair ? new ServerboundPlayerInputPacket(0f, 0f, false, leaving > 0)
                    : new ServerboundPlayerInputPacket(axis(LEFT, RIGHT) * DAMPED, axis(FORWARD, BACK) * DAMPED, held(JUMP), held(SHIFT)));
        } else {
            boolean sneaks = held(SHIFT) && !flying;
            if (sneaks != sneaking) {
                sneaking = sneaks;
                player.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(player,
                        sneaks ? ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY : ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
            }
        }
    }

    /** {@code ClientPilotController.movementInput}. */
    private void pilotKeys(boolean chair) {
        leaving = !chair ? 0 : leavePressed ? LEAVE_TICKS : Math.max(0, leaving - 1);
        leavePressed = false;
        PilotInput keys = chair && flies((HelmSeat) riding) ? PilotInput.of(held(FORWARD), held(BACK), held(RIGHT), held(LEFT), held(JUMP), held(SHIFT),
                false, false, false, false, false, false) : PilotInput.NONE;
        if (!keys.equals(pilot)) {
            pilot = keys;
            send(new PilotInputPayload(keys));
        }
    }

    /** {@code ClientControls.flies}. */
    private boolean flies(HelmSeat seat) {
        return controls != null && controls.chair().equals(seat.helmPos()) ? controls.flies()
                : !(player.level().getBlockState(seat.helmPos()).getBlock() instanceof CrewStationBlock);
    }

    /** {@code ClientFlightController.movementInput}. */
    private void thrustKeys() {
        if (riding != null) {
            flying = false;
            shiftSpent = held(SHIFT);
            thrust(FlightInput.NONE);
            return;
        }
        shiftSpent &= held(SHIFT);
        boolean engaged = thrust.engaged();
        // With the player in a seat its client has not heard of, the client flies on as it did.
        if (!player.isPassenger()) {
            if (ThrusterFlight.canEngage(player) && !engaged && held(JUMP)) {
                thrust(thrust.withEngaged(true));
            }
            flying = ThrusterFlight.isActive(player);
            if (!flying && com.voidreclaimer.space.hold.Holds.isHeld(player) && thrust.engaged()) {
                return;
            }
            engaged = flying && ThrusterFlight.engagedNext(player, held(JUMP));
        }
        thrust(!flying ? FlightInput.NONE : FlightInput.of(held(FORWARD), held(BACK), held(LEFT), held(RIGHT), held(JUMP), held(SHIFT) && !shiftSpent)
                .withEngaged(engaged).withBoost(held(SPRINT)).withSpeedLimit(InteriorSpeedLimit.wanted.test(player)));
    }

    private void thrust(FlightInput input) {
        if (!input.equals(thrust)) {
            thrust = input;
            send(new ThrustInputPayload(input));
        }
    }

    private boolean held(Key key) {
        return down.contains(key);
    }

    private float axis(Key plus, Key minus) {
        return (held(plus) ? 1f : 0f) - (held(minus) ? 1f : 0f);
    }

    /**
     * Through NeoForge's own way in to the registered handler. It refuses a payload whose channel was not negotiated, and a test player's
     * connection negotiated none, so the channel is declared for this one packet: left on, it would change what the server sends the player.
     */
    private void send(CustomPacketPayload payload) {
        var connection = player.connection.getConnection();
        NetworkPayloadSetup before = ChannelAttributes.getPayloadSetup(connection);
        ResourceLocation id = payload.type().id();
        ChannelAttributes.setPayloadSetup(connection, new NetworkPayloadSetup(Map.of(ConnectionProtocol.PLAY, Map.of(id, new NetworkChannel(id, "test")))));
        try {
            player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(payload));
        } finally {
            ChannelAttributes.setPayloadSetup(connection, before);
        }
    }
}
