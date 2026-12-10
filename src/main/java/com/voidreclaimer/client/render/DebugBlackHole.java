package com.voidreclaimer.client.render;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.DebugAttractorPayload;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * The one black hole drawn for tuning the look (black hole spike b, black holes Phase 4): the server's test black hole of
 * {@code debug attractor}, or a preview placed on this client only by {@code /vrphoto blackhole here <radius> [<yaw> <tilt> [<spin>]]}.
 * Drawn with the full look ({@link BlackHoleLook}) at any size and in any dimension, where it is: past two render distances pulled in
 * toward the far plane. Its disk lies as its middle's would ({@link BlackHoleDisk}), unless the command forced one for a shot.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DebugBlackHole {
    @Nullable
    private static Vec3 centre;
    private static float radius;
    /** Its last frame, for {@code /vrclient blackholes}: whether it was out of view, its detail and its cost. Render thread. */
    private static boolean lastCulled;
    private static int lastSegments, lastRings, lastMotes, lastQuads, lastCalls;
    private static long lastMicros;
    private static boolean drawnOnce;
    /** Its disk: from its middle ({@link BlackHoleDisk#of}), or the one a preview's command forced. */
    private static BlackHoleDisk disk = new BlackHoleDisk(0, BlackHoleDisk.SPIKE_TILT_DEGREES, 1);
    /** The lattice's spacing when {@code blackhole many} is given none: the plan's own stress check, so {@code many 0} clears. */
    static final float MANY_SPACING = 3000f;

    static {
        com.voidreclaimer.client.ClientResets.register("test black hole", () -> centre == null ? 0 : 1, () -> {
            centre = null;
            drawnOnce = false;
        });
    }

    private DebugBlackHole() {}

    /** The server's test black hole ({@code debug/DebugAttractor}) for this level, or none: drawn here, edge radius as the shadow's. */
    public static void onAttractor(DebugAttractorPayload payload) {
        Minecraft.getInstance().execute(() -> {
            if (payload.on()) {
                radius = payload.edge();
                centre = new Vec3(payload.x(), payload.y(), payload.z());
                disk = BlackHoleDisk.of(payload.x(), payload.y(), payload.z());
            } else {
                centre = null;
            }
        });
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("blackhole")
                .then(Commands.literal("here").then(Commands.argument("radius", FloatArgumentType.floatArg(0.5f, 200f))
                        .executes(c -> place(c, null))
                        .then(Commands.argument("yaw", FloatArgumentType.floatArg(-360f, 360f))
                                .then(Commands.argument("tilt", FloatArgumentType.floatArg(0f, 90f))
                                        .executes(c -> place(c, new BlackHoleDisk(FloatArgumentType.getFloat(c, "yaw"), FloatArgumentType.getFloat(c, "tilt"), 1)))
                                        .then(Commands.argument("spin", IntegerArgumentType.integer(-1, 1))
                                                .executes(c -> place(c, new BlackHoleDisk(FloatArgumentType.getFloat(c, "yaw"),
                                                        FloatArgumentType.getFloat(c, "tilt"), IntegerArgumentType.getInteger(c, "spin")))))))))
                .then(Commands.literal("many").then(Commands.argument("count", IntegerArgumentType.integer(0, 2000))
                        .executes(c -> many(c, MANY_SPACING))
                        .then(Commands.argument("spacing", FloatArgumentType.floatArg(16f, 100_000f))
                                .executes(c -> many(c, FloatArgumentType.getFloat(c, "spacing"))))))
                .then(Commands.literal("clear").executes(c -> {
                    centre = null;
                    drawnOnce = false;
                    BlackHoleFar.stress(Vec3.ZERO, 0, 16);
                    return 1;
                }))));
    }

    /**
     * Places the preview twelve shadow radii ahead, its disk {@code forced} or else its middle's own ({@link BlackHoleDisk#of}), and
     * says where and which way its disk lies.
     */
    /** {@code blackhole many}: up to 2,000 small preview black holes on a cube lattice round the eye, {@code spacing} blocks apart. */
    private static int many(CommandContext<CommandSourceStack> c, float spacing) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0;
        }
        int placed = BlackHoleFar.stress(mc.player.getEyePosition(), IntegerArgumentType.getInteger(c, "count"), spacing);
        c.getSource().sendSuccess(() -> Component.literal(placed + " preview black holes on a lattice round you, " + Math.round(spacing)
                + " blocks apart, on this client only"), false);
        return 1;
    }

    private static int place(CommandContext<CommandSourceStack> c, @Nullable BlackHoleDisk forced) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0;
        }
        radius = FloatArgumentType.getFloat(c, "radius");
        Vec3 look = mc.player.getLookAngle();
        Vec3 at = mc.player.getEyePosition().add(look.scale(radius * 12));
        disk = forced != null ? forced : BlackHoleDisk.of(at.x, at.y, at.z);
        centre = at;
        c.getSource().sendSuccess(() -> Component.literal("A preview black hole, its shadow " + radius + " blocks round, " + Math.round(radius * 12)
                + " blocks ahead" + BlackHoleReadout.disk(disk)), false);
        return 1;
    }

    /** Last of all, so everything else in the stage is drawn for the depth test to see. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.DEBUG_BLACK_HOLE_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Vec3 at = centre;
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || at == null || mc.level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 toward = at.subtract(camera.getPosition());
        double distance = toward.length();
        if (distance < 1e-3) {
            return;
        }
        long start = System.nanoTime();
        float far = mc.gameRenderer.getDepthFar();
        drawnOnce = true;
        lastCulled = !BlackHoleFar.visible(event.getFrustum(), camera.getPosition(), toward, radius * BlackHoleLook.REACH, far);
        if (lastCulled) {
            return;
        }
        double pixelShare = BlackHoleFar.pixelShare(event);
        Vector3f c = new Vector3f((float) toward.x, (float) toward.y, (float) toward.z);
        double time = BlackHoleShape.seconds(mc.level.getGameTime(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        lastQuads = BlackHoleLook.draw(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), c, radius, disk,
                new Vector3f(camera.getLeftVector()), new Vector3f(camera.getUpVector()), time, far, pixelShare);
        lastSegments = BlackHoleLook.segments();
        lastRings = BlackHoleLook.rings();
        lastMotes = BlackHoleLook.motes();
        lastCalls = BlackHoleLook.calls();
        lastMicros = (System.nanoTime() - start) / 1000;
    }

    /** The full look's line of {@code /vrclient blackholes}, or none while nothing has been drawn with it. */
    @Nullable
    static String readout() {
        if (centre == null || !drawnOnce) {
            return null;
        }
        return BlackHoleReadout.look(lastCulled, lastSegments, lastRings, lastMotes, lastQuads, lastCalls, lastMicros);
    }
}
