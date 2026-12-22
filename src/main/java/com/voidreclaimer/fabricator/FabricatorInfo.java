package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.replicator.DustCost;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /void_reclaimer fabricator info <pos>} (p1116-fabricator-info, the owner's answer of 2026-11-16 on the Prune Agent Ideas page):
 * one Fabricator's state in sections, read only: who placed it, its two modes and the last push into storage, its standing orders, the
 * dust sources it reaches (each block with the side it touches, or aboard its vessel, then its placer if near), and its jobs with who
 * queued each and who paid what. In place of four separate commands.
 */
public final class FabricatorInfo {
    private FabricatorInfo() {
    }

    public static List<String> lines(ServerLevel level, FabricatorBlockEntity fabricator) {
        List<String> lines = new ArrayList<>();
        BlockPos pos = fabricator.getBlockPos();
        lines.add("Fabricator at " + pos.toShortString() + ", placed by " + fabricator.owner().map(id -> name(level, id)).orElse("nobody it knows")
                + "; energy " + fabricator.storedEnergy() + " of " + fabricator.energyCapacity() + " FE");

        lines.add("Modes: pay from " + fabricator.pay().getSerializedName() + ", output to " + fabricator.outputTo().getSerializedName());
        lines.add("Last push: " + push(level, fabricator));

        List<StockOrder> orders = fabricator.orders();
        lines.add("Standing orders: " + orders.size());
        for (StockOrder order : orders) {
            lines.add("  keep " + order.keep() + " of " + order.recipe());
        }

        lines.addAll(sources(level, fabricator));

        List<FabricatorJob> jobs = fabricator.jobs();
        lines.add("Jobs: " + jobs.size());
        for (int i = 0; i < jobs.size(); i++) {
            lines.add("  " + i + ". " + job(level, jobs.get(i)));
        }
        return lines;
    }

    private static String push(ServerLevel level, FabricatorBlockEntity fabricator) {
        FabricatorBlockEntity.LastPush last = fabricator.lastPush();
        String mode = fabricator.outputTo() == OutputTo.STORAGE ? "" : " (output goes to its slots, so it does not push now)";
        if (last == null) {
            return "none since it loaded" + mode;
        }
        String what = "moved " + (last.moved() == 0 ? "nothing" : last.moved() + (last.moved() == 1 ? " item" : " items"));
        String item = last.left().stack().getHoverName().getString();
        what += switch (last.left().why()) {
            case NONE -> "";
            case NO_STORAGE -> ": no storage linked";
            case NO_PLACE -> ", left " + item + ": no container takes it (no label for it, none holds it, no empty one without a label)";
            case FULL -> ", left " + item + ": the containers for it are full";
        };
        return (level.getGameTime() - last.tick()) + " ticks ago, " + what + mode;
    }

    private static List<String> sources(ServerLevel level, FabricatorBlockEntity fabricator) {
        List<String> lines = new ArrayList<>();
        if (!Config.FABRICATOR_STORAGE.get()) {
            lines.add("Dust sources: none, storage links are off (fabricator.storageLinks)");
            return lines;
        }
        BlockPos pos = fabricator.getBlockPos();
        List<DustLinks.Found> blocks = DustLinks.blocksFound(level, pos);
        boolean placerNear = DustLinks.around(level, pos).stream().anyMatch(source -> source instanceof BodyDust);
        lines.add("Dust sources: " + (blocks.size() + (placerNear ? 1 : 0)) + ", in the order they pay");
        for (DustLinks.Found found : blocks) {
            String block = level.getBlockState(found.at()).getBlock().getName().getString();
            lines.add("  " + block + " at " + found.at().toShortString()
                    + (found.side() == null ? ", aboard its vessel" : ", found on its " + found.side().getSerializedName() + " side")
                    + ", holds " + held(found.source()));
        }
        int range = Config.FABRICATOR_BODY_DUST_RANGE.get();
        Optional<UUID> owner = fabricator.owner();
        if (range <= 0) {
            lines.add("  no player pays: fabricator.bodyDustRange is 0");
        } else if (owner.isEmpty()) {
            lines.add("  no player pays: it knows nobody who placed it");
        } else {
            lines.add("  its placer " + name(level, owner.get()) + (placerNear ? ", within " + range + " blocks, pays last"
                    : ", not within " + range + " blocks, pays nothing now"));
        }
        return lines;
    }

    private static String held(DustSource source) {
        return String.format(Locale.ROOT, "%.1f dust", source.held().total());
    }

    private static String job(ServerLevel level, FabricatorJob job) {
        StringBuilder line = new StringBuilder(job.recipe().toString());
        line.append(", ").append(job.progress()).append(" of ").append(job.total()).append(" ticks");
        line.append(", queued by ").append(job.owner().map(id -> name(level, id)).orElse("no player (a computer or an order)"));
        if (!job.dust().isFree()) {
            line.append("; dust ").append(cost(job.dust()));
            Map<UUID, DustCost> players = job.fromPlayers();
            if (players.isEmpty()) {
                line.append(", all from blocks or the body that queued it");
            } else {
                List<String> paid = new ArrayList<>();
                players.forEach((id, cost) -> paid.add(name(level, id) + " " + cost(cost)));
                paid.sort(null);
                line.append(", players paid ").append(String.join(", ", paid)).append(", blocks the rest");
            }
        }
        int items = job.paid().stream().mapToInt(ItemStack::getCount).sum();
        int fromStorage = job.fromStorage().stream().mapToInt(ItemStack::getCount).sum();
        if (items > 0) {
            line.append("; items ").append(items).append(", ").append(fromStorage).append(" from the storage, ").append(items - fromStorage).append(" from the body");
        }
        return line.toString();
    }

    /** A dust cost as "metallic 5, ice 2.5", kinds in id order. */
    static String cost(DustCost cost) {
        List<String> parts = new ArrayList<>();
        cost.amounts().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> parts.add(kind(entry.getKey()) + " " + amount(entry.getValue())));
        return parts.isEmpty() ? "none" : String.join(", ", parts);
    }

    private static String kind(ResourceLocation id) {
        return id.getNamespace().equals(com.voidreclaimer.VoidReclaimer.MOD_ID) ? id.getPath() : id.toString();
    }

    private static String amount(float value) {
        return value == Math.rint(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static String name(ServerLevel level, UUID id) {
        var online = level.getServer().getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getScoreboardName();
        }
        var cache = level.getServer().getProfileCache();
        return cache == null ? id.toString() : cache.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString());
    }
}
