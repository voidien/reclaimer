package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link DatapackChecks.Found}: an id that names nothing gets one line saying where it is written; a known or absent one none. */
class DatapackChecksTest {
    private static final Set<ResourceLocation> KNOWN = Set.of(ResourceLocation.parse("void_reclaimer:first_dust"));

    @Test
    void aDanglingIdIsNamedWithItsOwnerAndField() {
        DatapackChecks.Found found = new DatapackChecks.Found();
        found.need("Replicator recipe pack:drill", "milestone", ResourceLocation.parse("void_reclaimer:frist_dust"), "milestone", KNOWN);
        assertEquals(List.of("Replicator recipe pack:drill names the milestone void_reclaimer:frist_dust in \"milestone\", which does not exist"),
                found.lines());
    }

    @Test
    void aKnownIdAndAnAbsentOneAreFine() {
        DatapackChecks.Found found = new DatapackChecks.Found();
        found.need("Replicator recipe pack:drill", "milestone", ResourceLocation.parse("void_reclaimer:first_dust"), "milestone", KNOWN);
        found.need("Space weather pack:storm", "milestone", Optional.empty(), "milestone", KNOWN);
        found.need("Space weather pack:storm", "milestone", Optional.of(ResourceLocation.parse("void_reclaimer:first_dust")), "milestone", KNOWN);
        assertEquals(List.of(), found.lines());
    }
}
