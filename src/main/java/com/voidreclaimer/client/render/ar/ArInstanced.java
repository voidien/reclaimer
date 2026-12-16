package com.voidreclaimer.client.render.ar;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

/**
 * The graphics card's half of the AR display's instanced layers ({@link ArInstances}, the {@code ar-instancing} PR): our core shader
 * {@code void_reclaimer:ar_instanced} (vanilla's {@code position_color} but for where a vertex and its colour come from), one vertex array
 * with the unit table bound per vertex and a layer's instances per instance ({@code glVertexAttribDivisor}, OpenGL 3.3), and one
 * {@code glDrawArraysInstanced} for each layer and render type. Vanilla's {@code VertexBuffer} and {@code ShaderInstance} take no
 * per-instance attributes (a shader's attributes are bound to its vertex format's names, and a {@code VertexBuffer} draws one instance), so
 * the shader's own attributes are found by name once it is linked. Without OpenGL 3.3 or the shader, {@link #ready} is false and the
 * renderer draws each shape every frame as before the cache. Render thread only.
 */
public final class ArInstanced {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String[] UNIT = {"BoxVertex", "SphereVertex", "CylinderVertex", "ConeVertex"};
    private static final String[] INSTANCE = {"Row0", "Row1", "Row2", "Tint", "Kind"};
    private static final int[] INSTANCE_SIZE = {4, 4, 4, 4, 1};
    private static final int[] INSTANCE_OFFSET = {ArInstances.ROWS, ArInstances.ROWS + 16, ArInstances.ROWS + 32, ArInstances.TINT,
            ArInstances.KIND};

    @Nullable
    private static ShaderInstance shader;
    /** The shader the vertex array was set up for: a resource reload makes a new one. */
    @Nullable
    private static ShaderInstance setUp;
    private static final int[] INSTANCE_AT = new int[INSTANCE.length];
    private static int array = -1;
    private static int table = -1;
    private static Boolean supported;
    private static boolean warned;

    private ArInstanced() {}

    /** Whether layers can be drawn instanced: OpenGL 3.3 and the shader loaded with every attribute it needs. */
    static boolean ready() {
        if (supported == null) {
            supported = GL.getCapabilities().OpenGL33;
        }
        if (!supported || shader == null) {
            warnOnce(supported ? "the shader void_reclaimer:ar_instanced did not load" : "OpenGL 3.3 is missing");
            return false;
        }
        if (setUp != shader && !setUp()) {
            warnOnce("the shader void_reclaimer:ar_instanced lacks an attribute");
            return false;
        }
        return true;
    }

    /**
     * Sends {@code bytes} (from 0 to its limit) to the instance buffer {@code buffer}, made when it is -1: {@code STATIC} for a layer's
     * first build, {@code DYNAMIC} for a changed one's. Returns the buffer.
     */
    static int upload(int buffer, ByteBuffer bytes, boolean changed) {
        RenderSystem.assertOnRenderThread();
        int id = buffer < 0 ? GlStateManager._glGenBuffers() : buffer;
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
        GlStateManager._glBufferData(GL15.GL_ARRAY_BUFFER, bytes, changed ? GL15.GL_DYNAMIC_DRAW : GL15.GL_STATIC_DRAW);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        return id;
    }

    /** Frees an instance buffer. */
    static void free(int buffer) {
        if (buffer >= 0) {
            RenderSystem.glDeleteBuffers(buffer);
        }
    }

    /** Starts a run of {@link #draw}s: binds the vertex array. The render type's states are set by the caller. */
    static void begin() {
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(array);
    }

    /** Draws {@code count} instances of {@code buffer} from instance {@code first}, {@code vertices} each, through {@code pose}. */
    static void draw(int buffer, int first, int count, int vertices, Matrix4f pose) {
        ShaderInstance using = shader;
        using.setDefaultUniforms(VertexFormat.Mode.TRIANGLES, pose, RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
        using.apply();
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        for (int i = 0; i < INSTANCE.length; i++) {
            GlStateManager._vertexAttribPointer(INSTANCE_AT[i], INSTANCE_SIZE[i], GL11.GL_FLOAT, false, ArInstances.STRIDE,
                    (long) first * ArInstances.STRIDE + INSTANCE_OFFSET[i]);
        }
        GL31.glDrawArraysInstanced(GL11.GL_TRIANGLES, 0, vertices, count);
    }

    /** Ends a run of {@link #draw}s: the shader, the vertex array and the buffer let go, as {@code VertexBuffer.drawWithShader} leaves them. */
    static void end() {
        if (shader != null) {
            shader.clear();
        }
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        VertexBuffer.unbind();
    }

    /** Finds the shader's attributes and sets up the vertex array: the unit table per vertex, the instance attributes per instance. */
    private static boolean setUp() {
        int program = shader.getId();
        int[] unitAt = new int[UNIT.length];
        for (int i = 0; i < UNIT.length; i++) {
            unitAt[i] = GL20.glGetAttribLocation(program, UNIT[i]);
        }
        for (int i = 0; i < INSTANCE.length; i++) {
            INSTANCE_AT[i] = GL20.glGetAttribLocation(program, INSTANCE[i]);
        }
        for (int at : unitAt) {
            if (at < 0) {
                return false;
            }
        }
        for (int at : INSTANCE_AT) {
            if (at < 0) {
                return false;
            }
        }
        if (array < 0) {
            array = GlStateManager._glGenVertexArrays();
            table = GlStateManager._glGenBuffers();
            float[] unit = ArInstances.unitTable();
            FloatBuffer floats = MemoryUtil.memAllocFloat(unit.length);
            try {
                floats.put(unit).flip();
                GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, table);
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, floats, GL15.GL_STATIC_DRAW);
            } finally {
                MemoryUtil.memFree(floats);
            }
        }
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(array);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, table);
        for (int i = 0; i < 16; i++) {
            GL20.glDisableVertexAttribArray(i);
        }
        for (int i = 0; i < UNIT.length; i++) {
            GlStateManager._enableVertexAttribArray(unitAt[i]);
            GlStateManager._vertexAttribPointer(unitAt[i], ArInstances.UNIT_FLOATS, GL11.GL_FLOAT, false, ArInstances.UNIT_STRIDE,
                    (long) i * ArInstances.UNIT_FLOATS * Float.BYTES);
            GL33.glVertexAttribDivisor(unitAt[i], 0);
        }
        for (int at : INSTANCE_AT) {
            GlStateManager._enableVertexAttribArray(at);
            GL33.glVertexAttribDivisor(at, 1);
        }
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        VertexBuffer.unbind();
        setUp = shader;
        return true;
    }

    private static void warnOnce(String why) {
        if (!warned) {
            warned = true;
            LOGGER.warn("AR layers drawn shape by shape each frame: {}", why);
        }
    }

    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Shaders {
        private Shaders() {}

        @SubscribeEvent
        static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), VoidReclaimer.id("ar_instanced"), DefaultVertexFormat.POSITION),
                    loaded -> shader = loaded);
        }
    }
}
