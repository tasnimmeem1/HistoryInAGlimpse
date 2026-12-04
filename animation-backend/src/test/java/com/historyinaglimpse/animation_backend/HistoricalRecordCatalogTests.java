package com.historyinaglimpse.animation_backend;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HistoricalRecordCatalogTests {
    @Test
    void loadsOnlyTheThreeStoneAgeRecordsWithStableIds() {
        HistoricalRecordCatalog catalog = new HistoricalRecordCatalog();
        assertEquals(3, catalog.all().size());

        HistoricalRecord stoneAge = catalog.all().stream()
                .filter(record -> record.title().equals("Stone Age life"))
                .findFirst().orElseThrow();
        assertEquals("stone-age-life-10000", stoneAge.id());
        assertFalse(stoneAge.description().isBlank());
        assertEquals(stoneAge, catalog.find(stoneAge.id()).orElseThrow());
        assertTrue(catalog.find("not-a-record").isEmpty());
    }
}
