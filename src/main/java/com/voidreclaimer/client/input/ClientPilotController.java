package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PilotMousePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.network.PilotInputPayload;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PilotInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client half of the Helm. While the player sits in a {@link HelmSeat}, the movement keys become the six pilot axes
 * (W/S surge, A/D sway, Space/Shift heave, Q/E roll, arrows pitch and yaw) and are cleared from vanilla's input so the
 * rider does not try to walk off; changes are sent to the server, where the Helm commands the thrusters.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientPilotController {
    private static PilotInput last = PilotInput.NONE;
    private static double lastMouseX;
    private static double lastMouseY;
    private static boolean haveMouse;
    private static volatile com.voidreclaimer.ship.HelmBlockEntity.Readout readout = com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY;

    private ClientPilotController() {}

    public static boolean isPiloting(LocalPlayer player) {
        return player.getVehicle() instanceof HelmSeat;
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
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && steersWithMouse(player)) {
            event.setMouseSensitivity(com.voidreclaimer.client.camera.OrbitCamera.NO_TURN);
        }
    }

    /** Whether the mouse steers the ship now, so the view belongs to the nose. */
    public static boolean steersWithMouse(LocalPlayer player) {
        return isPiloting(player) && !player.getData(ModAttachments.FLIGHT_SETTINGS).aimSteering() && !ModKeyMappings.FREE_LOOK.isDown()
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !isPiloting(mc.player)) {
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

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        if (!isPiloting(player)) {
            haveMouse = false;
            send(player, PilotInput.NONE);
            readout = com.voidreclaimer.ship.HelmBlockEntity.Readout.EMPTY;
            return;
        }
        Input input = event.getInput();
        Minecraft mc = Minecraft.getInstance();
        PilotInput now = PilotInput.of(input.up, input.down, input.right, input.left, input.jumping, input.shiftKeyDown,
                ModKeyMappings.ROLL_RIGHT.isDown(), ModKeyMappings.ROLL_LEFT.isDown(),
                ModKeyMappings.PITCH_UP.isDown(), ModKeyMappings.PITCH_DOWN.isDown(),
                ModKeyMappings.YAW_LEFT.isDown(), ModKeyMappings.YAW_RIGHT.isDown());
        send(player, now);
        sendMouse(player, mc);
        // The seat holds the pilot: none of this should walk, jump or dismount.
        input.forwardImpulse = 0f;
        input.leftImpulse = 0f;
        input.up = input.down = input.left = input.right = input.jumping = false;
        // Shift is heave down at the Helm; leaving the chair is the sneak key held for a moment, handled by vanilla's own
        // dismount, which we keep by letting shiftKeyDown through only when no pilot axis is used.
        if (now.heave() < 0 && (now.surge() != 0 || now.sway() != 0 || now.roll() != 0 || now.pitch() != 0 || now.yaw() != 0)) {
            input.shiftKeyDown = false;
        }
        player.setSprinting(false);
        if (mc.options.keySprint.isDown()) {
            mc.options.keySprint.setDown(false);
        }
    }

    private static void send(LocalPlayer player, PilotInput input) {
        if (!last.equals(input)) {
            last = input;
            PacketDistributor.sendToServer(new PilotInputPayload(input));
        }
    }
}
