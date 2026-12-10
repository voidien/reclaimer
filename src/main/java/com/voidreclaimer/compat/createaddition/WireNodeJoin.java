package com.voidreclaimer.compat.createaddition;

import com.mrh0.createaddition.energy.IWireNode;
import com.voidreclaimer.api.control.GridJoin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Create Crafts &amp; Additions' wires as a grid join ({@link GridJoin}, Grid part 2c, the owner's answer {@code n1203g-cp2-joins-scope}):
 * a wire node (a connector, or any block entity that is an {@code IWireNode}) is joined to the node at the other end of each of its
 * wires. {@code IWireNode.getNodePos(i)} (Crafts &amp; Additions 1.7.2) gives that end as an absolute place: its {@code LocalNode} keeps
 * it relative to the node and adds the node's own place back (checked with {@code javap -c}); null for an empty node slot. Reads the
 * node's own slots only.
 */
public final class WireNodeJoin {
    private WireNodeJoin() {}

    public static GridJoin create() {
        return blockEntity -> blockEntity instanceof IWireNode node ? ends(node) : List.of();
    }

    /** The absolute places {@code node}'s wires end at. */
    static List<BlockPos> ends(IWireNode node) {
        int count = node.getNodeCount();
        List<BlockPos> ends = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            BlockPos end = node.getNodePos(i);
            if (end != null) {
                ends.add(end);
            }
        }
        return ends;
    }
}
