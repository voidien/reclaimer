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
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;

/**
 * What a data core or a log shard holds when a CC: Tweaked disk drive reads it (the CC track's item 5): a read-only disk of text files, a
 * {@code README.txt} and one {@code log-NN.txt} for every log of the carrier's kind that the world's archive has decoded. A log shows once a Monolith
 * has decoded it, so the disk never says more than the Codex's Journal already does. After the logs come the old programs that came with them
 * ({@link FoundScripts}, the item 11): a program is saved beside its log and shows once that log does. It is plain text built from the archive, with
 * no CC class here: {@code compat/cc/ArchiveMedia} is what hands it to CC.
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

    /** One old program that shows on the disk: its file name (such as {@code shelter.lua}) and its text. */
    public record ScriptFile(String name, String text) {}

    /** The disk's files, name to text, in the order a listing shows them. {@code total} is how many logs the kind has, decoded or not. */
    public static Map<String, String> files(String carrier, List<LogFile> decoded, int total) {
        return files(carrier, decoded, total, List.of(), 0);
    }

    /**
     * The same with the old programs that show: after the logs, in the order given. {@code scriptTotal} is how many programs the kind has, shown or
     * not; a kind with none says nothing about programs.
     */
    public static Map<String, String> files(String carrier, List<LogFile> decoded, int total, List<ScriptFile> scripts, int scriptTotal) {
        Map<String, String> files = new LinkedHashMap<>();
        files.put(README, readme(carrier, decoded.size(), total, scripts.size(), scriptTotal));
        for (LogFile log : decoded) {
            files.put(logName(log.order()), log.title() + "\n\n" + log.text() + "\n");
        }
        for (ScriptFile script : scripts) {
            files.putIfAbsent(script.name(), script.text());
        }
        return files;
    }

    private static String readme(String carrier, int decoded, int total, int scripts, int scriptTotal) {
        String text = carrier + "\n\n";
        if (total == 0) {
            text += "This one carries no logs.\n";
        } else {
            text += "Logs decoded: " + decoded + " of " + total + ".\n"
                    + "A log appears here once a Monolith has decoded it. Take the disk out and put it back in to see the newest.\n";
        }
        if (scriptTotal > 0) {
            text += "\nPrograms saved: " + scripts + " of " + scriptTotal + ".\n"
                    + "A program is saved beside the log it came with, and appears here with it. Copy it to a computer to run it; read it first.\n";
        }
        return text;
    }

    /**
     * The files for {@code stack} as the world stands: the logs of its {@code relic_kind} that the archive has decoded, in story order, then the old
     * programs ({@link FoundScripts}) that came with those logs. A carrier with no kind, or of a kind with no logs, gets the README alone.
     */
    public static Map<String, String> files(ServerLevel level, ItemStack stack) {
        RegistryAccess access = level.registryAccess();
        ResourceLocation kind = kindOf(stack);
        List<LogFile> decoded = new ArrayList<>();
        List<ScriptFile> scripts = new ArrayList<>();
        int total = 0;
        int scriptTotal = 0;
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
            ResourceManager manager = level.getServer().getResourceManager();
            for (FoundScripts.Script script : FoundScripts.of(FoundScripts.all(manager), kind)) {
                scriptTotal++;
                if (script.order() <= archive.count(kind)) {
                    scripts.add(new ScriptFile(script.fileName(), FoundScripts.read(manager, script)));
                }
            }
        }
        return files(stack.getHoverName().getString(), decoded, total, scripts, scriptTotal);
    }

    @Nullable
    private static ResourceLocation kindOf(ItemStack stack) {
        return stack.get(ModDataComponents.RELIC_KIND.get());
    }
}
