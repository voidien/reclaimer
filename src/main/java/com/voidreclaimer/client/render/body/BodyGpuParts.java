package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * The owner's Build it on {@code n1210p-idea-body-gpu-plan}, on unless the dev switch {@code /vrclient bodygpu} turns it off: a body
 * part's model is written once into a mesh kept on the graphics card, and each frame only draws it at the part's pose, where the frame's
 * buffer had every cube's vertices written anew. A part's model never moves within itself (only the rig's bones are animated, and a
 * module with an idle animation is drawn in pieces, {@link ModuleIdle}), so one mesh draws the whole part. The mesh is written white, in the part's own coordinates, by the same {@code reRender} that draws it today;
 * the wear tint and the accent colour (the Running Lights' blink too) go in as the shader's colour, and the frame's two light directions
 * are turned into the part's coordinates for each draw ({@link BodyGpuMath#lightInPart}), so it is lit as the frame's buffer lit it. A
 * mesh is kept for each light and overlay a part was drawn with, and let go once it has gone unused for a while.
 *
 * <p>Only a body drawn in the level (after the sky, before the entities are done) is drawn this way; one drawn on a screen (the assembly
 * view, the inventory) keeps the frame's buffer, as its draws could not wait for the level's, and so does a glowing one, whose outline
 * is drawn from the frame's buffer. The parts are drawn once the entities
 * are: every base pass first, then every accent pass, each render type's together.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BodyGpuParts {
    /** Frames a mesh may go unused before it is let go: ten seconds at 60 frames a second. */
    private static final int KEEP_FRAMES = 600;

    private static boolean on = true;
    /** Whether the level is being drawn now and its entities not yet done: a part queued now is drawn when they are. */
    private static boolean inLevel;
    private static long frameCount;

    private record Key(BakedGeoModel model, String shape, boolean mirrored, int light, int overlay) {}

    private static final class Mesh {
        @Nullable
        private final VertexBuffer buffer;
        private long used;

        private Mesh(@Nullable VertexBuffer buffer) {
            this.buffer = buffer;
        }
    }

    private record Draw(Mesh mesh, Matrix4f modelView, Matrix3f normal, int argb) {}

    private static final Map<Key, Mesh> MESHES = new HashMap<>();
    private static final Map<RenderType, List<Draw>> BASE = new LinkedHashMap<>();
    private static final Map<RenderType, List<Draw>> ACCENT = new LinkedHashMap<>();

    private BodyGpuParts() {}

    /** Whether a part drawn now should be queued here: the switch is on and the level is being drawn. */
    static boolean active() {
        return on && inLevel;
    }

    /** Whether the level's entities are being drawn now, with the switch on or off; false for a body on a screen. */
    static boolean inLevel() {
        return inLevel;
    }

    /** Turns the switch on or off; off lets every mesh go. */
    public static void set(boolean value) {
        on = value;
        if (!value) {
            RenderSystem.recordRenderCall(BodyGpuParts::release);
        }
    }

    public static boolean on() {
        return on;
    }

    /** Meshes kept now, for the switch's answer. */
    public static int meshes() {
        return MESHES.size();
    }

    /**
     * Queues one pass of one part: {@code model} (only its bone {@code shape}, unless that is empty) as {@code write} writes it white into the consumer it is given, from a pose at the part's
     * root (the mesh is written the first time only), drawn as {@code type} at {@code pose} with colour {@code argb}; an accent pass is
     * drawn after every base pass.
     */
    static void queue(BakedGeoModel model, String shape, boolean mirrored, int light, int overlay, RenderType type, boolean accent,
                      com.mojang.blaze3d.vertex.PoseStack.Pose pose, int argb, Consumer<VertexConsumer> write) {
        Mesh mesh = MESHES.computeIfAbsent(new Key(model, shape, mirrored, light, overlay), key -> bake(write));
        mesh.used = frameCount;
        if (mesh.buffer == null) {
            return;
        }
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.pose());
        (accent ? ACCENT : BASE).computeIfAbsent(type, t -> new ArrayList<>()).add(new Draw(mesh, modelView, new Matrix3f(pose.normal()), argb));
    }

    private static Mesh bake(Consumer<VertexConsumer> write) {
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(4096 * DefaultVertexFormat.NEW_ENTITY.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            write.accept(builder);
            MeshData data = builder.build();
            if (data == null) {
                return new Mesh(null);
            }
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(data);
            VertexBuffer.unbind();
            return new Mesh(buffer);
        }
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            // A frame whose entities never came (none of them drawn here) leaves nothing queued for the next.
            BASE.clear();
            ACCENT.clear();
            inLevel = true;
            frameCount++;
            return;
        }
        // After the entities, or later should that stage not come (another mod's pass), and at the latest once the level is done: a body
        // drawn on a screen after it is never queued.
        if (stage != RenderLevelStageEvent.Stage.AFTER_ENTITIES && stage != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        inLevel = false;
        if (BASE.isEmpty() && ACCENT.isEmpty()) {
            return;
        }
        long started = FrameCost.start();
        drawAll(BASE);
        drawAll(ACCENT);
        BASE.clear();
        ACCENT.clear();
        if (frameCount % 60 == 0) {
            letGoUnused();
        }
        FrameCost.end(FrameCost.BODY_GPU, started);
    }

    private static void drawAll(Map<RenderType, List<Draw>> byType) {
        for (Map.Entry<RenderType, List<Draw>> entry : byType.entrySet()) {
            RenderType type = entry.getKey();
            type.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null && !entry.getValue().isEmpty()) {
                // The frame's uniforms and the type's textures go up once for the type (vanilla's apply uploads every uniform and binds
                // every sampler each call, about 20 uploads); each part then sends only the four of its own (perf-1212b).
                List<Draw> draws = entry.getValue();
                shader.setDefaultUniforms(VertexFormat.Mode.QUADS, draws.get(0).modelView(), RenderSystem.getProjectionMatrix(),
                        Minecraft.getInstance().getWindow());
                Vector3f light0 = given(shader.LIGHT0_DIRECTION);
                Vector3f light1 = given(shader.LIGHT1_DIRECTION);
                shader.apply();
                for (Draw draw : draws) {
                    draw(shader, draw, light0, light1);
                }
                shader.clear();
            }
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    /** One part: its model view, tint and the frame's two lights turned into its coordinates, the only uniforms it changes, then its mesh. */
    private static void draw(ShaderInstance shader, Draw draw, @Nullable Vector3f light0, @Nullable Vector3f light1) {
        if (shader.MODEL_VIEW_MATRIX != null) {
            shader.MODEL_VIEW_MATRIX.set(draw.modelView());
            shader.MODEL_VIEW_MATRIX.upload();
        }
        if (shader.COLOR_MODULATOR != null) {
            shader.COLOR_MODULATOR.set(BodyGpuMath.colour(draw.argb()));
            shader.COLOR_MODULATOR.upload();
        }
        turnLight(shader.LIGHT0_DIRECTION, light0, draw.normal());
        turnLight(shader.LIGHT1_DIRECTION, light1, draw.normal());
        draw.mesh().buffer.bind();
        draw.mesh().buffer.draw();
    }

    /** The frame's light as {@code setDefaultUniforms} just gave it to the shader, or null when the shader has no such uniform. */
    @Nullable
    private static Vector3f given(@Nullable Uniform light) {
        if (light == null) {
            return null;
        }
        java.nio.FloatBuffer given = light.getFloatBuffer();
        return new Vector3f(given.get(0), given.get(1), given.get(2));
    }

    /** The frame's light {@code given}, turned into the part's coordinates, set and sent. */
    private static void turnLight(@Nullable Uniform light, @Nullable Vector3f given, Matrix3f normal) {
        if (light == null || given == null) {
            return;
        }
        Vector3f turned = BodyGpuMath.lightInPart(normal, given.x(), given.y(), given.z());
        light.set(turned.x(), turned.y(), turned.z());
        light.upload();
    }

    private static void letGoUnused() {
        Iterator<Mesh> meshes = MESHES.values().iterator();
        while (meshes.hasNext()) {
            Mesh mesh = meshes.next();
            if (frameCount - mesh.used > KEEP_FRAMES) {
                if (mesh.buffer != null) {
                    mesh.buffer.close();
                }
                meshes.remove();
            }
        }
    }

    private static void release() {
        for (Mesh mesh : MESHES.values()) {
            if (mesh.buffer != null) {
                mesh.buffer.close();
            }
        }
        MESHES.clear();
        BASE.clear();
        ACCENT.clear();
    }
}
