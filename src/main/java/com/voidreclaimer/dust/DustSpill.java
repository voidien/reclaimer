package com.voidreclaimer.dust;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.dust.DustView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dust let out where a Dust Tank broke: a small round puff about {@code centre}, held in the level ({@link DustSpills}). A body inside it
 * gathers its dust, as a cloud's, until none is left.
 *
 * <p>{@code dust} is what is left to gather. {@code unsaved} is what each player has gathered from it since their file was last saved: the
 * level's data can reach the disk on its own (a railgun's shot saves it at once), and a crash then must not find the puff emptied while the
 * player's file still lacks what they took from it. So a save writes {@link #saved()}, the puff as it was before that gathering, and a
 * player's save lets their part go ({@link #savedBy}). Config-free, so it is unit-tested ({@code DustSpillTest}).
 */
public record DustSpill(Vec3 centre, DustData dust, Map<UUID, DustData> unsaved) {
    /** Less than this of a kind is not worth a row: what gathering leaves of a kind under it goes. */
    static final float LEAST = 1.0E-3f;
    /** Uncapped: a puff holds all the dust of the tanks that broke into it. */
    private static final float NO_CAP = Float.MAX_VALUE;

    /** Kinds no mod here knows are kept as saved (CLAUDE.md, extensibility rule 9); what players took since their last save is put back. */
    public static final Codec<DustSpill> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Vec3.CODEC.fieldOf("centre").forGetter(DustSpill::centre),
            DustData.CODEC.fieldOf("dust").forGetter(DustSpill::saved))
            .apply(instance, (centre, dust) -> new DustSpill(centre, dust, Map.of())));

    public DustSpill {
        unsaved = Map.copyOf(unsaved);
    }

    public DustSpill(Vec3 centre, DustData dust) {
        this(centre, dust, Map.of());
    }

    /** Whether {@code point} is inside the puff, of {@code radius}. */
    public boolean holds(Vec3 point, double radius) {
        return centre.distanceToSqr(point) <= radius * radius;
    }

    /** Whether {@code box} reaches into the puff, of {@code radius}: its nearest point is inside, so a big body need not hold the middle. */
    public boolean reaches(AABB box, double radius) {
        double x = Math.clamp(centre.x, box.minX, box.maxX);
        double y = Math.clamp(centre.y, box.minY, box.maxY);
        double z = Math.clamp(centre.z, box.minZ, box.maxZ);
        return holds(new Vec3(x, y, z), radius);
    }

    /** What a save writes: what is left, and what players took from it that no save of theirs has written yet. */
    public DustData saved() {
        DustData all = dust;
        for (DustData taken : unsaved.values()) {
            all = DustTransfer.plus(all, taken.amounts(), NO_CAP);
        }
        return all;
    }

    /** Whether nothing is left to gather. */
    public boolean empty() {
        return dust.amounts().isEmpty();
    }

    /** Whether the row can go: nothing left to gather, and every player who gathered from it has been saved since. */
    public boolean gone() {
        return empty() && unsaved.isEmpty();
    }

    /** The puff after {@code player} has taken {@code taken} from it; what is left of a kind under {@link #LEAST} goes. */
    public DustSpill takenBy(UUID player, Map<ResourceLocation, Float> taken) {
        Map<ResourceLocation, Float> left = new HashMap<>(DustTransfer.minus(dust, taken).amounts());
        left.values().removeIf(amount -> amount < LEAST);
        Map<UUID, DustData> now = new HashMap<>(unsaved);
        now.put(player, DustTransfer.plus(unsaved.getOrDefault(player, DustData.EMPTY), taken, NO_CAP));
        return new DustSpill(centre, new DustData(left), now);
    }

    /** The puff once {@code player}'s file is saved: what they took from it is theirs on the disk too. */
    public DustSpill savedBy(UUID player) {
        if (!unsaved.containsKey(player)) {
            return this;
        }
        Map<UUID, DustData> now = new HashMap<>(unsaved);
        now.remove(player);
        return new DustSpill(centre, dust, now);
    }

    /**
     * {@code spills} with {@code dust} let out at {@code at}: added to the first puff that holds {@code at}, whose centre stays, so tanks
     * broken side by side make one puff; else a new puff there.
     */
    public static List<DustSpill> add(List<DustSpill> spills, Vec3 at, DustData dust, double radius) {
        List<DustSpill> out = new ArrayList<>(spills);
        for (int i = 0; i < out.size(); i++) {
            DustSpill spill = out.get(i);
            if (spill.holds(at, radius)) {
                out.set(i, new DustSpill(spill.centre(), DustTransfer.plus(spill.dust(), dust.amounts(), NO_CAP), spill.unsaved()));
                return out;
            }
        }
        out.add(new DustSpill(at, dust));
        return out;
    }

    /**
     * What a body gathers from {@code spill} in a tick, per kind: {@code perKind}, or all the puff has left of it, or the room
     * {@code body} has left under {@code reserve}, whichever is least. A kind {@code known} turns down (no mod here knows it) is left in
     * the puff. Kinds that move nothing are left out, so an empty map means nothing moves.
     */
    public static Map<ResourceLocation, Float> gathered(DustView spill, DustView body, Predicate<ResourceLocation> known, float perKind, float reserve) {
        Map<ResourceLocation, Float> taken = new HashMap<>();
        if (!(perKind > 0f)) {
            return taken;
        }
        spill.amounts().forEach((kind, amount) -> {
            if (known.test(kind)) {
                float take = Math.min(Math.min(amount, perKind), Math.max(0f, reserve - body.get(kind)));
                if (take > 0f) {
                    taken.put(kind, take);
                }
            }
        });
        return taken;
    }

    /**
     * Dust a body gathers of each kind in a tick inside a puff: a cloud's rate at full density ({@link DustTicker#gainPerTick}) times
     * {@code richness}, times the body's dust {@code intake}.
     */
    public static float perTick(double speed, double tricklePerSec, double scoopPerBlock, double richness, double intake) {
        return (float) (DustTicker.gainPerTick(1.0, speed, tricklePerSec, scoopPerBlock) * richness * intake);
    }
}
