package com.voidreclaimer.client.render;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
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
    /** Its disk: from its middle ({@link BlackHoleDisk#of}), or the one a preview's command forced. */
    private static BlackHoleDisk disk = new BlackHoleDisk(0, BlackHoleDisk.TILT_DEGREES, 1);

    static {
        com.voidreclaimer.client.ClientResets.register("test black hole", () -> centre == null ? 0 : 1, () -> centre = null);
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
                .then(Commands.literal("clear").executes(c -> {
                    centre = null;
                    return 1;
                }))));
    }

    /**
     * Places the preview twelve shadow radii ahead, its disk {@code forced} or else its middle's own ({@link BlackHoleDisk#of}), and
     * says where and which way its disk lies.
     */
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
        Vector3f c = new Vector3f((float) toward.x, (float) toward.y, (float) toward.z);
        double time = BlackHoleShape.seconds(mc.level.getGameTime(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        BlackHoleLook.draw(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), c, radius, disk,
                new Vector3f(camera.getLeftVector()), new Vector3f(camera.getUpVector()), time, mc.gameRenderer.getDepthFar());
    }
}
