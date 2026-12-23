package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * A GeckoLib model at rest, worked out once into plain numbers about a middle of its own: for a thing that only ever turns as a whole and of
 * which there are many in view. Drawing it walks no bones and allocates nothing.
 */
final class StillMesh {
    /** x, y, z, u, v of each corner, then the normal its four corners share. */
    private static final int CORNER = 5;
    private static final int QUAD = 4 * CORNER + 3;

    private final float[] quads;
    private final Vector3f point = new Vector3f();
    private final Vector3f normal = new Vector3f();

    private StillMesh(float[] quads) {
        this.quads = quads;
    }

    /** The model with ({@code x}, {@code y}, {@code z}), in blocks, moved to the origin. */
    static StillMesh of(BakedGeoModel model, float x, float y, float z) {
        List<float[]> found = new ArrayList<>();
        PoseStack pose = new PoseStack();
        pose.translate(-x, -y, -z);
        for (GeoBone bone : model.topLevelBones()) {
            add(bone, java.util.Set.of(), pose, found);
        }
        return new StillMesh(joined(found));
    }

    /** One bone with what hangs on it, but not the bones named in {@code without}; ({@code x}, {@code y}, {@code z}), in blocks, moved to the origin. */
    static StillMesh of(GeoBone bone, java.util.Set<String> without, float x, float y, float z) {
        List<float[]> found = new ArrayList<>();
        PoseStack pose = new PoseStack();
        pose.translate(-x, -y, -z);
        add(bone, without, pose, found);
        return new StillMesh(joined(found));
    }

    private static float[] joined(List<float[]> found) {
        float[] all = new float[found.size() * QUAD];
        for (int i = 0; i < found.size(); i++) {
            System.arraycopy(found.get(i), 0, all, i * QUAD, QUAD);
        }
        return all;
    }

    private static void add(GeoBone bone, java.util.Set<String> without, PoseStack pose, List<float[]> found) {
        pose.pushPose();
        // An animation may be playing on the shared model: its rest is what GeckoLib kept before the first one.
        BoneSnapshot rest = bone.getInitialSnapshot();
        RenderUtil.translateToPivotPoint(pose, bone);
        pose.mulPose(new Quaternionf().rotationZYX(rest == null ? bone.getRotZ() : rest.getRotZ(), rest == null ? bone.getRotY() : rest.getRotY(),
                rest == null ? bone.getRotX() : rest.getRotX()));
        RenderUtil.translateAwayFromPivotPoint(pose, bone);
        for (GeoCube cube : bone.getCubes()) {
            pose.pushPose();
            RenderUtil.translateToPivotPoint(pose, cube);
            RenderUtil.rotateMatrixAroundCube(pose, cube);
            RenderUtil.translateAwayFromPivotPoint(pose, cube);
            for (GeoQuad quad : cube.quads()) {
                if (quad != null) {
                    found.add(flat(quad, pose.last().pose(), pose.last().normal()));
                }
            }
            pose.popPose();
        }
        for (GeoBone child : bone.getChildBones()) {
            if (!without.contains(child.getName())) {
                add(child, without, pose, found);
            }
        }
        pose.popPose();
    }

    private static float[] flat(GeoQuad quad, Matrix4f pose, Matrix3f turn) {
        float[] flat = new float[QUAD];
        int at = 0;
        for (GeoVertex vertex : quad.vertices()) {
            Vector3f corner = pose.transformPosition(new Vector3f(vertex.position()));
            flat[at++] = corner.x;
            flat[at++] = corner.y;
            flat[at++] = corner.z;
            flat[at++] = vertex.texU();
            flat[at++] = vertex.texV();
        }
        Vector3f normal = turn.transform(new Vector3f(quad.normal()));
        flat[at++] = normal.x;
        flat[at++] = normal.y;
        flat[at] = normal.z;
        return flat;
    }

    /** Draws it as {@code pose} has it, in white and unhurt. */
    void draw(PoseStack.Pose pose, VertexConsumer into, int light) {
        draw(pose, into, light, -1);
    }

    /** As {@link #draw(PoseStack.Pose, VertexConsumer, int)}, in {@code colour}: an accent's glow. */
    void draw(PoseStack.Pose pose, VertexConsumer into, int light, int colour) {
        Matrix4f place = pose.pose();
        for (int quad = 0; quad < quads.length; quad += QUAD) {
            int facing = quad + 4 * CORNER;
            pose.transformNormal(quads[facing], quads[facing + 1], quads[facing + 2], normal);
            for (int at = quad; at < facing; at += CORNER) {
                place.transformPosition(quads[at], quads[at + 1], quads[at + 2], point);
                into.addVertex(point.x, point.y, point.z, colour, quads[at + 3], quads[at + 4], OverlayTexture.NO_OVERLAY, light, normal.x, normal.y, normal.z);
            }
        }
    }
}
