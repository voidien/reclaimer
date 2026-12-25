package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * {@code debug charge [radius]}: fills the Forge Energy of every block that keeps some within {@code radius} of a point, in the world
 * and aboard the ships near it (whose blocks are in their plots, far from where they fly), measured where each block really is. For a
 * look at a machine or a Gravity Generator without wiring up a source, as charging the tour's gravity deck by hand needed.
 */
public final class DebugCharge {
    /** How far a charge reaches when no radius is given, in blocks. */
    public static final int RADIUS = 8;
    /** More calls than this to fill one block means it takes energy as fast as it is given: it is filled as far as that went. 256 fills a
     * Hull Battery, which takes 1,000 FE a call, to its 100,000. */
    private static final int MOST_CALLS = 256;

    private DebugCharge() {}

    /** A block that was charged: where it is, what it is, and how much it took. */
    public record Charged(BlockPos pos, String block, boolean aboard, int took, int stored, int capacity) {}

    /** Charges every block with energy within {@code radius} of {@code at}; returns what took any, the world's first, then each ship's. */
    public static List<Charged> near(ServerLevel level, Vec3 at, double radius) {
        List<Charged> out = new ArrayList<>();
        int chunkReach = SectionPos.blockToSectionCoord(radius) + 1;
        int cx = SectionPos.blockToSectionCoord(at.x);
        int cz = SectionPos.blockToSectionCoord(at.z);
        for (int x = cx - chunkReach; x <= cx + chunkReach; x++) {
            for (int z = cz - chunkReach; z <= cz + chunkReach; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockPos pos : List.copyOf(chunk.getBlockEntities().keySet())) {
                    if (Vec3.atCenterOf(pos).distanceTo(at) <= radius) {
                        charge(level, pos, false, out);
                    }
                }
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (var any : List.copyOf(container.getAllSubLevels())) {
                if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                    continue;
                }
                for (BlockPos pos : Ships.blocksOf(level, ship)) {
                    if (ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).distanceTo(at) <= radius) {
                        charge(level, pos, true, out);
                    }
                }
            }
        }
        return out;
    }

    private static void charge(ServerLevel level, BlockPos pos, boolean aboard, List<Charged> out) {
        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (energy == null || !energy.canReceive()) {
            return;
        }
        int took = 0;
        if (level.getBlockEntity(pos) instanceof com.voidreclaimer.ship.jump.JumpDriveBlockEntity drive) {
            // It takes its charge rate a tick from every source together, so no number of calls in one tick fills it.
            took = (int) Math.min(Integer.MAX_VALUE, drive.fillForDebug());
        }
        for (int i = 0; i < MOST_CALLS; i++) {
            int now = energy.receiveEnergy(Integer.MAX_VALUE, false);
            if (now <= 0) {
                break;
            }
            took += now;
        }
        if (took > 0) {
            BlockEntity entity = level.getBlockEntity(pos);
            String block = entity == null ? "?" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).toString();
            out.add(new Charged(pos.immutable(), block, aboard, took, energy.getEnergyStored(), energy.getMaxEnergyStored()));
        }
    }

    /** The lines the command says: how many blocks took energy, then one line for each, at most {@code most} of them. */
    public static List<String> lines(List<Charged> charged, double radius, int most) {
        List<String> out = new ArrayList<>();
        if (charged.isEmpty()) {
            out.add("Nothing within " + (int) radius + " blocks took any energy");
            return out;
        }
        out.add("Charged " + charged.size() + " block" + (charged.size() == 1 ? "" : "s") + " within " + (int) radius + " blocks:");
        for (Charged one : charged.subList(0, Math.min(most, charged.size()))) {
            out.add(String.format(java.util.Locale.ROOT, "  %s at %d %d %d%s: +%d FE, now %d / %d", one.block(), one.pos().getX(), one.pos().getY(), one.pos().getZ(),
                    one.aboard() ? " (aboard a ship)" : "", one.took(), one.stored(), one.capacity()));
        }
        if (charged.size() > most) {
            out.add("  and " + (charged.size() - most) + " more");
        }
        return out;
    }
}
