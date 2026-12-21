package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Replicator's search box (idea n1121b-replicator-search): what stays in the list as words are typed. */
class DesignSearchTest {
    @Test
    void nothingTypedShowsEveryDesignLockedOnesToo() {
        assertTrue(DesignSearch.shows("", true, "Fabricator"));
        assertTrue(DesignSearch.shows("   ", false, "Starship Core"), "spaces alone are nothing typed, and a locked row keeps its ??? place");
    }

    @Test
    void aWordFindsADesignInAnyCase() {
        assertTrue(DesignSearch.shows("fab", true, "Fabricator"));
        assertTrue(DesignSearch.shows("CORE", true, "Backup Core"));
        assertFalse(DesignSearch.shows("fab", true, "Backup Core"));
    }

    @Test
    void everyWordMustBeInTheNameInAnyOrder() {
        assertTrue(DesignSearch.shows("core backup", true, "Backup Core"));
        assertTrue(DesignSearch.shows("  solar   mk ", true, "Solar Tracker Mk II"));
        assertFalse(DesignSearch.shows("backup thruster", true, "Backup Core"));
    }

    @Test
    void aSearchNeverShowsALockedDesign() {
        assertFalse(DesignSearch.shows("launch", false, "Launch Controller"), "its row reads ???, and a match would give the name away");
    }

    @Test
    void theNameThatIsTheTypedTextComesFirstThenNamesStartingWithIt() {
        List<String> names = new ArrayList<>(List.of("Hardcore Plating", "Coreless Frame", "Backup Core", "Core Mk I", "Core"));
        names.sort(Comparator.comparingInt(name -> DesignSearch.rank("core", name)));
        assertEquals(List.of("Core", "Core Mk I", "Backup Core", "Coreless Frame", "Hardcore Plating"), names,
                "the exact name, then starting with it, then it as a whole word, then as the start of a word, then anywhere");
    }

    @Test
    void theRankIgnoresCaseAndSpacesAndNothingTypedRanksAllTheSame() {
        assertEquals(DesignSearch.rank("core", "Core"), DesignSearch.rank("  CORE ", "Core"));
        assertEquals(DesignSearch.rank("", "Core"), DesignSearch.rank("", "Backup Core"), "an empty search keeps the list's own order");
    }
}
