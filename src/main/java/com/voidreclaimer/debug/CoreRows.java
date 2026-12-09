package com.voidreclaimer.debug;

import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.ship.Ships;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code core list}'s second look (idea i111): a row of a player's Backup Core list against what is really at its place. The list
 * is the player's own saved copy, and a row that outlived its core, or a core that changed while its row did not, shows only when
 * the two are read side by side. Reads what is loaded and loads nothing.
 */
public final class CoreRows {
    private CoreRows() {}

    /** What stands at a row's place: no level by that name, a place that is not loaded, no core, or the core there. */
    record Found(boolean level, boolean loaded, @Nullable UUID id, @Nullable UUID owner, int charges, String name) {
        static final Found NO_LEVEL = new Found(false, false, null, null, 0, "");
        static final Found NOT_LOADED = new Found(true, false, null, null, 0, "");
        static final Found NO_CORE = new Found(true, true, null, null, 0, "");

        static Found core(UUID id, @Nullable UUID owner, int charges, String name) {
            return new Found(true, true, id, owner, charges, name);
        }
    }

    /** The row against the world as it is loaded now, for the player {@code owner}: one line of plain words. */
    public static String really(MinecraftServer server, UUID owner, BackupCoreList.Entry entry) {
        return verdict(entry, owner, find(server, entry));
    }

    /**
     * Under a row: the spot a respawn at its core would take and why sides were refused ({@code Tether.spotLine}, n1130y-core-list-spot),
     * or null when no core is loaded there to read. Loads nothing.
     */
    @Nullable
    public static String spot(MinecraftServer server, BackupCoreList.Entry entry) {
        ServerLevel level = server.getLevel(entry.pos().dimension());
        if (find(server, entry).id() == null || level == null) {
            return null;
        }
        return com.voidreclaimer.tether.Tether.spotLine(level, entry.pos().pos());
    }

    private static Found find(MinecraftServer server, BackupCoreList.Entry entry) {
        ServerLevel level = server.getLevel(entry.pos().dimension());
        BlockPos pos = entry.pos().pos();
        if (level == null) {
            return Found.NO_LEVEL;
        }
        // A core aboard a ship is listed by the ship's own coordinates: with the ship unloaded there is nothing to read.
        if (!level.isLoaded(pos) || Ships.inPlots(level, pos) && Ships.shipAt(level, pos) == null) {
            return Found.NOT_LOADED;
        }
        return level.getBlockEntity(pos) instanceof BackupCoreBlockEntity core ? Found.core(core.id(), core.owner(), core.charges(), core.name()) : Found.NO_CORE;
    }

    /** What is wrong with the row, each thing named, or that it matches. */
    static String verdict(BackupCoreList.Entry entry, UUID owner, Found found) {
        if (!found.level()) {
            return "really: no such dimension on this server";
        }
        if (!found.loaded()) {
            return "really: not loaded, nothing to compare";
        }
        if (found.id() == null) {
            return "really: NO Backup Core at that place";
        }
        java.util.List<String> wrong = new java.util.ArrayList<>();
        Optional<UUID> listed = entry.core();
        if (listed.isPresent() && !listed.get().equals(found.id())) {
            wrong.add("another core is there (id " + found.id() + ")");
        } else if (listed.isEmpty()) {
            wrong.add("the row has no id, the core's is " + found.id());
        }
        if (!owner.equals(found.owner())) {
            wrong.add(found.owner() == null ? "the core has no owner" : "the core is owned by " + found.owner());
        }
        if (found.charges() != entry.charges()) {
            wrong.add("the core has " + found.charges() + " charges");
        }
        if (!found.name().equals(entry.name())) {
            wrong.add("the core is named \"" + found.name() + "\"");
        }
        return wrong.isEmpty() ? "really: matches the core there" : "really: DIFFERS: " + String.join("; ", wrong);
    }
}
