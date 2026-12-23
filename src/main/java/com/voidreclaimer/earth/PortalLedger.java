package com.voidreclaimer.earth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/**
 * What {@link PortalLoads} knows of each thing it took through the Atmospheric Portal, the pure part: its last crossing's number, where it
 * is and its whole tag. A copy with a lower number is an old save's and is dropped; a row whose thing a crash lost is made again under the
 * next number. A row goes at the second save of both levels with the server still up ({@link #SAVES}). One read from the disk is from a session that ended
 * before that, so an old copy may lie in any chunk: its number is then kept for good ({@link #MOST_GUARDS}), and nothing else of it.
 */
public final class PortalLedger {
    /** The most bare numbers kept after a crash; past it the oldest goes. */
    static final int MOST_GUARDS = 4096;
    /**
     * How many saves of a level put what crossed on its disk, as for an outbox ({@code link/Outboxes}): a save only queues the entities'
     * chunks, and leaves out one whose entities are still being read.
     */
    static final int SAVES = 2;
    /** How often in a session a thing the level refuses is tried again. */
    static final int MOST_TRIES = 10;

    static final class Row {
        final UUID id;
        long number;
        String from;
        String to;
        Vec3 at;
        /** Its whole tag, to make it again from; null once it has ended or needs none. */
        @Nullable
        CompoundTag tag;
        /** Read from the disk: from a session that ended before both levels were saved. */
        boolean old;
        /** Known to be in the world, or ended, this session. */
        boolean settled;
        int tries;
        private int savesFrom;
        private int savesTo;

        private Row(UUID id, long number, String from, String to, Vec3 at, @Nullable CompoundTag tag) {
            this.id = id;
            this.number = number;
            this.from = from;
            this.to = to;
            this.at = at;
            this.tag = tag;
        }
    }

    /**
     * One row as it stands, to be read ({@code debug/PortalLoadsReadout}): {@code fromSaves} and {@code toSaves} are how many more saves of each level it
     * waits for, and {@code tag} is a copy, null as the row's own.
     */
    public record Entry(UUID id, long number, String from, String to, Vec3 at, @Nullable CompoundTag tag, boolean old, boolean settled, int tries, int fromSaves, int toSaves) {}

    /** Every row, in the order they crossed or were read. */
    List<Entry> entries() {
        return rows.values().stream().map(row -> new Entry(row.id, row.number, row.from, row.to, row.at, row.tag == null ? null : row.tag.copy(), row.old, row.settled, row.tries,
                Math.max(0, SAVES - row.savesFrom), Math.max(0, SAVES - row.savesTo))).toList();
    }

    private final Map<UUID, Row> rows = new LinkedHashMap<>();

    PortalLedger() {}

    /** Writes down that {@code id}, whose copy so far has {@code number}, goes to {@code to}: its row, with the number of its new copy. */
    Row crosses(UUID id, long number, String from, String to, Vec3 at, CompoundTag tag) {
        Row before = rows.remove(id);
        Row row = new Row(id, Math.max(number, before == null ? 0 : before.number) + 1, from, to, at, tag);
        row.old = before != null && before.old;
        rows.put(id, row);
        return row;
    }

    /** Whether a copy of {@code id} with {@code number} is older than its last crossing. */
    boolean isOld(UUID id, long number) {
        Row row = rows.get(id);
        return row != null && number < row.number;
    }

    /** The row of the copy of {@code id} with {@code number} in level {@code in}, or null when that copy isn't the one the row is about. */
    @Nullable
    Row current(UUID id, long number, String in) {
        Row row = rows.get(id);
        return row != null && row.number == number && row.to.equals(in) ? row : null;
    }

    /** {@code row}'s thing has ended (picked up, killed, gone elsewhere): it is not to be made again, but its old copies still are dropped. */
    void ended(Row row) {
        row.tag = null;
        row.settled = true;
    }

    /** {@code row}'s thing is at {@code at} with {@code tag}. */
    void seen(Row row, Vec3 at, CompoundTag tag) {
        row.at = at;
        row.tag = tag;
        row.settled = true;
    }

    /** {@code row}'s thing was found where the last session left it: only its number is still of use. */
    void found(Row row) {
        row.settled = true;
        if (row.old) {
            row.tag = null;
        }
    }

    /** The rows whose thing may be lost: not yet known to be in the world this session. */
    List<Row> due() {
        return rows.values().stream().filter(row -> row.tag != null && !row.settled && row.tries < MOST_TRIES).toList();
    }

    /** The rows whose thing is somewhere in the world, by all that is known. */
    List<Row> living() {
        return rows.values().stream().filter(row -> row.tag != null && row.settled).toList();
    }

    /** {@code level} has been saved, its chunks too. Whether that let any row go. */
    boolean saved(String level) {
        boolean changed = false;
        for (Row row : new ArrayList<>(rows.values())) {
            row.savesFrom += row.from.equals(level) ? 1 : 0;
            row.savesTo += row.to.equals(level) && row.settled ? 1 : 0;
            if (row.savesFrom < SAVES || row.savesTo < SAVES) {
                continue;
            }
            if (!row.old) {
                rows.remove(row.id);
                changed = true;
            } else if (row.tag != null) {
                row.tag = null;
                changed = true;
            }
        }
        return changed;
    }

    boolean isEmpty() {
        return rows.isEmpty();
    }

    CompoundTag save() {
        ListTag list = new ListTag();
        long guards = rows.values().stream().filter(row -> row.old && row.tag == null).count();
        for (Row row : rows.values()) {
            if (row.old && row.tag == null && guards > MOST_GUARDS) {
                guards--;
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", row.id);
            entry.putLong("number", row.number);
            if (row.tag != null) {
                entry.putString("from", row.from);
                entry.putString("to", row.to);
                entry.putDouble("x", row.at.x);
                entry.putDouble("y", row.at.y);
                entry.putDouble("z", row.at.z);
                entry.put("tag", row.tag);
            }
            list.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("loads", list);
        return tag;
    }

    static PortalLedger load(CompoundTag tag) {
        PortalLedger ledger = new PortalLedger();
        for (Tag each : tag.getList("loads", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            if (!entry.hasUUID("id")) {
                continue;
            }
            Row row = new Row(entry.getUUID("id"), entry.getLong("number"), entry.getString("from"), entry.getString("to"),
                    new Vec3(entry.getDouble("x"), entry.getDouble("y"), entry.getDouble("z")), entry.contains("tag", Tag.TAG_COMPOUND) ? entry.getCompound("tag") : null);
            row.old = true;
            row.settled = row.tag == null;
            ledger.rows.put(row.id, row);
        }
        return ledger;
    }
}
