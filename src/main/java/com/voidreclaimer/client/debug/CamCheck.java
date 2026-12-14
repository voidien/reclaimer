package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.client.camera.FirstPersonCockpit;
import com.voidreclaimer.client.camera.OrbitCamera;
import com.voidreclaimer.client.camera.RollSettle;
import com.voidreclaimer.client.camera.ShipCamera;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.input.ClientFlightRoll;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.CamCheckMath;
import com.voidreclaimer.debug.CamCheckRecording;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.mixin.MouseHandlerInvoker;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.client.camera.HeldCamera;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderData;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

/**
 * {@code /vrclient camcheck <case>[,<case>...]|all|list} (the owner's ask of 2026-12-13): drives the local player for a few seconds with a scripted
 * cursor (through vanilla's cursor callback, {@link MouseHandlerInvoker}, so sensitivity, NeoForge's turn event, the orbit camera and our
 * turn hooks all run as for a real mouse), roll keys, walk keys and the thruster switch (the keys pressed, the switch sent as X sends it),
 * and every frame compares the drawn camera with the view the script should give ({@link CamCheckMath}). The drawn camera is read at the
 * first level render stage of the frame ({@code AFTER_SKY}), after {@code Camera.setup} and every mixin on it have run: what the level
 * is drawn with. Each case writes a CSV and a line to chat and the log ({@code [camcheck]}). Client only; it changes the player's own
 * look, keys and thruster switch, as a player would, and puts the keys, the perspective and the switch back at the end.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CamCheck {
    private static final int WARM_TICKS = 10;
    /** Ticks a case may take to get going (thrusters on, the camera settled) before it is given up. */
    private static final int SETUP_TICKS = 100;
    private static final DateTimeFormatter FOLDER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    /**
     * One stretch of a case: how long, the cursor's turn in degrees a second, the roll key held (-1 left, 1 right), the walk keys, Free
     * Look held (the cursor swings the camera, not the body), whether the thrusters should be on, and whether the walk keys must push
     * nothing.
     */
    record Phase(int ticks, double yawRate, double pitchRate, int roll, boolean forward, boolean left, boolean up, boolean freeLook,
            boolean thrusters, boolean noPush, String command) {
        static Phase cursor(int ticks, double yawRate, double pitchRate) {
            return new Phase(ticks, yawRate, pitchRate, 0, false, false, false, false, true, false, null);
        }

        Phase roll(int axis) {
            return new Phase(ticks, yawRate, pitchRate, axis, forward, left, up, freeLook, thrusters, noPush, command);
        }

        Phase keys(boolean f, boolean l, boolean u) {
            return new Phase(ticks, yawRate, pitchRate, roll, f, l, u, freeLook, thrusters, noPush, command);
        }

        Phase swing() {
            return new Phase(ticks, yawRate, pitchRate, roll, forward, left, up, true, thrusters, noPush, command);
        }

        Phase adrift() {
            return new Phase(ticks, yawRate, pitchRate, roll, forward, left, up, freeLook, false, true, command);
        }

        /** This phase with a server command sent as it starts (a ship's spin, {@code debug shipspin}). */
        Phase send(String serverCommand) {
            return new Phase(ticks, yawRate, pitchRate, roll, forward, left, up, freeLook, thrusters, noPush, serverCommand);
        }
    }

    /**
     * How a case's body is placed: free on thrusters, seated at a Helm, held standing in a ship's frame, or seated in a passenger seat
     * (a Create seat) on a ship. The last two ride a frame: the camera is checked against the view kept still in the frame as Sable draws
     * it ({@code renderPose}), turned only by the cursor.
     */
    enum Seat {
        FREE, HELM, HELD, PASSENGER
    }

    /**
     * A case: its phases, the perspective, and how it starts: on thrusters in open space, or ({@code helm}) seated at a vessel's Helm
     * after its server {@code commands} (the player is op in the test client), sent {@link #COMMAND_GAP} ticks apart; {@code body} a
     * body preset sent first (a sweep's), or null for the body the player has. {@code rate} scales the cursor's turns.
     */
    record Case(String name, String what, boolean thirdPerson, List<Phase> phases, Seat seat, List<String> commands, String body,
            double rate, int gap, List<String> retry, List<String> after) {
        Case(String name, String what, boolean thirdPerson, List<Phase> phases) {
            this(name, what, thirdPerson, phases, Seat.FREE, List.of(), null, 1.0, COMMAND_GAP, List.of(), List.of());
        }

        /** A case aboard a ship: {@code commands} sent {@code gap} ticks apart, then {@code retry} until the body is placed, {@code after} at the end. */
        static Case aboard(String name, String what, Seat seat, List<Phase> phases, List<String> commands, int gap, List<String> retry,
                List<String> after) {
            return new Case(name, what, false, phases, seat, commands, null, 1.0, gap, retry, after);
        }

        boolean helm() {
            return seat == Seat.HELM;
        }

        /** Held in a ship's frame or in its passenger seat: the camera is checked against the frame as drawn. */
        boolean riding() {
            return seat == Seat.HELD || seat == Seat.PASSENGER;
        }

        boolean aboard() {
            return seat != Seat.FREE;
        }

        /** This case for a sweep: with {@code body}, in first or third person, the cursor {@code rate} times as fast. */
        Case variant(String body, boolean third, double rate) {
            List<String> sent = new ArrayList<>();
            sent.add("void_reclaimer body preset @s " + body);
            sent.addAll(commands);
            String label = String.format(Locale.ROOT, "%s/%s/%s/x%s", name, body, third ? "3p" : "1p", rate == 1.0 ? "1" : String.valueOf(rate));
            return new Case(label, what, third || name.equals("orbit"), phases, seat, sent, body, rate, gap, retry, after);
        }
    }

    /** Ticks between a case's server commands: a scene is built and its ship settled before the next. */
    private static final int COMMAND_GAP = 60;
    /** Ticks a case aboard a ship may take, after its last command, to get going: the scene built, the seat taken or the body held. */
    private static final int ABOARD_SETUP_TICKS = 600;
    /** Ticks between the commands of one round of a case's retry. */
    private static final int RETRY_STEP = 5;
    /** Ticks a body must be placed (seated, or held and standing) on end before its case starts. */
    private static final int PLACED_TICKS = 20;
    /** Ticks a body held by a case's retry may fall before it is let go and the retry sent again. */
    private static final int FALL_TICKS = 30;
    /** The most a body may stand, blocks, to fit in the ring scene: its floor is three blocks across between its kerbs' planes. */
    private static final double RING_ROOM = 2.5;
    private static final String VR = "void_reclaimer ";
    /** A sweep's bodies, perspectives and cursor rates. */
    private static final List<String> SWEEP_BODIES = List.of("drone", "titan");
    private static final List<Double> SWEEP_RATES = List.of(0.5, 1.0, 2.0);

    private static final Map<String, Case> CASES = new LinkedHashMap<>();

    static {
        add(new Case("turn", "cursor sweeps on thrusters: yaw, pitch over the top, both", false, List.of(
                Phase.cursor(40, 45, 0), Phase.cursor(60, 0, 45), Phase.cursor(40, -40, -30))));
        add(new Case("roll", "roll keys on thrusters, then the cursor turns about the rolled axes", false, List.of(
                Phase.cursor(30, 0, 0).roll(1), Phase.cursor(40, 40, 0), Phase.cursor(40, 0, 40), Phase.cursor(20, 0, 0).roll(-1))));
        add(new Case("fly", "thrust forward, strafe and up while the cursor turns: the camera rides the eyes", false, List.of(
                Phase.cursor(40, 30, 0).keys(true, false, false), Phase.cursor(40, 0, 20).keys(false, true, false),
                Phase.cursor(40, -30, 0).keys(false, false, true))));
        add(new Case("adrift", "rolled, thrusters off in zero-G: roll kept, cursor about the rolled axes, walk keys push nothing", false, List.of(
                Phase.cursor(30, 0, 0).roll(1), Phase.cursor(30, 0, 0).adrift(), Phase.cursor(40, 40, 0).adrift(),
                Phase.cursor(40, 0, 0).keys(true, false, false).adrift())));
        add(new Case("orbit", "third person: the cursor turns the body, then Free Look swings the camera round it, then thrust", true, List.of(
                Phase.cursor(40, 40, 0), Phase.cursor(40, 60, 15).swing(), Phase.cursor(40, 0, 0).swing().keys(true, false, false),
                Phase.cursor(30, 0, 0))));
        add(new Case("freelook-rolled", "rolled on thrusters, then Free Look swings the view sideways and up: along the screen's own axes,"
                + " not the world's (known issue L18), then let go and eased back", false, List.of(
                Phase.cursor(30, 0, 0).roll(1), Phase.cursor(40, 60, 0).swing(), Phase.cursor(40, 0, -30).swing(), Phase.cursor(40, 0, 0))));
        add(Case.aboard("helm", "seated at scene ship's Helm: roll the vessel with the roll keys, the cursor turning while rolled", Seat.HELM,
                List.of(Phase.cursor(40, 0, 0).roll(1), Phase.cursor(40, 30, 0), Phase.cursor(40, 0, 20).roll(-1), Phase.cursor(30, 0, 0)),
                List.of(VR + "scene ship", VR + "debug shiplevel", VR + "debug sit"), COMMAND_GAP, List.of(VR + "debug sit"), List.of("ride @s dismount")));
        // The held-frame cases (camcheck-held): the frame turns under the body, which should see it still, turning only by the cursor.
        add(Case.aboard("ship-spin", "held standing on scene ship's deck while the ship yaws, then rolls, then both with the cursor turning",
                Seat.HELD, List.of(Phase.cursor(50, 0, 0).send(VR + "debug shipspin 0 30 0"), Phase.cursor(60, 0, 0).send(VR + "debug shipspin 25 0 0"),
                        Phase.cursor(40, 30, 0).send(VR + "debug shipspin 0 20 20"), Phase.cursor(40, 0, 0).send(VR + "debug shipspin 0 0 0")),
                List.of(VR + "scene ship", VR + "debug shiplevel"), COMMAND_GAP, List.of(VR + "debug sit", "ride @s dismount", VR + "debug hold @s"),
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", VR + "debug hold @s release")));
        // The moments a frame takes the body and lets it go (camcheck-board-leave): held on a deck rolled 15°, let go, then held again.
        add(Case.aboard("board-leave", "held standing on scene ship's deck, the deck rolled 15° and stopped, then let go adrift and held"
                + " again: the camera eases, never jumps", Seat.HELD,
                List.of(Phase.cursor(30, 0, 0), Phase.cursor(30, 0, 0).send(VR + "debug shipspin 30 0 0"),
                        Phase.cursor(30, 0, 0).send(VR + "debug shipspin 0 0 0"), Phase.cursor(50, 0, 0).send(VR + "debug hold @s release"),
                        Phase.cursor(60, 0, 0).send(VR + "debug hold @s"), Phase.cursor(30, 0, 0)),
                List.of(VR + "scene ship", VR + "debug shiplevel"), COMMAND_GAP, List.of(VR + "debug sit", "ride @s dismount", VR + "debug hold @s"),
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", VR + "debug hold @s release")));
        // The same let-go from a park (n1213c-idea-camcheck-parked): a Titan parked on the deck (debug hold @s park, the hold rule's
        // own park of a big body, heading kept), let go adrift and parked again, so the parked let-go (L46) and the eye ease are checked
        // in one run. The Titan is set by its commands and the Drone put back after; a sweep runs it on the Titan only.
        add(Case.aboard("board-leave-parked", "a Titan parked on scene ship's deck, the deck rolled 15° and stopped, then let go adrift"
                + " and parked again: the camera eases, never jumps", Seat.HELD,
                List.of(Phase.cursor(30, 0, 0), Phase.cursor(30, 0, 0).send(VR + "debug shipspin 30 0 0"),
                        Phase.cursor(30, 0, 0).send(VR + "debug shipspin 0 0 0"), Phase.cursor(50, 0, 0).send(VR + "debug hold @s release"),
                        Phase.cursor(60, 0, 0).send(VR + "debug hold @s park"), Phase.cursor(30, 0, 0)),
                List.of(VR + "body preset @s titan", VR + "scene ship", VR + "debug shiplevel"), COMMAND_GAP,
                List.of(VR + "debug sit", "ride @s dismount", VR + "debug hold @s park"),
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", VR + "debug hold @s release", VR + "body preset @s drone")));
        // A frame that moves without turning (camcheck-moving-deck): the camera must ride with the deck or the seat, no lag, no jitter.
        add(Case.aboard("moving-deck", "held standing on scene ship's deck while the ship moves fast without turning: south, then the"
                + " cursor turning, then up and across, then stopped", Seat.HELD,
                List.of(Phase.cursor(50, 0, 0).send(VR + "debug shipspeed 0 0 20"), Phase.cursor(40, 30, 0),
                        Phase.cursor(50, 0, 0).send(VR + "debug shipspeed 25 15 -20"), Phase.cursor(40, 0, 0).send(VR + "debug shipspeed 0 0 0")),
                List.of(VR + "scene ship", VR + "debug shiplevel"), COMMAND_GAP, List.of(VR + "debug sit", "ride @s dismount", VR + "debug hold @s"),
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", VR + "debug hold @s release")));
        // No cursor turn while seated: a seated view's turn is the seat's (vanilla's passenger turn), which the check does not follow,
        // as in seated.
        // Each move is matched by one back, so the vessel ends where it started: `scene base` keeps a vessel it finds, so one left 150
        // blocks off had every later seated case find no seat (the camera hunt's sweep, 2026-12-13).
        add(Case.aboard("moving-seat", "seated in scene base's vessel's passenger seat while the vessel moves fast without turning, out"
                + " and back, then stopped", Seat.PASSENGER,
                List.of(Phase.cursor(45, 0, 0).send(VR + "debug shipspeed 0 0 20"), Phase.cursor(45, 0, 0).send(VR + "debug shipspeed 0 0 -20"),
                        Phase.cursor(40, 0, 0).send(VR + "debug shipspeed -25 15 0"), Phase.cursor(40, 0, 0).send(VR + "debug shipspeed 25 -15 0"),
                        Phase.cursor(30, 0, 0).send(VR + "debug shipspeed 0 0 0")),
                List.of(VR + "scene base", VR + "debug dock off", VR + "debug sit seat"), 100, List.of(VR + "debug sit seat"),
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", "ride @s dismount")));
        // A lap round a rock in its own point field, held in the world's frame (camcheck-asteroid-lap, known issue L226): the client's
        // keepLook across each edge. No expected view is known on the curve, so every frame is checked for jumps, and the edges crossed.
        add(Case.aboard("asteroid-lap", "walking a lap round a rock seven blocks across in a point field, held in the world's frame: the"
                + " camera never hitches at an edge (known issue L226)", Seat.HELD,
                List.of(Phase.cursor(20, 0, 0), Phase.cursor(240, 0, 0).keys(true, false, false), Phase.cursor(20, 0, 0)),
                // Let go well above the rock, out of its field, so the next case is in open space (a third-person camera by the rock is pulled in).
                rockCommands(), 40, List.of(), List.of(VR + "debug hold @s release",
                        rockLeave())));
        add(Case.aboard("ring", "held by spin on the floor of scene ring as it turns (52°/s), still, then the cursor turning", Seat.HELD,
                List.of(Phase.cursor(60, 0, 0), Phase.cursor(40, 30, 0), Phase.cursor(40, 0, 0)),
                // Into the ring's plane 30 blocks south of its axis: with thrusters off its spin takes the body to the rim. By the scene's own
                // spot, not from where the scene puts the player: one already there is not moved again.
                List.of(VR + "scene ring", ringStart()), 100, List.of(), List.of(VR + "debug hold @s release")));
        add(Case.aboard("orbit-hole", "held standing on a deck orbiting the nearest real black hole (scene orbit hole aboard 64 stand), the cursor turning, then the deck rolled",
                Seat.HELD, List.of(Phase.cursor(50, 0, 0), Phase.cursor(40, 30, 0), Phase.cursor(60, 0, 0).send(VR + "debug shipspin 20 0 0"),
                        Phase.cursor(40, 0, 0).send(VR + "debug shipspin 0 0 0")),
                // Left standing on the deck at the end, in its orbit: let go there, the hole's pull would take the body.
                List.of(VR + "scene orbit hole aboard 64 stand"), COMMAND_GAP, List.of(), List.of(VR + "debug shipspin 0 0 0")));
        add(Case.aboard("seated", "seated in scene base's vessel's passenger seat (not the Helm) while the vessel yaws, then rolls",
                Seat.PASSENGER, List.of(Phase.cursor(60, 0, 0).send(VR + "debug shipspin 0 25 0"), Phase.cursor(60, 0, 0).send(VR + "debug shipspin 20 0 0"),
                        Phase.cursor(40, 0, 0).send(VR + "debug shipspin 0 0 0")),
                List.of(VR + "scene base", VR + "debug dock off", VR + "debug sit seat"), 100, List.of(VR + "debug sit seat"),
                // Stopped still before leaving, so the next run finds the vessel within the seat's reach.
                List.of(VR + "debug shipspin 0 0 0", VR + "debug shipspeed 0 0 0", "ride @s dismount")));
    }

    /** The command that puts the body in the ring scene's plane, 30 blocks south of its axis. */
    private static String ringStart() {
        Vec3 at = Vec3.atCenterOf(TestScenes.origin(TestScenes.Scene.RING)).add(0.0, 0.0, 30.0);
        return String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", at.x, at.y, at.z);
    }

    /** The asteroid-lap rock's middle: far from every scene, so nothing else is near it. */
    private static final int ROCK_X = 26000;
    private static final int ROCK_Y = 200;
    private static final int ROCK_Z = 26000;
    /** The most a body may stand, blocks, to walk a lap round the rock, seven blocks across. */
    private static final double ROCK_ROOM = 2.5;

    /**
     * The asteroid-lap's setup: there first (so its chunks load), the space round it cleared, a stone cube seven blocks across, a Gravity
     * Generator pulling to itself at its heart on an endless FE source, then the body on top looking east, as the lap GameTest has it
     * ({@code HeldWorldGameTests.aPlayerWalkingRoundAnAsteroidKeepsItsLook}).
     */
    private static List<String> rockCommands() {
        int x = ROCK_X;
        int y = ROCK_Y;
        int z = ROCK_Z;
        return List.of(
                String.format(Locale.ROOT, "tp @s %d.5 %d.2 %d.5 -90 0", x, y + 10, z),
                String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", x - 8, y - 8, z - 8, x + 8, y + 8, z + 8),
                String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", x - 3, y - 3, z - 3, x + 3, y + 3, z + 3),
                String.format(Locale.ROOT, "setblock %d %d %d createaddition:creative_energy", x, y - 1, z),
                String.format(Locale.ROOT, "setblock %d %d %d void_reclaimer:gravity_generator[facing=up]{mode:\"point\",radius:10,energy:100000,on:1b}",
                        x, y, z),
                String.format(Locale.ROOT, "tp @s %d.5 %d.0 %d.5 -90 0", x, y + 4, z));
    }

    /** The asteroid-lap's last command: 40 blocks over the rock, out of its field. */
    private static String rockLeave() {
        return String.format(Locale.ROOT, "tp @s %d.5 %d.0 %d.5", ROCK_X, ROCK_Y + 40, ROCK_Z);
    }

    /** Whether a case lets its body go and takes it again on purpose: its frames are checked for jumps all through. */
    private static boolean letsGo(Case c) {
        return c.name().startsWith("board-leave");
    }

    /** Whether a case has no expected view to check against, only jumps (a lap round a rock, where the view turns over each edge). */
    private static boolean jumpsOnly(Case c) {
        return c.name().startsWith("asteroid-lap");
    }

    private static void add(Case c) {
        CASES.put(c.name(), c);
    }

    private static final Deque<Case> QUEUE = new ArrayDeque<>();
    /** The recordings of queued replay cases. */
    private static final Map<Case, CamCheckRecording> REPLAYS = new java.util.IdentityHashMap<>();
    private static final List<String> RESULTS = new ArrayList<>();
    private static Path folder;
    private static Run run;

    /** A case being run. */
    private static final class Run {
        final Case c;
        int stage;
        int ticks;
        int phase;
        int phaseTick;
        boolean toggled;
        boolean thrustersOffSent;
        boolean creativeSent;
        CameraType before;
        CamCheckMath.Expected expected;
        final CamCheckMath.Tally tally = new CamCheckMath.Tally();
        BufferedWriter csv;
        double distance = -1.0;
        long startNanos;
        long lastFrame;
        int frames;
        Vec3 pushFrom = Vec3.ZERO;
        boolean jumpOk = true;
        /** The warm-up's last frame drew the body's own view: no roll still easing in from an earlier case. */
        boolean settled;
        double pendingYaw;
        double pendingPitch;
        final List<String> notes = new ArrayList<>();
        final CamCheckMath.RollTrack rolls = new CamCheckMath.RollTrack();
        int sent;
        /** A big body's craft mouse turn caps the view: the camera is checked against the body's own view, not the cursor's turn. */
        boolean crafted;
        boolean cockpitNoted;
        /** Ticks on end the body has been placed aboard (seated, or held and standing). */
        int placed;
        /** Ticks on end the body has been held with no look in its frame (a parked big body). */
        int lookless;
        /** Ticks on end the body has been held and not standing (falling to the deck, or past it). */
        int falling;
        /** What the wait to be placed aboard saw, for an ABORTED line. */
        final CamCheckMath.SetupWatch watch = new CamCheckMath.SetupWatch();
        /** The nearest and farthest a third-person camera aboard stood behind the eyes. */
        double nearest = Double.MAX_VALUE;
        double farthest;
        /** A frame-riding case's frame, once its first frame is drawn. */
        Ride ride;
        /** The ship whose hull is read as Sable draws it, and where {@code renderPose} put it this frame at {@code AFTER_SKY}. */
        ClientSubLevel hullShip;
        Quaterniond hullTurn;
        Vec3 hullPoint;
        final CamCheckMath.HullGap hull = new CamCheckMath.HullGap();
        /** The frame-to-frame jumps over the whole case, held or not: in a case that lets the body go and takes it again. */
        final CamCheckMath.Jumps jumps = new CamCheckMath.Jumps(RollSettle.DEGREES_PER_SECOND);
        long jumpFrame;
        /** The faces of the frame the body stood on, in turn (a lap's edges). */
        final List<Direction> faces = new ArrayList<>();

        /** A replayed recording ({@code camcheck replay}): its cursor moves played by time, its keys by tick; null for a scripted case. */
        CamCheckRecording replay;
        /** The recording's time the cursor has been played to, ms. */
        double replayMs;

        Run(Case c) {
            this.c = c;
        }

        Phase phase() {
            return c.phases().get(Math.min(phase, c.phases().size() - 1));
        }
    }

    /**
     * The frame a held or seated body rides, as it stood at the case's first frame: the view and eyes in the frame's own coordinates,
     * which should stay put as the frame turns, the cursor's turns aside.
     */
    private static final class Ride {
        ClientSubLevel ship;
        Quaterniond start;
        double turned;
        Vec3 localEye;
        /** Held: the basis and look the body's look is measured in. */
        FrameLook.Basis basis;
        FrameLook.Angles look;
        /** Seated: the view's forward in the frame. */
        Vec3 localForward;
    }

    private CamCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("camcheck").then(Commands.argument("case", StringArgumentType.greedyString())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
                .executes(c -> start(c.getSource(), StringArgumentType.getString(c, "case"))));
    }

    private static List<String> names() {
        List<String> names = new ArrayList<>(CASES.keySet());
        names.add("all");
        names.add("list");
        names.add("record start");
        names.add("record stop");
        names.add("replay");
        CamCheckRecorder.names().forEach(n -> names.add("replay " + n));
        return names;
    }

    private static int start(CommandSourceStack source, String which) {
        if (which.equals("record") || which.startsWith("record ")) {
            return CamCheckRecorder.command(source, which.substring("record".length()).trim(), run != null || !QUEUE.isEmpty());
        }
        if (which.startsWith("replay")) {
            return replay(source, which.substring("replay".length()).trim());
        }
        if ("list".equals(which)) {
            CASES.values().forEach(c -> source.sendSuccess(() -> Component.literal(c.name() + ": " + c.what()), false));
            return CASES.size();
        }
        if (run != null || !QUEUE.isEmpty()) {
            source.sendFailure(Component.literal("A camera check is already running."));
            return 0;
        }
        if (CamCheckRecorder.recording()) {
            source.sendFailure(Component.literal("A camcheck recording is running: /vrclient camcheck record stop first."));
            return 0;
        }
        List<Case> cases = new ArrayList<>();
        // A sweep's body for each case picked, by CASE@BODY (n1213c-idea-sweep-filter); null for every body.
        List<String> bodies = new ArrayList<>();
        boolean sweep = which.startsWith("sweep");
        if (sweep) {
            which = which.substring("sweep".length()).trim();
            if (which.isEmpty()) {
                which = "all";
            }
        }
        for (String entry : which.split(",")) {
            int at = entry.indexOf('@');
            String name = at < 0 ? entry : entry.substring(0, at);
            String body = at < 0 ? null : entry.substring(at + 1);
            if (body != null && (!sweep || !SWEEP_BODIES.contains(body))) {
                source.sendFailure(Component.literal("CASE@BODY picks one body of a sweep (/vrclient camcheck sweep " + entry
                        + "), with a body of " + String.join(", ", SWEEP_BODIES) + "."));
                return 0;
            }
            if ("all".equals(name)) {
                for (Case c : CASES.values()) {
                    cases.add(c);
                    bodies.add(body);
                }
            } else if (CASES.containsKey(name)) {
                cases.add(CASES.get(name));
                bodies.add(body);
            } else {
                source.sendFailure(Component.literal("No camera check case " + name + "; /vrclient camcheck list names them."));
                return 0;
            }
        }
        folder = Minecraft.getInstance().gameDirectory.toPath().resolve("void_reclaimer").resolve("camcheck")
                .resolve(LocalDateTime.now().format(FOLDER));
        RESULTS.clear();
        if (sweep) {
            List<Case> swept = new ArrayList<>();
            for (int i = 0; i < cases.size(); i++) {
                Case c = cases.get(i);
                for (String body : bodies.get(i) == null ? SWEEP_BODIES : List.of(bodies.get(i))) {
                    for (boolean third : List.of(false, true)) {
                        if (c.name().equals("orbit") && !third) {
                            continue;
                        }
                        if (c.name().equals("board-leave-parked") && !body.equals("titan")) {
                            continue;
                        }
                        for (double rate : SWEEP_RATES) {
                            swept.add(c.variant(body, third, rate));
                        }
                    }
                }
            }
            cases.clear();
            cases.addAll(swept);
        }
        QUEUE.addAll(cases);
        source.sendSuccess(() -> Component.literal("Camera check: " + cases.size() + " case(s), hands off the mouse and keys; CSVs in "
                + folder), false);
        return cases.size();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onTickStart(ClientTickEvent.Pre event) {
        long started = FrameCost.start();
        tickStart(event);
        FrameCost.end(FrameCost.CAM_CHECK_TICK_START, started);
    }

    private static void tickStart(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null && mc.screen instanceof DeathScreen && (run != null || !QUEUE.isEmpty())) {
            // A case that kills the body (the ring's rim in survival) would stall the rest behind the death screen: the case says so,
            // the body comes back as the screen's button brings it, and the next case's own setup puts it where it needs to be.
            if (run != null) {
                finish(mc, "the body died during the case (" + (run.stage == 0 ? "in its setup" : "after its setup") + "): respawned, and the"
                        + " run goes on");
            }
            player.respawn();
            mc.setScreen(null);
            return;
        }
        if (run == null) {
            if (QUEUE.isEmpty() || player == null || mc.screen != null) {
                return;
            }
            run = new Run(QUEUE.poll());
            run.replay = REPLAYS.remove(run.c);
            run.before = mc.options.getCameraType();
            mc.options.setCameraType(run.c.thirdPerson() ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        }
        if (player == null) {
            finish(mc, "no player");
            QUEUE.clear();
            return;
        }
        if (mc.screen != null) {
            finish(mc, "a screen opened");
            return;
        }
        Run r = run;
        r.ticks++;
        switch (r.stage) {
            case 0 -> setup(mc, player, r);
            case 1 -> warm(mc, player, r);
            default -> drive(mc, player, r);
        }
    }

    /** Thrusters on (and the creative switch, in creative), then on to the warm-up. */
    private static void setup(Minecraft mc, LocalPlayer player, Run r) {
        release(mc);
        if (r.sent < r.c.commands().size()) {
            if (r.ticks >= 1 + r.sent * r.c.gap()) {
                player.connection.sendCommand(r.c.commands().get(r.sent++));
            }
            return;
        }
        if (r.c.aboard()) {
            int since = r.ticks - r.sent * r.c.gap();
            if (r.c.seat() == Seat.HELD && !ThrusterFlight.switchedOff(player) && !r.thrustersOffSent) {
                // A held body with its thrusters on flies in the world: off, it walks in its frame (Holds.walksInFrame).
                PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
                r.thrustersOffSent = true;
                r.toggled = true;
            }
            Hold hold = Holds.of(player);
            r.lookless = hold != null && hold.look == null ? r.lookless + 1 : 0;
            r.falling = hold != null && !hold.grounded ? r.falling + 1 : 0;
            if (r.falling > FALL_TICKS && !r.c.retry().isEmpty()) {
                // Held where no deck lies under it (a dismount beside the ship): it would fall through the frame for good. Let go, try again.
                player.connection.sendCommand(VR + "debug hold @s release");
                r.falling = 0;
            }
            r.placed = placed(r.c.seat(), player) ? r.placed + 1 : 0;
            if (since >= 0) {
                r.watch.tick(hold != null, hold != null && hold.grounded, hold != null && hold.look != null, player.isPassenger(), seen(mc, player));
            }
            if (jumpsOnly(r.c) && hold != null && hold.look == null) {
                // A body held in the world's frame takes its look at its first mouse turn (Holds.turnLook): a pixel's.
                moveCursor(mc, 1.0, 0.0);
            }
            if (jumpsOnly(r.c) && r.c.thirdPerson()) {
                // Vanilla pulls a third-person camera in front of any block behind it, at once: on a rock seven blocks across it is in
                // front of the rock's blocks at every edge, which says nothing of the hold's own camera (the camera hunt's sweep).
                finish(mc, null, "a third-person camera is pulled in by the rock's own blocks at every edge (vanilla's), so only first person checks the lap");
            } else if (jumpsOnly(r.c) && player.getBbHeight() > ROCK_ROOM) {
                finish(mc, null, String.format(Locale.ROOT, "a body %.1f blocks tall has no room to walk round a rock seven blocks across"
                        + " (room for %.1f)", player.getBbHeight(), ROCK_ROOM));
            } else if (r.c.name().startsWith("ring") && player.getBbHeight() > RING_ROOM) {
                finish(mc, null, String.format(Locale.ROOT, "a body %.1f blocks tall has no room in the ring, which is 3 blocks deep (room for %.1f)",
                        player.getBbHeight(), RING_ROOM));
            } else if (r.lookless > 2 * PLACED_TICKS) {
                finish(mc, null, "held with no look in its frame (a parked big body, or a flyer): its view is the world's by design");
            } else if (r.placed >= PLACED_TICKS && since >= 0) {
                r.stage = 1;
                r.ticks = 0;
            } else if (since > ABOARD_SETUP_TICKS) {
                finish(mc, switch (r.c.seat()) {
                    case HELM -> "never seated at a Helm (the scene or debug sit failed?)" + r.watch.words("a seat at a Helm");
                    case PASSENGER -> "never seated in a passenger seat (the scene or debug sit seat failed?)"
                            + r.watch.words("a passenger seat, not a Helm's");
                    default -> "never held standing in a frame (the scene, the hold or the spin's pull failed?)"
                            + r.watch.words("held, standing, with a look, not riding");
                });
            } else if (since >= 0 && unplaced(r.c.seat(), player)) {
                // A scene is built once the chunks round it load, seconds on: the retry again until it takes, a round each gap.
                int step = since % r.c.gap();
                if (step % RETRY_STEP == 0 && step / RETRY_STEP < r.c.retry().size()) {
                    player.connection.sendCommand(r.c.retry().get(step / RETRY_STEP));
                }
            }
            return;
        }
        if (ThrusterFlight.switchedOff(player) && !r.thrustersOffSent) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
            r.thrustersOffSent = true;
            r.toggled = true;
        }
        if (player.isCreative() && !player.getData(ModAttachments.FLIGHT_SETTINGS).creativeThrusters() && !r.creativeSent) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.CREATIVE_THRUSTERS));
            r.creativeSent = true;
        }
        if (ThrusterFlight.isActive(player)) {
            r.stage = 1;
            r.ticks = 0;
        } else if (r.ticks > SETUP_TICKS + r.sent * COMMAND_GAP) {
            finish(mc, "the thrusters never came on (held, seated or out of zero-G?)");
        }
    }

    /** Whether the body is where a case aboard wants it: at a Helm, held and standing, or in a seat that is not a Helm's. */
    private static boolean placed(Seat seat, LocalPlayer player) {
        return switch (seat) {
            case HELM -> ClientPilotController.seat(player) != null;
            case HELD -> Holds.of(player) instanceof Hold hold && hold.grounded && hold.look != null && !player.isPassenger();
            case PASSENGER -> player.isPassenger() && !(player.getVehicle() instanceof HelmSeat);
            case FREE -> true;
        };
    }

    /**
     * Where the body was, as an aborted case's line says it: its height, place and thrusters, what holds it (the frame's up and whether
     * that frame is a ship or the world), what it rides, and the nearest ship this client knows, how far off and how far its up is tilted.
     */
    private static String seen(Minecraft mc, LocalPlayer player) {
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "a body %.1f b tall at (%.1f, %.1f, %.1f), thrusters %s",
                player.getBbHeight(), player.getX(), player.getY(), player.getZ(), ThrusterFlight.switchedOff(player) ? "off" : "on"));
        Hold hold = Holds.of(player);
        b.append(hold == null ? ", not held"
                : String.format(Locale.ROOT, ", held by %s, up %s, %s, %s", Holds.isWorld(hold.ship) ? "the world" : "a ship", hold.up,
                        hold.grounded ? "standing" : "not standing", hold.look != null ? "a look" : "no look"));
        if (player.getVehicle() != null) {
            b.append(", riding ").append(player.getVehicle().getClass().getSimpleName());
        }
        if (mc.level != null) {
            ClientSubLevel nearest = null;
            double best = Double.MAX_VALUE;
            var ships = SubLevelContainer.getContainer(mc.level);
            if (ships != null) {
                for (var ship : ships.getAllSubLevels()) {
                    var at = ship.logicalPose().position();
                    double d = player.position().distanceTo(new Vec3(at.x(), at.y(), at.z()));
                    if (ship instanceof ClientSubLevel client && d < best) {
                        best = d;
                        nearest = client;
                    }
                }
            }
            if (nearest == null) {
                b.append(", no ship known");
            } else {
                Vector3d up = nearest.logicalPose().orientation().transform(new Vector3d(0, 1, 0));
                b.append(String.format(Locale.ROOT, ", nearest ship %.1f b off, its up %.0f° off the world's", best,
                        Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, up.y))))));
            }
        }
        return b.toString();
    }

    /** Whether nothing has placed the body yet, so the retry is sent: a body held but still falling to the deck is left to land. */
    private static boolean unplaced(Seat seat, LocalPlayer player) {
        return seat == Seat.HELD ? Holds.of(player) == null : !placed(seat, player);
    }

    /** Level, still and unrolled, the cursor's first move used up, for a few ticks. */
    private static void warm(Minecraft mc, LocalPlayer player, Run r) {
        release(mc);
        if (r.c.aboard()) {
            // The vessel's own attitude is the reference aboard: nothing to level or settle.
            r.settled = true;
        } else {
            player.setXRot(0f);
            player.xRotO = 0f;
            player.setData(ModAttachments.FLIGHT_ROLL, 0f);
            player.setDeltaMovement(Vec3.ZERO);
        }
        moveCursor(mc, 0.0, 0.0);
        if (r.ticks >= WARM_TICKS && r.settled) {
            r.stage = 2;
            r.expected = new CamCheckMath.Expected(new FlightAttitude(player.getYRot(), player.getXRot(),
                    player.getData(ModAttachments.FLIGHT_ROLL)));
            r.startNanos = System.nanoTime();
            if (!mc.isWindowActive()) {
                r.notes.add("the window isn't active: vanilla drops cursor moves");
            }
            double rate = BodyTurning.degreesPerTick(player);
            if (ClientConfig.CRAFT_MOUSE_TURN.get() && !Double.isInfinite(rate)) {
                r.crafted = true;
                r.notes.add(String.format(Locale.ROOT, "craft mouse turn on (the view turns at most %.1f°/tick): checked against the body's own"
                        + " view, not the cursor", rate));
            }
            try {
                Files.createDirectories(folder);
                r.csv = Files.newBufferedWriter(folder.resolve(r.c.name().replace('/', '_') + ".csv"));
                r.csv.write(CamCheckMath.CSV_HEADER);
                r.csv.newLine();
            } catch (IOException e) {
                r.notes.add("no CSV: " + e.getMessage());
            }
            r.phaseTick = 0;
            drive(mc, player, r);
        } else if (r.ticks > SETUP_TICKS) {
            finish(mc, "the camera never settled on the body's view before the start");
        }
    }

    private static void drive(Minecraft mc, LocalPlayer player, Run r) {
        Phase p = r.phase();
        if (r.phaseTick == 0) {
            if (p.command() != null) {
                player.connection.sendCommand(p.command());
            }
            if (!r.c.aboard() && p.thrusters() == ThrusterFlight.switchedOff(player)) {
                PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
                r.toggled = !r.toggled;
            }
            r.pushFrom = player.getDeltaMovement();
        }
        mc.options.keyUp.setDown(p.forward());
        mc.options.keyLeft.setDown(p.left());
        mc.options.keyJump.setDown(p.up());
        if (r.replay != null) {
            // The keys no scripted case presses: back, right and down, as recorded.
            int keys = r.replay.keysAt(r.phase);
            mc.options.keyDown.setDown((keys & CamCheckRecording.BACK) != 0);
            mc.options.keyRight.setDown((keys & CamCheckRecording.RIGHT) != 0);
            mc.options.keyShift.setDown((keys & CamCheckRecording.DOWN) != 0);
        }
        ModKeyMappings.FLY_ROLL_RIGHT.setDown(!r.c.helm() && p.roll() > 0);
        ModKeyMappings.FLY_ROLL_LEFT.setDown(!r.c.helm() && p.roll() < 0);
        ModKeyMappings.ROLL_RIGHT.setDown(r.c.helm() && p.roll() > 0);
        ModKeyMappings.ROLL_LEFT.setDown(r.c.helm() && p.roll() < 0);
        ModKeyMappings.FLY_FREE_LOOK.setDown(p.freeLook());
    }

    @SubscribeEvent
    static void onTickEnd(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tickEnd(event);
        FrameCost.end(FrameCost.CAM_CHECK_TICK_END, started);
    }

    private static void tickEnd(ClientTickEvent.Post event) {
        CamCheckRecorder.tick();
        Run r = run;
        LocalPlayer player = Minecraft.getInstance().player;
        if (r == null || r.stage != 2 || player == null) {
            return;
        }
        Phase p = r.phase();
        boolean rolled = !r.c.helm() && p.roll() != 0 && ThrusterFlight.isActive(player);
        r.expected.tick(rolled ? p.roll() * ThrusterFlight.rollPerTick(player) : 0.0);
        if (p.noPush() && (p.forward() || p.left() || p.up())) {
            r.tally.notePush(player.getDeltaMovement().subtract(r.pushFrom).length() * 20.0);
        }
        if (++r.phaseTick >= p.ticks()) {
            r.phaseTick = 0;
            if (++r.phase >= r.c.phases().size()) {
                finish(Minecraft.getInstance(), null);
            }
        }
    }

    /** Every frame: the drawn camera against the expected one, then this frame's cursor move. */
    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.CAM_CHECK_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            CamCheckRecorder.frame();
        }
        Run r = run;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (r != null && r.stage == 2 && event.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            readHull(r, event.getCamera());
            return;
        }
        if (r == null || r.stage == 0 || player == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Camera camera = event.getCamera();
        if (r.stage == 1 && !r.c.aboard()) {
            FlightAttitude.Basis body = new FlightAttitude(player.getYRot(), player.getXRot(), player.getData(ModAttachments.FLIGHT_ROLL))
                    .basis();
            r.settled = CamCheckMath.degreesBetween(body.up(), new Vec3(camera.getUpVector())) < 0.1
                    && CamCheckMath.degreesBetween(body.forward(), new Vec3(camera.getLookVector())) < 0.1;
            return;
        }
        if (r.stage == 1) {
            return;
        }
        float partial = camera.getPartialTickTime();
        Phase p = r.phase();
        Vec3 forward = new Vec3(camera.getLookVector());
        Vec3 up = new Vec3(camera.getUpVector());
        Vec3 at = camera.getPosition();
        double vesselRoll = Double.NaN;
        CamCheckMath.Frame frame;
        boolean tallied = true;
        if (r.c.helm()) {
            Vec3[] vessel = vesselAxes(mc, player, partial, forward);
            if (vessel == null) {
                return;
            }
            noteHull(r, helmShip(mc, player), partial);
            Vec3 eye = player.getEyePosition(partial).add(ShipCamera.seatGap(player, partial));
            vesselRoll = CamCheckMath.angles(vessel[0], vessel[1]).roll();
            r.rolls.add(vesselRoll, CamCheckMath.angles(forward, up).roll());
            Vec3 expectedPos = r.c.thirdPerson() ? behindAboard(r, eye, vessel[0], at) : cockpit(r, player, eye, at);
            frame = new CamCheckMath.Frame(vessel[0], vessel[1], expectedPos, forward, up, at);
        } else if (r.c.riding()) {
            if (letsGo(r.c) || jumpsOnly(r.c)) {
                long drawn = System.nanoTime();
                r.jumps.add(forward, up, at, player.getPosition(partial), player.getEyeHeight(),
                        r.jumpFrame == 0L ? 0.0 : (drawn - r.jumpFrame) / 1.0e9);
                r.jumpFrame = drawn;
            }
            if (jumpsOnly(r.c)) {
                Hold hold = Holds.of(player);
                if (hold != null && (r.faces.isEmpty() || r.faces.get(r.faces.size() - 1) != hold.up)) {
                    r.faces.add(hold.up);
                }
            }
            frame = jumpsOnly(r.c) ? null : rideFrame(r, mc, player, partial, forward, up, at);
            if (letsGo(r.c) && r.notes.contains(LET_GO)) {
                // Let go once: the body drifts off its spot and lands again, so its spot in the frame is no longer expected; jumps only.
                frame = null;
            }
            if (frame == null && !letsGo(r.c) && !jumpsOnly(r.c)) {
                return;
            }
            if (frame == null) {
                // Written to the CSV as drawn (no error), for where the jumps came; not added up.
                frame = new CamCheckMath.Frame(forward, up, at, forward, up, at);
                tallied = false;
            } else {
                vesselRoll = CamCheckMath.angles(frame.expectedForward(), frame.expectedUp()).roll();
                r.rolls.add(vesselRoll, CamCheckMath.angles(forward, up).roll());
            }
        } else {
            frame = freeFrame(r, p, player, partial, forward, up, at);
        }
        if (tallied) {
            r.tally.add(frame, r.jumpOk);
            r.jumpOk = false;
        }
        long now = System.nanoTime();
        if (r.csv != null) {
            try {
                r.csv.write(CamCheckMath.csvRow(r.frames, (now - r.startNanos) / 1.0e9, r.phase, frame, player.position(),
                        player.getDeltaMovement().length() * 20.0, player.getViewYRot(partial), player.getViewXRot(partial),
                        ClientFlightRoll.roll(player, partial), vesselRoll));
                r.csv.newLine();
            } catch (IOException e) {
                r.csv = null;
            }
        }
        r.frames++;
        double dt = r.lastFrame == 0L ? 0.0 : Math.min(0.1, (now - r.lastFrame) / 1.0e9);
        r.lastFrame = now;
        double yaw = p.yawRate() * r.c.rate() * dt;
        double pitch = p.pitchRate() * r.c.rate() * dt;
        if (r.replay != null) {
            // The recorded cursor moves up to this moment of the recording, as the player's mouse made them.
            double ms = (now - r.startNanos) / 1.0e6;
            double[] px = r.replay.cursorBetween(r.replayMs, ms);
            r.replayMs = ms;
            double perPixel = CamCheckMath.degreesPerPixel(mc.options.sensitivity().get());
            yaw = px[0] * perPixel;
            pitch = px[1] * perPixel * (mc.options.invertYMouse().get() ? -1.0 : 1.0);
        }
        if (yaw != 0.0 || pitch != 0.0) {
            double perPixel = CamCheckMath.degreesPerPixel(mc.options.sensitivity().get());
            moveCursor(mc, yaw / perPixel, pitch / perPixel * (mc.options.invertYMouse().get() ? -1.0 : 1.0));
            r.pendingYaw += yaw;
            r.pendingPitch += pitch;
        }
    }

    /** The ship of the Helm the player sits at, or null. */
    private static ClientSubLevel helmShip(Minecraft mc, LocalPlayer player) {
        HelmSeat seat = ClientPilotController.seat(player);
        return seat != null && mc.level != null && Ships.shipAt(mc.level, seat.helmPos()) instanceof ClientSubLevel ship ? ship : null;
    }

    /** The ship whose frame the player rides: the one holding it, or the one its seat stands in (a seat's entity is in the ship's plot). */
    private static ClientSubLevel rideShip(Minecraft mc, LocalPlayer player, Seat seat) {
        if (mc.level == null) {
            return null;
        }
        if (seat == Seat.HELD) {
            Hold hold = Holds.of(player);
            return hold != null && !Holds.isWorld(hold.ship) && Holds.ship(mc.level, hold.ship) instanceof ClientSubLevel ship ? ship : null;
        }
        return player.getVehicle() != null && Ships.shipAt(mc.level, player.getVehicle().blockPosition()) instanceof ClientSubLevel ship ? ship : null;
    }

    /** A point of the hull, in the ship's plot, off its turning point, so both its turn and its place show in the hull's gap. */
    private static final Vec3 HULL_POINT = new Vec3(2.0, 1.0, 3.0);

    /** Keeps where {@code renderPose} put the hull this frame (at {@code AFTER_SKY}, where the camera is read), for {@link #readHull}. */
    private static void noteHull(Run r, ClientSubLevel ship, float partial) {
        if (ship == null) {
            return;
        }
        Pose3dc pose = ship.renderPose(partial);
        Vector3dc turning = pose.rotationPoint();
        r.hullShip = ship;
        r.hullTurn = new Quaterniond(pose.orientation());
        r.hullPoint = pose.transformPosition(new Vec3(turning.x(), turning.y(), turning.z()).add(HULL_POINT));
    }

    /**
     * The hull as Sable draws it, read after the solid blocks are drawn: its render data's transformation (Sable's public
     * {@code SubLevelRenderData.getTransformation}, about the camera, with its chunk offset, which takes the turning point off), against
     * where {@code renderPose} put it at the frame's start.
     */
    private static void readHull(Run r, Camera camera) {
        ClientSubLevel ship = r.hullShip;
        if (ship == null || r.hullTurn == null) {
            return;
        }
        Quaterniond turn = r.hullTurn;
        r.hullTurn = null;
        SubLevelRenderData data = ship.getRenderData();
        if (data == null) {
            return;
        }
        Vec3 cam = camera.getPosition();
        Matrix4f m = data.getTransformation(cam.x, cam.y, cam.z);
        Vector3d offset = data.getChunkOffset();
        Pose3dc pose = ship.renderPose();
        Vector3dc turning = pose.rotationPoint();
        Vector3f point = m.transformPosition(new Vector3f((float) (turning.x() + HULL_POINT.x + offset.x), (float) (turning.y() + HULL_POINT.y + offset.y),
                (float) (turning.z() + HULL_POINT.z + offset.z)));
        Vec3 drawn = new Vec3(point.x + cam.x, point.y + cam.y, point.z + cam.z);
        Quaterniond drawnTurn = new Quaterniond(m.getNormalizedRotation(new Quaternionf()));
        r.hull.add(CamCheckMath.turnDegrees(turn, drawnTurn), drawn.distanceTo(r.hullPoint));
    }

    /**
     * The view a held or seated body's camera should have: the view and eyes it had at the case's first frame, kept still in the frame
     * and turned with the frame as it is drawn ({@code renderPose}), the cursor's yaw added about the frame's up for a held body. Null
     * when the body is no longer held or seated, or its ship isn't here.
     */
    private static CamCheckMath.Frame rideFrame(Run r, Minecraft mc, LocalPlayer player, float partial, Vec3 forward, Vec3 up, Vec3 at) {
        ClientSubLevel ship = rideShip(mc, player, r.c.seat());
        Hold hold = Holds.of(player);
        if (ship == null || r.c.seat() == Seat.HELD && (hold == null || hold.look == null) || r.ride != null && ship != r.ride.ship) {
            if (r.ride != null && !r.notes.contains(LET_GO)) {
                r.notes.add(LET_GO);
            }
            return null;
        }
        Pose3dc pose = ship.renderPose(partial);
        Quaterniond turn = new Quaterniond(pose.orientation());
        noteHull(r, ship, partial);
        Ride ride = r.ride;
        if (ride == null) {
            ride = new Ride();
            ride.ship = ship;
            ride.start = turn;
            Vec3 eye;
            if (r.c.seat() == Seat.HELD) {
                ride.basis = Holds.drawnBasis(player, hold, partial);
                ride.look = Holds.drawnLook(player, hold, partial);
                // Where the camera puts the eyes: vanilla's (the body's place and eye height, not getEyePosition, which a hold
                // already shifts by the logical pose) moved along the frame's up as drawn (CameraPhotoMixin, HeldCamera.eyeShift).
                eye = player.getPosition(partial).add(0.0, player.getEyeHeight(), 0.0).add(HeldCamera.eyeShift(player, partial));
            } else {
                ride.localForward = CamCheckMath.unturned(turn, player.getViewVector(partial));
                eye = player.getEyePosition(partial);
            }
            ride.localEye = pose.transformPositionInverse(eye);
            r.ride = ride;
            r.pendingYaw = 0.0;
            r.pendingPitch = 0.0;
            if (!ClientConfig.SHIP_VIEW_ROLL.get()) {
                r.notes.add("camera.shipViewRoll is off: the view is meant to stay upright");
            }
        }
        if (r.pendingYaw != 0.0 || r.pendingPitch != 0.0) {
            // The last frame's cursor move turned the held look as this frame began, about the frame's up (FrameLook.turn).
            if (ride.look != null) {
                ride.look = FrameLook.turn(ride.look, r.pendingYaw, r.pendingPitch);
            }
            r.pendingYaw = 0.0;
            r.pendingPitch = 0.0;
        }
        ride.turned = Math.max(ride.turned, CamCheckMath.turnDegrees(ride.start, turn));
        Vec3 localForward;
        Vec3 localUp;
        if (ride.look != null) {
            localForward = FrameLook.look(ride.basis, ride.look.yaw(), ride.look.pitch());
            localUp = FrameLook.viewUp(ride.basis, ride.look.yaw(), ride.look.pitch());
        } else {
            localForward = ride.localForward;
            localUp = new Vec3(0.0, 1.0, 0.0);
        }
        Vec3 expectedForward = CamCheckMath.turned(turn, localForward).normalize();
        Vec3 expectedUp = CamCheckMath.squareUp(CamCheckMath.turned(turn, localUp), expectedForward);
        if (expectedUp == null) {
            return null;
        }
        Vec3 eye = pose.transformPosition(ride.localEye);
        Vec3 expectedPos = r.c.thirdPerson() ? behindAboard(r, eye, expectedForward, at) : cockpit(r, player, eye, at);
        return new CamCheckMath.Frame(expectedForward, expectedUp, expectedPos, forward, up, at);
    }

    /**
     * Where a third-person camera aboard should stand: behind the eyes along the expected view, as far back as it is drawn. Aboard, the
     * blocks of the deck behind the body pull vanilla's camera in by turns (its clip against blocks, by design), so only the camera's
     * place off the line of sight is checked; the distances seen go in the line.
     */
    private static Vec3 behindAboard(Run r, Vec3 eye, Vec3 forward, Vec3 at) {
        double distance = CamCheckMath.drawnDistance(eye, forward, at);
        r.nearest = Math.min(r.nearest, distance);
        r.farthest = Math.max(r.farthest, distance);
        return CamCheckMath.behind(eye, forward, distance);
    }

    private static final String LET_GO = "the body was let go or left its seat during the case: those frames are not checked";

    /**
     * The view a pilot's camera should have, from the vessel as it is drawn this frame: its forward (the Helm's nose when the mouse
     * steers, else where the camera looks) and the vessel's up laid square to it, so the top of the screen is the vessel's top. Null
     * when not seated or the ship isn't here.
     */
    private static Vec3[] vesselAxes(Minecraft mc, LocalPlayer player, float partial, Vec3 looking) {
        HelmSeat seat = ClientPilotController.seat(player);
        if (seat == null || mc.level == null || !(Ships.shipAt(mc.level, seat.helmPos()) instanceof ClientSubLevel ship)) {
            return null;
        }
        org.joml.Quaterniondc turn = ship.renderPose(partial).orientation();
        Vec3 forward = looking;
        if (ClientPilotController.steersWithMouse(player) && mc.level.getBlockState(seat.helmPos()).hasProperty(HelmBlock.FACING)) {
            Vector3d nose = turn.transform(Ships.unit(mc.level.getBlockState(seat.helmPos()).getValue(HelmBlock.FACING)), new Vector3d());
            forward = new Vec3(nose.x, nose.y, nose.z).normalize();
        }
        Vector3d top = turn.transform(new Vector3d(0, 1, 0));
        Vec3 up = new Vec3(top.x, top.y, top.z);
        up = up.subtract(forward.scale(up.dot(forward)));
        if (up.lengthSqr() < 1.0e-6) {
            return null;
        }
        return new Vec3[] {forward, up.normalize()};
    }

    /** The view a free body's camera should have: the script's own turn, with the orbit camera's offsets, and where it should stand. */
    private static CamCheckMath.Frame freeFrame(Run r, Phase p, LocalPlayer player, float partial, Vec3 forward, Vec3 up, Vec3 at) {
        if (r.pendingYaw != 0.0 || r.pendingPitch != 0.0) {
            // The last frame's cursor move was turned into a turn as this frame began: the body's, unless Free Look took it then.
            if (!p.freeLook() || !OrbitCamera.orbiting()) {
                // About the body's own axes whenever the game turns it so (ClientFlightRoll.turn): on thrusters, and adrift with them off.
                r.expected.turn(r.pendingYaw, r.pendingPitch, ThrusterFlight.keepsAttitude(player), ClientConfig.FREE_FLIGHT_TURN.get());
            }
            r.pendingYaw = 0.0;
            r.pendingPitch = 0.0;
        }
        FlightAttitude body = r.crafted
                ? new FlightAttitude(player.getViewYRot(partial), player.getViewXRot(partial), ClientFlightRoll.roll(player, partial))
                : r.expected.drawn(partial);
        FlightAttitude view = CamCheckMath.orbitView(body, OrbitCamera.yawOffset(partial), OrbitCamera.pitchOffset(partial));
        FlightAttitude.Basis basis = view.basis();
        Vec3 eye = player.getEyePosition(partial);
        if (r.c.thirdPerson() && r.distance < 0.0) {
            r.distance = at.distanceTo(eye);
        }
        Vec3 expectedPos = r.c.thirdPerson() ? CamCheckMath.behind(eye, basis.forward(), r.distance) : cockpit(r, player, eye, at);
        return new CamCheckMath.Frame(basis.forward(), basis.up(), expectedPos, forward, up, at);
    }

    /**
     * Where a first-person camera should stand: at the eyes, but a big body's eyes sit in its cockpit ({@code CameraPhotoMixin}), so
     * there it is not checked (the drawn spot is taken, and the case's line says so).
     */
    private static Vec3 cockpit(Run r, LocalPlayer player, Vec3 eye, Vec3 at) {
        if (FirstPersonCockpit.of(player) == null) {
            return eye;
        }
        if (!r.cockpitNoted) {
            r.cockpitNoted = true;
            r.notes.add("first person in a cockpit: position not checked");
        }
        return at;
    }

    /**
     * {@code /vrclient camcheck replay FILE} (camcheck-replay): a recording of the player's own mouse and keys
     * ({@link CamCheckRecorder}) played back as a case, a phase a tick, through the same frame checks: at a Helm when it was made at one
     * (seated by {@code scene ship} and {@code debug sit} as {@code helm} is, unless the player sits at a Helm already), else free on
     * thrusters.
     */
    private static int replay(CommandSourceStack source, String file) {
        if (run != null || !QUEUE.isEmpty() || CamCheckRecorder.recording()) {
            source.sendFailure(Component.literal("A camera check or recording is already running."));
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        if (file.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Recordings (in " + CamCheckRecorder.folder() + "): "
                    + (CamCheckRecorder.names().isEmpty() ? "none" : String.join(", ", CamCheckRecorder.names()))), false);
            return 0;
        }
        CamCheckRecording rec;
        try {
            rec = CamCheckRecording.read(Files.readString(CamCheckRecorder.resolve(file)));
        } catch (IOException | IllegalArgumentException e) {
            source.sendFailure(Component.literal("Cannot replay " + file + ": " + e.getMessage()));
            return 0;
        }
        if (rec.ticks() == 0) {
            source.sendFailure(Component.literal("The recording " + file + " is empty."));
            return 0;
        }
        List<Phase> phases = new ArrayList<>();
        for (int t = 0; t < rec.ticks(); t++) {
            int k = rec.keysAt(t);
            int roll = (k & CamCheckRecording.ROLL_RIGHT) != 0 ? 1 : (k & CamCheckRecording.ROLL_LEFT) != 0 ? -1 : 0;
            phases.add(new Phase(1, 0.0, 0.0, roll, (k & CamCheckRecording.FORWARD) != 0, (k & CamCheckRecording.LEFT) != 0,
                    (k & CamCheckRecording.UP) != 0, (k & CamCheckRecording.FREE_LOOK) != 0, (k & CamCheckRecording.THRUSTERS) != 0, false, null));
        }
        String name = "replay-" + file.replaceAll("[^A-Za-z0-9._-]", "_");
        String what = "a recording of the player's own mouse and keys, played back";
        Case c;
        if (rec.helm) {
            boolean seated = mc.player != null && ClientPilotController.seat(mc.player) != null;
            Case helm = CASES.get("helm");
            c = seated ? new Case(name, what, rec.third, phases, Seat.HELM, List.of(), null, 1.0, COMMAND_GAP, List.of(), List.of())
                    : new Case(name, what, rec.third, phases, Seat.HELM, helm.commands(), null, 1.0, helm.gap(), helm.retry(), helm.after());
        } else {
            c = new Case(name, what, rec.third, phases);
        }
        folder = mc.gameDirectory.toPath().resolve("void_reclaimer").resolve("camcheck").resolve(LocalDateTime.now().format(FOLDER));
        RESULTS.clear();
        REPLAYS.put(c, rec);
        QUEUE.add(c);
        double sens = mc.options.sensitivity().get();
        String note = Math.abs(sens - rec.sensitivity) > 1e-6 ? String.format(Locale.ROOT,
                " (recorded at sensitivity %.3f, now %.3f: the same pixels turn the view %s)", rec.sensitivity, sens, sens > rec.sensitivity ? "further" : "less") : "";
        source.sendSuccess(() -> Component.literal("Camera check: replaying " + file + ", " + rec.ticks() + " ticks" + (rec.helm ? " at a Helm" : "")
                + note + "; hands off the mouse and keys; CSV in " + folder), false);
        return 1;
    }

    /** Moves the cursor by pixels as GLFW's callback does; vanilla turns the player by it on the next frame. */
    private static void moveCursor(Minecraft mc, double dx, double dy) {
        ((MouseHandlerInvoker) mc.mouseHandler).void_reclaimer$onMove(mc.getWindow().getWindow(), mc.mouseHandler.xpos() + dx,
                mc.mouseHandler.ypos() + dy);
    }

    private static void release(Minecraft mc) {
        for (KeyMapping key : List.of(mc.options.keyUp, mc.options.keyLeft, mc.options.keyJump, mc.options.keyDown, mc.options.keyRight,
                mc.options.keyShift, ModKeyMappings.FLY_ROLL_RIGHT,
                ModKeyMappings.FLY_ROLL_LEFT, ModKeyMappings.FLY_FREE_LOOK, ModKeyMappings.ROLL_RIGHT, ModKeyMappings.ROLL_LEFT)) {
            key.setDown(false);
        }
    }

    /** Ends the running case: keys, perspective and thruster switch put back, the CSV closed, its line said. */
    private static void finish(Minecraft mc, String abort) {
        finish(mc, abort, null);
    }

    /** {@link #finish(Minecraft, String)}, or with {@code skip} a case that cannot test what it is for, said as SKIP, not WARN. */
    private static void finish(Minecraft mc, String abort, String skip) {
        Run r = run;
        run = null;
        release(mc);
        if (r.before != null) {
            mc.options.setCameraType(r.before);
        }
        if (r.toggled) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
        }
        if (r.creativeSent) {
            PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.CREATIVE_THRUSTERS));
        }
        if (r.csv != null) {
            try {
                r.csv.close();
            } catch (IOException e) {
                r.notes.add("CSV not closed: " + e.getMessage());
            }
        }
        if (mc.player != null) {
            r.c.after().forEach(mc.player.connection::sendCommand);
        }
        boolean lapped = r.faces.size() >= 3;
        boolean passed = abort == null && skip == null && (jumpsOnly(r.c) ? r.jumps.pass() && lapped
                : r.tally.pass() && r.rolls.pass() && r.hull.pass() && (!letsGo(r.c) || r.jumps.pass()));
        String line = skip != null ? r.c.name() + ": SKIP, " + skip
                : abort != null ? r.c.name() + ": ABORTED, " + abort
                : jumpsOnly(r.c) ? r.c.name() + ": " + (passed ? "PASS" : "WARN") + ", faces walked " + r.faces
                        + (lapped ? "" : " (fewer than three: it never went over two edges)") + r.jumps.words()
                : r.tally.summary(r.c.name()).replace(r.tally.pass() ? ": PASS," : ": WARN,", passed ? ": PASS," : ": WARN,")
                        + (r.c.aboard() ? r.rolls.words() : "") + (r.ride != null ? CamCheckMath.frameWords(r.ride.turned) : "")
                        + (r.c.aboard() ? r.hull.words() : "") + (letsGo(r.c) ? r.jumps.words() : "")
                        + (r.c.aboard() && r.farthest > 0.0 ? String.format(Locale.ROOT, ", third-person distance %.2f-%.2f b (the pull-in by blocks, not checked)",
                                r.nearest, r.farthest) : "");
        if (!r.notes.isEmpty()) {
            line += " [" + String.join("; ", r.notes) + "]";
        }
        RESULTS.add(line);
        say(mc, line, passed || skip != null ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        if (QUEUE.isEmpty()) {
            long passes = RESULTS.stream().filter(s -> s.contains(": PASS")).count();
            if (RESULTS.size() > 1) {
                say(mc, "table (case: verdict, angle max, jitter, roll shown, trailing):", ChatFormatting.AQUA);
                RESULTS.forEach(s -> say(mc, "  " + CamCheckMath.tableRow(s), ChatFormatting.AQUA));
            }
            long skips = RESULTS.stream().filter(s -> s.contains(": SKIP")).count();
            say(mc, "done: " + passes + " PASS of " + RESULTS.size() + (skips > 0 ? " (" + skips + " skipped)" : "") + ", CSVs in " + folder,
                    ChatFormatting.AQUA);
        }
    }

    private static void say(Minecraft mc, String line, ChatFormatting colour) {
        VoidReclaimer.LOGGER.info("[camcheck] {}", line);
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[camcheck] " + line).withStyle(colour), false);
        }
    }

}
