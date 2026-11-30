package com.voidreclaimer.client.render;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.BlueprintFilePayload;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The blueprints the server sent ({@code blueprint/BlueprintFiles}), kept in memory, so Create's client shows a blueprint it has no file
 * for: Create's client reads a schematic from its own {@code schematics/} folder, and a blueprint is saved on the server alone.
 * {@code mixin/SchematicLoadMixin} asks here each time Create's client loads a schematic. One the server sent wins, since the server's copy
 * is what prints; else a file in the client's own folder is read by Create as before; else the server is asked once, Create is given an
 * empty schematic meanwhile (only the box shows), and its deployed hologram is set up again when the file comes. Nothing is written to the
 * client's folder. Emptied as the player leaves the world.
 */
public final class BlueprintHolograms {
    private record Key(String owner, String file) {}

    /** Create reads a schematic with this much room for its NBT, and so do we. */
    private static final long NBT_ROOM = 0x20000000L;
    private static final Map<Key, CompoundTag> RECEIVED = new ConcurrentHashMap<>();
    /** Asked for, or refused: not asked again until the player leaves the world. */
    private static final Set<Key> ASKED = ConcurrentHashMap.newKeySet();

    static {
        ClientResets.register("blueprint files", () -> RECEIVED.size() + ASKED.size(), () -> {
            RECEIVED.clear();
            ASKED.clear();
        });
    }

    private BlueprintHolograms() {}

    /**
     * What Create's client should show for {@code blueprint}: the server's copy when it was sent, an empty schematic while it is asked for
     * or after it was refused, or null to let Create read the client's own folder as it does.
     */
    @Nullable
    public static StructureTemplate load(Level level, ItemStack blueprint) {
        String owner = blueprint.get(AllDataComponents.SCHEMATIC_OWNER);
        String file = blueprint.get(AllDataComponents.SCHEMATIC_FILE);
        if (owner == null || file == null || !file.endsWith(".nbt")) {
            return null;
        }
        Key key = new Key(owner, file);
        CompoundTag sent = RECEIVED.get(key);
        if (sent != null) {
            StructureTemplate template = new StructureTemplate();
            template.load(level.holderLookup(Registries.BLOCK), sent);
            return template;
        }
        var self = net.minecraft.client.Minecraft.getInstance().player;
        boolean own = self != null && owner.equals(self.getGameProfile().getName());
        if (readsOwnFolder(CreatePaths.SCHEMATICS_DIR, file, own) || owner.length() > BlueprintFilePayload.MAX_NAME || file.length() > BlueprintFilePayload.MAX_NAME) {
            return null;
        }
        if (ASKED.add(key)) {
            PacketDistributor.sendToServer(new BlueprintFilePayload(owner, file));
        }
        return new StructureTemplate();
    }

    /**
     * Whether Create's client is left to read {@code file} from {@code folder}, its own folder, and the server is not asked: a name the
     * folder would refuse, or the player's own blueprint ({@code own}) whose file is there. Another player's blueprint of the same name is
     * theirs, so the server's copy is asked for (L112: the client's own file won, whatever the owner, 2026-11-30).
     */
    static boolean readsOwnFolder(Path folder, String file, boolean own) {
        try {
            Path path = folder.resolve(file).normalize();
            return !path.startsWith(folder) || own && Files.exists(path);
        } catch (InvalidPathException e) {
            return true;
        }
    }

    /** Installed as {@link BlueprintFilePayload.Data#clientHandler}: keeps a file the server sent and shows it if it is on show now. */
    public static void onData(BlueprintFilePayload.Data data) {
        Key key = new Key(data.owner(), data.file());
        ASKED.add(key);
        if (data.bytes().length == 0) {
            return;
        }
        CompoundTag tag;
        try {
            tag = NbtIo.readCompressed(new ByteArrayInputStream(data.bytes()), NbtAccounter.create(NBT_ROOM));
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't read the blueprint {}/{} the server sent", data.owner(), data.file(), e);
            return;
        }
        RECEIVED.put(key, tag);
        SchematicHandler handler = CreateClient.SCHEMATIC_HANDLER;
        ItemStack shown = handler.getActiveSchematicItem();
        if (handler.isActive() && handler.isDeployed() && shown != null && data.file().equals(shown.get(AllDataComponents.SCHEMATIC_FILE))
                && data.owner().equals(shown.get(AllDataComponents.SCHEMATIC_OWNER))) {
            // Already deployed, deploy() only sets the hologram up again, now from the file that came.
            handler.deploy();
        }
    }

    /** How many blueprints the server has sent and are kept now (the headless client's check). */
    public static int kept() {
        return RECEIVED.size();
    }
}
