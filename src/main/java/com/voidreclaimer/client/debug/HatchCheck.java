package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.render.FrameClock;
import com.voidreclaimer.hull.HatchMesh;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /vrclient hatches}: where the Sliding Hatch panels near you are drawn ({@link HatchMesh}, the hatch-shut-in-mesh hand-off): in
 * the chunk mesh, going into it (the renderer still draws the panel until a mesh with it is surely on screen), held where it is until a
 * mesh without it is, or drawn by the renderer, with the frames or ticks each has been so (row n1201f-hatch-mesh-readout). The world's own
 * chunks and the loaded ships'. In chat and in the log ({@code [hatches]}). Read only: it changes no hand-off and draws nothing.
 */
public final class HatchCheck {
    /** How far from your eyes a hatch is counted, in blocks. */
    static final int RADIUS = 64;
    /** The most hatches out of the mesh named one by one, nearest first. */
    static final int MOST_LISTED = 12;

    /**
     * One hatch as its renderer sees it: where it is (on a ship, its place in the ship's plot), how far from your eyes, whether its panel
     * is in the mesh or on its way there, whether it is held, the frames since a mesh build read its present hand-off (-1: none yet) and
     * the ticks since it was held.
     */
    public record Hatch(BlockPos pos, double distance, boolean meshed, boolean holding, int framesSinceBuilt, float heldTicks) {}

    private HatchCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("hatches").executes(c -> {
            Minecraft mc = Minecraft.getInstance();
            List<String> lines = mc.player == null || mc.level == null ? List.of("Hatches: no player.") : lines(hatches(mc.level, mc.player));
            for (String line : lines) {
                c.getSource().sendSuccess(() -> Component.literal(line), false);
                VoidReclaimer.LOGGER.info("[hatches] {}", line);
            }
            return 1;
        });
    }

    private static List<Hatch> hatches(ClientLevel level, LocalPlayer player) {
        Vec3 eyes = player.getEyePosition();
        long tick = level.getGameTime();
        int frame = FrameClock.frame();
        List<Hatch> found = new ArrayList<>();
        int chunks = (RADIUS >> 4) + 1;
        ChunkPos middle = player.chunkPosition();
        for (int x = -chunks; x <= chunks; x++) {
            for (int z = -chunks; z <= chunks; z++) {
                if (level.getChunkSource().getChunkNow(middle.x + x, middle.z + z) instanceof LevelChunk chunk) {
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        add(found, entity, Vec3.atCenterOf(entity.getBlockPos()).distanceTo(eyes), tick, frame);
                    }
                }
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (SubLevel ship : container.getAllSubLevels()) {
                for (var holder : ship.getPlot().getLoadedChunks()) {
                    LevelChunk chunk = holder.getChunk();
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        double distance = ship.logicalPose().transformPosition(Vec3.atCenterOf(entity.getBlockPos())).distanceTo(eyes);
                        add(found, entity, distance, tick, frame);
                    }
                }
            }
        }
        return found;
    }

    private static void add(List<Hatch> found, BlockEntity entity, double distance, long tick, int frame) {
        if (entity instanceof SlidingHatchBlockEntity hatch && distance <= RADIUS) {
            HatchMesh mesh = hatch.mesh();
            found.add(new Hatch(hatch.getBlockPos(), distance, mesh.meshed(), mesh.holding(), mesh.framesSinceBuilt(frame),
                    mesh.holding() ? mesh.sinceHold(tick, 0f) : 0f));
        }
    }

    /** Where a hatch's panel is drawn: "in the mesh", "going into the mesh", "held" or "drawn by the renderer". */
    static String where(Hatch hatch) {
        if (hatch.meshed()) {
            return hatch.framesSinceBuilt() >= HatchMesh.SETTLE_FRAMES ? "in the mesh" : "going into the mesh";
        }
        return hatch.holding() ? "held" : "drawn by the renderer";
    }

    /**
     * The readout: a head line counting the hatches within {@link #RADIUS} blocks by where each is drawn, then one line for each out of
     * the mesh, nearest first, at most {@link #MOST_LISTED}.
     */
    static List<String> lines(List<Hatch> hatches) {
        if (hatches.isEmpty()) {
            return List.of("Hatches: none within " + RADIUS + " blocks.");
        }
        List<Hatch> sorted = hatches.stream().sorted(Comparator.comparingDouble(Hatch::distance)).toList();
        int inMesh = 0;
        int goingIn = 0;
        int held = 0;
        int renderer = 0;
        int newestInMesh = Integer.MAX_VALUE;
        for (Hatch hatch : sorted) {
            switch (where(hatch)) {
                case "in the mesh" -> {
                    inMesh++;
                    newestInMesh = Math.min(newestInMesh, hatch.framesSinceBuilt());
                }
                case "going into the mesh" -> goingIn++;
                case "held" -> held++;
                default -> renderer++;
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add("Hatches within " + RADIUS + " blocks: " + sorted.size() + ": " + inMesh + " in the mesh"
                + (inMesh > 0 ? " (the newest read by a build " + frames(newestInMesh) + " ago)" : "") + ", " + goingIn + " going into the mesh, "
                + held + " held, " + renderer + " drawn by the renderer.");
        List<Hatch> out = sorted.stream().filter(hatch -> !where(hatch).equals("in the mesh")).toList();
        for (Hatch hatch : out.subList(0, Math.min(MOST_LISTED, out.size()))) {
            lines.add("  " + hatch.pos().getX() + " " + hatch.pos().getY() + " " + hatch.pos().getZ() + " ("
                    + String.format(Locale.ROOT, "%.1f", hatch.distance()) + " blocks): " + detail(hatch));
        }
        if (out.size() > MOST_LISTED) {
            lines.add("  and " + (out.size() - MOST_LISTED) + " more out of the mesh.");
        }
        return lines;
    }

    private static String detail(Hatch hatch) {
        String build = hatch.framesSinceBuilt() < 0 ? "no mesh build has read it yet" : "a mesh build read it " + frames(hatch.framesSinceBuilt()) + " ago";
        return switch (where(hatch)) {
            case "going into the mesh" -> "going into the mesh, " + build + " (the renderer stops at " + HatchMesh.SETTLE_FRAMES + " frames)";
            case "held" -> "held " + String.format(Locale.ROOT, "%.1f", hatch.heldTicks()) + " ticks (at most " + HatchMesh.MOST_HOLD_TICKS
                    + ") for a mesh without it, " + build;
            default -> "drawn by the renderer";
        };
    }

    private static String frames(int frames) {
        return frames + (frames == 1 ? " frame" : " frames");
    }
}
