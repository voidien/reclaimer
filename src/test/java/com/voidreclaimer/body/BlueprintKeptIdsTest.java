package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.ModuleKind;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A Body Blueprint keeps its parts by id (extensibility rule 9; the audit, n1201a-x-blueprint-ids): one written before reads the same,
 * and a part from a mod that has gone is read, written back and sent as it was saved, instead of failing the whole design. A part saved
 * under an item's old name is read under its new one.
 */
class BlueprintKeptIdsTest {
    /** A blueprint as the strict item codec wrote it, before ids were kept. */
    private static final String TODAY = """
            {"core_socket": "core",
             "sections": {"core": "void_reclaimer:drone_core", "rotor_front_left": "void_reclaimer:rotor_arm"},
             "modules": [{"mount": {"socket": "rotor_front_left", "kind": "thruster", "index": 0}, "item": "void_reclaimer:thruster_mk1"},
                         {"mount": {"socket": "core", "kind": "core", "index": 0}, "item": "void_reclaimer:core_mk1"}],
             "cosmetics": {"accent": 12345}}""";

    private static final String GONE = """
            {"core_socket": "core",
             "sections": {"core": "void_reclaimer:drone_core", "gone_socket": "gone_mod:hull"},
             "modules": [{"mount": {"socket": "core", "kind": "core", "index": 0}, "item": "void_reclaimer:core_mk1"},
                         {"mount": {"socket": "core", "kind": "thruster", "index": 1}, "item": "gone_mod:thruster"}]}""";

    /**
     * A stand-in for the item registry's aliases, as the unit tests run without the game's registries: the old Drone Frame is the Drone
     * Hull now ({@code ModItems}), and any other id is given back as it is. {@code SectionCareGameTests.aBlueprintReadsARenamedPartUnderItsNewName}
     * reads one through the real registry.
     */
    private static final Map<ResourceLocation, ResourceLocation> ALIASES = Map.of(id("void_reclaimer:drone_frame"), id("void_reclaimer:drone_hull"));
    private static final Codec<Blueprint> CODEC = Blueprint.codec(name -> ALIASES.getOrDefault(name, name));

    private static Blueprint read(String json) {
        return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static JsonElement write(Blueprint blueprint) {
        return CODEC.encodeStart(JsonOps.INSTANCE, blueprint).getOrThrow();
    }

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    /**
     * The gone-mod blueprint {@code /give} line in {@code docs/debug-commands.md} (row n1201f-blueprint-gone-give-line) reads as a
     * blueprint with the gone mod's section and module kept, so the line stays one that works.
     */
    @Test
    void theListedGoneModGiveLineReadsAsABlueprint() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String list = Files.readString(root.resolve("docs/debug-commands.md"));
        String start = "void_reclaimer:body_blueprint[void_reclaimer:blueprint=";
        int at = list.indexOf(start);
        assertTrue(at >= 0, "docs/debug-commands.md has no gone-mod Body Blueprint /give line");
        String snbt = list.substring(at + start.length(), list.indexOf("}]`", at) + 1);
        Blueprint blueprint = CODEC.parse(NbtOps.INSTANCE, TagParser.parseTag(snbt)).getOrThrow();
        assertEquals(id("gone_mod:hull"), blueprint.sections().get("gone_socket"));
        assertTrue(blueprint.modules().containsValue(id("gone_mod:thruster")), blueprint.modules().toString());
    }

    @Test
    void aBlueprintWrittenBeforeReadsTheSameAndIsWrittenBackUnchanged() {
        Blueprint blueprint = read(TODAY);
        assertEquals("core", blueprint.coreSocket());
        assertEquals(Map.of("core", id("void_reclaimer:drone_core"), "rotor_front_left", id("void_reclaimer:rotor_arm")), blueprint.sections());
        assertEquals(Map.of(new BodyData.Mount("rotor_front_left", ModuleKind.THRUSTER, 0), id("void_reclaimer:thruster_mk1"),
                new BodyData.Mount("core", ModuleKind.CORE, 0), id("void_reclaimer:core_mk1")), blueprint.modules());
        assertEquals(12345, blueprint.cosmetics().accent());
        assertEquals(JsonParser.parseString(TODAY), write(blueprint));
    }

    @Test
    void aPartFromAGoneModIsKeptAsSaved() {
        Blueprint blueprint = read(GONE);
        assertEquals(id("gone_mod:hull"), blueprint.sections().get("gone_socket"));
        assertEquals(id("gone_mod:thruster"), blueprint.modules().get(new BodyData.Mount("core", ModuleKind.THRUSTER, 1)));
        assertEquals(JsonParser.parseString(GONE), write(blueprint));
    }

    @Test
    void aBareIdIsOursAndIsWrittenInFull() {
        Blueprint blueprint = read(TODAY.replace("\"void_reclaimer:rotor_arm\"", "\"rotor_arm\""));
        assertEquals(id("void_reclaimer:rotor_arm"), blueprint.sections().get("rotor_front_left"));
        assertEquals(JsonParser.parseString(TODAY), write(blueprint));
    }

    @Test
    void aBareIdInAModuleIsOursToo() {
        Blueprint blueprint = read(TODAY.replace("\"void_reclaimer:thruster_mk1\"", "\"thruster_mk1\""));
        assertEquals(id("void_reclaimer:thruster_mk1"), blueprint.modules().get(new BodyData.Mount("rotor_front_left", ModuleKind.THRUSTER, 0)));
        assertEquals(JsonParser.parseString(TODAY), write(blueprint));
    }

    /**
     * A part saved under an item's old name (an alias the item's mod left) is read under its current name, in a section and in a module,
     * and written back under it, as the strict item codec did; an id no mod knows is kept as saved.
     */
    @Test
    void aRenamedPartIsReadAndWrittenUnderItsCurrentName() {
        String old = TODAY.replace("\"void_reclaimer:drone_core\"", "\"void_reclaimer:drone_frame\"")
                .replace("\"void_reclaimer:core_mk1\"", "\"drone_frame\"");
        Blueprint blueprint = read(old);
        assertEquals(id("void_reclaimer:drone_hull"), blueprint.sections().get("core"));
        assertEquals(id("void_reclaimer:drone_hull"), blueprint.modules().get(new BodyData.Mount("core", ModuleKind.CORE, 0)));
        assertEquals(JsonParser.parseString(TODAY.replace("\"void_reclaimer:drone_core\"", "\"void_reclaimer:drone_hull\"")
                .replace("\"void_reclaimer:core_mk1\"", "\"void_reclaimer:drone_hull\"")), write(blueprint));
        assertEquals(id("gone_mod:hull"), read(GONE).sections().get("gone_socket"));
    }

    /**
     * A design's core is gone when no mod registers its id (the owner's answer to n1201c-blueprint-gone-core-queue: Queue missing then
     * queues nothing); a gone part elsewhere leaves the core alone, and a design with nothing in its core socket has no gone core.
     */
    @Test
    void aCoreIsGoneOnlyWhenNoModRegistersIt() {
        java.util.function.Predicate<ResourceLocation> ours = name -> name.getNamespace().equals("void_reclaimer");
        assertEquals(java.util.Optional.empty(), read(TODAY).goneCore(ours));
        assertEquals(java.util.Optional.empty(), read(GONE).goneCore(ours), "a gone side part made the core gone");
        assertEquals(java.util.Optional.of(id("gone_mod:core")),
                read(GONE.replace("\"void_reclaimer:drone_core\"", "\"gone_mod:core\"")).goneCore(ours));
        assertEquals(java.util.Optional.empty(), read(TODAY.replace("\"core_socket\": \"core\"", "\"core_socket\": \"nowhere\"")).goneCore(ours),
                "a design with no section in its core socket");
    }

    /** The client is sent ids, not registry numbers, so a part it can't look up reaches it whole too. */
    @Test
    void aPartFromAGoneModIsSentAsSaved() {
        Blueprint blueprint = read(GONE);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        Blueprint.STREAM_CODEC.encode(buffer, blueprint);
        Blueprint sent = Blueprint.STREAM_CODEC.decode(buffer);
        assertEquals(blueprint, sent);
        assertEquals(JsonParser.parseString(GONE), write(sent));
    }
}
