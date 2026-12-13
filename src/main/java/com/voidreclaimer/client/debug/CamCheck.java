package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.client.camera.OrbitCamera;
import com.voidreclaimer.client.input.ClientFlightRoll;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.CamCheckMath;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.mixin.MouseHandlerInvoker;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModAttachments;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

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
            boolean thrusters, boolean noPush) {
        static Phase cursor(int ticks, double yawRate, double pitchRate) {
            return new Phase(ticks, yawRate, pitchRate, 0, false, false, false, false, true, false);
        }

        Phase roll(int axis) {
            return new Phase(ticks, yawRate, pitchRate, axis, forward, left, up, freeLook, thrusters, noPush);
        }

        Phase keys(boolean f, boolean l, boolean u) {
            return new Phase(ticks, yawRate, pitchRate, roll, f, l, u, freeLook, thrusters, noPush);
        }

        Phase swing() {
            return new Phase(ticks, yawRate, pitchRate, roll, forward, left, up, true, thrusters, noPush);
        }

        Phase adrift() {
            return new Phase(ticks, yawRate, pitchRate, roll, forward, left, up, freeLook, false, true);
        }
    }

    record Case(String name, String what, boolean thirdPerson, List<Phase> phases) {}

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
    }

    private static void add(Case c) {
        CASES.put(c.name(), c);
    }

    private static final Deque<Case> QUEUE = new ArrayDeque<>();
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

        Run(Case c) {
            this.c = c;
        }

        Phase phase() {
            return c.phases().get(Math.min(phase, c.phases().size() - 1));
        }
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
        return names;
    }

    private static int start(CommandSourceStack source, String which) {
        if ("list".equals(which)) {
            CASES.values().forEach(c -> source.sendSuccess(() -> Component.literal(c.name() + ": " + c.what()), false));
            return CASES.size();
        }
        if (run != null || !QUEUE.isEmpty()) {
            source.sendFailure(Component.literal("A camera check is already running."));
            return 0;
        }
        List<Case> cases = new ArrayList<>();
        for (String name : which.split(",")) {
            if ("all".equals(name)) {
                cases.addAll(CASES.values());
            } else if (CASES.containsKey(name)) {
                cases.add(CASES.get(name));
            } else {
                source.sendFailure(Component.literal("No camera check case " + name + "; /vrclient camcheck list names them."));
                return 0;
            }
        }
        folder = Minecraft.getInstance().gameDirectory.toPath().resolve("void_reclaimer").resolve("camcheck")
                .resolve(LocalDateTime.now().format(FOLDER));
        RESULTS.clear();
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
        if (run == null) {
            if (QUEUE.isEmpty() || player == null || mc.screen != null) {
                return;
            }
            run = new Run(QUEUE.poll());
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
        } else if (r.ticks > SETUP_TICKS) {
            finish(mc, "the thrusters never came on (held, seated or out of zero-G?)");
        }
    }

    /** Level, still and unrolled, the cursor's first move used up, for a few ticks. */
    private static void warm(Minecraft mc, LocalPlayer player, Run r) {
        release(mc);
        player.setXRot(0f);
        player.xRotO = 0f;
        player.setData(ModAttachments.FLIGHT_ROLL, 0f);
        player.setDeltaMovement(Vec3.ZERO);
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
                r.notes.add(String.format(Locale.ROOT, "craft mouse turn on: the view turns at most %.1f°/tick", rate));
            }
            try {
                Files.createDirectories(folder);
                r.csv = Files.newBufferedWriter(folder.resolve(r.c.name() + ".csv"));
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
            if (p.thrusters() == ThrusterFlight.switchedOff(player)) {
                PacketDistributor.sendToServer(new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
                r.toggled = !r.toggled;
            }
            r.pushFrom = player.getDeltaMovement();
        }
        mc.options.keyUp.setDown(p.forward());
        mc.options.keyLeft.setDown(p.left());
        mc.options.keyJump.setDown(p.up());
        ModKeyMappings.FLY_ROLL_RIGHT.setDown(p.roll() > 0);
        ModKeyMappings.FLY_ROLL_LEFT.setDown(p.roll() < 0);
        ModKeyMappings.FLY_FREE_LOOK.setDown(p.freeLook());
    }

    @SubscribeEvent
    static void onTickEnd(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tickEnd(event);
        FrameCost.end(FrameCost.CAM_CHECK_TICK_END, started);
    }

    private static void tickEnd(ClientTickEvent.Post event) {
        Run r = run;
        LocalPlayer player = Minecraft.getInstance().player;
        if (r == null || r.stage != 2 || player == null) {
            return;
        }
        Phase p = r.phase();
        boolean rolled = p.roll() != 0 && ThrusterFlight.isActive(player);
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
        Run r = run;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (r == null || r.stage == 0 || player == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Camera camera = event.getCamera();
        if (r.stage == 1) {
            FlightAttitude.Basis body = new FlightAttitude(player.getYRot(), player.getXRot(), player.getData(ModAttachments.FLIGHT_ROLL))
                    .basis();
            r.settled = CamCheckMath.degreesBetween(body.up(), new Vec3(camera.getUpVector())) < 0.1
                    && CamCheckMath.degreesBetween(body.forward(), new Vec3(camera.getLookVector())) < 0.1;
            return;
        }
        float partial = camera.getPartialTickTime();
        Phase p = r.phase();
        if (r.pendingYaw != 0.0 || r.pendingPitch != 0.0) {
            // The last frame's cursor move was turned into a turn as this frame began: the body's, unless Free Look took it then.
            if (!p.freeLook() || !OrbitCamera.orbiting()) {
                r.expected.turn(r.pendingYaw, r.pendingPitch, p.thrusters(), ClientConfig.FREE_FLIGHT_TURN.get());
            }
            r.pendingYaw = 0.0;
            r.pendingPitch = 0.0;
        }
        FlightAttitude view = CamCheckMath.orbitView(r.expected.drawn(partial), OrbitCamera.yawOffset(partial),
                OrbitCamera.pitchOffset(partial));
        FlightAttitude.Basis basis = view.basis();
        Vec3 eye = player.getEyePosition(partial);
        Vec3 at = camera.getPosition();
        if (r.c.thirdPerson() && r.distance < 0.0) {
            r.distance = at.distanceTo(eye);
        }
        Vec3 expectedPos = r.c.thirdPerson() ? CamCheckMath.behind(eye, basis.forward(), r.distance) : eye;
        CamCheckMath.Frame frame = new CamCheckMath.Frame(basis.forward(), basis.up(), expectedPos,
                new Vec3(camera.getLookVector()), new Vec3(camera.getUpVector()), at);
        r.tally.add(frame, r.jumpOk);
        r.jumpOk = false;
        long now = System.nanoTime();
        if (r.csv != null) {
            try {
                r.csv.write(CamCheckMath.csvRow(r.frames, (now - r.startNanos) / 1.0e9, r.phase, frame, player.position(),
                        player.getDeltaMovement().length() * 20.0, player.getViewYRot(partial), player.getViewXRot(partial),
                        ClientFlightRoll.roll(player, partial)));
                r.csv.newLine();
            } catch (IOException e) {
                r.csv = null;
            }
        }
        r.frames++;
        double dt = r.lastFrame == 0L ? 0.0 : Math.min(0.1, (now - r.lastFrame) / 1.0e9);
        r.lastFrame = now;
        double yaw = p.yawRate() * dt;
        double pitch = p.pitchRate() * dt;
        if (yaw != 0.0 || pitch != 0.0) {
            double perPixel = CamCheckMath.degreesPerPixel(mc.options.sensitivity().get());
            moveCursor(mc, yaw / perPixel, pitch / perPixel * (mc.options.invertYMouse().get() ? -1.0 : 1.0));
            r.pendingYaw += yaw;
            r.pendingPitch += pitch;
        }
    }

    /** Moves the cursor by pixels as GLFW's callback does; vanilla turns the player by it on the next frame. */
    private static void moveCursor(Minecraft mc, double dx, double dy) {
        ((MouseHandlerInvoker) mc.mouseHandler).void_reclaimer$onMove(mc.getWindow().getWindow(), mc.mouseHandler.xpos() + dx,
                mc.mouseHandler.ypos() + dy);
    }

    private static void release(Minecraft mc) {
        for (KeyMapping key : List.of(mc.options.keyUp, mc.options.keyLeft, mc.options.keyJump, ModKeyMappings.FLY_ROLL_RIGHT,
                ModKeyMappings.FLY_ROLL_LEFT, ModKeyMappings.FLY_FREE_LOOK)) {
            key.setDown(false);
        }
    }

    /** Ends the running case: keys, perspective and thruster switch put back, the CSV closed, its line said. */
    private static void finish(Minecraft mc, String abort) {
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
        String line = abort != null ? r.c.name() + ": ABORTED, " + abort : r.tally.summary(r.c.name());
        if (!r.notes.isEmpty()) {
            line += " [" + String.join("; ", r.notes) + "]";
        }
        RESULTS.add(line);
        say(mc, line, abort == null && r.tally.pass() ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        if (QUEUE.isEmpty()) {
            long passed = RESULTS.stream().filter(s -> s.contains(": PASS")).count();
            say(mc, "done: " + passed + " PASS of " + RESULTS.size() + ", CSVs in " + folder, ChatFormatting.AQUA);
        }
    }

    private static void say(Minecraft mc, String line, ChatFormatting colour) {
        VoidReclaimer.LOGGER.info("[camcheck] {}", line);
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[camcheck] " + line).withStyle(colour), false);
        }
    }

}
