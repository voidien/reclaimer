package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.ModuleKind;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A Body Blueprint keeps its parts by id (extensibility rule 9; the audit, n1201a-x-blueprint-ids): one written before reads the same,
 * and a part from a mod that has gone is read, written back and sent as it was saved, instead of failing the whole design.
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

    private static Blueprint read(String json) {
        return Blueprint.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static JsonElement write(Blueprint blueprint) {
        return Blueprint.CODEC.encodeStart(JsonOps.INSTANCE, blueprint).getOrThrow();
    }

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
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
