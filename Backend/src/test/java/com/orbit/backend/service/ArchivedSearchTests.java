package com.orbit.backend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArchivedSearchTests {
    @Test
    void recognizesStandaloneFilterRegardlessOfCase() {
        assertEquals(new ArchivedSearch(true, ""), ArchivedSearch.parse("  #ARCHIVED  "));
        assertEquals(new ArchivedSearch(true, "Database viva"), ArchivedSearch.parse("#archived Database viva"));
        assertEquals(new ArchivedSearch(true, "Database viva"), ArchivedSearch.parse("Database viva #archived"));
    }

    @Test
    void preservesSpacesAndIgnoresPartialMatches() {
        assertEquals(new ArchivedSearch(true, "replace     all"), ArchivedSearch.parse("replace     #archived all"));
        assertEquals(new ArchivedSearch(true, "replace     all"), ArchivedSearch.parse("#archived replace     all"));
        assertEquals(new ArchivedSearch(false, "notes#archived"), ArchivedSearch.parse("notes#archived"));
        assertEquals(new ArchivedSearch(false, "#archived2027"), ArchivedSearch.parse("#archived2027"));
        assertEquals(new ArchivedSearch(false, ""), ArchivedSearch.parse(null));
    }
}
