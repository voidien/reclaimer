package com.voidreclaimer.debug;

import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug bay bill} (read only; built under the standing yes at the end of the 12-19b stretch): everything the rest of a Repair Bay's
 * work wants, the items its ghosts are put back with, the dust its worn blocks' stages are mended with and the Forge Energy each step
 * costs, against what is to hand now. {@code debug bay} names only the first thing the work lacks; this names all of it, so a test or a
 * player stocking a bay knows the whole bill before the work starts.
 */
public final class BayBill {
    private BayBill() {}

    /** The nearest loaded Repair Bay to {@code from} that holds a vessel, if any. */
    public static Optional<RepairBayBlockEntity> nearestHolding(ServerLevel level, Vec3 from) {
        return RepairBays.loaded(level).stream()
                .filter(bay -> bay.held() != null)
                .min(Comparator.comparingDouble(bay -> Ships.worldCentre(level, bay.getBlockPos()).distanceTo(from)));
    }

    /**
     * The readout: a head line ({@code head} says which bay and vessel), then the items, the dust and the energy, each wanted against held,
     * and what is short. {@code fePerBlock} is what a step costs, {@code stored} the bay's Forge Energy now.
     */
    public static List<String> lines(String head, RepairWork.Bill bill, int fePerBlock, int stored) {
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "%s: %d %s to put back (%d not loaded), %d worn %s in %d %s: %d %s%s", head,
                bill.ghosts(), bill.ghosts() == 1 ? "ghost" : "ghosts", bill.unloaded(), bill.cracks(), bill.cracks() == 1 ? "block" : "blocks",
                bill.stages(), bill.stages() == 1 ? "stage" : "stages", bill.steps(), bill.steps() == 1 ? "step" : "steps",
                bill.notFromItems() == 0 ? "" : String.format(Locale.ROOT, "; %d more %s Create can't place from items, never put back",
                        bill.notFromItems(), bill.notFromItems() == 1 ? "ghost" : "ghosts")));
        List<String> short_ = new ArrayList<>();
        if (bill.items().isEmpty()) {
            out.add("  Items: none wanted");
        }
        for (Map.Entry<ResourceLocation, Long> item : byId(bill.items())) {
            long held = bill.itemsHeld().getOrDefault(item.getKey(), 0L);
            long lack = item.getValue() - held;
            out.add(String.format(Locale.ROOT, "  Item %s: %d wanted, %d held%s", item.getKey(), item.getValue(), held,
                    lack > 0 ? ", " + lack + " short" : ""));
            if (lack > 0) {
                short_.add(item.getKey().toString());
            }
        }
        if (bill.dust().isEmpty()) {
            out.add("  Dust: none wanted");
        }
        for (Map.Entry<ResourceLocation, Float> kind : byId(bill.dust())) {
            float held = bill.dustHeld().getOrDefault(kind.getKey(), 0f);
            float lack = kind.getValue() - held;
            out.add(String.format(Locale.ROOT, "  Dust %s: %.2f wanted, %.2f held%s", kind.getKey(), kind.getValue(), held,
                    lack > 1e-4f ? String.format(Locale.ROOT, ", %.2f short", lack) : ""));
            if (lack > 1e-4f) {
                short_.add(kind.getKey() + " dust");
            }
        }
        long fe = (long) bill.steps() * fePerBlock;
        long feLack = fe - stored;
        out.add(String.format(Locale.ROOT, "  Energy: %d %s x %d FE = %d FE, %d stored%s", bill.steps(), bill.steps() == 1 ? "step" : "steps",
                fePerBlock, fe, stored, feLack > 0 ? ", " + feLack + " short (fed as it works)" : ""));
        if (feLack > 0) {
            short_.add("Forge Energy");
        }
        out.add(bill.steps() == 0 ? "  Nothing left to repair"
                : short_.isEmpty() ? "  Enough to hand for all of it"
                : "  Short of: " + String.join(", ", short_));
        return out;
    }

    /** The entries of {@code map} in the order of their whole ids, namespace first (a {@link ResourceLocation} sorts by its path first). */
    private static <V> List<Map.Entry<ResourceLocation, V>> byId(Map<ResourceLocation, V> map) {
        return map.entrySet().stream().sorted(Comparator.comparing(entry -> entry.getKey().toString())).toList();
    }

    /** Which bay and vessel, for the head line. */
    public static String head(RepairBayBlockEntity bay) {
        BlockPos at = bay.getBlockPos();
        String name = bay.heldName() == null || bay.heldName().isEmpty() ? "an unnamed vessel" : "'" + bay.heldName() + "'";
        return String.format(Locale.ROOT, "Repair Bay at %d %d %d holds %s (%s)", at.getX(), at.getY(), at.getZ(), name,
                bay.held().toString().substring(0, 8));
    }
}
