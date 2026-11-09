package com.voidreclaimer.ship.motion;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Each ship's last speeds and place in one level, so a ship that comes back gets its speeds again (the owner's ask of 2026-11-08): pure,
 * no Sable or game state, so it is unit tested. Sable freezes a ship whose chunks unload and wakes it when they load again, where it was,
 * but with about 90% of its speed (`docs/design/plans.md`, the black hole spikes), so an orbit sank a little each time. {@link ShipResume}
 * tells it each step which ships were there, where and how fast; a ship that was away last step and has speeds here has come back, and
 * gets them only if it comes back where they were taken ({@link #samePlace}): after a crash Sable may wake it at an older place, where
 * those speeds would point it wrong. A ship removed for good is forgotten ({@link #forget}). Kept by when each ship was last seen: past
 * {@link #MOST} ships, the one seen longest ago goes (a level with more ships than that loaded at once keeps only the last seen). Saved
 * with the level, so the speeds also outlast a restart: after a load every ship counts as come back.
 */
public final class ShipSpeeds {
    /** How many ships it remembers; a level with more loaded at once still keeps them all, as they are seen every step. */
    static final int MOST = 4096;

    /** How far, in blocks, a ship may come back from where its speeds were taken and still get them. */
    static final double SAME_PLACE = 0.5;

    /**
     * Speeds in the world's axes, linear in blocks a second, then angular in radians a second, and where the ship was when they were
     * taken (its pose's position).
     */
    public record Speeds(double vx, double vy, double vz, double wx, double wy, double wz, double x, double y, double z) {}

    /** By when each was last seen, oldest first (access order). */
    private final LinkedHashMap<UUID, Speeds> speeds = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Speeds> eldest) {
            return size() > MOST;
        }
    };
    /** The ships there last step, and any that came back this step. */
    private final Set<UUID> present = new HashSet<>();

    /**
     * The speeds to give a ship there this step, when it was away last step and has speeds here; empty otherwise. Asked again in the
     * same step, it has already come back, so it gets nothing twice.
     */
    public Optional<Speeds> arrived(UUID ship) {
        if (!present.add(ship)) {
            return Optional.empty();
        }
        return Optional.ofNullable(speeds.get(ship));
    }

    /** The speeds last remembered for {@code ship}, for a readout; asking counts as seeing it, for which ships are kept. */
    public Optional<Speeds> remembered(UUID ship) {
        return Optional.ofNullable(speeds.get(ship));
    }

    /** Whether a ship that came back at {@code x, y, z} is where {@code speeds} were taken, so they still fit it. */
    public static boolean samePlace(Speeds speeds, double x, double y, double z) {
        double dx = speeds.x() - x, dy = speeds.y() - y, dz = speeds.z() - z;
        return dx * dx + dy * dy + dz * dz <= SAME_PLACE * SAME_PLACE;
    }

    /** Remembers the speeds a ship there this step ended with. */
    public void seen(UUID ship, Speeds now) {
        speeds.put(ship, now);
    }

    /** A ship removed for good: it never comes back, so its speeds go. */
    public void forget(UUID ship) {
        speeds.remove(ship);
        present.remove(ship);
    }

    /** The step is over: these ships were there. A ship that is not stays remembered, for when it comes back. */
    public void endStep(Set<UUID> here) {
        present.clear();
        present.addAll(here);
    }

    public int size() {
        return speeds.size();
    }

    public CompoundTag save() {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Speeds> entry : speeds.entrySet()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("ship", entry.getKey());
            Speeds s = entry.getValue();
            tag.putDouble("vx", s.vx());
            tag.putDouble("vy", s.vy());
            tag.putDouble("vz", s.vz());
            tag.putDouble("wx", s.wx());
            tag.putDouble("wy", s.wy());
            tag.putDouble("wz", s.wz());
            tag.putDouble("x", s.x());
            tag.putDouble("y", s.y());
            tag.putDouble("z", s.z());
            list.add(tag);
        }
        CompoundTag root = new CompoundTag();
        root.put("ships", list);
        return root;
    }

    /** Read back, oldest seen first as saved. A row it can't read is skipped; nothing else depends on it. */
    public static ShipSpeeds load(CompoundTag root) {
        ShipSpeeds loaded = new ShipSpeeds();
        ListTag list = root.getList("ships", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            if (!tag.hasUUID("ship")) {
                continue;
            }
            if (!tag.contains("x")) {
                continue;
            }
            Speeds s = new Speeds(tag.getDouble("vx"), tag.getDouble("vy"), tag.getDouble("vz"), tag.getDouble("wx"), tag.getDouble("wy"), tag.getDouble("wz"),
                    tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            if (finite(s)) {
                loaded.speeds.put(tag.getUUID("ship"), s);
            }
        }
        return loaded;
    }

    static boolean finite(Speeds s) {
        return Double.isFinite(s.vx()) && Double.isFinite(s.vy()) && Double.isFinite(s.vz())
                && Double.isFinite(s.wx()) && Double.isFinite(s.wy()) && Double.isFinite(s.wz())
                && Double.isFinite(s.x()) && Double.isFinite(s.y()) && Double.isFinite(s.z());
    }

    /** The ships it remembers, oldest seen first; for tests and a debug readout. */
    Iterator<UUID> ships() {
        return speeds.keySet().iterator();
    }
}
