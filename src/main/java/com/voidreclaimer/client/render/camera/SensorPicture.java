package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.platform.NativeImage;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * One ship camera's SENSOR picture ({@code cam-stylized}, PR 6): the picture a Video Screen shows when its camera is not fed live (over
 * {@code cameraFeeds.liveFeeds}, farther than the watch range, not drawn yet), so a screen never goes blank. The benchmark's stylized
 * picture ({@link SensorPictureMath}): the blocks and things the client already has, within the camera's range, as depth bands with
 * edges on scan lines at 80 by 45, drawn on the CPU and uploaded; no second render. Each Sable vessel near the camera shows as its own
 * blocks, read in its plot and turned into the world by its drawn pose, in a colour of their own; a camera on a vessel looks from that
 * vessel's pose, as the live picture does. Its rows run top down (a plain texture, not a framebuffer).
 */
final class SensorPicture {
    private final ResourceLocation id;
    private DynamicTexture texture;
    private boolean drawn;

    SensorPicture(ResourceLocation id) {
        this.id = id;
    }

    ResourceLocation id() {
        return id;
    }

    boolean drawn() {
        return drawn && texture != null;
    }

    /** Its picture no longer counts (given to another camera) until drawn again. */
    void forget() {
        drawn = false;
    }

    /** Lets go of its texture; on the render thread. */
    void free() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            texture = null;
        }
        drawn = false;
    }

    /** Draws the picture from {@code eye}, turned by {@code turn} (world from camera), out to {@code range} blocks, and uploads it. */
    void draw(Minecraft mc, ClientLevel level, Vec3 eye, Quaternionf turn, double fov, int range, float partial) {
        CameraBenchMath.View view = SensorPictureMath.view(eye.x, eye.y, eye.z, fov);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        CameraBenchMath.Blocks solid = (x, y, z) -> !level.isOutsideBuildHeight(y) && !level.getBlockState(at.set(x, y, z)).isAir();
        List<CameraBenchMath.Point> points = SensorPictureMath.world(view, turn, range, solid, (sx, sy, sz) -> empty(level, sx, sy, sz),
                things(level, eye, range));
        SubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships != null) {
            for (var ship : ships.getAllSubLevels()) {
                if (!(ship instanceof ClientSubLevel vessel) || ship.isRemoved()) {
                    continue;
                }
                BoundingBox3dc box = ship.boundingBox();
                double dx = Math.max(0, Math.max(box.minX() - eye.x, eye.x - box.maxX()));
                double dy = Math.max(0, Math.max(box.minY() - eye.y, eye.y - box.maxY()));
                double dz = Math.max(0, Math.max(box.minZ() - eye.z, eye.z - box.maxZ()));
                if (dx * dx + dy * dy + dz * dz > (double) range * range) {
                    continue;
                }
                Pose3dc pose = vessel.renderPose(partial);
                BoundingBox3ic bounds = ship.getPlot().getBoundingBox();
                Vec3 local = pose.transformPositionInverse(eye);
                SensorPictureMath.hull(view, turn, range, solid,
                        new int[] {bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()},
                        new double[] {local.x, local.y, local.z}, (Vector3d p) -> pose.transformPosition(p), points);
            }
        }
        upload(mc, SensorPictureMath.draw(points, range, fov));
        drawn = true;
    }

    /** A section the client has no chunk for, outside the build height or holding only air: nothing in it to read. */
    private static boolean empty(ClientLevel level, int sx, int sy, int sz) {
        int index = level.getSectionIndexFromSectionY(sy);
        if (index < 0 || index >= level.getSectionsCount()) {
            return true;
        }
        LevelChunk chunk = level.getChunkSource().getChunk(sx, sz, false);
        return chunk == null || chunk.getSection(index).hasOnlyAir();
    }

    private static List<double[]> things(ClientLevel level, Vec3 eye, int range) {
        List<double[]> things = new ArrayList<>();
        double rangeSq = (double) range * range;
        for (Entity entity : level.entitiesForRendering()) {
            Vec3 centre = entity.getBoundingBox().getCenter();
            if (centre.distanceToSqr(eye) <= rangeSq) {
                things.add(new double[] {centre.x, centre.y, centre.z});
            }
        }
        return things;
    }

    private void upload(Minecraft mc, int[] argb) {
        if (texture == null) {
            texture = new DynamicTexture(SensorPictureMath.WIDTH, SensorPictureMath.HEIGHT, false);
            mc.getTextureManager().register(id, texture);
        }
        NativeImage image = texture.getPixels();
        for (int y = 0; y < SensorPictureMath.HEIGHT; y++) {
            for (int x = 0; x < SensorPictureMath.WIDTH; x++) {
                int c = argb[y * SensorPictureMath.WIDTH + x];
                // NativeImage keeps ABGR.
                image.setPixelRGBA(x, y, (c & 0xFF00FF00) | (c & 0xFF) << 16 | (c >> 16) & 0xFF);
            }
        }
        texture.upload();
    }
}
