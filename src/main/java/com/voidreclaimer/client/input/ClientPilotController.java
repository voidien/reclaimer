package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.PilotMousePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.network.PilotInputPayload;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PilotInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client half of the Helm. While the player sits in a {@link HelmSeat}, the movement keys become the six pilot axes
 * (W/S surge, A/D sway, Space/Shift heave, Q/E roll, arrows pitch and yaw) and are cleared from vanilla's input so the
 * rider does not try to walk off; changes are sent to the server, where the Helm commands the thrusters. Shift is always
 * heave-down here: the pilot gets up with the Leave Seat key (docs/design/ui.md, "Keys"). Only as the modifier of a Shift+key binding,
 * such as the Ore Prospector's Shift+K, does it not heave, by flight's rule ({@link ShiftThrust}).
 *
 * <p>In a chair whose sitter does not fly (a Crew Station, or a Helm whose controls someone else has, {@link ClientControls}) no key and no
 * mouse reaches the vessel, the view is the player's own and turns with the hull, and Shift gets up ({@link SneakToLeave}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientPilotController {
    private static PilotInput last = PilotInput.NONE;
    private static double lastMouseX;
    private static double lastMouseY;
    private static boolean haveMouse;
    private static volatile com.voidreclaimer.ship.HelmBlockEntity.Readout readout = com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY;
    /**
     * How long Leave Seat holds vanilla's sneak for the server to hear it, in ticks: the server lets the pilot go on the first tick it
     * hears it, and a sneak of one tick could be lost between two of the server's ticks.
     */
    static final int LEAVE_TICKS = 10;
    /** Ticks Leave Seat still holds the sneak. */
    private static int leaving;
    /** Whether the player sat at a Helm last tick, to tell them how to get up when they sit down. */
    private static boolean wasPiloting;
    /** Whether Shift heaves down or is a Shift+key binding's modifier (the Ore Prospector's Shift+K), stepped each tick at the Helm. */
    private static ShiftThrust shiftHeave = ShiftThrust.IDLE;
    /** In a chair without the controls: whether Shift gets the player up. */
    private static SneakToLeave sneak = SneakToLeave.SPENT;

    static {
        // i102, 2026-11-12: a new world's server has heard no pilot input and sent no readout. Without this, input equal to the last
        // sent in the old world was not sent in the new one.
        com.voidreclaimer.client.ClientResets.register("pilot input and readout",
                () -> (last.equals(PilotInput.NONE) ? 0 : 1) + (readout == com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY ? 0 : 1) + (wasPiloting ? 1 : 0)
                        + (shiftHeave.equals(ShiftThrust.IDLE) ? 0 : 1), () -> {
                    last = PilotInput.NONE;
                    shiftHeave = ShiftThrust.IDLE;
                    sneak = SneakToLeave.SPENT;
                    haveMouse = false;
                    readout = com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY;
                    leaving = 0;
                    wasPiloting = false;
                });
    }

    private ClientPilotController() {}

    /** Whether the player sits in a vessel's chair, at its Helm or a Crew Station, whether they fly or not ({@link ClientControls#flies}). Not in a Bunk, where the keys and the screen are as on any seat. */
    public static boolean isPiloting(LocalPlayer player) {
        return player.getVehicle() instanceof HelmSeat seat && !seat.inBunk();
    }

    /** The seat the player sits in, or null. */
    public static HelmSeat seat(LocalPlayer player) {
        return player.getVehicle() instanceof HelmSeat seat ? seat : null;
    }

    /** What the Helm last told the pilot about the ship (empty when not in a chair). */
    public static com.voidreclaimer.ship.HelmBlockEntity.Readout readout() {
        return readout;
    }

    /** Installed as {@link com.voidreclaimer.network.HelmReadoutPayload#clientHandler}. */
    public static void onReadout(com.voidreclaimer.network.HelmReadoutPayload payload) {
        readout = payload.readout();
    }

    /** In direct steering the mouse turns the ship, so it must not turn the view as well. Holding Free Look gives it back. */
    @SubscribeEvent
    static void onPlayerTurn(CalculatePlayerTurnEvent event) {
        long started = FrameCost.start();
        playerTurn(event);
        FrameCost.end(FrameCost.PILOT_TURN, started);
    }

    private static void playerTurn(CalculatePlayerTurnEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && steersWithMouse(player)) {
            event.setMouseSensitivity(com.voidreclaimer.client.camera.OrbitCamera.NO_TURN);
        }
    }

    /** Whether the mouse steers the ship now, so the view belongs to the nose. */
    public static boolean steersWithMouse(LocalPlayer player) {
        return isPiloting(player) && ClientControls.flies(player) && !player.getData(ModAttachments.FLIGHT_SETTINGS).aimSteering() && !ModKeyMappings.FREE_LOOK.isDown()
                && !com.voidreclaimer.client.camera.OrbitCamera.orbiting();
    }

    /** Sends how far the mouse moved, in the degrees it would have turned the view. */
    private static void sendMouse(LocalPlayer player, Minecraft mc) {
        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        // No jump on sitting down or closing a menu: grabbing the mouse recentres it.
        boolean counted = haveMouse;
        double dx = x - lastMouseX;
        double dy = y - lastMouseY;
        lastMouseX = x;
        lastMouseY = y;
        haveMouse = steersWithMouse(player) && mc.screen == null && mc.isWindowActive();
        if (!counted || !haveMouse || (dx == 0.0 && dy == 0.0)) {
            return;
        }
        double feel = mc.options.sensitivity().get() * 0.6 + 0.2;
        double degrees = feel * feel * feel * 8.0 * 0.15;
        float up = (float) (-dy * degrees) * (mc.options.invertYMouse().get() ? -1f : 1f);
        PacketDistributor.sendToServer(new PilotMousePayload((float) (dx * degrees), up));
    }

    /**
     * Q and E roll at the Helm, and are also vanilla's drop and inventory keys: while piloting, a click of either vanilla key that shares
     * its key with a roll key is drained before vanilla reads it (the owner's answer of 2026-11-06), so rolling neither drops the held item
     * nor opens the inventory. A player who moved roll to other keys keeps Q and E as they were.
     */
    @SubscribeEvent
    static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Pre event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.PILOT_TICK_START, started);
    }

    private static void clientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        boolean piloting = mc.player != null && isPiloting(mc.player);
        if (piloting != wasPiloting) {
            // The Helm's keys and the body's swap over (SeatKeyContext): a key let go while its context was off never heard it, so every
            // key is set from the keyboard again, as vanilla does when a screen closes.
            net.minecraft.client.KeyMapping.setAll();
            if (piloting) {
                onboard(mc);
            }
        }
        wasPiloting = piloting;
        ClientControls.keys(piloting && mc.screen == null);
        if (!piloting || mc.screen != null) {
            return;
        }
        for (net.minecraft.client.KeyMapping vanilla : java.util.List.of(mc.options.keyDrop, mc.options.keyInventory)) {
            if (vanilla.same(ModKeyMappings.ROLL_LEFT) || vanilla.same(ModKeyMappings.ROLL_RIGHT)) {
                while (vanilla.consumeClick()) {
                    // drained: this press was a roll
                }
            }
        }
    }

    /**
     * Vanilla's "Press Left Shift to Dismount" when the player sits down, set as the seat's packet arrives, is wrong at a Helm: replaced
     * before it is drawn (packets are handled before the tick) by the key that gets up.
     */
    private static void onboard(Minecraft mc) {
        Component message = Component.translatable("message.void_reclaimer.helm.onboard", leaveKey().getTranslatedKeyMessage());
        mc.gui.setOverlayMessage(message, false);
        mc.getNarrator().sayNow(message);
    }

    /** The key that gets the pilot up: Leave Seat, or Shift while Leave Seat is unbound. */
    public static net.minecraft.client.KeyMapping leaveKey() {
        return ModKeyMappings.LEAVE_SEAT.isUnbound() ? Minecraft.getInstance().options.keyShift : ModKeyMappings.LEAVE_SEAT;
    }

    /** Ticks Leave Seat holds the sneak after this tick: {@link #LEAVE_TICKS} from a press, then one fewer each tick down to none. */
    static int leaving(int left, boolean pressed) {
        return pressed ? LEAVE_TICKS : Math.max(0, left - 1);
    }

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        long started = FrameCost.start();
        movementInput(event);
        FrameCost.end(FrameCost.PILOT_INPUT, started);
    }

    private static void movementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        if (!isPiloting(player)) {
            haveMouse = false;
            leaving = 0;
            shiftHeave = ShiftThrust.IDLE;
            sneak = SneakToLeave.SPENT;
            ClientControls.leftTheChair();
            while (ModKeyMappings.LEAVE_SEAT.consumeClick()) {
                // a press left over from a seat lost some other way (its ship gone) must not get the player up at the next one
            }
            send(player, PilotInput.NONE);
            readout = com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY;
            return;
        }
        Input input = event.getInput();
        Minecraft mc = Minecraft.getInstance();
        boolean flies = ClientControls.flies(player);
        boolean chord = input.shiftKeyDown && ClientFlightController.shiftKeyBindingDown();
        shiftHeave = shiftHeave.next(input.shiftKeyDown, chord);
        sneak = flies ? SneakToLeave.SPENT : sneak.next(input.shiftKeyDown, chord);
        PilotInput now = !flies ? PilotInput.NONE : axes(input, shiftHeave, ModKeyMappings.ROLL_RIGHT.isDown(), ModKeyMappings.ROLL_LEFT.isDown(),
                ModKeyMappings.PITCH_UP.isDown(), ModKeyMappings.PITCH_DOWN.isDown(),
                ModKeyMappings.YAW_LEFT.isDown(), ModKeyMappings.YAW_RIGHT.isDown());
        // Not with no working thruster at all, which the HUD says itself, nor docked, where none is asked.
        if (readout.onShip() && readout.thrusters() > 0 && !readout.docked()) {
            int way = NoPushThatWay.asked(last, now, readout.move());
            if (way >= 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.helm.no_push." + NoPushThatWay.WAYS[way])
                        .withStyle(net.minecraft.ChatFormatting.YELLOW), true);
            }
        }
        send(player, now);
        sendMouse(player, mc);
        boolean leave = false;
        while (ModKeyMappings.LEAVE_SEAT.consumeClick()) {
            leave = true;
        }
        leaving = leaving(leaving, leave || sneak.leaves());
        // The seat holds the pilot: none of this should walk, jump or dismount.
        input.forwardImpulse = 0f;
        input.leftImpulse = 0f;
        input.up = input.down = input.left = input.right = input.jumping = false;
        // Shift is always heave-down at the Helm. Only Leave Seat reaches vanilla's own dismount, as a sneak held until the server lets
        // the pilot go (Player.rideTick), so the seat's dismount spot and any mod's mount event still apply. With Leave Seat unbound,
        // Shift gets up as it used to, when no other axis is held, so no one is kept in the chair.
        input.shiftKeyDown = leaving > 0 || flies && ModKeyMappings.LEAVE_SEAT.isUnbound() && input.shiftKeyDown && now.surge() == 0
                && now.sway() == 0 && now.roll() == 0 && now.pitch() == 0 && now.yaw() == 0;
        player.setSprinting(false);
        if (mc.options.keySprint.isDown()) {
            mc.options.keySprint.setDown(false);
        }
    }

    /**
     * The six axes from this tick's keys. Shift heaves down only as {@code shift} says, never as the modifier of a Shift+key binding such as
     * the Ore Prospector's Shift+K (helm-shift-heave): the rule flight's thrust down follows ({@link ShiftThrust}).
     */
    static PilotInput axes(Input input, ShiftThrust shift, boolean rollRight, boolean rollLeft, boolean noseUp, boolean noseDown,
                           boolean yawLeft, boolean yawRight) {
        return PilotInput.of(input.up, input.down, input.right, input.left, input.jumping, shift.down(),
                rollRight, rollLeft, noseUp, noseDown, yawLeft, yawRight);
    }

    /** The server has let every key of the player's go: whatever they hold is sent to it again. */
    static void sendAnew() {
        last = PilotInput.NONE;
    }

    private static void send(LocalPlayer player, PilotInput input) {
        if (!last.equals(input)) {
            last = input;
            PacketDistributor.sendToServer(new PilotInputPayload(input));
        }
    }
}
