package com.voidreclaimer.debug;

import com.voidreclaimer.control.BlockFinder;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug blockid [pos]} (the owner's answer {@code n1209n-idea-debug-blockid}): the block looked at, or at
 * {@code pos}: its block entity's stable id ({@link BlockIdentity}, the id a pin or a Control Panel row keeps), never giving one, and what
 * {@link BlockFinder} returns for that id from that place: where it finds the block, and where that is in the world. A pin that stays
 * "not found", or a row that lost its block after a ship was assembled, starts here. Read-only: a block that holds its id is found at its
 * own place, so the finder neither searches nor gives a copy a fresh id.
 */
public final class BlockIdReadout {
    private BlockIdReadout() {}

    /** What is known of one block, for {@link #lines}. {@code found} is the finder's answer, read only when the block has an id. */
    record Facts(String block, BlockPos pos, boolean hasEntity, Optional<UUID> id, boolean refused, boolean inPlot, boolean lingering,
                 Optional<BlockFinder.Found> found) {}

    public static int show(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        BlockEntity entity = level.getBlockEntity(pos);
        Optional<UUID> id = entity == null ? Optional.empty() : BlockIdentity.existing(entity);
        Optional<BlockFinder.Found> found = id.flatMap(held -> BlockFinder.find(level, held, pos, null));
        Facts facts = new Facts(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString(), pos, entity != null, id,
                entity != null && BlockIdentity.refused(entity), Ships.inPlots(level, pos), Ships.lingering(level, pos), found);
        List<String> lines = lines(facts);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return id.isPresent() ? 1 : 0;
    }

    /** The readout: the block and its place, its id (or why it has none) and the finder's answer. */
    static List<String> lines(Facts facts) {
        List<String> lines = new ArrayList<>();
        BlockPos pos = facts.pos();
        String where = facts.lingering() ? ", in a removed ship's lingering plot" : facts.inPlot() ? ", in a ship's plot" : "";
        lines.add(facts.block() + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + where);
        if (!facts.hasEntity()) {
            lines.add("  no block entity: no id, a reference to it stays by place");
            return lines;
        }
        if (facts.id().isEmpty()) {
            lines.add(facts.refused()
                    ? "  no id: its class saves no attachments, so a reference to it stays by place"
                    : "  no id yet: one is given at the first reference (a pin, a Control Panel row)");
            return lines;
        }
        lines.add("  id " + facts.id().get());
        lines.add(facts.found().map(found -> {
            Vec3 world = found.world();
            BlockPos at = found.place();
            String place = at.equals(pos) ? "here" : "at " + at.getX() + " " + at.getY() + " " + at.getZ();
            return String.format(Locale.ROOT, "  the finder finds it %s, at %.1f %.1f %.1f in the world", place, world.x, world.y, world.z);
        }).orElse("  the finder finds nothing: it never reads a lingering plot or an unloaded chunk"));
        return lines;
    }
}
