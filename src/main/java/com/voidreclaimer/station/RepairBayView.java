package com.voidreclaimer.station;

import com.voidreclaimer.helper.RepairWork;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * What a Repair Bay's screen shows (crash plan PR 11, bay-look): its status, its box's size, the gap's place, how many vessels are wholly
 * inside, the held vessel's name, the config's largest side, and its {@link Work}. The menu builds it from its numbers
 * ({@link RepairBayMenu#view}); a picture ({@code /vrphoto screen repair_bay}) makes one up.
 *
 * @param at the gap's place, or the cell not loaded, when known
 * @param vessel the held vessel's name, "" for none or an unnamed one
 * @param helmless whether the held vessel has none of our Helms, so it cannot thrust out ({@link BayHolds#helmless})
 */
public record RepairBayView(RepairBayBlockEntity.Status status, int sizeX, int sizeY, int sizeZ, @Nullable BlockPos at, int inside, String vessel,
        int maxSide, Work work, boolean helmless) {
    /** A view of a vessel with a Helm, or of none. */
    public RepairBayView(RepairBayBlockEntity.Status status, int sizeX, int sizeY, int sizeZ, @Nullable BlockPos at, int inside, String vessel,
            int maxSide, Work work) {
        this(status, sizeX, sizeY, sizeZ, at, inside, vessel, maxSide, work, false);
    }

    /** A view with no work done and no Forge Energy. */
    public RepairBayView(RepairBayBlockEntity.Status status, int sizeX, int sizeY, int sizeZ, @Nullable BlockPos at, int inside, String vessel,
            int maxSide) {
        this(status, sizeX, sizeY, sizeZ, at, inside, vessel, maxSide, Work.NONE);
    }

    /** Whether the frame is formed: formed, holding, working, crowded or let go, or kept formed while part of it is not loaded. */
    public boolean formed() {
        return switch (status) {
            case FORMED, HOLDING, WORKING, SHORT, DONE, CROWDED, LET_GO -> true;
            default -> status == RepairBayBlockEntity.Status.UNLOADED && sizeX > 0;
        };
    }

    /** Whether a vessel is held: still, worked on, or waiting for what its work lacks. */
    public boolean holding() {
        return status == RepairBayBlockEntity.Status.HOLDING || status == RepairBayBlockEntity.Status.WORKING
                || status == RepairBayBlockEntity.Status.SHORT;
    }

    /**
     * Whether the one vessel inside moves too fast to be taken hold of ({@code repairBay.captureSpeed}): formed, and holding none, with a
     * vessel inside that is no crowd and was not let go, has no other cause ({@link BayHoldRules#judge}).
     */
    public boolean tooFast() {
        return status == RepairBayBlockEntity.Status.FORMED && inside > 0;
    }

    public RepairBayView withWork(Work work) {
        return new RepairBayView(status, sizeX, sizeY, sizeZ, at, inside, vessel, maxSide, work, helmless);
    }

    public RepairBayView withHelmless(boolean helmless) {
        return new RepairBayView(status, sizeX, sizeY, sizeZ, at, inside, vessel, maxSide, work, helmless);
    }

    /**
     * The bay's work on the vessel it holds (crash plan PR 8, bay-work) and that vessel's copy (PR 9, bay-copy), as its screen shows them.
     *
     * @param filled ghosts put back on the vessel worked last
     * @param mended blocks mended a stage on it
     * @param feStored the Forge Energy in the bay's buffer
     * @param feCapacity its buffer's size
     * @param feCost the Forge Energy a block costs this bay
     * @param feShort the Forge Energy a block needs, while the work waits for it; 0 otherwise
     * @param copy how many blocks the held vessel's copy keeps, -1 for no copy
     * @param lack the dust or item the work waits for, from the client's copy of the bay; null for none
     */
    public record Work(int filled, int mended, int feStored, int feCapacity, int feCost, int feShort, int copy, @Nullable RepairWork.Lack lack) {
        public static final Work NONE = new Work(0, 0, 0, 0, 0, 0, -1, null);

        public Work withLack(@Nullable RepairWork.Lack lack) {
            return new Work(filled, mended, feStored, feCapacity, feCost, feShort, copy, lack);
        }
    }
}
