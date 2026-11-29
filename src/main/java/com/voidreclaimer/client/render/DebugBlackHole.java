package com.voidreclaimer.client.render;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.DebugAttractorPayload;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * The one black hole drawn for tuning the look (black hole spike b, black holes Phase 4): the server's test black hole of
 * {@code debug attractor}, or a preview placed on this client only by {@code /vrphoto blackhole here <radius>}. Drawn with the full look
 * ({@link BlackHoleLook}) at any size and in any dimension; far off, nearer at the same size on screen, inside the render distance.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DebugBlackHole {
    private static final double SHOWN_AT_SHARE = 0.75;

    @Nullable
    private static Vec3 centre;
    private static float radius;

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
            } else {
                centre = null;
            }
        });
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("blackhole")
                .then(Commands.literal("here").then(Commands.argument("radius", FloatArgumentType.floatArg(0.5f, 200f)).executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null) {
                        return 0;
                    }
                    radius = FloatArgumentType.getFloat(c, "radius");
                    Vec3 look = mc.player.getLookAngle();
                    centre = mc.player.getEyePosition().add(look.scale(radius * 12));
                    c.getSource().sendSuccess(() -> Component.literal("A preview black hole, its shadow " + radius + " blocks round, " + Math.round(radius * 12) + " blocks ahead"), false);
                    return 1;
                })))
                .then(Commands.literal("clear").executes(c -> {
                    centre = null;
                    return 1;
                }))));
    }

    @SubscribeEvent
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
        // Far off, drawn nearer at the same size on screen, inside the render distance.
        double farthest = mc.options.getEffectiveRenderDistance() * 16.0 * SHOWN_AT_SHARE;
        double scale = distance > farthest ? farthest / distance : 1.0;
        Vector3f c = new Vector3f((float) (toward.x * scale), (float) (toward.y * scale), (float) (toward.z * scale));
        double time = BlackHoleShape.seconds(mc.level.getGameTime(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        BlackHoleLook.draw(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), c, (float) (radius * scale),
                new Vector3f(camera.getLeftVector()), new Vector3f(camera.getUpVector()), time);
    }
}
