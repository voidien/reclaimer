package com.voidreclaimer.blueprint;

import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.simibubi.create.foundation.utility.FilesHelper;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlueprintSaveEvent;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Saving a ship or station as a blueprint (the owner's answers of 2026-11-15): a blueprint is a Create schematic, so Create's own tools
 * show, move, turn and print it, and it is shared as its {@code .nbt} file. Create's Schematic and Quill can't select a ship, whose blocks
 * lie in its plot far off, so using an item of {@code #void_reclaimer:saves_blueprints} (Create's Empty Schematic) on any block of a ship
 * saves the whole ship, in its own frame, and turns the item into the written Schematic. The file goes where Create keeps a player's
 * uploaded schematics, as Create's instant schematics do, so it can be deployed at once.
 *
 * <p>No block keeps what it holds: each block entity keeps only what Create's schematics would print in survival
 * ({@code BlockHelper.prepareBlockEntityData}), so a chest comes out empty and a tank dry.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipBlueprints {
    /** What was saved: the file's name in its owner's folder, how many blocks, and the box they fill. */
    public record Saved(String file, int blocks, Vec3i size) {}

    private ShipBlueprints() {}

    /** The folder of {@code owner}'s blueprints, as Create keeps a player's uploaded schematics. */
    public static Path folder(String owner) {
        return CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(owner).normalize();
    }

    /**
     * Saves every block of {@code ship}, with no contents, to a new file in {@code owner}'s folder named after {@code name} (a number is
     * added when the name is taken). Null for a ship with no blocks.
     */
    @Nullable
    public static Saved save(ServerLevel level, ServerSubLevel ship, String owner, String name) throws IOException {
        List<BlockPos> blocks = StationAssembly.blocksOf(level, ship);
        BoundingBox box = BoundingBox.encapsulatingPositions(blocks).orElse(null);
        if (box == null) {
            return null;
        }
        BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ());
        Vec3i size = new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan());
        StructureTemplate template = new StructureTemplate();
        // Air is left out, as Create's Schematic and Quill leaves it, so printing fills the ship's blocks and clears nothing.
        template.fillFromWorld(level, min, size, false, Blocks.AIR);
        CompoundTag data = template.save(new CompoundTag());
        withoutContents(level, min, data);
        whole(data);
        Path folder = folder(owner);
        Files.createDirectories(folder);
        String file = FilesHelper.findFirstValidFilename(FilesHelper.slug(name), folder, "nbt");
        if (!file.endsWith(".nbt")) {
            file = file + ".nbt";
        }
        Path path = folder.resolve(file).normalize();
        if (!path.startsWith(folder)) {
            throw new IOException("a blueprint's name left its folder: " + file);
        }
        try (OutputStream out = Files.newOutputStream(path)) {
            NbtIo.writeCompressed(data, out);
        }
        return new Saved(file, blocks.size(), size);
    }

    /**
     * Saves every block that wears ({@code BlockWearStage.STAGE}) whole, in every palette of {@code data}: a print is new, by our printer
     * or Create's schematicannon (block wear, {@code docs/design/plans.md}). Another mod's property that happens to be named {@code wear}
     * is left as it is. The same test as {@code BlockWearStage.wears} (an equal property), so an addon's block that wears is saved whole
     * too.
     */
    static void whole(CompoundTag data) {
        for (Tag state : data.getList("palette", Tag.TAG_COMPOUND)) {
            wholeState((CompoundTag) state);
        }
        for (Tag palette : data.getList("palettes", Tag.TAG_LIST)) {
            for (Tag state : (ListTag) palette) {
                wholeState((CompoundTag) state);
            }
        }
    }

    private static void wholeState(CompoundTag state) {
        String wear = com.voidreclaimer.api.blockwear.BlockWearStage.STAGE.getName();
        CompoundTag properties = state.getCompound("Properties");
        if (!properties.contains(wear)) {
            return;
        }
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(state.getString("Name"));
        net.minecraft.world.level.block.Block block = id == null ? null
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        if (block != null && com.voidreclaimer.api.blockwear.BlockWearStage.STAGE.equals(block.getStateDefinition().getProperty(wear))) {
            properties.putString(wear, String.valueOf(com.voidreclaimer.api.blockwear.BlockWearStage.WHOLE));
        }
    }

    /** Keeps of each block entity in {@code data} only what Create's schematics print in survival: a chest's items, a tank's fluid go. */
    static void withoutContents(Level level, BlockPos min, CompoundTag data) {
        ListTag list = data.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.contains("nbt")) {
                continue;
            }
            ListTag at = entry.getList("pos", Tag.TAG_INT);
            BlockPos pos = min.offset(at.getInt(0), at.getInt(1), at.getInt(2));
            BlockState state = level.getBlockState(pos);
            CompoundTag kept = BlockHelper.prepareBlockEntityData(level, state, level.getBlockEntity(pos));
            if (kept == null) {
                entry.remove("nbt");
            } else {
                kept.remove("x");
                kept.remove("y");
                kept.remove("z");
                entry.put("nbt", kept);
            }
        }
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModTags.SAVES_BLUEPRINTS) || Ships.shipAt(event.getLevel(), event.getPos()) == null) {
            return;
        }
        // Both sides: the click saves and does nothing else, not even open the block it landed on.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level) {
            ServerSubLevel ship = Ships.shipAt(level, event.getPos());
            if (ship != null) {
                use(player, level, ship, stack);
            }
        }
    }

    /** {@code player} saves {@code ship} with {@code stack}, one of which becomes the written Schematic. */
    static void use(ServerPlayer player, ServerLevel level, ServerSubLevel ship, ItemStack stack) {
        String shipName = ship.getName() == null || ship.getName().isBlank() ? "vessel" : ship.getName();
        BlueprintSaveEvent event = NeoForge.EVENT_BUS.post(new BlueprintSaveEvent(player, level, ship.getUniqueId(), shipName));
        if (event.isCanceled()) {
            reply(player, Component.translatable("message.void_reclaimer.ship_blueprint.refused"), ChatFormatting.GRAY);
            return;
        }
        String owner = player.getGameProfile().getName();
        Saved saved;
        try {
            saved = save(level, ship, owner, event.name());
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't save {}'s blueprint of ship {}", owner, ship.getUniqueId(), e);
            reply(player, Component.translatable("message.void_reclaimer.ship_blueprint.failed"), ChatFormatting.RED);
            return;
        }
        if (saved == null) {
            reply(player, Component.translatable("message.void_reclaimer.ship_blueprint.empty"), ChatFormatting.GRAY);
            return;
        }
        ItemStack written = SchematicItem.create(level, saved.file(), owner);
        // The client's Create reads only its own folder: the file goes with the Schematic, so the hologram shows from the start.
        BlueprintFiles.send(player, owner, saved.file());
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (!player.getInventory().add(written)) {
            player.drop(written, false);
        }
        VoidReclaimer.LOGGER.info("{} saved ship {} ({} blocks) as blueprint {}", owner, ship.getUniqueId(), saved.blocks(), saved.file());
        reply(player, Component.translatable(savedKey(saved.blocks()), saved.blocks(), saved.file()), ChatFormatting.GRAY);
    }

    /** The line that says a vessel was saved: its own for one block, so it reads "1 block", not "1 blocks". Both take the block count, then the file. */
    static String savedKey(int blocks) {
        return blocks == 1 ? "message.void_reclaimer.ship_blueprint.saved_one" : "message.void_reclaimer.ship_blueprint.saved";
    }

    private static void reply(ServerPlayer player, Component message, ChatFormatting style) {
        player.displayClientMessage(message.copy().withStyle(style), true);
    }
}
