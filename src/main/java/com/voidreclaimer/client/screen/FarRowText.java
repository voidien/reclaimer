package com.voidreclaimer.client.screen;

import com.voidreclaimer.link.FarScreenRow;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The words of one far screens row, for every screen that lists them (the far screens list, and the Control tab after it): the machine's
 * name, how far it is or which dimension it is in, its signal or why it can't be reached, its place for the tooltip, and the empty list's
 * line, all through the {@code screen.void_reclaimer.far_screens.*} keys.
 *
 * <p>The text itself is pure: the block's name and whether a dimension has a name are handed in, so a unit test needs no game. The short
 * forms {@link #label(FarScreenRow)} and {@link #where(FarScreenRow)} read them from the game's registry and language.
 */
public final class FarRowText {
    static final String KEY = "screen.void_reclaimer.far_screens.";

    private FarRowText() {
    }

    /** The machine's block, or none when its kind is not known yet or names a block no mod here has. */
    public static Optional<Block> block(FarScreenRow row) {
        return row.kind().flatMap(id -> BuiltInRegistries.BLOCK.getOptional(id)).filter(found -> found != Blocks.AIR);
    }

    /** {@link #label(FarScreenRow, Optional, Component)} with the block's name and the dimension's name read from the game. */
    public static Component label(FarScreenRow row) {
        return label(row, block(row).map(Block::getName), dimensionName(row.place().dimension().location()));
    }

    /** {@link #where(FarScreenRow, Component)} with the dimension's name read from the game. */
    public static Component where(FarScreenRow row) {
        return where(row, dimensionName(row.place().dimension().location()));
    }

    /** The dimension's own name, as the shell picker says it, by the game's language. */
    public static Component dimensionName(ResourceLocation id) {
        return dimensionName(id, Language.getInstance()::has);
    }

    /** "Station Core, 1240 blocks: 80%", or what keeps it out of reach. */
    public static Component label(FarScreenRow row, Optional<? extends Component> blockName, Component dimension) {
        return Component.empty().append(place(row, name(row, blockName), dimension)).append(": ").append(status(row));
    }

    /** The block's name; without one, "An unknown machine" for a kind no mod here has, or "A machine" for one not known yet. */
    public static Component name(FarScreenRow row, Optional<? extends Component> blockName) {
        return blockName.<Component>map(found -> found).orElseGet(() -> Component.translatable(KEY + (row.kind().isPresent() ? "unknown" : "machine")));
    }

    /** "Station Core, 1240 blocks" ("Helm, 1 block" at one) here, "Data Monolith, in Ruined Earth" in another dimension, or the name alone where it is not loaded. */
    public static Component place(FarScreenRow row, Component name, Component dimension) {
        if (row.sameDimension()) {
            long blocks = Math.round(row.distance());
            return Component.translatable(KEY + (blocks == 1 ? "block" : "blocks"), name, blocks);
        }
        return row.status().equals(FarScreenRow.NOT_LOADED) ? name : Component.translatable(KEY + "elsewhere", name, dimension);
    }

    /** The signal there, "80%", for a row the network reaches; otherwise its status: "out of reach" or "not loaded". */
    public static Component status(FarScreenRow row) {
        return row.ready() ? Component.translatable("screen.void_reclaimer.uplink.signal", Math.round(row.strength() * 100f))
                : Component.translatable(KEY + row.status());
    }

    /** Its place and dimension, for the tooltip: two machines of one kind are told apart by it. */
    public static Component where(FarScreenRow row, Component dimension) {
        var pos = row.place().pos();
        return Component.translatable(KEY + "where", pos.getX(), pos.getY(), pos.getZ(), dimension);
    }

    /** The dimension's own name when {@code named} knows its {@code dimension.*} key; a dimension no pack names stays as its id. */
    public static Component dimensionName(ResourceLocation id, Predicate<String> named) {
        String key = "dimension." + id.getNamespace() + "." + id.getPath();
        return named.test(key) ? Component.translatable(key) : Component.literal(id.toString());
    }

    /** The line an empty list shows: how a machine joins it. */
    public static Component empty() {
        return Component.translatable(KEY + "empty");
    }
}
