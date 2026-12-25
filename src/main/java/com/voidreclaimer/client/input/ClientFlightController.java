package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.ThrustInputPayload;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client half of thruster flight. While thrusters are active, the movement keys are captured as thrust input
 * (forward/back, strafe, Space = up, Shift = down) and cleared from vanilla's input, so the player doesn't walk,
 * jump, crouch or toggle creative flight. Changes are sent to the server. The physics itself runs in
 * {@link ThrusterFlight#travel}, called from the travel mixin.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientFlightController {
    /** Closer to the view than this is pointing at it, in degrees. */
    private static final float HEADING_SAME = 0.05f;
    /** A hit this tick, waiting for the tick to end. */
    private static net.minecraft.world.phys.Vec3 crash;
    private static net.minecraft.world.phys.Vec3 push;
    private static final int HEADING_AGAIN_TICKS = 20;
    /** The last heading the server was told, or null if it thinks the body points at its view. */
    private static com.voidreclaimer.body.BodyHeading sentHeading;
    /** Whether the last word sent was a lagging heading rather than a caught-up view's roll. */
    private static boolean sentLagging;
    /** Whether Shift is thrust down or a Shift+key binding's modifier (the Ore Prospector's Shift+K), stepped each flight tick. */
    private static ShiftThrust shiftThrust = ShiftThrust.IDLE;

    /** The last speed the server added (a catch-up's kick, blocks a tick) and the client level's tick it came at, for the photo facts. */
    private static net.minecraft.world.phys.Vec3 lastAdded;
    private static long lastAddedAt;

    static {
        com.voidreclaimer.client.ClientResets.register("added speed taken", () -> lastAdded == null ? 0 : 1, () -> lastAdded = null);
        // i102, 2026-11-12: a new world's server has heard no heading, so what the last one was told is forgotten.
        com.voidreclaimer.client.ClientResets.register("heading sent", () -> sentHeading == null ? 0 : 1, () -> {
            sentHeading = null;
            sentLagging = false;
        });
    }

    private ClientFlightController() {}

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        long started = FrameCost.start();
        movementInput(event);
        FrameCost.end(FrameCost.FLIGHT_CONTROLLER_INPUT, started);
    }

    private static void movementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Input input = event.getInput();
        // A walking body (the Mech) fires its thrusters when Space is pressed, and drops back to walking when it
        // is on the ground with no up-thrust held.
        boolean walker = ThrusterFlight.canEngage(player);
        FlightInput stored = player.getData(ModAttachments.FLIGHT_INPUT);
        if (walker && !stored.engaged() && input.jumping) {
            stored = stored.withEngaged(true);
            player.setData(ModAttachments.FLIGHT_INPUT, stored);
        }
        if (!ThrusterFlight.isActive(player)) {
            if (com.voidreclaimer.space.hold.Holds.isHeld(player) && stored.engaged()) {
                // A held Mech that engaged flies once the server lets it go, a tick from now: the server hears it engaged (sent here, as
                // the copy kept here already says so), and Space takes off rather than jumps.
                PacketDistributor.sendToServer(new ThrustInputPayload(stored));
                input.jumping = false;
                return;
            }
            // The key itself, not the event's copy: at a Helm the pilot's controls may have taken that already.
            shiftThrust = player.isPassenger() ? ShiftThrust.seated(Minecraft.getInstance().options.keyShift.isDown()) : ShiftThrust.IDLE;
            setInput(player, FlightInput.NONE);
            return;
        }
        boolean engaged = ThrusterFlight.engagedNext(player, input.jumping);
        shiftThrust = shiftThrust.next(input.shiftKeyDown, input.shiftKeyDown && shiftKeyBindingDown(), aimsToSneakUse(player));
        FlightInput keys = FlightInput.of(input.up, input.down, input.left, input.right, input.jumping, shiftThrust.down());
        setInput(player, (shiftThrust.sneak() ? keys.withSneakOnly() : keys)
                .withEngaged(engaged).withBoost(net.minecraft.client.Minecraft.getInstance().options.keySprint.isDown())
                // The server charges the limit's braking as the dampener's brake, so it hears whether this player wants it.
                .withSpeedLimit(com.voidreclaimer.flight.InteriorSpeedLimit.wanted.test(player)));

        input.forwardImpulse = 0f;
        input.leftImpulse = 0f;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        player.setSprinting(false);
    }

    /** Whether {@code player} aims at a block in reach that a sneaking click is for, by what is in hand or by the block ({@link com.voidreclaimer.flight.FlightSneakUse#sneakClicks}). */
    private static boolean aimsToSneakUse(LocalPlayer player) {
        return Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, player.level().getBlockState(hit.getBlockPos()));
    }

    /**
     * Engages the thrusters as Space would, when the server says so ({@code EngageThrustersPayload}: a body's first arrival over Earth,
     * row n1220d-earth-first-fall, or a login off the ground there, row n1221j-earth-rejoin-thrusters). A body that can't engage them here is left alone; one that can keeps them engaged until it lands
     * with no up-thrust held, as after Space.
     */
    public static void engageNow() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !ThrusterFlight.canEngage(player)) {
            return;
        }
        player.setData(ModAttachments.FLIGHT_INPUT, player.getData(ModAttachments.FLIGHT_INPUT).withEngaged(true));
    }

    /**
     * Whether a bound key mapping whose modifier is Shift has its key down, such as the Ore Prospector's Shift+K: then Shift is that
     * binding's modifier, not thrust down ({@link ShiftThrust}). Any mod's mapping counts; {@code isDown} is false outside its context.
     * The Helm asks it too, for heave-down ({@link ClientPilotController}).
     */
    static boolean shiftKeyBindingDown() {
        for (net.minecraft.client.KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getKeyModifier() == net.neoforged.neoforge.client.settings.KeyModifier.SHIFT && !mapping.isUnbound() && mapping.isDown()) {
                return true;
            }
        }
        return false;
    }

    /** Installed as {@link ThrusterFlight#crashed}. It waits for the end of the tick: the move that reached the wall goes to the server first. */
    public static void onCrash(net.minecraft.world.phys.Vec3 lost) {
        crash = lost;
    }

    /** Installed as {@link ThrusterFlight#pushed}. It waits for the next client tick, like a crash. */
    public static void onPush(net.minecraft.world.phys.Vec3 lost) {
        push = lost;
    }

    /**
     * Installed as {@code AddSpeedPayload.clientHandler}: the server added {@code speed} (blocks a tick) to the local player's own, as an
     * orbit catch-up does to what it carries with its hull (n1129o-catchup-player-kick). The next flight step carries it as momentum.
     */
    public static void onAddedSpeed(net.minecraft.world.phys.Vec3 speed, java.util.Optional<com.voidreclaimer.network.AddSpeedPayload.Frame> frame) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && frame.isPresent() && !frame.get().coasts()) {
            com.voidreclaimer.flight.ShipFrame.keep(player, frame.get().vessel());
        } else if (player != null && frame.isPresent() && frame.get().finiteMiddle() == null) {
            if (frame.get().finiteHull() != null) {
                com.voidreclaimer.flight.ShipFrame.follow(player, frame.get().vessel(), frame.get().finiteHull());
            }
        } else if (player != null) {
            player.addDeltaMovement(speed);
            // The coast starts from the hull's speed the server sent, not the body's own once the kick is added: that carries whatever this
            // client had that the server did not know of (rejoin-drift-cause).
            frame.ifPresent(carry -> com.voidreclaimer.flight.ShipFrame.jumped(player, carry.vessel(),
                    carry.finiteHull() != null ? carry.finiteHull() : player.getDeltaMovement(), carry.finiteMiddle(), carry.finiteBy()));
            lastAdded = speed;
            lastAddedAt = player.level().getGameTime();
        }
    }

    /** The photo facts' line: the last speed the server added and how long ago, as {@code debug flight} says when it was sent. */
    public static String addedSpeedLine() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (lastAdded == null || player == null) {
            return "Client: added speed (a catch-up's kick): none taken in this world";
        }
        net.minecraft.world.phys.Vec3 v = lastAdded.scale(20.0);
        return String.format(java.util.Locale.ROOT, "Client: added speed (a catch-up's kick): %.1f b/s (%.1f, %.1f, %.1f) taken %d ticks ago",
                v.length(), v.x, v.y, v.z, player.level().getGameTime() - lastAddedAt);
    }

    private static void reportPush() {
        if (push != null) {
            PacketDistributor.sendToServer(com.voidreclaimer.network.BodyPushPayload.of(push));
            push = null;
        }
    }

    private static void reportCrash() {
        if (crash != null) {
            PacketDistributor.sendToServer(com.voidreclaimer.network.BodyCrashPayload.of(crash));
            crash = null;
        }
    }

    /**
     * Tells the server where a big body points while that isn't its view, once for each change and once more when it catches up, and how
     * its view is rolled while it is rolled, so the server's boxes roll with it; a small body's roll too, in flight or adrift, so the
     * others' clients draw it rolled (it has no boxes to roll).
     */
    private static void reportHeading(LocalPlayer player) {
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(player);
        float roll = com.voidreclaimer.body.BodyTurning.turning(player) || com.voidreclaimer.flight.ThrusterFlight.keepsAttitude(player)
                ? player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_ROLL) : 0f;
        boolean lagging = heading.degreesTo(new com.voidreclaimer.body.BodyHeading(player.getYRot(), player.getXRot(), roll)) > HEADING_SAME;
        com.voidreclaimer.body.BodyHeading word = lagging ? heading : new com.voidreclaimer.body.BodyHeading(0f, 0f, roll);
        boolean speaking = lagging || roll != 0f;
        // Once a second regardless: the server may have held a word back, and a body stuck against a wall has no change to report.
        if (speaking ? !word.equals(sentHeading) || lagging != sentLagging || player.tickCount % HEADING_AGAIN_TICKS == 0 : sentHeading != null) {
            PacketDistributor.sendToServer(new com.voidreclaimer.network.BodyHeadingPayload(lagging, word.yaw(), word.pitch(), word.roll()));
            sentHeading = speaking ? word : null;
            sentLagging = lagging;
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.FLIGHT_CONTROLLER_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        com.voidreclaimer.flight.WrenchInFlight.noteOnClient(mc.player);
        reportHeading(mc.player);
        reportCrash();
        reportPush();
        // Vanilla's "Move with WASD" tutorial waits for walking input, which thruster flight replaces, so it would
        // never finish. Its later steps (punch a tree, craft planks) don't fit the mod either: end it.
        if (mc.options.tutorialStep != TutorialSteps.NONE && ThrusterFlight.isActive(mc.player)) {
            mc.getTutorial().setStep(TutorialSteps.NONE);
        }
        while (ModKeyMappings.TOGGLE_RCS_LOCK.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.RCS_LOCK));
        }
        while (ModKeyMappings.TOGGLE_THRUSTERS.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
        }
        while (ModKeyMappings.TOGGLE_MATCH_SPEED.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.MATCH_SPEED));
        }
        while (ModKeyMappings.PICK_DAMPENER_FRAME.consumeClick()) {
            // Named to the server, which rules by its own copy; the frame is taken here only from its verdict (DampenerFrameVerdictPayload).
            dev.ryanhcode.sable.sublevel.SubLevel aimed = com.voidreclaimer.flight.DampenerPick.aimed(mc.player);
            java.util.UUID vessel = aimed == null ? null : aimed.getUniqueId();
            PacketDistributor.sendToServer(new com.voidreclaimer.network.PickDampenerFramePayload(java.util.Optional.ofNullable(vessel)));
        }
        while (ModKeyMappings.TOGGLE_MAG_CLAMPS.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.MAG_CLAMPS));
        }
        while (ModKeyMappings.TOGGLE_PARKING_HOLD.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.PARKING_HOLD));
        }
        while (ModKeyMappings.TOGGLE_AIM_STEERING.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.AIM_STEERING));
        }
        while (ModKeyMappings.TOGGLE_DAMPENER.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.DAMPENER));
        }
        while (ModKeyMappings.TOGGLE_SPEED_LIMIT.consumeClick()) {
            toggleSpeedLimit(mc.player);
        }
        while (ModKeyMappings.TOGGLE_CREATIVE_THRUSTERS.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.CREATIVE_THRUSTERS));
        }
    }

    /**
     * The Speed Limit Near Vessels key: switches the limit in the client config, which keeps it, and says so on the action bar. The limit
     * holds back this client's own thrust ({@code flight/InteriorSpeedLimit}); the server hears the switch with the next thruster input
     * ({@link FlightInput#speedLimit}), to charge the limit's braking.
     */
    private static void toggleSpeedLimit(LocalPlayer player) {
        boolean on = !com.voidreclaimer.ClientConfig.SPEED_LIMIT_NEAR_VESSELS.get();
        com.voidreclaimer.ClientConfig.SPEED_LIMIT_NEAR_VESSELS.set(on);
        com.voidreclaimer.ClientConfig.SPEED_LIMIT_NEAR_VESSELS.save();
        player.displayClientMessage(speedLimitMessage(on, com.voidreclaimer.Config.INTERIOR_SPEED_LIMIT.get()), true);
    }

    /** What the action bar says as the key switches the limit {@code on} or off, with the world's limit in blocks a second (0: none). */
    static net.minecraft.network.chat.Component speedLimitMessage(boolean on, double perSecond) {
        if (!on) {
            return net.minecraft.network.chat.Component.translatable("message.void_reclaimer.speed_limit_off");
        }
        return perSecond <= 0.0 ? net.minecraft.network.chat.Component.translatable("message.void_reclaimer.speed_limit_none")
                : net.minecraft.network.chat.Component.translatable("message.void_reclaimer.speed_limit_on", String.format(java.util.Locale.ROOT, "%.1f", perSecond));
    }

    private static void setInput(LocalPlayer player, FlightInput input) {
        if (!player.getData(ModAttachments.FLIGHT_INPUT).equals(input)) {
            player.setData(ModAttachments.FLIGHT_INPUT, input);
            PacketDistributor.sendToServer(new ThrustInputPayload(input));
        }
    }
}
