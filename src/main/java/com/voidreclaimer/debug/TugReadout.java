package com.voidreclaimer.debug;

import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code debug tug} (idea n1130e-debug-tug, 2026-11-30): what an Asteroid Tug or a Mag Clamp holds and why, read from its block entity:
 * whether it stands on a ship (either works only built into one), its status, what it holds, whether that is loaded and whether the joint
 * holds it now. Before, {@code debug clamp} read Docking Clamps only, and a tug or Mag Clamp showed only through a computer. Read only.
 */
public final class TugReadout {
    private TugReadout() {
    }

    /** The lines for the Asteroid Tug or Mag Clamp at {@code pos}; empty when the block there is neither. */
    public static List<String> lines(ServerLevel level, BlockPos pos) {
        List<String> lines = new ArrayList<>();
        if (level.getBlockEntity(pos) instanceof AsteroidTugBlockEntity tug) {
            lines.add("Asteroid Tug at " + pos.toShortString() + ", " + on(level, pos) + "; status " + name(tug.status()));
            lines.addAll(tug.debugLines(level));
        } else if (level.getBlockEntity(pos) instanceof MagClampBlockEntity clamp) {
            lines.add("Mag Clamp at " + pos.toShortString() + ", " + on(level, pos) + "; status " + name(clamp.status()));
            lines.add(String.format(Locale.ROOT, "On: %s (by a computer: %s); energy %d / %d FE", yes(clamp.isOn()), yes(clamp.computerOn()),
                    clamp.storedEnergy(), clamp.energyCapacity()));
            UUID held = clamp.held();
            MagClampBlockEntity.Aim aim = clamp.aim();
            lines.add(held != null
                    ? "Holds ship " + shortId(held) + ", " + loaded(level, held) + "; the joint holds it now: " + yes(clamp.jointHolds())
                    : "Holds no ship; " + (aim != null ? "pulling ship " + shortId(aim.ship()) + ", " + loaded(level, aim.ship()) : "not pulling"));
        }
        return lines;
    }

    /** Whether ship {@code id} is loaded in {@code level}. */
    public static String loaded(ServerLevel level, UUID id) {
        return SubLevelContainer.getContainer(level).getSubLevel(id) instanceof ServerSubLevel found && !found.isRemoved() ? "loaded" : "not loaded here";
    }

    private static String on(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        return ship == null ? "in the world, on no ship" : "on ship " + shortId(ship.getUniqueId());
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }

    private static String yes(boolean value) {
        return value ? "yes" : "no";
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
