package com.voidreclaimer.relic;

import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.replicator.Milestones;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * What a data core or a log shard holds when a CC: Tweaked disk drive reads it (the CC track's item 5): a read-only disk of text files, a
 * {@code README.txt} and one {@code log-NN.txt} for every log of the carrier's kind that the world's archive has decoded. A log shows once a Monolith
 * has decoded it, so the disk never says more than the Codex's Journal already does. It is plain text built from the archive, with no CC class here:
 * {@code compat/cc/ArchiveMedia} is what hands it to CC.
 */
public final class ArchiveDisk {
    public static final String README = "README.txt";

    /** One decoded log: its place in the story order of its kind, and its title and text as the Journal reads them. */
    public record LogFile(int order, String title, String text) {}

    private ArchiveDisk() {}

    /** The file name of the log at {@code order}. */
    public static String logName(int order) {
        return String.format(Locale.ROOT, "log-%02d.txt", order);
    }

    /** The disk's files, name to text, in the order a listing shows them. {@code total} is how many logs the kind has, decoded or not. */
    public static Map<String, String> files(String carrier, List<LogFile> decoded, int total) {
        Map<String, String> files = new LinkedHashMap<>();
        files.put(README, readme(carrier, decoded.size(), total));
        for (LogFile log : decoded) {
            files.put(logName(log.order()), log.title() + "\n\n" + log.text() + "\n");
        }
        return files;
    }

    private static String readme(String carrier, int decoded, int total) {
        if (total == 0) {
            return carrier + "\n\nThis one carries no logs.\n";
        }
        return carrier + "\n\nLogs decoded: " + decoded + " of " + total + ".\n"
                + "A log appears here once a Monolith has decoded it. Take the disk out and put it back in to see the newest.\n";
    }

    /**
     * The files for {@code stack} as the world stands: the logs of its {@code relic_kind} that the archive has decoded, in story order. A carrier
     * with no kind, or of a kind with no logs, gets the README alone.
     */
    public static Map<String, String> files(ServerLevel level, ItemStack stack) {
        RegistryAccess access = level.registryAccess();
        ResourceLocation kind = kindOf(stack);
        List<LogFile> decoded = new ArrayList<>();
        int total = 0;
        if (kind != null) {
            Archive archive = Archives.of(level.getServer());
            for (Archives.Log log : Archives.logs(access)) {
                if (!log.kind().equals(kind)) {
                    continue;
                }
                total++;
                if (log.order() <= archive.count(kind)) {
                    decoded.add(new LogFile(log.order(), Milestones.logTitle(access, log.key()).getString(),
                            Milestones.logText(access, log.key()).getString()));
                }
            }
        }
        return files(stack.getHoverName().getString(), decoded, total);
    }

    @Nullable
    private static ResourceLocation kindOf(ItemStack stack) {
        return stack.get(ModDataComponents.RELIC_KIND.get());
    }
}
