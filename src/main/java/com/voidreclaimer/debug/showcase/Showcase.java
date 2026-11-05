package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.debug.showcase.blocks.BlocksWing;
import com.voidreclaimer.debug.showcase.bodies.BodiesWing;
import com.voidreclaimer.debug.showcase.earth.EarthGates;
import com.voidreclaimer.debug.showcase.earth.EarthVillage;
import com.voidreclaimer.debug.showcase.factory.FactoryWing;
import com.voidreclaimer.debug.showcase.ships.ShipsWing;
import com.voidreclaimer.debug.showcase.space.SpaceWing;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Every exhibit of the showcase, the hub first and then each wing by slot: the one list the command, the tour, the hub's directory and
 * the GameTests read, made from each wing's own list so the wings' builders never share a file.
 */
public final class Showcase {
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    private Showcase() {}

    public static List<Exhibit> all() {
        List<Exhibit> all = new ArrayList<>();
        all.add(HubExhibit.INSTANCE);
        for (List<Exhibit> wing : List.of(BlocksWing.exhibits(), FactoryWing.exhibits(), ShipsWing.exhibits(), BodiesWing.exhibits(),
                SpaceWing.exhibits(), EarthGates.exhibits(), EarthVillage.exhibits())) {
            all.addAll(wing);
        }
        all.sort(Comparator.comparing(Exhibit::wing).thenComparingInt(Exhibit::slot));
        check(all);
        return all;
    }

    public static Optional<Exhibit> byId(String id) {
        return all().stream().filter(exhibit -> exhibit.id().equals(id)).findFirst();
    }

    public static List<Exhibit> byWing(Wing wing) {
        return all().stream().filter(exhibit -> exhibit.wing() == wing).toList();
    }

    /** Where {@code exhibit} is built on {@code grid}, in its own dimension; null if the server has no such level. */
    @Nullable
    public static Site site(MinecraftServer server, Exhibit exhibit, ShowcaseGrid grid, @Nullable UUID owner, Set<String> flags) {
        ServerLevel level = server.getLevel(exhibit.dimension());
        if (level == null) {
            return null;
        }
        return new Site(level, exhibit.anchor(level, exhibit.slotAnchor(grid)), exhibit, owner, flags);
    }

    /**
     * Ids are unique and plain, and no two deep space exhibits' reserved slots overlap: two wings' builders who pick the same slot hear
     * it at once.
     */
    static void check(List<Exhibit> all) {
        Set<String> ids = new HashSet<>();
        List<Exhibit> placed = new ArrayList<>();
        for (Exhibit exhibit : all) {
            if (!ID.matcher(exhibit.id()).matches() || !ids.add(exhibit.id())) {
                throw new IllegalStateException("showcase exhibit id taken or not plain: " + exhibit.id());
            }
            if (exhibit == HubExhibit.INSTANCE || exhibit.dimension() != ModDimensions.DEEP_SPACE) {
                continue;
            }
            BoundingBox mine = ShowcaseGrid.WORLD.reserved(exhibit.wing(), exhibit.slot(), exhibit.span());
            for (Exhibit other : placed) {
                if (other.wing() == exhibit.wing() && mine.intersects(ShowcaseGrid.WORLD.reserved(other.wing(), other.slot(), other.span()))) {
                    throw new IllegalStateException("showcase exhibits " + other.id() + " and " + exhibit.id() + " share a slot");
                }
            }
            placed.add(exhibit);
        }
    }
}
