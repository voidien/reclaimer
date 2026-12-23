package com.voidreclaimer.blueprint;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Create schematics of a structure a datapack or a mod ships ({@code data/<ns>/structure/<path>.nbt}), such as the first ship (first-ship-gift).
 * A Create schematic names an owner and a file, and Create reads {@code schematics/uploaded/<owner>/<file>} on the server. One of these names
 * the owner {@code "datapack <ns>"} and the file {@code "<path>.nbt"}, and every reader is given the structure from the loaded datapacks
 * instead ({@code mixin/PackSchematicMixin} for Create's own, {@code nanite/SchematicPrint} and {@link BlueprintFiles} for ours). So no file is
 * ever written: none of a player's own can be overwritten, a copied world and a server need nothing, and a pack that changes the structure
 * changes the schematic. A player's name has no space, so no player owns such a folder.
 */
public final class PackSchematics {
    private static final String OWNER = "datapack ";
    private static final String NBT = ".nbt";

    private PackSchematics() {}

    /** The key Create aims a schematic in open space with, by the game's own name for it. No mapping holds it, so a player can't change it. */
    public static final String AIM_KEY = "key.keyboard.left.control";

    /** The owner a schematic of the structure {@code id} names. */
    public static String owner(ResourceLocation id) {
        return OWNER + id.getNamespace();
    }

    /** The file a schematic of the structure {@code id} names, which Create's tooltip shows. */
    public static String file(ResourceLocation id) {
        return id.getPath() + NBT;
    }

    /** The structure a schematic naming {@code owner} and {@code file} is of, or null when it is a player's own file. */
    @Nullable
    public static ResourceLocation structure(@Nullable String owner, @Nullable String file) {
        if (owner == null || file == null || !owner.startsWith(OWNER) || !file.endsWith(NBT)) {
            return null;
        }
        return ResourceLocation.tryBuild(owner.substring(OWNER.length()), file.substring(0, file.length() - NBT.length()));
    }

    /** The structure {@code schematic} is of, or null when it is a player's own file or no schematic. */
    @Nullable
    public static ResourceLocation structure(ItemStack schematic) {
        return structure(schematic.get(AllDataComponents.SCHEMATIC_OWNER), schematic.get(AllDataComponents.SCHEMATIC_FILE));
    }

    /** The structure {@code id} as the server's datapacks hold it now; empty when none has it. */
    public static Optional<StructureTemplate> template(MinecraftServer server, ResourceLocation id) {
        return server.getStructureManager().get(id);
    }

    /** A Create schematic of the structure {@code id}, not placed yet, or empty when no datapack has that structure. */
    public static ItemStack of(ServerLevel level, ResourceLocation id) {
        return template(level.getServer(), id).isEmpty() ? ItemStack.EMPTY : SchematicItem.create(level, file(id), owner(id));
    }

    /**
     * {@code stack} with the size its structure has in the datapacks loaded now, when it is a schematic of one; {@code stack} itself otherwise. A
     * recipe names only the structure, so a pack that replaces the structure need not replace the recipe.
     */
    public static ItemStack sized(MinecraftServer server, ItemStack stack) {
        ResourceLocation id = structure(stack);
        Optional<StructureTemplate> template = id == null ? Optional.empty() : template(server, id);
        if (template.isEmpty() || template.get().getSize().equals(stack.get(AllDataComponents.SCHEMATIC_BOUNDS))) {
            return stack;
        }
        ItemStack sized = stack.copy();
        sized.set(AllDataComponents.SCHEMATIC_BOUNDS, template.get().getSize());
        return sized;
    }

    /** The structure {@code id} as the bytes of a schematic file, to send to a client; null when no datapack has it. */
    @Nullable
    static byte[] bytes(MinecraftServer server, ResourceLocation id) throws IOException {
        Optional<StructureTemplate> template = template(server, id);
        if (template.isEmpty()) {
            return null;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(template.get().save(new CompoundTag()), out);
        return out.toByteArray();
    }
}
