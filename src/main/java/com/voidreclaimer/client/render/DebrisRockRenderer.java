package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.weather.DebrisRock;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * Draws a debris rock as one of two stones (model kit models), tumbling about its middle. Up to 24 fly round one body, so each is a
 * {@link StillMesh} worked out at its first draw, not a GeckoLib entity. Which stone it is and how it turns come from its entity id alone:
 * nothing about them is saved or sent. A resource reload makes a new renderer, and so new meshes.
 */
public class DebrisRockRenderer extends EntityRenderer<DebrisRock> {
    /** The stones, by {@link #stone}. */
    static final String[] STONES = {"debris_rock", "debris_rock_long"};
    /** The middle of a stone, in blocks over its foot: the middle of the rock's 0.6 box too. */
    static final float MIDDLE = 4.8f / 16f;
    /** The slowest a rock turns about an axis, in radians a tick, and how much faster the fastest does. */
    private static final float SLOWEST_TURN = 0.05f;
    private static final float TURN_SPREAD = 0.08f;
    /** What makes ten bits of a hash a share of one. */
    private static final int BITS = 0x3FF;

    private final StillMesh[] meshes = new StillMesh[STONES.length];
    private final ResourceLocation[] textures = new ResourceLocation[STONES.length];
    private final Quaternionf turn = new Quaternionf();

    public DebrisRockRenderer(EntityRendererProvider.Context context) {
        super(context);
        for (int i = 0; i < STONES.length; i++) {
            textures[i] = VoidReclaimer.id("textures/entity/" + STONES[i] + ".png");
        }
    }

    @Override
    public void render(DebrisRock rock, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        long started = FrameCost.start();
        int stone = stone(rock.getId());
        StillMesh mesh = mesh(stone);
        if (mesh != null) {
            poseStack.pushPose();
            poseStack.translate(0f, MIDDLE, 0f);
            poseStack.mulPose(turn(turn, rock.getId(), rock.tickCount + partialTicks));
            mesh.draw(poseStack.last(), buffer.getBuffer(RenderType.entityCutoutNoCull(textures[stone])), packedLight);
            poseStack.popPose();
        }
        super.render(rock, entityYaw, partialTicks, poseStack, buffer, packedLight);
        FrameCost.end(FrameCost.DEBRIS_ROCK, started);
    }

    /** A rock shows at full brightness wherever it flies, as it always has: it must be seen coming. */
    @Override
    protected int getBlockLightLevel(DebrisRock rock, BlockPos pos) {
        return LightTexture.block(LightTexture.FULL_BRIGHT);
    }

    /** Null while a resource pack leaves the model out. */
    @Nullable
    private StillMesh mesh(int stone) {
        if (meshes[stone] == null) {
            BakedGeoModel model = GeckoLibCache.getBakedModels().get(VoidReclaimer.id("geo/entity/" + STONES[stone] + ".geo.json"));
            if (model != null) {
                meshes[stone] = StillMesh.of(model, 0f, MIDDLE, 0f);
            }
        }
        return meshes[stone];
    }

    /** Which of the {@link #STONES} the rock with this entity id is. */
    static int stone(int id) {
        return Math.floorMod(Mth.murmurHash3Mixer(id), STONES.length);
    }

    /** Sets {@code into} to how the rock with this entity id is turned at {@code age} ticks: about two axes, each from a start and at a rate of its own. */
    static Quaternionf turn(Quaternionf into, int id, float age) {
        int hash = Mth.murmurHash3Mixer(id);
        float yaw = angle(hash >>> 1, hash >>> 6, age);
        float pitch = angle(hash >>> 11, hash >>> 21, age);
        return into.rotationY(yaw).rotateX(pitch);
    }

    private static float angle(int startBits, int rateBits, float age) {
        float start = (startBits & BITS) * Mth.TWO_PI / (BITS + 1);
        return start + age * (SLOWEST_TURN + TURN_SPREAD * (rateBits & BITS) / BITS);
    }

    @Override
    public ResourceLocation getTextureLocation(DebrisRock rock) {
        return textures[stone(rock.getId())];
    }
}
