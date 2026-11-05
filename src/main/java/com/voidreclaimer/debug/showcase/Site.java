package com.voidreclaimer.debug.showcase;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Where one exhibit is being built: its level, its anchor (the middle of its floor's top) and who asked. Exhibits work only from here,
 * so the same exhibit builds in a world, at a GameTest's grid, or on Earth. {@code flags} let a GameTest skip slow parts.
 */
public record Site(ServerLevel level, BlockPos anchor, Exhibit exhibit, @Nullable UUID owner, Set<String> flags) {
    /** A flag a GameTest sets to skip healing a whole Earth sector. */
    public static final String SKIP_HEAL = "skip_heal";

    /** A place from the anchor. */
    public BlockPos at(int x, int y, int z) {
        return anchor.offset(x, y, z);
    }

    public BlockPos at(BlockPos rel) {
        return anchor.offset(rel);
    }

    public BoundingBox bounds() {
        return exhibit.bounds().at(anchor);
    }

    /** Where the label stands: by the front edge, left of the middle, where the viewer looks first. */
    public BlockPos labelPos() {
        return anchor.offset(-2, 0, exhibit.bounds().minZ() + 2);
    }

    /** Where the supply chest stands: by the front edge, right of the middle. */
    public BlockPos chestPos() {
        return anchor.offset(2, 0, exhibit.bounds().minZ() + 2);
    }

    /** The name of the exhibit's {@code n}th ship: the showcase finds and removes its own ships by it before a build. */
    public String shipName(int n) {
        return ShowcaseBuilder.SHIP_PREFIX + exhibit.id() + (n == 0 ? "" : " " + n);
    }

    /** A lasting id for the exhibit's {@code n}th shell or other entity, the same in every build. */
    public UUID entityId(int n) {
        return UUID.nameUUIDFromBytes(("void_reclaimer:showcase/" + exhibit.id() + "/" + n).getBytes(StandardCharsets.UTF_8));
    }

    public boolean flag(String flag) {
        return flags.contains(flag);
    }
}
