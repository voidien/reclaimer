package com.voidreclaimer.blueprint;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.BlueprintFilePayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sending a blueprint's file to the client, so Create's tools can show it. Create's client reads a schematic from its own
 * {@code schematics/} folder, and the server from its uploaded folder, {@code schematics/uploaded/<owner>/}: a blueprint is saved on the
 * server alone ({@link ShipBlueprints}), so the client had no file, and Create showed only the box of a deployed blueprint, never the
 * vessel in it. The server now sends the file as it is saved, and again whenever the client asks for one it lacks
 * ({@code BlueprintFilePayload}); the client keeps it in memory ({@code client/render/BlueprintHolograms}) and writes nothing to its
 * folder.
 */
public final class BlueprintFiles {
    private BlueprintFiles() {}

    /**
     * The path of {@code owner}'s schematic {@code file} under {@code root}, or null when either is not a plain name (a separator, "." or
     * "..") or the file is not a {@code .nbt}, so nothing outside {@code root/owner} can be named.
     */
    @Nullable
    public static Path inside(Path root, @Nullable String owner, @Nullable String file) {
        if (!plain(owner) || !plain(file) || !file.endsWith(".nbt")) {
            return null;
        }
        try {
            Path folder = root.resolve(owner).normalize();
            Path path = folder.resolve(file).normalize();
            return folder.startsWith(root.normalize()) && path.startsWith(folder) && !path.equals(folder) ? path : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private static boolean plain(@Nullable String name) {
        return name != null && !name.isEmpty() && !name.equals(".") && !name.equals("..") && name.indexOf('/') < 0 && name.indexOf('\\') < 0
                && name.indexOf('\0') < 0;
    }

    /** Whether {@code player} carries a schematic naming {@code owner}'s {@code file}, anywhere in the inventory. */
    public static boolean holds(ServerPlayer player, String owner, String file) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (file.equals(stack.get(AllDataComponents.SCHEMATIC_FILE)) && owner.equals(stack.get(AllDataComponents.SCHEMATIC_OWNER))) {
                return true;
            }
        }
        return false;
    }

    /** {@code player}'s client asked for {@code owner}'s {@code file}: sends it if the player carries it, else says it won't. */
    public static void answer(ServerPlayer player, String owner, String file) {
        if (PackSchematics.structure(owner, file) == null && inside(CreatePaths.UPLOADED_SCHEMATICS_DIR, owner, file) == null || !holds(player, owner, file)) {
            VoidReclaimer.LOGGER.debug("Not sending {} the blueprint {}/{}: not a schematic it carries", player.getGameProfile().getName(), owner, file);
            PacketDistributor.sendToPlayer(player, BlueprintFilePayload.Data.refused(owner, file));
            return;
        }
        send(player, owner, file);
    }

    /** Sends {@code player} {@code owner}'s schematic {@code file} as the server keeps it, or says it won't when it can't be read or is too big. */
    public static void send(ServerPlayer player, String owner, String file) {
        PacketDistributor.sendToPlayer(player, read(player.server, owner, file));
    }

    /** The same for a schematic of a datapack's structure ({@link PackSchematics}), which is no file. */
    private static BlueprintFilePayload.Data readStructure(net.minecraft.server.MinecraftServer server, net.minecraft.resources.ResourceLocation structure,
                                                           String owner, String file) {
        try {
            byte[] bytes = PackSchematics.bytes(server, structure);
            if (bytes != null && bytes.length <= BlueprintFilePayload.Data.MAX_BYTES) {
                return new BlueprintFilePayload.Data(owner, file, bytes);
            }
            VoidReclaimer.LOGGER.info("Not sending the schematic of {}: {}", structure, bytes == null ? "no datapack has that structure"
                    : bytes.length + " bytes, more than the " + BlueprintFilePayload.Data.MAX_BYTES + " sent to a client");
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't write the schematic of {} to send it", structure, e);
        }
        return BlueprintFilePayload.Data.refused(owner, file);
    }

    /** {@code owner}'s schematic {@code file} as the server keeps it, or a refusal when it can't be read or is too big to send. */
    static BlueprintFilePayload.Data read(net.minecraft.server.MinecraftServer server, String owner, String file) {
        net.minecraft.resources.ResourceLocation structure = PackSchematics.structure(owner, file);
        if (structure != null) {
            return readStructure(server, structure, owner, file);
        }
        Path path = inside(CreatePaths.UPLOADED_SCHEMATICS_DIR, owner, file);
        if (path == null || !Files.isRegularFile(path)) {
            return BlueprintFilePayload.Data.refused(owner, file);
        }
        try {
            long size = Files.size(path);
            if (size > BlueprintFilePayload.Data.MAX_BYTES) {
                VoidReclaimer.LOGGER.info("The blueprint {}/{} is {} bytes, more than the {} sent to a client: Create will show only its box",
                        owner, file, size, BlueprintFilePayload.Data.MAX_BYTES);
                return BlueprintFilePayload.Data.refused(owner, file);
            }
            return new BlueprintFilePayload.Data(owner, file, Files.readAllBytes(path));
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't read the blueprint {}/{} to send it", owner, file, e);
            return BlueprintFilePayload.Data.refused(owner, file);
        }
    }
}
