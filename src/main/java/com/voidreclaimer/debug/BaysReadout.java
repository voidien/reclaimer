package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug bay} (crash plan PR 7, bay-hold; the bay-blocks builder's idea): every Repair Bay loaded in a level, nearest
 * first, read as it is now: its box and whether it is formed, or why not and where the gap is; the vessels wholly inside it; the one it
 * holds and whether the hold step has it ({@link BayHolds#isHeld}: "no" there while the bay says it holds is a bug); and its work on that
 * vessel (crash plan PR 8): blocks put back and mended, what is left, its Forge Energy and what it is short of; and its copy (bay-copy).
 * Read only.
 */
public final class BaysReadout {
    private BaysReadout() {}

    public static List<String> lines(ServerLevel level, Vec3 from) {
        List<RepairBayBlockEntity> bays = new ArrayList<>(RepairBays.loaded(level));
        if (bays.isEmpty()) {
            return List.of("No Repair Bay is loaded in this level");
        }
        bays.sort(Comparator.comparingDouble(bay -> Ships.worldCentre(level, bay.getBlockPos()).distanceTo(from)));
        List<String> out = new ArrayList<>();
        for (RepairBayBlockEntity bay : bays) {
            BlockPos at = bay.getBlockPos();
            RepairBayBlockEntity.Status status = bay.status();
            BayShape.Box box = bay.box();
            String frame = box == null ? "no box"
                    : String.format(Locale.ROOT, "box %d x %d x %d from %s to %s", box.sizeX(), box.sizeY(), box.sizeZ(), xyz(box.min()), xyz(box.max()));
            // A bay aboard a ship (bay-on-ship): its place and box are in the carrier's plot; how far is read in the world, and the carrier named.
            var carrier = Ships.shipAt(level, at);
            String aboard = carrier == null ? "" : ", aboard " + vessel(carrier.getName() == null ? "" : carrier.getName()) + " (" + carrier.getUniqueId().toString().substring(0, 8) + ")";
            out.add(String.format(Locale.ROOT, "Repair Bay at %s%s, %.1f blocks away: %s, %s, %s%s", xyz(at), aboard,
                    Ships.worldCentre(level, at).distanceTo(from), bay.isFormed() ? "formed" : "not formed", name(status), frame,
                    bay.at() == null ? "" : ", at " + xyz(bay.at())));
            if (!bay.isFormed()) {
                continue;
            }
            List<String> inside = bay.inside();
            out.add("  Wholly inside: " + (inside.isEmpty() ? "no vessel" : String.join(", ", inside.stream().map(BaysReadout::vessel).toList())));
            UUID held = bay.held();
            if (held != null) {
                out.add("  Holds " + vessel(bay.heldName()) + " (" + held.toString().substring(0, 8) + "), held by the step: "
                        + (BayHolds.isHeld(level, held) ? "yes" : "NO"));
                out.add(String.format(Locale.ROOT, "  Work: %s, %d put back, %d mended, %s left at the last look, %d places left a while; %d of %d FE stored, %d FE a block%s",
                        name(status), bay.filled(), bay.mended(), bay.left() < 0 ? "not counted" : bay.left() == 0 && bay.filled() + bay.mended() == 0 ? "nothing to repair" : String.valueOf(bay.left()), bay.skipped(),
                        bay.energy().stored(), bay.energy().getMaxEnergyStored(), bay.fePerBlock(), shortOf(bay)));
                out.add("  " + copyLine(level, held, bay.copied()));
            } else {
                out.add("  Holds nothing" + switch (status) {
                    case CROWDED -> ": more than one vessel inside";
                    case LET_GO -> ": the vessel inside was let go and must leave first";
                    case DONE -> ": the vessel inside was repaired and let go, and must leave first";
                    default -> "";
                });
                if (!bay.tooFast().isEmpty()) {
                    out.add(String.format(Locale.ROOT, "  Too fast to take (above %.1f blocks a second): %s", Config.REPAIR_BAY_CAPTURE_SPEED.get(),
                            String.join(", ", bay.tooFast())));
                }
            }
        }
        return out;
    }

    /** What a short bay lacks, after its work line. */
    private static String shortOf(RepairBayBlockEntity bay) {
        if (bay.status() != RepairBayBlockEntity.Status.SHORT) {
            return "";
        }
        if (bay.energyShort() > 0) {
            return "; short of energy: " + bay.energyShort() + " FE a block, " + bay.energy().available() + " to hand";
        }
        return bay.lack().map(lack -> "; short of " + (lack.dust() ? "dust " : "item ") + lack.id()).orElse("; short");
    }

    /** The held vessel's copy (bay-copy): its blocks, when it was taken, whether blocks are owed, and what taking hold did with it. */
    public static String copyLine(ServerLevel level, UUID held, BayCopies.Outcome copied) {
        String did = copied == null ? "" : switch (copied.kind()) {
            case SAVED -> "; taking hold saved it";
            case MARKED -> "; taking hold marked " + copied.blocks() + " missing blocks as ghosts";
            case NO_COPY -> "; taking hold found damage and no copy";
            case SPLIT -> "; taking hold found it lacks more of the copy than it holds (a piece that kept the id in a split?), so marked nothing";
        };
        return BayCopies.of(level, held).map(copy -> String.format(Locale.ROOT, "Copy: %d blocks, saved at game time %d (%d s ago)%s, %d with block data (never items, fluids or energy)%s",
                copy.size(), copy.savedAt(), (level.getGameTime() - copy.savedAt()) / 20, copy.owed() ? ", blocks still owed" : "", copy.data().size(), did))
                .orElse("Copy: none" + did);
    }

    private static String name(RepairBayBlockEntity.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private static String vessel(String name) {
        return name.isEmpty() ? "an unnamed vessel" : "'" + name + "'";
    }

    private static String xyz(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
