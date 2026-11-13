package com.voidreclaimer.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's Backup Cores, as last seen (the death screen lists these), and the core picked for the next respawn.
 * The cores themselves (block entities) are the source of truth; this is refreshed from them on login, on death and
 * whenever a core changes while its owner is online.
 *
 * @param cores    owned cores, at most {@link #MAX_CORES}
 * @param selected core chosen on the death screen for the next respawn; empty for the free deep space spawn
 * @param waiting  cores turned away while the list was full (an old save can hold more than three), first come first; the first
 *                 still there joins the moment a slot frees. Server only: not sent to the client
 */
public record BackupCoreList(List<Entry> cores, Optional<GlobalPos> selected, List<Entry> waiting) {
    public static final int MAX_CORES = 3;
    public static final BackupCoreList EMPTY = new BackupCoreList(List.of(), Optional.empty(), List.of());

    public static final Codec<BackupCoreList> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().lenientOptionalFieldOf("cores", List.of()).forGetter(BackupCoreList::cores),
            GlobalPos.CODEC.lenientOptionalFieldOf("selected").forGetter(BackupCoreList::selected),
            Entry.CODEC.listOf().lenientOptionalFieldOf("waiting", List.of()).forGetter(BackupCoreList::waiting)
    ).apply(instance, BackupCoreList::new));

    public static final StreamCodec<ByteBuf, BackupCoreList> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), BackupCoreList::cores,
            GlobalPos.STREAM_CODEC.apply(ByteBufCodecs::optional), BackupCoreList::selected,
            BackupCoreList::new);

    public BackupCoreList {
        cores = List.copyOf(cores);
        waiting = List.copyOf(waiting);
    }

    /** As the client gets it: no waiting cores. */
    public BackupCoreList(List<Entry> cores, Optional<GlobalPos> selected) {
        this(cores, selected, List.of());
    }

    public boolean isFull() {
        return cores.size() >= MAX_CORES;
    }

    public Optional<Entry> get(GlobalPos pos) {
        return cores.stream().filter(entry -> entry.pos().equals(pos)).findFirst();
    }

    /** Whether {@code entry}'s core is listed: the same core by its id, wherever it was, or the same place. */
    public boolean has(Entry entry) {
        return cores.stream().anyMatch(entry::sameCore);
    }

    /**
     * Adds or replaces the entry for the same core: by its id, so a core that moved (built into a station, set down again, carried through
     * the portal) replaces where it was, and the choice for the next respawn follows it; or by its place.
     */
    public BackupCoreList with(Entry entry) {
        List<Entry> list = new ArrayList<>(cores);
        Optional<GlobalPos> choice = selected;
        for (Entry old : cores) {
            if (entry.sameCore(old) && choice.filter(old.pos()::equals).isPresent()) {
                choice = Optional.of(entry.pos());
            }
        }
        list.removeIf(entry::sameCore);
        list.add(entry);
        List<Entry> stillWaiting = new ArrayList<>(waiting);
        stillWaiting.removeIf(entry::sameCore);
        return new BackupCoreList(list, choice, stillWaiting);
    }

    /** Puts a core that found the list full in line, or updates its place in line; a listed core is not put in line. */
    public BackupCoreList waiting(Entry entry) {
        if (has(entry)) {
            return this;
        }
        List<Entry> line = new ArrayList<>(waiting);
        int at = -1;
        for (int i = 0; i < line.size(); i++) {
            if (entry.sameCore(line.get(i))) {
                at = i;
                break;
            }
        }
        if (at >= 0) {
            line.set(at, entry);
            line.removeIf(other -> other != entry && entry.sameCore(other));
        } else {
            line.add(entry);
        }
        return new BackupCoreList(cores, selected, line);
    }

    /** Whether {@code entry}'s core waits for a slot. */
    public boolean isWaiting(Entry entry) {
        return waiting.stream().anyMatch(entry::sameCore);
    }

    /** Where {@code entry}'s core stands in the line for a slot, counting from 1, or 0 when it is not waiting. */
    public int place(Entry entry) {
        for (int i = 0; i < waiting.size(); i++) {
            if (entry.sameCore(waiting.get(i))) {
                return i + 1;
            }
        }
        return 0;
    }

    public BackupCoreList without(GlobalPos pos) {
        List<Entry> list = new ArrayList<>(cores);
        list.removeIf(e -> e.pos().equals(pos));
        List<Entry> line = new ArrayList<>(waiting);
        line.removeIf(e -> e.pos().equals(pos));
        return new BackupCoreList(list, selected.filter(s -> !s.equals(pos)), line);
    }

    public BackupCoreList withSelected(Optional<GlobalPos> pos) {
        return new BackupCoreList(cores, pos.filter(p -> get(p).isPresent()), waiting);
    }

    /**
     * @param pos     where the core is: in a ship's own coordinates when it is built into one
     * @param name    the name given in the core UI
     * @param charges respawns stored, 0..{@link CoreCharging#MAX_CHARGES}
     * @param core    the core's own id, kept wherever it goes; empty in a list saved before cores had one
     */
    public record Entry(GlobalPos pos, String name, int charges, Optional<UUID> core) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name),
                Codec.INT.optionalFieldOf("charges", 0).forGetter(Entry::charges),
                UUIDUtil.CODEC.lenientOptionalFieldOf("core").forGetter(Entry::core)
        ).apply(instance, Entry::new));

        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.STRING_UTF8, Entry::name,
                ByteBufCodecs.VAR_INT, Entry::charges,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Entry::core,
                Entry::new);

        public Entry(GlobalPos pos, String name, int charges) {
            this(pos, name, charges, Optional.empty());
        }

        /** Whether {@code other} is the same core: the same place, or the same id. */
        public boolean sameCore(Entry other) {
            return pos.equals(other.pos) || core.isPresent() && core.equals(other.core);
        }
    }
}
