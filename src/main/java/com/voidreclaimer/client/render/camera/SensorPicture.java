package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.platform.NativeImage;
import com.voidreclaimer.debug.FrameCost;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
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
    /** Its two textures' ids and the textures, which take turns ({@link SensorPictureMath.Swap}). */
    private final ResourceLocation[] ids;
    private final DynamicTexture[] textures = new DynamicTexture[2];
    private final SensorPictureMath.Swap swap = new SensorPictureMath.Swap();
    private boolean drawn;

    SensorPicture(ResourceLocation id) {
        this.ids = new ResourceLocation[] {id, id.withSuffix("_b")};
    }

    /** The texture shown now. */
    ResourceLocation id() {
        return ids[Math.max(0, swap.shown())];
    }

    boolean drawn() {
        return drawn && swap.shown() >= 0 && textures[swap.shown()] != null;
    }

    /** Its picture no longer counts (given to another camera) until drawn again. */
    void forget() {
        drawn = false;
    }

    /** Lets go of its textures; on the render thread. */
    void free() {
        for (int i = 0; i < textures.length; i++) {
            if (textures[i] != null) {
                Minecraft.getInstance().getTextureManager().release(ids[i]);
                textures[i] = null;
            }
        }
        swap.reset();
        drawn = false;
    }

    /** Draws the picture from {@code eye}, turned by {@code turn} (world from camera), out to {@code range} blocks, and uploads it. */
    void draw(Minecraft mc, ClientLevel level, Vec3 eye, Quaternionf turn, double fov, int range, float partial) {
        long stage = FrameCost.start();
        CameraBenchMath.View view = SensorPictureMath.view(eye.x, eye.y, eye.z, fov);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        CameraBenchMath.Blocks solid = (x, y, z) -> !level.isOutsideBuildHeight(y) && !level.getBlockState(at.set(x, y, z)).isAir();
        SensorPictureMath.SectionBlocks world = new SensorPictureMath.SectionBlocks(new ClientSections(level));
        List<CameraBenchMath.Point> points = SensorPictureMath.world(view, turn, range, world, world, things(level, eye, range));
        FrameCost.end(FrameCost.CAMERA_SENSOR_WORLD, stage);
        stage = FrameCost.start();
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
        FrameCost.end(FrameCost.CAMERA_SENSOR_VESSELS, stage);
        stage = FrameCost.start();
        int[] picture = SensorPictureMath.draw(points, range, fov);
        FrameCost.end(FrameCost.CAMERA_SENSOR_DRAW, stage);
        stage = FrameCost.start();
        upload(mc, picture);
        FrameCost.end(FrameCost.CAMERA_SENSOR_UPLOAD, stage);
        drawn = true;
    }

    /**
     * The client's sections for one picture: a section's blocks, or null when the client has no chunk for it, it is outside the build
     * height or it holds only air. Each chunk is found once a picture, as the picture asks for every section of a column (its loops run
     * the column's sections apart, so the last chunk alone would not do).
     */
    private static final class ClientSections implements SensorPictureMath.SectionSource {
        private final ClientLevel level;
        /** The chunks found so far, by {@link ChunkPos#asLong}; the client had none where the value is null. */
        private final Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();

        ClientSections(ClientLevel level) {
            this.level = level;
        }

        @Override
        public SensorPictureMath.Section section(int sx, int sy, int sz) {
            int index = level.getSectionIndexFromSectionY(sy);
            if (index < 0 || index >= level.getSectionsCount()) {
                return null;
            }
            long key = ChunkPos.asLong(sx, sz);
            LevelChunk chunk = chunks.get(key);
            if (chunk == null && !chunks.containsKey(key)) {
                chunk = level.getChunkSource().getChunk(sx, sz, false);
                chunks.put(key, chunk);
            }
            if (chunk == null) {
                return null;
            }
            LevelChunkSection section = chunk.getSection(index);
            return section.hasOnlyAir() ? null : (x, y, z) -> !section.getBlockState(x, y, z).isAir();
        }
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

    /** Uploads {@code argb} into the texture not shown, which is then shown; nothing when it is the picture shown already. */
    private void upload(Minecraft mc, int[] argb) {
        int slot = swap.next(argb);
        if (slot < 0) {
            return;
        }
        if (textures[slot] == null) {
            textures[slot] = new DynamicTexture(SensorPictureMath.WIDTH, SensorPictureMath.HEIGHT, false);
            mc.getTextureManager().register(ids[slot], textures[slot]);
        }
        NativeImage image = textures[slot].getPixels();
        for (int y = 0; y < SensorPictureMath.HEIGHT; y++) {
            for (int x = 0; x < SensorPictureMath.WIDTH; x++) {
                int c = argb[y * SensorPictureMath.WIDTH + x];
                // NativeImage keeps ABGR.
                image.setPixelRGBA(x, y, (c & 0xFF00FF00) | (c & 0xFF) << 16 | (c >> 16) & 0xFF);
            }
        }
        textures[slot].upload();
    }
}
